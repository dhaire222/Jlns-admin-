package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AthleteProfile
import com.example.data.BadgeScope
import com.example.data.CallMode
import com.example.data.InAppThemePreset
import com.example.data.JlsnRole
import com.example.data.JlnsBadgeItem
import com.example.data.RemoteCapability
import com.example.data.RemoteControllerPolicy
import com.example.data.RemoteSession
import com.example.data.safePublicDisplayName
import com.example.data.safePublicHandle
import com.example.localization.AppLanguage
import com.example.localization.ExpandedHubStrings
import com.example.localization.expandedHubStringsFor
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.delay
import java.util.UUID

// ---------------- 1. Role-Scoped In-App Themes / Wraps Dialog ----------------

@Composable
fun InAppThemesDialog(
    selectedLanguage: AppLanguage,
    currentRole: JlsnRole,
    isTeamManager: Boolean,
    isVerifiedAdmin: Boolean,
    activeThemeKey: String,
    ownedThemeKeys: Set<String>,
    balanceJl: Long,
    onSelectOrPurchase: (preset: InAppThemePreset, isAlreadyOwned: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val visiblePresets = remember(currentRole, isTeamManager, isVerifiedAdmin) {
        InAppThemePreset.visibleForRole(currentRole, isTeamManager, isVerifiedAdmin)
    }
    var statusNote by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Palette, contentDescription = null, tint = StadiumGoldBright)
                Text(hx.themesTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(hx.themesSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (isVerifiedAdmin) {
                    Text(hx.themesAdminNote, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright)
                }
                statusNote?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = HeartRed, fontWeight = FontWeight.Bold)
                }
                LazyColumn(
                    modifier = Modifier.height(320.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visiblePresets, key = { it.key }) { preset ->
                        val owned = preset == InAppThemePreset.DEFAULT || ownedThemeKeys.contains(preset.key) || isVerifiedAdmin
                        val active = activeThemeKey.equals(preset.key, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(preset.cardHex),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) StadiumGoldBright else Color(preset.accentHex).copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .testTag("theme_item_${preset.key.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(preset.bgTopHex), Color(preset.bgBottomHex))
                                        )
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.accentHex))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = hx.themeName(preset),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                active -> hx.themesActiveBadge
                                                owned -> hx.themesOwnedBadge
                                                else -> "${preset.costJl} JL"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) StadiumGoldBright else Color(preset.accentHex)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (!owned && balanceJl < preset.costJl) {
                                            statusNote = hx.themesNoJlEnough
                                        } else {
                                            statusNote = null
                                            // Server mirror: balance deduction & ownership must run in a Firestore transaction.
                                            onSelectOrPurchase(preset, owned)
                                        }
                                    },
                                    enabled = !active,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = when {
                                            active -> hx.themesActiveBadge
                                            owned -> hx.themesApplyBtn
                                            else -> "${hx.themesBuyBtn} ${preset.costJl}"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(MaterialTheme.colorScheme.let { if (selectedLanguage == AppLanguage.AR) "إغلاق" else if (selectedLanguage == AppLanguage.FR) "Fermer" else "Close" })
            }
        }
    )
}

// ---------------- 2. Short-Lived In-App Remote Controller Screen ----------------

