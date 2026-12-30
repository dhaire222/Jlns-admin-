package com.example.ui.components

import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.FeatureKey
import com.example.data.JlsnRole
import com.example.data.hasBlueBadge
import com.example.data.isFeatureVisible
import com.example.localization.RbacStrings
import com.example.ui.theme.StadiumGold

/**
 * Quick Admin Controls embedded inside Profile screen.
 * VISIBLE EXCLUSIVELY when `isSuperAdmin == true` (verified daiaareziouk86@gmail.com / O1MrBd5ctxecoX97JUuzkwgQjrX2).
 * All changes require a mandatory reason (>= 3 chars) and persist atomically to Firestore + `audit_logs`.
 */
@Composable
fun AdminProfileControlsCard(
    rbacStrings: RbacStrings,
    targetProfile: AthleteProfile,
    currentRole: JlsnRole,
    isBusy: Boolean,
    onSaveRole: (newRole: JlsnRole, reason: String) -> Unit,
    onSaveBlueBadge: (enabled: Boolean, reason: String) -> Unit,
    onSaveFeatureOverrides: (overrides: Map<String, Boolean>, reason: String) -> Unit
) {
    var selectedRole by remember(targetProfile.userId, currentRole) { mutableStateOf(currentRole) }
    var blueBadgeEnabled by remember(targetProfile.userId, targetProfile.blueBadge, targetProfile.isVerified, targetProfile.verifiedBadge) {
        mutableStateOf(targetProfile.hasBlueBadge())
    }
    val overridesState = remember(targetProfile.userId, targetProfile.featureOverrides) {
        mutableStateMapOf<String, Boolean>().apply {
            FeatureKey.entries.forEach { fk ->
                put(fk.key, isFeatureVisible(currentRole, targetProfile.featureOverrides, fk))
            }
        }
    }
    var reason by remember { mutableStateOf("") }
    var showReasonError by remember { mutableStateOf(false) }

    fun validReasonOrFlag(): String? {
        val clean = reason.trim()
        return if (clean.length < 3) {
            showReasonError = true
            null
        } else {
            showReasonError = false
            clean
        }
    }

    val selectableRoles = remember {
        listOf(JlsnRole.MEMBER, JlsnRole.ATHLETE, JlsnRole.COACH, JlsnRole.TEAM_MANAGER, JlsnRole.MODERATOR)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, StadiumGold.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .testTag("admin_profile_controls_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = StadiumGold)
                Column(modifier = Modifier.weight(1f)) {
                    Text(rbacStrings.adminProfileControlsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(rbacStrings.adminProfileControlsSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Mandatory reason input for all edits in this card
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
                modifier = Modifier.fillMaxWidth().testTag("admin_profile_reason_input")
            )

            // 1. Role selector
            Text(rbacStrings.adminCurrentRoleLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(selectableRoles) { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(rbacStrings.roleLabel(role)) },
                        modifier = Modifier.testTag("profile_role_chip_${role.key}")
                    )
                }
            }
            Button(
                onClick = {
                    val clean = validReasonOrFlag() ?: return@Button
                    onSaveRole(selectedRole, clean)
                    reason = ""
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_save_role_btn")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(rbacStrings.adminSaveRoleBtn, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. Blue Badge toggle (independent from profileVerificationStatus)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Verified, contentDescription = null, tint = Color(0xFF3B9EFF), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(rbacStrings.adminBlueBadgeToggle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Switch(
                    checked = blueBadgeEnabled,
                    onCheckedChange = { blueBadgeEnabled = it },
                    modifier = Modifier.testTag("profile_blue_badge_switch")
                )
            }
            OutlinedButton(
                onClick = {
                    val clean = validReasonOrFlag() ?: return@OutlinedButton
                    onSaveBlueBadge(blueBadgeEnabled, clean)
                    reason = ""
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_save_badge_btn")
            ) {
                Text(rbacStrings.blueBadgeLabel, fontWeight = FontWeight.SemiBold)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3. Per-user featureOverrides switches
            Text(rbacStrings.adminOverridesTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            FeatureKey.entries.forEach { fk ->
                val checked = overridesState[fk.key] ?: isFeatureVisible(selectedRole, targetProfile.featureOverrides, fk)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = rbacStrings.featureLabel(fk),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = checked,
                        onCheckedChange = { overridesState[fk.key] = it },
                        modifier = Modifier.testTag("profile_override_${fk.key}")
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    val clean = validReasonOrFlag() ?: return@OutlinedButton
                    onSaveFeatureOverrides(overridesState.toMap(), clean)
                    reason = ""
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_save_overrides_btn")
            ) {
                Text(rbacStrings.adminOverridesTitle, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
