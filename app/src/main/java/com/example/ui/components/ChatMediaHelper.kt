package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import com.example.data.VoiceNotePolicy
import com.example.localization.ChatAndSessionStrings
import com.google.firebase.Timestamp
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Snapshot state for the single active stream-only voice note player.
 * Keeping playback centralized guarantees that deleting a message for everyone
 * immediately stops its audio playback across the screen.
 */
data class ChatAudioPlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val errorMessageId: String? = null,
    val errorDetail: String? = null
)

object ChatAudioPlayerManager {
    private const val TAG = "ChatAudioPlayer"
    private val _state = MutableStateFlow(ChatAudioPlaybackState())
    val state: StateFlow<ChatAudioPlaybackState> = _state.asStateFlow()

    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var resolveJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentUrl: String? = null
    private var currentStoragePath: String? = null
    private var retriedFreshUrl: Boolean = false

    fun togglePlay(
        context: Context,
        messageId: String,
        audioUrl: String,
        fallbackDurationSec: Int,
        storagePath: String? = null
    ) {
        val cleanUrl = audioUrl.trim()
        val cleanPath = storagePath?.trim().orEmpty()
        if (cleanUrl.isBlank() && cleanPath.isBlank()) {
            _state.value = ChatAudioPlaybackState(
                errorMessageId = messageId,
                errorDetail = "AUDIO_SOURCE_MISSING"
            )
            return
        }
        val current = _state.value
        val existing = mediaPlayer
        if (current.activeMessageId == messageId && existing != null) {
            runCatching {
                if (existing.isPlaying) {
                    existing.pause()
                    _state.value = current.copy(isPlaying = false, positionMs = existing.currentPosition)
                } else {
                    requestAudioFocus(context)
                    existing.start()
                    _state.value = current.copy(isPlaying = true, isBuffering = false, errorMessageId = null, errorDetail = null)
                }
            }.onFailure { err ->
                stopAll()
                _state.value = ChatAudioPlaybackState(
                    errorMessageId = messageId,
                    errorDetail = err.message?.take(80) ?: err::class.java.simpleName
                )
            }
            return
        }

        // Start a brand-new stream (strictly play-only, no external cache/download)
        stopAll()
        currentStoragePath = cleanPath.ifBlank { null }
        retriedFreshUrl = false

        _state.value = ChatAudioPlaybackState(
            activeMessageId = messageId,
            isBuffering = true,
            durationMs = (fallbackDurationSec.coerceAtLeast(0)) * 1000
        )

        // If we only have a permanent storagePath (or URL is empty), regenerate fresh download URL immediately.
        if (cleanUrl.isBlank() && cleanPath.isNotBlank()) {
            resolveFreshAndPlay(
                context = context.applicationContext,
                messageId = messageId,
                storagePath = cleanPath,
                fallbackDurationSec = fallbackDurationSec
            )
            return
        }

        startStreamingUrl(
            context = context.applicationContext,
            messageId = messageId,
            streamUrl = cleanUrl,
            storagePath = cleanPath.ifBlank { null },
            fallbackDurationSec = fallbackDurationSec
        )
    }

    private fun resolveFreshAndPlay(
        context: Context,
        messageId: String,
        storagePath: String,
        fallbackDurationSec: Int
    ) {
        retriedFreshUrl = true
        resolveJob?.cancel()
        resolveJob = managerScope.launch {
            val freshRes = ChatMediaStorageHelper.resolveFreshDownloadUrl(storagePath, null)
            if (_state.value.activeMessageId != messageId) return@launch
            freshRes
                .onSuccess { freshUrl ->
                    startStreamingUrl(
                        context = context,
                        messageId = messageId,
                        streamUrl = freshUrl,
                        storagePath = storagePath,
                        fallbackDurationSec = fallbackDurationSec
                    )
                }
                .onFailure { err ->
                    Log.e(TAG, "Failed to refresh audio URL for path=$storagePath", err)
                    stopAll()
                    _state.value = ChatAudioPlaybackState(
                        errorMessageId = messageId,
                        errorDetail = ChatMediaStorageHelper.formatStorageError(err)
                    )
                }
        }
    }

