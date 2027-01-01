package com.example.agora

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.NotificationHelper
import com.example.data.AthleteProfile
import com.example.data.CallAccessPolicy
import com.example.data.CallMode
import com.example.data.CallScope
import com.example.data.CallSessionDoc
import com.example.data.CallSignalStatus
import com.example.data.CallsRepository
import com.example.data.JlsnRole
import com.example.data.isJlnsAdminTarget
import com.example.data.isTeamManagerKey
import com.example.data.safePublicDisplayName
import com.example.localization.AppLanguage
import com.example.localization.callStringsFor
import com.example.localization.expandedHubStringsFor
import com.example.ui.components.GroupCallPickerDialog
import com.example.ui.components.IncomingCallOverlayCard
import com.example.ui.screens.LiveAgoraCallScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ActiveAgoraCallRequest(
    val targetProfile: AthleteProfile,
    val mode: CallMode,
    val videoAllowed: Boolean,
    val callDoc: CallSessionDoc? = null
)

/**
 * Lightweight state hub coordinating real Agora Voice/Video calls (direct, group, team, and incoming)
 * across Profile, Messages, and Team screens without bloating JlsnAuthenticatedShell bytecode.
 */
object CallLaunchBus {
    private val _activeRequest = MutableStateFlow<ActiveAgoraCallRequest?>(null)
    val activeRequest: StateFlow<ActiveAgoraCallRequest?> = _activeRequest.asStateFlow()

    private val _showGroupPicker = MutableStateFlow(false)
    val showGroupPicker: StateFlow<Boolean> = _showGroupPicker.asStateFlow()

    private val _pendingTeamCallMode = MutableStateFlow<CallMode?>(null)
    val pendingTeamCallMode: StateFlow<CallMode?> = _pendingTeamCallMode.asStateFlow()

    fun openGroupPicker() {
        _showGroupPicker.value = true
    }

    fun dismissGroupPicker() {
        _showGroupPicker.value = false
    }

    fun requestTeamCall(mode: CallMode) {
        _pendingTeamCallMode.value = mode
    }

    fun consumeTeamCallRequest(): CallMode? {
        val m = _pendingTeamCallMode.value
        _pendingTeamCallMode.value = null
        return m
    }

    fun openActiveCall(req: ActiveAgoraCallRequest) {
        _activeRequest.value = req
    }

    fun clearActiveCall() {
        _activeRequest.value = null
    }
}

