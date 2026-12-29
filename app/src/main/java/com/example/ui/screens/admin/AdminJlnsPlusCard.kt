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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.localization.JlnsPlusStrings

private val AdminGold = Color(0xFFF5B841)
private val AdminEmber = Color(0xFFFF6A1A)

/**
 * Exclusive `jlns-admin` (`daiaareziouk86@gmail.com`) control panel for JLNS ++:
 * - Grant/Extend, Freeze, Unfreeze, or Revoke `jlnsPlusExpiresAt` with mandatory reason (>=3 chars).
 * - Edit prices for the 7d, 30d, and 90d JLNS ++ plans in `system_config/jlsn`.
 */
@Composable
fun AdminJlnsPlusCard(
    s: JlnsPlusStrings,
    defaultTargetUid: String,
    currentPrice7d: Long,
    currentPrice30d: Long,
    currentPrice90d: Long,
    onManageSubscription: (targetUid: String, action: String, durationDays: Long, reason: String) -> Unit,
    onSavePrices: (p7: Long, p30: Long, p90: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetUid by remember(defaultTargetUid) { mutableStateOf(defaultTargetUid) }
    var daysText by remember { mutableStateOf("30") }
    var reason by remember { mutableStateOf("") }
    var price7Text by remember(currentPrice7d) { mutableStateOf(currentPrice7d.toString()) }
    var price30Text by remember(currentPrice30d) { mutableStateOf(currentPrice30d.toString()) }
    var price90Text by remember(currentPrice90d) { mutableStateOf(currentPrice90d.toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF13151B),
        border = BorderStroke(1.dp, AdminGold.copy(alpha = 0.65f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = s.adminTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = AdminGold
            )
            Text(
                text = s.adminSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = targetUid,
                onValueChange = { targetUid = it; errorMsg = null },
                label = { Text(s.adminTargetUidHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_jlns_plus_uid_input")
            )

            OutlinedTextField(
                value = daysText,
                onValueChange = { daysText = it.filter(Char::isDigit).take(4); errorMsg = null },
                label = { Text(s.adminDaysLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_jlns_plus_days_input")
            )

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it; errorMsg = null },
                label = { Text(s.adminReasonHint) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("admin_jlns_plus_reason_input")
            )

            errorMsg?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        when {
                            reason.trim().length < 3 -> errorMsg = s.adminReasonRequiredErr
                            targetUid.isBlank() || (daysText.toLongOrNull() ?: 0L) <= 0L -> errorMsg = s.adminInvalidInputErr
                            else -> pendingAction = "GRANT_EXTEND"
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_jlns_plus_grant_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmber)
                ) {
                    Text(s.adminGrantExtendBtn, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        if (reason.trim().length < 3) errorMsg = s.adminReasonRequiredErr
                        else if (targetUid.isBlank()) errorMsg = s.adminInvalidInputErr
                        else pendingAction = "FREEZE"
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_jlns_plus_freeze_btn")
                ) {
                    Text(s.adminFreezeBtn, maxLines = 1)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (reason.trim().length < 3) errorMsg = s.adminReasonRequiredErr
                        else if (targetUid.isBlank()) errorMsg = s.adminInvalidInputErr
                        else pendingAction = "UNFREEZE"
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_jlns_plus_unfreeze_btn")
                ) {
                    Text(s.adminUnfreezeBtn, maxLines = 1)
                }
                Button(
                    onClick = {
                        if (reason.trim().length < 3) errorMsg = s.adminReasonRequiredErr
                        else if (targetUid.isBlank()) errorMsg = s.adminInvalidInputErr
                        else pendingAction = "REVOKE"
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_jlns_plus_revoke_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(s.adminRevokeBtn, maxLines = 1)
                }
            }

            // Plan Pricing Editor (Admin Only)
            Text(
                text = s.adminPricesTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = AdminGold,
                modifier = Modifier.padding(top = 6.dp)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = price7Text,
                    onValueChange = { price7Text = it.filter(Char::isDigit).take(6) },
                    label = { Text("7d") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = price30Text,
                    onValueChange = { price30Text = it.filter(Char::isDigit).take(6) },
                    label = { Text("30d") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = price90Text,
                    onValueChange = { price90Text = it.filter(Char::isDigit).take(6) },
                    label = { Text("90d") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    val p7 = price7Text.toLongOrNull() ?: 0L
                    val p30 = price30Text.toLongOrNull() ?: 0L
                    val p90 = price90Text.toLongOrNull() ?: 0L
                    if (p7 <= 0L || p30 <= 0L || p90 <= 0L) {
                        errorMsg = s.adminInvalidInputErr
                    } else {
                        errorMsg = null
                        onSavePrices(p7, p30, p90)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_jlns_plus_save_prices_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = AdminGold, contentColor = Color.Black)
            ) {
                Text(s.adminSavePricesBtn, fontWeight = FontWeight.Bold)
            }

            Text(
                text = s.adminServerNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(s.adminConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text("${s.adminConfirmBody}\nAction: $action\nUID: $targetUid") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingAction = null
                        onManageSubscription(
                            targetUid.trim(),
                            action,
                            daysText.toLongOrNull()?.coerceIn(1L, 3650L) ?: 30L,
                            reason.trim()
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmber)
                ) {
                    Text(s.confirmBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) {
                    Text(s.cancelBtn)
                }
            }
        )
    }
}
