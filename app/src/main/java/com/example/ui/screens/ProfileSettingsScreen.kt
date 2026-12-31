package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AthleteGender
import com.example.data.AthleteProfile
import com.example.data.CoachInboxItem
import com.example.data.JlsnRole
import com.example.data.PlanTier
import com.example.data.ProfileVerificationStatus
import com.example.data.ReferralEntry
import com.example.data.RemainingCountdown
import com.example.data.RemoteCapability
import com.example.data.SavedAccountEntry
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.adminStringsFor
import com.example.localization.economyStringsFor
import com.example.localization.expandedHubStringsFor
import com.example.localization.finalPackageStringsFor
import com.example.localization.profileExperienceStringsFor
import com.example.localization.rbacStringsFor
import com.example.localization.reelsAndDhaivStringsFor
import com.example.localization.socialVaultStringsFor
import com.example.localization.teamsCommandStringsFor
import com.example.ui.components.ActiveSessionsCard
import com.example.ui.components.AdminProfileControlsCard
import com.example.ui.components.ExclusiveAdminTopCard
import com.example.ui.components.GenderSelectorRow
import com.example.ui.components.LanguageSelectorPills
import com.example.ui.components.MultiAccountSettingsCard
import com.example.ui.components.ReferralInviteCard
import com.example.ui.components.luxuryTiltCard
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright

private val SettingsBg = Color(0xFF0F1115)
private val SettingsCard = Color(0xFF181B22)
private val SettingsBorder = Color(0xFF262A34)
private val SettingsAccent = Color(0xFFFF6B2C)

/**
 * Dedicated full-screen Settings hub opened from the 3-dot (⋮) menu on ProfileScreen.
 * Houses Wallet/Plans, Apex TKN Referrals, Multi-Account Switching, Appearance/Themes,
 * Privacy, Notifications, Verification, Phone Linking, Policies, Sessions, and role-gated consoles
 * so the primary ProfileScreen stays sleek and uncluttered.
 */
