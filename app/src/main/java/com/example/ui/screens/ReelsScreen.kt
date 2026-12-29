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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.JlsnRole
import com.example.data.ReelItem
import com.example.localization.ReelsAndDhaivStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StoryGradientEnd
import com.example.ui.theme.StoryGradientStart

@Composable
fun ReelsScreen(
    strings: ReelsAndDhaivStrings,
    reels: List<ReelItem>,
    likedIds: Set<String>,
    dataSaverEnabled: Boolean,
    currentRole: JlsnRole,
    onToggleDataSaver: (Boolean) -> Unit,
    onToggleLike: (String) -> Unit,
    onPublishReel: (caption: String, discipline: String, durationSec: Int) -> Unit,
    onTagQuality: (reelId: String, tag: String) -> Unit,
    onLoadMore: () -> Unit,
    onShareReel: (ReelItem) -> Unit,
    onReportReel: (ReelItem, String) -> Unit = { _, _ -> },
    onOpenAuthorProfile: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val appStrings = com.example.localization.LocalAppStrings.current
    val finalStrings = remember(appStrings.language) { com.example.localization.finalPackageStringsFor(appStrings.language) }
    val px = remember(appStrings.language) { com.example.localization.profileExperienceStringsFor(appStrings.language) }
    var activeReelIndex by remember { mutableIntStateOf(0) } // Single-active-player guarantee
    var audioMuted by remember { mutableStateOf(true) } // Default muted / local-licensed safe mode
    var showCreateDialog by remember { mutableStateOf(false) }
    var reportTargetReel by remember { mutableStateOf<ReelItem?>(null) }
    val listState = rememberLazyListState()
    val visibleIndices by remember {
        derivedStateOf { listState.layoutInfo.visibleItemsInfo.map { it.index }.toSet() }
    }
    LaunchedEffect(visibleIndices, activeReelIndex) {
        if (reels.isNotEmpty() && visibleIndices.isNotEmpty() && !visibleIndices.contains(activeReelIndex)) {
            activeReelIndex = visibleIndices.firstOrNull { it < reels.size } ?: -1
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
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("reels_back_button")) {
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
                Icon(Icons.Filled.DataSaverOn, contentDescription = strings.dataSaverLabel, tint = if (dataSaverEnabled) LaneTeal else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Switch(checked = dataSaverEnabled, onCheckedChange = onToggleDataSaver, modifier = Modifier.testTag("reels_data_saver_switch"))
                IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.testTag("reels_add_button")) {
                    Icon(Icons.Filled.Add, contentDescription = strings.addReelTitle)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (reels.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(strings.reelEmpty, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(strings.reelCompressionNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { showCreateDialog = true }, modifier = Modifier.height(48.dp)) {
                                Text(strings.addReelTitle)
                            }
                        }
                    }
                } else {
                    itemsIndexed(reels, key = { _, r -> r.id }) { idx, reel ->
                        val isActive = activeReelIndex == idx
                        val liked = likedIds.contains(reel.id)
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
                                        .height(220.dp)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    StoryGradientStart.copy(alpha = if (isActive) 0.55f else 0.25f),
                                                    Color(0xFF10141D),
                                                    StoryGradientEnd.copy(alpha = if (isActive) 0.35f else 0.15f)
                                                )
                                            )
                                        )
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = if (dataSaverEnabled) "650 kbps • ${reel.durationSec}s" else "HD • ${reel.durationSec}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.align(Alignment.TopStart)
                                    )
                                    if (!reel.qualityTag.isNullOrBlank()) {
                                        Surface(color = LaneTeal.copy(alpha = 0.85f), shape = RoundedCornerShape(8.dp), modifier = Modifier.align(Alignment.TopEnd)) {
                                            Text(reel.qualityTag, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { activeReelIndex = idx },
                                        modifier = Modifier.align(Alignment.Center).size(56.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Play",
                                            tint = if (isActive) StadiumGold else Color.White,
                                            modifier = Modifier.size(40.dp)
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .then(
                                                if (onOpenAuthorProfile != null) {
                                                    Modifier.clickable { onOpenAuthorProfile(reel.authorUid) }
                                                } else Modifier
                                            )
                                    ) {
                                        Text(
                                            text = reel.authorName.ifBlank { "JLSN Athlete" } + " • " + reel.discipline,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.Filled.MusicNote,
                                                    contentDescription = null,
                                                    tint = if (audioMuted) Color.White.copy(alpha = 0.7f) else StadiumGold,
                                                    modifier = Modifier.size(11.dp)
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        IconButton(onClick = { onToggleLike(reel.id) }) {
                                            Icon(if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = "Like", tint = if (liked) HeartRed else MaterialTheme.colorScheme.onSurface)
                                        }
                                        Text(reel.likesCount.toString(), style = MaterialTheme.typography.labelLarge)
                                        IconButton(onClick = { onShareReel(reel) }) {
                                            Icon(Icons.Filled.Share, contentDescription = "Share")
                                        }
                                        IconButton(
                                            onClick = { reportTargetReel = reel },
                                            modifier = Modifier.testTag("reel_report_${reel.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Flag,
                                                contentDescription = finalStrings.reportActionLabel,
                                                tint = StadiumGold.copy(alpha = 0.9f),
                                                modifier = Modifier.size(18.dp)
                                            )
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
        var caption by remember { mutableStateOf("") }
        var discipline by remember { mutableStateOf("SPRINT") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.addReelTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text(strings.reelCaptionHint) }, modifier = Modifier.fillMaxWidth())
                    Text(strings.reelCompressionNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SPRINT", "HURDLES", "JUMPS").forEach { d ->
                            FilterChip(selected = discipline == d, onClick = { discipline = d }, label = { Text(d) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (caption.isNotBlank()) {
                            onPublishReel(caption, discipline, 15)
                            showCreateDialog = false
                        }
                    }
                ) { Text(strings.reelPublishBtn) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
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
