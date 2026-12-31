package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AthleteProfile
import com.example.data.Conversation
import com.example.data.DirectMessage
import com.example.data.ReelItem
import com.example.data.ReelUploadPolicy
import com.example.data.SuperAdminPolicy
import com.example.data.isJlnsAdminTarget
import com.example.data.safePublicDisplayName
import com.example.localization.AppLanguage
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import java.io.ByteArrayOutputStream

data class SelectedReelVideo(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationSec: Int,
    val bitrateKbps: Int?,
    val thumbnailJpeg: ByteArray?
)

private fun inspectSelectedVideo(context: Context, uri: Uri): SelectedReelVideo? {
    val resolver = context.contentResolver
    var mimeType = resolver.getType(uri)?.trim()?.lowercase().orEmpty()
    var name = "reel.mp4"
    var sizeBytes = 0L
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) sizeBytes = c.getLong(sizeIdx)
            }
        }
    }
    if (sizeBytes <= 0L) {
        runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) sizeBytes = afd.length
            }
        }
    }
    if (mimeType.isBlank() || mimeType == "application/octet-stream") {
        val lowerName = name.lowercase()
        mimeType = when {
            lowerName.endsWith(".mp4") -> "video/mp4"
            lowerName.endsWith(".webm") -> "video/webm"
            else -> mimeType
        }
    }
    var durationSec = 0
    var bitrateKbps: Int? = null
    var thumbBytes: ByteArray? = null
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        durationSec = (durMs / 1000L).toInt().coerceAtLeast(1)
        val brBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
        if (brBps > 0L) bitrateKbps = (brBps / 1000L).toInt().coerceAtLeast(1)
        val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        if (frame != null) {
            val scale = (360f / frame.width.coerceAtLeast(1)).coerceAtMost(1f)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt(), (frame.height * scale).toInt(), true)
            } else {
                frame
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
            thumbBytes = out.toByteArray()
            if (scaled !== frame) scaled.recycle()
            frame.recycle()
        }
    } catch (_: Exception) {
        // Metadata unavailable; keep fallback duration check minimal
    } finally {
        runCatching { retriever.release() }
    }
    return SelectedReelVideo(
        uri = uri,
        displayName = name,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        durationSec = durationSec,
        bitrateKbps = bitrateKbps,
        thumbnailJpeg = thumbBytes
    )
}

/**
 * Zero-permission video upload dialog using Android Photo Picker (`PickVisualMedia.VideoOnly`).
 * Validates format (MP4/WebM), file size (<= 35MB), and duration before uploading to Firebase Storage.
 */
