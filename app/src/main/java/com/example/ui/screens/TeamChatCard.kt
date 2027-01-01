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

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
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
    onSendMessageWithReply: ((String, com.example.data.MessageReplyRef?) -> Unit)? = null,
    onDeleteMessage: (String) -> Unit,
    deletedMsgIds: Set<String> = emptySet(),
    pinnedMessage: com.example.data.PinnedMessageRef? = null,
    isMuted: Boolean = false,
    onPinMessage: (com.example.data.PinnedMessageRef) -> Unit = {},
    onUnpinMessage: () -> Unit = {},
    onMuteChat: (com.example.data.MuteDurationOption) -> Unit = {},
    onUnmuteChat: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val cs = remember(strings.language) { com.example.localization.chatAndSessionStringsFor(strings.language) }
    var draft by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<com.example.data.MessageReplyRef?>(null) }
    var actionTargetMsg by remember { mutableStateOf<TeamChatMessage?>(null) }
    var deleteTargetMsg by remember { mutableStateOf<TeamChatMessage?>(null) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeSearchIdx by remember { mutableIntStateOf(0) }
    var showMuteMenu by remember { mutableStateOf(false) }
    var highlightedMsgId by remember { mutableStateOf<String?>(null) }
    val canPin = isVerifiedCoach || adminUids.contains(currentUserId) || currentUserId == com.example.data.SuperAdminPolicy.SUPER_ADMIN_UID
    val existingIds = remember(messages) { messages.map { it.id }.toSet() }

    val displayed = remember(messages, expanded, searchQuery) {
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            messages.filter { m ->
                val body = com.example.data.ReplyMessageCodec.decode(m.text).bodyText
                body.lowercase().contains(q) || m.senderName.lowercase().contains(q)
            }
        } else if (expanded) messages.takeLast(40) else messages.takeLast(4)
    }

    fun buildReplyRef(m: TeamChatMessage): com.example.data.MessageReplyRef {
        val (t, pv) = com.example.data.ReplyMessageCodec.previewBodyForMessage(m.text, "text")
        return com.example.data.MessageReplyRef(
            messageId = m.id,
            senderId = m.senderUid,
            senderName = m.senderName.ifBlank { "JLSN" },
            type = t,
            previewText = pv
        )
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
                IconButton(
                    onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" },
                    modifier = Modifier.testTag("team_chat_search_btn")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = cs.searchInChatHint, tint = if (showSearchBar) StadiumGold else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                Box {
                    IconButton(
                        onClick = { showMuteMenu = true },
                        modifier = Modifier.testTag("team_chat_mute_btn")
                    ) {
                        Icon(
                            Icons.Filled.NotificationsOff,
                            contentDescription = cs.muteAction,
                            tint = if (isMuted) StadiumGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    com.example.ui.components.MuteDurationDropdownMenu(
                        expanded = showMuteMenu,
                        isMuted = isMuted,
                        strings = cs,
                        onSelectDuration = onMuteChat,
                        onUnmute = onUnmuteChat,
                        onDismiss = { showMuteMenu = false }
                    )
                }
                if (messages.size > 4) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) strings.collapseChat else strings.expandChat)
                    }
                }
            }

            if (showSearchBar) {
                com.example.ui.components.InChatSearchBar(
                    query = searchQuery,
                    matchCount = displayed.size,
                    activeMatchIndex = activeSearchIdx.coerceIn(0, (displayed.size - 1).coerceAtLeast(0)),
                    strings = cs,
                    onQueryChange = {
                        searchQuery = it
                        activeSearchIdx = 0
                    },
                    onPrevMatch = {
                        if (displayed.isNotEmpty()) {
                            activeSearchIdx = if (activeSearchIdx > 0) activeSearchIdx - 1 else displayed.lastIndex
                            highlightedMsgId = displayed[activeSearchIdx].id
                        }
                    },
                    onNextMatch = {
                        if (displayed.isNotEmpty()) {
                            activeSearchIdx = if (activeSearchIdx < displayed.lastIndex) activeSearchIdx + 1 else 0
                            highlightedMsgId = displayed[activeSearchIdx].id
                        }
                    },
                    onClose = {
                        showSearchBar = false
                        searchQuery = ""
                        highlightedMsgId = null
                    }
                )
            }

            if (pinnedMessage != null) {
                com.example.ui.components.PinnedMessageTopBanner(
                    pinned = pinnedMessage,
                    strings = cs,
                    canUnpin = canPin,
                    onJumpToPinned = {
                        expanded = true
                        highlightedMsgId = pinnedMessage.messageId
                    },
                    onUnpin = onUnpinMessage
                )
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
                        val isMsgDeleted = msg.deletedForEveryone || deletedMsgIds.contains(msg.id)
                        val canDelete = !isMsgDeleted && (msg.senderUid == currentUserId || isVerifiedCoach)
                        val decoded = remember(msg.text) { com.example.data.ReplyMessageCodec.decode(msg.text) }
                        val isHighlighted = highlightedMsgId == msg.id
                        var dragOffsetX by remember(msg.id) { mutableFloatStateOf(0f) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                                .pointerInput(msg.id, isMsgDeleted) {
                                    if (isMsgDeleted) return@pointerInput
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            if (kotlin.math.abs(dragOffsetX) >= 56f) {
                                                replyTarget = buildReplyRef(msg)
                                            }
                                            dragOffsetX = 0f
                                        },
                                        onDragCancel = { dragOffsetX = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-80f, 80f)
                                        }
                                    )
                                },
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
                                color = if (isMsgDeleted) {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                } else if (msg.senderUid == currentUserId) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        when {
                                            isHighlighted -> Modifier.border(2.dp, StadiumGold, RoundedCornerShape(12.dp))
                                            isAuthorAdmin -> Modifier.border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                            else -> Modifier
                                        }
                                    )
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { if (!isMsgDeleted) actionTargetMsg = msg }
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
                                        if (!isMsgDeleted && pinnedMessage?.messageId == msg.id) {
                                            Icon(Icons.Filled.PushPin, contentDescription = cs.pinnedMessageTitle, tint = StadiumGold, modifier = Modifier.size(12.dp))
                                        }
                                        Text(
                                            text = formatRelativeTime(msg.createdAt, strings),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isMsgDeleted) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = cs.deletedForEveryoneText,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        decoded.replyTo?.let { replyRef ->
                                            Spacer(Modifier.height(4.dp))
                                            val isOrigDeleted = deletedMsgIds.contains(replyRef.messageId) ||
                                                messages.firstOrNull { it.id == replyRef.messageId }?.deletedForEveryone == true ||
                                                !existingIds.contains(replyRef.messageId)
                                            com.example.ui.components.ReplyQuoteInsideBubble(
                                                replyTo = replyRef,
                                                isMine = msg.senderUid == currentUserId,
                                                originalDeleted = isOrigDeleted,
                                                strings = cs,
                                                onTapQuote = {
                                                    expanded = true
                                                    highlightedMsgId = replyRef.messageId
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = decoded.bodyText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (canDelete) {
                                IconButton(
                                    onClick = { deleteTargetMsg = msg }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = cs.deleteForEveryoneTitle,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            replyTarget?.let { activeReply ->
                com.example.ui.components.ReplyPreviewInputBar(
                    replyTo = activeReply,
                    strings = cs,
                    onCancel = { replyTarget = null }
                )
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
                            if (onSendMessageWithReply != null) {
                                onSendMessageWithReply(text, replyTarget)
                            } else {
                                onSendMessage(com.example.data.ReplyMessageCodec.encode(replyTarget, text, com.example.data.ReplyMessageCodec.maxTeamLimit()))
                            }
                            draft = ""
                            replyTarget = null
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

    actionTargetMsg?.let { target ->
        val isPinnedHere = pinnedMessage?.messageId == target.id
        val canDelete = target.senderUid == currentUserId || isVerifiedCoach
        com.example.ui.components.MessageContextActionsDialog(
            strings = cs,
            isPinned = isPinnedHere,
            canPin = canPin,
            canDelete = canDelete,
            canReport = false,
            cancelLabel = strings.cancel,
            deleteLabel = cs.deleteForEveryoneTitle,
            reportLabel = "",
            onReply = { replyTarget = buildReplyRef(target) },
            onTogglePin = {
                if (isPinnedHere) {
                    onUnpinMessage()
                } else {
                    val (_, pv) = com.example.data.ReplyMessageCodec.previewBodyForMessage(target.text, "text")
                    onPinMessage(
                        com.example.data.PinnedMessageRef(
                            chatKey = com.example.data.ChatStickyCodec.TEAM_CHAT_PIN_KEY,
                            messageId = target.id,
                            senderName = target.senderName,
                            previewText = pv,
                            pinnedByUid = currentUserId
                        )
                    )
                }
            },
            onDelete = { deleteTargetMsg = target },
            onReport = {},
            onDismiss = { actionTargetMsg = null }
        )
    }

    deleteTargetMsg?.let { target ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteTargetMsg = null },
            title = { Text(cs.deleteForEveryoneTitle, fontWeight = FontWeight.Bold) },
            text = { Text(cs.deleteForEveryoneConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(target.id)
                        deleteTargetMsg = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = HeartRed,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_team_msg_btn")
                ) {
                    Text(cs.deleteForEveryoneTitle, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetMsg = null }) {
                    Text(strings.cancel)
                }
            }
        )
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
