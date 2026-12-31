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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.AthleteProfile
import com.example.data.DhaivAnalysisResult
import com.example.data.PlanTier
import com.example.data.SystemConfig
import com.example.localization.EconomyStrings
import com.example.localization.ReelsAndDhaivStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch

@Composable
fun AdminJlGrantsTab(
    economyStrings: EconomyStrings,
    members: List<AthleteProfile>,
    systemConfig: SystemConfig,
    onAdjustJl: (targetUid: String, delta: Long, reason: String) -> Unit,
    onGrantPlan: (targetUid: String, tier: PlanTier, days: Int) -> Unit,
    onSaveSystemConfig: (SystemConfig) -> Unit,
    onSuspendUser: (targetUid: String, status: AccountStatus, durationHours: Long?, reason: String) -> Unit,
    onExportSeasonReport: () -> Unit,
    onExportMonthlyCsv: () -> Unit = {},
    onExportMonthlyPdf: () -> Unit = {},
    onAdjustApexTokens: (targetUid: String, action: String, amount: Long, reason: String) -> Unit = { _, _, _, _ -> },
    onSetApexFreeze: (targetUid: String, frozen: Boolean, reason: String) -> Unit = { _, _, _ -> },
    onSetApexDuration: (targetUid: String, durationDays: Int, reason: String) -> Unit = { _, _, _ -> },
    onManageJlnsPlus: (targetUid: String, action: String, durationDays: Long, reason: String) -> Unit = { _, _, _, _ -> },
    onSaveJlnsPlusPrices: (p7: Long, p30: Long, p90: Long) -> Unit = { _, _, _ -> },
    adminReferrals: List<com.example.data.ReferralEntry> = emptyList(),
    onSaveReferralConfig: (enabled: Boolean, rewardApex: Long, monthlyCap: Long) -> Unit = { _, _, _ -> },
    onManageReferral: (entry: com.example.data.ReferralEntry, action: String, reason: String) -> Unit = { _, _, _ -> }
) {
    var selectedMemberUid by remember(members) { mutableStateOf(members.firstOrNull()?.userId.orEmpty()) }
    var amountText by remember { mutableStateOf("250") }
    var reason by remember { mutableStateOf("") }
    var selectedTier by remember { mutableStateOf(PlanTier.PRO_JL) }
    var durationDaysText by remember { mutableStateOf("30") }
    var bannerText by remember(systemConfig.emergencyBannerText) { mutableStateOf(systemConfig.emergencyBannerText) }
    var suspendHours by remember { mutableStateOf(24L) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sync indicator
        item {
            Surface(
                color = LaneTeal.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, LaneTeal.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(18.dp))
                    Text(economyStrings.adminSyncBadge, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LaneTeal)
                }
            }
        }

        // Economy Freeze & Feature Flags
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, if (systemConfig.economyFrozen) HeartRed else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(economyStrings.adminFeatureFlagsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(economyStrings.adminFreezeSwitch, style = MaterialTheme.typography.bodyMedium, color = if (systemConfig.economyFrozen) HeartRed else MaterialTheme.colorScheme.onSurface)
                        Switch(
                            checked = systemConfig.economyFrozen,
                            onCheckedChange = { onSaveSystemConfig(systemConfig.copy(economyFrozen = it)) },
                            modifier = Modifier.testTag("admin_freeze_economy_switch")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(economyStrings.adminLootFlag, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = systemConfig.lootEnabled,
                            onCheckedChange = { onSaveSystemConfig(systemConfig.copy(lootEnabled = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(economyStrings.adminRareTokenFlag, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = systemConfig.rareTokenEnabled,
                            onCheckedChange = { onSaveSystemConfig(systemConfig.copy(rareTokenEnabled = it)) }
                        )
                    }
                }
            }
        }

        // 4 Independent Draws Toggles & Exclusive Scoped Ticket Granting (jlns-admin)
        item(key = "admin_four_draws_control") {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val drawsRepo = remember(ctx) { com.example.data.ScopedDrawsRepository(ctx) }
            val currentLang = com.example.localization.LocalAppStrings.current.language
            val sds = remember(currentLang) {
                com.example.localization.scopedDrawsStringsFor(currentLang)
            }
            AdminDrawsControlCard(
                members = members,
                systemConfig = systemConfig,
                onToggleDraw = { pool, enabled ->
                    val updated = when (pool) {
                        com.example.data.DrawPoolKind.JOUR -> systemConfig.copy(jourDrawEnabled = enabled)
                        com.example.data.DrawPoolKind.FRIDAY -> systemConfig.copy(fridayDrawEnabled = enabled)
                        com.example.data.DrawPoolKind.WIN_LOSS -> systemConfig.copy(winLossDrawEnabled = enabled)
                        com.example.data.DrawPoolKind.RARE_TOKEN -> systemConfig.copy(rareTokenEnabled = enabled)
                    }
                    onSaveSystemConfig(updated)
                    scope.launch { drawsRepo.adminToggleDraw(pool, enabled) }
                },
                onGrantTickets = { targetUid, section, pool, qty, grantReason ->
                    scope.launch {
                        drawsRepo.adminGrantScopedTickets(
                            targetUid = targetUid,
                            section = section,
                            pool = pool,
                            amount = qty,
                            adminReason = grantReason
                        ).onSuccess {
                            android.widget.Toast.makeText(ctx, sds.adminTicketGrantedToast, android.widget.Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            android.widget.Toast.makeText(ctx, err.localizedMessage ?: "Error", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }

        // Grant / Deduct JL & Free Plan Grant
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(economyStrings.adminGrantsTabTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(members.take(10), key = { it.userId.ifBlank { it.id } }) { m ->
                            val uid = m.userId.ifBlank { m.id }
                            FilterChip(
                                selected = selectedMemberUid == uid,
                                onClick = { selectedMemberUid = uid },
                                label = { Text(m.displayName.ifBlank { uid.take(6) }) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = amountText, onValueChange = { amountText = it.filter(Char::isDigit) }, label = { Text("JL") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = durationDaysText, onValueChange = { durationDaysText = it.filter(Char::isDigit) }, label = { Text("Days") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(economyStrings.adminGrantReasonHint) }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val amt = amountText.toLongOrNull() ?: 0L
                                if (selectedMemberUid.isNotBlank() && amt > 0L && reason.trim().length >= 3) {
                                    onAdjustJl(selectedMemberUid, amt, reason)
                                }
                            },
                            enabled = selectedMemberUid.isNotBlank() && reason.trim().length >= 3,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(economyStrings.adminGrantJlButton) }
                        OutlinedButton(
                            onClick = {
                                val amt = amountText.toLongOrNull() ?: 0L
                                if (selectedMemberUid.isNotBlank() && amt > 0L && reason.trim().length >= 3) {
                                    onAdjustJl(selectedMemberUid, -amt, reason)
                                }
                            },
                            enabled = selectedMemberUid.isNotBlank() && reason.trim().length >= 3,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(economyStrings.adminDeductJlButton) }
                    }

                    HorizontalDivider()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PlanTier.entries, key = { it.key }) { tier ->
                            FilterChip(selected = selectedTier == tier, onClick = { selectedTier = tier }, label = { Text(economyStrings.planName(tier)) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (selectedMemberUid.isNotBlank()) {
                                    onGrantPlan(selectedMemberUid, selectedTier, durationDaysText.toIntOrNull() ?: 30)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StadiumGold, contentColor = Color(0xFF1A1405)),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(economyStrings.adminGrantPlanButton, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { if (selectedMemberUid.isNotBlank()) onGrantPlan(selectedMemberUid, PlanTier.FREE, 0) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(economyStrings.adminRevokePlanButton) }
                    }

                    HorizontalDivider()
                    Text(economyStrings.suspensionDurationLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(24L to "24h", 72L to "3d", 168L to "7d", 720L to "30d")) { (h, label) ->
                            FilterChip(selected = suspendHours == h, onClick = { suspendHours = h }, label = { Text(label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { if (selectedMemberUid.isNotBlank()) onSuspendUser(selectedMemberUid, AccountStatus.SUSPENDED, suspendHours, reason.ifBlank { "Admin review" }) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Suspend", color = HeartRed) }
                        OutlinedButton(
                            onClick = { if (selectedMemberUid.isNotBlank()) onSuspendUser(selectedMemberUid, AccountStatus.ACTIVE, null, "Reactivated by jlns-admin") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(economyStrings.suspensionReactivate, color = LaneTeal) }
                    }
                }
            }
        }

        // Full Apex TKN Control (jlns-admin exclusive)
        item(key = "admin_apex_token_controls") {
            val appStrings = com.example.localization.LocalAppStrings.current
            val updStrings = remember(appStrings.language) { com.example.localization.updatePackageStringsFor(appStrings.language) }
            AdminApexTokenCard(
                strings = updStrings,
                members = members,
                onAdjustApexTokens = onAdjustApexTokens,
                onSetApexFreeze = onSetApexFreeze,
                onSetApexDuration = onSetApexDuration
            )
        }

        // Exclusive JLNS ++ Management & Pricing (jlns-admin only)
        item(key = "admin_jlns_plus_controls") {
            val appStrings = com.example.localization.LocalAppStrings.current
            val jpStrings = remember(appStrings.language) { com.example.localization.jlnsPlusStringsFor(appStrings.language) }
            AdminJlnsPlusCard(
                s = jpStrings,
                defaultTargetUid = selectedMemberUid,
                currentPrice7d = systemConfig.jlnsPlusPrice7d,
                currentPrice30d = systemConfig.jlnsPlusPrice30d,
                currentPrice90d = systemConfig.jlnsPlusPrice90d,
                onManageSubscription = onManageJlnsPlus,
                onSavePrices = onSaveJlnsPlusPrices
            )
        }

        // Exclusive Apex TKN Referral Program Controls (jlns-admin only)
        item(key = "admin_referral_controls") {
            val appStrings = com.example.localization.LocalAppStrings.current
            val svStrings = remember(appStrings.language) { com.example.localization.socialVaultStringsFor(appStrings.language) }
            AdminReferralCard(
                s = svStrings,
                programEnabled = systemConfig.referralProgramEnabled,
                currentReward = systemConfig.referralRewardApexTkn,
                currentMonthlyCap = systemConfig.referralMonthlyCap,
                referrals = adminReferrals,
                onSaveConfig = onSaveReferralConfig,
                onManageReferral = onManageReferral
            )
        }

        // Urgent Emergency Banner
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = HeartRed)
                        Text(economyStrings.adminBannerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = bannerText, onValueChange = { bannerText = it }, label = { Text(economyStrings.adminBannerHint) }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveSystemConfig(systemConfig.copy(emergencyBannerText = bannerText, emergencyBannerActive = bannerText.isNotBlank())) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(economyStrings.adminBannerPublish) }
                        OutlinedButton(
                            onClick = { onSaveSystemConfig(systemConfig.copy(emergencyBannerActive = false)) },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Off") }
                    }
                }
            }
        }

        // Monthly Backup / Export (jlns-admin only) + Release Checklist Guardrails
        item {
            val appStrings = com.example.localization.LocalAppStrings.current
            val finalStrings = remember(appStrings.language) { com.example.localization.finalPackageStringsFor(appStrings.language) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = finalStrings.backupSectionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StadiumGold
                        )
                        Text(
                            text = finalStrings.backupExportHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onExportMonthlyCsv,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_export_monthly_csv_btn")
                            ) {
                                Text(finalStrings.backupExportCsvBtn, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onExportMonthlyPdf,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_export_monthly_pdf_btn")
                            ) {
                                Text(finalStrings.backupExportPdfBtn, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onExportSeasonReport,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_export_season_btn")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(economyStrings.adminExportSeasonReport)
                        }
                    }
                }
                com.example.ui.components.ReleaseChecklistGuardrailsCard(strings = finalStrings)
            }
        }
    }
}

@Composable
fun AdminDhaivTab(
    strings: ReelsAndDhaivStrings,
    result: DhaivAnalysisResult?,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onTriageReports: () -> Unit,
    onCheckVerifications: () -> Unit,
    onDailyBrief: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = StadiumGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StadiumGoldBright)
                        Text(strings.dhaivTabTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(strings.dhaivSubtitle, style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                        Text(strings.dhaivRequiresFirebaseNotice, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright, fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                        Text(strings.dhaivNoAutoExecNote, style = MaterialTheme.typography.labelSmall, color = LaneTeal, fontWeight = FontWeight.Bold)
                    }
                    Text(strings.dhaivAuditLoggedNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onTriageReports,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dhaiv_triage_btn")
                ) {
                    Text(strings.dhaivTriageBtn)
                }
                OutlinedButton(
                    onClick = onCheckVerifications,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dhaiv_verify_btn")
                ) {
                    Text(strings.dhaivVerifyCheckBtn)
                }
                OutlinedButton(
                    onClick = onDailyBrief,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dhaiv_brief_btn")
                ) {
                    Text(strings.dhaivDailyBriefBtn)
                }
            }
        }

        if (isLoading) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                        Text(strings.dhaivLoadingText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = HeartRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, HeartRed.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = HeartRed, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${strings.dhaivErrorPrefix} $errorMessage",
                            style = MaterialTheme.typography.bodySmall,
                            color = HeartRed
                        )
                    }
                }
            }
        }

        if (result != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (result.modelUsed.isNotBlank()) {
                            Text(
                                text = "Firebase AI Logic • ${result.modelUsed}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LaneTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(result.summary, style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider()
                        Text("${strings.dhaivSuggestedDuration}: ${result.recommendedSuspension}", style = MaterialTheme.typography.labelLarge, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                        if (result.replyDraft.isNotBlank()) {
                            Text("${strings.dhaivReplyDraft}:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(result.replyDraft, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
