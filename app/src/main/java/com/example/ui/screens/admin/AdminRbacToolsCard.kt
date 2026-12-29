package com.example.ui.screens.admin

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.JlsnRole
import com.example.data.VipAdminAction
import com.example.data.VipStatus
import com.example.data.formatVipExpiryDate
import com.example.data.isVipCurrentlyActive
import com.example.data.resolveUserRole
import com.example.data.vipRemainingDays
import com.example.localization.RbacStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold

/**
 * Super-Admin Role Manager card inside Admin Console.
 * Search users by email or UID, inspect current role/status, select any of the 5 RBAC roles,
 * enter a mandatory reason (>= 3 chars), and persist atomically via Firestore Transaction + audit_logs.
 */
@Composable
fun AdminRoleManagerCard(
    rbacStrings: RbacStrings,
    members: List<AthleteProfile>,
    rolesMap: Map<String, JlsnRole>,
    isBusy: Boolean,
    onSaveRoleWithReason: (targetUid: String, targetName: String, newRole: JlsnRole, reason: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedUid by remember { mutableStateOf<String?>(null) }
    var selectedRole by remember { mutableStateOf(JlsnRole.MEMBER) }
    var reason by remember { mutableStateOf("") }
    var showReasonError by remember { mutableStateOf(false) }

    val filtered = remember(members, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) members.take(6)
        else members.filter { m ->
            val uid = m.userId.ifBlank { m.id }.lowercase()
            m.email.lowercase().contains(q) ||
                uid.contains(q) ||
                m.displayName.lowercase().contains(q) ||
                m.handle.lowercase().contains(q)
        }.take(8)
    }

    val selectedMember = remember(members, selectedUid) {
        selectedUid?.let { id -> members.firstOrNull { (it.userId.ifBlank { it.id }) == id } }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(rbacStrings.adminRolesToolTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(rbacStrings.adminServerLockedNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(rbacStrings.adminSearchUserHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_role_search_input")
            )

            filtered.forEach { member ->
                val uid = member.userId.ifBlank { member.id }
                val role = resolveUserRole(member, rolesMap)
                val isSelected = uid == selectedUid
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            selectedUid = uid
                            selectedRole = role
                            showReasonError = false
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.displayName.ifBlank { uid }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = listOfNotNull(
                                    member.email.takeIf { it.isNotBlank() },
                                    "UID: ${uid.take(12)}…"
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RoleBadge(rbacStrings.roleLabel(role), role)
                    }
                }
            }

            selectedMember?.let { target ->
                val targetUid = target.userId.ifBlank { target.id }
                val currentRole = resolveUserRole(target, rolesMap)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "${rbacStrings.adminCurrentRoleLabel}: ${rbacStrings.roleLabel(currentRole)} • ${target.accountStatus}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StadiumGold,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(JlsnRole.entries) { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(rbacStrings.roleLabel(role)) },
                            modifier = Modifier.testTag("admin_role_pick_${role.key}")
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        if (it.length <= 220) {
                            reason = it
                            if (it.trim().length >= 3) showReasonError = false
                        }
                    },
                    label = { Text(rbacStrings.adminReasonLabel) },
                    isError = showReasonError,
                    supportingText = if (showReasonError) {
                        { Text(rbacStrings.adminReasonRequiredError) }
                    } else null,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("admin_role_reason_input")
                )
                Button(
                    onClick = {
                        val cleanReason = reason.trim()
                        if (cleanReason.length < 3) {
                            showReasonError = true
                            return@Button
                        }
                        onSaveRoleWithReason(targetUid, target.displayName.ifBlank { targetUid }, selectedRole, cleanReason)
                        reason = ""
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_save_role_btn")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(rbacStrings.adminSaveRoleBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Exclusive Super-Admin VIP Membership Manager card inside Admin Console.
 * Supports Grant Temp, Extend, Set Permanent, Freeze, Unfreeze, and Revoke Now.
 * VIP grants ZERO admin rights and cannot be bought with JL or Apex TKN.
 */
@Composable
fun AdminVipManagerCard(
    rbacStrings: RbacStrings,
    members: List<AthleteProfile>,
    isBusy: Boolean,
    onManageVip: (targetUid: String, targetName: String, action: VipAdminAction, durationDays: Int, reason: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedUid by remember { mutableStateOf<String?>(null) }
    var durationDaysText by remember { mutableStateOf("30") }
    var reason by remember { mutableStateOf("") }
    var showReasonError by remember { mutableStateOf(false) }

    val filtered = remember(members, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) members.take(6)
        else members.filter { m ->
            val uid = m.userId.ifBlank { m.id }.lowercase()
            m.email.lowercase().contains(q) ||
                uid.contains(q) ||
                m.displayName.lowercase().contains(q)
        }.take(8)
    }

    val selectedMember = remember(members, selectedUid) {
        selectedUid?.let { id -> members.firstOrNull { (it.userId.ifBlank { it.id }) == id } }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = StadiumGold)
                Column(modifier = Modifier.weight(1f)) {
                    Text(rbacStrings.adminVipToolTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(rbacStrings.vipAdminOnlyNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(rbacStrings.adminSearchUserHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_vip_search_input")
            )

            filtered.forEach { member ->
                val uid = member.userId.ifBlank { member.id }
                val isSelected = uid == selectedUid
                val vipActive = member.isVipCurrentlyActive()
                val daysLeft = member.vipRemainingDays()
                val statusText = when {
                    member.vipStatus.equals(VipStatus.FROZEN.key, true) -> rbacStrings.vipFrozenLabel
                    member.vipStatus.equals(VipStatus.REVOKED.key, true) -> rbacStrings.vipRevokedLabel
                    vipActive && daysLeft == -1L -> "${rbacStrings.vipActiveLabel} • ${rbacStrings.vipPermanentLabel}"
                    vipActive -> "${rbacStrings.vipActiveLabel} • ${formatVipExpiryDate(member.vipExpiresAt)}"
                    else -> "—"
                }
                Surface(
                    color = if (isSelected) StadiumGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isSelected) StadiumGold else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable {
                            selectedUid = uid
                            showReasonError = false
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.displayName.ifBlank { uid }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = listOfNotNull(member.email.takeIf { it.isNotBlank() }, uid.take(10)).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (vipActive) StadiumGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            selectedMember?.let { target ->
                val targetUid = target.userId.ifBlank { target.id }
                val targetName = target.displayName.ifBlank { targetUid }
                val parsedDays = durationDaysText.toIntOrNull()?.coerceIn(1, 3650) ?: 30
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 90, 365).forEach { preset ->
                        FilterChip(
                            selected = parsedDays == preset,
                            onClick = { durationDaysText = preset.toString() },
                            label = { Text("${preset}d") }
                        )
                    }
                    OutlinedTextField(
                        value = durationDaysText,
                        onValueChange = { txt -> durationDaysText = txt.filter { it.isDigit() }.take(4) },
                        label = { Text(rbacStrings.adminVipDurationDaysLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        if (it.length <= 220) {
                            reason = it
                            if (it.trim().length >= 3) showReasonError = false
                        }
                    },
                    label = { Text(rbacStrings.adminReasonLabel) },
                    isError = showReasonError,
                    supportingText = if (showReasonError) {
                        { Text(rbacStrings.adminReasonRequiredError) }
                    } else null,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("admin_vip_reason_input")
                )

                fun dispatch(action: VipAdminAction) {
                    val clean = reason.trim()
                    if (clean.length < 3) {
                        showReasonError = true
                        return
                    }
                    onManageVip(targetUid, targetName, action, parsedDays, clean)
                    reason = ""
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Button(
                            onClick = { dispatch(VipAdminAction.GRANT_TEMP) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("vip_grant_temp_btn")
                        ) {
                            Text(rbacStrings.adminVipGrantTempBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { dispatch(VipAdminAction.EXTEND) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("vip_extend_btn")
                        ) {
                            Text(rbacStrings.adminVipExtendBtn)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { dispatch(VipAdminAction.MAKE_PERMANENT) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("vip_permanent_btn")
                        ) {
                            Text(rbacStrings.adminVipPermanentBtn, color = LaneTeal)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { dispatch(VipAdminAction.FREEZE) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("vip_freeze_btn")
                        ) {
                            Text(rbacStrings.adminVipFreezeBtn)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { dispatch(VipAdminAction.UNFREEZE) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("vip_unfreeze_btn")
                        ) {
                            Text(rbacStrings.adminVipUnfreezeBtn)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { dispatch(VipAdminAction.REVOKE) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("vip_revoke_btn")
                        ) {
                            Text(rbacStrings.adminVipRevokeBtn, color = HeartRed)
                        }
                    }
                }
            }
        }
    }
}
