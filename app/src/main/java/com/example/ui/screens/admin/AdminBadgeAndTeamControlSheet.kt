package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BadgeGlobalConfig
import com.example.data.BadgeInheritMode
import com.example.data.JlsnRole
import com.example.data.RoleBadgeKey
import com.example.data.TeamPublicPost
import com.example.data.TeamPublicStory
import com.example.data.TeamRecord
import com.example.data.TeamStoryArchiveItem
import com.example.data.TeamVerifiedBadgeStyle
import com.example.localization.AppLanguage
import com.example.localization.teamBadgeStringsFor
import com.example.ui.components.RoleBadgeIcon
import com.example.ui.components.TeamVerifiedBadgeGraphic

private val AdmBg = Color(0xFF0F1115)
private val AdmCard = Color(0xFF181B22)
private val AdmBorder = Color(0xFF262A34)
private val AdmOrange = Color(0xFFFF6B2C)
private val AdmGold = Color(0xFFFFB74D)
private val AdmDanger = Color(0xFFEF4444)

/**
 * Exclusive `jlns-admin` control dialog/sheet for:
 *  1) Dynamic Team Verification Badges (5 styles + remove) & public posts/stories toggles.
 *  2) Role Badges (6 options per role) with Inherit-then-Override + live preview + Grant to All.
 *  3) Moderation of public team posts/stories (hide/archive/delete) + 24h stories archive view.
 *
 * SECURITY:
 * Render strictly behind verified `jlns-admin` (`daiaareziouk86@gmail.com` | UID `O1MrBd5ctxecoX97JUuzkwgQjrX2`
 * with `email_verified == true`). All writes require mandatory `adminReason` (>= 3 chars) and
 * execute server-side via Cloud Functions with `idempotencyKey` and `audit_logs`.
 */
