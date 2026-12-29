package com.example.ui.screens.admin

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
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.EconomyRepository
import com.example.localization.UpdatePackageStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright

private sealed interface PendingApexAction {
    data class Adjust(val uid: String, val name: String, val action: String, val amount: Long, val reason: String) : PendingApexAction
    data class Freeze(val uid: String, val name: String, val frozen: Boolean, val reason: String) : PendingApexAction
    data class Duration(val uid: String, val name: String, val days: Int, val reason: String) : PendingApexAction
}

/**
 * Full Apex TKN (Rare Token) administration card.
 *
 * SECURITY NOTE:
 *  - Rendered exclusively inside jlns-admin console (verified email: daiaareziouk86@gmail.com).
 *  - Every operation requires a mandatory reason (>= 3 chars) and confirmation dialog.
 *  - Pack duration is strictly restricted to 7 / 15 / 30 / 90 / 120 / 365 days (never permanent).
 */
@Composable
fun AdminApexTokenCard(
    strings: UpdatePackageStrings,
    members: List<AthleteProfile>,
    onAdjustApexTokens: (targetUid: String, action: String, amount: Long, reason: String) -> Unit,
    onSetApexFreeze: (targetUid: String, frozen: Boolean, reason: String) -> Unit,
    onSetApexDuration: (targetUid: String, durationDays: Int, reason: String) -> Unit
) {
    var selectedUid by remember(members) { mutableStateOf(members.firstOrNull()?.userId.orEmpty()) }
    val selectedMember = members.firstOrNull { (it.userId.ifBlank { it.id }) == selectedUid }
    val selectedName = selectedMember?.displayName?.ifBlank { selectedUid.take(6) } ?: selectedUid.take(6)

    var amountText by remember { mutableStateOf("10") }
    var reason by remember { mutableStateOf("") }
    var selectedDays by remember { mutableIntStateOf(30) }
    var pendingAction by remember { mutableStateOf<PendingApexAction?>(null) }

    val reasonReady = selectedUid.isNotBlank() && reason.trim().length >= 3

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StadiumGoldBright.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .testTag("admin_apex_token_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Diamond, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(20.dp))
                Text(
                    text = strings.adminApexTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = StadiumGoldBright
                )
            }
            Text(
                text = strings.adminApexServerNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(members.take(12), key = { it.userId.ifBlank { it.id } }) { m ->
                    val uid = m.userId.ifBlank { m.id }
                    FilterChip(
                        selected = selectedUid == uid,
                        onClick = { selectedUid = uid },
                        label = { Text(m.displayName.ifBlank { uid.take(6) }) }
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(6) },
                label = { Text("Apex TKN") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_apex_amount_input")
            )

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it.take(240) },
                label = { Text(strings.adminApexReasonLabel) },
                singleLine = false,
                modifier = Modifier.fillMaxWidth().testTag("admin_apex_reason_input")
            )

            // Grant / Deduct / Set / Revoke All
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val amt = amountText.toLongOrNull() ?: 0L
                        if (amt > 0L) pendingAction = PendingApexAction.Adjust(selectedUid, selectedName, "GRANT", amt, reason.trim())
                    },
                    enabled = reasonReady,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_apex_grant_btn")
                ) { Text(strings.adminApexGrantBtn, maxLines = 1) }
                OutlinedButton(
                    onClick = {
                        val amt = amountText.toLongOrNull() ?: 0L
                        if (amt > 0L) pendingAction = PendingApexAction.Adjust(selectedUid, selectedName, "DEDUCT", amt, reason.trim())
                    },
                    enabled = reasonReady,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_apex_deduct_btn")
                ) { Text(strings.adminApexDeductBtn, maxLines = 1) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val amt = amountText.toLongOrNull() ?: 0L
                        pendingAction = PendingApexAction.Adjust(selectedUid, selectedName, "SET", amt, reason.trim())
                    },
                    enabled = reasonReady,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_apex_set_btn")
                ) { Text(strings.adminApexSetBtn, maxLines = 1) }
                OutlinedButton(
                    onClick = {
                        pendingAction = PendingApexAction.Adjust(selectedUid, selectedName, "REVOKE_ALL", 0L, reason.trim())
                    },
                    enabled = reasonReady,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_apex_revoke_btn")
                ) { Text(strings.adminApexRevokeBtn, color = HeartRed, maxLines = 1) }
            }

            // Freeze / Unfreeze
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { pendingAction = PendingApexAction.Freeze(selectedUid, selectedName, true, reason.trim()) },
                    enabled = reasonReady,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_apex_freeze_btn")
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = HeartRed, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.adminApexFreezeBtn, color = HeartRed, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { pendingAction = PendingApexAction.Freeze(selectedUid, selectedName, false, reason.trim()) },
                    enabled = reasonReady,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_apex_unfreeze_btn")
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.adminApexUnfreezeBtn, color = LaneTeal, maxLines = 1)
                }
            }

            HorizontalDivider()

            // Allowed temporary durations ONLY (7 / 15 / 30 / 90 / 120 / 365 days)
            Text(strings.adminApexDurationLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EconomyRepository.ALLOWED_APEX_DURATION_DAYS) { days ->
                    FilterChip(
                        selected = selectedDays == days,
                        onClick = { selectedDays = days },
                        label = { Text("${days}d") },
                        modifier = Modifier.testTag("admin_apex_duration_$days")
                    )
                }
            }
            Button(
                onClick = {
                    pendingAction = PendingApexAction.Duration(selectedUid, selectedName, selectedDays, reason.trim())
                },
                enabled = reasonReady,
                colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_apex_apply_duration_btn")
            ) {
                Text("${strings.adminApexApplyDurationBtn} (${selectedDays}d)", fontWeight = FontWeight.Bold)
            }
        }
    }

    // Mandatory Confirmation Dialog before executing any Apex TKN admin operation
    pendingAction?.let { action ->
        val summary = when (action) {
            is PendingApexAction.Adjust -> "${action.name}: ${action.action} (${action.amount} Apex TKN) — ${action.reason}"
            is PendingApexAction.Freeze -> "${action.name}: ${if (action.frozen) strings.adminApexFreezeBtn else strings.adminApexUnfreezeBtn} — ${action.reason}"
            is PendingApexAction.Duration -> "${action.name}: ${action.days}d — ${action.reason}"
        }
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(strings.adminApexConfirmTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(strings.adminApexConfirmBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (action) {
                            is PendingApexAction.Adjust -> onAdjustApexTokens(action.uid, action.action, action.amount, action.reason)
                            is PendingApexAction.Freeze -> onSetApexFreeze(action.uid, action.frozen, action.reason)
                            is PendingApexAction.Duration -> onSetApexDuration(action.uid, action.days, action.reason)
                        }
                        reason = ""
                        pendingAction = null
                    },
                    modifier = Modifier.testTag("admin_apex_confirm_execute_btn")
                ) { Text(strings.adminApexConfirmAction) }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) { Text(strings.adminApexCancel) }
            }
        )
    }
}
