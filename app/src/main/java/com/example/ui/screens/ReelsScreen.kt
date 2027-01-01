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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.Conversation
import com.example.data.JlsnRole
import com.example.data.ReelItem
import com.example.data.ReelUploadPolicy
import com.example.localization.AppLanguage
import com.example.localization.ReelsAndDhaivStrings
import com.example.ui.components.ReelSharePickerDialog
import com.example.ui.components.ReelUploadDialog
import com.example.ui.components.ReelVideoPlayerBox
import com.example.ui.components.SelectedReelVideo
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField

@Composable
fun ReelsScreen(
    strings: ReelsAndDhaivStrings,
    reels: List<ReelItem>,
    likedIds: Set<String>,
    dataSaverEnabled: Boolean,
    currentRole: JlsnRole,
    currentUserId: String = "",
    isVerifiedSuperAdmin: Boolean = false,
    extendedDurationAllowed: Boolean = false,
    athletes: List<AthleteProfile> = emptyList(),
    conversations: List<Conversation> = emptyList(),
    adminUids: Set<String> = emptySet(),
    blockedUids: Set<String> = emptySet(),
    initialReelId: String? = null,
    deletedReelIds: Set<String> = emptySet(),
    fallbackSharedReel: ReelItem? = null,
    isUploading: Boolean = false,
    uploadProgress: Float = 0f,
    uploadError: String? = null,
    onClearUploadError: () -> Unit = {},
    onToggleDataSaver: (Boolean) -> Unit,
    onToggleLike: (String) -> Unit,
    onUploadReel: (SelectedReelVideo, caption: String, discipline: String, onDone: () -> Unit) -> Unit = { _, _, _, _ -> },
    onTagQuality: (reelId: String, tag: String) -> Unit,
    onLoadMore: () -> Unit,
    onShareReelToUser: (reel: ReelItem, peerUid: String, peerName: String) -> Unit = { _, _, _ -> },
    onDeleteReel: (ReelItem) -> Unit = {},
    onReportReel: (ReelItem, String) -> Unit = { _, _ -> },
    onOpenAuthorProfile: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val appStrings = com.example.localization.LocalAppStrings.current
    val lang = appStrings.language
    val finalStrings = remember(lang) { com.example.localization.finalPackageStringsFor(lang) }
    val px = remember(lang) { com.example.localization.profileExperienceStringsFor(lang) }

    val cs = remember(lang) { com.example.localization.chatAndSessionStringsFor(lang) }
    var searchQuery by remember { mutableStateOf("") }

    val baseReels = remember(reels, fallbackSharedReel) {
        val merged = if (fallbackSharedReel != null && reels.none { it.id == fallbackSharedReel.id }) {
            listOf(fallbackSharedReel) + reels
        } else {
            reels
        }
        merged.filterNot { com.example.data.ImageUtils.isLegacyTrackPresetReel(it.videoUrl, it.thumbnailUrl) }
    }
    val hashtagSuggestions = remember(baseReels, blockedUids) {
        com.example.data.extractHashtagsFromReels(
            baseReels.filter { !blockedUids.contains(it.resolvedAuthorUid) }
        )
    }
    val displayedReels = remember(baseReels, searchQuery, blockedUids) {
        com.example.data.filterReelsByQuery(baseReels, searchQuery, blockedUids)
    }

    val initialIdx = remember(displayedReels, initialReelId) {
        if (initialReelId.isNullOrBlank()) 0
        else displayedReels.indexOfFirst { it.id == initialReelId }.takeIf { it >= 0 } ?: 0
    }
    var activeReelIndex by remember(initialReelId) { mutableIntStateOf(initialIdx) } // Single-active-player guarantee
    var audioMuted by remember { mutableStateOf(true) } // Default muted, single-tap toggle
    var showCreateDialog by remember { mutableStateOf(false) }
    var shareTargetReel by remember { mutableStateOf<ReelItem?>(null) }
    var deleteTargetReel by remember { mutableStateOf<ReelItem?>(null) }
    var reportTargetReel by remember { mutableStateOf<ReelItem?>(null) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIdx)

    DisposableEffect(Unit) {
        onDispose { activeReelIndex = -1 }
    }

    LaunchedEffect(initialReelId, displayedReels.size) {
        if (!initialReelId.isNullOrBlank()) {
            val targetIdx = displayedReels.indexOfFirst { it.id == initialReelId }
            if (targetIdx >= 0) {
                activeReelIndex = targetIdx
                listState.scrollToItem(targetIdx)
            }
        }
    }

    val visibleIndices by remember {
        derivedStateOf { listState.layoutInfo.visibleItemsInfo.map { it.index }.toSet() }
    }
    LaunchedEffect(visibleIndices, displayedReels.size) {
        if (displayedReels.isEmpty()) {
            activeReelIndex = -1
        } else if (visibleIndices.isNotEmpty() && !visibleIndices.contains(activeReelIndex)) {
            activeReelIndex = visibleIndices.firstOrNull { it < displayedReels.size } ?: -1
        }
    }

    val deleteLabel = remember(lang) {
        when (lang) {
            AppLanguage.AR -> "حذف الريل"
            AppLanguage.FR -> "Supprimer le Reel"
            AppLanguage.EN -> "Delete Reel"
        }
    }
    val deleteConfirmTitle = remember(lang) {
        when (lang) {
            AppLanguage.AR -> "تأكيد حذف الريل"
            AppLanguage.FR -> "Confirmer la suppression"
            AppLanguage.EN -> "Confirm Reel Deletion"
        }
    }
    val deleteConfirmBody = remember(lang) {
        when (lang) {
            AppLanguage.AR -> "سيتم إيقاف الفيديو وإخفاؤه من التطبيق والدردشات المشاركة نهائياً."
            AppLanguage.FR -> "La vidéo sera arrêtée et retirée du fil et des discussions partagées."
            AppLanguage.EN -> "The video will stop immediately and be marked unavailable in feeds and shared chats."
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        activeReelIndex = -1 // Stop playback immediately before exit
                        onDismiss()
                    },
                    modifier = Modifier.testTag("reels_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Text(
                    text = strings.reelsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { audioMuted = !audioMuted },
                    modifier = Modifier.testTag("reels_audio_mute_toggle")
                ) {
                    Icon(
                        imageVector = if (audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (audioMuted) px.reelAudioMuteLabel else px.reelAudioLocalLabel,
                        tint = if (audioMuted) MaterialTheme.colorScheme.onSurfaceVariant else StadiumGold
                    )
                }
                Icon(
                    Icons.Filled.DataSaverOn,
                    contentDescription = strings.dataSaverLabel,
                    tint = if (dataSaverEnabled) LaneTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Switch(
                    checked = dataSaverEnabled,
                    onCheckedChange = onToggleDataSaver,
                    modifier = Modifier.testTag("reels_data_saver_switch")
                )
                IconButton(
                    onClick = {
                        onClearUploadError()
                        showCreateDialog = true
                    },
                    modifier = Modifier.testTag("reels_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.addReelTitle)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Compact text & #hashtag search bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(cs.reelsSearchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("reels_search_clear_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = cs.reelsClearSearch, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reels_search_input")
                )
                if (hashtagSuggestions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(hashtagSuggestions, key = { it }) { tag ->
                            val selected = searchQuery.trim().equals(tag, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { searchQuery = if (selected) "" else tag },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("reel_hashtag_chip_$tag")
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (displayedReels.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (searchQuery.isNotBlank()) cs.reelsSearchEmpty else strings.reelEmpty,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (searchQuery.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(cs.reelsClearSearch)
                                }
                            } else {
                                Text(strings.reelCompressionNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(
                                    onClick = {
                                        onClearUploadError()
                                        showCreateDialog = true
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(strings.addReelTitle)
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(displayedReels, key = { _, r -> r.id }) { idx, reel ->
                        val isActive = activeReelIndex == idx
                        val liked = likedIds.contains(reel.id)
                        val canDelete = ReelUploadPolicy.canDeleteReel(reel, currentUserId, isVerifiedSuperAdmin)
                        var menuExpanded by remember(reel.id) { mutableStateOf(false) }
                        val durationText = "${reel.resolvedDurationSec}s"
                        val topMetaText = if (reel.bitrateKbps != null && reel.bitrateKbps > 0) {
                            "${reel.bitrateKbps} kbps • $durationText"
                        } else {
                            durationText // Hide truncated "kbps" when bitrate is unavailable
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isActive) StadiumGold else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(260.dp)
                                ) {
                                    ReelVideoPlayerBox(
                                        reelId = reel.id,
                                        videoUrl = reel.videoUrl,
                                        thumbnailUrl = reel.thumbnailUrl,
                                        isActive = isActive,
                                        isMuted = audioMuted,
                                        language = lang,
                                        isUnavailable = reel.deleted || reel.hidden || deletedReelIds.contains(reel.id),
                                        modifier = Modifier.fillMaxSize(),
                                        onRequestActivate = { activeReelIndex = idx }
                                    )

                                    Surface(
                                        color = Color.Black.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                                    ) {
                                        Text(
                                            text = topMetaText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }

                                    if (!reel.qualityTag.isNullOrBlank()) {
                                        Surface(
                                            color = LaneTeal.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                                        ) {
                                            Text(
                                                reel.qualityTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = reel.authorName.ifBlank { "JLSN Athlete" } + " • " + reel.discipline,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = if (onOpenAuthorProfile != null) {
                                                Modifier.clickable { onOpenAuthorProfile(reel.resolvedAuthorUid) }
                                            } else Modifier
                                        )
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.clickable { audioMuted = !audioMuted }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.Filled.MusicNote,
                                                    contentDescription = null,
                                                    tint = if (audioMuted) Color.White.copy(alpha = 0.8f) else StadiumGold,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (audioMuted) px.reelAudioMuteLabel else px.reelAudioLocalLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }

                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(reel.caption, style = MaterialTheme.typography.bodyMedium)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { onToggleLike(reel.id) }) {
                                            Icon(
                                                if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                contentDescription = "Like",
                                                tint = if (liked) HeartRed else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(reel.likesCount.toString(), style = MaterialTheme.typography.labelLarge)
                                        Spacer(Modifier.width(8.dp))
                                        // Share Reel internally via Messages (zero direct download button)
                                        IconButton(
                                            onClick = { shareTargetReel = reel },
                                            modifier = Modifier.testTag("reel_share_${reel.id}")
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = "Share")
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Box {
                                            IconButton(
                                                onClick = { menuExpanded = true },
                                                modifier = Modifier.testTag("reel_menu_${reel.id}")
                                            ) {
                                                Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                                            }
                                            DropdownMenu(
                                                expanded = menuExpanded,
                                                onDismissRequest = { menuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(finalStrings.reportActionLabel) },
                                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = StadiumGold) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        reportTargetReel = reel
                                                    }
                                                )
                                                if (canDelete) {
                                                    DropdownMenuItem(
                                                        text = { Text(deleteLabel, color = HeartRed) },
                                                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = HeartRed) },
                                                        onClick = {
                                                            menuExpanded = false
                                                            deleteTargetReel = reel
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (currentRole == JlsnRole.MODERATOR || currentRole == JlsnRole.ADMIN) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(selected = reel.qualityTag == "FEATURED", onClick = { onTagQuality(reel.id, "FEATURED") }, label = { Text(strings.reelQualityFeatured) })
                                            FilterChip(selected = reel.qualityTag == "CLEAN", onClick = { onTagQuality(reel.id, "CLEAN") }, label = { Text(strings.reelQualityClean) })
                                            FilterChip(selected = reel.qualityTag == "NEEDS_REVIEW", onClick = { onTagQuality(reel.id, "NEEDS_REVIEW") }, label = { Text(strings.reelQualityReview) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onLoadMore,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reels_load_more")
                        ) {
                            Text(strings.reelLoadMore)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ReelUploadDialog(
            language = lang,
            title = strings.addReelTitle,
            captionHint = strings.reelCaptionHint,
            publishLabel = strings.reelPublishBtn,
            cancelLabel = appStrings.cancel,
            extendedDurationAllowed = extendedDurationAllowed || isVerifiedSuperAdmin,
            uploading = isUploading,
            uploadProgress = uploadProgress,
            uploadError = uploadError,
            onPublish = { selected, caption, discipline ->
                onUploadReel(selected, caption, discipline) {
                    showCreateDialog = false
                }
            },
            onDismiss = {
                onClearUploadError()
                showCreateDialog = false
            }
        )
    }

    shareTargetReel?.let { target ->
        ReelSharePickerDialog(
            language = lang,
            reel = target,
            currentUserId = currentUserId,
            athletes = athletes,
            conversations = conversations,
            adminUids = adminUids,
            blockedUids = blockedUids,
            onSelectRecipient = { peerUid, peerName ->
                onShareReelToUser(target, peerUid, peerName)
                shareTargetReel = null
            },
            onDismiss = { shareTargetReel = null }
        )
    }

    deleteTargetReel?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTargetReel = null },
            title = { Text(deleteConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text(deleteConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        // Stop video playback immediately before deleting doc / Storage objects
                        activeReelIndex = -1
                        onDeleteReel(target)
                        deleteTargetReel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HeartRed, contentColor = Color.White),
                    modifier = Modifier.testTag("reel_confirm_delete_btn")
                ) { Text(deleteLabel, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetReel = null }) { Text(appStrings.cancel) }
            }
        )
    }

    reportTargetReel?.let { target ->
        com.example.ui.components.QuickReportDialog(
            strings = finalStrings,
            sendLabel = appStrings.send,
            cancelLabel = appStrings.cancel,
            onSubmit = { reason ->
                onReportReel(target, reason)
                reportTargetReel = null
            },
            onDismiss = { reportTargetReel = null }
        )
    }
}
