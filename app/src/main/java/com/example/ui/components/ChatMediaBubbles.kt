package com.example.ui.components

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.example.data.DirectMessage
import com.example.data.VoiceNotePolicy
import com.example.localization.ChatAndSessionStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.StadiumGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val MediaAccent = Color(0xFFFF6B2C)
private val MediaBorder = Color(0xFF262A34)
private val MediaCard = Color(0xFF181B22)

/**
 * Play-only streaming voice note bubble:
 * - Play / Pause button + interactive progress slider ONLY
 * - Zero download, share, or save actions anywhere on this component
 * - Regenerates a fresh download URL from [storagePath] when the stored URL expires or fails.
 */
@Composable
fun ChatVoiceNoteBubble(
    messageId: String,
    audioUrl: String?,
    durationSec: Int,
    isMine: Boolean,
    strings: ChatAndSessionStrings,
    modifier: Modifier = Modifier,
    storagePath: String? = null,
    uploadState: String = "sent",
    uploadProgress: Int = 0,
    uploadError: String? = null,
    onRetryUpload: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val playback by ChatAudioPlayerManager.state.collectAsStateWithLifecycle()
    val isActive = playback.activeMessageId == messageId
    val isPlaying = isActive && playback.isPlaying
    val isBuffering = isActive && playback.isBuffering
    val hasPlaybackError = playback.errorMessageId == messageId
    val hasSource = !audioUrl.isNullOrBlank() || !storagePath.isNullOrBlank()
    val isUploading = uploadState == "uploading"
    val isUploadFailed = uploadState == "failed"

    val fallbackMs = (durationSec.coerceAtLeast(1)) * 1000
    val totalMs = if (isActive && playback.durationMs > 0) playback.durationMs else fallbackMs
    val currentMs = if (isActive) playback.positionMs.coerceIn(0, totalMs) else 0
    val displayedSec = if (isActive && (isPlaying || currentMs > 0)) currentMs / 1000 else durationSec.coerceAtLeast(1)

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            ChatAudioPlayerManager.pollProgress()
            delay(180L)
        }
    }

    val fg = if (isMine) MaterialTheme.colorScheme.onPrimary else Color.White
    val subFg = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f) else Color(0xFF9EA5B4)
    val accent = if (isMine) Color.White else MediaAccent

    Column(
        modifier = modifier
            .widthIn(min = 196.dp, max = 252.dp)
            .testTag("voice_bubble_$messageId"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    if (isUploadFailed) {
                        onRetryUpload?.invoke()
                    } else if (!isUploading && hasSource) {
                        ChatAudioPlayerManager.togglePlay(
                            context = context,
                            messageId = messageId,
                            audioUrl = audioUrl.orEmpty(),
                            fallbackDurationSec = durationSec.coerceAtLeast(1),
                            storagePath = storagePath
                        )
                    }
                },
                enabled = isUploadFailed && onRetryUpload != null || (!isUploading && hasSource),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_play_btn_$messageId")
            ) {
                when {
                    isUploading || isBuffering -> {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    isUploadFailed -> {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(HeartRed.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = strings.retryUploadBtn,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isMine) Color.Black.copy(alpha = 0.2f) else MediaAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = strings.voiceStreamOnlyLabel,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Slider(
                    value = when {
                        isUploading -> (uploadProgress.coerceIn(0, 100) / 100f)
                        totalMs > 0 -> currentMs.toFloat() / totalMs.toFloat()
                        else -> 0f
                    },
                    onValueChange = { fraction ->
                        if (!isUploading && !isUploadFailed && isActive && totalMs > 0) {
                            ChatAudioPlayerManager.seekTo(messageId, (fraction * totalMs).toInt())
                        }
                    },
                    enabled = !isUploading && !isUploadFailed && hasSource && isActive,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = fg.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = subFg, modifier = Modifier.size(12.dp))
                        Text(
                            text = VoiceNotePolicy.formatTimer(displayedSec),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                    Text(
                        text = when {
                            isUploading -> strings.uploadProgressLabel(uploadProgress)
                            isUploadFailed -> strings.retryUploadBtn
                            else -> strings.voiceStreamOnlyLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUploadFailed) HeartRed else subFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        when {
            isUploadFailed && !uploadError.isNullOrBlank() -> {
                Text(
                    text = uploadError,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) Color.White.copy(alpha = 0.92f) else HeartRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            !isUploading && (hasPlaybackError || !hasSource) -> {
                val detail = if (hasPlaybackError) playback.errorDetail?.takeIf { it.isNotBlank() } else null
                Text(
                    text = if (detail != null) "${strings.voicePlaybackErrorMsg} ($detail)" else strings.voicePlaybackErrorMsg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) Color.White.copy(alpha = 0.9f) else StadiumGold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Original-resolution chat image bubble for `type == "image"` or `[JLNS_MEDIA:...]` messages.
 * Displays the real image (or local preview while uploading with `%` progress) and automatically
 * regenerates a fresh Firebase Storage URL from [storagePath] if loading fails.
 */
@Composable
fun ChatImageBubble(
    imageUrl: String?,
    isMine: Boolean,
    strings: ChatAndSessionStrings,
    onOpenFullScreen: (String) -> Unit,
    modifier: Modifier = Modifier,
    storagePath: String? = null,
    localPreviewUri: String? = null,
    uploadState: String = "sent",
    uploadProgress: Int = 0,
    uploadError: String? = null,
    onRetryUpload: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cleanUrl = imageUrl?.trim().orEmpty()
    val cleanPath = storagePath?.trim().orEmpty()
    var resolvedUrl by remember(cleanUrl, cleanPath, localPreviewUri) {
        mutableStateOf(
            when {
                !localPreviewUri.isNullOrBlank() -> localPreviewUri.trim()
                cleanUrl.isNotBlank() -> cleanUrl
                else -> ""
            }
        )
    }
    var triedFreshUrl by remember(cleanUrl, cleanPath) { mutableStateOf(false) }

    LaunchedEffect(cleanUrl, cleanPath, localPreviewUri) {
        if (resolvedUrl.isBlank() && cleanPath.isNotBlank() && !triedFreshUrl) {
            triedFreshUrl = true
            ChatMediaStorageHelper.resolveFreshDownloadUrl(cleanPath, null)
                .onSuccess { fresh -> resolvedUrl = fresh }
        }
    }

    val isUploading = uploadState == "uploading"
    val isUploadFailed = uploadState == "failed"

    if (resolvedUrl.isBlank() && !isUploading && !isUploadFailed) {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (isMine) Color.Black.copy(alpha = 0.18f) else MediaCard)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Photo,
                contentDescription = strings.tapToViewPhotoLabel,
                tint = if (isMine) Color.White else StadiumGold,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = strings.imageLoadFailedMsg,
                style = MaterialTheme.typography.bodySmall,
                color = if (isMine) Color.White else Color.White.copy(alpha = 0.85f)
            )
        }
        return
    }

    Box(
        modifier = modifier
            .widthIn(min = 160.dp, max = 248.dp)
            .heightIn(min = 140.dp, max = 300.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(enabled = !isUploading && !isUploadFailed && resolvedUrl.isNotBlank()) {
                onOpenFullScreen(resolvedUrl)
            }
            .testTag("chat_image_bubble"),
        contentAlignment = Alignment.Center
    ) {
        if (resolvedUrl.isNotBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(resolvedUrl)
                    .size(Size.ORIGINAL)
                    .crossfade(true)
                    .build(),
                contentDescription = strings.tapToViewPhotoLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = MediaAccent)
                    }
                },
                error = {
                    LaunchedEffect(resolvedUrl, cleanPath, triedFreshUrl) {
                        if (!isUploading && cleanPath.isNotBlank() && !triedFreshUrl) {
                            triedFreshUrl = true
                            ChatMediaStorageHelper.resolveFreshDownloadUrl(cleanPath, null)
                                .onSuccess { fresh -> resolvedUrl = fresh }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(strings.imageLoadFailedMsg, style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center)
                        if (cleanPath.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        ChatMediaStorageHelper.resolveFreshDownloadUrl(cleanPath, null)
                                            .onSuccess { fresh -> resolvedUrl = fresh }
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = strings.retryUploadBtn, tint = StadiumGold)
                            }
                        }
                    }
                }
            )
        }

        if (isUploading) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(strokeWidth = 3.dp, color = MediaAccent)
                    Text(
                        text = strings.uploadProgressLabel(uploadProgress),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        } else if (isUploadFailed) {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = uploadError?.takeIf { it.isNotBlank() } ?: strings.uploadFailedMsg,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (onRetryUpload != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        onClick = onRetryUpload,
                        color = MediaAccent,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(strings.retryUploadBtn, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Direct camera image bubble supporting `"1"` (once), `"2"` (twice), and `"forever"` (keep).
 * - Sender views never decrement the receiver's view allowance.
 * - Receiver limited photos open in a `FLAG_SECURE` dialog with zero save/share buttons and
 *   flip to "تمت المشاهدة / انتهت مرات المشاهدة" once exhausted.
 */
@Composable
fun ChatCameraImageBubble(
    message: DirectMessage,
    isMine: Boolean,
    currentUserId: String,
    strings: ChatAndSessionStrings,
    onOpenSecureViewer: (url: String, isLimited: Boolean) -> Unit,
    onOpenNormalViewer: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val limit = message.numericViewLimit()
    val url = message.imageUrl?.trim().orEmpty()
    val storagePath = message.storagePath?.trim().orEmpty()

    if (limit == null) {
        // "forever" camera image behaves like an original-quality image with a subtle camera badge
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoCamera,
                    contentDescription = null,
                    tint = if (isMine) Color.White.copy(alpha = 0.88f) else StadiumGold,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${strings.cameraPhotoBadge} • ${strings.viewLimitForeverLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) Color.White.copy(alpha = 0.88f) else StadiumGold
                )
            }
            ChatImageBubble(
                imageUrl = url,
                storagePath = storagePath.ifBlank { null },
                isMine = isMine,
                strings = strings,
                onOpenFullScreen = onOpenNormalViewer
            )
        }
        return
    }

    val receiverViews = message.receiverViewCount(currentUserId)
    val totalPeerViews = message.totalPeerViews()
    val isExhaustedForReceiver = !isMine && receiverViews >= limit
    val isExhaustedForSender = isMine && totalPeerViews >= limit
    val remaining = (limit - receiverViews).coerceAtLeast(0)

    val limitLabel = if (limit == 1) strings.viewLimitOnceLabel else strings.viewLimitTwiceLabel
    val cardBg = when {
        isExhaustedForReceiver -> Color.Black.copy(alpha = 0.25f)
        isMine -> Color.Black.copy(alpha = 0.22f)
        else -> MediaCard
    }
    val accentColor = when {
        isExhaustedForReceiver -> Color(0xFF9EA5B4)
        else -> StadiumGold
    }

    val hasAnySource = url.isNotBlank() || storagePath.isNotBlank()
    val canOpen = hasAnySource && (isMine || !isExhaustedForReceiver)
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .widthIn(min = 188.dp, max = 248.dp)
            .border(1.dp, accentColor.copy(alpha = if (isExhaustedForReceiver) 0.25f else 0.55f), RoundedCornerShape(14.dp))
            .clickable(enabled = canOpen) {
                if (url.isNotBlank()) {
                    onOpenSecureViewer(url, true)
                } else if (storagePath.isNotBlank()) {
                    scope.launch {
                        ChatMediaStorageHelper.resolveFreshDownloadUrl(storagePath, null)
                            .onSuccess { fresh -> onOpenSecureViewer(fresh, true) }
                    }
                }
            }
            .testTag("camera_image_card_${message.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isExhaustedForReceiver || isExhaustedForSender) {
                        Icons.Filled.VisibilityOff
                    } else {
                        Icons.Filled.Visibility
                    },
                    contentDescription = strings.cameraPhotoBadge,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = when {
                        isExhaustedForReceiver -> strings.cameraExpiredLabel
                        isMine -> "${strings.cameraPhotoBadge} ($limitLabel)"
                        else -> "${strings.cameraPhotoBadge} • $limitLabel"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isExhaustedForReceiver) Color(0xFFB5BAC6) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isExhaustedForReceiver -> strings.cameraAlreadyViewedLabel
                        isMine -> strings.cameraOpenedCountLabel(totalPeerViews.coerceAtMost(limit), limit)
                        else -> "${strings.tapToViewPhotoLabel} • ${strings.cameraViewsRemainingLabel(remaining)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isExhaustedForReceiver) Color(0xFF8C94A4) else accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Full-screen image preview dialog with pinch-to-zoom.
 * When [secureMode] is true (for 1-view / 2-view camera images), applies `FLAG_SECURE` directly
 * on the Dialog window and shows zero save/download/share buttons.
 */
@Composable
fun ChatImageFullScreenViewer(
    imageUrl: String,
    secureMode: Boolean,
    strings: ChatAndSessionStrings,
    onDismiss: () -> Unit,
    storagePath: String? = null
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var activeUrl by remember(imageUrl) { mutableStateOf(imageUrl.trim()) }
    var retriedFresh by remember(imageUrl, storagePath) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow, secureMode) {
            if (secureMode) {
                SecureFlagGuard.acquire(dialogWindow)
            }
            onDispose {
                if (secureMode) {
                    SecureFlagGuard.release(dialogWindow)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(1f, 4f)
                        scale = next
                        offset = if (next > 1f) {
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-600f, 600f),
                                y = (offset.y + pan.y).coerceIn(-900f, 900f)
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                }
                .testTag("chat_image_fullscreen_viewer")
        ) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(activeUrl)
                    .size(Size.ORIGINAL)
                    .crossfade(true)
                    .build(),
                contentDescription = strings.tapToViewPhotoLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    ),
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MediaAccent)
                    }
                },
                error = {
                    LaunchedEffect(activeUrl, storagePath, retriedFresh) {
                        if (!storagePath.isNullOrBlank() && !retriedFresh) {
                            retriedFresh = true
                            ChatMediaStorageHelper.resolveFreshDownloadUrl(storagePath, null)
                                .onSuccess { fresh -> activeUrl = fresh }
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(strings.imageLoadFailedMsg, color = Color.White)
                    }
                }
            )

            // Top bar: close button + secure badge (NO save, NO download, NO share!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("chat_image_viewer_close_btn")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = strings.tapToViewPhotoLabel, tint = Color.White)
                }
                Spacer(Modifier.width(6.dp))
                if (secureMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(StadiumGold.copy(alpha = 0.18f))
                            .border(1.dp, MediaBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = strings.cameraSecureNotice,
                            style = MaterialTheme.typography.labelMedium,
                            color = StadiumGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
