package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.CoachPrivateVerification
import com.example.data.ImageUtils
import com.example.localization.LocalAppStrings
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import kotlinx.coroutines.launch

private enum class VerificationCaptureSlot {
    COACH_PORTRAIT,
    NATIONAL_ID
}

/**
 * Reusable capture component allowing the coach to take a live camera photo or pick from gallery
 * for both their personal portrait photo and their national ID card photo.
 */
@Composable
fun CoachIdentityPhotoSlots(
    coachPhotoBase64: String?,
    nationalIdPhotoBase64: String?,
    onCoachPhotoReady: (String) -> Unit,
    onNationalIdPhotoReady: (String) -> Unit,
    onMessage: (String) -> Unit,
    isBusy: Boolean
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingSlot by remember { mutableStateOf<VerificationCaptureSlot?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var processingSlot by remember { mutableStateOf<VerificationCaptureSlot?>(null) }

    fun handleCapturedUri(slot: VerificationCaptureSlot, uri: Uri) {
        scope.launch {
            processingSlot = slot
            val encoded = when (slot) {
                VerificationCaptureSlot.COACH_PORTRAIT ->
                    ImageUtils.compressAvatarToBase64(
                        context = context,
                        uri = uri,
                        targetSizePx = 512,
                        maxBase64Length = 320_000
                    )
                VerificationCaptureSlot.NATIONAL_ID ->
                    ImageUtils.compressDocumentToBase64(
                        context = context,
                        uri = uri,
                        maxDimension = 1080,
                        maxBase64Length = 420_000
                    )
            }
            processingSlot = null
            if (encoded != null) {
                when (slot) {
                    VerificationCaptureSlot.COACH_PORTRAIT -> onCoachPhotoReady(encoded)
                    VerificationCaptureSlot.NATIONAL_ID -> onNationalIdPhotoReady(encoded)
                }
            } else {
                onMessage(strings.photoTooLargeError)
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val slot = pendingSlot
        val uri = pendingCameraUri
        if (success && slot != null && uri != null) {
            handleCapturedUri(slot, uri)
        }
    }

    fun launchCameraFor(slot: VerificationCaptureSlot) {
        try {
            val prefix = if (slot == VerificationCaptureSlot.COACH_PORTRAIT) "coach_face" else "coach_id"
            val tempUri = ImageUtils.createCameraTempUri(context, prefix)
            pendingSlot = slot
            pendingCameraUri = tempUri
            takePictureLauncher.launch(tempUri)
        } catch (_: ActivityNotFoundException) {
            onMessage(strings.cameraPermissionDenied)
        } catch (_: Exception) {
            onMessage(strings.genericError)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val slot = pendingSlot
        if (granted && slot != null) {
            launchCameraFor(slot)
        } else {
            onMessage(strings.cameraPermissionDenied)
        }
    }

    fun requestCameraCapture(slot: VerificationCaptureSlot) {
        pendingSlot = slot
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            launchCameraFor(slot)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = pendingSlot
        if (uri != null && slot != null) {
            handleCapturedUri(slot, uri)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CaptureSlotCard(
            title = strings.coachPhotoStepTitle,
            hint = strings.coachPhotoStepHint,
            icon = Icons.Filled.Person,
            base64 = coachPhotoBase64,
            isPortraitSquare = true,
            isProcessing = processingSlot == VerificationCaptureSlot.COACH_PORTRAIT,
            isBusy = isBusy,
            cameraTag = "coach_photo_camera_btn",
            galleryTag = "coach_photo_gallery_btn",
            onCameraClick = { requestCameraCapture(VerificationCaptureSlot.COACH_PORTRAIT) },
            onGalleryClick = {
                pendingSlot = VerificationCaptureSlot.COACH_PORTRAIT
                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )

        CaptureSlotCard(
            title = strings.nationalIdStepTitle,
            hint = strings.nationalIdStepHint,
            icon = Icons.Filled.Badge,
            base64 = nationalIdPhotoBase64,
            isPortraitSquare = false,
            isProcessing = processingSlot == VerificationCaptureSlot.NATIONAL_ID,
            isBusy = isBusy,
            cameraTag = "coach_id_camera_btn",
            galleryTag = "coach_id_gallery_btn",
            onCameraClick = { requestCameraCapture(VerificationCaptureSlot.NATIONAL_ID) },
            onGalleryClick = {
                pendingSlot = VerificationCaptureSlot.NATIONAL_ID
                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )

        Surface(
            color = LaneTeal.copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LaneTeal.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = LaneTeal,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = strings.idPrivacyNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CaptureSlotCard(
    title: String,
    hint: String,
    icon: ImageVector,
    base64: String?,
    isPortraitSquare: Boolean,
    isProcessing: Boolean,
    isBusy: Boolean,
    cameraTag: String,
    galleryTag: String,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val decoded = remember(base64) { ImageUtils.decodeBase64Bytes(base64) }
    val attached = decoded != null

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (attached) LaneTeal else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (attached) Icons.Filled.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (attached) LaneTeal else StadiumGold,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (attached) strings.photoAttached else hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (attached) LaneTeal else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            } else if (decoded != null) {
                val request = remember(context, decoded) {
                    ImageRequest.Builder(context)
                        .data(decoded)
                        .crossfade(true)
                        .build()
                }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = request,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = if (isPortraitSquare) {
                            Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .border(2.dp, LaneTeal, CircleShape)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.6f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, LaneTeal, RoundedCornerShape(12.dp))
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCameraClick,
                    enabled = !isProcessing && !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(cameraTag)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.takePhotoCamera, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onGalleryClick,
                    enabled = !isProcessing && !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(galleryTag)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.chooseFromGalleryBtn, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun PrivateVerificationViewerDialog(
    docs: CoachPrivateVerification,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val faceBytes = remember(docs.coachPhotoBase64) { ImageUtils.decodeBase64Bytes(docs.coachPhotoBase64) }
    val idBytes = remember(docs.nationalIdPhotoBase64) { ImageUtils.decodeBase64Bytes(docs.nationalIdPhotoBase64) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(20.dp))
                Text(strings.privateDocsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(strings.coachPhotoStepTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (faceBytes != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(faceBytes).crossfade(true).build(),
                        contentDescription = strings.coachPhotoStepTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(132.dp)
                            .clip(CircleShape)
                            .border(2.dp, StadiumGold, CircleShape)
                    )
                }
                Text(strings.nationalIdStepTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (idBytes != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(idBytes).crossfade(true).build(),
                        contentDescription = strings.nationalIdStepTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.6f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, StadiumGold, RoundedCornerShape(12.dp))
                    )
                }
                // TODO(backend-security): Replace inline Base64 document preview with a
                // short-lived signed URL fetched from a private Cloud Storage bucket
                // (e.g., gs://<bucket>/coach_verifications/{uid}/) restricted by server-side
                // RBAC (owner + verified admin reviewer only). Trigger automatic deletion
                // of raw national ID images via a Cloud Function / Storage TTL policy once
                // the verification decision (APPROVED/REJECTED) is finalized.
                Surface(
                    color = LaneTeal.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.idPrivacyNotice}\n${com.example.localization.coachLifecycleStringsFor(strings.language).docRetentionViewerNote}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        }
    )
}
