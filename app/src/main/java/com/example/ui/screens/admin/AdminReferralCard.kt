package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ReferralEntry
import com.example.localization.SocialVaultStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright

/**
 * Exclusive `jlns-admin` (`daiaareziouk86@gmail.com`) control card for the Apex TKN Referral program.
 * - Toggle program active/paused
 * - Edit reward per qualified referral (Apex TKN) & monthly cap per referrer
 * - Approve/Qualify, Freeze, or Revoke referrals with mandatory reason (>= 3 chars) & audit trail.
 */
@Composable
fun AdminReferralCard(
    s: SocialVaultStrings,
    programEnabled: Boolean,
    currentReward: Long,
    currentMonthlyCap: Long,
    referrals: List<ReferralEntry>,
    onSaveConfig: (enabled: Boolean, rewardApex: Long, monthlyCap: Long) -> Unit,
    onManageReferral: (entry: ReferralEntry, action: String, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var enabled by remember(programEnabled) { mutableStateOf(programEnabled) }
    var rewardText by remember(currentReward) { mutableStateOf(currentReward.toString()) }
    var capText by remember(currentMonthlyCap) { mutableStateOf(currentMonthlyCap.toString()) }
    var reason by remember { mutableStateOf("") }
    val reasonReady = reason.trim().length >= 3

    Surface(
        color = Color(0xFF13151B),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StadiumGoldBright.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth().testTag("admin_referral_control_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = s.referralAdminTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = StadiumGoldBright
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.referralAdminEnabled, style = MaterialTheme.typography.bodyMedium)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = rewardText,
                    onValueChange = { rewardText = it.filter(Char::isDigit).take(3) },
                    label = { Text(s.referralAdminRewardLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = capText,
                    onValueChange = { capText = it.filter(Char::isDigit).take(3) },
                    label = { Text(s.referralAdminCapLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    val r = rewardText.toLongOrNull() ?: 1L
                    val c = capText.toLongOrNull() ?: 10L
                    onSaveConfig(enabled, r.coerceIn(0L, 100L), c.coerceIn(0L, 500L))
                },
                colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_referral_save_btn")
            ) {
                Text(s.referralAdminSaveBtn, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider()

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it.take(240) },
                label = { Text(s.referralReasonHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_referral_reason_input")
            )

            if (referrals.isEmpty()) {
                Text(s.referralEmptyList, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                referrals.take(15).forEach { entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${entry.invitedName.ifBlank { entry.invitedUid.take(6) }} ← ${entry.referrerCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${entry.status} (${entry.rewardApexTkn} TKN)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (entry.status) {
                                        "QUALIFIED" -> LaneTeal
                                        "FROZEN", "REVOKED" -> HeartRed
                                        else -> StadiumGold
                                    }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                if (entry.status != "QUALIFIED") {
                                    Button(
                                        onClick = { onManageReferral(entry, "APPROVE", reason.trim()) },
                                        enabled = reasonReady,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text(s.referralApproveBtn, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                }
                                OutlinedButton(
                                    onClick = { onManageReferral(entry, "FREEZE", reason.trim()) },
                                    enabled = reasonReady,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text(s.referralFreezeBtn, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                OutlinedButton(
                                    onClick = { onManageReferral(entry, "REVOKE", reason.trim()) },
                                    enabled = reasonReady,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text(s.referralRevokeBtn, style = MaterialTheme.typography.labelSmall, color = HeartRed, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}
