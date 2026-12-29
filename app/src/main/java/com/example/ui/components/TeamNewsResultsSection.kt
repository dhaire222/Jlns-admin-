package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImageUtils
import com.example.data.TeamNewsItem
import com.example.data.TeamResultItem
import com.example.data.isSafeExternalHttpsUrl
import com.example.localization.MarketNewsStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch

/**
 * Full-screen overlay shortcut for Team News & Official Results (from "More" menu).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamNewsResultsOverlay(
    s: MarketNewsStrings,
    isJlnsAdmin: Boolean,
    newsItems: List<TeamNewsItem>,
    resultItems: List<TeamResultItem>,
    onSubmitNews: (title: String, body: String, category: String, pinned: Boolean, songTitle: String, songUrl: String, thumb: String?, reason: String) -> Unit,
    onAdminUpdateNews: (TeamNewsItem, status: String?, pin: Boolean?, reason: String) -> Unit,
    onAdminEditNews: (TeamNewsItem, title: String, body: String, category: String, pinned: Boolean, songTitle: String, songUrl: String, thumb: String?, reason: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSubmitResult: (event: String, opponent: String, value: String, date: String, season: String, compType: String, status: String, reason: String) -> Unit,
    onAdminUpdateResult: (TeamResultItem, status: String, reason: String) -> Unit,
    onAdminEditResult: (TeamResultItem, event: String, opponent: String, value: String, date: String, season: String, compType: String, status: String, reason: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text(s.newsResultsTitle, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("news_results_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "news_results_body") {
                    TeamNewsResultsSection(
                        s = s,
                        isJlnsAdmin = isJlnsAdmin,
                        newsItems = newsItems,
                        resultItems = resultItems,
                        onSubmitNews = onSubmitNews,
                        onAdminUpdateNews = onAdminUpdateNews,
                        onAdminEditNews = onAdminEditNews,
                        onSubmitResult = onSubmitResult,
                        onAdminUpdateResult = onAdminUpdateResult,
                        onAdminEditResult = onAdminEditResult
                    )
                }
            }
        }
    }
}

/**
 * Reusable lightweight News & Results section embedded inside the Team tab and overlay.
 */
