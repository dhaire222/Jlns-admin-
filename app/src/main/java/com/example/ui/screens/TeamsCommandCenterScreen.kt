package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.GateUnlockSession
import com.example.data.JlsnRole
import com.example.data.PicodeChangeRequest
import com.example.data.TeamAuditEvent
import com.example.data.TeamPublicPost
import com.example.data.TeamPublicStory
import com.example.data.TeamPublishScope
import com.example.data.TeamPublishingPolicy
import com.example.data.TeamRecord
import com.example.data.TeamStoryArchiveItem
import com.example.data.TeamStoryViewEntry
import com.example.data.TeamVerifiedBadgeStyle
import com.example.data.TeamsCommandEngine
import com.example.data.TeamsCommandState
import com.example.data.isTeamManagerKey
import com.example.data.safePublicDisplayName
import com.example.localization.AppLanguage
import com.example.localization.TeamsCommandStrings
import com.example.localization.teamBadgeStringsFor
import com.example.localization.teamsCommandStringsFor
import com.example.ui.components.TeamVerifiedBadge
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGoldBright
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Shield
import kotlinx.coroutines.delay
import java.util.UUID

internal val TeamBgDark = Color(0xFF0F1115)
internal val TeamCardDark = Color(0xFF181B22)
internal val TeamBorderDark = Color(0xFF262A34)
internal val TeamOrange = Color(0xFFFF6B2C)