@Composable
fun ProfileSettingsScreen(
    profile: AthleteProfile,
    currentUserId: String,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    notifAnnouncements: Boolean,
    notifTeamChat: Boolean,
    notifActivity: Boolean,
    isVerifiedCoach: Boolean,
    isEligibleCoachEmail: Boolean,
    canOpenAdminConsole: Boolean,
    adminDemoMode: Boolean,
    isBusy: Boolean,
    jlBalance: Long,
    currentPlanTier: PlanTier,
    planExpiresAtMs: Long?,
    nowMs: Long,
    linkedPhone: String,
    phoneVerified: Boolean,
    coachInbox: List<CoachInboxItem>,
    economyFrozen: Boolean,
    displayModePaused: Boolean,
    deviceSessionId: String,
    sessionsRevokedAtMs: String,
    currentUserRole: JlsnRole,
    myVerificationStatus: ProfileVerificationStatus,
    isSuperAdminControlsVisible: Boolean,
    targetUserRole: JlsnRole,
    myReferrals: List<ReferralEntry>,
    visitorsCount: Int,
    luxuryTiltEnabled: Boolean,
    avatar3dMode: Boolean,
    mediaQualityKey: String,
    startTabKey: String,
    vipFrameEnabled: Boolean,
    expiredStickyNotice: Boolean,
    userEmailForPrivacySection: String,
    activityIndicatorEnabled: Boolean,
    remoteCapability: RemoteCapability,
    canOpenTeamsCenter: Boolean,
    myTeamCreationRequest: com.example.data.TeamCreationRequest?,
    myPicodeRequest: com.example.data.PicodeChangeRequest?,
    savedAccounts: List<SavedAccountEntry>,
    blockedUids: Set<String> = emptySet(),
    athletesForBlockList: List<AthleteProfile> = emptyList(),
    registeredSessions: List<com.example.data.RegisteredDeviceSession> = emptyList(),
    onUnblockUser: (String) -> Unit = {},
    onRevokeOtherSessions: (() -> Unit)? = null,
    onOpenAccountSwitcher: () -> Unit,
    onAddAccount: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNotifAnnouncements: (Boolean) -> Unit,
    onToggleNotifTeamChat: (Boolean) -> Unit,
    onToggleNotifActivity: (Boolean) -> Unit,
    onConfirmIdentity: (AthleteGender) -> Unit,
    onAvatarError: (String) -> Unit,
    onLinkCopied: (String) -> Unit,
    onOpenCoachPanel: () -> Unit,
    onToggleAdminDemoMode: (Boolean) -> Unit,
    onOpenAdminConsole: () -> Unit,
    onOpenAdminTab: (Int) -> Unit,
    onOpenJlWallet: () -> Unit,
    onSaveLinkedPhone: (String, Boolean) -> Unit,
    onToggleDisplayModePaused: (Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onAskProfileAi: () -> Unit,
    onSignOutAllDevices: () -> Unit,
    onRequestProfileVerification: () -> Unit,
    onAdminSaveRole: ((JlsnRole, String) -> Unit)?,
    onAdminSaveBlueBadge: ((Boolean, String) -> Unit)?,
    onAdminSaveFeatureOverrides: ((Map<String, Boolean>, String) -> Unit)?,
    onTogglePrivateAccount: (Boolean) -> Unit,
    onToggleVisitorLog: (Boolean) -> Unit,
    onToggleLuxuryEffects: (Boolean) -> Unit,
    onOpenVisitorsDialog: () -> Unit,
    onToggleAvatar3dMode: (Boolean) -> Unit,
    onChangeMediaQuality: (String) -> Unit,
    onChangeStartTab: (String) -> Unit,
    onToggleVipFrame: (Boolean) -> Unit,
    onToggleActivityIndicator: (Boolean) -> Unit,
    onOpenInAppThemes: () -> Unit,
    onOpenRemoteController: () -> Unit,
    onOpenLiveGames: () -> Unit,
    onOpenFourDraws: () -> Unit,
    onOpenTeamsCommandCenter: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val strings = LocalAppStrings.current
    val px = remember(selectedLanguage) { profileExperienceStringsFor(selectedLanguage) }
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val adminStrings = remember(selectedLanguage) { adminStringsFor(selectedLanguage) }
    val rbacStrings = remember(selectedLanguage) { rbacStringsFor(selectedLanguage) }
    val economyStrings = remember(selectedLanguage) { economyStringsFor(selectedLanguage) }
    val reelsStrings = remember(selectedLanguage) { reelsAndDhaivStringsFor(selectedLanguage) }
    val svStrings = remember(selectedLanguage) { socialVaultStringsFor(selectedLanguage) }
    val finalPkgStrings = remember(selectedLanguage) { finalPackageStringsFor(selectedLanguage) }
    val chatSessionStrings = remember(selectedLanguage) { com.example.localization.chatAndSessionStringsFor(selectedLanguage) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    val effectiveTilt = luxuryTiltEnabled && !displayModePaused

    val settingsTitle = remember(selectedLanguage) {
        when (selectedLanguage) {
            AppLanguage.AR -> "الإعدادات"
            AppLanguage.FR -> "Paramètres"
            AppLanguage.EN -> "Settings"
        }
    }

    Surface(
        color = SettingsBg,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("profile_settings_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SettingsCard)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = settingsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            HorizontalDivider(color = SettingsBorder)

            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Multi-Account Switching (password-free metadata + fresh cache reset)
                    item(key = "settings_accounts") {
                        MultiAccountSettingsCard(
                            language = selectedLanguage,
                            savedAccountsCount = savedAccounts.size,
                            onOpenSwitcher = onOpenAccountSwitcher,
                            onAddAccount = onAddAccount
                        )
                    }

                    // 2. Wallet, Plan Tier & Live Countdown
                    item(key = "settings_wallet") {
                        val planCountdown = remember(planExpiresAtMs, nowMs) {
                            RemainingCountdown.fromExpiryMs(planExpiresAtMs, nowMs)
                        }
                        Surface(
                            onClick = onOpenJlWallet,
                            color = SettingsCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, StadiumGoldBright.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .luxuryTiltCard(effectiveTilt)
                                .testTag("profile_top_jl_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(StadiumGold.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "$jlBalance JL • ${economyStrings.planName(currentPlanTier)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        val subText = if (planCountdown != null && !planCountdown.expired) {
                                            String.format(economyStrings.countdownFormat, planCountdown.days, planCountdown.hours, planCountdown.minutes)
                                        } else {
                                            economyStrings.noRealMoneyNote
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (planCountdown != null && !planCountdown.expired) {
                                                Icon(Icons.Filled.Timer, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(12.dp))
                                            }
                                            Text(subText, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright, maxLines = 1)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = onOpenJlWallet,
                                    colors = ButtonDefaults.buttonColors(containerColor = SettingsAccent, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp).testTag("profile_jl_upgrade_btn")
                                ) {
                                    Text(economyStrings.upgradeButton, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }

                    // 3. Apex TKN Referrals Card
                    item(key = "settings_referrals") {
                        ReferralInviteCard(
                            s = svStrings,
                            currentUserId = currentUserId,
                            referrals = myReferrals,
                            tiltEnabled = effectiveTilt,
                            onMessage = onLinkCopied
                        )
                    }

                    // 4. Team Creation / picode request status (separate from personal JL)
                    if (myTeamCreationRequest != null || myPicodeRequest != null) {
                        item(key = "settings_team_requests") {
                            val tsProfile = remember(selectedLanguage) { teamsCommandStringsFor(selectedLanguage) }
                            Surface(
                                color = SettingsCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SettingsBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = canOpenTeamsCenter) { onOpenTeamsCommandCenter() }
                                    .testTag("profile_team_request_status_card")
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    myTeamCreationRequest?.let { req ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${tsProfile.tabRequests}: ${req.proposedName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                            Text(req.status.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = SettingsAccent)
                                        }
                                        if (req.rejectionReason.isNotBlank()) {
                                            Text(req.rejectionReason, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF9A8B))
                                        } else if (req.revisionNotes.isNotBlank()) {
                                            Text(req.revisionNotes, style = MaterialTheme.typography.bodySmall, color = StadiumGoldBright)
                                        }
                                    }
                                    myPicodeRequest?.let { pReq ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("picode (${pReq.teamId})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                            Text(pReq.status.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = SettingsAccent)
                                        }
                                        if (pReq.adminReason.isNotBlank()) {
                                            Text(pReq.adminReason, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB5BAC6))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Exclusive jlns-admin & Coach / Teams Consoles
                    if (isEligibleCoachEmail) {
                        item(key = "settings_sovereign_admin") {
                            ExclusiveAdminTopCard(
                                language = selectedLanguage,
                                economyFrozen = economyFrozen,
                                displayModePaused = displayModePaused,
                                onToggleDisplayModePaused = onToggleDisplayModePaused,
                                onOpenGrantsTab = { onOpenAdminTab(0) },
                                onOpenDhaivTab = { onOpenAdminTab(1) }
                            )
                        }
                    }
                    if (isSuperAdminControlsVisible && onAdminSaveRole != null && onAdminSaveBlueBadge != null && onAdminSaveFeatureOverrides != null) {
                        item(key = "settings_admin_controls") {
                            AdminProfileControlsCard(
                                rbacStrings = rbacStrings,
                                targetProfile = profile,
                                currentRole = targetUserRole,
                                isBusy = isBusy,
                                onSaveRole = onAdminSaveRole,
                                onSaveBlueBadge = onAdminSaveBlueBadge,
                                onSaveFeatureOverrides = onAdminSaveFeatureOverrides
                            )
                        }
                    }
                    if (canOpenAdminConsole || isVerifiedCoach || isEligibleCoachEmail || canOpenTeamsCenter) {
                        item(key = "settings_role_consoles") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (canOpenAdminConsole) {
                                    Surface(
                                        onClick = onOpenAdminConsole,
                                        color = SettingsCard,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SettingsAccent.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth().testTag("open_admin_console_button")
                                    ) {
                                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = SettingsAccent, modifier = Modifier.size(22.dp))
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(adminStrings.adminConsoleTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                                Text(if (adminDemoMode) adminStrings.demoModeBanner else adminStrings.adminEntrySubtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                            }
                                        }
                                    }
                                }
                                if (isVerifiedCoach || isEligibleCoachEmail) {
                                    Surface(
                                        onClick = onOpenCoachPanel,
                                        color = SettingsCard,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, StadiumGold.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth().testTag("open_coach_panel_button")
                                    ) {
                                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (isVerifiedCoach) Icons.Filled.EmojiEvents else Icons.Filled.Shield, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(22.dp))
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(if (isVerifiedCoach) strings.coachPanelTitle else strings.verifyAsCoach, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                                Text(if (isVerifiedCoach) strings.coachVerifiedBanner else strings.coachOneTimeNote, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                            }
                                        }
                                    }
                                }
                                if (canOpenTeamsCenter) {
                                    OutlinedButton(
                                        onClick = onOpenTeamsCommandCenter,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, SettingsBorder),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_teams_command_center_btn")
                                    ) {
                                        Icon(Icons.Filled.Shield, contentDescription = null, tint = SettingsAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = when (selectedLanguage) {
                                                AppLanguage.AR -> "مركز الفرق"
                                                AppLanguage.FR -> "Centre des équipes"
                                                AppLanguage.EN -> "Teams Center"
                                            },
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6. Tools & Quick Launchers (Themes, AI, Games, 4 Draws, Remote)
                    item(key = "settings_tools") {
                        Surface(
                            color = SettingsCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SettingsBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onAskProfileAi,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SettingsBorder),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_ask_ai_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(finalPkgStrings.profileAiButton, color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        OutlinedButton(
                                            onClick = onOpenInAppThemes,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp).testTag("open_inapp_themes_btn")
                                        ) {
                                            Icon(Icons.Filled.Palette, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(hx.themesTitle, maxLines = 1, color = Color.White)
                                        }
                                    }
                                    if (remoteCapability != RemoteCapability.NONE) {
                                        item {
                                            OutlinedButton(
                                                onClick = onOpenRemoteController,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.height(48.dp).testTag("open_remote_controller_btn")
                                            ) {
                                                Icon(Icons.Filled.SettingsRemote, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(hx.remoteTitle, maxLines = 1, color = Color.White)
                                            }
                                        }
                                    }
                                    item {
                                        OutlinedButton(
                                            onClick = onOpenLiveGames,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp).testTag("open_live_games_btn")
                                        ) {
                                            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(hx.gamesTitle, maxLines = 1, color = Color.White)
                                        }
                                    }
                                    item {
                                        OutlinedButton(
                                            onClick = onOpenFourDraws,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp).testTag("open_four_draws_btn")
                                        ) {
                                            Icon(Icons.Filled.Casino, contentDescription = null, tint = SettingsAccent, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(hx.drawsTitle, maxLines = 1, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 7. Verification & Identity & Phone Linking
                    item(key = "settings_verification") {
                        val vColor = when (myVerificationStatus) {
                            ProfileVerificationStatus.VERIFIED -> LaneTeal
                            ProfileVerificationStatus.PENDING -> StadiumGold
                            ProfileVerificationStatus.REJECTED -> MaterialTheme.colorScheme.error
                            ProfileVerificationStatus.UNVERIFIED -> Color(0xFF9EA5B4)
                        }
                        Surface(
                            color = SettingsCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, vColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("profile_verification_status_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = vColor, modifier = Modifier.size(20.dp))
                                        Text(rbacStrings.verificationTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Surface(color = vColor.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                        Text(rbacStrings.verificationLabel(myVerificationStatus), style = MaterialTheme.typography.labelSmall, color = vColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                                Text(rbacStrings.verificationSeparateNote, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                if (myVerificationStatus == ProfileVerificationStatus.UNVERIFIED || myVerificationStatus == ProfileVerificationStatus.REJECTED) {
                                    OutlinedButton(
                                        onClick = onRequestProfileVerification,
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("request_profile_verification_btn")
                                    ) {
                                        Text(rbacStrings.requestVerificationBtn, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    if (!profile.identityConfirmed) {
                        item(key = "settings_identity_confirm") {
                            var selectedGender by remember(profile.gender) { mutableStateOf(AthleteGender.fromKey(profile.gender)) }
                            Surface(
                                color = LaneTeal.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, LaneTeal.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().testTag("simple_identity_confirm_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(strings.confirmIdentityTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                    GenderSelectorRow(
                                        selected = selectedGender,
                                        maleLabel = strings.genderMale,
                                        femaleLabel = strings.genderFemale,
                                        onSelect = { selectedGender = it },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            val choice = selectedGender
                                            if (choice != null) onConfirmIdentity(choice) else onAvatarError(strings.selectGenderFirst)
                                        },
                                        enabled = !isBusy && selectedGender != null,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_identity_button")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.confirmIdentityAction)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "settings_phone") {
                        var phoneInput by remember(linkedPhone) { mutableStateOf(linkedPhone) }
                        var otpInput by remember { mutableStateOf("") }
                        var otpSent by remember { mutableStateOf(false) }
                        Surface(
                            color = SettingsCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SettingsBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = SettingsAccent, modifier = Modifier.size(18.dp))
                                    Text(reelsStrings.phoneLinkTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                    if (phoneVerified) {
                                        Text(reelsStrings.phoneVerifiedBadge, style = MaterialTheme.typography.labelSmall, color = LaneTeal, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(value = phoneInput, onValueChange = { phoneInput = it }, label = { Text(reelsStrings.phoneInputHint) }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { if (phoneInput.length >= 6) otpSent = true }, modifier = Modifier.height(48.dp)) { Text(reelsStrings.phoneSendOtp, color = Color.White) }
                                }
                                if (otpSent && !phoneVerified) {
                                    Text(economyStrings.otpStatusSentHint, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(value = otpInput, onValueChange = { otpInput = it.filter(Char::isDigit).take(6) }, label = { Text(reelsStrings.phoneOtpHint) }, singleLine = true, modifier = Modifier.weight(1f))
                                        Button(onClick = { if (otpInput.length == 6) onSaveLinkedPhone(phoneInput, true) }, enabled = otpInput.length == 6, modifier = Modifier.height(48.dp).testTag("phone_otp_verify_btn")) { Text(reelsStrings.phoneVerifyBtn) }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { otpInput = ""; otpSent = true }, modifier = Modifier.height(48.dp)) { Text(economyStrings.otpResendBtn) }
                                        TextButton(onClick = { otpSent = false }, modifier = Modifier.height(48.dp)) { Text(economyStrings.otpContinueHint) }
                                    }
                                }
                            }
                        }
                    }

                    if (coachInbox.isNotEmpty()) {
                        item(key = "settings_coach_inbox") {
                            Surface(
                                color = LaneTeal.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, LaneTeal.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(reelsStrings.coachInboxTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LaneTeal)
                                    coachInbox.take(3).forEach { msg ->
                                        Text("• ${msg.title}: ${msg.body}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    // 8. Language, Theme, Appearance & Sticky Preferences
                    item(key = "settings_appearance") {
                        Surface(
                            color = SettingsCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SettingsBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Language, contentDescription = null, tint = SettingsAccent, modifier = Modifier.size(18.dp))
                                    Text(strings.languageSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                                LanguageSelectorPills(selected = selectedLanguage, onSelect = onSelectLanguage)
                                HorizontalDivider(color = SettingsBorder)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.DarkMode, contentDescription = null, tint = SettingsAccent, modifier = Modifier.size(18.dp))
                                        Text(strings.darkThemeSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Switch(checked = isDarkTheme, onCheckedChange = onToggleDarkTheme, modifier = Modifier.testTag("dark_theme_switch"))
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(svStrings.luxuryEffectsLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Switch(checked = luxuryTiltEnabled, onCheckedChange = onToggleLuxuryEffects)
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${px.avatar3dToggle} / ${px.avatarLiteToggle}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Switch(checked = avatar3dMode, onCheckedChange = onToggleAvatar3dMode, modifier = Modifier.testTag("profile_avatar_3d_switch"))
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(px.vipFrameLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Switch(checked = vipFrameEnabled, onCheckedChange = onToggleVipFrame, modifier = Modifier.testTag("profile_vip_frame_switch"))
                                }
                                Text(px.mediaQualityTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    com.example.data.MediaQualityPreset.entries.forEach { preset ->
                                        FilterChip(selected = mediaQualityKey == preset.key, onClick = { onChangeMediaQuality(preset.key) }, label = { Text(px.mediaQualityLabel(preset), maxLines = 1) })
                                    }
                                }
                                Text(px.startTabPrefLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("FEED" to strings.navFeed, "EXPLORE" to strings.navExplore, "PROFILE" to strings.navProfile).forEach { (key, label) ->
                                        FilterChip(selected = startTabKey == key, onClick = { onChangeStartTab(key) }, label = { Text(label, maxLines = 1) })
                                    }
                                }
                                Text(px.stickySavedHint, style = MaterialTheme.typography.labelSmall, color = LaneTeal)
                                if (expiredStickyNotice) {
                                    Text(px.perkExpiredStickyNotice, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright, fontWeight = FontWeight.SemiBold)
                                }
                                if (BuildConfig.DEBUG && canOpenAdminConsole) {
                                    HorizontalDivider(color = SettingsBorder)
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Filled.Science, contentDescription = null, tint = if (adminDemoMode) StadiumGold else SettingsAccent, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(adminStrings.demoModeToggleTitle, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                        Switch(checked = adminDemoMode, onCheckedChange = onToggleAdminDemoMode, modifier = Modifier.testTag("admin_demo_mode_switch"))
                                    }
                                }
                            }
                        }
                    }

                    // 9. Privacy & Notifications
                    item(key = "settings_privacy_notifs") {
                        Surface(
                            color = SettingsCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SettingsBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(svStrings.privateAccountLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                                        Text(svStrings.privateAccountDesc, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                    }
                                    Switch(checked = profile.isPrivateAccount, onCheckedChange = onTogglePrivateAccount)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(svStrings.visitorLogEnabledLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                                        Text(svStrings.visitorLogEnabledDesc, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                    }
                                    Switch(checked = profile.visitorLogEnabled, onCheckedChange = onToggleVisitorLog)
                                }
                                OutlinedButton(
                                    onClick = onOpenVisitorsDialog,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_profile_visitors_btn")
                                ) {
                                    Text("${svStrings.visitorsTitle} ($visitorsCount)", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(hx.activityIndicatorLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Switch(checked = activityIndicatorEnabled, onCheckedChange = onToggleActivityIndicator, modifier = Modifier.testTag("profile_activity_indicator_switch"))
                                }
                                HorizontalDivider(color = SettingsBorder)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = SettingsAccent, modifier = Modifier.size(18.dp))
                                    Text(strings.notificationsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(strings.notifAnnouncements, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Switch(checked = notifAnnouncements, onCheckedChange = onToggleNotifAnnouncements, modifier = Modifier.testTag("notif_announcements_switch"))
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(strings.notifTeamChat, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Switch(checked = notifTeamChat, onCheckedChange = onToggleNotifTeamChat, modifier = Modifier.testTag("notif_team_chat_switch"))
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(strings.notifActivity, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    Switch(checked = notifActivity, onCheckedChange = onToggleNotifActivity, modifier = Modifier.testTag("notif_activity_switch"))
                                }
                                val notifSoundBtnLabel = when (selectedLanguage) {
                                    AppLanguage.AR -> "صوت إشعارات الرسائل من إعدادات الجهاز"
                                    AppLanguage.FR -> "Son des notifications (paramètres système)"
                                    AppLanguage.EN -> "Message sound (device settings)"
                                }
                                val notifSoundHint = when (selectedLanguage) {
                                    AppLanguage.AR -> "يستخدم التطبيق صوت الإشعار الافتراضي لجهازك."
                                    AppLanguage.FR -> "Utilise le son de notification par défaut de votre appareil."
                                    AppLanguage.EN -> "Uses your device's default notification sound."
                                }
                                val settingsCtx = androidx.compose.ui.platform.LocalContext.current
                                OutlinedButton(
                                    onClick = {
                                        com.example.NotificationHelper.openChannelNotificationSettings(
                                            settingsCtx,
                                            com.example.NotificationHelper.CHANNEL_TEAM_CHAT
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_notif_sound_settings_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.Notifications,
                                        contentDescription = null,
                                        tint = SettingsAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = notifSoundBtnLabel,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = notifSoundHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF9EA5B4)
                                )
                                if (userEmailForPrivacySection.isNotBlank()) {
                                    HorizontalDivider(color = SettingsBorder)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("profile_email_privacy_row")) {
                                        Text(hx.emailPrivacyRowLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                        Text(userEmailForPrivacySection, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }

                    // 10. Policies, Sessions & Sign Out
                    item(key = "settings_policies_sessions") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                onClick = onOpenTerms,
                                color = SettingsCard,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, StadiumGold.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth().testTag("settings_terms_row")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.Gavel, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(finalPkgStrings.termsSettingsRow, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                        Text(finalPkgStrings.termsSettingsHint, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { showBlockedUsersDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, HeartRed.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_blocked_users_btn")
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = HeartRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("${chatSessionStrings.blockedUsersTitle} (${blockedUids.size})", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                            ActiveSessionsCard(
                                strings = finalPkgStrings,
                                deviceSessionId = deviceSessionId,
                                revokedAtMsText = sessionsRevokedAtMs,
                                onSignOutAllDevices = onSignOutAllDevices,
                                registeredSessions = registeredSessions,
                                chatStrings = chatSessionStrings,
                                onRevokeOtherSessions = onRevokeOtherSessions
                            )
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, HeartRed.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = HeartRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.signOut, color = HeartRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBlockedUsersDialog) {
        com.example.ui.components.BlockedUsersManagementDialog(
            blockedUids = blockedUids,
            athletes = athletesForBlockList,
            strings = chatSessionStrings,
            closeLabel = strings.close,
            onUnblock = onUnblockUser,
            onDismiss = { showBlockedUsersDialog = false }
        )
    }
}
