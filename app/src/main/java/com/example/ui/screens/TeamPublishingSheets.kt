package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.JlsnRole
import com.example.data.TeamPublicPost
import com.example.data.TeamPublicStory
import com.example.data.TeamPublishScope
import com.example.data.TeamPublishingPolicy
import com.example.data.TeamRecord
import com.example.data.TeamStoryArchiveItem
import com.example.data.TeamStoryViewEntry
import com.example.data.TeamVerifiedBadgeStyle
import com.example.localization.AppLanguage
import com.example.localization.teamBadgeStringsFor
import com.example.ui.components.ResolvedRoleBadge
import com.example.ui.components.TeamVerifiedBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetBgDark = Color(0xFF0F1115)
private val SheetCardDark = Color(0xFF181B22)
private val SheetBorderDark = Color(0xFF262A34)
private val SheetOrange = Color(0xFFFF6B2C)
private val SheetGold = Color(0xFFFFB74D)

private fun presetGradient(preset: String): Brush = when (preset.lowercase()) {
    "gold" -> Brush.linearGradient(listOf(Color(0xFF3E2A0B), Color(0xFF1A140A), Color(0xFF0F1115)))
    "teal" -> Brush.linearGradient(listOf(Color(0xFF0B3A35), Color(0xFF0F1E22), Color(0xFF0F1115)))
    "midnight" -> Brush.linearGradient(listOf(Color(0xFF172554), Color(0xFF111827), Color(0xFF0F1115)))
    else -> Brush.linearGradient(listOf(Color(0xFF4A1D0D), Color(0xFF1E1412), Color(0xFF0F1115)))
}

/**
 * Composer dialog for `team_manager` / `coach` (or `jlns-admin`) to publish
 * a Team-Only or Public Post / 24h Story under their active team (`GUID 01-99`).
 */