    private fun startStreamingUrl(
        context: Context,
        messageId: String,
        streamUrl: String,
        storagePath: String?,
        fallbackDurationSec: Int
    ) {
        currentUrl = streamUrl
        runCatching {
            requestAudioFocus(context)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(streamUrl)
                setOnPreparedListener { mp ->
                    if (_state.value.activeMessageId != messageId) {
                        runCatching { mp.release() }
                        return@setOnPreparedListener
                    }
                    val realDur = mp.duration.takeIf { it > 0 } ?: (fallbackDurationSec.coerceAtLeast(1) * 1000)
                    runCatching { mp.start() }
                    _state.value = _state.value.copy(
                        isPlaying = true,
                        isBuffering = false,
                        durationMs = realDur,
                        positionMs = 0,
                        errorMessageId = null,
                        errorDetail = null
                    )
                }
                setOnCompletionListener { mp ->
                    if (_state.value.activeMessageId == messageId) {
                        runCatching { mp.seekTo(0) }
                        _state.value = _state.value.copy(isPlaying = false, positionMs = 0)
                        abandonAudioFocus()
                    }
                }
                setOnErrorListener { _, what, extra ->
                    if (_state.value.activeMessageId == messageId) {
                        // Automatically regenerate a fresh downloadUrl from storagePath once on failure (e.g., expired token).
                        if (!storagePath.isNullOrBlank() && !retriedFreshUrl) {
                            Log.w(TAG, "Playback error ($what/$extra), regenerating fresh URL from storagePath=$storagePath")
                            releaseMediaPlayerOnly()
                            _state.value = _state.value.copy(isBuffering = true, isPlaying = false)
                            resolveFreshAndPlay(context, messageId, storagePath, fallbackDurationSec)
                            return@setOnErrorListener true
                        }
                        val detail = describeMediaError(what, extra)
                        Log.e(TAG, "Playback failed permanently: $detail")
                        stopAll()
                        _state.value = ChatAudioPlaybackState(
                            errorMessageId = messageId,
                            errorDetail = detail
                        )
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        }.onFailure { err ->
            if (!storagePath.isNullOrBlank() && !retriedFreshUrl) {
                releaseMediaPlayerOnly()
                resolveFreshAndPlay(context, messageId, storagePath, fallbackDurationSec)
            } else {
                stopAll()
                _state.value = ChatAudioPlaybackState(
                    errorMessageId = messageId,
                    errorDetail = err.message?.take(80) ?: err::class.java.simpleName
                )
            }
        }
    }

    private fun describeMediaError(what: Int, extra: Int): String {
        val whatName = when (what) {
            MediaPlayer.MEDIA_ERROR_SERVER_DIED -> "SERVER_DIED"
            MediaPlayer.MEDIA_ERROR_UNKNOWN -> "STREAM_ERROR"
            else -> "ERR_$what"
        }
        val extraName = when (extra) {
            MediaPlayer.MEDIA_ERROR_IO -> "IO_OR_EXPIRED_URL"
            MediaPlayer.MEDIA_ERROR_MALFORMED -> "MALFORMED_AUDIO"
            MediaPlayer.MEDIA_ERROR_UNSUPPORTED -> "UNSUPPORTED_CODEC"
            MediaPlayer.MEDIA_ERROR_TIMED_OUT -> "TIMED_OUT"
            else -> "CODE_$extra"
        }
        return "$whatName / $extraName"
    }

    private fun releaseMediaPlayerOnly() {
        val mp = mediaPlayer
        mediaPlayer = null
        currentUrl = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    fun seekTo(messageId: String, positionMs: Int) {
        if (_state.value.activeMessageId != messageId) return
        val mp = mediaPlayer ?: return
        runCatching {
            val safePos = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
            mp.seekTo(safePos)
            _state.value = _state.value.copy(positionMs = safePos)
        }
    }

    fun pollProgress() {
        val current = _state.value
        val mp = mediaPlayer ?: return
        if (current.activeMessageId == null || !current.isPlaying) return
        runCatching {
            if (mp.isPlaying) {
                val dur = mp.duration.takeIf { it > 0 } ?: current.durationMs
                _state.value = current.copy(positionMs = mp.currentPosition.coerceIn(0, dur.coerceAtLeast(0)), durationMs = dur)
            }
        }
    }

    /** Immediately halts audio when a voice message is deleted for everyone. */
    fun stopIfPlaying(messageId: String) {
        if (_state.value.activeMessageId == messageId) {
            stopAll()
        }
    }

    fun stopAll() {
        resolveJob?.cancel()
        resolveJob = null
        currentStoragePath = null
        retriedFreshUrl = false
        releaseMediaPlayerOnly()
        abandonAudioFocus()
        _state.value = ChatAudioPlaybackState()
    }

    private fun requestAudioFocus(context: Context) {
        val am = (audioManager ?: context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            .also { audioManager = it } ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            focusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(null) }
        }
    }
}

/** Result of stopping a real microphone recording. */
data class RecordedVoiceClip(
    val file: File,
    val durationSec: Int,
    val sizeBytes: Long
)

/**
 * Real Android `MediaRecorder` wrapper capturing AAC/MPEG-4 (`.m4a`, `audio/mp4`) voice notes
 * compatible across Android MediaPlayer and modern Web browsers.
 */
class RealVoiceNoteRecorder {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    fun isMicMuted(context: Context): Boolean {
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return am?.isMicrophoneMute == true
    }

    fun start(context: Context): Result<Unit> {
        stopAndDiscard()
        return runCatching {
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val file = File.createTempFile("jlns_voice_", ".m4a", dir)
            outputFile = file
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context.applicationContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setAudioChannels(1)
                setMaxDuration(VoiceNotePolicy.MAX_VOICE_DURATION_SEC * 1000)
                setOnErrorListener { _, what, extra ->
                    Log.e("RealVoiceNoteRecorder", "MediaRecorder error what=$what extra=$extra")
                }
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            startTimeMs = System.currentTimeMillis()
        }.onFailure {
            stopAndDiscard()
        }
    }

    /** Stops recording and validates duration >= 1s and file size > 0 bytes. */
    fun stopAndFinalize(): Result<RecordedVoiceClip> {
        val mr = recorder
        val file = outputFile
        val elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
        recorder = null
        outputFile = null

        if (mr != null) {
            runCatching { mr.stop() }
                .onFailure { Log.w("RealVoiceNoteRecorder", "stop() failed: ${it.message}") }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        if (file == null || !file.exists()) {
            return Result.failure(IllegalStateException("VOICE_FILE_MISSING"))
        }
        val sizeBytes = file.length()
        val durationSec = ((elapsedMs + 250L) / 1000L).toInt().coerceAtMost(VoiceNotePolicy.MAX_VOICE_DURATION_SEC)
        if (sizeBytes <= 0L || elapsedMs < 950L || durationSec < 1) {
            runCatching { file.delete() }
            return Result.failure(IllegalStateException("VOICE_TOO_SHORT"))
        }
        return Result.success(
            RecordedVoiceClip(
                file = file,
                durationSec = durationSec.coerceIn(1, VoiceNotePolicy.MAX_VOICE_DURATION_SEC),
                sizeBytes = sizeBytes
            )
        )
    }

    fun stopAndDiscard() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
    }
}

data class UploadedChatMedia(
    val downloadUrl: String,
    val storagePath: String
)

/**
 * Firebase Storage uploader preserving original bytes without compression, resizing, or Base64 conversion.
 *
 * Security / Server rules note:
 * Firebase Storage rules should restrict `chats/{conversationId}/{allPaths}` read/write to authenticated
 * conversation participants (`request.auth != null`) and enforce allowed MIME types (image or audio).
 */
object ChatMediaStorageHelper {
    private const val MAX_ORIGINAL_IMAGE_BYTES = 25L * 1024L * 1024L // 25 MB safety ceiling
    private const val MAX_VOICE_BYTES = 10L * 1024L * 1024L // 10 MB safety ceiling

    private fun resolveContentLength(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).length() } ?: -1L
        }
        return runCatching {
            context.applicationContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
                } else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    fun formatStorageError(error: Throwable): String {
        if (error is StorageException) {
            val codeName = when (error.errorCode) {
                StorageException.ERROR_NOT_AUTHENTICATED -> "NOT_AUTHENTICATED"
                StorageException.ERROR_NOT_AUTHORIZED -> "PERMISSION_DENIED"
                StorageException.ERROR_OBJECT_NOT_FOUND -> "FILE_NOT_FOUND"
                StorageException.ERROR_BUCKET_NOT_FOUND -> "BUCKET_NOT_FOUND"
                StorageException.ERROR_QUOTA_EXCEEDED -> "QUOTA_EXCEEDED"
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> "NETWORK_TIMEOUT"
                StorageException.ERROR_CANCELED -> "CANCELED"
                else -> "STORAGE_${error.errorCode}"
            }
            val msg = error.message?.take(80)?.takeIf { it.isNotBlank() }
            return if (msg != null) "$codeName: $msg" else codeName
        }
        return error.message?.take(100)?.takeIf { it.isNotBlank() } ?: error::class.java.simpleName
    }

