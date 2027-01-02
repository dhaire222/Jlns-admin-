package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.AthleteProfile
import com.example.data.AuditLogEntry
import com.example.data.CoachAnnouncement
import com.example.data.JlsnRole
import com.example.data.JoinRequest
import com.example.data.ModerationReport
import com.example.data.VerificationRequest
import com.example.localization.AdminStrings
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import com.example.data.DhaivAnalysisResult
import com.example.data.PlanTier
import com.example.data.SystemConfig
import com.example.localization.EconomyStrings
import com.example.localization.ReelsAndDhaivStrings
import com.example.ui.components.JlsnAppLogo
import com.example.BuildConfig
import com.example.data.VipAdminAction
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold

@Composable
fun AdminConsoleScreen(
    adminStrings: AdminStrings,
    hasLiveAccess: Boolean,
    isDemoMode: Boolean,
    currentUserRole: JlsnRole,
    members: List<AthleteProfile>,
    rolesMap: Map<String, JlsnRole>,
    verificationRequests: List<VerificationRequest>,
    joinRequests: List<JoinRequest>,
    reports: List<ModerationReport>,
    auditLogs: List<AuditLogEntry>,
    announcements: List<CoachAnnouncement>,
    isBusy: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    onAssignRole: (targetUid: String, targetName: String, newRole: JlsnRole) -> Unit,
    onReviewVerification: (VerificationRequest, status: String, reason: String) -> Unit,
    onReviewJoin: (JoinRequest, status: String, reason: String) -> Unit,
    onHandleReport: (ModerationReport, action: String, note: String, warnings: Long) -> Unit,
    onUpdateMemberStatus: (targetUid: String, targetName: String, status: AccountStatus, reason: String) -> Unit,
    onExportCsv: (List<AthleteProfile>) -> Unit,
    onPublishBulletin: (title: String, body: String, priority: String, pinned: Boolean) -> Unit,
    economyStrings: EconomyStrings,
    reelsStrings: ReelsAndDhaivStrings,
    systemConfig: SystemConfig = SystemConfig(),
    dhaivResult: DhaivAnalysisResult? = null,
    dhaivLoading: Boolean = false,
    dhaivError: String? = null,
    onAdjustJl: (targetUid: String, delta: Long, reason: String) -> Unit = { _, _, _ -> },
    onGrantPlan: (targetUid: String, tier: PlanTier, days: Int) -> Unit = { _, _, _ -> },
    onSaveSystemConfig: (SystemConfig) -> Unit = {},
    onSuspendUser: (targetUid: String, status: AccountStatus, durationHours: Long?, reason: String) -> Unit = { _, _, _, _ -> },
    onExportSeasonReport: () -> Unit = {},
    onExportMonthlyCsv: () -> Unit = {},
    onExportMonthlyPdf: () -> Unit = {},
    onDhaivTriage: () -> Unit = {},
    onDhaivVerifyCheck: () -> Unit = {},
    onDhaivDailyBrief: () -> Unit = {},
    onAdjustApexTokens: (targetUid: String, action: String, amount: Long, reason: String) -> Unit = { _, _, _, _ -> },
    onSetApexFreeze: (targetUid: String, frozen: Boolean, reason: String) -> Unit = { _, _, _ -> },
    onSetApexDuration: (targetUid: String, durationDays: Int, reason: String) -> Unit = { _, _, _ -> },
    onManageJlnsPlus: (targetUid: String, action: String, durationDays: Long, reason: String) -> Unit = { _, _, _, _ -> },
    onSaveJlnsPlusPrices: (p7: Long, p30: Long, p90: Long) -> Unit = { _, _, _ -> },
    adminReferrals: List<com.example.data.ReferralEntry> = emptyList(),
    onSaveReferralConfig: (enabled: Boolean, rewardApex: Long, monthlyCap: Long) -> Unit = { _, _, _ -> },
    onManageReferral: (entry: com.example.data.ReferralEntry, action: String, reason: String) -> Unit = { _, _, _ -> },
    onSaveRoleWithReason: ((targetUid: String, targetName: String, newRole: JlsnRole, reason: String) -> Unit)? = null,
    onManageVip: ((targetUid: String, targetName: String, action: VipAdminAction, durationDays: Int, reason: String) -> Unit)? = null,
    marketNewsStrings: com.example.localization.MarketNewsStrings? = null,
    adminMarketListings: List<com.example.data.MarketListing> = emptyList(),
    adminTeamNews: List<com.example.data.TeamNewsItem> = emptyList(),
    adminTeamResults: List<com.example.data.TeamResultItem> = emptyList(),
    onAdminReviewListing: (com.example.data.MarketListing, Boolean, String) -> Unit = { _, _, _ -> },
    onAdminReviewNews: (com.example.data.TeamNewsItem, String?, Boolean?, String) -> Unit = { _, _, _, _ -> },
    onAdminReviewResult: (com.example.data.TeamResultItem, String, String) -> Unit = { _, _, _ -> },
    initialTab: Int = 0,
    displayModePaused: Boolean = false,
    liveGamesEnabled: Boolean = true,
    onToggleLiveGames: (Boolean) -> Unit = {},
    onOpenBadgeStudio: () -> Unit = {},
    onOpenTeamBadgeControl: () -> Unit = {},
    onOpenThemesManager: () -> Unit = {},
    onOpenDrawsOverview: () -> Unit = {},
    onOpenTeamsCenter: () -> Unit = {},
    marketReviewProcessingIds: Set<String> = emptySet(),
    marketReviewError: String? = null,
    onClearMarketReviewError: () -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    val pendingVerifyCount = verificationRequests.count { it.status.equals("PENDING", true) || it.status.equals("REVIEW", true) }
    val pendingJoinCount = joinRequests.count { it.status.equals("PENDING", true) || it.status.equals("REVIEW", true) }
    val openReportsCount = reports.count { it.status == "OPEN" }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Deep OLED Geometric Header strictly for jlns-admin
            com.example.ui.components.OledGeometricHeaderSurface(
                displayModePaused = displayModePaused
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("admin_console_back")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Spacer(Modifier.width(4.dp))
                JlsnAppLogo(
                    size = 28.dp,
                    cornerRadius = 8.dp,
                    contentDescription = "JLSN Track"
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = adminStrings.adminConsoleTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isDemoMode) adminStrings.roleAdmin else adminStrings.roleLabel(currentUserRole),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (BuildConfig.DEBUG) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Science,
                            contentDescription = adminStrings.demoModeToggleTitle,
                            tint = if (isDemoMode) StadiumGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = isDemoMode,
                            onCheckedChange = onToggleDemoMode,
                            modifier = Modifier.testTag("admin_header_demo_switch")
                        )
                    }
                }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (!hasLiveAccess && !(BuildConfig.DEBUG && isDemoMode)) {
                AdminAccessRestrictedView(
                    adminStrings = adminStrings,
                    showDemoButton = BuildConfig.DEBUG,
                    onEnablePreview = { onToggleDemoMode(true) }
                )
            } else {
                // Demo preview banner (DEBUG builds only)
                if (BuildConfig.DEBUG && isDemoMode) {
                    Surface(
                        color = StadiumGold.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Science, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = adminStrings.demoModeBanner,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StadiumGold
                            )
                        }
                    }
                }

                // Compact KPI Summary Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabMembers,
                            value = members.size.toString(),
                            accent = MaterialTheme.colorScheme.primary
                        )
                    }
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabVerification,
                            value = (pendingVerifyCount + pendingJoinCount).toString(),
                            accent = StadiumGold
                        )
                    }
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabModeration,
                            value = openReportsCount.toString(),
                            accent = if (openReportsCount > 0) HeartRed else LaneTeal
                        )
                    }
                    item {
                        AdminKpiChip(
                            label = adminStrings.tabAudit,
                            value = auditLogs.size.toString(),
                            accent = LaneTeal
                        )
                    }
                }

                // Exclusive jlns-admin quick actions: Badge Studio, Themes Manager, Live Games kill-switch, Draws
                if (hasLiveAccess) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            androidx.compose.material3.OutlinedButton(
                                onClick = onOpenBadgeStudio,
                                modifier = Modifier.height(48.dp).testTag("admin_open_badge_studio_btn")
                            ) { Text("Badges Studio", maxLines = 1) }
                        }
                        item {
                            androidx.compose.material3.OutlinedButton(
                                onClick = onOpenTeamBadgeControl,
                                modifier = Modifier.height(48.dp).testTag("admin_open_team_badges_btn")
                            ) { Text("Team Badges", maxLines = 1) }
                        }
                        item {
                            androidx.compose.material3.OutlinedButton(
                                onClick = onOpenThemesManager,
                                modifier = Modifier.height(48.dp).testTag("admin_open_themes_btn")
                            ) { Text("Themes", maxLines = 1) }
                        }
                        item {
                            androidx.compose.material3.OutlinedButton(
                                onClick = onOpenTeamsCenter,
                                modifier = Modifier.height(48.dp).testTag("admin_open_teams_center_btn")
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp), tint = StadiumGold)
                                Spacer(Modifier.width(6.dp))
                                Text("Teams", maxLines = 1)
                            }
                        }
                        item {
                            androidx.compose.material3.OutlinedButton(
                                onClick = onOpenDrawsOverview,
                                modifier = Modifier.height(48.dp).testTag("admin_open_draws_btn")
                            ) { Text("4 Draws", maxLines = 1) }
                        }
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Games", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Switch(
                                        checked = liveGamesEnabled,
                                        onCheckedChange = onToggleLiveGames,
                                        modifier = Modifier.testTag("admin_console_games_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                val pendingMnCount = adminMarketListings.count { it.status == "pending_approval" } +
                    adminTeamNews.count { it.status == "pending_review" } +
                    adminTeamResults.count { it.status == "pending_review" }
                val tabs = buildList {
                    add(Triple(economyStrings.adminGrantsTabTitle, Icons.Filled.AccountBalanceWallet, 0))
                    add(Triple(reelsStrings.dhaivTabTitle, Icons.Filled.AutoAwesome, 0))
                    add(Triple(adminStrings.tabRoles, Icons.Filled.AdminPanelSettings, 0))
                    add(Triple(adminStrings.tabVerification, Icons.Filled.VerifiedUser, pendingVerifyCount + pendingJoinCount))
                    add(Triple(adminStrings.tabModeration, Icons.Filled.Flag, openReportsCount))
                    add(Triple(adminStrings.tabMembers, Icons.Filled.Groups, 0))
                    add(Triple(adminStrings.tabAudit, Icons.Filled.History, 0))
                    add(Triple(adminStrings.tabBulletins, Icons.Filled.Campaign, 0))
                    if (marketNewsStrings != null) {
                        add(Triple(marketNewsStrings.adminReviewTabTitle, Icons.Filled.VerifiedUser, pendingMnCount))
                    }
                }

                ScrollableTabRow(
                    selectedTabIndex = activeTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    edgePadding = 8.dp
                ) {
                    tabs.forEachIndexed { idx, (label, icon, badge) ->
                        Tab(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
                            text = {
                                Text(
                                    text = if (badge > 0) "$label ($badge)" else label,
                                    maxLines = 1,
                                    fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("admin_tab_$idx")
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 700.dp)
                    ) {
                        when (activeTab) {
                            0 -> AdminJlGrantsTab(
                                economyStrings = economyStrings,
                                members = members,
                                systemConfig = systemConfig,
                                onAdjustJl = onAdjustJl,
                                onGrantPlan = onGrantPlan,
                                onSaveSystemConfig = onSaveSystemConfig,
                                onSuspendUser = onSuspendUser,
                                onExportSeasonReport = onExportSeasonReport,
                                onExportMonthlyCsv = onExportMonthlyCsv,
                                onExportMonthlyPdf = onExportMonthlyPdf,
                                onAdjustApexTokens = onAdjustApexTokens,
                                onSetApexFreeze = onSetApexFreeze,
                                onSetApexDuration = onSetApexDuration,
                                onManageJlnsPlus = onManageJlnsPlus,
                                onSaveJlnsPlusPrices = onSaveJlnsPlusPrices,
                                adminReferrals = adminReferrals,
                                onSaveReferralConfig = onSaveReferralConfig,
                                onManageReferral = onManageReferral
                            )
                            1 -> AdminDhaivTab(
                                strings = reelsStrings,
                                result = dhaivResult,
                                isLoading = dhaivLoading,
                                errorMessage = dhaivError,
                                onTriageReports = onDhaivTriage,
                                onCheckVerifications = onDhaivVerifyCheck,
                                onDailyBrief = onDhaivDailyBrief
                            )
                            2 -> AdminRolesTab(
                                adminStrings = adminStrings,
                                members = members,
                                rolesMap = rolesMap,
                                isBusy = isBusy,
                                onAssignRole = onAssignRole,
                                onSaveRoleWithReason = onSaveRoleWithReason,
                                onManageVip = onManageVip,
                                isVerifiedSuperAdmin = hasLiveAccess || (BuildConfig.DEBUG && isDemoMode)
                            )
                            3 -> AdminVerificationTab(
                                adminStrings = adminStrings,
                                verificationRequests = verificationRequests,
                                joinRequests = joinRequests,
                                isBusy = isBusy,
                                onReviewVerification = onReviewVerification,
                                onReviewJoin = onReviewJoin
                            )
                            4 -> AdminModerationTab(
                                adminStrings = adminStrings,
                                reports = reports,
                                members = members,
                                isBusy = isBusy,
                                onHandleReport = onHandleReport
                            )
                            5 -> AdminMembersTab(
                                adminStrings = adminStrings,
                                members = members,
                                rolesMap = rolesMap,
                                isBusy = isBusy,
                                onUpdateStatus = onUpdateMemberStatus,
                                onExportCsv = onExportCsv
                            )
                            6 -> AdminAuditLogTab(
                                adminStrings = adminStrings,
                                logs = auditLogs
                            )
                            7 -> AdminBulletinsTab(
                                adminStrings = adminStrings,
                                announcements = announcements,
                                isBusy = isBusy,
                                onPublishBulletin = onPublishBulletin
                            )
                            else -> if (marketNewsStrings != null) {
                                AdminMarketNewsTab(
                                    s = marketNewsStrings,
                                    marketListings = adminMarketListings,
                                    newsItems = adminTeamNews,
                                    resultItems = adminTeamResults,
                                    isJlnsAdmin = hasLiveAccess,
                                    processingIds = marketReviewProcessingIds,
                                    inlineError = marketReviewError,
                                    onReviewListing = onAdminReviewListing,
                                    onReviewNews = onAdminReviewNews,
                                    onReviewResult = onAdminReviewResult,
                                    onClearError = onClearMarketReviewError
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiChip(label: String, value: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AdminAccessRestrictedView(
    adminStrings: AdminStrings,
    showDemoButton: Boolean,
    onEnablePreview: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = adminStrings.accessRestrictedTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = adminStrings.accessRestrictedBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (showDemoButton) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onEnablePreview,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StadiumGold,
                    contentColor = Color(0xFF1A1405)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("admin_enable_demo_btn")
            ) {
                Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(adminStrings.enablePreviewButton, fontWeight = FontWeight.Bold)
            }
        }
    }
}