@Composable
fun TeamsCommandCenterScreen(
    selectedLanguage: AppLanguage,
    state: TeamsCommandState,
    currentUser: AthleteProfile,
    currentUserRole: JlsnRole,
    isVerifiedAdmin: Boolean,
    members: List<AthleteProfile>,
    unlockedSession: GateUnlockSession?,
    onUpdateState: (TeamsCommandState, String) -> Unit,
    onUnlockSession: (GateUnlockSession?) -> Unit,
    publicTeamStories: List<TeamPublicStory> = emptyList(),
    archiveItems: List<TeamStoryArchiveItem> = emptyList(),
    onPublishAsTeam: ((TeamRecord, Boolean, TeamPublishScope, String, String) -> Unit)? = null,
    onRecordStoryView: (String) -> Unit = {},
    onLoadStoryViewers: suspend (String) -> List<TeamStoryViewEntry> = { emptyList() },
    onAdminModerateTeamStory: ((String, String) -> Unit)? = null,
    onOpenAdminBadgeControl: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    var publishTargetTeam by remember { mutableStateOf<TeamRecord?>(null) }
    var viewingTeamStory by remember { mutableStateOf<TeamPublicStory?>(null) }
    var showArchiveDialog by remember { mutableStateOf(false) }
    val teamsMap = remember(state.teams) { state.teams.associateBy { it.teamId } }
    BackHandler(onBack = onBack)
    val ts = remember(selectedLanguage) { teamsCommandStringsFor(selectedLanguage) }
    val actorUid = currentUser.userId.ifBlank { currentUser.id }
    val isTeamMgr = isTeamManagerKey(currentUser.role) || currentUserRole == JlsnRole.TEAM_MANAGER
    val effectiveRoleRaw = if (isTeamMgr) JlsnRole.TEAM_MANAGER.key else currentUser.role
    val managedTeam = remember(state.teams, actorUid, isVerifiedAdmin) {
        if (isVerifiedAdmin) state.teams.firstOrNull { !it.isTeamClosed } ?: state.teams.firstOrNull()
        else state.teams.firstOrNull { !it.isTeamClosed && it.teamManagerUid == actorUid }
    }
    val canOpenSettings = managedTeam != null && TeamsCommandEngine.canAccessTeamSettings(managedTeam, actorUid, effectiveRoleRaw, isVerifiedAdmin)

    val tabs = remember(isVerifiedAdmin, canOpenSettings, ts) {
        buildList {
            add("TEAMS" to ts.tabTeams)
            add("REQUESTS" to ts.tabRequests)
            if (canOpenSettings) add("SETTINGS" to ts.tabSettings)
            if (isVerifiedAdmin) add("CATALOG" to ts.tabCatalog)
            add("GATE" to ts.tabGate)
        }
    }
    var activeTabIdx by remember { mutableIntStateOf(0) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    val safeIdx = activeTabIdx.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))

    // Invalidate open picode session immediately if team closed or picodeVersion bumped!
    LaunchedEffect(unlockedSession, state.teams) {
        val sess = unlockedSession ?: return@LaunchedEffect
        val liveTeam = state.teams.firstOrNull { it.teamId == sess.teamId }
        if (liveTeam == null || liveTeam.isTeamClosed || liveTeam.picodeVersion != sess.picodeVersion) {
            onUnlockSession(null)
        }
    }

    Surface(
        color = TeamBgDark,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("teams_command_center_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TeamCardDark)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("teams_center_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Icon(Icons.Filled.Groups, contentDescription = null, tint = TeamOrange, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(ts.centerTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                if (unlockedSession != null) {
                    Surface(color = LaneTeal.copy(alpha = 0.2f), shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = "v${unlockedSession.picodeVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LaneTeal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (managedTeam != null && TeamPublishingPolicy.canReadArchive(managedTeam, actorUid, isVerifiedAdmin)) {
                    IconButton(
                        onClick = { showArchiveDialog = true },
                        modifier = Modifier.testTag("teams_archive_btn")
                    ) {
                        Icon(Icons.Filled.Archive, contentDescription = tbs.archiveBtn, tint = StadiumGoldBright)
                    }
                }
                if (isVerifiedAdmin && onOpenAdminBadgeControl != null) {
                    IconButton(
                        onClick = onOpenAdminBadgeControl,
                        modifier = Modifier.testTag("teams_open_admin_badge_sheet_btn")
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = tbs.adminOpenSheetBtn, tint = TeamOrange)
                    }
                }
            }
            HorizontalDivider(color = TeamBorderDark)
            if (publicTeamStories.isNotEmpty()) {
                PublicTeamStoriesStrip(
                    selectedLanguage = selectedLanguage,
                    stories = publicTeamStories,
                    teamsMap = teamsMap,
                    onOpenStory = { viewingTeamStory = it }
                )
                HorizontalDivider(color = TeamBorderDark)
            }

            ScrollableTabRow(
                selectedTabIndex = safeIdx,
                containerColor = TeamCardDark,
                contentColor = TeamOrange,
                edgePadding = 8.dp
            ) {
                tabs.forEachIndexed { idx, (_, title) ->
                    Tab(
                        selected = safeIdx == idx,
                        onClick = { activeTabIdx = idx; feedbackBanner = null },
                        text = { Text(title, maxLines = 1, fontWeight = if (safeIdx == idx) FontWeight.Bold else FontWeight.Normal) },
                        modifier = Modifier.testTag("teams_tab_$idx")
                    )
                }
            }
            HorizontalDivider(color = TeamBorderDark)

            feedbackBanner?.let { msg ->
                Surface(color = TeamOrange.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                    Text(msg, color = TeamOrange, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }

            when (tabs.getOrNull(safeIdx)?.first) {
                "TEAMS" -> TeamsListTab(
                    ts = ts,
                    state = state,
                    actorUid = actorUid,
                    actorRoleRaw = effectiveRoleRaw,
                    isVerifiedAdmin = isVerifiedAdmin,
                    isTeamManagerOnly = isTeamMgr && !isVerifiedAdmin,
                    selectedLanguage = selectedLanguage,
                    actorRole = currentUserRole,
                    onOpenPublishForTeam = if (onPublishAsTeam != null) { t -> publishTargetTeam = t } else null,
                    onApplyOp = { next, msg ->
                        onUpdateState(next, msg)
                        feedbackBanner = msg
                    }
                )
                "REQUESTS" -> TeamRequestsTab(
                    ts = ts,
                    state = state,
                    currentUser = currentUser,
                    currentUserRole = currentUserRole,
                    actorRoleRawOverride = effectiveRoleRaw,
                    isVerifiedAdmin = isVerifiedAdmin,
                    members = members,
                    onApplyOp = { next, msg ->
                        onUpdateState(next, msg)
                        feedbackBanner = msg
                    }
                )
                "SETTINGS" -> if (managedTeam != null) {
                    TeamSettingsTab(
                        ts = ts,
                        state = state,
                        team = managedTeam,
                        actorUid = actorUid,
                        actorRoleRaw = effectiveRoleRaw,
                        isVerifiedAdmin = isVerifiedAdmin,
                        members = members,
                        onApplyOp = { next, msg ->
                            onUpdateState(next, msg)
                            feedbackBanner = msg
                        }
                    )
                }
                "CATALOG" -> if (isVerifiedAdmin) {
                    AdminCatalogAndPicodeTab(
                        ts = ts,
                        state = state,
                        actorUid = actorUid,
                        onApplyOp = { next, msg ->
                            onUpdateState(next, msg)
                            feedbackBanner = msg
                        }
                    )
                }
                "GATE" -> PicodeGateTab(
                    ts = ts,
                    state = state,
                    unlockedSession = unlockedSession,
                    onAttemptUnlock = { query, code ->
                        val (nextState, session) = TeamsCommandEngine.verifyGate(state, query, code)
                        onUpdateState(nextState, if (session != null) ts.gateUnlockedBadge else ts.gateGenericError)
                        if (session != null) {
                            onUnlockSession(session)
                            feedbackBanner = ts.gateUnlockedBadge
                        } else {
                            feedbackBanner = ts.gateGenericError
                        }
                    },
                    onEndSession = {
                        onUnlockSession(null)
                        feedbackBanner = null
                    }
                )
            }
        }
    }

    publishTargetTeam?.let { targetTeam ->
        TeamPublishComposerDialog(
            selectedLanguage = selectedLanguage,
            team = targetTeam,
            isVerifiedAdmin = isVerifiedAdmin,
            onPublish = { isStory, scope, caption, mediaPreset ->
                onPublishAsTeam?.invoke(targetTeam, isStory, scope, caption, mediaPreset)
                publishTargetTeam = null
                feedbackBanner = tbs.publishedSuccessMsg
            },
            onDismiss = { publishTargetTeam = null }
        )
    }

    viewingTeamStory?.let { st ->
        TeamStoryViewerOverlay(
            story = st,
            team = teamsMap[st.teamId],
            selectedLanguage = selectedLanguage,
            actorUid = actorUid,
            isVerifiedAdmin = isVerifiedAdmin,
            onRecordSelfView = onRecordStoryView,
            onLoadViewers = onLoadStoryViewers,
            onAdminModerate = if (isVerifiedAdmin && onAdminModerateTeamStory != null) { action ->
                onAdminModerateTeamStory(st.id, action)
                viewingTeamStory = null
            } else null,
            onDismiss = { viewingTeamStory = null }
        )
    }

    if (showArchiveDialog) {
        TeamStoriesArchiveDialog(
            selectedLanguage = selectedLanguage,
            items = archiveItems,
            onDismiss = { showArchiveDialog = false }
        )
    }
}

// ---------------- Team Settings Tab (Strictly team_manager own active team & jlns-admin) ----------------

@Composable
private fun TeamSettingsTab(
    ts: TeamsCommandStrings,
    state: TeamsCommandState,
    team: TeamRecord,
    actorUid: String,
    actorRoleRaw: String?,
    isVerifiedAdmin: Boolean,
    members: List<AthleteProfile>,
    onApplyOp: (TeamsCommandState, String) -> Unit
) {
    var editName by remember(team.teamId, team.name) { mutableStateOf(team.name) }
    var editBio by remember(team.teamId, team.bio) { mutableStateOf(team.bio) }
    var transferAmt by remember { mutableStateOf("100") }
    var selectedRecipientUid by remember { mutableStateOf("") }
    var selectedPkgId by remember(state.packages) { mutableStateOf(state.packages.firstOrNull { it.enabled }?.id.orEmpty()) }
    var newPicode by remember { mutableStateOf("") }
    var picodeReason by remember { mutableStateOf("") }
    var revealPicode by remember { mutableStateOf(false) }

    // Zero Cross-Leakage: eligible transfer/package recipients = strictly same-team coach/athlete ONLY
    val eligibleRecipients = remember(members, team) {
        members.filter { m ->
            val role = JlsnRole.fromKey(m.role)
            val uid = m.userId.ifBlank { m.id }
            (role == JlsnRole.COACH || role == JlsnRole.ATHLETE) &&
                (m.team == team.teamId || team.coachUids.contains(uid) || team.athleteUids.contains(uid))
        }
    }
    val chosenMember = eligibleRecipients.firstOrNull { (it.userId.ifBlank { it.id }) == selectedRecipientUid }
        ?: eligibleRecipients.firstOrNull()
    val teamAudits = remember(state.auditEvents, team.teamId) {
        state.auditEvents.filter { it.teamId == team.teamId }.take(10)
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Accepting Join Requests instant toggle (logged in audit_logs)
        item(key = "settings_join_toggle") {
            Surface(color = TeamCardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = TeamOrange, modifier = Modifier.size(18.dp))
                        Text("${team.name} (GUID ${team.guid})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ts.acceptingRequestsLabel, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = team.acceptingJoinRequests,
                            onCheckedChange = { open ->
                                val ev = TeamAuditEvent(
                                    category = "LIFECYCLE",
                                    teamId = team.teamId,
                                    action = "ACCEPTING_REQUESTS_TOGGLED",
                                    actorUid = actorUid,
                                    adminReason = "acceptingJoinRequests=$open",
                                    details = "open=$open",
                                    idempotencyKey = "join_${team.teamId}_${System.currentTimeMillis()}"
                                )
                                val next = state.copy(
                                    teams = state.teams.map { if (it.teamId == team.teamId) it.copy(acceptingJoinRequests = open) else it },
                                    auditEvents = listOf(ev) + state.auditEvents.take(199)
                                )
                                onApplyOp(next, "${ts.acceptingRequestsLabel}: $open")
                            },
                            modifier = Modifier.testTag("team_accepting_requests_switch")
                        )
                    }
                    Text(ts.restDayAlgiersNote, style = MaterialTheme.typography.labelSmall, color = LaneTeal)
                    if (eligibleRecipients.isNotEmpty()) {
                        HorizontalDivider(color = TeamBorderDark)
                        Text(
                            text = "${team.name} — ${eligibleRecipients.size} members",
                            style = MaterialTheme.typography.labelSmall,
                            color = StadiumGoldBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 2. Identity edit (GUID strictly read-only)
        item(key = "settings_identity") {
            Surface(color = TeamCardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it.take(40) }, label = { Text(ts.teamNameHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editBio, onValueChange = { editBio = it.take(160) }, label = { Text(ts.teamBioHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val r = TeamsCommandEngine.updateTeamIdentityWithAudit(
                                state = state,
                                teamId = team.teamId,
                                actorUid = actorUid,
                                actorRoleRaw = actorRoleRaw,
                                isVerifiedAdmin = isVerifiedAdmin,
                                newName = editName,
                                newBio = editBio
                            )
                            onApplyOp(r.state, r.messageKey)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TeamOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save") }
                }
            }
        }

        // 3. Distribute JL from teamTreasuryJL + Buy from admin catalog
        item(key = "settings_treasury_dist") {
            Surface(color = TeamCardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, TeamOrange.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ts.treasuryJlLabel}: ${team.teamTreasuryJL} JL", color = StadiumGoldBright, fontWeight = FontWeight.ExtraBold)
                        Text("Apex TKN: ${team.teamTreasuryApexTkn}", color = LaneTeal, fontWeight = FontWeight.Bold)
                    }
                    Text(ts.distributeJlTitle, style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                    if (eligibleRecipients.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            eligibleRecipients.take(3).forEach { m ->
                                val mUid = m.userId.ifBlank { m.id }
                                FilterChip(
                                    selected = (chosenMember?.userId?.ifBlank { chosenMember.id }) == mUid,
                                    onClick = { selectedRecipientUid = mUid },
                                    label = { Text(m.safePublicDisplayName().take(12), maxLines = 1) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = transferAmt,
                        onValueChange = { transferAmt = it.filter(Char::isDigit).take(7) },
                        label = { Text("JL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val rec = chosenMember ?: return@Button
                            val amt = transferAmt.toLongOrNull() ?: 0L
                            val res = TeamsCommandEngine.transferJlToMember(
                                state = state,
                                teamId = team.teamId,
                                actorUid = actorUid,
                                actorRoleRaw = actorRoleRaw,
                                isVerifiedAdmin = isVerifiedAdmin,
                                recipientUid = rec.userId.ifBlank { rec.id },
                                recipientRole = JlsnRole.fromKey(rec.role),
                                recipientTeamId = team.teamId,
                                amountJl = amt,
                                idempotencyKey = "tr_${team.teamId}_${UUID.randomUUID().toString().take(8)}"
                            )
                            onApplyOp(res.state, res.messageKey)
                        },
                        enabled = chosenMember != null && !team.isTeamClosed,
                        colors = ButtonDefaults.buttonColors(containerColor = TeamOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("team_treasury_transfer_btn")
                    ) { Text(ts.sendJlBtn) }

                    HorizontalDivider(color = TeamBorderDark)
                    Text(ts.catalogTitle, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    val enabledPkgs = state.packages.filter { it.enabled }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        enabledPkgs.take(3).forEach { p ->
                            FilterChip(
                                selected = selectedPkgId == p.id,
                                onClick = { selectedPkgId = p.id },
                                label = { Text("${p.title} (${p.costJl})", maxLines = 1) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val rec = chosenMember ?: return@OutlinedButton
                            val res = TeamsCommandEngine.purchaseCatalogPackage(
                                state = state,
                                teamId = team.teamId,
                                actorUid = actorUid,
                                actorRoleRaw = actorRoleRaw,
                                isVerifiedAdmin = isVerifiedAdmin,
                                packageId = selectedPkgId,
                                recipientUid = rec.userId.ifBlank { rec.id },
                                recipientRole = JlsnRole.fromKey(rec.role),
                                idempotencyKey = "pkg_${team.teamId}_${UUID.randomUUID().toString().take(8)}"
                            )
                            onApplyOp(res.state, res.messageKey)
                        },
                        enabled = chosenMember != null && selectedPkgId.isNotBlank() && !team.isTeamClosed,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("team_catalog_buy_btn")
                    ) { Text(ts.buyPackageBtn, color = StadiumGoldBright) }
                }
            }
        }

        // 4. picode view (show/hide toggle) + request picode change (admin approval mandatory)
        item(key = "settings_picode") {
            Surface(color = TeamCardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                            Text(if (revealPicode) team.picodeVaultPreview.ifBlank { "—" } else "••••••••", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { revealPicode = !revealPicode }) {
                            Icon(if (revealPicode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (revealPicode) ts.picodeHideBtn else ts.picodeShowBtn, tint = TeamOrange)
                        }
                    }
                    Text(ts.picodeChangeReqTitle, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(ts.picodeRuleHint, style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                    OutlinedTextField(value = newPicode, onValueChange = { newPicode = it.take(32) }, label = { Text(ts.gatePicodeHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = picodeReason, onValueChange = { picodeReason = it.take(120) }, label = { Text(ts.adminReasonHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val r = TeamsCommandEngine.submitPicodeChangeRequest(
                                state = state,
                                teamId = team.teamId,
                                actorUid = actorUid,
                                actorRoleRaw = actorRoleRaw,
                                isVerifiedAdmin = isVerifiedAdmin,
                                proposedPicode = newPicode,
                                reason = picodeReason
                            )
                            val msg = if (r.messageKey == "ERR_PICODE_WEAK") ts.picodeRuleHint else r.messageKey
                            onApplyOp(r.state, msg)
                            if (r.ok) {
                                newPicode = ""
                                picodeReason = ""
                            }
                        },
                        enabled = newPicode.isNotBlank() && picodeReason.trim().length >= 3,
                        colors = ButtonDefaults.buttonColors(containerColor = TeamOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(ts.submitRequestBtn) }
                }
            }
        }

        if (teamAudits.isNotEmpty()) {
            items(teamAudits, key = { "ta_${it.id}" }) { ev ->
                Surface(color = TeamCardDark, shape = RoundedCornerShape(12.dp), border = BorderStroke(0.6.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text("${ev.action} (${ev.category})", style = MaterialTheme.typography.labelSmall, color = TeamOrange, fontWeight = FontWeight.Bold)
                        Text("${ev.adminReason} • ${ev.details}", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                    }
                }
            }
        }
    }
}

// ---------------- Session-Only Picode Gate UI (Debounce + Unified Generic Error) ----------------

@Composable
private fun PicodeGateTab(
    ts: TeamsCommandStrings,
    state: TeamsCommandState,
    unlockedSession: GateUnlockSession?,
    onAttemptUnlock: (String, String) -> Unit,
    onEndSession: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var picode by remember { mutableStateOf("") }
    var canSubmit by remember { mutableStateOf(true) }

    // 250ms debounce to deter rapid brute-force clicks
    LaunchedEffect(query, picode) {
        canSubmit = false
        delay(250L)
        canSubmit = true
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(ts.gateTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
        if (unlockedSession != null) {
            val activeTeam = state.teams.firstOrNull { it.teamId == unlockedSession.teamId }
            Surface(color = LaneTeal.copy(alpha = 0.16f), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, LaneTeal), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${ts.gateUnlockedBadge}: ${unlockedSession.picodeVersion}", color = LaneTeal, fontWeight = FontWeight.ExtraBold)
                    activeTeam?.let {
                        Text(it.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onEndSession, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gate_end_session_btn")) {
                        Text(ts.gateExitSessionBtn, color = HeartRed)
                    }
                }
            }
        } else {
            Surface(color = TeamCardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        label = { Text(ts.gateQueryHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("gate_query_input")
                    )
                    OutlinedTextField(
                        value = picode,
                        onValueChange = { picode = it.take(32) },
                        label = { Text(ts.gatePicodeHint) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("gate_picode_input")
                    )
                    Button(
                        onClick = { onAttemptUnlock(query, picode) },
                        enabled = canSubmit && query.isNotBlank() && picode.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = TeamOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gate_enter_btn")
                    ) { Text(ts.gateEnterBtn) }
                }
            }
        }
    }
}
