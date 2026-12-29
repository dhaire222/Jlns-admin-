package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.JoinRequest
import com.example.data.TeamChatMessage
import com.example.data.TrackDiscipline
import com.example.localization.LocalAppStrings
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold

@Composable
fun TeamQuickChatCard(
    messages: List<TeamChatMessage>,
    athletesMap: Map<String, AthleteProfile>,
    coachUids: Set<String>,
    adminUids: Set<String> = emptySet(),
    currentUserId: String,
    isVerifiedCoach: Boolean,
    isBusy: Boolean,
    onSendMessage: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    val displayed = remember(messages, expanded) {
        if (expanded) messages.takeLast(30) else messages.takeLast(4)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("team_quick_chat_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forum,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.teamChatTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.teamChatHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (messages.size > 4) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) strings.collapseChat else strings.expandChat)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (displayed.isEmpty()) {
                Text(
                    text = strings.teamChatEmpty,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayed.forEach { msg ->
                        val senderProfile = athletesMap[msg.senderUid]
                        val isAuthorCoach = coachUids.contains(msg.senderUid)
                        val isAuthorAdmin = adminUids.contains(msg.senderUid)
                        val canDelete = msg.senderUid == currentUserId || isVerifiedCoach
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            if (isAuthorAdmin) {
                                com.example.ui.components.OfficialAdminAccentBar(heightDp = 42.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            AthleteAvatar(
                                name = msg.senderName.ifBlank { "J" },
                                avatarPreset = msg.senderAvatarPreset,
                                avatarBase64 = senderProfile?.avatarBase64,
                                size = 32.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = if (msg.senderUid == currentUserId) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (isAuthorAdmin) {
                                            Modifier.border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        } else Modifier
                                    )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (isAuthorCoach) {
                                            CoachVerifiedBadge(label = strings.coachBadge)
                                        }
                                        Text(
                                            text = formatRelativeTime(msg.createdAt, strings),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (canDelete) {
                                IconButton(
                                    onClick = { onDeleteMessage(msg.id) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = strings.deleteMessage,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 300) draft = it },
                    placeholder = { Text(strings.typeMessagePlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("team_chat_input")
                )
                Surface(
                    onClick = {
                        val text = draft.trim()
                        if (text.isNotEmpty() && !isBusy) {
                            onSendMessage(text)
                            draft = ""
                        }
                    },
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("team_chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.sendMessage,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun JoinRequestCard(
    myRequest: JoinRequest?,
    defaultSpecialty: TrackDiscipline,
    isBusy: Boolean,
    onSubmitRequest: (TrackDiscipline, String) -> Unit,
    onWithdrawRequest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showForm by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("join_request_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StadiumGold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (myRequest?.status == "APPROVED") Icons.Filled.CheckCircle else Icons.Filled.GroupAdd,
                        contentDescription = null,
                        tint = when (myRequest?.status) {
                            "APPROVED" -> LaneTeal
                            "REJECTED" -> HeartRed
                            else -> StadiumGold
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.joinRequestTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (myRequest?.status) {
                            "PENDING" -> strings.statusPending
                            "APPROVED" -> strings.statusApproved
                            "REJECTED" -> strings.statusRejected
                            else -> strings.joinRequestHint
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when (myRequest?.status) {
                            "APPROVED" -> LaneTeal
                            "REJECTED" -> HeartRed
                            "PENDING" -> StadiumGold
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (myRequest != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (myRequest.status) {
                                "APPROVED" -> Icons.Filled.CheckCircle
                                else -> Icons.Filled.Schedule
                            },
                            contentDescription = null,
                            tint = when (myRequest.status) {
                                "APPROVED" -> LaneTeal
                                "REJECTED" -> HeartRed
                                else -> StadiumGold
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.disciplineLabel(TrackDiscipline.fromKey(myRequest.specialty)),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (myRequest.note.isNotBlank()) {
                                Text(
                                    text = myRequest.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (myRequest.status == "PENDING" || myRequest.status == "REJECTED") {
                            TextButton(onClick = { onWithdrawRequest(myRequest.userId.ifBlank { myRequest.id }) }) {
                                Text(strings.cancelRequest)
                            }
                        }
                    }
                }
            } else if (!showForm) {
                OutlinedButton(
                    onClick = { showForm = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_join_request_form_button")
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.sendJoinRequest)
                }
            } else {
                var note by remember { mutableStateOf("") }
                var selectedSpecialty by remember { mutableStateOf(defaultSpecialty) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackDiscipline.entries) { d ->
                        FilterChip(
                            selected = selectedSpecialty == d,
                            onClick = { selectedSpecialty = d },
                            label = { Text(strings.disciplineLabel(d)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 220) note = it },
                    label = { Text(strings.joinRequestNoteLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { showForm = false },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            onSubmitRequest(selectedSpecialty, note)
                            showForm = false
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("submit_join_request_button")
                    ) {
                        Text(strings.sendJoinRequest)
                    }
                }
            }
        }
    }
}