    /**
     * Generates a fresh Firebase Storage download URL from the permanent [storagePath],
     * falling back cleanly to [fallbackUrl] if provided.
     */
    suspend fun resolveFreshDownloadUrl(
        storagePath: String?,
        fallbackUrl: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanPath = storagePath?.trim().orEmpty()
        val cleanFallback = fallbackUrl?.trim().orEmpty()
        if (cleanPath.isNotBlank()) {
            val fromPath = runCatching {
                FirebaseStorage.getInstance().reference.child(cleanPath).downloadUrl.await().toString()
            }
            if (fromPath.isSuccess) return@withContext fromPath
            if (cleanFallback.startsWith("https://")) {
                return@withContext Result.success(cleanFallback)
            }
            return@withContext fromPath
        }
        if (cleanFallback.startsWith("https://")) {
            return@withContext Result.success(cleanFallback)
        }
        Result.failure(IllegalStateException("MEDIA_REFERENCE_MISSING"))
    }

    suspend fun uploadOriginalImage(
        context: Context,
        conversationId: String,
        senderUid: String,
        uri: Uri,
        isCamera: Boolean,
        onProgress: (Int) -> Unit = {}
    ): Result<UploadedChatMedia> = withContext(Dispatchers.IO) {
        runCatching {
            require(conversationId.isNotBlank() && senderUid.isNotBlank()) { "INVALID_CHAT_MEDIA_OWNER" }
            val knownSize = resolveContentLength(context, uri)
            require(knownSize <= MAX_ORIGINAL_IMAGE_BYTES) { "IMAGE_FILE_TOO_LARGE" }

            val resolver = context.applicationContext.contentResolver
            val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.takeIf { it.isNotBlank() } ?: "jpg"
            val folder = if (isCamera) "camera" else "images"
            val storagePath = "chats/$conversationId/$folder/${senderUid}_${UUID.randomUUID()}.$ext"

            // Upload raw original bytes straight to Firebase Storage: zero compression, zero resizing.
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .setCustomMetadata("senderUid", senderUid)
                .setCustomMetadata("conversationId", conversationId)
                .setCustomMetadata("source", if (isCamera) "camera_image" else "image")
                .build()

            val storageRef = FirebaseStorage.getInstance().reference.child(storagePath)
            onProgress(0)

            val putFileSucceeded = runCatching {
                val task = storageRef.putFile(uri, metadata)
                task.addOnProgressListener { snap ->
                    val total = snap.totalByteCount.takeIf { it > 0L } ?: knownSize
                    if (total > 0L) {
                        val pct = ((100.0 * snap.bytesTransferred) / total).toInt().coerceIn(0, 99)
                        onProgress(pct)
                    }
                }
                task.await()
            }.isSuccess

            if (!putFileSucceeded) {
                // Safe fallback for exotic content URIs that putFile cannot open directly.
                val inputStream = resolver.openInputStream(uri)
                    ?: error("Cannot open selected image stream")
                inputStream.use { stream ->
                    val task = storageRef.putStream(stream, metadata)
                    task.addOnProgressListener { snap ->
                        val total = snap.totalByteCount.takeIf { it > 0L } ?: knownSize
                        if (total > 0L) {
                            val pct = ((100.0 * snap.bytesTransferred) / total).toInt().coerceIn(0, 99)
                            onProgress(pct)
                        }
                    }
                    task.await()
                }
            }

            onProgress(100)
            val downloadUrl = storageRef.downloadUrl.await().toString()
            UploadedChatMedia(downloadUrl = downloadUrl, storagePath = storagePath)
        }
    }

