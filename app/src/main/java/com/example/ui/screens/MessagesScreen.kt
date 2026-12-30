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
    onOpenSharedReel: (DirectMessage) -> Unit = {},
    onMarkSeen: (conversationId: String, messageIds: List<String>) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {},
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
                onClose = onDismiss
            )
        } else {
            val peer = athletesMap[activePeerUid]
            val peerName = peer?.displayName?.takeIf { it.isNotBlank() }
                ?: (conversationsState as? UiState.Success)?.data
                    ?.firstOrNull { it.participantUids.contains(activePeerUid) }
                    ?.participantNames?.get(activePeerUid)
                ?: "JLSN Athlete"
            DirectChatView(
                peerUid = activePeerUid,
                peerName = peerName,
                peer = peer,
                isPeerCoach = coachUids.contains(activePeerUid),
                messagesState = messagesState,
                currentUserId = currentUserId,
                onBack = onBackFromChat,
                onSendMessage = { text -> onSendMessage(activePeerUid, peerName, text) },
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
                onOpenSharedReel = onOpenSharedReel,
                onMarkSeen = onMarkSeen,
                onShowToast = onShowToast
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
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val jpStrings = remember(strings.language) { com.example.localization.jlnsPlusStringsFor(strings.language) }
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
                fontWeight = FontWeight.Bold
            )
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
                                        text = "$previewPrefix${conv.lastMessage}",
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

@Composable
private fun DirectChatView(
    peerUid: String,
    peerName: String,
    peer: AthleteProfile?,
    isPeerCoach: Boolean,
    messagesState: UiState<List<DirectMessage>>,
    currentUserId: String,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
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
    onOpenSharedReel: (DirectMessage) -> Unit = {},
    onMarkSeen: (conversationId: String, messageIds: List<String>) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val finalStrings = remember(strings.language) { com.example.localization.finalPackageStringsFor(strings.language) }
    val updStrings = remember(strings.language) { com.example.localization.updatePackageStringsFor(strings.language) }
    val px = remember(strings.language) { com.example.localization.profileExperienceStringsFor(strings.language) }
    var draft by remember(peerUid) { mutableStateOf("") }
    var reportTargetMsg by remember { mutableStateOf<DirectMessage?>(null) }
    var deleteTargetMsg by remember { mutableStateOf<DirectMessage?>(null) }
    var showVoiceRecorder by remember(peerUid) { mutableStateOf(false) }
    var showSongDialog by remember(peerUid) { mutableStateOf(false) }
    var showWallpaperMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var visibleMessagesLimit by remember(peerUid) { mutableStateOf(40) }
    val listState = rememberLazyListState()
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val messages = remember(allMessages, visibleMessagesLimit) {
        if (allMessages.size > visibleMessagesLimit) allMessages.takeLast(visibleMessagesLimit) else allMessages
    }
    val hasOlderMessages = allMessages.size > messages.size
    val isTargetProtectedAdmin = remember(peer, peerUid, adminUids, currentUserId) {
        currentUserId != com.example.data.SuperAdminPolicy.SUPER_ADMIN_UID &&
            com.example.data.isJlnsAdminTarget(peer, peerUid, adminUids)
    }
    val wallpaper = remember(selectedWallpaperKey) {
        com.example.data.ChatWallpaperPreset.fromKey(selectedWallpaperKey)
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && !isTargetProtectedAdmin) {
            onSendMessage("[JLNS_MEDIA:$mediaQualityKey] ${px.attachPhotoBtn}")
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
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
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
            Box {
                IconButton(onClick = { showWallpaperMenu = true }, modifier = Modifier.testTag("chat_wallpaper_btn")) {
                    Icon(Icons.Filled.Wallpaper, contentDescription = px.chatWallpaperTitle, tint = com.example.ui.theme.StadiumGold)
                }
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
            }
            Box {
                IconButton(onClick = { showQualityMenu = true }, modifier = Modifier.testTag("chat_quality_btn")) {
                    Icon(Icons.Filled.HighQuality, contentDescription = px.mediaQualityTitle, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                                                    Modifier.border(1.dp, bubbleBorder, bubbleShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        ) {
                                            val isSharedReel = msg.type.equals("reel", ignoreCase = true)
                                            val isReelUnavailable = isSharedReel && (
                                                msg.videoUrl.isNullOrBlank() ||
                                                    (!msg.reelId.isNullOrBlank() && deletedReelIds.contains(msg.reelId))
                                                )
                                            val voiceSec = remember(msg.text) { com.example.data.VoiceNotePolicy.parseVoiceDurationSec(msg.text) }
                                            val songRef = remember(msg.text) { com.example.data.VoiceNotePolicy.parseSongMessage(msg.text) }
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
                                                        caption = com.example.data.VoiceNotePolicy.stripVoiceTag(msg.text),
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
                                                        text = msg.text,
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
        } else if (showVoiceRecorder) {
            com.example.ui.components.VoiceNoteRecorderBar(
                s = px,
                onSendVoice = { durSec ->
                    val safeDur = com.example.data.VoiceNotePolicy.validateDurationSec(durSec)
                    onSendMessage(com.example.data.VoiceNotePolicy.encodeVoiceMessage(safeDur))
                    showVoiceRecorder = false
                },
                onPermissionDenied = { msg -> onShowToast(msg) },
                onCancel = { showVoiceRecorder = false }
            )
        } else {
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
                            onSendMessage(text)
                            draft = ""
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

    if (showSongDialog) {
        com.example.ui.components.ExternalSongAttachmentDialog(
            s = px,
            onAttach = { song ->
                onSendMessage(com.example.data.VoiceNotePolicy.encodeSongMessage(song))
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