@Composable
fun TeamNewsResultsSection(
    s: MarketNewsStrings,
    isJlnsAdmin: Boolean,
    newsItems: List<TeamNewsItem>,
    resultItems: List<TeamResultItem>,
    onSubmitNews: (title: String, body: String, category: String, pinned: Boolean, songTitle: String, songUrl: String, thumb: String?, reason: String) -> Unit,
    onAdminUpdateNews: (TeamNewsItem, status: String?, pin: Boolean?, reason: String) -> Unit,
    onAdminEditNews: (TeamNewsItem, title: String, body: String, category: String, pinned: Boolean, songTitle: String, songUrl: String, thumb: String?, reason: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSubmitResult: (event: String, opponent: String, value: String, date: String, season: String, compType: String, status: String, reason: String) -> Unit,
    onAdminUpdateResult: (TeamResultItem, status: String, reason: String) -> Unit,
    onAdminEditResult: (TeamResultItem, event: String, opponent: String, value: String, date: String, season: String, compType: String, status: String, reason: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) }
    var newsFilter by remember { mutableStateOf("all") }
    var compFilter by remember { mutableStateOf("all") }
    var seasonFilter by remember { mutableStateOf("all") }
    var showAddNews by remember { mutableStateOf(false) }
    var editingNews by remember { mutableStateOf<TeamNewsItem?>(null) }
    var showAddResult by remember { mutableStateOf(false) }
    var editingResult by remember { mutableStateOf<TeamResultItem?>(null) }
    var pendingReasonAction by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val availableSeasons = remember(resultItems) {
        listOf("all") + resultItems.map { it.season.trim() }.filter { it.isNotBlank() }.distinct().sortedDescending()
    }
    val filteredNews = remember(newsItems, newsFilter) {
        newsItems.filter { newsFilter == "all" || it.category == newsFilter }
    }
    val filteredResults = remember(resultItems, compFilter, seasonFilter) {
        resultItems.filter {
            (compFilter == "all" || it.competitionType == compFilter) &&
                (seasonFilter == "all" || it.season.trim() == seasonFilter)
        }
    }
    val latestOfficial = remember(resultItems) {
        resultItems.firstOrNull { it.status in listOf("official", "win", "podium") }
    }

    Surface(
        color = Color(0xFF13151B),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.8.dp, StadiumGoldBright.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth().testTag("team_news_results_section")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.newsResultsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = StadiumGoldBright)
                TextButton(
                    onClick = { if (subTab == 0) showAddNews = true else showAddResult = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = StadiumGold)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (subTab == 0) {
                            if (isJlnsAdmin) s.addNewsBtn else s.suggestNewsBtn
                        } else {
                            if (isJlnsAdmin) s.addResultBtn else s.suggestResultBtn
                        },
                        color = StadiumGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, leadingIcon = { Icon(Icons.Filled.Campaign, null, modifier = Modifier.size(16.dp)) }, label = { Text(s.newsTabLabel) })
                FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, leadingIcon = { Icon(Icons.Filled.EmojiEvents, null, modifier = Modifier.size(16.dp)) }, label = { Text(s.resultsTabLabel) })
            }

            if (subTab == 0) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("all" to s.filterAll, "official" to s.filterOfficial, "training" to s.filterTraining, "report" to s.filterReport)) { (key, lbl) ->
                        FilterChip(selected = newsFilter == key, onClick = { newsFilter = key }, label = { Text(lbl) })
                    }
                }
                if (filteredNews.isEmpty()) {
                    Text(s.newsEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    filteredNews.take(15).forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, if (item.pinned) StadiumGoldBright.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!item.thumbnailBase64.isNullOrBlank()) {
                                    val bytes = remember(item.thumbnailBase64) { ImageUtils.decodeBase64Bytes(item.thumbnailBase64) }
                                    if (bytes != null) {
                                        AsyncImage(
                                            model = bytes,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().aspectRatio(2.2f).clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (item.pinned) Icon(Icons.Filled.PushPin, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(14.dp))
                                    Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (item.status == "pending_review") s.newsPendingBadge else s.newsCategoryLabel(item.category),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.status == "pending_review") StadiumGold else LaneTeal
                                    )
                                }
                                Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (isSafeExternalHttpsUrl(item.songRefUrl)) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.songRefUrl))) }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(item.songTitle.ifBlank { s.newsPlaySongBtn }, maxLines = 1)
                                    }
                                }
                                if (isJlnsAdmin) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (item.status == "pending_review") {
                                            TextButton(
                                                onClick = { pendingReasonAction = { reason -> onAdminUpdateNews(item, "published", null, reason) } },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text(s.marketApproveBtn, color = LaneTeal) }
                                            TextButton(
                                                onClick = { pendingReasonAction = { reason -> onAdminUpdateNews(item, "rejected", null, reason) } },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text(s.marketRejectBtn, color = HeartRed) }
                                        } else {
                                            TextButton(
                                                onClick = { pendingReasonAction = { reason -> onAdminUpdateNews(item, null, !item.pinned, reason) } },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(if (item.pinned) s.newsUnpinBtn else s.newsPinBtn, color = StadiumGold)
                                            }
                                        }
                                        TextButton(
                                            onClick = { editingNews = item },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = s.editBtn, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(s.editBtn)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (latestOfficial != null) {
                    Surface(
                        color = StadiumGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, StadiumGoldBright.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(s.latestResultLabel, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                            Text("${latestOfficial.eventTitle} — ${latestOfficial.resultValue}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text("${latestOfficial.opponent} • ${latestOfficial.dateLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("all" to s.filterAll, "track" to s.compTrack, "relay" to s.compRelay, "friendly" to s.compFriendly, "championship" to s.compChampionship)) { (key, lbl) ->
                        FilterChip(selected = compFilter == key, onClick = { compFilter = key }, label = { Text(lbl) })
                    }
                }
                if (availableSeasons.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("results_season_filter_row")) {
                        items(availableSeasons) { seasonKey ->
                            FilterChip(
                                selected = seasonFilter == seasonKey,
                                onClick = { seasonFilter = seasonKey },
                                label = { Text(if (seasonKey == "all") s.filterAllSeasons else "${s.filterSeasonLabel} $seasonKey") }
                            )
                        }
                    }
                }
                if (filteredResults.isEmpty()) {
                    Text(s.resultsEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    filteredResults.take(20).forEach { r ->
                        val sc = when (r.status) {
                            "win", "podium" -> StadiumGoldBright
                            "official" -> LaneTeal
                            "rejected" -> HeartRed
                            else -> StadiumGold
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, sc.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(r.eventTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Surface(color = sc.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                        Text(s.resultStatusLabel(r.status), style = MaterialTheme.typography.labelSmall, color = sc, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                    }
                                }
                                Text("${r.opponent} • ${r.resultValue}", style = MaterialTheme.typography.titleSmall, color = StadiumGoldBright, fontWeight = FontWeight.ExtraBold)
                                Text("${s.competitionLabel(r.competitionType)} • ${r.season} • ${r.dateLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (isJlnsAdmin) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (r.status == "pending_review") {
                                            TextButton(
                                                onClick = { pendingReasonAction = { reason -> onAdminUpdateResult(r, "official", reason) } },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text(s.marketApproveBtn, color = LaneTeal) }
                                            TextButton(
                                                onClick = { pendingReasonAction = { reason -> onAdminUpdateResult(r, "rejected", reason) } },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text(s.marketRejectBtn, color = HeartRed) }
                                        }
                                        TextButton(
                                            onClick = { editingResult = r },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = s.editBtn, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(s.editBtn)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddNews) {
        AddNewsDialog(
            s = s,
            isAdmin = isJlnsAdmin,
            initial = null,
            onSubmit = { title, body, cat, pinned, songTitle, songUrl, thumb, reason ->
                onSubmitNews(title, body, cat, pinned, songTitle, songUrl, thumb, reason)
                showAddNews = false
            },
            onDismiss = { showAddNews = false }
        )
    }

    editingNews?.let { target ->
        AddNewsDialog(
            s = s,
            isAdmin = true,
            initial = target,
            onSubmit = { title, body, cat, pinned, songTitle, songUrl, thumb, reason ->
                onAdminEditNews(target, title, body, cat, pinned, songTitle, songUrl, thumb, reason)
                editingNews = null
            },
            onDismiss = { editingNews = null }
        )
    }

    if (showAddResult) {
        AddResultDialog(
            s = s,
            isAdmin = isJlnsAdmin,
            initial = null,
            onSubmit = { event, opp, valStr, date, season, comp, status, reason ->
                onSubmitResult(event, opp, valStr, date, season, comp, status, reason)
                showAddResult = false
            },
            onDismiss = { showAddResult = false }
        )
    }

    editingResult?.let { target ->
        AddResultDialog(
            s = s,
            isAdmin = true,
            initial = target,
            onSubmit = { event, opp, valStr, date, season, comp, status, reason ->
                onAdminEditResult(target, event, opp, valStr, date, season, comp, status, reason)
                editingResult = null
            },
            onDismiss = { editingResult = null }
        )
    }

    pendingReasonAction?.let { action ->
        var reasonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingReasonAction = null },
            title = { Text(s.reasonDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it.take(240) },
                    label = { Text(s.marketReasonHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("news_result_reason_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        action(reasonText.trim())
                        pendingReasonAction = null
                    },
                    enabled = reasonText.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405))
                ) { Text(s.confirmBtn, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingReasonAction = null }) { Text("×") }
            }
        )
    }
}

@Composable
private fun AddNewsDialog(
    s: MarketNewsStrings,
    isAdmin: Boolean,
    initial: TeamNewsItem? = null,
    onSubmit: (String, String, String, Boolean, String, String, String?, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "official") }
    var pinned by remember(initial?.id) { mutableStateOf(initial?.pinned ?: false) }
    var songTitle by remember(initial?.id) { mutableStateOf(initial?.songTitle.orEmpty()) }
    var songUrl by remember(initial?.id) { mutableStateOf(initial?.songRefUrl.orEmpty()) }
    var thumb by remember(initial?.id) { mutableStateOf(initial?.thumbnailBase64) }
    var reason by remember(initial?.id) { mutableStateOf("") }

    val urlInvalid = songUrl.isNotBlank() && !isSafeExternalHttpsUrl(songUrl)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                thumb = ImageUtils.compressUriToBase64(context, uri, maxDimension = 720, maxBase64Length = 200_000)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) s.editNewsTitle else if (isAdmin) s.addNewsBtn else s.suggestNewsBtn, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it.take(120) }, label = { Text(s.newsTitleField) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it.take(1500) }, label = { Text(s.newsBodyField) }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("official" to s.filterOfficial, "training" to s.filterTraining, "report" to s.filterReport).forEach { (k, l) ->
                        FilterChip(selected = category == k, onClick = { category = k }, label = { Text(l) })
                    }
                }
                OutlinedTextField(value = songTitle, onValueChange = { songTitle = it.take(80) }, label = { Text(s.newsSongTitleField) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = songUrl,
                    onValueChange = { songUrl = it.take(240) },
                    label = { Text(s.newsSongUrlField) },
                    isError = urlInvalid,
                    supportingText = if (urlInvalid) ({ Text(s.invalidHttpsUrlHint, color = HeartRed) }) else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!thumb.isNullOrBlank()) {
                    val bytes = remember(thumb) { ImageUtils.decodeBase64Bytes(thumb) }
                    if (bytes != null) {
                        AsyncImage(
                            model = bytes,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(2.2f).clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(if (thumb == null) s.newsThumbBtn else "✓ ${s.newsThumbBtn}", maxLines = 1) }
                    if (thumb != null) {
                        TextButton(onClick = { thumb = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("×", color = HeartRed) }
                    }
                }
                if (isAdmin) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.newsPinBtn)
                        Switch(checked = pinned, onCheckedChange = { pinned = it })
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it.take(240) }, label = { Text(s.marketReasonHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title, body, category, pinned, songTitle, songUrl, thumb, reason) },
                enabled = !urlInvalid && title.trim().length >= 2 && body.trim().length >= 4 && (!isAdmin || reason.trim().length >= 3)
            ) { Text(if (initial != null) s.confirmBtn else if (isAdmin) s.addNewsBtn else s.suggestNewsBtn) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("×") } }
    )
}