@Composable
fun ReelUploadDialog(
    language: AppLanguage,
    title: String,
    captionHint: String,
    publishLabel: String,
    cancelLabel: String,
    extendedDurationAllowed: Boolean,
    uploading: Boolean,
    uploadProgress: Float,
    uploadError: String?,
    onPublish: (SelectedReelVideo, caption: String, discipline: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var discipline by remember { mutableStateOf("SPRINT") }
    var selectedVideo by remember { mutableStateOf<SelectedReelVideo?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val pickVideoLabel = remember(language) {
        when (language) {
            AppLanguage.AR -> "اختيار فيديو قصير (MP4 / WebM)"
            AppLanguage.FR -> "Choisir une vidéo courte (MP4 / WebM)"
            AppLanguage.EN -> "Pick short video (MP4 / WebM)"
        }
    }
    val invalidFormatMsg = remember(language) {
        when (language) {
            AppLanguage.AR -> "الصيغة غير مدعومة. اختر فيديو بصيغة MP4 أو WebM."
            AppLanguage.FR -> "Format non supporté. Choisissez MP4 ou WebM."
            AppLanguage.EN -> "Unsupported format. Choose an MP4 or WebM video."
        }
    }
    val tooLargeMsg = remember(language) {
        when (language) {
            AppLanguage.AR -> "حجم الفيديو كبير جداً (الحد الأقصى 35 ميجابايت)."
            AppLanguage.FR -> "Fichier trop volumineux (max 35 Mo)."
            AppLanguage.EN -> "Video is too large (max 35 MB)."
        }
    }
    val maxSec = if (extendedDurationAllowed) ReelUploadPolicy.MAX_PAID_DURATION_SEC else ReelUploadPolicy.MAX_FREE_DURATION_SEC
    val tooLongMsg = remember(language, maxSec) {
        when (language) {
            AppLanguage.AR -> "مدة الفيديو أطول من المسموح ($maxSec ثانية)."
            AppLanguage.FR -> "Durée supérieure à la limite ($maxSec s)."
            AppLanguage.EN -> "Video exceeds max duration (${maxSec}s)."
        }
    }
    val uploadingMsg = remember(language) {
        when (language) {
            AppLanguage.AR -> "جاري رفع الفيديو…"
            AppLanguage.FR -> "Téléversement en cours…"
            AppLanguage.EN -> "Uploading video…"
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val info = inspectSelectedVideo(context, uri)
        if (info == null) {
            validationError = invalidFormatMsg
            selectedVideo = null
            return@rememberLauncherForActivityResult
        }
        when {
            !ReelUploadPolicy.isValidMime(info.mimeType) -> {
                validationError = invalidFormatMsg
                selectedVideo = null
            }
            info.sizeBytes > 0L && !ReelUploadPolicy.isValidSize(info.sizeBytes) -> {
                validationError = tooLargeMsg
                selectedVideo = null
            }
            !ReelUploadPolicy.isValidDuration(info.durationSec, extendedDurationAllowed) -> {
                validationError = tooLongMsg
                selectedVideo = null
            }
            else -> {
                validationError = null
                selectedVideo = info
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!uploading) onDismiss() },
        containerColor = Color(0xFF181B22),
        title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    enabled = !uploading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reel_pick_video_btn")
                ) {
                    Icon(Icons.Filled.VideoFile, contentDescription = null, tint = Color(0xFFFF6B2C), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = selectedVideo?.displayName ?: pickVideoLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color.White
                    )
                }

                selectedVideo?.let { info ->
                    val sizeMb = if (info.sizeBytes > 0L) String.format(java.util.Locale.US, "%.1f MB", info.sizeBytes / (1024f * 1024f)) else ""
                    Text(
                        text = listOfNotNull("${info.durationSec}s", sizeMb.takeIf { it.isNotBlank() }, info.bitrateKbps?.let { "$it kbps" }).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = LaneTeal
                    )
                }

                validationError?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = HeartRed)
                }
                uploadError?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = HeartRed)
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 300) caption = it },
                    label = { Text(captionHint) },
                    enabled = !uploading,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("reel_caption_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SPRINT", "HURDLES", "JUMPS").forEach { d ->
                        FilterChip(
                            selected = discipline == d,
                            enabled = !uploading,
                            onClick = { discipline = d },
                            label = { Text(d, maxLines = 1) }
                        )
                    }
                }

                if (uploading) {
                    Text(
                        text = "$uploadingMsg ${(uploadProgress * 100).toInt().coerceIn(0, 100)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = StadiumGold
                    )
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0f, 1f) },
                        color = Color(0xFFFF6B2C),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val vid = selectedVideo ?: return@Button
                    if (caption.trim().isNotBlank()) {
                        onPublish(vid, caption.trim(), discipline)
                    }
                },
                enabled = !uploading && selectedVideo != null && caption.trim().isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B2C), contentColor = Color.White),
                modifier = Modifier.testTag("reel_confirm_upload_btn")
            ) {
                Text(publishLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uploading) {
                Text(cancelLabel)
            }
        }
    )
}

/**
 * Internal Reel share picker (Direct Messages inside JLSN Track — zero external download links).
 * Respects `jlns-admin` direct-message protection block for non-admin accounts.
 */