@Composable
fun AdminBadgeAndTeamControlSheet(
    selectedLanguage: AppLanguage,
    isVerifiedAdmin: Boolean,
    teams: List<TeamRecord>,
    badgeConfig: BadgeGlobalConfig,
    publicPosts: List<TeamPublicPost>,
    publicStories: List<TeamPublicStory>,
    archiveItems: List<TeamStoryArchiveItem>,
    onSaveTeamVerification: (
        teamId: String,
        isVerified: Boolean,
        style: TeamVerifiedBadgeStyle,
        allowPublicPosts: Boolean,
        allowPublicStories: Boolean,
        adminReason: String
    ) -> Unit,
    onSetDefaultBadge: (badgeKey: RoleBadgeKey, adminReason: String) -> Unit,
    onSetRoleBadge: (role: JlsnRole, badgeKey: RoleBadgeKey, adminReason: String) -> Unit,
    onResetRoleToInherit: (role: JlsnRole, adminReason: String) -> Unit,
    onModerateContent: (contentType: String, targetId: String, action: String, adminReason: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isVerifiedAdmin) return
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    var activeTab by remember { mutableIntStateOf(0) }
    var adminReason by remember { mutableStateOf("") }
    var reasonError by remember { mutableStateOf<String?>(null) }

    fun requireReason(): String? {
        val clean = adminReason.trim()
        return if (clean.length < 3) {
            reasonError = tbs.adminReasonRequired
            null
        } else {
            reasonError = null
            clean
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = AdmBg,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("admin_badge_team_control_sheet")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AdmCard)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AdmOrange, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tbs.adminSheetTitle, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(tbs.adminSheetSubtitle, color = AdmGold, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("admin_badge_sheet_close")) {
                        Icon(Icons.Filled.Close, contentDescription = tbs.verifiedCloseBtn, tint = Color.White)
                    }
                }

                // Shared mandatory admin reason field
                Column(modifier = Modifier.fillMaxWidth().background(AdmCard).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    OutlinedTextField(
                        value = adminReason,
                        onValueChange = {
                            adminReason = it.take(180)
                            if (reasonError != null && it.trim().length >= 3) reasonError = null
                        },
                        label = { Text(tbs.adminReasonHint) },
                        isError = reasonError != null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_badge_reason_input")
                    )
                    reasonError?.let {
                        Text(it, color = AdmDanger, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }

                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = AdmCard,
                    contentColor = AdmOrange
                ) {
                    listOf(tbs.adminTabTeams, tbs.adminTabRoleBadges, tbs.adminTabModeration).forEachIndexed { idx, label ->
                        Tab(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Normal) },
                            modifier = Modifier.testTag("admin_badge_tab_$idx")
                        )
                    }
                }
                HorizontalDivider(color = AdmBorder)

                when (activeTab) {
                    0 -> AdminTeamsVerificationTab(
                        tbs = tbs,
                        teams = teams,
                        onSave = { teamId, isVer, style, allowPosts, allowStories ->
                            requireReason()?.let { r ->
                                onSaveTeamVerification(teamId, isVer, style, allowPosts, allowStories, r)
                            }
                        }
                    )
                    1 -> AdminRoleBadgesTab(
                        tbs = tbs,
                        badgeConfig = badgeConfig,
                        onGrantAll = { key -> requireReason()?.let { onSetDefaultBadge(key, it) } },
                        onSaveRole = { role, key -> requireReason()?.let { onSetRoleBadge(role, key, it) } },
                        onResetRole = { role -> requireReason()?.let { onResetRoleToInherit(role, it) } }
                    )
                    else -> AdminTeamModerationTab(
                        tbs = tbs,
                        posts = publicPosts,
                        stories = publicStories,
                        archiveItems = archiveItems,
                        onModerate = { type, id, action ->
                            requireReason()?.let { onModerateContent(type, id, action, it) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminTeamsVerificationTab(
    tbs: com.example.localization.TeamBadgeStrings,
    teams: List<TeamRecord>,
    onSave: (String, Boolean, TeamVerifiedBadgeStyle, Boolean, Boolean) -> Unit
) {
    var selectedTeamId by remember(teams) { mutableStateOf(teams.firstOrNull()?.teamId.orEmpty()) }
    val selectedTeam = teams.firstOrNull { it.teamId == selectedTeamId } ?: teams.firstOrNull()

    var isVerified by remember(selectedTeam?.teamId, selectedTeam?.isTeamVerified) {
        mutableStateOf(selectedTeam?.isTeamVerified ?: false)
    }
    var selectedStyle by remember(selectedTeam?.teamId, selectedTeam?.teamVerifiedBadgeStyle) {
        mutableStateOf(TeamVerifiedBadgeStyle.fromKey(selectedTeam?.teamVerifiedBadgeStyle))
    }
    var allowPosts by remember(selectedTeam?.teamId, selectedTeam?.allowPublicPosts) {
        mutableStateOf(selectedTeam?.allowPublicPosts ?: true)
    }
    var allowStories by remember(selectedTeam?.teamId, selectedTeam?.allowPublicStories) {
        mutableStateOf(selectedTeam?.allowPublicStories ?: true)
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "team_picker") {
            Text(tbs.adminSelectTeam, color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(teams, key = { it.teamId }) { t ->
                    FilterChip(
                        selected = selectedTeam?.teamId == t.teamId,
                        onClick = { selectedTeamId = t.teamId },
                        label = { Text("${t.name} (${t.guid})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AdmOrange, selectedLabelColor = Color.White),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }
        if (selectedTeam != null) {
            item(key = "team_card_controls") {
                Surface(color = AdmCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AdmBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Live Preview
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(selectedTeam.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (isVerified) {
                                TeamVerifiedBadgeGraphic(teamGuid = selectedTeam.guid, style = selectedStyle, size = 24.dp)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tbs.adminTeamVerifiedToggle, color = Color.White)
                            Switch(checked = isVerified, onCheckedChange = { isVerified = it }, modifier = Modifier.testTag("admin_team_verified_switch"))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tbs.adminAllowPublicPosts, color = Color.White)
                            Switch(checked = allowPosts, onCheckedChange = { allowPosts = it }, modifier = Modifier.testTag("admin_allow_pub_posts_switch"))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tbs.adminAllowPublicStories, color = Color.White)
                            Switch(checked = allowStories, onCheckedChange = { allowStories = it }, modifier = Modifier.testTag("admin_allow_pub_stories_switch"))
                        }
                        HorizontalDivider(color = AdmBorder)
                        Text(tbs.adminChooseBadgeStyle, color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TeamVerifiedBadgeStyle.entries) { style ->
                                FilterChip(
                                    selected = selectedStyle == style && isVerified,
                                    onClick = {
                                        selectedStyle = style
                                        isVerified = true
                                    },
                                    leadingIcon = { TeamVerifiedBadgeGraphic(teamGuid = selectedTeam.guid, style = style, size = 18.dp) },
                                    label = { Text(tbs.teamBadgeStyleLabel(style), maxLines = 1) },
                                    modifier = Modifier.height(48.dp).testTag("admin_team_style_${style.key}")
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { isVerified = false },
                                modifier = Modifier.height(48.dp)
                            ) { Text(tbs.adminRemoveTeamBadge, color = AdmDanger) }
                            Button(
                                onClick = { onSave(selectedTeam.teamId, isVerified, selectedStyle, allowPosts, allowStories) },
                                colors = ButtonDefaults.buttonColors(containerColor = AdmOrange, contentColor = Color.White),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_save_team_verify_btn")
                            ) { Text(tbs.adminSaveTeamBtn, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRoleBadgesTab(
    tbs: com.example.localization.TeamBadgeStrings,
    badgeConfig: BadgeGlobalConfig,
    onGrantAll: (RoleBadgeKey) -> Unit,
    onSaveRole: (JlsnRole, RoleBadgeKey) -> Unit,
    onResetRole: (JlsnRole) -> Unit
) {
    var draftDefault by remember(badgeConfig.defaultBadge) {
        mutableStateOf(RoleBadgeKey.fromKey(badgeConfig.defaultBadge))
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Global Default Badge Card + "منح للجميع"
        item(key = "global_default_card") {
            Surface(color = AdmCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AdmOrange.copy(alpha = 0.6f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoleBadgeIcon(badgeKey = draftDefault, size = 22.dp)
                        Text(tbs.adminGlobalDefaultTitle, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RoleBadgeKey.entries) { key ->
                            FilterChip(
                                selected = draftDefault == key,
                                onClick = { draftDefault = key },
                                leadingIcon = { RoleBadgeIcon(badgeKey = key, size = 16.dp) },
                                label = { Text(tbs.roleBadgeLabel(key), maxLines = 1) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { onGrantAll(draftDefault) },
                        colors = ButtonDefaults.buttonColors(containerColor = AdmOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_grant_all_default_badge_btn")
                    ) { Text(tbs.adminGrantAllBtn, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Per-role cards (exact 5 roles, 6 options each, inherit_default / custom)
        items(RoleBadgeKey.SUPPORTED_ROLES, key = { it.key }) { role ->
            val currentMode = badgeConfig.modeFor(role)
            val effective = badgeConfig.resolveEffectiveBadge(role)
            val allowed = remember(role) { RoleBadgeKey.allowedForRole(role) }
            var draftSelection by remember(role, effective) { mutableStateOf(effective) }

            Surface(color = AdmCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, AdmBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoleBadgeIcon(badgeKey = draftSelection, size = 20.dp)
                            Text(tbs.roleLabel(role), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            color = if (currentMode == BadgeInheritMode.CUSTOM) AdmOrange.copy(alpha = 0.22f) else Color(0xFF334155),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (currentMode == BadgeInheritMode.CUSTOM) tbs.adminStateCustom else tbs.adminStateInherited,
                                color = if (currentMode == BadgeInheritMode.CUSTOM) AdmGold else Color.LightGray,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowed, key = { "${role.key}_${it.key}" }) { option ->
                            FilterChip(
                                selected = draftSelection == option,
                                onClick = { draftSelection = option },
                                leadingIcon = { RoleBadgeIcon(badgeKey = option, size = 16.dp) },
                                label = { Text(tbs.roleBadgeLabel(option), maxLines = 1) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveRole(role, draftSelection) },
                            colors = ButtonDefaults.buttonColors(containerColor = AdmOrange, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_save_role_badge_${role.key}")
                        ) { Text(tbs.adminSaveRoleBtn, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { onResetRole(role) },
                            modifier = Modifier.height(48.dp).testTag("admin_reset_role_badge_${role.key}")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp), tint = AdmGold)
                            Spacer(Modifier.width(4.dp))
                            Text(tbs.adminResetInheritBtn, color = AdmGold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTeamModerationTab(
    tbs: com.example.localization.TeamBadgeStrings,
    posts: List<TeamPublicPost>,
    stories: List<TeamPublicStory>,
    archiveItems: List<TeamStoryArchiveItem>,
    onModerate: (String, String, String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (posts.isEmpty() && stories.isEmpty()) {
            item { Text(tbs.adminModerationEmpty, color = Color.LightGray) }
        }
        items(stories, key = { "mod_st_${it.id}" }) { st ->
            Surface(color = AdmCard, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AdmBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("[24h] ${st.teamName} (${st.authorTeamGuid})", color = AdmGold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        if (st.reviewedFlag) Icon(Icons.Filled.Shield, contentDescription = tbs.adminReviewedBadge, tint = AdmGold, modifier = Modifier.size(16.dp))
                    }
                    Text(st.caption, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onModerate("story", st.id, "hide") }) { Text(tbs.adminHideAction, color = AdmGold) }
                        TextButton(onClick = { onModerate("story", st.id, "archive") }) { Text(tbs.adminArchiveAction, color = Color.Cyan) }
                        TextButton(onClick = { onModerate("story", st.id, "delete") }) { Text(tbs.adminDeleteAction, color = AdmDanger) }
                    }
                }
            }
        }
        items(posts, key = { "mod_p_${it.id}" }) { p ->
            Surface(color = AdmCard, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AdmBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("[POST] ${p.teamName} (${p.authorTeamGuid})", color = AdmOrange, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        if (p.reviewedFlag) Icon(Icons.Filled.Shield, contentDescription = tbs.adminReviewedBadge, tint = AdmGold, modifier = Modifier.size(16.dp))
                    }
                    Text(p.caption, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onModerate("post", p.id, "hide") }) { Text(tbs.adminHideAction, color = AdmGold) }
                        TextButton(onClick = { onModerate("post", p.id, "delete") }) { Text(tbs.adminDeleteAction, color = AdmDanger) }
                    }
                }
            }
        }
        item(key = "archive_header") {
            HorizontalDivider(color = AdmBorder)
            Spacer(Modifier.height(4.dp))
            Text("${tbs.archiveTitle} (${archiveItems.size})", color = AdmGold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(archiveItems, key = { "arch_${it.id}" }) { a ->
            Surface(color = AdmCard, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AdmBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text("${a.teamName} (${a.authorTeamGuid}) • ${a.viewsCount} views", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                    Text(a.caption, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
