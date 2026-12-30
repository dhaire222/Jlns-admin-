package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.localization.AppLanguage
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StoryGradientEnd
import com.example.ui.theme.StoryGradientStart

/**
 * Lightweight single-active-player video viewport backed by Media3 ExoPlayer.
 * - Instantiates ExoPlayer ONLY when [isActive] is true, [videoUrl] is valid, and not unavailable.
 * - Auto-plays muted by default, toggles audio immediately via [isMuted].
 * - Pauses on lifecycle ON_PAUSE/ON_STOP and releases cleanly when scrolled off, unavailable, or dismissed.
 * - Distinguishes deleted/unavailable clips (no Retry) from transient network errors (with Retry).
 * - Exposes zero download controls.
 */
@OptIn(UnstableApi::class)
@Composable
fun ReelVideoPlayerBox(
    reelId: String,
    videoUrl: String?,
    thumbnailUrl: String?,
    isActive: Boolean,
    isMuted: Boolean,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    isUnavailable: Boolean = false,
    onRequestActivate: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cleanUrl = videoUrl?.trim().orEmpty()
    val hasValidUrl = cleanUrl.startsWith("https://") ||
        cleanUrl.startsWith("http://") ||
        cleanUrl.startsWith("content://")

    var userPaused by remember(reelId, isActive) { mutableStateOf(false) }
    var retryToken by remember(reelId) { mutableIntStateOf(0) }
    var isBuffering by remember(reelId, isActive, retryToken) { mutableStateOf(false) }
    var playbackError by remember(reelId, isActive, retryToken) { mutableStateOf<String?>(null) }
    var isPermanentlyUnavailable by remember(reelId, cleanUrl, isUnavailable, retryToken) {
        mutableStateOf(isUnavailable || !hasValidUrl)
    }

    LaunchedEffect(isUnavailable, hasValidUrl) {
        if (isUnavailable || !hasValidUrl) {
            isPermanentlyUnavailable = true
            playbackError = null
            isBuffering = false
        }
    }

    val errorCopy = remember(language) {
        when (language) {
            AppLanguage.AR -> "تعذّر تحميل الفيديو. تحقق من الشبكة وحاول مجدداً."
            AppLanguage.FR -> "Impossible de lire la vidéo. Vérifiez votre connexion."
            AppLanguage.EN -> "Failed to load video. Check your connection and retry."
        }
    }
    val retryLabel = remember(language) {
        when (language) {
            AppLanguage.AR -> "إعادة المحاولة"
            AppLanguage.FR -> "Réessayer"
            AppLanguage.EN -> "Retry"
        }
    }
    val unavailableCopy = remember(language) {
        when (language) {
            AppLanguage.AR -> "هذا المقطع غير متاح أو تم حذفه"
            AppLanguage.FR -> "Ce Reel n'est plus disponible ou a été supprimé"
            AppLanguage.EN -> "This Reel is unavailable or has been deleted"
        }
    }

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    listOf(
                        StoryGradientStart.copy(alpha = if (isActive && !isPermanentlyUnavailable) 0.42f else 0.24f),
                        Color(0xFF0F1115),
                        StoryGradientEnd.copy(alpha = if (isActive && !isPermanentlyUnavailable) 0.30f else 0.16f)
                    )
                )
            )
    ) {
        if (!isPermanentlyUnavailable && !thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isPermanentlyUnavailable) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(16.dp)
                    .testTag("reel_unavailable_state_$reelId"),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.VideocamOff,
                    contentDescription = unavailableCopy,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = unavailableCopy,
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else if (isActive && hasValidUrl) {
            val exoPlayer = remember(context, cleanUrl, retryToken) {
                ExoPlayer.Builder(context).build().apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    volume = if (isMuted) 0f else 1f
                    setMediaItem(MediaItem.fromUri(Uri.parse(cleanUrl)))
                    prepare()
                    playWhenReady = !userPaused
                }
            }

            LaunchedEffect(exoPlayer, isMuted) {
                exoPlayer.volume = if (isMuted) 0f else 1f
            }

            LaunchedEffect(exoPlayer, userPaused) {
                exoPlayer.playWhenReady = !userPaused
            }

            DisposableEffect(exoPlayer, lifecycleOwner) {
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        isBuffering = playbackState == Player.STATE_BUFFERING
                        if (playbackState == Player.STATE_READY) {
                            playbackError = null
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        isBuffering = false
                        val httpCode = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                        val isMissing = error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
                            (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                                httpCode in setOf(403, 404, 410))
                        if (isMissing) {
                            exoPlayer.stop()
                            playbackError = null
                            isPermanentlyUnavailable = true
                        } else {
                            playbackError = errorCopy
                        }
                    }
                }
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                        Lifecycle.Event.ON_RESUME -> if (!userPaused && playbackError == null && !isPermanentlyUnavailable) {
                            exoPlayer.playWhenReady = true
                        }
                        else -> Unit
                    }
                }
                exoPlayer.addListener(listener)
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    exoPlayer.removeListener(listener)
                    exoPlayer.stop()
                    exoPlayer.release()
                }
            }

            if (playbackError == null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false // Zero download/overflow controls
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { userPaused = !userPaused }
                        .testTag("reel_video_surface_$reelId")
                )
            }

            if (isBuffering && playbackError == null) {
                CircularProgressIndicator(
                    color = StadiumGold,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                )
            }

            if (userPaused && playbackError == null && !isBuffering) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp)
                        .clickable { userPaused = false }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            } else if (!userPaused && playbackError == null && !isBuffering) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp)
                        .clickable { userPaused = true }
                        .testTag("reel_pause_hit_$reelId")
                )
            }

            playbackError?.let { err ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(16.dp)
                        .testTag("reel_error_state_$reelId"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF6B2C),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = err,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
                    )
                    Button(
                        onClick = {
                            playbackError = null
                            isBuffering = true
                            userPaused = false
                            retryToken++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B2C), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("reel_retry_btn_$reelId")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(retryLabel, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        } else {
            // Inactive playable card: lightweight thumbnail + play button (zero ExoPlayer RAM used)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable(onClick = onRequestActivate),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = CircleShape,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        }
    }
}