@Composable
private fun AddResultDialog(
    s: MarketNewsStrings,
    isAdmin: Boolean,
    initial: TeamResultItem? = null,
    onSubmit: (String, String, String, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var event by remember(initial?.id) { mutableStateOf(initial?.eventTitle.orEmpty()) }
    var opponent by remember(initial?.id) { mutableStateOf(initial?.opponent.orEmpty()) }
    var resultValue by remember(initial?.id) { mutableStateOf(initial?.resultValue.orEmpty()) }
    var dateLabel by remember(initial?.id) { mutableStateOf(initial?.dateLabel?.ifBlank { "2026-12-28" } ?: "2026-12-28") }
    var season by remember(initial?.id) { mutableStateOf(initial?.season?.ifBlank { "2026" } ?: "2026") }
    var compType by remember(initial?.id) { mutableStateOf(initial?.competitionType ?: "track") }
    var status by remember(initial?.id) { mutableStateOf(initial?.status?.takeIf { it in listOf("official", "win", "podium") } ?: "official") }
    var reason by remember(initial?.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) s.editResultTitle else if (isAdmin) s.addResultBtn else s.suggestResultBtn, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = event, onValueChange = { event = it.take(100) }, label = { Text(s.resultEventField) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opponent, onValueChange = { opponent = it.take(80) }, label = { Text(s.resultOpponentField) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = resultValue, onValueChange = { resultValue = it.take(60) }, label = { Text(s.resultValueField) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dateLabel, onValueChange = { dateLabel = it.take(40) }, label = { Text(s.resultDateField) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = season, onValueChange = { season = it.take(16) }, label = { Text(s.resultSeasonField) }, singleLine = true, modifier = Modifier.weight(0.7f))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("track" to s.compTrack, "relay" to s.compRelay, "friendly" to s.compFriendly, "championship" to s.compChampionship)) { (k, l) ->
                        FilterChip(selected = compType == k, onClick = { compType = k }, label = { Text(l) })
                    }
                }
                if (isAdmin) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("official" to s.statusOfficial, "win" to s.statusWin, "podium" to s.statusPodium)) { (k, l) ->
                            FilterChip(selected = status == k, onClick = { status = k }, label = { Text(l) })
                        }
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it.take(240) }, label = { Text(s.marketReasonHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(event, opponent, resultValue, dateLabel, season, compType, status, reason) },
                enabled = event.trim().length >= 2 && resultValue.trim().isNotBlank() && (!isAdmin || reason.trim().length >= 3)
            ) { Text(if (initial != null) s.confirmBtn else if (isAdmin) s.addResultBtn else s.suggestResultBtn) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("×") } }
    )
}