@Composable
fun ReelSharePickerDialog(
    language: AppLanguage,
    reel: ReelItem,
    currentUserId: String,
    athletes: List<AthleteProfile>,
    conversations: List<Conversation>,
    adminUids: Set<String>,
    blockedUids: Set<String> = emptySet(),
    onSelectRecipient: (peerUid: String, peerName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val title = remember(language) {
        when (language) {
            AppLanguage.AR -> "مشاركة المقطع عبر الرسائل"
            AppLanguage.FR -> "Partager ce Reel par message"
            AppLanguage.EN -> "Share Reel via Messages"
        }
    }
    val searchHint = remember(language) {
        when (language) {
            AppLanguage.AR -> "ابحث بالاسم أو المعرّف…"
            AppLanguage.FR -> "Rechercher un profil…"
            AppLanguage.EN -> "Search profile…"
        }
    }
    val sendLabel = remember(language) {
        when (language) {
            AppLanguage.AR -> "إرسال"
            AppLanguage.FR -> "Envoyer"
            AppLanguage.EN -> "Send"
        }
    }
    val emptyLabel = remember(language) {
        when (language) {
            AppLanguage.AR -> "لا توجد حسابات مطابقة."
            AppLanguage.FR -> "Aucun profil trouvé."
            AppLanguage.EN -> "No matching profiles."
        }
    }
    val closeLabel = remember(language) {
        when (language) {
            AppLanguage.AR -> "إغلاق"
            AppLanguage.FR -> "Fermer"
            AppLanguage.EN -> "Close"
        }
    }

    val recipients = remember(athletes, conversations, currentUserId, adminUids, blockedUids, query) {
        val convPeerIds = conversations.flatMap { it.participantUids }.filter { it != currentUserId }.toSet()
        val mapped = athletes.filter { a ->
            val uid = a.userId.ifBlank { a.id }
            uid.isNotBlank() && uid != currentUserId &&
                !blockedUids.contains(uid) &&
                (currentUserId == SuperAdminPolicy.SUPER_ADMIN_UID || !isJlnsAdminTarget(a, uid, adminUids))
        }.sortedByDescending { convPeerIds.contains(it.userId.ifBlank { it.id }) }
        val q = query.trim().lowercase()
        if (q.isBlank()) mapped
        else mapped.filter { a ->
            a.safePublicDisplayName().lowercase().contains(q) || a.handle.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF181B22),
        title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = reel.caption.take(64),
                    style = MaterialTheme.typography.labelSmall,
                    color = StadiumGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(searchHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reel_share_search_input")
                )
                if (recipients.isEmpty()) {
                    Text(emptyLabel, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(recipients, key = { it.userId.ifBlank { it.id } }) { peer ->
                            val peerUid = peer.userId.ifBlank { peer.id }
                            val peerName = peer.safePublicDisplayName()
                            Surface(
                                color = Color(0xFF0F1115),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFF262A34)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectRecipient(peerUid, peerName) }
                                    .testTag("reel_share_recipient_$peerUid")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AthleteAvatar(
                                        name = peerName.ifBlank { "J" },
                                        avatarPreset = peer.avatarPreset,
                                        avatarBase64 = peer.avatarBase64,
                                        size = 38.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(peerName, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        if (peer.handle.isNotBlank()) {
                                            Text("@${peer.handle.removePrefix("@")}", color = Color.LightGray, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        }
                                    }
                                    Surface(color = Color(0xFFFF6B2C), shape = RoundedCornerShape(999.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = sendLabel, tint = Color.White, modifier = Modifier.size(13.dp))
                                            Text(sendLabel, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(closeLabel) }
        }
    )
}

/**
 * Preview card rendered inside Direct Messages when `msg.type == "reel"`.
 * Shows unavailable state cleanly if the referenced Reel was deleted or has no playable video URL.
 */
@Composable
fun SharedReelChatBubbleCard(
    message: DirectMessage,
    isUnavailable: Boolean,
    language: AppLanguage,
    onOpenReel: () -> Unit
) {
    val unavailableText = remember(language) {
        when (language) {
            AppLanguage.AR -> "هذا المقطع غير متاح أو تم حذفه"
            AppLanguage.FR -> "Ce Reel n'est plus disponible ou a été supprimé"
            AppLanguage.EN -> "This Reel is unavailable or has been deleted"
        }
    }
    val reelBadge = remember(language) {
        when (language) {
            AppLanguage.AR -> "مقطع Reel"
            AppLanguage.FR -> "Reel"
            AppLanguage.EN -> "Reel"
        }
    }

    if (isUnavailable || message.videoUrl.isNullOrBlank()) {
        Surface(
            color = Color(0xFF181B22),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0xFF262A34)),
            modifier = Modifier.fillMaxWidth().testTag("dm_reel_unavailable_${message.id}")
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.VideocamOff, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(20.dp))
                Text(
                    text = unavailableText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.LightGray
                )
            }
        }
    } else {
        Surface(
            color = Color(0xFF0F1115),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0xFFFF6B2C).copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenReel)
                .testTag("dm_reel_card_${message.id}")
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF262A34), Color(0xFF0F1115))
                            )
                        )
                ) {
                    if (!message.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = message.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    ) {
                        Text(
                            text = reelBadge,
                            color = StadiumGold,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFFFF6B2C).copy(alpha = 0.9f),
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.Center).size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = message.reelAuthorName?.takeIf { it.isNotBlank() } ?: "JLSN Athlete",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!message.reelCaption.isNullOrBlank()) {
                        Text(
                            text = message.reelCaption,
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
