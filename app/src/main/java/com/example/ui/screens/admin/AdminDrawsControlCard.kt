package com.example.ui.screens.admin

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.DrawPoolKind
import com.example.data.DrawTicketSection
import com.example.data.SuperAdminPolicy
import com.example.data.SystemConfig
import com.example.localization.LocalAppStrings
import com.example.localization.scopedDrawsStringsFor
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright

/**
 * Exclusive `jlns-admin` controls for the 4 independent draws:
 * - 4 independent enable/disable switches (audited in `audit_logs`).
 * - Manual scoped ticket gifting across `member_draw`, `athlete_coach_draw`, `team_draw`,
 *   `moderator_draw`, and `event_draw` with mandatory `adminReason` (>= 3 chars).
 */
@Composable
fun AdminDrawsControlCard(
    members: List<AthleteProfile>,
    systemConfig: SystemConfig,
    onToggleDraw: (DrawPoolKind, Boolean) -> Unit,
    onGrantTickets: (targetUid: String, section: DrawTicketSection, pool: DrawPoolKind, amount: Long, reason: String) -> Unit
) {
    val lang = LocalAppStrings.current.language
    val sds = remember(lang) { scopedDrawsStringsFor(lang) }
    val eligibleMembers = remember(members) {
        members.filter { (it.userId.ifBlank { it.id }) != SuperAdminPolicy.SUPER_ADMIN_UID }
    }
    var selectedUid by remember(eligibleMembers) {
        mutableStateOf(eligibleMembers.firstOrNull()?.let { it.userId.ifBlank { it.id } }.orEmpty())
    }
    var selectedSection by remember { mutableStateOf(DrawTicketSection.MEMBER_DRAW) }
    var selectedPool by remember { mutableStateOf(DrawPoolKind.JOUR) }
    var amountText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .testTag("admin_draws_control_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Casino, contentDescription = null, tint = StadiumGoldBright)
                Text(sds.adminControlsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
            }

            // 4 Independent Switches
            DrawToggleRow(sds.adminToggleJourLabel, systemConfig.jourDrawEnabled, "admin_toggle_jour") {
                onToggleDraw(DrawPoolKind.JOUR, it)
            }
            DrawToggleRow(sds.adminToggleFridayLabel, systemConfig.fridayDrawEnabled, "admin_toggle_friday") {
                onToggleDraw(DrawPoolKind.FRIDAY, it)
            }
            DrawToggleRow(sds.adminToggleWinLossLabel, systemConfig.winLossDrawEnabled, "admin_toggle_winloss") {
                onToggleDraw(DrawPoolKind.WIN_LOSS, it)
            }
            DrawToggleRow(sds.adminToggleRareLabel, systemConfig.rareTokenEnabled, "admin_toggle_rare") {
                onToggleDraw(DrawPoolKind.RARE_TOKEN, it)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Scoped Manual Ticket Grant (exclusive jlns-admin + mandatory reason + audit_logs)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.ConfirmationNumber, contentDescription = null, tint = LaneTeal)
                Text(sds.adminGrantTicketTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = LaneTeal)
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(eligibleMembers.take(12), key = { it.userId.ifBlank { it.id } }) { m ->
                    val uid = m.userId.ifBlank { m.id }
                    FilterChip(
                        selected = selectedUid == uid,
                        onClick = { selectedUid = uid },
                        label = { Text(m.displayName.ifBlank { uid.take(6) }, maxLines = 1) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DrawTicketSection.entries, key = { it.key }) { sec ->
                    FilterChip(
                        selected = selectedSection == sec,
                        onClick = { selectedSection = sec },
                        label = { Text(sec.key, maxLines = 1) }
                    )
                }
            }

            val grantablePools = remember { listOf(DrawPoolKind.JOUR, DrawPoolKind.WIN_LOSS, DrawPoolKind.RARE_TOKEN) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(grantablePools, key = { it.key }) { pool ->
                    FilterChip(
                        selected = selectedPool == pool,
                        onClick = { selectedPool = pool },
                        label = { Text(sds.poolName(pool), maxLines = 1) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Qty") },
                    singleLine = true,
                    modifier = Modifier.width(86.dp)
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(sds.adminReasonRequiredHint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_ticket_reason_input")
                )
            }

            Button(
                onClick = {
                    val qty = (amountText.toLongOrNull() ?: 0L).coerceIn(1L, 50L)
                    if (selectedUid.isNotBlank() && reason.trim().length >= 3) {
                        onGrantTickets(selectedUid, selectedSection, selectedPool, qty, reason.trim())
                        reason = ""
                    }
                },
                enabled = selectedUid.isNotBlank() && reason.trim().length >= 3 && (amountText.toLongOrNull() ?: 0L) in 1L..50L,
                colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_grant_scoped_tickets_btn")
            ) {
                Spacer(Modifier.width(4.dp))
                Text(sds.adminGrantTicketBtn, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DrawToggleRow(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