@Composable
fun RemoteControllerScreen(
    selectedLanguage: AppLanguage,
    currentUid: String,
    capability: RemoteCapability,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    var session by remember { mutableStateOf(RemoteSession()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var cardRot by remember { mutableFloatStateOf(0f) }

    // Foreground-only lightweight timer (zero background services, stops on dispose)
    LaunchedEffect(session.code, session.stopwatchRunning) {
        if (session.code.isBlank()) return@LaunchedEffect
        var lastTick = System.currentTimeMillis()
        while (true) {
            delay(250L)
            val cur = System.currentTimeMillis()
            val dt = (cur - lastTick).coerceAtLeast(0L)
            lastTick = cur
            nowMs = cur
            if (session.isExpired(cur)) {
                session = session.copy(stopwatchRunning = false)
                break
            }
            if (session.stopwatchRunning) {
                session = session.copy(stopwatchElapsedMs = session.stopwatchElapsedMs + dt)
            }
        }
    }

    val expired = session.code.isNotBlank() && session.isExpired(nowMs)
    val remainingSec = ((session.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
    val canStopwatch = capability == RemoteCapability.STOPWATCH_AND_3D_AVATAR || capability == RemoteCapability.FULL_ACCESS
    val canRotate = capability == RemoteCapability.CARD_DISPLAY_ONLY || canStopwatch
    val canTeamVoice = capability == RemoteCapability.TEAM_VOICE_AND_EVENTS || capability == RemoteCapability.FULL_ACCESS

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("remote_controller_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("remote_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Icon(Icons.Filled.SettingsRemote, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(hx.remoteTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(hx.remoteSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)

                if (capability == RemoteCapability.NONE) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = StadiumGold)
                            Text(hx.remoteNoAccessMsg, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    // Session code header card
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (session.code.isBlank() || expired) {
                                if (expired) {
                                    Text(hx.remoteExpiredMsg, color = HeartRed, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        val now = System.currentTimeMillis()
                                        // Server mirror: pair short-lived code inside Cloud Function with 10-min TTL.
                                        session = RemoteSession(
                                            code = RemoteControllerPolicy.generateShortCode(),
                                            ownerUid = currentUid,
                                            capability = capability,
                                            expiresAtMs = now + RemoteControllerPolicy.SESSION_TTL_MS
                                        )
                                        nowMs = now
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("remote_start_session_btn")
                                ) {
                                    Text(hx.remoteStartSession)
                                }
                            } else {
                                Text(hx.remoteCodeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = session.code,
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StadiumGoldBright
                                )
                                Text(
                                    text = "${remainingSec / 60}m ${remainingSec % 60}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LaneTeal
                                )
                                OutlinedButton(
                                    onClick = { session = RemoteSession() },
                                    modifier = Modifier.height(48.dp).testTag("remote_end_session_btn")
                                ) {
                                    Text(hx.remoteEndSession, color = HeartRed)
                                }
                            }
                        }
                    }

                    if (capability == RemoteCapability.READ_ONLY_MONITOR) {
                        Text(hx.remoteModReadOnlyNote, style = MaterialTheme.typography.labelMedium, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                    }

                    if (session.code.isNotBlank() && !expired) {
                        if (canStopwatch) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val secs = session.stopwatchElapsedMs / 1000.0
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.Timer, contentDescription = null, tint = StadiumGoldBright)
                                        Text(
                                            text = String.format("%.2fs", secs),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { session = session.copy(stopwatchRunning = !session.stopwatchRunning) },
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("remote_timer_toggle_btn")
                                        ) {
                                            Text(if (session.stopwatchRunning) hx.remoteStopTimer else hx.remoteStartTimer)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                session = session.copy(splitMarksMs = (listOf(session.stopwatchElapsedMs) + session.splitMarksMs).take(5))
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text(hx.remoteSplitTimer)
                                        }
                                        OutlinedButton(
                                            onClick = { session = session.copy(stopwatchRunning = false, stopwatchElapsedMs = 0L, splitMarksMs = emptyList()) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = hx.remoteResetTimer)
                                        }
                                    }
                                    if (session.splitMarksMs.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(session.splitMarksMs) { mark ->
                                                Surface(color = LaneTeal.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                                    Text(
                                                        text = String.format("%.2fs", mark / 1000.0),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = LaneTeal,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (canRotate) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { rotationY = cardRot; cameraDistance = 12f * density }
                                    .border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(hx.remoteRotateCard, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Button(
                                        onClick = { cardRot = (cardRot + 45f) % 360f },
                                        modifier = Modifier.height(48.dp).testTag("remote_rotate_card_btn")
                                    ) {
                                        Icon(Icons.Filled.RotateRight, contentDescription = hx.remoteRotateCard)
                                    }
                                }
                            }
                        }

                        if (canTeamVoice) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(hx.remoteTeamVoiceLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Switch(
                                        checked = session.teamVoiceActive,
                                        onCheckedChange = { session = session.copy(teamVoiceActive = it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- 3. Lightweight Voice & Video Call Screen ----------------

@Composable
fun VoiceVideoCallScreen(
    selectedLanguage: AppLanguage,
    targetProfile: AthleteProfile,
    initialMode: CallMode,
    videoAllowedByPolicy: Boolean,
    targetIsAdmin: Boolean,
    onHangUp: () -> Unit
) {
    BackHandler(onBack = onHangUp)
    val context = LocalContext.current
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }

    // Defense-in-depth: never render an active call UI targeting `jlns-admin`.
    if (targetIsAdmin) {
        AlertDialog(
            onDismissRequest = onHangUp,
            title = { Text(hx.callAudioBtn, fontWeight = FontWeight.Bold) },
            text = { Text(hx.callAdminBlockedMsg, color = HeartRed) },
            confirmButton = {
                Button(onClick = onHangUp, modifier = Modifier.height(48.dp)) { Text("OK") }
            }
        )
        return
    }

    var isMuted by remember { mutableStateOf(false) }
    var isVideoActive by remember { mutableStateOf(initialMode == CallMode.VIDEO && videoAllowedByPolicy) }
    var isFrontCamera by remember { mutableStateOf(true) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCamPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasMicPermission = result[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission
        hasCamPermission = result[Manifest.permission.CAMERA] == true || hasCamPermission
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
            if (isVideoActive && !hasCamPermission) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    LaunchedEffect(hasMicPermission) {
        if (!hasMicPermission) return@LaunchedEffect
        while (true) {
            delay(1000L)
            elapsedSec += 1L
        }
    }

    // Immediate resource cleanup when leaving call screen (zero background audio/video streams)
    DisposableEffect(Unit) {
        onDispose {
            isVideoActive = false
            isMuted = true
        }
    }

    Surface(
        color = Color(0xFF0A0D13),
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("voice_video_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hx.callConnectedLabel, style = MaterialTheme.typography.labelMedium, color = LaneTeal, fontWeight = FontWeight.Bold)
                Text(
                    text = targetProfile.safePublicDisplayName(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "@${targetProfile.safePublicHandle()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StadiumGoldBright
                )
                Text(
                    text = String.format("%02d:%02d", elapsedSec / 60, elapsedSec % 60),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White.copy(alpha = 0.85f)
                )
                if (!videoAllowedByPolicy && initialMode == CallMode.VIDEO) {
                    Text(hx.callModAudioOnlyMsg, style = MaterialTheme.typography.labelSmall, color = StadiumGold)
                }
            }

            // Lightweight avatar/video preview container (no heavy blur)
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                if (isVideoActive && hasCamPermission) LaneTeal.copy(alpha = 0.28f) else StadiumGold.copy(alpha = 0.22f),
                                Color(0xFF141822)
                            )
                        )
                    )
                    .border(2.dp, if (isMuted) HeartRed else StadiumGoldBright, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (isVideoActive && hasCamPermission) Icons.Filled.Videocam else Icons.Filled.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(54.dp)
                    )
                    if (isVideoActive && hasCamPermission) {
                        Text(
                            text = if (isFrontCamera) "Front" else "Rear",
                            style = MaterialTheme.typography.labelMedium,
                            color = LaneTeal
                        )
                    }
                    if (!hasMicPermission) {
                        Text(
                            text = hx.callPermissionMsg,
                            style = MaterialTheme.typography.labelSmall,
                            color = StadiumGold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (isMuted) HeartRed.copy(alpha = 0.25f) else Color(0xFF1D2430))
                        .testTag("call_mute_btn")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDescription = if (isMuted) hx.callUnmuteBtn else hx.callMuteBtn,
                        tint = Color.White
                    )
                }

                if (videoAllowedByPolicy) {
                    IconButton(
                        onClick = {
                            if (isVideoActive) isFrontCamera = !isFrontCamera
                            else {
                                isVideoActive = true
                                if (!hasCamPermission) permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                            }
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1D2430))
                            .testTag("call_flip_cam_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = hx.callFlipCameraBtn,
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { isVideoActive = false },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (!isVideoActive) StadiumGold.copy(alpha = 0.3f) else Color(0xFF1D2430))
                            .testTag("call_audio_only_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideocamOff,
                            contentDescription = hx.callAudioOnlyBtn,
                            tint = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = onHangUp,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(HeartRed)
                        .testTag("call_hangup_btn")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = hx.callEndBtn, tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

// ---------------- 4. Official Badge Showcase (Touch-Only Shine + Tap Info Dialog) ----------------

@Composable
fun BadgeShowcaseRow(
    selectedLanguage: AppLanguage,
    badges: List<JlnsBadgeItem>,
    targetUid: String,
    targetRole: JlsnRole,
    viewerIsVerifiedAdmin: Boolean,
    modifier: Modifier = Modifier
) {
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val visible = remember(badges, targetUid, targetRole, viewerIsVerifiedAdmin) {
        badges.filter { it.isVisibleTo(targetUid, targetRole, viewerIsVerifiedAdmin) }
    }
    var selectedBadge by remember { mutableStateOf<JlnsBadgeItem?>(null) }

    if (visible.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(hx.badgesShowcaseTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visible, key = { it.id }) { badge ->
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val accent = Color(badge.accentHex)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = if (pressed) 0.34f else 0.14f),
                    modifier = Modifier
                        .border(
                            width = if (pressed) 1.5.dp else 1.dp,
                            color = accent.copy(alpha = if (pressed) 1f else 0.65f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable(interactionSource = interaction, indication = null) { selectedBadge = badge }
                        .testTag("badge_chip_${badge.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (badge.archived) Icons.Filled.Archive else Icons.Filled.Verified,
                            contentDescription = badge.title,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(badge.title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                    }
                }
            }
        }
    }

    selectedBadge?.let { b ->
        AlertDialog(
            onDismissRequest = { selectedBadge = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(b.accentHex))
                    Text(b.title, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(b.description, style = MaterialTheme.typography.bodyMedium)
                    Text(hx.badgeDisplayOnlyNote, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedBadge = null }, modifier = Modifier.height(48.dp)) { Text("OK") }
            }
        )
    }
}

// ---------------- 5. Exclusive jlns-admin Badge Studio ----------------

@Composable
fun BadgeStudioDialog(
    selectedLanguage: AppLanguage,
    badges: List<JlnsBadgeItem>,
    targetMemberUid: String,
    isVerifiedAdmin: Boolean,
    onUpdateBadges: (List<JlnsBadgeItem>) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isVerifiedAdmin) return
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    var newTitle by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var newScope by remember { mutableStateOf(BadgeScope.COMMUNITY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(hx.badgeStudioTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it.take(36) },
                    label = { Text(hx.badgeNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newDesc,
                    onValueChange = { newDesc = it.take(120) },
                    label = { Text(hx.badgeDescHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BadgeScope.entries) { scope ->
                        FilterChip(
                            selected = newScope == scope,
                            onClick = { newScope = scope },
                            label = { Text(scope.key.replace("_", " "), maxLines = 1) }
                        )
                    }
                }
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            // Server mirror: exclusive jlns-admin write with mandatory adminReason & audit_logs entry.
                            val created = JlnsBadgeItem(
                                id = "b_${UUID.randomUUID().toString().take(6)}",
                                title = newTitle.trim(),
                                description = newDesc.trim().ifBlank { hx.badgeDisplayOnlyNote },
                                scope = newScope.key,
                                accentHex = when (newScope) {
                                    BadgeScope.COMMUNITY -> 0xFFFFA73BL
                                    BadgeScope.ATHLETICS -> 0xFFF2C14EL
                                    BadgeScope.TEAM_IDENTITY -> 0xFF3BA99CL
                                    BadgeScope.MODERATION_DISPLAY -> 0xFF66C7FFL
                                }
                            )
                            onUpdateBadges(listOf(created) + badges)
                            newTitle = ""
                            newDesc = ""
                        }
                    },
                    enabled = newTitle.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("badge_studio_create_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(hx.badgeCreateBtn)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(badges, key = { it.id }) { b ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = if (b.archived) "${b.title} [ARCH]" else b.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(b.accentHex)
                                    )
                                    Text(b.scope, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        val copy = b.copy(id = "b_${UUID.randomUUID().toString().take(6)}", title = "${b.title} Copy", archived = false)
                                        onUpdateBadges(listOf(copy) + badges)
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(hx.badgeCloneBtn, maxLines = 1)
                                    }
                                    TextButton(onClick = {
                                        onUpdateBadges(badges.map { if (it.id == b.id) it.copy(archived = !it.archived) else it })
                                    }) {
                                        Text(hx.badgeArchiveBtn, maxLines = 1)
                                    }
                                    TextButton(onClick = {
                                        onUpdateBadges(badges.map {
                                            if (it.id == b.id) it.copy(grantedUids = it.grantedUids + targetMemberUid, frozenUids = it.frozenUids - targetMemberUid)
                                            else it
                                        })
                                    }) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(hx.badgeGrantBtn, maxLines = 1)
                                    }
                                    TextButton(onClick = {
                                        onUpdateBadges(badges.map {
                                            if (it.id == b.id) it.copy(frozenUids = it.frozenUids + targetMemberUid)
                                            else it
                                        })
                                    }) {
                                        Text(hx.badgeFreezeBtn, color = HeartRed, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("OK") }
        }
    )
}
