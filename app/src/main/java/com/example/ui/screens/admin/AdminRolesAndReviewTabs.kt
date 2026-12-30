package com.example.ui.screens.admin

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.JlsnRole
import com.example.data.JoinRequest
import com.example.data.TrackDiscipline
import com.example.data.VerificationRequest
import com.example.data.VipAdminAction
import com.example.localization.AdminStrings
import com.example.localization.LocalAppStrings
import com.example.localization.rbacStringsFor
import com.example.ui.components.AthleteAvatar
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold

@Composable
fun AdminRolesTab(
    adminStrings: AdminStrings,
    members: List<AthleteProfile>,
    rolesMap: Map<String, JlsnRole>,
    isBusy: Boolean,
    onAssignRole: (targetUid: String, targetName: String, newRole: JlsnRole) -> Unit,
    onSaveRoleWithReason: ((targetUid: String, targetName: String, newRole: JlsnRole, reason: String) -> Unit)? = null,
    onManageVip: ((targetUid: String, targetName: String, action: VipAdminAction, durationDays: Int, reason: String) -> Unit)? = null,
    isVerifiedSuperAdmin: Boolean = false
) {
    val rbacStrings = remember(adminStrings.language) { rbacStringsFor(adminStrings.language) }
    var pendingRoleChange by remember { mutableStateOf<Triple<String, String, JlsnRole>?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onSaveRoleWithReason != null) {
            item(key = "rbac_role_manager_card") {
                AdminRoleManagerCard(
                    rbacStrings = rbacStrings,
                    members = members,
                    rolesMap = rolesMap,
                    isBusy = isBusy,
                    onSaveRoleWithReason = onSaveRoleWithReason
                )
            }
        }
        if (onManageVip != null) {
            item(key = "rbac_vip_manager_card") {
                AdminVipManagerCard(
                    rbacStrings = rbacStrings,
                    members = members,
                    isBusy = isBusy,
                    onManageVip = onManageVip
                )
            }
        }
        item(key = "permissions_matrix") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(adminStrings.permissionsMatrixTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    PermissionLegendRow(adminStrings.roleAdmin, adminStrings.permAdminDesc, MaterialTheme.colorScheme.primary)
                    PermissionLegendRow(adminStrings.roleModerator, adminStrings.permModeratorDesc, LaneTeal)
                    PermissionLegendRow(adminStrings.roleTeamManager, adminStrings.permTeamManagerDesc, Color(0xFFFF6B2C))
                    PermissionLegendRow(adminStrings.roleCoach, adminStrings.permCoachDesc, StadiumGold)
                    PermissionLegendRow(adminStrings.roleAthlete, rbacStrings.roleAthleteLabel, MaterialTheme.colorScheme.secondary)
                    PermissionLegendRow(adminStrings.roleMember, adminStrings.permMemberDesc, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        items(members, key = { "role_${it.userId.ifBlank { it.id }}" }) { member ->
            val uid = member.userId.ifBlank { member.id }
            val currentRole = rolesMap[uid] ?: JlsnRole.MEMBER
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AthleteAvatar(
                            name = member.displayName.ifBlank { "J" },
                            avatarPreset = member.avatarPreset,
                            avatarBase64 = member.avatarBase64,
                            size = 42.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("@${member.handle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RoleBadge(adminStrings.roleLabel(currentRole), currentRole)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(JlsnRole.entries) { role ->
                            val involvesTeamManager = role == JlsnRole.TEAM_MANAGER || currentRole == JlsnRole.TEAM_MANAGER
                            val chipEnabled = !isBusy && (!involvesTeamManager || isVerifiedSuperAdmin)
                            FilterChip(
                                selected = currentRole == role,
                                enabled = chipEnabled,
                                onClick = {
                                    if (!chipEnabled || currentRole == role) return@FilterChip
                                    // Server mirror: assigning or revoking team_manager is exclusive to jlns-admin
                                    // with mandatory adminReason (>= 3 chars) logged in audit_logs.
                                    if (onSaveRoleWithReason != null) {
                                        pendingRoleChange = Triple(uid, member.displayName.ifBlank { uid }, role)
                                    } else if (!involvesTeamManager) {
                                        onAssignRole(uid, member.displayName, role)
                                    }
                                },
                                label = { Text(adminStrings.roleLabel(role)) },
                                modifier = Modifier.testTag("role_chip_${uid}_${role.key}")
                            )
                        }
                    }
                }
            }
        }
    }

    pendingRoleChange?.let { (targetUid, targetName, targetRole) ->
        ReasonInputDialog(
            title = "${adminStrings.assignRoleLabel}: ${adminStrings.roleLabel(targetRole)}",
            adminStrings = adminStrings,
            onConfirm = { reason ->
                if (isVerifiedSuperAdmin || targetRole != JlsnRole.TEAM_MANAGER) {
                    onSaveRoleWithReason?.invoke(targetUid, targetName, targetRole, reason)
                }
                pendingRoleChange = null
            },
            onDismiss = { pendingRoleChange = null }
        )
    }
}