@Composable
fun TeamPublishComposerDialog(
    selectedLanguage: AppLanguage,
    team: TeamRecord,
    isVerifiedAdmin: Boolean,
    isSubmitting: Boolean = false,
    onPublish: (isStory: Boolean, scope: TeamPublishScope, caption: String, mediaPreset: String) -> Unit,
    onDismiss: () -> Unit
) {
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    var isStory by remember { mutableStateOf(false) }
    var scope by remember { mutableStateOf(TeamPublishScope.TEAM_ONLY) }
    var caption by remember { mutableStateOf("") }
    var mediaPreset by remember { mutableStateOf("ember") }

    val publicAllowed = isVerifiedAdmin || (if (isStory) team.allowPublicStories else team.allowPublicPosts)
    val effectiveScope = if (scope == TeamPublishScope.PUBLIC && !publicAllowed) TeamPublishScope.TEAM_ONLY else scope

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = SheetCardDark,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, SheetBorderDark),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("team_publish_composer_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${tbs.publishComposerTitle} · ${team.name}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (team.isTeamVerified) {
                            TeamVerifiedBadge(
                                teamName = team.name,
                                teamGuid = team.guid,
                                style = TeamVerifiedBadgeStyle.fromKey(team.teamVerifiedBadgeStyle),
                                reason = team.teamVerifiedReason,
                                language = selectedLanguage,
                                interactive = false
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("team_publish_close_btn")) {
                        Icon(Icons.Filled.Close, contentDescription = tbs.verifiedCloseBtn, tint = Color.LightGray)
                    }
                }

                // Mode selector: Post vs 24h Story
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isStory,
                        onClick = { isStory = false },
                        label = { Text(tbs.publishModePost) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SheetOrange, selectedLabelColor = Color.White),
                        modifier = Modifier.height(48.dp).testTag("team_publish_mode_post")
                    )
                    FilterChip(
                        selected = isStory,
                        onClick = { isStory = true },
                        leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(tbs.publishModeStory) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SheetOrange, selectedLabelColor = Color.White),
                        modifier = Modifier.height(48.dp).testTag("team_publish_mode_story")
                    )
                }

                // Scope selector: Team-Only vs Public
                Text(tbs.scopeLabel, color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = effectiveScope == TeamPublishScope.TEAM_ONLY,
                        onClick = { scope = TeamPublishScope.TEAM_ONLY },
                        leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(tbs.scopeTeamOnly) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF262A34), selectedLabelColor = Color.White),
                        modifier = Modifier.height(48.dp).testTag("team_publish_scope_team")
                    )
                    FilterChip(
                        selected = effectiveScope == TeamPublishScope.PUBLIC,
                        onClick = { if (publicAllowed) scope = TeamPublishScope.PUBLIC },
                        enabled = publicAllowed,
                        leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(tbs.scopePublic) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SheetOrange.copy(alpha = 0.25f), selectedLabelColor = SheetGold),
                        modifier = Modifier.height(48.dp).testTag("team_publish_scope_public")
                    )
                }

                Surface(
                    color = SheetBgDark,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SheetBorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            !publicAllowed -> if (isStory) tbs.publicStoriesDisabledMsg else tbs.publicPostsDisabledMsg
                            effectiveScope == TeamPublishScope.PUBLIC -> tbs.scopePublicHint
                            else -> tbs.scopeTeamOnlyHint
                        },
                        color = if (!publicAllowed) Color(0xFFFCA5A5) else Color.LightGray,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Background preset selector
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("ember", "gold", "teal", "midnight")) { preset ->
                        FilterChip(
                            selected = mediaPreset == preset,
                            onClick = { mediaPreset = preset },
                            label = { Text(preset.replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(if (isStory) 300 else 600) },
                    label = { Text(tbs.captionHint) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("team_publish_caption_input")
                )

                if (isStory) {
                    Text(tbs.publishStory24hNote, color = SheetGold, style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    onClick = {
                        onPublish(isStory, effectiveScope, caption.trim(), mediaPreset)
                    },
                    enabled = caption.trim().isNotEmpty() && !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = SheetOrange, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("team_publish_submit_btn")
                ) {
                    Text(tbs.publishSubmitBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Full-screen 24h Team Story Viewer with countdown, `TeamVerifiedBadge`,
 * owner/staff/admin-only viewer log (`views/{viewerUid}`), and admin moderation trigger.
 */
@Composable
fun TeamStoryViewerOverlay(
    story: TeamPublicStory,
    team: TeamRecord?,
    selectedLanguage: AppLanguage,
    actorUid: String,
    isVerifiedAdmin: Boolean,
    onRecordSelfView: (String) -> Unit,
    onLoadViewers: suspend (String) -> List<TeamStoryViewEntry>,
    onAdminModerate: ((action: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    val canSeeViewers = remember(story, team, actorUid, isVerifiedAdmin) {
        TeamPublishingPolicy.canViewStoryViewers(story, team, actorUid, isVerifiedAdmin)
    }
    var showViewersDialog by remember { mutableStateOf(false) }
    var viewers by remember { mutableStateOf<List<TeamStoryViewEntry>>(emptyList()) }
    var loadingViewers by remember { mutableStateOf(false) }

    LaunchedEffect(story.id) {
        onRecordSelfView(story.id)
    }
    LaunchedEffect(showViewersDialog, story.id) {
        if (showViewersDialog && canSeeViewers) {
            loadingViewers = true
            viewers = onLoadViewers(story.id)
            loadingViewers = false
        }
    }

    val remaining = remember(story.expiresAtMs) {
        TeamPublishingPolicy.remainingStoryLabel(story.expiresAtMs)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(presetGradient(story.mediaPreset))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
                .testTag("team_story_viewer_overlay")
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(
                        progress = { 1f },
                        color = SheetOrange,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = story.teamName.ifBlank { "Team" },
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = SheetOrange.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "GUID ${story.authorTeamGuid.ifBlank { "00" }}",
                                        color = SheetGold,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (team?.isTeamVerified == true || story.isTeamVerifiedSnapshot) {
                                    TeamVerifiedBadge(
                                        teamName = story.teamName,
                                        teamGuid = story.authorTeamGuid,
                                        style = TeamVerifiedBadgeStyle.fromKey(
                                            team?.teamVerifiedBadgeStyle ?: story.teamBadgeStyleSnapshot
                                        ),
                                        reason = team?.teamVerifiedReason.orEmpty(),
                                        language = selectedLanguage
                                    )
                                }
                            }
                            Text(
                                text = "${tbs.storyExpiresInPrefix}: $remaining",
                                color = Color.LightGray,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (story.reviewedFlag) {
                            Surface(color = SheetOrange.copy(alpha = 0.2f), shape = RoundedCornerShape(999.dp)) {
                                Icon(Icons.Filled.Shield, contentDescription = tbs.adminReviewedBadge, tint = SheetGold, modifier = Modifier.padding(6.dp).size(16.dp))
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("team_story_viewer_close")) {
                            Icon(Icons.Filled.Close, contentDescription = tbs.verifiedCloseBtn, tint = Color.White)
                        }
                    }
                }

                // Story content
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SheetBorderDark),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = story.caption,
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canSeeViewers) {
                        OutlinedButton(
                            onClick = { showViewersDialog = true },
                            border = BorderStroke(1.dp, SheetOrange),
                            modifier = Modifier.height(48.dp).testTag("team_story_viewers_btn")
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = SheetOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tbs.storyViewersBtn, color = Color.White)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (isVerifiedAdmin && onAdminModerate != null) {
                        OutlinedButton(
                            onClick = { onAdminModerate("archive") },
                            border = BorderStroke(1.dp, SheetGold),
                            modifier = Modifier.height(48.dp).testTag("team_story_admin_archive_btn")
                        ) {
                            Text(tbs.adminArchiveAction, color = SheetGold)
                        }
                    }
                }
            }
        }
    }

    if (showViewersDialog && canSeeViewers) {
        val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showViewersDialog = false },
            containerColor = SheetCardDark,
            title = { Text(tbs.storyViewersTitle, color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                if (loadingViewers) {
                    Text("...", color = Color.LightGray)
                } else if (viewers.isEmpty()) {
                    Text(tbs.storyNoViewers, color = Color.LightGray)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(viewers, key = { it.viewerUid }) { v ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(v.viewerName.ifBlank { v.viewerUid.take(8) }, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    ResolvedRoleBadge(role = JlsnRole.fromKey(v.viewerRole), size = 14.dp)
                                }
                                Text(
                                    text = if (v.viewedAtMs > 0L) dateFmt.format(Date(v.viewedAtMs)) else "—",
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showViewersDialog = false }) {
                    Text(tbs.verifiedCloseBtn, color = SheetOrange)
                }
            }
        )
    }
}

/**
 * Private 24h stories archive dialog (accessible ONLY to same-team staff or `jlns-admin`).
 */
@Composable
fun TeamStoriesArchiveDialog(
    selectedLanguage: AppLanguage,
    items: List<TeamStoryArchiveItem>,
    onDismiss: () -> Unit
) {
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetCardDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Archive, contentDescription = null, tint = SheetGold)
                Text(tbs.archiveTitle, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            if (items.isEmpty()) {
                Text(tbs.archiveEmpty, color = Color.LightGray)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { a ->
                        Surface(
                            color = SheetBgDark,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SheetBorderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${a.teamName} (${a.authorTeamGuid})", color = SheetOrange, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Surface(color = Color(0xFF334155), shape = RoundedCornerShape(999.dp)) {
                                        Text(tbs.archivedTag, color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Text(a.caption, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val archTime = a.archivedAt?.toDate()?.time ?: 0L
                                Text(
                                    text = "${a.viewsCount} views • ${if (archTime > 0L) fmt.format(Date(archTime)) else a.archivedReason}",
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("team_archive_close_btn")) {
                Text(tbs.verifiedCloseBtn, color = SheetOrange)
            }
        }
    )
}

/**
 * Compact horizontal strip of active 24h Public Team Stories for Feed & Teams Center.
 */
@Composable
fun PublicTeamStoriesStrip(
    selectedLanguage: AppLanguage,
    stories: List<TeamPublicStory>,
    teamsMap: Map<String, TeamRecord>,
    onOpenStory: (TeamPublicStory) -> Unit,
    modifier: Modifier = Modifier
) {
    if (stories.isEmpty()) return
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = tbs.teamStoriesStripTitle,
            color = SheetGold,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(stories, key = { it.id }) { st ->
                val tm = teamsMap[st.teamId]
                Surface(
                    color = SheetCardDark,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, SheetOrange),
                    modifier = Modifier
                        .width(126.dp)
                        .clickable { onOpenStory(st) }
                        .testTag("public_team_story_card_${st.id}")
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier.size(22.dp).clip(CircleShape).background(SheetOrange.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.authorTeamGuid.ifBlank { "00" }, color = SheetGold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                            }
                            if (tm?.isTeamVerified == true || st.isTeamVerifiedSnapshot) {
                                TeamVerifiedBadge(
                                    teamName = st.teamName,
                                    teamGuid = st.authorTeamGuid,
                                    style = TeamVerifiedBadgeStyle.fromKey(tm?.teamVerifiedBadgeStyle ?: st.teamBadgeStyleSnapshot),
                                    interactive = false
                                )
                            }
                        }
                        Text(st.teamName, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(TeamPublishingPolicy.remainingStoryLabel(st.expiresAtMs), color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/**
 * Clean card rendering a Team Public/Team-Only Post with `TeamVerifiedBadge` and review indicator.
 */
@Composable
fun TeamPublicPostCard(
    post: TeamPublicPost,
    team: TeamRecord?,
    selectedLanguage: AppLanguage,
    onAdminModerate: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    Surface(
        color = SheetCardDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SheetBorderDark),
        modifier = modifier.fillMaxWidth().testTag("team_public_post_${post.id}")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(post.teamName.ifBlank { "Team" }, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Surface(color = SheetOrange.copy(alpha = 0.2f), shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = "GUID ${post.authorTeamGuid.ifBlank { "00" }}",
                            color = SheetGold,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (team?.isTeamVerified == true || post.isTeamVerifiedSnapshot) {
                        TeamVerifiedBadge(
                            teamName = post.teamName,
                            teamGuid = post.authorTeamGuid,
                            style = TeamVerifiedBadgeStyle.fromKey(team?.teamVerifiedBadgeStyle ?: post.teamBadgeStyleSnapshot),
                            reason = team?.teamVerifiedReason.orEmpty(),
                            language = selectedLanguage
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (post.reviewedFlag) {
                        Icon(Icons.Filled.Shield, contentDescription = tbs.adminReviewedBadge, tint = SheetGold, modifier = Modifier.size(16.dp))
                    }
                    Surface(
                        color = if (post.isPublic) SheetOrange.copy(alpha = 0.16f) else Color(0xFF262A34),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (post.isPublic) tbs.scopePublic else tbs.scopeTeamOnly,
                            color = if (post.isPublic) SheetOrange else Color.LightGray,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(post.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            if (onAdminModerate != null) {
                HorizontalDivider(color = SheetBorderDark)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onAdminModerate("hide") }) { Text(tbs.adminHideAction, color = SheetGold) }
                    TextButton(onClick = { onAdminModerate("delete") }) { Text(tbs.adminDeleteAction, color = Color(0xFFFCA5A5)) }
                }
            }
        }
    }
}
