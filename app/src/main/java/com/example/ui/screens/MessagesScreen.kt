package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.data.AthleteProfile
import com.example.data.Conversation
import com.example.data.DirectMessage
import com.example.data.TrackDiscipline
import com.example.data.UiState
import com.example.localization.LocalAppStrings
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.VerifiedJlsnBadge
import com.example.ui.components.formatRelativeTime

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt

@Composable
fun MessagesScreen(
    conversationsState: UiState<List<Conversation>>,
    messagesState: UiState<List<DirectMessage>>,
    athletes: List<AthleteProfile>,
    coachUids: Set<String>,
    currentUserId: String,
    activePeerUid: String?,
    onSelectPeer: (String) -> Unit,
    onBackFromChat: () -> Unit,
    onSendMessage: (peerUid: String, peerName: String, text: String) -> Unit,
    onSendMessageWithReply: ((peerUid: String, peerName: String, text: String, replyTo: com.example.data.MessageReplyRef?) -> Unit)? = null,
    onDeleteMessage: (conversationId: String, messageId: String) -> Unit,
    onReportMessage: (DirectMessage, peerName: String, reason: String) -> Unit = { _, _, _ -> },
    apexCustomization: com.example.ui.components.ApexCustomizationState = com.example.ui.components.ApexCustomizationState(),
    onSwitchApexSlot: (String) -> Unit = {},
    jlnsPlusActive: Boolean = false,
    ghostChatEnabled: Boolean = false,
    chatFontKey: String = "DEFAULT",
    adminUids: Set<String> = emptySet(),
    chatWallpapers: Map<String, String> = emptyMap(),
    mediaQualityKey: String = "STANDARD",
    onSetChatWallpaper: (peerUid: String, presetKey: String) -> Unit = { _, _ -> },
    onChangeMediaQuality: (String) -> Unit = {},
    onOpenPeerProfile: ((String) -> Unit)? = null,
    deletedReelIds: Set<String> = emptySet(),
    deletedMsgIds: Set<String> = emptySet(),
    pinnedMessages: Map<String, com.example.data.PinnedMessageRef> = emptyMap(),
    mutedUntilMap: Map<String, Long> = emptyMap(),
    blockedUids: Set<String> = emptySet(),
    onPinMessage: (chatKey: String, ref: com.example.data.PinnedMessageRef) -> Unit = { _, _ -> },
    onUnpinMessage: (chatKey: String) -> Unit = {},
    onMuteChat: (chatKey: String, option: com.example.data.MuteDurationOption) -> Unit = { _, _ -> },
    onUnmuteChat: (chatKey: String) -> Unit = {},
    onToggleBlockUser: (peerUid: String) -> Unit = {},
    onOpenSharedReel: (DirectMessage) -> Unit = {},
    onMarkSeen: (conversationId: String, messageIds: List<String>) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {},
    onOpenGroupCall: (() -> Unit)? = null,
    onStartDirectCall: ((peerUid: String, mode: com.example.data.CallMode) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler {
        if (activePeerUid != null) onBackFromChat() else onDismiss()
    }

    val athletesMap = remember(athletes) {
        athletes.associateBy { it.userId.ifBlank { it.id } }
    }
    val teammates = remember(athletes, currentUserId, adminUids) {
        athletes.filter {
            val uid = it.userId.ifBlank { it.id }
            uid != currentUserId &&
                (currentUserId == com.example.data.SuperAdminPolicy.SUPER_ADMIN_UID ||
                    !com.example.data.isJlnsAdminTarget(it, uid, adminUids))
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        if (activePeerUid == null) {
            ConversationsInbox(
                conversationsState = conversationsState,
                teammates = teammates,
                athletesMap = athletesMap,
                coachUids = coachUids,
                currentUserId = currentUserId,
                onSelectPeer = onSelectPeer,
                jlnsPlusActive = jlnsPlusActive,
                ghostChatEnabled = ghostChatEnabled,
                onOpenGroupCall = onOpenGroupCall,
                onClose = onDismiss
            )
        } else {
            val peer = athletesMap[activePeerUid]
            val peerName = peer?.displayName?.takeIf { it.isNotBlank() }
                ?: (conversationsState as? UiState.Success)?.data
                    ?.firstOrNull { it.participantUids.contains(activePeerUid) }
                    ?.participantNames?.get(activePeerUid)
                ?: "JLSN Athlete"
            val chatKey = com.example.data.JlsnRepository.conversationIdFor(currentUserId, activePeerUid)
            DirectChatView(
                chatKey = chatKey,
                peerUid = activePeerUid,
                peerName = peerName,
                peer = peer,
                isPeerCoach = coachUids.contains(activePeerUid),
                messagesState = messagesState,
                currentUserId = currentUserId,
                onBack = onBackFromChat,
                onSendMessage = { text, replyTo ->
                    if (onSendMessageWithReply != null) {
                        onSendMessageWithReply(activePeerUid, peerName, text, replyTo)
                    } else {
                        val encoded = com.example.data.ReplyMessageCodec.encode(replyTo, text)
                        onSendMessage(activePeerUid, peerName, encoded)
                    }
                },
                onDeleteMessage = onDeleteMessage,
                onReportMessage = { msg, reason -> onReportMessage(msg, peerName, reason) },
                apexCustomization = apexCustomization,
                onSwitchApexSlot = onSwitchApexSlot,
                jlnsPlusActive = jlnsPlusActive,
                chatFontKey = chatFontKey,
                adminUids = adminUids,
                selectedWallpaperKey = chatWallpapers[activePeerUid] ?: "DEFAULT",
                mediaQualityKey = mediaQualityKey,
                onSetWallpaper = { presetKey -> onSetChatWallpaper(activePeerUid, presetKey) },
                onChangeMediaQuality = onChangeMediaQuality,
                onOpenPeerProfile = onOpenPeerProfile?.let { cb -> { cb(activePeerUid) } },
                deletedReelIds = deletedReelIds,
                deletedMsgIds = deletedMsgIds,
                pinnedMessage = pinnedMessages[chatKey],
                isMuted = com.example.data.ChatStickyCodec.isMutedNow(mutedUntilMap, chatKey),
                isBlocked = blockedUids.contains(activePeerUid),
                onPinMessage = { ref -> onPinMessage(chatKey, ref) },
                onUnpinMessage = { onUnpinMessage(chatKey) },
                onMuteChat = { opt -> onMuteChat(chatKey, opt) },
                onUnmuteChat = { onUnmuteChat(chatKey) },
                onToggleBlockUser = { onToggleBlockUser(activePeerUid) },
                onOpenSharedReel = onOpenSharedReel,
                onMarkSeen = onMarkSeen,
                onShowToast = onShowToast,
                onStartDirectCall = onStartDirectCall?.let { cb -> { mode -> cb(activePeerUid, mode) } }
            )
        }
    }
}

@Composable
private fun ConversationsInbox(
    conversationsState: UiState<List<Conversation>>,
    teammates: List<AthleteProfile>,
    athletesMap: Map<String, AthleteProfile>,
    coachUids: Set<String>,
    currentUserId: String,
    onSelectPeer: (String) -> Unit,
    jlnsPlusActive: Boolean = false,
    ghostChatEnabled: Boolean = false,
    onOpenGroupCall: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val jpStrings = remember(strings.language) { com.example.localization.jlnsPlusStringsFor(strings.language) }
    val callStrings = remember(strings.language) { com.example.localization.callStringsFor(strings.language) }
    var ghostPreviewPair by remember { mutableStateOf<Pair<String, String>?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("messages_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.close
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = strings.messagesTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (onOpenGroupCall != null) {
                IconButton(
                    onClick = onOpenGroupCall,
                    modifier = Modifier.testTag("messages_group_call_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GroupAdd,
                        contentDescription = callStrings.groupCallBtn,
                        tint = com.example.ui.theme.StadiumGold
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            if (teammates.isNotEmpty()) {
                item(key = "dm_teammates_heading") {
                    Text(
                        text = strings.teammatesTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                item(key = "dm_teammates_strip") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(teammates, key = { it.userId.ifBlank { it.id } }) { athlete ->
                            val uid = athlete.userId.ifBlank { athlete.id }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPeer(uid) }
                                    .padding(vertical = 4.dp)
                                    .testTag("dm_peer_${uid}")
                            ) {
                                AthleteAvatar(
                                    name = athlete.displayName.ifBlank { "J" },
                                    avatarPreset = athlete.avatarPreset,
                                    avatarBase64 = athlete.avatarBase64,
                                    size = 54.dp,
                                    hasStoryRing = coachUids.contains(uid)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = athlete.displayName.split(" ").firstOrNull() ?: "JLSN",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            when (conversationsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = conversationsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val list = conversationsState.data
                    if (list.isEmpty()) {
                        item(key = "dm_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 56.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = strings.noConversationsYet,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = strings.noConversationsHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        items(list, key = { it.id }) { conv ->
                            val otherUid = conv.participantUids.firstOrNull { it != currentUserId }.orEmpty()
                            val peer = athletesMap[otherUid]
                            val otherName = peer?.displayName?.takeIf { it.isNotBlank() }
                                ?: conv.participantNames[otherUid]
                                ?: "JLSN Athlete"
                            val previewPrefix = if (conv.lastSenderUid == currentUserId) strings.youPrefix else ""

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (otherUid.isNotBlank()) onSelectPeer(otherUid) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("conversation_row_${conv.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AthleteAvatar(
                                    name = otherName,
                                    avatarPreset = peer?.avatarPreset ?: "navy",
                                    avatarBase64 = peer?.avatarBase64,
                                    size = 52.dp,
                                    hasStoryRing = coachUids.contains(otherUid)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = otherName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (coachUids.contains(otherUid)) {
                                            CoachVerifiedBadge(label = strings.coachBadge)
                                        } else if (peer != null && (peer.blueBadge || peer.isVerified || peer.verifiedBadge)) {
                                            VerifiedJlsnBadge()
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "$previewPrefix${com.example.data.ReplyMessageCodec.decode(conv.lastMessage).bodyText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (jlnsPlusActive && ghostChatEnabled && conv.lastMessage.isNotBlank()) {
                                    IconButton(
                                        onClick = { ghostPreviewPair = otherName to conv.lastMessage },
                                        modifier = Modifier.testTag("ghost_preview_btn_${conv.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.VisibilityOff,
                                            contentDescription = jpStrings.ghostPreviewBtn,
                                            tint = com.example.ui.theme.StadiumGoldBright,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = formatRelativeTime(conv.updatedAt ?: conv.createdAt, strings),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(start = 80.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    ghostPreviewPair?.let { (name, preview) ->
        com.example.ui.components.JlnsPlusGhostPreviewDialog(
            s = jpStrings,
            peerName = name,
            previewText = preview,
            onDismiss = { ghostPreviewPair = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DirectChatView(
    chatKey: String,
    peerUid: String,
    peerName: String,
    peer: AthleteProfile?,
    isPeerCoach: Boolean,
    messagesState: UiState<List<DirectMessage>>,
    currentUserId: String,
    onBack: () -> Unit,
    onSendMessage: (String, com.example.data.MessageReplyRef?) -> Unit,
    onDeleteMessage: (conversationId: String, messageId: String) -> Unit,
    onReportMessage: (DirectMessage, String) -> Unit = { _, _ -> },
    apexCustomization: com.example.ui.components.ApexCustomizationState = com.example.ui.components.ApexCustomizationState(),
    onSwitchApexSlot: (String) -> Unit = {},
    jlnsPlusActive: Boolean = false,
    chatFontKey: String = "DEFAULT",
    adminUids: Set<String> = emptySet(),
    selectedWallpaperKey: String = "DEFAULT",
    mediaQualityKey: String = "STANDARD",
    onSetWallpaper: (String) -> Unit = {},
    onChangeMediaQuality: (String) -> Unit = {},
    onOpenPeerProfile: (() -> Unit)? = null,
    deletedReelIds: Set<String> = emptySet(),
    deletedMsgIds: Set<String> = emptySet(),
    pinnedMessage: com.example.data.PinnedMessageRef? = null,
    isMuted: Boolean = false,
    isBlocked: Boolean = false,
    onPinMessage: (com.example.data.PinnedMessageRef) -> Unit = {},
    onUnpinMessage: () -> Unit = {},
    onMuteChat: (com.example.data.MuteDurationOption) -> Unit = {},
    onUnmuteChat: () -> Unit = {},
    onToggleBlockUser: () -> Unit = {},
    onOpenSharedReel: (DirectMessage) -> Unit = {},
    onMarkSeen: (conversationId: String, messageIds: List<String>) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {},
    onStartDirectCall: ((com.example.data.CallMode) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val finalStrings = remember(strings.language) { com.example.localization.finalPackageStringsFor(strings.language) }
    val updStrings = remember(strings.language) { com.example.localization.updatePackageStringsFor(strings.language) }
    val px = remember(strings.language) { com.example.localization.profileExperienceStringsFor(strings.language) }
    val cs = remember(strings.language) { com.example.localization.chatAndSessionStringsFor(strings.language) }
    var draft by remember(peerUid) { mutableStateOf("") }
    var replyTarget by remember(peerUid) { mutableStateOf<com.example.data.MessageReplyRef?>(null) }
    var actionTargetMsg by remember { mutableStateOf<DirectMessage?>(null) }
    var reportTargetMsg by remember { mutableStateOf<DirectMessage?>(null) }
    var deleteTargetMsg by remember { mutableStateOf<DirectMessage?>(null) }
    var showVoiceRecorder by remember(peerUid) { mutableStateOf(false) }
    var showSongDialog by remember(peerUid) { mutableStateOf(false) }
    var showWallpaperMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showMuteMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember(peerUid) { mutableStateOf(false) }
    var searchQuery by remember(peerUid) { mutableStateOf("") }
    var activeSearchIdx by remember(peerUid) { mutableIntStateOf(0) }
    var visibleMessagesLimit by remember(peerUid) { mutableStateOf(40) }
    val listState = rememberLazyListState()
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val messages = remember(allMessages, visibleMessagesLimit, searchQuery) {
        if (searchQuery.isNotBlank() || allMessages.size <= visibleMessagesLimit) allMessages
        else allMessages.takeLast(visibleMessagesLimit)
    }
    val existingMsgIds = remember(allMessages) { allMessages.map { it.id }.toSet() }
    val hasOlderMessages = allMessages.size > messages.size
    val searchMatches = remember(messages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) emptyList()
        else messages.mapIndexedNotNull { idx, m ->
            val decoded = com.example.data.ReplyMessageCodec.decode(m.text).bodyText
            val hit = decoded.lowercase().contains(q) ||
                m.reelCaption.orEmpty().lowercase().contains(q) ||
                m.senderName.lowercase().contains(q)
            if (hit) idx else null
        }
    }
    val isTargetProtectedAdmin = remember(peer, peerUid, adminUids, currentUserId) {
        currentUserId != com.example.data.SuperAdminPolicy.SUPER_ADMIN_UID &&
            com.example.data.isJlnsAdminTarget(peer, peerUid, adminUids)
    }
    val wallpaper = remember(selectedWallpaperKey) {
        com.example.data.ChatWallpaperPreset.fromKey(selectedWallpaperKey)
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val headerOffset = if (hasOlderMessages) 1 else 0

    fun buildReplyRef(m: DirectMessage): com.example.data.MessageReplyRef {
        val (mType, preview) = com.example.data.ReplyMessageCodec.previewBodyForMessage(m.text, m.type, m.reelCaption)
        return com.example.data.MessageReplyRef(
            messageId = m.id,
            senderId = m.senderUid,
            senderName = m.senderName.ifBlank { if (m.senderUid == currentUserId) "Me" else peerName },
            type = mType,
            previewText = preview
        )
    }

    fun jumpToMessageById(targetId: String) {
        val allIdx = allMessages.indexOfFirst { it.id == targetId }
        if (allIdx < 0) return
        if (allMessages.size > visibleMessagesLimit && allIdx < allMessages.size - visibleMessagesLimit) {
            visibleMessagesLimit = allMessages.size
        }
        scope.launch {
            val targetIdx = messages.indexOfFirst { it.id == targetId }.takeIf { it >= 0 } ?: allIdx
            listState.animateScrollToItem((targetIdx + headerOffset).coerceAtLeast(0))
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && !isTargetProtectedAdmin && !isBlocked) {
            onSendMessage("[JLNS_MEDIA:$mediaQualityKey] ${px.attachPhotoBtn}", replyTarget)
            replyTarget = null
            // Save optional copy using zero-broad-permission Scoped Storage (MediaStore).
            scope.launch {
                com.example.data.ScopedMediaHelper.saveImageCopyToScopedGallery(
                    context = context.applicationContext,
                    sourceUri = uri
                ).onSuccess {
                    onShowToast(px.mediaSavedMsg)
                }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && searchQuery.isBlank()) {
            listState.animateScrollToItem(messages.lastIndex + headerOffset)
        }
    }
    LaunchedEffect(searchQuery, searchMatches) {
        if (searchMatches.isNotEmpty()) {
            val safe = searchMatches.lastIndex
            activeSearchIdx = safe
            listState.animateScrollToItem(searchMatches[safe] + headerOffset)
        } else {
            activeSearchIdx = 0
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("chat_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.close
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (onOpenPeerProfile != null) {
                            Modifier.clickable(onClick = onOpenPeerProfile)
                        } else Modifier
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AthleteAvatar(
                    name = peerName,
                    avatarPreset = peer?.avatarPreset ?: "navy",
                    avatarBase64 = peer?.avatarBase64,
                    size = 40.dp,
                    hasStoryRing = isPeerCoach
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = peerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPeerCoach) {
                            CoachVerifiedBadge(label = strings.coachBadge)
                        } else {
                            VerifiedJlsnBadge()
                        }
                    }
                    peer?.let {
                        Text(
                            text = "@${it.handle.ifBlank { "jlsn" }} • ${strings.disciplineLabel(TrackDiscipline.fromKey(it.specialty))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (onStartDirectCall != null && !isTargetProtectedAdmin && !isBlocked) {
                val hxCall = remember(strings.language) { com.example.localization.expandedHubStringsFor(strings.language) }
                IconButton(
                    onClick = { onStartDirectCall(com.example.data.CallMode.AUDIO) },
                    modifier = Modifier.testTag("chat_audio_call_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = hxCall.callAudioBtn,
                        tint = com.example.ui.theme.StadiumGold
                    )
                }
                IconButton(
                    onClick = { onStartDirectCall(com.example.data.CallMode.VIDEO) },
                    modifier = Modifier.testTag("chat_video_call_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = hxCall.callVideoBtn,
                        tint = com.example.ui.theme.LaneTeal
                    )
                }
            }
            IconButton(
                onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" },
                modifier = Modifier.testTag("chat_search_toggle_btn")
            ) {
                Icon(Icons.Filled.Search, contentDescription = cs.searchInChatHint, tint = if (showSearchBar) com.example.ui.theme.StadiumGold else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.testTag("chat_more_menu_btn")) {
                    Icon(Icons.Filled.MoreVert, contentDescription = null)
                }
                DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isMuted) cs.unmuteAction else cs.muteAction) },
                        leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = if (isMuted) com.example.ui.theme.StadiumGold else MaterialTheme.colorScheme.onSurfaceVariant) },
                        onClick = {
                            showMoreMenu = false
                            showMuteMenu = true
                        }
                    )
                    if (!isTargetProtectedAdmin) {
                        DropdownMenuItem(
                            text = { Text(if (isBlocked) cs.unblockUserAction else cs.blockUserAction, color = if (isBlocked) com.example.ui.theme.LaneTeal else com.example.ui.theme.HeartRed) },
                            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = if (isBlocked) com.example.ui.theme.LaneTeal else com.example.ui.theme.HeartRed) },
                            onClick = {
                                showMoreMenu = false
                                onToggleBlockUser()
                                onShowToast(if (isBlocked) cs.unblockedToast else cs.blockedToast)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(px.chatWallpaperTitle) },
                        leadingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null, tint = com.example.ui.theme.StadiumGold) },
                        onClick = {
                            showMoreMenu = false
                            showWallpaperMenu = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(px.mediaQualityTitle) },
                        leadingIcon = { Icon(Icons.Filled.HighQuality, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            showQualityMenu = true
                        }
                    )
                }
                com.example.ui.components.MuteDurationDropdownMenu(
                    expanded = showMuteMenu,
                    isMuted = isMuted,
                    strings = cs,
                    onSelectDuration = { opt ->
                        onMuteChat(opt)
                        onShowToast("${cs.mutedToast} (${cs.muteLabel(opt)})")
                    },
                    onUnmute = {
                        onUnmuteChat()
                        onShowToast(cs.unmutedToast)
                    },
                    onDismiss = { showMuteMenu = false }
                )
                DropdownMenu(expanded = showWallpaperMenu, onDismissRequest = { showWallpaperMenu = false }) {
                    com.example.data.ChatWallpaperPreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = { Text(px.wallpaperLabel(preset), fontWeight = if (preset == wallpaper) FontWeight.Bold else FontWeight.Normal) },
                            onClick = {
                                showWallpaperMenu = false
                                onSetWallpaper(preset.key)
                            }
                        )
                    }
                }
                DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                    com.example.data.MediaQualityPreset.entries.forEach { q ->
                        DropdownMenuItem(
                            text = { Text(px.mediaQualityLabel(q), fontWeight = if (q.key == mediaQualityKey) FontWeight.Bold else FontWeight.Normal) },
                            onClick = {
                                showQualityMenu = false
                                onChangeMediaQuality(q.key)
                            }
                        )
                    }
                }
            }
        }
        if (isMuted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = com.example.ui.theme.StadiumGold, modifier = Modifier.size(14.dp))
                Text(cs.mutedBadge, style = MaterialTheme.typography.labelSmall, color = com.example.ui.theme.StadiumGold)
            }
        }
        if (showSearchBar) {
            com.example.ui.components.InChatSearchBar(
                query = searchQuery,
                matchCount = searchMatches.size,
                activeMatchIndex = activeSearchIdx.coerceIn(0, (searchMatches.size - 1).coerceAtLeast(0)),
                strings = cs,
                onQueryChange = { searchQuery = it },
                onPrevMatch = {
                    if (searchMatches.isNotEmpty()) {
                        activeSearchIdx = if (activeSearchIdx > 0) activeSearchIdx - 1 else searchMatches.lastIndex
                        scope.launch { listState.animateScrollToItem(searchMatches[activeSearchIdx] + headerOffset) }
                    }
                },
                onNextMatch = {
                    if (searchMatches.isNotEmpty()) {
                        activeSearchIdx = if (activeSearchIdx < searchMatches.lastIndex) activeSearchIdx + 1 else 0
                        scope.launch { listState.animateScrollToItem(searchMatches[activeSearchIdx] + headerOffset) }
                    }
                },
                onClose = {
                    showSearchBar = false
                    searchQuery = ""
                }
            )
        }
        if (pinnedMessage != null) {
            com.example.ui.components.PinnedMessageTopBanner(
                pinned = pinnedMessage,
                strings = cs,
                canUnpin = true,
                onJumpToPinned = { jumpToMessageById(pinnedMessage.messageId) },
                onUnpin = {
                    onUnpinMessage()
                    onShowToast(cs.unpinnedToast)
                }
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        com.example.ui.components.ApexChatHeaderBar(
            state = apexCustomization,
            strings = updStrings,
            onSwitchSlot = onSwitchApexSlot
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.Color(wallpaper.topHex),
                            androidx.compose.ui.graphics.Color(wallpaper.bottomHex)
                        )
                    )
                )
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = messagesState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.noMessagesYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LaunchedEffect(messages, currentUserId) {
                            val firstConvId = messages.firstOrNull()?.conversationId.orEmpty()
                            val unseenIds = messages
                                .filter { it.senderUid != currentUserId && !it.seenByUids.contains(currentUserId) }
                                .map { it.id }
                            if (firstConvId.isNotBlank() && unseenIds.isNotEmpty()) {
                                onMarkSeen(firstConvId, unseenIds)
                            }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hasOlderMessages) {
                                item(key = "load_older_messages") {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        OutlinedButton(
                                            onClick = { visibleMessagesLimit += 30 },
                                            modifier = Modifier.height(48.dp).testTag("chat_load_older_btn")
                                        ) {
                                            Text(px.loadMoreLabel)
                                        }
                                    }
                                }
                            }
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderUid == currentUserId
                                val decoded = remember(msg.text) { com.example.data.ReplyMessageCodec.decode(msg.text) }
                                val bodyText = decoded.bodyText
                                val isSearchHit = searchQuery.isNotBlank() && searchMatches.getOrNull(activeSearchIdx)?.let { messages.getOrNull(it)?.id == msg.id } == true
                                val isPinnedHere = pinnedMessage?.messageId == msg.id
                                var dragOffsetX by remember(msg.id) { mutableFloatStateOf(0f) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                                        .pointerInput(msg.id, isBlocked, isTargetProtectedAdmin) {
                                            if (isBlocked || isTargetProtectedAdmin) return@pointerInput
                                            detectHorizontalDragGestures(
                                                onDragEnd = {
                                                    if (kotlin.math.abs(dragOffsetX) >= 56f) {
                                                        replyTarget = buildReplyRef(msg)
                                                    }
                                                    dragOffsetX = 0f
                                                },
                                                onDragCancel = { dragOffsetX = 0f },
                                                onHorizontalDrag = { _, dragAmount ->
                                                    dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-84f, 84f)
                                                }
                                            )
                                        },
                                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    if (isMine) {
                                        IconButton(
                                            onClick = { deleteTargetMsg = msg },
                                            modifier = Modifier.testTag("delete_dm_${msg.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = strings.deleteMessage,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    val useApex = apexCustomization.isEffectivelyActive
                                    val bubbleColor = if (isMine && useApex) {
                                        when (apexCustomization.activeBubbleStyle) {
                                            com.example.ui.components.ApexBubbleStyle.CLASSIC -> MaterialTheme.colorScheme.primary
                                            com.example.ui.components.ApexBubbleStyle.TRACK_GOLD -> androidx.compose.ui.graphics.Color(0xFF1C1709)
                                            com.example.ui.components.ApexBubbleStyle.EMBER_OUTLINE -> androidx.compose.ui.graphics.Color(0xFF1F120A)
                                            com.example.ui.components.ApexBubbleStyle.TEAL_APEX -> androidx.compose.ui.graphics.Color(0xFF0A1D1A)
                                        }
                                    } else if (isMine) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    val bubbleBorder = when {
                                        isSearchHit -> com.example.ui.theme.StadiumGold
                                        isPinnedHere -> com.example.ui.theme.StadiumGold.copy(alpha = 0.7f)
                                        useApex && isMine -> apexCustomization.activeAccentColor
                                        !isMine -> if (useApex) apexCustomization.activeAccentColor.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                                        else -> null
                                    }
                                    val bubbleShape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (isMine) 18.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 18.dp
                                    )
                                    Surface(
                                        color = bubbleColor,
                                        shape = bubbleShape,
                                        modifier = Modifier
                                            .widthIn(max = 280.dp)
                                            .then(
                                                if (bubbleBorder != null) {
                                                    Modifier.border(if (isSearchHit) 2.dp else 1.dp, bubbleBorder, bubbleShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .combinedClickable(
                                                onClick = {},
                                                onLongClick = { actionTargetMsg = msg }
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        ) {
                                            decoded.replyTo?.let { replyRef ->
                                                val isOriginalDeleted = deletedMsgIds.contains(replyRef.messageId) || !existingMsgIds.contains(replyRef.messageId)
                                                com.example.ui.components.ReplyQuoteInsideBubble(
                                                    replyTo = replyRef,
                                                    isMine = isMine,
                                                    originalDeleted = isOriginalDeleted,
                                                    strings = cs,
                                                    onTapQuote = { jumpToMessageById(replyRef.messageId) }
                                                )
                                            }
                                            val isSharedReel = msg.type.equals("reel", ignoreCase = true)
                                            val isReelUnavailable = isSharedReel && (
                                                msg.videoUrl.isNullOrBlank() ||
                                                    (!msg.reelId.isNullOrBlank() && deletedReelIds.contains(msg.reelId))
                                                )
                                            val voiceSec = remember(bodyText) { com.example.data.VoiceNotePolicy.parseVoiceDurationSec(bodyText) }
                                            val songRef = remember(bodyText) { com.example.data.VoiceNotePolicy.parseSongMessage(bodyText) }
                                            when {
                                                isSharedReel -> {
                                                    com.example.ui.components.SharedReelChatBubbleCard(
                                                        message = msg,
                                                        isUnavailable = isReelUnavailable,
                                                        language = strings.language,
                                                        onOpenReel = { onOpenSharedReel(msg) }
                                                    )
                                                }
                                                voiceSec != null -> {
                                                    com.example.ui.components.VoiceNoteBubble(
                                                        durationSec = voiceSec,
                                                        caption = com.example.data.VoiceNotePolicy.stripVoiceTag(bodyText),
                                                        isMine = isMine,
                                                        s = px
                                                    )
                                                }
                                                songRef != null -> {
                                                    com.example.ui.components.ExternalSongChip(song = songRef, s = px)
                                                }
                                                else -> {
                                                    val msgFont = remember(msg.fontStyle, isMine, jlnsPlusActive, chatFontKey) {
                                                        val key = when {
                                                            !msg.fontStyle.isNullOrBlank() -> msg.fontStyle
                                                            isMine && jlnsPlusActive -> chatFontKey
                                                            else -> "DEFAULT"
                                                        }
                                                        com.example.data.JlnsPlusFontStyle.fromKey(key)
                                                    }
                                                    Text(
                                                        text = bodyText,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontFamily = msgFont.fontFamily,
                                                            fontWeight = msgFont.fontWeight,
                                                            fontStyle = msgFont.fontStyle
                                                        ),
                                                        color = if (isMine) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            val isSeenByPeer = isMine && msg.seenByUids.any { it != currentUserId }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                if (isPinnedHere) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PushPin,
                                                        contentDescription = cs.pinnedMessageTitle,
                                                        tint = com.example.ui.theme.StadiumGold,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                                Text(
                                                    text = formatRelativeTime(msg.createdAt, strings),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isMine) {
                                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                if (isSeenByPeer) {
                                                    Text(
                                                        text = "Vu",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = com.example.ui.theme.LaneTeal
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (!isMine) {
                                        IconButton(
                                            onClick = { reportTargetMsg = msg },
                                            modifier = Modifier.testTag("report_dm_${msg.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Flag,
                                                contentDescription = finalStrings.reportActionLabel,
                                                tint = com.example.ui.theme.StadiumGold.copy(alpha = 0.8f),
                                                modifier = Modifier.size(16.dp)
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (isTargetProtectedAdmin) {
            Surface(
                color = com.example.ui.theme.StadiumGold.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .border(1.dp, com.example.ui.theme.StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .testTag("chat_admin_protected_banner"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = com.example.ui.theme.StadiumGold)
                    Text(px.adminProtectedNoDm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        } else if (isBlocked) {
            Surface(
                color = com.example.ui.theme.HeartRed.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .border(1.dp, com.example.ui.theme.HeartRed.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .testTag("chat_blocked_banner"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, tint = com.example.ui.theme.HeartRed)
                    Text(cs.blockedBanner, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        onToggleBlockUser()
                        onShowToast(cs.unblockedToast)
                    }) {
                        Text(cs.unblockUserAction, color = com.example.ui.theme.LaneTeal, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (showVoiceRecorder) {
            com.example.ui.components.VoiceNoteRecorderBar(
                s = px,
                onSendVoice = { durSec ->
                    val safeDur = com.example.data.VoiceNotePolicy.validateDurationSec(durSec)
                    onSendMessage(com.example.data.VoiceNotePolicy.encodeVoiceMessage(safeDur), replyTarget)
                    replyTarget = null
                    showVoiceRecorder = false
                },
                onPermissionDenied = { msg -> onShowToast(msg) },
                onCancel = { showVoiceRecorder = false }
            )
        } else {
            replyTarget?.let { activeReply ->
                com.example.ui.components.ReplyPreviewInputBar(
                    replyTo = activeReply,
                    strings = cs,
                    onCancel = { replyTarget = null }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("dm_attach_photo_btn")
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = px.attachPhotoBtn, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = { showSongDialog = true },
                    modifier = Modifier.testTag("dm_attach_song_btn")
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = px.attachSongBtn, tint = com.example.ui.theme.StadiumGold)
                }
                IconButton(
                    onClick = { showVoiceRecorder = true },
                    modifier = Modifier.testTag("dm_voice_btn")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = px.voiceRecordBtn, tint = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 600) draft = it },
                    placeholder = { Text(strings.typeMessagePlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    maxLines = 3,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dm_input_field")
                )
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        val text = draft.trim()
                        if (text.isNotBlank()) {
                            onSendMessage(text, replyTarget)
                            draft = ""
                            replyTarget = null
                        }
                    },
                    enabled = draft.trim().isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dm_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.sendMessage,
                        tint = if (draft.trim().isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }

    actionTargetMsg?.let { target ->
        val isPinnedHere = pinnedMessage?.messageId == target.id
        com.example.ui.components.MessageContextActionsDialog(
            strings = cs,
            isPinned = isPinnedHere,
            canPin = true,
            canDelete = target.senderUid == currentUserId,
            canReport = target.senderUid != currentUserId,
            cancelLabel = strings.cancel,
            deleteLabel = strings.deleteMessage,
            reportLabel = finalStrings.reportActionLabel,
            onReply = { replyTarget = buildReplyRef(target) },
            onTogglePin = {
                if (isPinnedHere) {
                    onUnpinMessage()
                    onShowToast(cs.unpinnedToast)
                } else {
                    val (_, preview) = com.example.data.ReplyMessageCodec.previewBodyForMessage(target.text, target.type, target.reelCaption)
                    onPinMessage(
                        com.example.data.PinnedMessageRef(
                            chatKey = chatKey,
                            messageId = target.id,
                            senderName = target.senderName.ifBlank { peerName },
                            previewText = preview,
                            pinnedByUid = currentUserId
                        )
                    )
                    onShowToast(cs.pinnedToast)
                }
            },
            onDelete = { deleteTargetMsg = target },
            onReport = { reportTargetMsg = target },
            onDismiss = { actionTargetMsg = null }
        )
    }

    if (showSongDialog) {
        com.example.ui.components.ExternalSongAttachmentDialog(
            s = px,
            onAttach = { song ->
                onSendMessage(com.example.data.VoiceNotePolicy.encodeSongMessage(song), replyTarget)
                replyTarget = null
                showSongDialog = false
            },
            onDismiss = { showSongDialog = false }
        )
    }

    reportTargetMsg?.let { target ->
        com.example.ui.components.QuickReportDialog(
            strings = finalStrings,
            sendLabel = strings.send,
            cancelLabel = strings.cancel,
            onSubmit = { reason ->
                onReportMessage(target, reason)
                reportTargetMsg = null
            },
            onDismiss = { reportTargetMsg = null }
        )
    }

    deleteTargetMsg?.let { target ->
        val delTitle = when (strings.language) {
            com.example.localization.AppLanguage.AR -> "حذف للجميع"
            com.example.localization.AppLanguage.FR -> "Supprimer pour tous"
            com.example.localization.AppLanguage.EN -> "Delete for everyone"
        }
        val delBody = when (strings.language) {
            com.example.localization.AppLanguage.AR -> "هل تريد حذف هذه الرسالة من المحادثة لدى الطرفين؟"
            com.example.localization.AppLanguage.FR -> "Supprimer ce message de la discussion pour les deux participants ?"
            com.example.localization.AppLanguage.EN -> "Remove this message from the conversation for both participants?"
        }
        AlertDialog(
            onDismissRequest = { deleteTargetMsg = null },
            title = { Text(delTitle, fontWeight = FontWeight.Bold) },
            text = { Text(delBody) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(target.conversationId, target.id)
                        deleteTargetMsg = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.example.ui.theme.HeartRed,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_dm_btn")
                ) {
                    Text(delTitle, fontWeight = FontWeight.Bold)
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