@Composable
private fun PermissionLegendRow(role: String, desc: String, color: Color) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
            Text(
                text = role,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun RoleBadge(label: String, role: JlsnRole) {
    val color = when (role) {
        JlsnRole.ADMIN -> MaterialTheme.colorScheme.primary
        JlsnRole.MODERATOR -> LaneTeal
        JlsnRole.TEAM_MANAGER -> Color(0xFFFF6B2C)
        JlsnRole.COACH -> StadiumGold
        JlsnRole.ATHLETE -> MaterialTheme.colorScheme.secondary
        JlsnRole.MEMBER -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = color.copy(alpha = 0.18f), shape = RoundedCornerShape(999.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun AdminVerificationTab(
    adminStrings: AdminStrings,
    verificationRequests: List<VerificationRequest>,
    joinRequests: List<JoinRequest>,
    isBusy: Boolean,
    onReviewVerification: (VerificationRequest, status: String, reason: String) -> Unit,
    onReviewJoin: (JoinRequest, status: String, reason: String) -> Unit
) {
    val appStrings = LocalAppStrings.current
    val rbacStrings = remember(adminStrings.language) { rbacStringsFor(adminStrings.language) }
    var pendingRejectVerif by remember { mutableStateOf<Pair<VerificationRequest, String>?>(null) }
    var pendingRejectJoin by remember { mutableStateOf<Pair<JoinRequest, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "verif_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(20.dp))
                    Text(rbacStrings.adminVerifyRequestsTab, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    rbacStrings.verificationSeparateNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (verificationRequests.isEmpty()) {
            item(key = "verif_empty") {
                Text(
                    rbacStrings.adminNoRequestsMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
        } else {
            items(verificationRequests, key = { "vr_${it.id.ifBlank { it.userId }}" }) { req ->
                ReviewItemCard(
                    title = req.displayName,
                    subtitle = listOfNotNull(req.email.takeIf { it.isNotBlank() }, req.requestedRole, req.licenseId?.takeIf { it.isNotBlank() }).joinToString(" • "),
                    note = req.note,
                    status = req.status,
                    reviewReason = req.reviewReason,
                    adminStrings = adminStrings,
                    isBusy = isBusy,
                    onApprove = { onReviewVerification(req, "verified", "") },
                    onReject = { pendingRejectVerif = req to "rejected" },
                    onRequestReview = { pendingRejectVerif = req to "REVIEW" }
                )
            }
        }

        item(key = "join_header") {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(adminStrings.joinSectionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (joinRequests.isEmpty()) {
            item(key = "join_empty") {
                Text(
                    appStrings.noJoinRequests,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
        } else {
            items(joinRequests, key = { "jr_${it.id.ifBlank { it.userId }}" }) { req ->
                ReviewItemCard(
                    title = req.displayName,
                    subtitle = appStrings.disciplineLabel(TrackDiscipline.fromKey(req.specialty)),
                    note = req.note,
                    status = req.status,
                    reviewReason = req.reviewReason,
                    adminStrings = adminStrings,
                    isBusy = isBusy,
                    onApprove = { onReviewJoin(req, "APPROVED", "") },
                    onReject = { pendingRejectJoin = req to "REJECTED" },
                    onRequestReview = { pendingRejectJoin = req to "REVIEW" }
                )
            }
        }
    }

    pendingRejectVerif?.let { (req, targetStatus) ->
        ReasonInputDialog(
            title = if (targetStatus == "REJECTED") adminStrings.rejectWithReason else adminStrings.requestReview,
            adminStrings = adminStrings,
            onConfirm = { reason ->
                onReviewVerification(req, targetStatus, reason)
                pendingRejectVerif = null
            },
            onDismiss = { pendingRejectVerif = null }
        )
    }
    pendingRejectJoin?.let { (req, targetStatus) ->
        ReasonInputDialog(
            title = if (targetStatus == "REJECTED") adminStrings.rejectWithReason else adminStrings.requestReview,
            adminStrings = adminStrings,
            onConfirm = { reason ->
                onReviewJoin(req, targetStatus, reason)
                pendingRejectJoin = null
            },
            onDismiss = { pendingRejectJoin = null }
        )
    }
}

@Composable
private fun ReviewItemCard(
    title: String,
    subtitle: String,
    note: String,
    status: String,
    reviewReason: String?,
    adminStrings: AdminStrings,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onRequestReview: () -> Unit
) {
    val appStrings = LocalAppStrings.current
    val (statusColor, statusLabel) = when (status.uppercase()) {
        "APPROVED", "VERIFIED" -> LaneTeal to appStrings.statusApproved
        "REJECTED" -> HeartRed to appStrings.statusRejected
        "REVIEW" -> StadiumGold to adminStrings.statusReview
        else -> MaterialTheme.colorScheme.primary to appStrings.statusPending
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Surface(color = statusColor.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (note.isNotBlank()) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!reviewReason.isNullOrBlank()) {
                Surface(color = statusColor.copy(alpha = 0.10f), shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "${adminStrings.reasonLabel}: $reviewReason",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy && status != "APPROVED",
                        colors = ButtonDefaults.buttonColors(containerColor = LaneTeal, contentColor = Color(0xFF061614)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(appStrings.approve, fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onRequestReview,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(adminStrings.requestReview)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = HeartRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(appStrings.reject, color = HeartRed)
                    }
                }
            }
        }
    }
}

@Composable
fun ReasonInputDialog(
    title: String,
    adminStrings: AdminStrings,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val appStrings = LocalAppStrings.current
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { if (it.length <= 220) reason = it },
                label = { Text(adminStrings.reasonLabel) },
                placeholder = { Text(adminStrings.reasonPlaceholder) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("admin_reason_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                enabled = reason.trim().length >= 3
            ) {
                Text(appStrings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(appStrings.cancel) }
        }
    )
}
