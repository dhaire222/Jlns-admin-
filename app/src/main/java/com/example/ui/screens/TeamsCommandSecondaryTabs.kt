package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.JlsnRole
import com.example.data.TeamCreationRequest
import com.example.data.TeamPackageItem
import com.example.data.TeamPublishingPolicy
import com.example.data.TeamRecord
import com.example.data.TeamVerifiedBadgeStyle
import com.example.data.TeamsCommandEngine
import com.example.data.TeamsCommandState
import com.example.localization.AppLanguage
import com.example.localization.TeamsCommandStrings
import com.example.localization.teamBadgeStringsFor
import com.example.ui.components.TeamVerifiedBadge
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGoldBright
import java.util.UUID

@Composable
internal fun TeamsListTab(
    ts: TeamsCommandStrings,
    state: TeamsCommandState,
    actorUid: String,
    actorRoleRaw: String?,
    isVerifiedAdmin: Boolean,
    isTeamManagerOnly: Boolean = false,
    selectedLanguage: AppLanguage = AppLanguage.AR,
    actorRole: JlsnRole = JlsnRole.MEMBER,
    onOpenPublishForTeam: ((TeamRecord) -> Unit)? = null,
    onApplyOp: (TeamsCommandState, String) -> Unit
) {
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    var adminReason by remember { mutableStateOf("") }
    var adjustJl by remember { mutableStateOf("500") }
    var adjustApex by remember { mutableStateOf("10") }
    var revealedTeamIds by remember { mutableStateOf(emptySet<String>()) }

    // Zero leakage: non-admin users NEVER see closed teams, and team_manager sees ONLY their own active team.
    val visibleTeams = remember(state.teams, isVerifiedAdmin, isTeamManagerOnly, actorUid) {
        when {
            isVerifiedAdmin -> state.teams
            isTeamManagerOnly -> state.teams.filter { !it.isTeamClosed && it.teamManagerUid == actorUid }
            else -> state.teams.filter { !it.isTeamClosed }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (isVerifiedAdmin) {
            item(key = "admin_reason_box") {
                OutlinedTextField(
                    value = adminReason,
                    onValueChange = { adminReason = it.take(180) },
                    label = { Text(ts.adminReasonHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("teams_admin_reason_input")
                )
            }
        }
        if (visibleTeams.isEmpty()) {
            item(key = "empty_teams") {
                Text(ts.emptyState, color = Color.LightGray, modifier = Modifier.padding(16.dp))
            }
        } else {
            items(visibleTeams, key = { it.teamId }) { team ->
                val canSeeSecrets = TeamsCommandEngine.canViewPicode(team, actorUid, actorRoleRaw, isVerifiedAdmin)
                val revealed = revealedTeamIds.contains(team.teamId)
                Surface(
                    color = TeamCardDark,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (team.isTeamClosed) HeartRed.copy(alpha = 0.6f) else TeamBorderDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(team.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                if (team.isTeamVerified) {
                                    TeamVerifiedBadge(
                                        teamName = team.name,
                                        teamGuid = team.guid,
                                        style = TeamVerifiedBadgeStyle.fromKey(team.teamVerifiedBadgeStyle),
                                        reason = team.teamVerifiedReason,
                                        language = selectedLanguage
                                    )
                                }
                            }
                            Surface(
                                color = if (team.isTeamClosed) HeartRed.copy(alpha = 0.2f) else LaneTeal.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = if (team.isTeamClosed) ts.statusClosed else ts.statusActive,
                                    color = if (team.isTeamClosed) HeartRed else LaneTeal,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (canSeeSecrets) {
                            Text(
                                text = "GUID: ${team.guid.ifBlank { "—" }} • ${ts.treasuryJlLabel}: ${team.teamTreasuryJL} • Apex TKN: ${team.teamTreasuryApexTkn}",
                                style = MaterialTheme.typography.labelMedium,
                                color = StadiumGoldBright
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("picode: ${if (revealed) team.picodeVaultPreview.ifBlank { "—" } else "••••••"}", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                                OutlinedButton(onClick = {
                                    revealedTeamIds = if (revealed) revealedTeamIds - team.teamId else revealedTeamIds + team.teamId
                                }) { Text(if (revealed) ts.picodeHideBtn else ts.picodeShowBtn, maxLines = 1) }
                            }
                        }
                        if (team.bio.isNotBlank()) {
                            Text(team.bio, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                        }
                        if (onOpenPublishForTeam != null && TeamPublishingPolicy.canPublishToTeam(team, actorUid, actorRoleRaw, actorRole, isVerifiedAdmin)) {
                            OutlinedButton(
                                onClick = { onOpenPublishForTeam(team) },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("team_publish_btn_${team.teamId}")
                            ) {
                                Text(tbs.publishAsTeamBtn, color = TeamOrange, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isVerifiedAdmin) {
                            HorizontalDivider(color = TeamBorderDark)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!team.isTeamClosed) {
                                    item {
                                        OutlinedButton(onClick = {
                                            val r = TeamsCommandEngine.closeTeam(state, team.teamId, actorUid, true, adminReason, "close_${team.teamId}_${System.currentTimeMillis()}", releaseGuid = false)
                                            onApplyOp(r.state, r.messageKey)
                                        }, modifier = Modifier.height(48.dp)) { Text(ts.closeTeamBtn, color = HeartRed, maxLines = 1) }
                                    }
                                    item {
                                        OutlinedButton(onClick = {
                                            val r = TeamsCommandEngine.closeTeam(state, team.teamId, actorUid, true, adminReason, "closerl_${team.teamId}_${System.currentTimeMillis()}", releaseGuid = true)
                                            onApplyOp(r.state, r.messageKey)
                                        }, modifier = Modifier.height(48.dp)) { Text(ts.closeReleaseGuidBtn, color = HeartRed, maxLines = 1) }
                                    }
                                } else {
                                    item {
                                        Button(
                                            onClick = {
                                                val r = TeamsCommandEngine.reopenTeam(state, team.teamId, actorUid, true, adminReason, "reopen_${team.teamId}_${System.currentTimeMillis()}")
                                                val displayMsg = if (r.messageKey == "ERR_GUID_POOL_FULL") ts.poolFullMsg else r.messageKey
                                                onApplyOp(r.state, displayMsg)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = LaneTeal, contentColor = Color(0xFF061614)),
                                            modifier = Modifier.height(48.dp)
                                        ) { Text(ts.reopenTeamBtn, maxLines = 1) }
                                    }
                                }
                                item {
                                    OutlinedButton(onClick = {
                                        val r = TeamsCommandEngine.deleteTeamReleaseGuid(state, team.teamId, actorUid, true, adminReason, "del_${team.teamId}_${System.currentTimeMillis()}")
                                        onApplyOp(r.state, r.messageKey)
                                    }, modifier = Modifier.height(48.dp)) { Text(ts.deleteReleaseBtn, color = HeartRed, maxLines = 1) }
                                }
                            }
                            Text(ts.treasuryAdjustTitle, style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = adjustJl, onValueChange = { adjustJl = it.filter(Char::isDigit).take(7) }, label = { Text("JL") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = adjustApex, onValueChange = { adjustApex = it.filter(Char::isDigit).take(6) }, label = { Text("Apex TKN") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = {
                                        val r = TeamsCommandEngine.adjustTreasuryAdmin(
                                            state, team.teamId, actorUid, true,
                                            adjustJl.toLongOrNull() ?: 0L, adjustApex.toLongOrNull() ?: 0L,
                                            adminReason, "adj_${team.teamId}_${System.currentTimeMillis()}"
                                        )
                                        onApplyOp(r.state, r.messageKey)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TeamOrange, contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text(ts.grantBtn) }
                                OutlinedButton(
                                    onClick = {
                                        val r = TeamsCommandEngine.adjustTreasuryAdmin(
                                            state, team.teamId, actorUid, true,
                                            -(adjustJl.toLongOrNull() ?: 0L), -(adjustApex.toLongOrNull() ?: 0L),
                                            adminReason, "ded_${team.teamId}_${System.currentTimeMillis()}"
                                        )
                                        onApplyOp(r.state, r.messageKey)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text(ts.deductBtn, color = HeartRed) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TeamRequestsTab(
    ts: TeamsCommandStrings,
    state: TeamsCommandState,
    currentUser: AthleteProfile,
    currentUserRole: JlsnRole,
    actorRoleRawOverride: String? = null,
    isVerifiedAdmin: Boolean,
    members: List<AthleteProfile>,
    onApplyOp: (TeamsCommandState, String) -> Unit
) {
    val uid = currentUser.userId.ifBlank { currentUser.id }
    val effectiveRoleRaw = actorRoleRawOverride ?: currentUser.role
    val canCreate = TeamsCommandEngine.canSubmitTeamRequest(currentUserRole, effectiveRoleRaw, currentUser.featureOverrides, isVerifiedAdmin)
    val hasOpenReq = state.creationRequests.any { it.requesterUid == uid && it.status == "pending" }
    var name by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var adminReason by remember { mutableStateOf("") }

    val visibleReqs = remember(state.creationRequests, uid, isVerifiedAdmin) {
        if (isVerifiedAdmin) state.creationRequests else state.creationRequests.filter { it.requesterUid == uid }
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (canCreate) {
            item(key = "req_form") {
                Surface(color = TeamCardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(ts.requestTeamTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text(ts.teamNameHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = bio, onValueChange = { bio = it.take(160) }, label = { Text(ts.teamBioHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val r = TeamsCommandEngine.submitCreationRequest(
                                    state = state,
                                    requesterUid = uid,
                                    requesterName = currentUser.displayName.ifBlank { "JLSN Member" },
                                    actorRole = currentUserRole,
                                    actorRoleRaw = effectiveRoleRaw,
                                    overrides = currentUser.featureOverrides,
                                    isVerifiedAdmin = isVerifiedAdmin,
                                    proposedName = name,
                                    bio = bio
                                )
                                val msg = when (r.messageKey) {
                                    "ERR_DUPLICATE_PENDING" -> ts.duplicateOpenReqMsg
                                    else -> r.messageKey
                                }
                                onApplyOp(r.state, msg)
                                if (r.ok) { name = ""; bio = "" }
                            },
                            enabled = !hasOpenReq && name.trim().length >= 2,
                            colors = ButtonDefaults.buttonColors(containerColor = TeamOrange, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text(if (hasOpenReq) ts.duplicateOpenReqMsg else ts.submitRequestBtn) }
                    }
                }
            }
        }
        if (isVerifiedAdmin) {
            item(key = "req_admin_reason") {
                OutlinedTextField(value = adminReason, onValueChange = { adminReason = it.take(180) }, label = { Text(ts.adminReasonHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        items(visibleReqs, key = { it.id }) { req ->
            Surface(color = TeamCardDark, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${req.proposedName} [${req.status}]", color = Color.White, fontWeight = FontWeight.Bold)
                    if (req.bio.isNotBlank()) Text(req.bio, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    if (req.rejectionReason.isNotBlank()) Text(req.rejectionReason, color = HeartRed, style = MaterialTheme.typography.labelSmall)
                    if (req.revisionNotes.isNotBlank()) Text(req.revisionNotes, color = StadiumGoldBright, style = MaterialTheme.typography.labelSmall)
                    if (isVerifiedAdmin && req.status == "pending") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = {
                                    val coachUid = members.firstOrNull { JlsnRole.fromKey(it.role) == JlsnRole.COACH }?.let { it.userId.ifBlank { it.id } }.orEmpty()
                                    val r = TeamsCommandEngine.approveTeamCreationRequest(
                                        state, req.id, uid, true, coachUid,
                                        TeamsCommandEngine.DEFAULT_INITIAL_TREASURY_JL,
                                        adminReason, "appreq_${req.id}_${System.currentTimeMillis()}"
                                    )
                                    val msg = when {
                                        r.ok -> "GUID ${r.allocatedGuid} + 10000 JL"
                                        r.messageKey == "ERR_GUID_POOL_FULL" -> ts.poolFullMsg
                                        else -> r.messageKey
                                    }
                                    onApplyOp(r.state, msg)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = LaneTeal, contentColor = Color(0xFF061614)),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text(ts.approveAutoGuidBtn, maxLines = 1) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = {
                                val r = TeamsCommandEngine.reviewCreationRequestAdmin(
                                    state = state,
                                    reqId = req.id,
                                    decision = "revision",
                                    actorUid = uid,
                                    isVerifiedAdmin = true,
                                    adminReason = adminReason,
                                    idempotencyKey = "revreq_${req.id}_${System.currentTimeMillis()}"
                                )
                                onApplyOp(r.state, r.messageKey)
                            }, modifier = Modifier.weight(1f).height(48.dp)) { Text(ts.revisionBtn, color = StadiumGoldBright) }
                            OutlinedButton(onClick = {
                                val r = TeamsCommandEngine.reviewCreationRequestAdmin(
                                    state = state,
                                    reqId = req.id,
                                    decision = "rejected",
                                    actorUid = uid,
                                    isVerifiedAdmin = true,
                                    adminReason = adminReason,
                                    idempotencyKey = "rejreq_${req.id}_${System.currentTimeMillis()}"
                                )
                                onApplyOp(r.state, r.messageKey)
                            }, modifier = Modifier.weight(1f).height(48.dp)) { Text(ts.rejectBtn, color = HeartRed) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminCatalogAndPicodeTab(
    ts: TeamsCommandStrings,
    state: TeamsCommandState,
    actorUid: String,
    onApplyOp: (TeamsCommandState, String) -> Unit
) {
    var pkgTitle by remember { mutableStateOf("") }
    var pkgCost by remember { mutableStateOf("500") }
    var adminReason by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "cat_form") {
            Surface(color = TeamCardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ts.catalogTitle, color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = pkgTitle, onValueChange = { pkgTitle = it.take(40) }, label = { Text("Package Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pkgCost, onValueChange = { pkgCost = it.filter(Char::isDigit).take(6) }, label = { Text("Cost JL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val r = TeamsCommandEngine.addPackageWithAudit(
                                state = state,
                                actorUid = actorUid,
                                isVerifiedAdmin = true,
                                title = pkgTitle,
                                costJl = pkgCost.toLongOrNull() ?: 0L
                            )
                            onApplyOp(r.state, r.messageKey)
                            if (r.ok) pkgTitle = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TeamOrange, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(ts.addPackageBtn) }
                }
            }
        }
        items(state.packages, key = { it.id }) { pkg ->
            Surface(color = TeamCardDark, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, TeamBorderDark), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(pkg.title, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${pkg.costJl} JL • ${pkg.durationDays}d", color = StadiumGoldBright, style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = pkg.enabled, onCheckedChange = { en ->
                        val r = TeamsCommandEngine.togglePackageWithAudit(state, actorUid, true, pkg.id, en)
                        onApplyOp(r.state, r.messageKey)
                    })
                }
            }
        }
        item(key = "picode_hdr") {
            HorizontalDivider(color = TeamBorderDark)
            OutlinedTextField(value = adminReason, onValueChange = { adminReason = it.take(180) }, label = { Text(ts.adminReasonHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(state.picodeRequests.filter { it.status == "pending" }, key = { it.id }) { req ->
            Surface(color = TeamCardDark, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, TeamOrange.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("picode -> ${req.proposedPicode}", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(req.reason, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                val r = TeamsCommandEngine.approvePicodeChange(state, req.id, actorUid, true, adminReason, "pcr_${req.id}_${System.currentTimeMillis()}")
                                onApplyOp(r.state, r.messageKey)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LaneTeal, contentColor = Color(0xFF061614)),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(ts.grantBtn) }
                        OutlinedButton(onClick = {
                            val r = TeamsCommandEngine.rejectPicodeRequestWithAudit(
                                state = state,
                                reqId = req.id,
                                actorUid = actorUid,
                                isVerifiedAdmin = true,
                                adminReason = adminReason,
                                idempotencyKey = "pcr_rej_${req.id}_${System.currentTimeMillis()}"
                            )
                            onApplyOp(r.state, r.messageKey)
                        }, modifier = Modifier.weight(1f).height(48.dp)) { Text(ts.rejectBtn, color = HeartRed) }
                    }
                }
            }
        }
    }
}