    suspend fun uploadVoiceNote(
        conversationId: String,
        senderUid: String,
        audioFile: File,
        onProgress: (Int) -> Unit = {}
    ): Result<UploadedChatMedia> = withContext(Dispatchers.IO) {
        runCatching {
            require(conversationId.isNotBlank() && senderUid.isNotBlank()) { "INVALID_CHAT_MEDIA_OWNER" }
            require(audioFile.exists() && audioFile.length() > 0L) { "VOICE_FILE_EMPTY" }
            val fileSize = audioFile.length()
            require(fileSize <= MAX_VOICE_BYTES) { "VOICE_FILE_TOO_LARGE" }

            val storagePath = "chats/$conversationId/audio/${senderUid}_${UUID.randomUUID()}.m4a"
            val metadata = StorageMetadata.Builder()
                .setContentType("audio/mp4")
                .setCustomMetadata("senderUid", senderUid)
                .setCustomMetadata("conversationId", conversationId)
                .setCustomMetadata("format", "m4a_aac")
                .build()

            val storageRef = FirebaseStorage.getInstance().reference.child(storagePath)
            onProgress(0)
            val task = storageRef.putFile(Uri.fromFile(audioFile), metadata)
            task.addOnProgressListener { snap ->
                val total = snap.totalByteCount.takeIf { it > 0L } ?: fileSize
                if (total > 0L) {
                    val pct = ((100.0 * snap.bytesTransferred) / total).toInt().coerceIn(0, 99)
                    onProgress(pct)
                }
            }
            task.await()
            onProgress(100)
            val downloadUrl = storageRef.downloadUrl.await().toString()
            UploadedChatMedia(downloadUrl = downloadUrl, storagePath = storagePath)
        }
    }

