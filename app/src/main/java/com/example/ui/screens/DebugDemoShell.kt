package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountStatus
import com.example.data.AdminDemoData
import com.example.data.AthleteProfile
import com.example.data.AuditLogEntry
import com.example.data.CoachAnnouncement
import com.example.data.EconomyRepository
import com.example.data.JlsnRole
import com.example.data.PlanTier
import com.example.localization.AppLanguage
import com.example.localization.adminStringsFor
import com.example.localization.economyStringsFor
import com.example.localization.reelsAndDhaivStringsFor
import com.example.ui.components.JlsnWordmark
import com.example.ui.screens.admin.AdminConsoleScreen
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import com.example.viewmodel.EconomyViewModel
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Debug/Preview-only interactive shell bypassing Google Account Recovery in the emulator.
 *
 * SECURITY:
 *  - Only reachable when BuildConfig.DEBUG == true (completely hidden & disabled in Release).
 *  - Does NOT grant real server/Firestore privileges; production `jlns-admin` remains strictly
 *    bound to verified `daiaareziouk86@gmail.com` in both app logic and `/firestore.rules`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugDemoShell(
    initialRole: JlsnRole,
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onExitDemo: () -> Unit
) {
    val economyStrings = remember(selectedLanguage) { economyStringsFor(selectedLanguage) }
    val adminStrings = remember(selectedLanguage) { adminStringsFor(selectedLanguage) }
    val reelsStrings = remember(selectedLanguage) { reelsAndDhaivStringsFor(selectedLanguage) }

    var activeRole by remember(initialRole) { mutableStateOf(initialRole) }
    val demoActor = remember(activeRole) {
        AthleteProfile(
            id = "demo_${activeRole.key.lowercase()}",
            userId = "demo_${activeRole.key.lowercase()}",
            displayName = if (activeRole == JlsnRole.ADMIN) "jlns-admin (Demo)" else "JLSN ${activeRole.key} (Demo)",
            handle = "@jlsn_demo",
            specialty = "SPRINT",
            verifiedBadge = activeRole == JlsnRole.COACH || activeRole == JlsnRole.ADMIN
        )
    }

    var demoAdminState by remember { mutableStateOf(AdminDemoData.createInitialState(demoActor)) }
    var showAdminConsole by remember { mutableStateOf(false) }
    var showJlWallet by remember { mutableStateOf(false) }
    var displayModePaused by remember { mutableStateOf(false) }
    var soundConfirmEnabled by remember { mutableStateOf(false) }

    val isDemoAdmin = activeRole == JlsnRole.ADMIN

    val economyViewModel: EconomyViewModel = viewModel(
        key = "debug_demo_economy_${activeRole.key}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val databaseId = app.getString(com.example.R.string.firestore_database_id)
                // Demo session never subscribes to Firestore listeners (isDemoSession = true)
                EconomyViewModel(
                    repo = EconomyRepository(FirebaseFirestore.getInstance(databaseId)),
                    currentUserId = demoActor.userId,
                    isJlnsAdmin = isDemoAdmin,
                    isDemoSession = true
                )
            }
        }
    )

    val ecoBonus by economyViewModel.localBonusBalance.collectAsStateWithLifecycle()
    val ecoRareTokens by economyViewModel.localRareTokens.collectAsStateWithLifecycle()
    val ecoDrawTickets by economyViewModel.localDrawTickets.collectAsStateWithLifecycle()
    val ecoNowMs by economyViewModel.nowMs.collectAsStateWithLifecycle()
    val ecoConfig by economyViewModel.systemConfig.collectAsStateWithLifecycle()
    val ecoLocalClaims by economyViewModel.localClaimedTasks.collectAsStateWithLifecycle()
    val ecoLocalReceipts by economyViewModel.localReceipts.collectAsStateWithLifecycle()
    val ecoOwnedItems by economyViewModel.ownedCustomItems.collectAsStateWithLifecycle()
    val ecoLastDraw by economyViewModel.lastDrawResult.collectAsStateWithLifecycle()
    val ecoActiveTierOverride by economyViewModel.localActiveTierOverride.collectAsStateWithLifecycle()
    val ecoExpiresOverride by economyViewModel.localExpiresAtMsOverride.collectAsStateWithLifecycle()
    val ecoDhaivResult by economyViewModel.dhaivResult.collectAsStateWithLifecycle()
    val ecoDhaivLoading by economyViewModel.dhaivLoading.collectAsStateWithLifecycle()
    val ecoDhaivError by economyViewModel.dhaivError.collectAsStateWithLifecycle()
    val ecoToast by economyViewModel.toast.collectAsStateWithLifecycle()

    val effectivePlanTier = ecoActiveTierOverride ?: PlanTier.FREE
    val snackbarHostState = remember { SnackbarHostState() }

    val appendDemoAudit: (String, String, String) -> Unit = { actionType, targetLabel, details ->
        val entry = AuditLogEntry(
            id = "demo_log_${System.currentTimeMillis()}",
            actorUid = demoActor.userId,
            actorName = demoActor.displayName,
            actorRole = activeRole.key,
            actionType = actionType.take(50),
            targetLabel = targetLabel.take(120),
            details = details.take(280),
            createdAt = Timestamp.now()
        )
        demoAdminState = demoAdminState.copy(auditLogs = listOf(entry) + demoAdminState.auditLogs)
    }

    LaunchedEffect(ecoToast) {
        val msg = ecoToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            economyViewModel.clearToast()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                Surface(color = StadiumGold.copy(alpha = 0.2f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Science, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${economyStrings.demoModeBannerActive} • ${activeRole.key}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = StadiumGoldBright
                        )
                    }
                }
                TopAppBar(
                    title = { JlsnWordmark() },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    actions = {
                        Surface(
                            color = StadiumGold.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(999.dp),
                            onClick = { showJlWallet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 4.dp)
                                .testTag("demo_topbar_jl_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = economyStrings.walletTitle, tint = StadiumGoldBright, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("$ecoBonus", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = StadiumGoldBright)
                            }
                        }
                        if (isDemoAdmin) {
                            IconButton(
                                onClick = { showAdminConsole = true },
                                modifier = Modifier.testTag("demo_topbar_admin_btn")
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = adminStrings.adminConsoleTitle, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(
                            onClick = onExitDemo,
                            modifier = Modifier.testTag("demo_exit_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Exit Demo")
                        }
                    }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(economyStrings.demoModeTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                        Text(economyStrings.demoModeWarning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Stars, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                            Text("${economyStrings.currentPlanLabel}: ${economyStrings.planName(effectivePlanTier)} • $ecoBonus JL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { showJlWallet = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("demo_open_wallet_btn")
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(economyStrings.walletTitle)
                        }
                        if (isDemoAdmin) {
                            OutlinedButton(
                                onClick = { showAdminConsole = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("demo_open_admin_btn")
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("${adminStrings.adminConsoleTitle} + ${reelsStrings.dhaivTabTitle}")
                            }
                        }
                    }
                }
            }

            item {
                Text(adminStrings.tabAudit, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(demoAdminState.auditLogs.take(10), key = { it.id }) { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${log.actionType} • ${log.targetLabel}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = LaneTeal)
                        Text(log.details.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onExitDemo,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = HeartRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out / Back to Login", color = HeartRed)
                }
            }
        }
    }

    if (showJlWallet) {
        JlWalletScreen(
            economyStrings = economyStrings,
            language = selectedLanguage,
            balanceJl = ecoBonus,
            rareTokens = ecoRareTokens,
            drawTickets = ecoDrawTickets,
            currentTier = effectivePlanTier,
            currentRole = activeRole,
            expiresAtMs = ecoExpiresOverride,
            nowMs = ecoNowMs,
            claimedTaskKeys = ecoLocalClaims,
            receipts = ecoLocalReceipts,
            ownedItemIds = ecoOwnedItems,
            lastDrawResult = ecoLastDraw,
            systemConfig = ecoConfig,
            displayModePaused = displayModePaused,
            soundConfirmEnabled = soundConfirmEnabled,
            taskRewardProvider = { task -> economyViewModel.effectiveTaskReward(task, activeRole, effectivePlanTier) },
            planCostProvider = { tier -> economyViewModel.effectivePlanCost(tier, activeRole, effectivePlanTier) },
            planDiscountPctProvider = { tier -> economyViewModel.effectiveDiscountPct(tier, activeRole, effectivePlanTier) },
            onClaimTask = { task ->
                economyViewModel.claimDailyTask(
                    task = task,
                    role = activeRole,
                    successMsg = economyStrings.taskClaimedToast,
                    alreadyDoneMsg = economyStrings.taskAlreadyDoneToast,
                    frozenMsg = economyStrings.economyFrozenBanner
                )
            },
            onPurchasePlan = { tier ->
                economyViewModel.purchasePlanWithJl(
                    tier = tier,
                    actorName = demoActor.displayName,
                    role = activeRole,
                    successMsg = economyStrings.purchaseSuccessToast,
                    frozenMsg = economyStrings.economyFrozenBanner,
                    insufficientMsg = economyStrings.insufficientJlFormat.format(0L),
                    onAuditLog = appendDemoAudit
                )
            },
            onToggleDisplayModePaused = { displayModePaused = it },
            onToggleSoundConfirm = { soundConfirmEnabled = it },
            onBuyCustomItem = { id, cost ->
                economyViewModel.purchaseCustomItem(id, cost, economyStrings.ownedBadge, economyStrings.featureDisabledNotice)
            },
            onSpinDraw = {
                economyViewModel.spinLootDraw(economyStrings.featureDisabledNotice, economyStrings.drawNoTickets)
            },
            onDismiss = { showJlWallet = false }
        )
    }

    if (showAdminConsole && isDemoAdmin) {
        AdminConsoleScreen(
            adminStrings = adminStrings,
            hasLiveAccess = true,
            isDemoMode = true,
            currentUserRole = activeRole,
            members = demoAdminState.members,
            rolesMap = demoAdminState.roles,
            verificationRequests = demoAdminState.verificationRequests,
            joinRequests = demoAdminState.joinRequests,
            reports = demoAdminState.reports,
            auditLogs = demoAdminState.auditLogs,
            announcements = demoAdminState.announcements,
            isBusy = false,
            onToggleDemoMode = {},
            onAssignRole = { uid, name, role ->
                demoAdminState = demoAdminState.copy(roles = demoAdminState.roles + (uid to role))
                appendDemoAudit("ROLE_CHANGED", name, "Role -> ${role.key}")
            },
            onReviewVerification = { req, status, reason ->
                demoAdminState = demoAdminState.copy(
                    verificationRequests = demoAdminState.verificationRequests.map {
                        if (it.id == req.id) it.copy(status = status, reviewReason = reason) else it
                    }
                )
                appendDemoAudit("VERIFICATION_$status", req.displayName, reason.ifBlank { status })
            },
            onReviewJoin = { req, status, reason ->
                demoAdminState = demoAdminState.copy(
                    joinRequests = demoAdminState.joinRequests.map {
                        if (it.id == req.id) it.copy(status = status, reviewReason = reason) else it
                    }
                )
                appendDemoAudit("JOIN_$status", req.displayName, reason.ifBlank { status })
            },
            onHandleReport = { rep, action, note, _ ->
                demoAdminState = demoAdminState.copy(
                    reports = demoAdminState.reports.map {
                        if (it.id == rep.id) it.copy(status = action, moderatorNote = note) else it
                    }
                )
                appendDemoAudit("REPORT_$action", rep.targetAuthorName, note.ifBlank { rep.reason })
            },
            onUpdateMemberStatus = { uid, name, status, reason ->
                demoAdminState = demoAdminState.copy(
                    members = demoAdminState.members.map {
                        if (it.userId == uid || it.id == uid) it.copy(accountStatus = status.key) else it
                    }
                )
                appendDemoAudit("ACCOUNT_${status.key}", name, reason.ifBlank { status.key })
            },
            onExportCsv = { list -> appendDemoAudit("CSV_EXPORTED", "${list.size} members", "Demo CSV export") },
            onPublishBulletin = { title, body, priority, pinned ->
                val ann = CoachAnnouncement(
                    id = "ann_demo_${System.currentTimeMillis()}",
                    authorUid = demoActor.userId,
                    authorName = demoActor.displayName,
                    title = title,
                    body = body,
                    priority = priority,
                    pinned = pinned,
                    isOfficial = true,
                    createdAt = Timestamp.now()
                )
                demoAdminState = demoAdminState.copy(announcements = listOf(ann) + demoAdminState.announcements)
                appendDemoAudit("ANNOUNCEMENT_PUBLISHED", title, "Demo bulletin")
            },
            economyStrings = economyStrings,
            reelsStrings = reelsStrings,
            systemConfig = ecoConfig,
            dhaivResult = ecoDhaivResult,
            dhaivLoading = ecoDhaivLoading,
            dhaivError = ecoDhaivError,
            onAdjustJl = { uid, delta, reason ->
                economyViewModel.adminAdjustJl(uid, delta, reason, adminStrings.memberStatusUpdated)
                appendDemoAudit("JL_ADMIN_ADJUST", uid, "$reason (delta=$delta)")
            },
            onGrantPlan = { uid, tier, days ->
                economyViewModel.adminGrantPlan(uid, tier, days, adminStrings.memberStatusUpdated)
                appendDemoAudit("PLAN_ADMIN_GRANT", uid, "Plan ${tier.key} (${days}d)")
            },
            onSaveSystemConfig = { cfg ->
                economyViewModel.adminSaveSystemConfig(cfg, adminStrings.memberStatusUpdated)
                appendDemoAudit("SYSTEM_CONFIG_UPDATE", "jlsn", "frozen=${cfg.economyFrozen}")
            },
            onSuspendUser = { uid, status, hours, reason ->
                economyViewModel.adminSuspendMember(uid, status, hours, reason, adminStrings.memberStatusUpdated)
                appendDemoAudit("ACCOUNT_${status.key}", uid, "$reason (${hours ?: 0}h)")
            },
            onExportSeasonReport = { appendDemoAudit("SEASON_REPORT_EXPORT", "JLSN", "Demo report export") },
            onDhaivTriage = {
                economyViewModel.runDhaivTriage(demoAdminState.reports, selectedLanguage, appendDemoAudit)
            },
            onDhaivVerifyCheck = {
                economyViewModel.runDhaivVerifyCheck(demoAdminState.verificationRequests, selectedLanguage, appendDemoAudit)
            },
            onDhaivDailyBrief = {
                economyViewModel.runDhaivDailyBrief(
                    membersCount = demoAdminState.members.size,
                    openReports = demoAdminState.reports.count { it.status == "OPEN" },
                    pendingVerify = demoAdminState.verificationRequests.count { it.status == "PENDING" || it.status == "REVIEW" },
                    lang = selectedLanguage,
                    onAuditLog = appendDemoAudit
                )
            },
            onDismiss = { showAdminConsole = false }
        )
    }
}
