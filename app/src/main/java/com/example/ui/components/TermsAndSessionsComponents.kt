package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.AthleteProfile
import com.example.data.DailyAttendance
import com.example.data.ModerationReport
import com.example.data.PlanTier
import com.example.data.SystemConfig
import com.example.localization.FinalPackageStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TermsAndFairPlayDialog(
    strings: FinalPackageStrings,
    requireExplicitAccept: Boolean,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    language: com.example.localization.AppLanguage? = null
) {
    val currentDir = androidx.compose.ui.platform.LocalLayoutDirection.current
    val resolvedDir = when (language) {
        com.example.localization.AppLanguage.AR -> androidx.compose.ui.unit.LayoutDirection.Rtl
        com.example.localization.AppLanguage.FR,
        com.example.localization.AppLanguage.EN -> androidx.compose.ui.unit.LayoutDirection.Ltr
        null -> currentDir
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides resolvedDir
    ) {
        AlertDialog(
            onDismissRequest = { if (!requireExplicitAccept) onDismiss() },
            containerColor = Color(0xFF181B22),
            icon = {
                Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = null,
                    tint = Color(0xFFFF6B2C)
                )
            },
            title = {
                Text(
                    text = strings.termsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.termsIntro,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )

                    Text(
                        text = strings.termsSectionUsageTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF6B2C)
                    )
                    listOf(
                        strings.termsBulletAccount,
                        strings.termsBulletJl,
                        strings.termsBulletPlans,
                        strings.termsBulletFairPlay
                    ).forEach { bullet ->
                        Surface(
                            color = Color(0xFF0F1115),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF262A34), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = strings.termsSectionPrivacyTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = LaneTeal
                    )
                    listOf(
                        strings.termsBulletDataCollected,
                        strings.termsBulletPrivacy,
                        strings.termsBulletUserRights
                    ).forEach { bullet ->
                        Surface(
                            color = Color(0xFF0F1115),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, LaneTeal.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF6B2C),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("terms_accept_button")
                ) {
                    Text(strings.termsAcceptBtn, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = if (!requireExplicitAccept) {
                {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("terms_close_button")
                    ) {
                        Text(strings.termsCloseBtn, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            } else null
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickReportDialog(
    strings: FinalPackageStrings,
    sendLabel: String,
    cancelLabel: String,
    onSubmit: (combinedReason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val reasons = remember(strings) {
        listOf(
            strings.reportReasonHarassment,
            strings.reportReasonSpam,
            strings.reportReasonFake,
            strings.reportReasonInappropriate,
            strings.reportReasonOther
        )
    }
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var optionalNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Flag,
                contentDescription = null,
                tint = StadiumGold
            )
        },
        title = {
            Text(
                text = strings.reportQuickTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reasons.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = optionalNote,
                    onValueChange = { if (it.length <= 160) optionalNote = it },
                    label = { Text(strings.reportOptionalNoteHint) },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_report_note_input")
                )
                Text(
                    text = strings.reportRoutingNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val combined = if (optionalNote.isBlank()) {
                        selectedReason
                    } else {
                        "$selectedReason — ${optionalNote.trim()}"
                    }.take(220)
                    onSubmit(combined)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = HeartRed,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("quick_report_submit_btn")
            ) {
                Text(sendLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(cancelLabel)
            }
        }
    )
}

/**
 * Active Sessions card inside Account Settings.
 * Server-side note: full cross-device refresh-token revocation calls Cloud Function
 * `admin.auth().revokeRefreshTokens(uid)` + logs `SESSIONS_REVOKED` to `audit_logs`.
 */
@Composable
fun ActiveSessionsCard(
    strings: FinalPackageStrings,
    deviceSessionId: String,
    revokedAtMsText: String,
    onSignOutAllDevices: () -> Unit,
    registeredSessions: List<com.example.data.RegisteredDeviceSession> = emptyList(),
    chatStrings: com.example.localization.ChatAndSessionStrings? = null,
    onRevokeOtherSessions: (() -> Unit)? = null
) {
    var confirmRevoke by remember { mutableStateOf(false) }
    var confirmRevokeOthers by remember { mutableStateOf(false) }
    val deviceLabel = remember {
        "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim()
    }
    val effectiveSessions = remember(registeredSessions, deviceSessionId, deviceLabel) {
        if (registeredSessions.isNotEmpty()) {
            registeredSessions
        } else {
            listOf(
                com.example.data.RegisteredDeviceSession(
                    sessionId = deviceSessionId,
                    deviceName = deviceLabel,
                    lastActiveMs = System.currentTimeMillis(),
                    isCurrent = true
                )
            )
        }
    }
    val otherCount = remember(effectiveSessions) { effectiveSessions.count { !it.isCurrent } }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Devices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.sessionsTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                chatStrings?.let { cs ->
                    Text(
                        text = cs.sessionsCountLabel(effectiveSessions.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            effectiveSessions.forEach { session ->
                val isCurrent = session.isCurrent || session.sessionId == deviceSessionId
                val lastSeenStr = remember(session.lastActiveMs) {
                    if (session.lastActiveMs > 0L) {
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(session.lastActiveMs))
                    } else ""
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isCurrent) LaneTeal.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isCurrent) "${strings.sessionsCurrentDevice}: ${session.deviceName}" else session.deviceName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    append("ID: ${session.sessionId}")
                                    if (lastSeenStr.isNotBlank()) append(" • $lastSeenStr")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isCurrent) {
                            Surface(
                                color = LaneTeal.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = strings.sessionsActiveNow,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LaneTeal,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        } else if (chatStrings != null) {
                            Text(
                                text = chatStrings.sessionsOtherDeviceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (revokedAtMsText.isNotBlank()) {
                val formatted = remember(revokedAtMsText) {
                    revokedAtMsText.toLongOrNull()?.let { ms ->
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))
                    }.orEmpty()
                }
                if (formatted.isNotBlank()) {
                    Text(
                        text = "Last revoke: $formatted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (onRevokeOtherSessions != null && chatStrings != null) {
                OutlinedButton(
                    onClick = { confirmRevokeOthers = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_other_devices_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (otherCount > 0) "${chatStrings.sessionsRevokeOthersBtn} ($otherCount)" else chatStrings.sessionsRevokeOthersBtn,
                        maxLines = 1
                    )
                }
            }

            OutlinedButton(
                onClick = { confirmRevoke = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HeartRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_all_devices_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(strings.sessionsSignOutAllBtn, maxLines = 1)
            }
        }
    }

    if (confirmRevokeOthers && chatStrings != null && onRevokeOtherSessions != null) {
        AlertDialog(
            onDismissRequest = { confirmRevokeOthers = false },
            title = { Text(chatStrings.sessionsRevokeOthersConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text(chatStrings.sessionsRevokeOthersConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRevokeOthers = false
                        onRevokeOtherSessions()
                    },
                    modifier = Modifier.testTag("confirm_revoke_other_devices_btn")
                ) {
                    Text(chatStrings.sessionsRevokeOthersBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevokeOthers = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmRevoke) {
        AlertDialog(
            onDismissRequest = { confirmRevoke = false },
            title = { Text(strings.sessionsSignOutAllConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text(strings.sessionsSignOutAllConfirmBody, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRevoke = false
                        onSignOutAllDevices()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HeartRed, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_revoke_sessions_btn")
                ) {
                    Text(strings.sessionsSignOutAllBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevoke = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Release Readiness / Guardrails summary shown strictly inside jlns-admin.
 */
@Composable
fun ReleaseChecklistGuardrailsCard(
    strings: FinalPackageStrings
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LaneTeal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .testTag("release_checklist_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(18.dp))
                Text(
                    text = strings.releaseChecklistTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            listOf(
                strings.checkDemoDisabledRelease,
                strings.checkClientNoBalanceEdit,
                strings.checkAdminStrictEmail
            ).forEach { line ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = LaneTeal,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = line,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val modeLabel = if (BuildConfig.DEBUG) "DEBUG (Demo Mode enabled)" else "RELEASE (Demo Mode disabled)"
            Text(
                text = "${strings.checkCurrentBuildMode}: $modeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = StadiumGold,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Generates a monthly summary CSV (attendance, JL config/operations, active plans, streak notes).
 * Sensitive PII (emails, phones, session IDs, ID photos) is intentionally excluded.
 */
fun buildMonthlyBackupCsv(
    members: List<AthleteProfile>,
    attendance: DailyAttendance?,
    reports: List<ModerationReport>,
    systemConfig: SystemConfig,
    currentPlanTier: PlanTier
): String {
    val dateStamp = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    val present = attendance?.records?.values?.count { it == "PRESENT" } ?: 0
    val absent = attendance?.records?.values?.count { it == "ABSENT" } ?: 0
    val late = attendance?.records?.values?.count { it == "LATE" } ?: 0
    val openReports = reports.count { it.status == "OPEN" }
    val streakNote = "admin-reviewed streak policy"

    return buildString {
        appendLine("section,key,value,notes")
        appendLine("SUMMARY,month,$dateStamp,JLSN Track Monthly Export")
        appendLine("SUMMARY,members_total,${members.size},No PII exported")
        appendLine("ATTENDANCE,present,$present,latest date=${attendance?.dateKey ?: "N/A"}")
        appendLine("ATTENDANCE,absent,$absent,")
        appendLine("ATTENDANCE,late,$late,")
        appendLine("JL_ECONOMY,frozen,${systemConfig.economyFrozen},internal-only currency")
        appendLine("JL_ECONOMY,moderator_discount_pct,${systemConfig.moderatorDiscountPct},lootEnabled=${systemConfig.lootEnabled} rareTokenEnabled=${systemConfig.rareTokenEnabled}")
        appendLine("PLANS,active_admin_tier,${currentPlanTier.name},")
        appendLine("STREAK,recovery_window,$streakNote,manual review required")
        appendLine("MODERATION,open_reports,$openReports,")
        appendLine("MEMBER_STATS,display_name,specialty,warnings")
        members.take(100).forEach { m ->
            val safeName = m.displayName.replace(",", " ").take(40)
            val safeSpec = m.specialty.replace(",", " ").take(24)
            appendLine("MEMBER,$safeName,$safeSpec,${m.warningsCount}")
        }
    }
}

/**
 * Exports a lightweight monthly summary PDF to app cache and opens the system share sheet via FileProvider.
 */
fun exportMonthlySummaryPdf(
    context: Context,
    title: String,
    members: List<AthleteProfile>,
    attendance: DailyAttendance?,
    reports: List<ModerationReport>,
    systemConfig: SystemConfig,
    currentPlanTier: PlanTier
): Result<Unit> = runCatching {
    val pdf = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = pdf.startPage(pageInfo)
    val canvas = page.canvas

    val titlePaint = Paint().apply {
        color = AndroidColor.rgb(245, 158, 11)
        textSize = 20f
        isFakeBoldText = true
    }
    val bodyPaint = Paint().apply {
        color = AndroidColor.rgb(30, 35, 45)
        textSize = 12f
    }

    val dateStamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    val present = attendance?.records?.values?.count { it == "PRESENT" } ?: 0
    val absent = attendance?.records?.values?.count { it == "ABSENT" } ?: 0
    val late = attendance?.records?.values?.count { it == "LATE" } ?: 0

    var y = 60f
    canvas.drawText("JLSN Track — Monthly Backup Summary", 40f, y, titlePaint)
    y += 26f
    val lines = listOf(
        "Generated: $dateStamp (jlns-admin export • no PII included)",
        "Active Members: ${members.size}",
        "Attendance (${attendance?.dateKey ?: "latest"}): Present=$present | Absent=$absent | Late=$late",
        "JL Internal Economy Frozen: ${systemConfig.economyFrozen} | Mod Discount: ${systemConfig.moderatorDiscountPct}%",
        "Active Plan Reference: ${currentPlanTier.name} | Loot=${systemConfig.lootEnabled} | RareToken=${systemConfig.rareTokenEnabled}",
        "Streak Recovery Requests: Admin-reviewed policy (no automatic edits)",
        "Open Moderation Reports: ${reports.count { it.status == "OPEN" }}"
    )
    lines.forEach { line ->
        canvas.drawText(line, 40f, y, bodyPaint)
        y += 22f
    }
    y += 14f
    canvas.drawText("Team Roster Snapshot (names & specialty only):", 40f, y, titlePaint.apply { textSize = 14f })
    y += 22f
    members.take(24).forEach { m ->
        canvas.drawText("- ${m.displayName.take(36)} | ${m.specialty} | warnings=${m.warningsCount}", 44f, y, bodyPaint)
        y += 16f
        if (y > 800f) return@forEach
    }

    pdf.finishPage(page)
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, "jlsn_monthly_summary.pdf")
    FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
    pdf.close()

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "JLSN Track Monthly Summary")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, title))
}
