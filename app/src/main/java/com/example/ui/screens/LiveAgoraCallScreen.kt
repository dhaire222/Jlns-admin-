package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.agora.AgoraCallConfig
import com.example.agora.AgoraCallManager
import com.example.agora.AgoraConnectionState
import com.example.agora.AgoraTokenClient
import com.example.agora.TokenFetchError
import com.example.agora.TokenFetchResult
import com.example.data.AthleteProfile
import com.example.data.CallMode
import com.example.data.CallScope
import com.example.data.CallSessionDoc
import com.example.data.CallSignalStatus
import com.example.data.CallsRepository
import com.example.data.safePublicDisplayName
import com.example.localization.AppLanguage
import com.example.localization.callStringsFor
import com.example.localization.expandedHubStringsFor
import com.example.ui.components.AddCallParticipantDialog
import com.example.ui.components.AgoraVideoTile
import com.example.ui.components.JlsnAppLogo
import com.example.ui.components.SecureFlagGuard
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CallCleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private val CallDarkBg = Color(0xFF0F1115)
private val CallCardBg = Color(0xFF181B22)
private val CallStroke = Color(0xFF262A34)
private val CallOrange = Color(0xFFFF6B2C)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Full real Agora Voice & Video Call screen for 1-to-1, Group, and Team calls.
 *
 * Security safeguards:
 * - Enables WindowManager.LayoutParams.FLAG_SECURE while mounted (prevents screenshots & screen recording).
 * - Clears FLAG_SECURE automatically on dispose.
 * - Zero recording buttons or local/cloud recording APIs.
 * - Never fakes connected state on missing token server, network error, or permission denial.
 */