    /** Best-effort deletion so Storage cleanup errors never block soft-deletion in Firestore. */
    suspend fun deleteStorageObjectBestEffort(storagePath: String?, downloadUrl: String?) {
        withContext(Dispatchers.IO) {
            runCatching {
                val storage = FirebaseStorage.getInstance()
                val ref = when {
                    !storagePath.isNullOrBlank() -> storage.reference.child(storagePath)
                    !downloadUrl.isNullOrBlank() && downloadUrl.startsWith("https://") ->
                        storage.getReferenceFromUrl(downloadUrl)
                    else -> null
                }
                ref?.delete()?.await()
            }
        }
    }
}

/**
 * Formats the "Vu / تمت المشاهدة" timestamp concisely:
 * - < 60s: الآن / à l'instant / just now
 * - < 60m: منذ 3 د / il y a 3 min / 3m ago
 * - 1h: منذ ساعة, 2h: منذ ساعتين, < 24h: منذ X س
 * - >= 24h: short date (dd/MM or dd/MM/yyyy for previous years)
 */
fun formatSeenRelativeShort(
    timestamp: Timestamp?,
    nowMs: Long,
    strings: ChatAndSessionStrings
): String {
    if (timestamp == null) return strings.seenNowLabel
    val seenMs = timestamp.toDate().time
    val diffSec = ((nowMs - seenMs) / 1000L).coerceAtLeast(0L)
    if (diffSec < 60L) return strings.seenNowLabel
    val diffMin = (diffSec / 60L).toInt()
    if (diffMin < 60) return strings.seenMinutesAgo(diffMin)
    val diffHours = diffMin / 60
    if (diffHours == 1) return strings.seenHourSingular
    if (diffHours == 2) return strings.seenTwoHours
    if (diffHours < 24) return strings.seenHoursAgo(diffHours)

    val seenCal = Calendar.getInstance().apply { timeInMillis = seenMs }
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val pattern = if (seenCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)) "dd/MM" else "dd/MM/yyyy"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(seenMs))
}
