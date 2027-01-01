package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.example.localization.ChatAndSessionStrings
import com.example.ui.theme.StadiumGold
import java.io.File

private val CamBg = Color(0xFF0F1115)
private val CamSurface = Color(0xFF181B22)
private val CamBorder = Color(0xFF262A34)
private val CamAccent = Color(0xFFFF6B2C)

/**
 * Direct in-app CameraX capture overlay for private DM chats:
 * - Runtime `CAMERA` permission check
 * - Front / Back camera switch
 * - Full-resolution original JPEG capture (`CAPTURE_MODE_MAXIMIZE_QUALITY`, zero compression/resize)
 * - View-limit selector: `"1"` (مرة واحدة) | `"2"` (مرتان) | `"forever"` (تبقى)
 */
@Composable
fun ChatDirectCameraOverlay(
    strings: ChatAndSessionStrings,
    cancelLabel: String,
    onSendCapturedPhoto: (uri: Uri, viewLimit: String) -> Unit,
    onDismiss: () -> Unit,
    onSendCapturedPhotoFile: ((uri: Uri, file: File?, viewLimit: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var useFrontCamera by remember { mutableStateOf(false) }
    var capturedFile by remember { mutableStateOf<File?>(null) }
    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedViewLimit by remember { mutableStateOf("1") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }

    fun discardCaptured() {
        capturedFile?.let { runCatching { it.delete() } }
        capturedFile = null
        capturedUri = null
    }

    BackHandler {
        if (capturedUri != null) {
            discardCaptured()
        } else {
            onDismiss()
        }
    }

    Surface(
        color = CamBg,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("chat_camera_overlay")
    ) {
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoCamera,
                    contentDescription = null,
                    tint = CamAccent,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = strings.cameraPermissionNeededMsg,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(cancelLabel)
                    }
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = CamAccent),
                        modifier = Modifier.height(48.dp).testTag("chat_camera_grant_perm_btn")
                    ) {
                        Text(strings.cameraCaptureBtn, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        } else if (capturedUri != null) {
            // Preview captured photo + choose view limit (1 / 2 / forever)
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CamSurface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { discardCaptured() },
                        modifier = Modifier.testTag("chat_camera_retake_top_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = strings.retakePhotoBtn, tint = Color.White)
                    }
                    Text(
                        text = strings.cameraPhotoBadge,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedViewLimit != "forever") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StadiumGold.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(14.dp))
                            Text(strings.cameraSecureNotice, style = MaterialTheme.typography.labelSmall, color = StadiumGold)
                        }
                    }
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
                            .data(capturedUri)
                            .size(Size.ORIGINAL)
                            .crossfade(true)
                            .build(),
                        contentDescription = strings.cameraPhotoBadge,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CamSurface)
                        .border(1.dp, CamBorder)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "1" to strings.viewLimitOnceLabel,
                            "2" to strings.viewLimitTwiceLabel,
                            "forever" to strings.viewLimitForeverLabel
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = selectedViewLimit == key,
                                onClick = { selectedViewLimit = key },
                                label = { Text(label, fontWeight = if (selectedViewLimit == key) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CamAccent.copy(alpha = 0.24f),
                                    selectedLabelColor = CamAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("camera_limit_chip_$key")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { discardCaptured() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("camera_retake_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.retakePhotoBtn)
                        }
                        Button(
                            onClick = {
                                val uri = capturedUri ?: return@Button
                                val file = capturedFile
                                val limit = selectedViewLimit
                                // Hand file ownership to caller so temp file stays alive until upload completes/retries.
                                capturedFile = null
                                capturedUri = null
                                if (onSendCapturedPhotoFile != null) {
                                    onSendCapturedPhotoFile(uri, file, limit)
                                } else {
                                    onSendCapturedPhoto(uri, limit)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CamAccent, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("camera_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.sendPhotoBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Live CameraX viewfinder with front/back toggle
            Box(modifier = Modifier.fillMaxSize()) {
                val previewView = remember {
                    PreviewView(context).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }
                }

                LaunchedEffect(useFrontCamera) {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    cameraProviderFuture.addListener({
                        runCatching {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                .build()
                            imageCaptureRef = capture
                            val selector = if (useFrontCamera) {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            } else {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                            errorMsg = null
                        }.onFailure {
                            errorMsg = strings.cameraCaptureErrorMsg
                        }
                    }, ContextCompat.getMainExecutor(context))
                }

                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("camera_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cameraCaptureBtn, tint = Color.White)
                    }
                    Text(
                        text = strings.cameraCaptureBtn,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        modifier = Modifier.testTag("camera_switch_btn")
                    ) {
                        Icon(Icons.Filled.Cameraswitch, contentDescription = strings.cameraSwitchBtn, tint = StadiumGold)
                    }
                }

                errorMsg?.let { err ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Text(err, color = Color.White, modifier = Modifier.padding(14.dp))
                    }
                }

                // Bottom shutter & quick limit hint
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            "1" to strings.viewLimitOnceLabel,
                            "2" to strings.viewLimitTwiceLabel,
                            "forever" to strings.viewLimitForeverLabel
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = selectedViewLimit == key,
                                onClick = { selectedViewLimit = key },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CamAccent.copy(alpha = 0.28f),
                                    selectedLabelColor = Color.White,
                                    labelColor = Color.White.copy(alpha = 0.8f)
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (isCapturing) return@Surface
                            val capture = imageCaptureRef ?: return@Surface
                            isCapturing = true
                            errorMsg = null
                            val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                            val photoFile = File.createTempFile("jlns_cam_", ".jpg", dir)
                            val opts = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                            capture.takePicture(
                                opts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        isCapturing = false
                                        val uri = runCatching {
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                photoFile
                                            )
                                        }.getOrNull()
                                        if (uri != null) {
                                            capturedFile = photoFile
                                            capturedUri = uri
                                        } else {
                                            runCatching { photoFile.delete() }
                                            errorMsg = strings.cameraCaptureErrorMsg
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                        runCatching { photoFile.delete() }
                                        errorMsg = strings.cameraCaptureErrorMsg
                                    }
                                }
                            )
                        },
                        shape = CircleShape,
                        color = CamAccent,
                        modifier = Modifier
                            .size(72.dp)
                            .border(4.dp, Color.White, CircleShape)
                            .testTag("camera_shutter_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = strings.cameraCaptureBtn,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