@Composable
fun LiveAgoraCallScreen(
    selectedLanguage: AppLanguage,
    targetProfile: AthleteProfile,
    initialMode: CallMode,
    videoAllowedByPolicy: Boolean,
    targetIsAdmin: Boolean,
    callDoc: CallSessionDoc? = null,
    currentUid: String = "",
    callsRepository: CallsRepository? = null,
    allMembers: List<AthleteProfile> = emptyList(),
    adminUids: Set<String> = emptySet(),
    blockedUids: Set<String> = emptySet(),
    onHangUp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val cs = remember(selectedLanguage) { callStringsFor(selectedLanguage) }

    // Enable FLAG_SECURE via reference-counted guard so closing a call inside Messages/Reels
    // never strips protection from the parent screen or touches AudioManager.
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        SecureFlagGuard.acquire(window)
        onDispose {
            SecureFlagGuard.release(window)
        }
    }

    // Defense-in-depth: never render an active call UI targeting `jlns-admin`.
    if (targetIsAdmin) {
        AlertDialog(
            onDismissRequest = onHangUp,
            containerColor = CallCardBg,
            title = { Text(hx.callAudioBtn, color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text(hx.callAdminBlockedMsg, color = HeartRed) },
            confirmButton = {
                Button(onClick = onHangUp, modifier = Modifier.height(48.dp)) { Text("OK") }
            }
        )
        return
    }

    val manager = remember(context) { AgoraCallManager(context) }
    val agoraState by manager.state.collectAsState()

    // Live Firestore signaling observation for this call
    var liveCallDoc by remember(callDoc?.callId) { mutableStateOf(callDoc) }
    var signalingErrorDetail by remember(callDoc?.callId) { mutableStateOf<String?>(null) }
    LaunchedEffect(callDoc?.callId, callsRepository) {
        val cid = callDoc?.callId.orEmpty()
        if (cid.isBlank() || callsRepository == null) return@LaunchedEffect
        callsRepository.observeCall(
            callId = cid,
            onError = { errDetail -> signalingErrorDetail = errDetail }
        ).collect { updated ->
            if (updated != null) {
                signalingErrorDetail = null
                liveCallDoc = updated
                if (updated.status == CallSignalStatus.ENDED || updated.status == CallSignalStatus.REJECTED) {
                    delay(600L)
                    manager.release()
                    onHangUp()
                }
            }
        }
    }

    val wantsVideo = initialMode == CallMode.VIDEO && videoAllowedByPolicy
    val activeChannelName = remember(callDoc, targetProfile, currentUid) {
        callDoc?.channelName?.takeIf { it.isNotBlank() }
            ?: AgoraCallConfig.buildChannelName(
                "direct",
                listOf(currentUid, targetProfile.userId.ifBlank { targetProfile.id }).sorted().joinToString("_")
            )
    }
    val localAgoraUid = remember(currentUid) { AgoraCallConfig.agoraUidFor(currentUid) }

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
    var permissionDeniedExplicitly by remember { mutableStateOf(false) }
    var fetchErrorMessage by remember { mutableStateOf<String?>(null) }
    var isFetchingToken by remember { mutableStateOf(false) }
    var joinAttempt by remember { mutableIntStateOf(0) }
    var isFrontCamera by remember { mutableStateOf(true) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var activeTokenExpiresInSec by remember { mutableIntStateOf(0) }
    var tokenGenerationNonce by remember { mutableIntStateOf(0) }
    var showAddParticipantDialog by remember { mutableStateOf(false) }

    var fetchErrorDetail by remember { mutableStateOf<String?>(null) }

    val handleHangUp: () -> Unit = {
        val cid = liveCallDoc?.callId.orEmpty()
        manager.release()
        if (cid.isNotBlank() && callsRepository != null && currentUid.isNotBlank()) {
            // Execute on a non-cancelling scope so unmounting this screen never aborts signaling cleanup.
            CallCleanupScope.launch {
                val res = callsRepository.leaveOrEndCall(cid, currentUid)
                if (res.getOrNull() == true) {
                    // Brief grace window so remote peer observes `ended`, then delete call doc.
                    delay(2500L)
                    callsRepository.deleteCall(cid)
                }
            }
        }
        onHangUp()
    }

    BackHandler(onBack = handleHangUp)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val micNow = result[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission
        val camNow = result[Manifest.permission.CAMERA] == true || hasCamPermission
        hasMicPermission = micNow
        hasCamPermission = camNow
        permissionDeniedExplicitly = !micNow
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
            if (wantsVideo && !hasCamPermission) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    // Fetch fresh 1-hour token from token server and join Agora channel (zero fake connection state).
    LaunchedEffect(hasMicPermission, joinAttempt, activeChannelName) {
        if (!hasMicPermission) return@LaunchedEffect
        isFetchingToken = true
        fetchErrorMessage = null
        fetchErrorDetail = null
        when (val tokenRes = AgoraTokenClient.fetchRtcToken(activeChannelName, localAgoraUid, "publisher")) {
            is TokenFetchResult.Success -> {
                isFetchingToken = false
                activeTokenExpiresInSec = tokenRes.data.expiresInSeconds
                tokenGenerationNonce += 1
                val joined = manager.joinChannel(
                    token = tokenRes.data.token,
                    channelName = activeChannelName,
                    agoraUid = localAgoraUid,
                    enableVideo = wantsVideo && hasCamPermission,
                    speakerOn = wantsVideo
                )
                if (!joined) {
                    val code = manager.state.value.lastErrorCode
                    fetchErrorMessage = cs.networkError
                    fetchErrorDetail = AgoraCallManager.describeErrorCode(code).ifBlank { "joinChannel failed" }
                }
            }
            is TokenFetchResult.Failure -> {
                isFetchingToken = false
                val detail = tokenRes.detail
                val isServerMisconfigured = detail.contains("SERVER_MISCONFIGURED", ignoreCase = true)
                val isUnreachableWorker = tokenRes.reason == TokenFetchError.NETWORK_ERROR &&
                    detail.contains("worker=UNREACHABLE", ignoreCase = true)
                fetchErrorMessage = when (tokenRes.reason) {
                    TokenFetchError.SERVER_NOT_CONFIGURED -> cs.tokenServerNotConfigured
                    TokenFetchError.ADMIN_BLOCKED -> hx.callAdminBlockedMsg
                    TokenFetchError.NOT_AUTHENTICATED -> cs.notAuthenticatedError
                    TokenFetchError.NETWORK_ERROR -> if (isUnreachableWorker) cs.workerUnavailable else cs.networkError
                    TokenFetchError.SERVER_ERROR -> if (isServerMisconfigured) cs.workerUnavailable else cs.tokenFetchError
                    TokenFetchError.INVALID_RESPONSE -> cs.tokenFetchError
                }
                fetchErrorDetail = detail.takeIf { it.isNotBlank() }
            }
        }
    }

    // Automatic token renewal if Agora warns token is about to expire (onTokenPrivilegeWillExpire)
    LaunchedEffect(agoraState.tokenExpiringSoon) {
        if (!agoraState.tokenExpiringSoon) return@LaunchedEffect
        when (val refreshed = AgoraTokenClient.fetchRtcToken(activeChannelName, localAgoraUid, "publisher")) {
            is TokenFetchResult.Success -> {
                manager.renewToken(refreshed.data.token)
                activeTokenExpiresInSec = refreshed.data.expiresInSeconds
                tokenGenerationNonce += 1
            }
            else -> Unit
        }
    }

    // Proactive renewal timer based on server-returned expiresIn (120s before expiry)
    LaunchedEffect(agoraState.connectionState, activeTokenExpiresInSec, tokenGenerationNonce) {
        if (agoraState.connectionState != AgoraConnectionState.CONNECTED || activeTokenExpiresInSec <= 0) {
            return@LaunchedEffect
        }
        val renewDelayMs = ((activeTokenExpiresInSec - 120).coerceAtLeast(30)) * 1000L
        delay(renewDelayMs)
        when (val refreshed = AgoraTokenClient.fetchRtcToken(activeChannelName, localAgoraUid, "publisher")) {
            is TokenFetchResult.Success -> {
                manager.renewToken(refreshed.data.token)
                activeTokenExpiresInSec = refreshed.data.expiresInSeconds
                tokenGenerationNonce += 1
            }
            else -> Unit
        }
    }

    // Call duration timer runs ONLY while actually connected to Agora
    LaunchedEffect(agoraState.connectionState) {
        if (agoraState.connectionState != AgoraConnectionState.CONNECTED) return@LaunchedEffect
        while (true) {
            delay(1000L)
            elapsedSec += 1L
        }
    }

    // Guaranteed engine teardown on leaving CallScreen
    DisposableEffect(Unit) {
        onDispose {
            manager.release()
        }
    }

    // Map Agora numeric UIDs back to human-readable participant names
    val uidToName = remember(liveCallDoc, allMembers, targetProfile, cs.youLabel) {
        val map = mutableMapOf<Int, String>()
        map[localAgoraUid] = cs.youLabel
        liveCallDoc?.participantNames?.forEach { (fbUid, name) ->
            if (fbUid != currentUid) map[AgoraCallConfig.agoraUidFor(fbUid)] = name
        }
        allMembers.forEach { member ->
            val fbUid = member.userId.ifBlank { member.id }
            if (fbUid != currentUid) {
                map.putIfAbsent(AgoraCallConfig.agoraUidFor(fbUid), member.safePublicDisplayName())
            }
        }
        val targetFbUid = targetProfile.userId.ifBlank { targetProfile.id }
        if (targetFbUid.isNotBlank()) {
            map.putIfAbsent(AgoraCallConfig.agoraUidFor(targetFbUid), targetProfile.safePublicDisplayName())
        }
        map
    }

    val statusText = when {
        !hasMicPermission && permissionDeniedExplicitly -> hx.callPermissionMsg
        fetchErrorMessage != null -> fetchErrorMessage.orEmpty()
        isFetchingToken || agoraState.connectionState == AgoraConnectionState.CONNECTING -> cs.connecting
        agoraState.connectionState == AgoraConnectionState.RECONNECTING -> cs.reconnecting
        agoraState.connectionState == AgoraConnectionState.CONNECTED -> {
            if (agoraState.remoteUids.isEmpty() && liveCallDoc?.status == CallSignalStatus.RINGING) cs.ringing
            else hx.callConnectedLabel
        }
        agoraState.connectionState == AgoraConnectionState.FAILED -> cs.networkError
        else -> cs.connecting
    }

    val isGroupOrTeam = liveCallDoc?.scope == CallScope.GROUP || liveCallDoc?.scope == CallScope.TEAM
    val titleText = when (liveCallDoc?.scope) {
        CallScope.TEAM -> liveCallDoc?.teamLabel?.takeIf { it.isNotBlank() } ?: cs.teamAudioCallBtn
        CallScope.GROUP -> "${cs.groupCallTitle} (${liveCallDoc?.participants?.size ?: 1})"
        else -> targetProfile.safePublicDisplayName()
    }

    Surface(
        color = CallDarkBg,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("voice_video_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top header + subtle anti-recording privacy notice
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = CallCardBg,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(1.dp, CallOrange.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JlsnAppLogo(
                            size = 18.dp,
                            cornerRadius = 5.dp,
                            borderWidth = 0.dp,
                            contentDescription = "JLSN Track"
                        )
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = CallOrange, modifier = Modifier.size(14.dp))
                        Text(
                            text = cs.privacyNotice,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (fetchErrorMessage != null || agoraState.connectionState == AgoraConnectionState.FAILED) HeartRed else LaneTeal,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                if (agoraState.connectionState == AgoraConnectionState.CONNECTED) {
                    Text(
                        text = String.format("%02d:%02d", elapsedSec / 60, elapsedSec % 60),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                if (agoraState.isWeakNetwork) {
                    Text(cs.weakNetwork, style = MaterialTheme.typography.labelSmall, color = CallOrange)
                }
                if (agoraState.audioFocusPaused) {
                    Text(cs.audioFocusPausedNote, style = MaterialTheme.typography.labelSmall, color = CallOrange, textAlign = TextAlign.Center)
                }
                if (!videoAllowedByPolicy && initialMode == CallMode.VIDEO) {
                    Text(hx.callModAudioOnlyMsg, style = MaterialTheme.typography.labelSmall, color = CallOrange)
                }
                if (agoraState.lastErrorCode != 0 && fetchErrorMessage == null) {
                    Text(
                        text = AgoraCallManager.describeErrorCode(agoraState.lastErrorCode),
                        style = MaterialTheme.typography.labelSmall,
                        color = HeartRed,
                        textAlign = TextAlign.Center
                    )
                }
                signalingErrorDetail?.let { sigErr ->
                    Text(
                        text = "${cs.signalingError} ($sigErr)",
                        style = MaterialTheme.typography.labelSmall,
                        color = CallOrange,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Center Area: Real Video/Participant Grid OR Honest Error / Retry / Permission prompt
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !hasMicPermission -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Filled.MicOff, contentDescription = null, tint = CallOrange, modifier = Modifier.size(48.dp))
                            Text(hx.callPermissionMsg, color = Color.White, textAlign = TextAlign.Center)
                            Button(
                                onClick = {
                                    val needed = buildList {
                                        add(Manifest.permission.RECORD_AUDIO)
                                        if (wantsVideo && !hasCamPermission) add(Manifest.permission.CAMERA)
                                    }
                                    permissionLauncher.launch(needed.toTypedArray())
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CallOrange),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(cs.permissionRetryBtn, color = CallDarkBg, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    fetchErrorMessage != null -> {
                        Surface(
                            color = CallCardBg,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HeartRed.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = fetchErrorMessage.orEmpty(),
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                fetchErrorDetail?.let { detail ->
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = detail,
                                            color = CallOrange,
                                            style = MaterialTheme.typography.labelSmall,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { joinAttempt += 1 },
                                    modifier = Modifier.height(48.dp).testTag("call_retry_btn")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(cs.retryBtn)
                                }
                            }
                        }
                    }
                    isFetchingToken -> {
                        CircularProgressIndicator(color = CallOrange)
                    }
                    else -> {
                        val remotes = agoraState.remoteUids.toList()
                        if (isGroupOrTeam || remotes.size > 1) {
                            val tiles = buildList {
                                add(localAgoraUid to true)
                                remotes.forEach { add(it to false) }
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(if (tiles.size <= 2) 1 else 2),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(tiles, key = { "${it.second}_${it.first}" }) { (uid, isLocal) ->
                                    AgoraVideoTile(
                                        manager = manager,
                                        agoraUid = uid,
                                        isLocal = isLocal,
                                        label = uidToName[uid] ?: "Member",
                                        isVideoEnabled = if (isLocal) agoraState.isVideoEnabled && hasCamPermission else !agoraState.remoteVideoMuted.contains(uid),
                                        isAudioMuted = if (isLocal) agoraState.isMicMuted else agoraState.remoteAudioMuted.contains(uid),
                                        isSpeaking = agoraState.activeSpeakerUids.contains(uid),
                                        modifier = Modifier.fillMaxWidth().aspectRatio(0.85f)
                                    )
                                }
                            }
                        } else {
                            // 1-on-1 full layout + local PiP
                            Box(modifier = Modifier.fillMaxSize()) {
                                val remoteUid = remotes.firstOrNull()
                                if (remoteUid != null) {
                                    AgoraVideoTile(
                                        manager = manager,
                                        agoraUid = remoteUid,
                                        isLocal = false,
                                        label = uidToName[remoteUid] ?: targetProfile.safePublicDisplayName(),
                                        isVideoEnabled = !agoraState.remoteVideoMuted.contains(remoteUid),
                                        isAudioMuted = agoraState.remoteAudioMuted.contains(remoteUid),
                                        isSpeaking = agoraState.activeSpeakerUids.contains(remoteUid),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    AgoraVideoTile(
                                        manager = manager,
                                        agoraUid = localAgoraUid,
                                        isLocal = true,
                                        label = cs.waitingForOthers,
                                        isVideoEnabled = agoraState.isVideoEnabled && hasCamPermission,
                                        isAudioMuted = agoraState.isMicMuted,
                                        isSpeaking = agoraState.activeSpeakerUids.contains(localAgoraUid),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                if (remoteUid != null && agoraState.isVideoEnabled && hasCamPermission) {
                                    AgoraVideoTile(
                                        manager = manager,
                                        agoraUid = localAgoraUid,
                                        isLocal = true,
                                        label = "${cs.youLabel} • ${if (isFrontCamera) cs.frontCamLabel else cs.rearCamLabel}",
                                        isVideoEnabled = true,
                                        isAudioMuted = agoraState.isMicMuted,
                                        isSpeaking = agoraState.activeSpeakerUids.contains(localAgoraUid),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp)
                                            .width(104.dp)
                                            .height(148.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Controls Row (Zero Recording Controls)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CallCardBg)
                    .border(1.dp, CallStroke, RoundedCornerShape(24.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { manager.setMicMuted(!agoraState.isMutedByUser) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (agoraState.isMicMuted) HeartRed.copy(alpha = 0.25f) else Color(0xFF232834))
                        .testTag("call_mute_btn")
                ) {
                    Icon(
                        imageVector = if (agoraState.isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDescription = if (agoraState.isMicMuted) hx.callUnmuteBtn else hx.callMuteBtn,
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = { manager.setSpeakerEnabled(!agoraState.isSpeakerEnabled) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (agoraState.isSpeakerEnabled) CallOrange.copy(alpha = 0.28f) else Color(0xFF232834))
                        .testTag("call_speaker_btn")
                ) {
                    Icon(
                        imageVector = if (agoraState.isSpeakerEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                        contentDescription = if (agoraState.isSpeakerEnabled) cs.speakerOn else cs.speakerOff,
                        tint = Color.White
                    )
                }

                if (videoAllowedByPolicy) {
                    IconButton(
                        onClick = {
                            if (!agoraState.isVideoEnabled && !hasCamPermission) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                            } else {
                                manager.setVideoEnabled(!agoraState.isVideoEnabled)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (agoraState.isVideoEnabled) LaneTeal.copy(alpha = 0.25f) else Color(0xFF232834))
                            .testTag("call_video_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (agoraState.isVideoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            contentDescription = if (agoraState.isVideoEnabled) cs.cameraOff else cs.cameraOn,
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            if (agoraState.isVideoEnabled) {
                                isFrontCamera = !isFrontCamera
                                manager.switchCamera()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232834))
                            .testTag("call_flip_cam_btn")
                    ) {
                        Icon(Icons.Filled.Cameraswitch, contentDescription = hx.callFlipCameraBtn, tint = Color.White)
                    }
                }

                if (liveCallDoc?.scope == CallScope.GROUP && callsRepository != null) {
                    IconButton(
                        onClick = { showAddParticipantDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232834))
                            .testTag("call_add_participant_btn")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = cs.addParticipantBtn, tint = CallOrange)
                    }
                }

                IconButton(
                    onClick = handleHangUp,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(HeartRed)
                        .testTag("call_hangup_btn")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = hx.callEndBtn, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        }
    }

    if (showAddParticipantDialog && liveCallDoc != null && callsRepository != null) {
        val cid = liveCallDoc!!.callId
        AddCallParticipantDialog(
            selectedLanguage = selectedLanguage,
            members = allMembers,
            existingParticipantUids = liveCallDoc!!.participants.toSet(),
            blockedUids = blockedUids,
            adminUids = adminUids,
            onAddMember = { member ->
                val uid = member.userId.ifBlank { member.id }
                scope.launch {
                    callsRepository.addParticipant(cid, uid, member.safePublicDisplayName(), adminUids)
                }
                showAddParticipantDialog = false
            },
            onDismiss = { showAddParticipantDialog = false }
        )
    }
}
