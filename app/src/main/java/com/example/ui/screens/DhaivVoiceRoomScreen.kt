package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AthleteProfile
import com.example.data.DhaivVoiceAiHelper
import com.example.data.JlsnRole
import com.example.localization.AppLanguage
import com.example.localization.updatePackageStringsFor
import com.example.ui.components.rememberIsSystemPowerSaveMode
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch
import java.util.Locale

data class VoiceRoomParticipant(
    val uid: String,
    val displayName: String,
    val roleLabel: String,
    val isSpeaking: Boolean = false,
    val isMuted: Boolean = true,
    val handRaised: Boolean = false
)

/**
 * Shared `dhaiv Voice Room` powered by Firebase AI Logic (advisory-only).
 *
 * SECURITY & PERMISSIONS:
 *  - Requests `RECORD_AUDIO` at runtime only when the user unmutes their microphone.
 *  - Auto-closes session gracefully on exit or when system Battery Saver mode activates.
 *  - Coach/Moderator can mute members and toggle Orderly Speak mode.
 *  - Exclusively `jlns-admin` can end the room immediately and lock/unlock `dhaiv` voice prompts.
 *  - Room start/end and every `dhaiv` query are logged to `audit_logs` via `onAuditLog`.
 */
@Composable
fun DhaivVoiceRoomScreen(
    language: AppLanguage,
    currentUserId: String,
    currentUserName: String,
    currentUserRole: JlsnRole,
    isJlnsAdmin: Boolean,
    athletes: List<AthleteProfile>,
    aiLockedByAdmin: Boolean,
    onToggleAiLock: (Boolean) -> Unit,
    onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit,
    onLeave: (reasonMessage: String?) -> Unit
) {
    val strings = remember(language) { updatePackageStringsFor(language) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPowerSave = rememberIsSystemPowerSaveMode()
    val voiceAiHelper = remember { DhaivVoiceAiHelper() }

    var micMuted by remember { mutableStateOf(true) }
    var handRaised by remember { mutableStateOf(false) }
    var dataSaver24k by remember { mutableStateOf(true) }
    var orderlySpeakMode by remember { mutableStateOf(false) }
    var micDeniedBanner by remember { mutableStateOf(false) }

    var promptDraft by remember { mutableStateOf("") }
    var dhaivLoading by remember { mutableStateOf(false) }
    var dhaivReply by remember { mutableStateOf<String?>(null) }
    var dhaivModelUsed by remember { mutableStateOf<String?>(null) }
    var dhaivError by remember { mutableStateOf<String?>(null) }

    val canModerate = isJlnsAdmin || currentUserRole == JlsnRole.COACH || currentUserRole == JlsnRole.MODERATOR

    val participants = remember(currentUserId, athletes) {
        val list = mutableStateListOf(
            VoiceRoomParticipant(
                uid = currentUserId,
                displayName = currentUserName.ifBlank { "JLSN Athlete" },
                roleLabel = currentUserRole.key,
                isSpeaking = false,
                isMuted = true,
                handRaised = false
            )
        )
        athletes.filter { (it.userId.ifBlank { it.id }) != currentUserId }
            .take(5)
            .forEach { a ->
                list.add(
                    VoiceRoomParticipant(
                        uid = a.userId.ifBlank { a.id },
                        displayName = a.displayName.ifBlank { "Teammate" },
                        roleLabel = "MEMBER",
                        isSpeaking = false,
                        isMuted = true,
                        handRaised = false
                    )
                )
            }
        list
    }

    // Optional TextToSpeech for reading dhaiv's concise answer aloud
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    DisposableEffect(context, language) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val locale = when (language) {
                    AppLanguage.AR -> Locale("ar")
                    AppLanguage.FR -> Locale.FRENCH
                    AppLanguage.EN -> Locale.ENGLISH
                }
                engine?.language = locale
                ttsReady = true
            }
        }
        ttsEngine = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
            ttsEngine = null
            ttsReady = false
        }
    }

    // Log room start once on entry and room end on exit
    LaunchedEffect(Unit) {
        onAuditLog("VOICE_ROOM_JOIN", "dhaiv_voice_room", "User joined (role=${currentUserRole.key}, dataSaver=$dataSaver24k)")
    }
    DisposableEffect(Unit) {
        onDispose {
            onAuditLog("VOICE_ROOM_LEAVE", "dhaiv_voice_room", "Voice session closed cleanly")
        }
    }

    // Auto-close session in system Battery Saver mode
    LaunchedEffect(isPowerSave) {
        if (isPowerSave) {
            onAuditLog("VOICE_ROOM_AUTO_CLOSE", "dhaiv_voice_room", "Auto-closed due to system battery saver")
            onLeave(strings.voiceRoomBatteryClosedMsg)
        }
    }

    // Runtime RECORD_AUDIO permission launcher
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micMuted = false
            micDeniedBanner = false
            val idx = participants.indexOfFirst { it.uid == currentUserId }
            if (idx >= 0) {
                participants[idx] = participants[idx].copy(isMuted = false, isSpeaking = true)
            }
        } else {
            micMuted = true
            micDeniedBanner = true
        }
    }

    fun leaveRoom(msg: String? = null) {
        ttsEngine?.stop()
        onLeave(msg)
    }

    BackHandler { leaveRoom() }

    Surface(
        color = Color(0xFF0A0D14),
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF10141E))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { leaveRoom() },
                    modifier = Modifier.testTag("voice_room_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.voiceRoomLeaveBtn, tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                        Text(
                            text = strings.voiceRoomTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = strings.voiceRoomSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Advisory & Data Saver Status Card
                item {
                    Surface(
                        color = Color(0xFF131824),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.BatterySaver, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                                    Text(strings.voiceRoomDataSaver, style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                                Switch(
                                    checked = dataSaver24k,
                                    onCheckedChange = { dataSaver24k = it },
                                    modifier = Modifier.testTag("voice_room_data_saver_switch")
                                )
                            }
                            Text(
                                text = strings.voiceRoomAdvisoryNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = StadiumGoldBright.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                if (micDeniedBanner) {
                    item {
                        Surface(
                            color = HeartRed.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, HeartRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = strings.voiceRoomMicPermissionDenied,
                                style = MaterialTheme.typography.bodySmall,
                                color = HeartRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                // Moderation Bar (Coach / Mod / jlns-admin)
                if (canModerate) {
                    item {
                        Surface(
                            color = Color(0xFF131824),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, LaneTeal.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.Shield, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                                        Text(strings.voiceRoomOrderlyMode, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    }
                                    Switch(
                                        checked = orderlySpeakMode,
                                        onCheckedChange = {
                                            orderlySpeakMode = it
                                            onAuditLog("VOICE_ROOM_ORDERLY", "dhaiv_voice_room", "orderlySpeak=$it")
                                        },
                                        modifier = Modifier.testTag("voice_room_orderly_switch")
                                    )
                                }

                                // Exclusive jlns-admin controls
                                if (isJlnsAdmin) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = {
                                                onToggleAiLock(!aiLockedByAdmin)
                                                onAuditLog("VOICE_ROOM_AI_LOCK", "dhaiv_voice_room", "aiLocked=${!aiLockedByAdmin}")
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("voice_room_lock_ai_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (aiLockedByAdmin) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = StadiumGoldBright,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (aiLockedByAdmin) strings.voiceRoomUnlockAiBtn else strings.voiceRoomLockAiBtn,
                                                color = StadiumGoldBright,
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                onAuditLog("VOICE_ROOM_END_ALL", "dhaiv_voice_room", "Ended immediately by jlns-admin")
                                                leaveRoom(strings.voiceRoomEndAllBtn)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = HeartRed, contentColor = Color.White),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("voice_room_end_all_btn")
                                        ) {
                                            Text(strings.voiceRoomEndAllBtn, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Explicit "اسأل dhaiv" AI Assistant Card
                item {
                    Surface(
                        color = Color(0xFF141822),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StadiumGoldBright.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                                Text(strings.voiceRoomAskDhaivBtn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                            }
                            if (aiLockedByAdmin) {
                                Text(strings.voiceRoomAiLockedMsg, style = MaterialTheme.typography.bodySmall, color = HeartRed)
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = promptDraft,
                                        onValueChange = { promptDraft = it.take(220) },
                                        placeholder = { Text(strings.voiceRoomAskHint, maxLines = 1) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("voice_room_ai_input")
                                    )
                                    Button(
                                        onClick = {
                                            val q = promptDraft.trim()
                                            if (q.isEmpty() || dhaivLoading) return@Button
                                            dhaivLoading = true
                                            dhaivError = null
                                            scope.launch {
                                                runCatching {
                                                    voiceAiHelper.askDhaiv(
                                                        question = q,
                                                        speakerRole = currentUserRole,
                                                        orderlySpeakActive = orderlySpeakMode,
                                                        language = language
                                                    )
                                                }.onSuccess { (reply, model) ->
                                                    dhaivReply = reply
                                                    dhaivModelUsed = model
                                                    promptDraft = ""
                                                    onAuditLog("DHAIV_VOICE_QUERY", model, "Voice advisory query processed (PII scrubbed)")
                                                }.onFailure { err ->
                                                    dhaivError = err.localizedMessage?.take(140) ?: err.javaClass.simpleName
                                                }
                                                dhaivLoading = false
                                            }
                                        },
                                        enabled = !dhaivLoading && promptDraft.trim().isNotEmpty(),
                                        modifier = Modifier.height(50.dp).testTag("voice_room_ask_btn")
                                    ) {
                                        if (dhaivLoading) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        } else {
                                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = strings.voiceRoomAskDhaivBtn, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            if (!dhaivError.isNullOrBlank()) {
                                Text(dhaivError!!, style = MaterialTheme.typography.bodySmall, color = HeartRed)
                            }
                            if (!dhaivReply.isNullOrBlank()) {
                                Surface(
                                    color = Color(0xFF0E121B),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, LaneTeal.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!dhaivModelUsed.isNullOrBlank()) {
                                            Text(
                                                text = "dhaiv • $dhaivModelUsed",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LaneTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(dhaivReply!!, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                        if (ttsReady) {
                                            OutlinedButton(
                                                onClick = {
                                                    ttsEngine?.speak(dhaivReply, TextToSpeech.QUEUE_FLUSH, null, "dhaiv_voice_reply")
                                                },
                                                modifier = Modifier.height(40.dp).testTag("voice_room_tts_btn")
                                            ) {
                                                Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(strings.voiceRoomReadAloud, color = StadiumGoldBright, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Participants Header
                item {
                    Text(
                        text = "${strings.voiceRoomCurrentMembers} (${participants.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                items(participants, key = { it.uid }) { member ->
                    val isMe = member.uid == currentUserId
                    val borderClr = if (member.isSpeaking && !member.isMuted) LaneTeal else Color.White.copy(alpha = 0.12f)
                    Surface(
                        color = Color(0xFF131824),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, borderClr, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (member.isSpeaking && !member.isMuted) LaneTeal.copy(alpha = 0.25f) else StadiumGold.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.displayName.take(1).uppercase(),
                                    color = if (member.isSpeaking && !member.isMuted) LaneTeal else StadiumGoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName + (if (isMe) " • You" else ""),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (member.isSpeaking && !member.isMuted) strings.voiceRoomSpeakingLabel else member.roleLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.isSpeaking && !member.isMuted) LaneTeal else Color.White.copy(alpha = 0.65f)
                                )
                            }
                            if (member.handRaised) {
                                Icon(Icons.Filled.FrontHand, contentDescription = strings.voiceRoomRaiseHand, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                            }
                            if (canModerate && !isMe && !member.isMuted) {
                                IconButton(
                                    onClick = {
                                        val idx = participants.indexOfFirst { it.uid == member.uid }
                                        if (idx >= 0) participants[idx] = participants[idx].copy(isMuted = true, isSpeaking = false)
                                    },
                                    modifier = Modifier.testTag("voice_mute_member_${member.uid}")
                                ) {
                                    Icon(Icons.Filled.MicOff, contentDescription = strings.voiceRoomMuteMember, tint = HeartRed)
                                }
                            } else {
                                Icon(
                                    imageVector = if (member.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = if (member.isMuted) Color.White.copy(alpha = 0.4f) else LaneTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Control Bar (Mute / Raise Hand / Leave)
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF10141E))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (micMuted) {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                micMuted = false
                                micDeniedBanner = false
                                val idx = participants.indexOfFirst { it.uid == currentUserId }
                                if (idx >= 0) participants[idx] = participants[idx].copy(isMuted = false, isSpeaking = true)
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        } else {
                            micMuted = true
                            val idx = participants.indexOfFirst { it.uid == currentUserId }
                            if (idx >= 0) participants[idx] = participants[idx].copy(isMuted = true, isSpeaking = false)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (micMuted) Color(0xFF232938) else LaneTeal,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("voice_room_mic_btn")
                ) {
                    Icon(if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (micMuted) strings.voiceRoomUnmuteMic else strings.voiceRoomMuteMic, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = {
                        handRaised = !handRaised
                        val idx = participants.indexOfFirst { it.uid == currentUserId }
                        if (idx >= 0) participants[idx] = participants[idx].copy(handRaised = handRaised)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("voice_room_hand_btn")
                ) {
                    Icon(Icons.Filled.FrontHand, contentDescription = null, tint = if (handRaised) StadiumGoldBright else Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (handRaised) strings.voiceRoomLowerHand else strings.voiceRoomRaiseHand, color = if (handRaised) StadiumGoldBright else Color.White, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }

                IconButton(
                    onClick = { leaveRoom() },
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(HeartRed)
                        .testTag("voice_room_leave_btn")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = strings.voiceRoomLeaveBtn, tint = Color.White)
                }
            }
        }
    }
}
