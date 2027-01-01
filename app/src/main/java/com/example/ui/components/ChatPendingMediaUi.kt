package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.example.data.MessageReplyRef
import com.example.localization.ChatAndSessionStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.StadiumGold
import java.io.File

/**
 * Local optimistic state for an in-flight or failed chat media upload
 * (`image`, `camera_image`, or `audio`).
 */
data class PendingChatMedia(
    val localId: String,
    val messageType: String,
    val previewLabel: String,
    val localUri: Uri? = null,
    val localFile: File? = null,
    val durationSec: Int = 0,
    val viewLimit: String = "forever",
    val replyTo: MessageReplyRef? = null,
    val progressPercent: Int = 0,
    val status: String = "uploading", // "uploading" | "failed"
    val errorMessage: String? = null,
    val uploadedUrl: String? = null,
    val uploadedStoragePath: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Gallery photo preview overlay ensuring Preview & Send buttons are ALWAYS interactive
 * immediately after selecting an image from the Android Photo Picker.
 */
@Composable
fun GalleryPhotoPreviewDialog(
    photoUri: Uri,
    strings: ChatAndSessionStrings,
    onSend: (Uri) -> Unit,
    onChangePhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F1115))
                .testTag("gallery_photo_preview_dialog")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF181B22))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("gallery_preview_close_btn")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = strings.dismissBtn, tint = Color.White)
                }
                Text(
                    text = strings.photoPreviewTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photoUri)
                        .size(Size.ORIGINAL)
                        .crossfade(true)
                        .build(),
                    contentDescription = strings.photoPreviewTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF181B22))
                    .border(1.dp, Color(0xFF262A34))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onChangePhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("gallery_preview_change_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.retakePhotoBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { onSend(photoUri) },
                    enabled = true,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF6B2C),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("gallery_preview_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.sendPhotoBtn, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Optimistic chat bubble rendered immediately while uploading media or when an upload fails.
 */
@Composable
fun PendingChatMediaBubbleRow(
    item: PendingChatMedia,
    strings: ChatAndSessionStrings,
    onRetry: (PendingChatMedia) -> Unit,
    onDismiss: (PendingChatMedia) -> Unit
) {
    val isFailed = item.status == "failed"
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = 18.dp,
        bottomEnd = 4.dp
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_media_${item.localId}"),
        horizontalAlignment = Alignment.End
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.End
        ) {
            if (isFailed) {
                IconButton(
                    onClick = { onDismiss(item) },
                    modifier = Modifier.size(48.dp).testTag("pending_media_dismiss_${item.localId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.dismissBtn,
                        tint = HeartRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = bubbleShape,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .then(
                        if (isFailed) Modifier.border(1.dp, HeartRed.copy(alpha = 0.85f), bubbleShape)
                        else Modifier
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    if (item.messageType == "audio") {
                        ChatVoiceNoteBubble(
                            messageId = item.localId,
                            audioUrl = item.uploadedUrl,
                            storagePath = item.uploadedStoragePath,
                            durationSec = item.durationSec.coerceAtLeast(1),
                            isMine = true,
                            strings = strings,
                            uploadState = item.status,
                            uploadProgress = item.progressPercent,
                            uploadError = item.errorMessage,
                            onRetryUpload = { onRetry(item) }
                        )
                    } else {
                        if (item.messageType == "camera_image") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(bottom = 4.dp)
                            ) {
                                Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                val limitLabel = when (item.viewLimit) {
                                    "1" -> strings.viewLimitOnceLabel
                                    "2" -> strings.viewLimitTwiceLabel
                                    else -> strings.viewLimitForeverLabel
                                }
                                Text(
                                    text = "${strings.cameraPhotoBadge} • $limitLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                        ChatImageBubble(
                            imageUrl = item.uploadedUrl,
                            storagePath = item.uploadedStoragePath,
                            localPreviewUri = item.localUri?.toString(),
                            isMine = true,
                            strings = strings,
                            onOpenFullScreen = {},
                            uploadState = item.status,
                            uploadProgress = item.progressPercent,
                            uploadError = item.errorMessage,
                            onRetryUpload = { onRetry(item) }
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (isFailed) strings.retryUploadBtn else strings.uploadProgressLabel(item.progressPercent),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFailed) StadiumGold else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