@Composable
fun JlsnCallOverlaysHost(
    selectedLanguage: AppLanguage,
    currentUserId: String,
    currentAthlete: AthleteProfile,
    currentUserRole: JlsnRole,
    athletes: List<AthleteProfile>,
    followingIds: Set<String>,
    jlnsAdminUids: Set<String>,
    blockedUids: Set<String>,
    legacyActiveCall: Triple<AthleteProfile, CallMode, Boolean>?,
    onClearLegacyCall: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callsRepo = remember(context) { CallsRepository(context) }
    val cs = remember(selectedLanguage) { callStringsFor(selectedLanguage) }
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }

    val busActiveCall by CallLaunchBus.activeRequest.collectAsState()
    val showGroupPicker by CallLaunchBus.showGroupPicker.collectAsState()
    val pendingTeamMode by CallLaunchBus.pendingTeamCallMode.collectAsState()
    var creatingCall by remember { mutableStateOf(false) }

    // Real-time incoming `ringing` calls listener (direct, group, team)
    val incomingCalls by remember(currentUserId, currentAthlete.team, blockedUids, jlnsAdminUids) {
        callsRepo.observeIncomingCalls(
            currentUid = currentUserId,
            currentTeamId = currentAthlete.team,
            blockedUids = blockedUids,
            adminUids = jlnsAdminUids
        )
    }.collectAsState(initial = emptyList())

    // Custom JLNS Track ringtone player (loops res/raw/jlns_ringtone.wav, respects silent/vibrate)
    val ringtonePlayer = remember { JlnsCallRingtonePlayer() }
    var timedOutCallId by remember { mutableStateOf<String?>(null) }
    val nextIncomingCall = if (busActiveCall == null) {
        incomingCalls.firstOrNull {
            it.status == CallSignalStatus.RINGING && it.callId != timedOutCallId
        }
    } else null

    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner, ringtonePlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    isLifecycleStarted = true
                }
                Lifecycle.Event.ON_STOP -> {
                    isLifecycleStarted = false
                    ringtonePlayer.stop()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    isLifecycleStarted = false
                    ringtonePlayer.stop()
                    NotificationHelper.cancelIncomingCallNotification(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ringtonePlayer.stop()
            NotificationHelper.cancelIncomingCallNotification(context)
        }
    }

    LaunchedEffect(
        nextIncomingCall?.callId,
        nextIncomingCall?.status,
        busActiveCall != null,
        isLifecycleStarted,
        selectedLanguage
    ) {
        val call = nextIncomingCall
        if (busActiveCall == null && call != null && call.status == CallSignalStatus.RINGING) {
            val subtitle = when (call.scope) {
                CallScope.TEAM -> cs.incomingTeamCall
                CallScope.GROUP -> cs.incomingGroupCall
                CallScope.DIRECT -> if (call.type == CallMode.VIDEO) cs.incomingDirectVideo else cs.incomingDirectAudio
            }
            if (isLifecycleStarted) {
                ringtonePlayer.startForCall(context, call.callId)
                NotificationHelper.showIncomingCallNotification(
                    context = context,
                    callId = call.callId,
                    callerName = call.callerName.ifBlank { call.teamLabel.ifBlank { "JLSN Track" } },
                    subtitle = subtitle,
                    silent = true,
                    language = selectedLanguage
                )
            } else {
                ringtonePlayer.stop()
                NotificationHelper.showIncomingCallNotification(
                    context = context,
                    callId = call.callId,
                    callerName = call.callerName.ifBlank { call.teamLabel.ifBlank { "JLSN Track" } },
                    subtitle = subtitle,
                    silent = false,
                    language = selectedLanguage
                )
            }
            // Watchdog: stop ringtone cleanly if unanswered beyond 60s (missed call timeout)
            val ageMs = if (call.createdAtMs > 0L) (System.currentTimeMillis() - call.createdAtMs).coerceAtLeast(0L) else 0L
            val remainingMs = (60_000L - ageMs).coerceAtLeast(0L)
            delay(remainingMs)
            timedOutCallId = call.callId
            ringtonePlayer.stop()
            NotificationHelper.cancelIncomingCallNotification(context)
        } else {
            ringtonePlayer.stop()
            NotificationHelper.cancelIncomingCallNotification(context)
        }
    }

    // Promote legacy profile `onStartCall` triple into a real Firestore-backed Agora call document
    androidx.compose.runtime.LaunchedEffect(legacyActiveCall) {
        val req = legacyActiveCall ?: return@LaunchedEffect
        val (peer, mode, videoAllowed) = req
        val peerUid = peer.userId.ifBlank { peer.id }
        onClearLegacyCall()
        if (creatingCall) return@LaunchedEffect
        creatingCall = true
        val res = callsRepo.createDirectCall(
            callerId = currentUserId,
            callerName = currentAthlete.safePublicDisplayName(),
            receiverId = peerUid,
            receiverName = peer.safePublicDisplayName(),
            mode = mode,
            adminUids = jlnsAdminUids
        )
        creatingCall = false
        res.onSuccess { doc ->
            CallLaunchBus.openActiveCall(
                ActiveAgoraCallRequest(
                    targetProfile = peer,
                    mode = mode,
                    videoAllowed = videoAllowed,
                    callDoc = doc
                )
            )
        }.onFailure {
            onShowMessage(cs.signalingError)
        }
    }

    // Handle Team call trigger from ClubEventsScreen
    androidx.compose.runtime.LaunchedEffect(pendingTeamMode) {
        val mode = CallLaunchBus.consumeTeamCallRequest() ?: return@LaunchedEffect
        if (creatingCall) return@LaunchedEffect
        if (currentUserId.isBlank() || jlnsAdminUids.contains(currentUserId)) {
            onShowMessage(hx.callAdminBlockedMsg)
            return@LaunchedEffect
        }
        val teamId = currentAthlete.team.ifBlank { "JLSN" }
        val teamMembers = athletes
            .filter { it.team.equals(teamId, ignoreCase = true) || teamId == "JLSN" }
            .map { it.userId.ifBlank { it.id } }
            .filter { it.isNotBlank() && !blockedUids.contains(it) && !jlnsAdminUids.contains(it) }
        creatingCall = true
        val res = callsRepo.createTeamCall(
            callerId = currentUserId,
            callerName = currentAthlete.safePublicDisplayName(),
            teamId = teamId,
            teamLabel = teamId,
            mode = mode,
            teamMemberUids = teamMembers,
            adminUids = jlnsAdminUids
        )
        creatingCall = false
        res.onSuccess { doc ->
            CallLaunchBus.openActiveCall(
                ActiveAgoraCallRequest(
                    targetProfile = AthleteProfile(id = teamId, userId = teamId, displayName = teamId, handle = "team"),
                    mode = mode,
                    videoAllowed = mode == CallMode.VIDEO,
                    callDoc = doc
                )
            )
        }.onFailure {
            onShowMessage(cs.signalingError)
        }
    }

    // Group Call Picker Dialog (launched from MessagesScreen)
    if (showGroupPicker) {
        GroupCallPickerDialog(
            selectedLanguage = selectedLanguage,
            members = athletes,
            currentUid = currentUserId,
            blockedUids = blockedUids,
            adminUids = jlnsAdminUids,
            onStartGroupCall = { picked, mode ->
                CallLaunchBus.dismissGroupPicker()
                if (creatingCall) return@GroupCallPickerDialog
                creatingCall = true
                scope.launch {
                    val invited = picked.map { (it.userId.ifBlank { it.id }) to it.safePublicDisplayName() }
                    val res = callsRepo.createGroupCall(
                        callerId = currentUserId,
                        callerName = currentAthlete.safePublicDisplayName(),
                        invitedMembers = invited,
                        mode = mode,
                        adminUids = jlnsAdminUids
                    )
                    creatingCall = false
                    res.onSuccess { doc ->
                        CallLaunchBus.openActiveCall(
                            ActiveAgoraCallRequest(
                                targetProfile = picked.first(),
                                mode = mode,
                                videoAllowed = mode == CallMode.VIDEO,
                                callDoc = doc
                            )
                        )
                    }.onFailure {
                        onShowMessage(cs.signalingError)
                    }
                }
            },
            onDismiss = { CallLaunchBus.dismissGroupPicker() }
        )
    }

    // Incoming Call Banner (only when no active call is already open)
    if (nextIncomingCall != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            IncomingCallOverlayCard(
                selectedLanguage = selectedLanguage,
                incomingCall = nextIncomingCall,
                onAccept = { call ->
                    ringtonePlayer.stop()
                    NotificationHelper.cancelIncomingCallNotification(context)
                    scope.launch {
                        callsRepo.acceptCall(call.callId, currentUserId, currentAthlete.safePublicDisplayName())
                        val peerProfile = athletes.firstOrNull {
                            (it.userId.ifBlank { it.id }) == call.callerId
                        } ?: AthleteProfile(
                            id = call.callerId,
                            userId = call.callerId,
                            displayName = call.callerName.ifBlank { call.teamLabel.ifBlank { "JLSN" } },
                            handle = "jlsn"
                        )
                        CallLaunchBus.openActiveCall(
                            ActiveAgoraCallRequest(
                                targetProfile = peerProfile,
                                mode = call.type,
                                videoAllowed = call.type == CallMode.VIDEO,
                                callDoc = call
                            )
                        )
                    }
                },
                onDecline = { call ->
                    ringtonePlayer.stop()
                    NotificationHelper.cancelIncomingCallNotification(context)
                    timedOutCallId = call.callId
                    scope.launch {
                        callsRepo.rejectCall(call.callId, currentUserId, isDirect = call.scope == CallScope.DIRECT)
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    // Active Real Agora Voice & Video Call Screen
    busActiveCall?.let { req ->
        val peerUid = req.targetProfile.userId.ifBlank { req.targetProfile.id }
        val isAdminTarget = req.callDoc?.scope == CallScope.DIRECT &&
            isJlnsAdminTarget(req.targetProfile, peerUid, jlnsAdminUids)
        LiveAgoraCallScreen(
            selectedLanguage = selectedLanguage,
            targetProfile = req.targetProfile,
            initialMode = req.mode,
            videoAllowedByPolicy = req.videoAllowed,
            targetIsAdmin = isAdminTarget,
            callDoc = req.callDoc,
            currentUid = currentUserId,
            callsRepository = callsRepo,
            allMembers = athletes,
            adminUids = jlnsAdminUids,
            blockedUids = blockedUids,
            onHangUp = { CallLaunchBus.clearActiveCall() }
        )
    }
}

/**
 * Helper used from direct chat header so access policy stays identical to Profile calls.
 */
fun startValidatedDirectCallFromChat(
    peer: AthleteProfile,
    mode: CallMode,
    currentUserId: String,
    currentAthlete: AthleteProfile,
    currentUserRole: JlsnRole,
    followingIds: Set<String>,
    blockedUids: Set<String>,
    adminUids: Set<String>,
    selectedLanguage: AppLanguage,
    onBlockedMessage: (String) -> Unit,
    onProceed: (Triple<AthleteProfile, CallMode, Boolean>) -> Unit
) {
    val hx = expandedHubStringsFor(selectedLanguage)
    val peerUid = peer.userId.ifBlank { peer.id }
    if (blockedUids.contains(peerUid)) {
        onBlockedMessage(hx.callFollowRequiredMsg)
        return
    }
    val sameTeam = currentAthlete.team.isNotBlank() && currentAthlete.team == peer.team
    val decision = CallAccessPolicy.evaluateCall(
        callerUid = currentUserId,
        callerRole = currentUserRole,
        callerIsTeamManager = isTeamManagerKey(currentAthlete.role) || currentUserRole == JlsnRole.TEAM_MANAGER,
        targetProfile = peer,
        targetUid = peerUid,
        isFollowingTarget = followingIds.contains(peerUid),
        sameTeam = sameTeam,
        adminUids = adminUids
    )
    if (!decision.allowed) {
        val msg = if (decision.reasonKey == "ADMIN_PROTECTED_NO_CALL") hx.callAdminBlockedMsg else hx.callFollowRequiredMsg
        onBlockedMessage(msg)
    } else {
        onProceed(Triple(peer, mode, mode == CallMode.VIDEO && decision.videoAllowed))
    }
}
