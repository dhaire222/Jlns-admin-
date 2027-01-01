package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.agora.AgoraCallManager
import com.example.data.AthleteProfile
import com.example.data.CallMode
import com.example.data.CallScope
import com.example.data.CallSessionDoc
import com.example.data.SuperAdminPolicy
import com.example.data.isJlnsAdminTarget
import com.example.data.safePublicDisplayName
import com.example.data.safePublicHandle
import com.example.localization.AppLanguage
import com.example.localization.callStringsFor
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal

private val JlsnDarkBg = Color(0xFF0F1115)
private val JlsnCardBg = Color(0xFF181B22)
private val JlsnStroke = Color(0xFF262A34)
private val JlsnOrange = Color(0xFFFF6B2C)

@Composable
fun IncomingCallOverlayCard(
    selectedLanguage: AppLanguage,
    incomingCall: CallSessionDoc?,
    onAccept: (CallSessionDoc) -> Unit,
    onDecline: (CallSessionDoc) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = remember(selectedLanguage) { callStringsFor(selectedLanguage) }
    AnimatedVisibility(
        visible = incomingCall != null,
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it },
        modifier = modifier
    ) {
        incomingCall?.let { call ->
            val subtitle = when (call.scope) {
                CallScope.TEAM -> "${cs.incomingTeamCall}${if (call.teamLabel.isNotBlank()) " • ${call.teamLabel}" else ""}"
                CallScope.GROUP -> "${cs.incomingGroupCall} (${call.participants.size})"
                CallScope.DIRECT -> if (call.type == CallMode.VIDEO) cs.incomingDirectVideo else cs.incomingDirectAudio
            }
            Surface(
                color = JlsnCardBg,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .border(1.5.dp, JlsnOrange, RoundedCornerShape(18.dp))
                    .testTag("incoming_call_overlay")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(JlsnOrange.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (call.type == CallMode.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = null,
                                tint = JlsnOrange,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = call.callerName.ifBlank { "JLSN Member" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                JlsnAppLogo(
                                    size = 16.dp,
                                    cornerRadius = 4.dp,
                                    borderWidth = 0.dp,
                                    contentDescription = "JLSN Track"
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = JlsnOrange,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onDecline(call) },
                            colors = ButtonDefaults.buttonColors(containerColor = HeartRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("incoming_call_decline_btn")
                        ) {
                            Icon(Icons.Filled.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(cs.declineBtn, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onAccept(call) },
                            colors = ButtonDefaults.buttonColors(containerColor = LaneTeal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("incoming_call_accept_btn")
                        ) {
                            Icon(
                                imageVector = if (call.type == CallMode.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(cs.acceptBtn, fontWeight = FontWeight.Bold, color = JlsnDarkBg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GroupCallPickerDialog(
    selectedLanguage: AppLanguage,
    members: List<AthleteProfile>,
    currentUid: String,
    blockedUids: Set<String>,
    adminUids: Set<String>,
    onStartGroupCall: (selectedMembers: List<AthleteProfile>, mode: CallMode) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = remember(selectedLanguage) { callStringsFor(selectedLanguage) }
    var search by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    val eligible = remember(members, currentUid, blockedUids, adminUids) {
        members.filter { member ->
            val uid = member.userId.ifBlank { member.id }
            uid.isNotBlank() &&
                uid != currentUid &&
                uid != SuperAdminPolicy.SUPER_ADMIN_UID &&
                !adminUids.contains(uid) &&
                !blockedUids.contains(uid) &&
                !isJlnsAdminTarget(member, uid, adminUids)
        }
    }

    val filtered = remember(eligible, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) eligible
        else eligible.filter {
            it.displayName.lowercase().contains(q) || it.handle.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JlsnCardBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = JlsnOrange)
                Text(cs.groupCallTitle, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(cs.groupCallSubtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(cs.searchMembersHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("group_call_search_input")
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.userId.ifBlank { it.id } }) { member ->
                        val uid = member.userId.ifBlank { member.id }
                        val checked = selectedUids.contains(uid)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) JlsnOrange.copy(alpha = 0.16f) else JlsnDarkBg)
                                .border(1.dp, if (checked) JlsnOrange else JlsnStroke, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (checked) selectedUids.remove(uid) else selectedUids.add(uid)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (checked) JlsnOrange else Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.safePublicDisplayName(),
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${member.safePublicHandle()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                if (selectedUids.size < 2) {
                    Text(cs.selectAtLeastTwo, style = MaterialTheme.typography.labelSmall, color = JlsnOrange)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = selectedUids.size >= 2,
                    onClick = {
                        val picked = eligible.filter { selectedUids.contains(it.userId.ifBlank { it.id }) }
                        onStartGroupCall(picked, CallMode.AUDIO)
                    },
                    modifier = Modifier.height(48.dp).testTag("group_call_start_audio_btn")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(cs.startAudioGroupBtn)
                }
                Button(
                    enabled = selectedUids.size >= 2,
                    onClick = {
                        val picked = eligible.filter { selectedUids.contains(it.userId.ifBlank { it.id }) }
                        onStartGroupCall(picked, CallMode.VIDEO)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JlsnOrange),
                    modifier = Modifier.height(48.dp).testTag("group_call_start_video_btn")
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(cs.startVideoGroupBtn, color = JlsnDarkBg, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("✕", color = Color.White.copy(alpha = 0.7f))
            }
        }
    )
}

@Composable
fun AddCallParticipantDialog(
    selectedLanguage: AppLanguage,
    members: List<AthleteProfile>,
    existingParticipantUids: Set<String>,
    blockedUids: Set<String>,
    adminUids: Set<String>,
    onAddMember: (AthleteProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = remember(selectedLanguage) { callStringsFor(selectedLanguage) }
    val candidates = remember(members, existingParticipantUids, blockedUids, adminUids) {
        members.filter { m ->
            val uid = m.userId.ifBlank { m.id }
            uid.isNotBlank() &&
                !existingParticipantUids.contains(uid) &&
                !blockedUids.contains(uid) &&
                uid != SuperAdminPolicy.SUPER_ADMIN_UID &&
                !adminUids.contains(uid) &&
                !isJlnsAdminTarget(m, uid, adminUids)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JlsnCardBg,
        title = { Text(cs.addParticipantBtn, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(candidates, key = { it.userId.ifBlank { it.id } }) { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(JlsnDarkBg)
                            .border(1.dp, JlsnStroke, RoundedCornerShape(12.dp))
                            .clickable { onAddMember(m) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.safePublicDisplayName(), color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("@${m.safePublicHandle()}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                        }
                        IconButton(onClick = { onAddMember(m) }) {
                            Icon(Icons.Filled.GroupAdd, contentDescription = cs.addParticipantBtn, tint = JlsnOrange)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("OK", color = JlsnOrange)
            }
        }
    )
}

@Composable
fun AgoraVideoTile(
    manager: AgoraCallManager,
    agoraUid: Int,
    isLocal: Boolean,
    label: String,
    isVideoEnabled: Boolean,
    isAudioMuted: Boolean,
    isSpeaking: Boolean,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSpeaking) JlsnOrange else JlsnStroke
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(JlsnCardBg)
            .border(if (isSpeaking) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (isVideoEnabled) {
            AndroidView(
                factory = {
                    manager.createRendererSurface().also { view ->
                        if (isLocal) manager.setupLocalVideo(view, agoraUid)
                        else manager.setupRemoteVideo(view, agoraUid)
                    }
                },
                update = { view ->
                    if (isLocal) manager.setupLocalVideo(view, agoraUid)
                    else manager.setupRemoteVideo(view, agoraUid)
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(JlsnOrange.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = JlsnOrange, modifier = Modifier.size(30.dp))
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.52f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isAudioMuted) {
                Icon(
                    imageVector = Icons.Filled.MicOff,
                    contentDescription = null,
                    tint = HeartRed,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
