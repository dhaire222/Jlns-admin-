package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.JlsnAppLogo
import com.example.data.AthleteGender
import com.example.data.AthleteProfile
import com.example.data.CoachInboxItem
import com.example.data.CosmeticTitle
import com.example.data.FeatureKey
import com.example.data.FollowerEntry
import com.example.data.FollowRequestEntry
import com.example.data.ImageUtils
import com.example.data.JlTransaction
import com.example.data.JlnsBadgeItem
import com.example.data.JlnsPlusFontStyle
import com.example.data.JlsnRole
import com.example.data.KairoIconPreset
import com.example.data.KairoTextColorPreset
import com.example.data.PlanTier
import com.example.data.Post
import com.example.data.ProfileVerificationStatus
import com.example.data.ProfileVisitorEntry
import com.example.data.ReferralEntry
import com.example.data.RemoteCapability
import com.example.data.SavedAccountEntry
import com.example.data.SavedFolder
import com.example.data.Story
import com.example.data.TrackDiscipline
import com.example.data.UiState
import com.example.data.hasBlueBadge
import com.example.data.hasProJlVerification
import com.example.data.isFeatureVisible
import com.example.data.isVipCurrentlyActive
import com.example.data.safePublicDisplayName
import com.example.data.safePublicHandle
import com.example.data.vipRemainingDays
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.adminStringsFor
import com.example.localization.coachLifecycleStringsFor
import com.example.localization.expandedHubStringsFor
import com.example.localization.jlnsPlusStringsFor
import com.example.localization.rbacStringsFor
import com.example.localization.socialVaultStringsFor
import com.example.ui.components.AccountSwitcherDialog
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.FollowersAndRequestsDialog
import com.example.ui.components.GenderSelectorRow
import com.example.ui.components.KairoBadgeIconPill
import com.example.ui.components.OledGeometricHeaderSurface
import com.example.ui.components.ProJlBadge
import com.example.ui.components.ProJlNameBrush
import com.example.ui.components.ProJlUsernameColor
import com.example.ui.components.ProfileVisitorsDialog
import com.example.ui.components.SovereignAvatarFrame
import com.example.ui.components.SuperAdminVectorBadge
import com.example.ui.components.TrackMediaImage
import com.example.ui.components.VaultSectionContent
import com.example.ui.components.VerifiedJlsnBadge
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.launch

private val ProfileBg = Color(0xFF0F1115)
private val ProfileCard = Color(0xFF181B22)
private val ProfileBorder = Color(0xFF262A34)
private val ProfileOrange = Color(0xFFFF6B2C)

/**
 * Compact, modern social-network ProfileScreen:
 * - Top Bar: quick account switcher (@handle ⌄) + 3-dot (⋮) menu to Settings & secondary actions.
 * - Header: avatar + Posts/Followers/Following + display name + badge + @handle + short bio +
 *   strictly TWO buttons ("Edit Profile" and "Share Profile").
 * - Highlights strip (plus compact PB chips strictly when sports stats are allowed).
 * - Content Tabs: Posts / Saved / Vault.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: AthleteProfile,
    postsState: UiState<List<Post>>,
    savedIds: Set<String>,
    savedFolders: List<SavedFolder>,
    savedFolderMap: Map<String, String>,
    followingCount: Int,
    teamCount: Int,
    currentUserId: String,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    notifAnnouncements: Boolean,
    notifTeamChat: Boolean,
    notifActivity: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNotifAnnouncements: (Boolean) -> Unit,
    onToggleNotifTeamChat: (Boolean) -> Unit,
    onToggleNotifActivity: (Boolean) -> Unit,
    onCreateSavedFolder: (String) -> Unit,
    onDeleteSavedFolder: (String) -> Unit,
    onAssignSavedPostFolder: (postId: String, folderId: String) -> Unit,
    onUpdateProfile: (
        displayName: String,
        handle: String,
        bio: String,
        specialty: String,
        avatarPreset: String,
        best100m: String,
        best200m: String,
        best400m: String,
        bestLongJump: String,
        gender: AthleteGender?,
        birthDate: String?
    ) -> Unit,
    onConfirmIdentity: (AthleteGender) -> Unit,
    onUpdateAvatar: (String) -> Unit,
    onAvatarError: (String) -> Unit,
    onLinkCopied: (String) -> Unit,
    isVerifiedCoach: Boolean,
    isEligibleCoachEmail: Boolean,
    canOpenAdminConsole: Boolean = false,
    adminDemoMode: Boolean = false,
    isBusy: Boolean,
    onOpenCoachPanel: () -> Unit,
    onToggleAdminDemoMode: (Boolean) -> Unit = {},
    onOpenAdminConsole: () -> Unit = {},
    onCreatePostClick: () -> Unit = {},
    onExploreTeamClick: () -> Unit = {},
    jlBalance: Long = 0L,
    currentPlanTier: PlanTier = PlanTier.FREE,
    planExpiresAtMs: Long? = null,
    nowMs: Long = System.currentTimeMillis(),
    linkedPhone: String = "",
    phoneVerified: Boolean = false,
    coachInbox: List<CoachInboxItem> = emptyList(),
    onOpenJlWallet: () -> Unit = {},
    onSaveLinkedPhone: (phone: String, verified: Boolean) -> Unit = { _, _ -> },
    economyFrozen: Boolean = false,
    displayModePaused: Boolean = false,
    onToggleDisplayModePaused: (Boolean) -> Unit = {},
    onOpenAdminTab: (Int) -> Unit = {},
    deviceSessionId: String = "S-01",
    sessionsRevokedAtMs: String = "",
    onOpenTerms: () -> Unit = {},
    onAskProfileAi: () -> Unit = {},
    onSignOutAllDevices: () -> Unit = {},
    jlnsPlusActive: Boolean = false,
    bioFontKey: String = "DEFAULT",
    kairoBadgeIconKey: String = "NONE",
    kairoTextColorKey: String = "DEFAULT",
    highlightStories: List<Story> = emptyList(),
    onOpenHighlightStory: (Story) -> Unit = {},
    onTogglePinPost: (post: Post, currentPinnedCount: Int) -> Unit = { _, _ -> },
    currentUserRole: JlsnRole = JlsnRole.MEMBER,
    myVerificationStatus: ProfileVerificationStatus = ProfileVerificationStatus.UNVERIFIED,
    onRequestProfileVerification: () -> Unit = {},
    isSuperAdminControlsVisible: Boolean = false,
    targetUserRole: JlsnRole = currentUserRole,
    onAdminSaveRole: ((newRole: JlsnRole, reason: String) -> Unit)? = null,
    onAdminSaveBlueBadge: ((enabled: Boolean, reason: String) -> Unit)? = null,
    onAdminSaveFeatureOverrides: ((overrides: Map<String, Boolean>, reason: String) -> Unit)? = null,
    followersList: List<FollowerEntry> = emptyList(),
    followingProfiles: List<AthleteProfile> = emptyList(),
    followRequests: List<FollowRequestEntry> = emptyList(),
    profileVisitors: List<ProfileVisitorEntry> = emptyList(),
    myReferrals: List<ReferralEntry> = emptyList(),
    myTransactions: List<JlTransaction> = emptyList(),
    jlnsPlusRemainingDays: Long = 0L,
    luxuryTiltEnabled: Boolean = true,
    selectedCosmeticTitleKey: String = profile.cosmeticTitle,
    onSelectCosmeticTitle: (CosmeticTitle) -> Unit = {},
    onTogglePrivateAccount: (Boolean) -> Unit = {},
    onToggleVisitorLog: (Boolean) -> Unit = {},
    onToggleLuxuryEffects: (Boolean) -> Unit = {},
    onRespondFollowRequest: (FollowRequestEntry, Boolean) -> Unit = { _, _ -> },
    onClearVisitorLog: () -> Unit = {},
    avatar3dMode: Boolean = false,
    onToggleAvatar3dMode: (Boolean) -> Unit = {},
    mediaQualityKey: String = "STANDARD",
    onChangeMediaQuality: (String) -> Unit = {},
    startTabKey: String = "FEED",
    onChangeStartTab: (String) -> Unit = {},
    vipFrameEnabled: Boolean = true,
    onToggleVipFrame: (Boolean) -> Unit = {},
    expiredStickyNotice: Boolean = false,
    userEmailForPrivacySection: String = "",
    activityIndicatorEnabled: Boolean = true,
    onToggleActivityIndicator: (Boolean) -> Unit = {},
    officialBadges: List<JlnsBadgeItem> = emptyList(),
    isVerifiedAdminViewer: Boolean = false,
    remoteCapability: RemoteCapability = RemoteCapability.NONE,
    onOpenInAppThemes: () -> Unit = {},
    onOpenRemoteController: () -> Unit = {},
    onOpenLiveGames: () -> Unit = {},
    onOpenFourDraws: () -> Unit = {},
    canOpenTeamsCenter: Boolean = false,
    onOpenTeamsCommandCenter: () -> Unit = {},
    myTeamCreationRequest: com.example.data.TeamCreationRequest? = null,
    myPicodeRequest: com.example.data.PicodeChangeRequest? = null,
    savedAccounts: List<SavedAccountEntry> = emptyList(),
    onSwitchAccount: (SavedAccountEntry) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onRemoveSavedAccount: (String) -> Unit = {},
    blockedUids: Set<String> = emptySet(),
    athletesForBlockList: List<AthleteProfile> = emptyList(),
    registeredSessions: List<com.example.data.RegisteredDeviceSession> = emptyList(),
    onUnblockUser: (String) -> Unit = {},
    onRevokeOtherSessions: (() -> Unit)? = null,
    onSharePrCardAsStory: ((photoBase64: String, caption: String) -> Unit)? = null,
    onSharePrCardAsReel: ((caption: String) -> Unit)? = null,
    isProfileLoading: Boolean = false,
    pinnedCard: com.example.data.UserOwnedCard? = null,
    onOpenCardsTab: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val adminStrings = remember(selectedLanguage) { adminStringsFor(selectedLanguage) }
    val rbacStrings = remember(selectedLanguage) { rbacStringsFor(selectedLanguage) }
    val emptyStrings = remember(selectedLanguage) { coachLifecycleStringsFor(selectedLanguage) }
    val svStrings = remember(selectedLanguage) { socialVaultStringsFor(selectedLanguage) }
    val jpStrings = remember(selectedLanguage) { jlnsPlusStringsFor(selectedLanguage) }

    val vipActive = remember(profile.vipStatus, profile.vipGrantType, profile.vipExpiresAt, nowMs) {
        profile.isVipCurrentlyActive(nowMs)
    }
    val vipDaysLeft = remember(profile.vipStatus, profile.vipGrantType, profile.vipExpiresAt, nowMs) {
        profile.vipRemainingDays(nowMs)
    }
    // Independent PRO-JL verification (strictly separate from the 5 account roles & grants ZERO admin privileges)
    val isProJlVerified = remember(
        profile.isProJlVerified,
        profile.proJlBadgeEnabled,
        currentPlanTier,
        planExpiresAtMs,
        nowMs
    ) {
        val isProPlanActive = currentPlanTier == PlanTier.PRO_JL && (planExpiresAtMs == null || planExpiresAtMs > nowMs)
        profile.hasProJlVerification(activePlanTier = currentPlanTier, isPlanActive = isProPlanActive)
    }
    val showSportsStats = remember(currentUserRole, profile.featureOverrides) {
        isFeatureVisible(currentUserRole, profile.featureOverrides, FeatureKey.SPORTS_STATS)
    }
    val vipAvatarInteraction = remember { MutableInteractionSource() }
    val vipAvatarPressed by vipAvatarInteraction.collectIsPressedAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showPrShareDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var folderAssignPost by remember { mutableStateOf<Post?>(null) }
    val chatSessionStrings = remember(selectedLanguage) { com.example.localization.chatAndSessionStringsFor(selectedLanguage) }
    val isAthleteAccount = remember(currentUserRole, profile.role) {
        com.example.data.isEligibleAthleteForPrCard(currentUserRole, profile)
    }
    var isProcessingAvatar by remember { mutableStateOf(false) }
    var showFollowersDialog by remember { mutableStateOf(false) }
    var showFollowingDialog by remember { mutableStateOf(false) }
    var showVisitorsDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }

    val effectiveTilt = luxuryTiltEnabled && !displayModePaused
    val cosmeticTitle = remember(selectedCosmeticTitleKey, profile.cosmeticTitle) {
        CosmeticTitle.fromKey(selectedCosmeticTitleKey.ifBlank { profile.cosmeticTitle })
    }
    val bioFont = remember(jlnsPlusActive, bioFontKey) {
        if (jlnsPlusActive) JlnsPlusFontStyle.fromKey(bioFontKey) else JlnsPlusFontStyle.DEFAULT
    }
    val kairoBadgePreset = remember(jlnsPlusActive, kairoBadgeIconKey) {
        if (jlnsPlusActive) KairoIconPreset.fromKey(kairoBadgeIconKey) else null
    }
    val kairoTextColorPreset = remember(jlnsPlusActive, kairoTextColorKey) {
        if (jlnsPlusActive) KairoTextColorPreset.fromKey(kairoTextColorKey) else KairoTextColorPreset.DEFAULT
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingAvatar = true
                val base64 = ImageUtils.compressAvatarToBase64(context, uri)
                isProcessingAvatar = false
                if (base64 != null) onUpdateAvatar(base64) else onAvatarError(strings.photoTooLargeError)
            }
        }
    }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val myPosts = remember(allPosts, currentUserId) {
        allPosts.filter { it.authorUid == currentUserId }.sortedByDescending { it.pinned }
    }
    val pinnedCount = remember(myPosts) { myPosts.count { it.pinned } }
    val savedPosts = remember(allPosts, savedIds) { allPosts.filter { savedIds.contains(it.id) } }
    val filteredSavedPosts = remember(savedPosts, selectedFolderId, savedFolderMap) {
        val fid = selectedFolderId
        if (fid.isNullOrBlank()) savedPosts else savedPosts.filter { savedFolderMap[it.id] == fid }
    }
    val displayedPosts = if (activeTab == 0) myPosts else filteredSavedPosts
    val rows = remember(displayedPosts) { displayedPosts.chunked(3) }
    val discipline = remember(profile.specialty) { TrackDiscipline.fromKey(profile.specialty) }
    val isSovereignAdmin = isEligibleCoachEmail

    val settingsLabel = remember(selectedLanguage) {
        when (selectedLanguage) {
            AppLanguage.AR -> "الإعدادات"
            AppLanguage.FR -> "Paramètres"
            AppLanguage.EN -> "Settings"
        }
    }
    val switchAccountLabel = remember(selectedLanguage) {
        when (selectedLanguage) {
            AppLanguage.AR -> "تبديل الحساب"
            AppLanguage.FR -> "Changer de compte"
            AppLanguage.EN -> "Switch account"
        }
    }
    val walletLabel = remember(selectedLanguage, jlBalance) {
        when (selectedLanguage) {
            AppLanguage.AR -> "المحفظة والباقات ($jlBalance JL)"
            AppLanguage.FR -> "Portefeuille ($jlBalance JL)"
            AppLanguage.EN -> "Wallet & Plans ($jlBalance JL)"
        }
    }
    val teamsLabel = remember(selectedLanguage) {
        when (selectedLanguage) {
            AppLanguage.AR -> "مركز الفرق"
            AppLanguage.FR -> "Centre des équipes"
            AppLanguage.EN -> "Teams Center"
        }
    }

    Box(
        modifier = modifier.fillMaxSize().background(ProfileBg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Compact Top Bar (@handle ⌄ + 3-dot Settings menu)
            item(key = "profile_topbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ProfileBg)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showAccountSwitcher = true }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("profile_account_switcher_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val topHandle = profile.safePublicHandle("")
                        Text(
                            text = when {
                                isProfileLoading -> "…"
                                topHandle.isNotBlank() -> "@$topHandle"
                                else -> "—"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isProJlVerified) ProJlUsernameColor else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSovereignAdmin) {
                            SuperAdminVectorBadge()
                        } else if (isVerifiedCoach) {
                            CoachVerifiedBadge(label = strings.coachBadge)
                        } else if (profile.hasBlueBadge()) {
                            VerifiedJlsnBadge()
                        }
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = switchAccountLabel,
                            tint = ProfileOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (kairoBadgePreset != null) {
                            KairoBadgeIconPill(
                                preset = kairoBadgePreset,
                                size = 16.dp
                            )
                        }
                        JlsnAppLogo(
                            size = 24.dp,
                            cornerRadius = 7.dp,
                            borderColor = Color.White.copy(alpha = 0.14f),
                            borderWidth = 1.dp,
                            contentDescription = strings.appTitle
                        )
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("profile_more_menu_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = settingsLabel,
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            modifier = Modifier.background(ProfileCard)
                        ) {
                            DropdownMenuItem(
                                text = { Text(settingsLabel, color = Color.White, fontWeight = FontWeight.Bold) },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = ProfileOrange) },
                                onClick = {
                                    showMoreMenu = false
                                    showSettingsScreen = true
                                },
                                modifier = Modifier.testTag("menu_open_settings_btn")
                            )
                            DropdownMenuItem(
                                text = { Text(switchAccountLabel, color = Color.White) },
                                leadingIcon = { Icon(Icons.Filled.SwitchAccount, contentDescription = null, tint = StadiumGoldBright) },
                                onClick = {
                                    showMoreMenu = false
                                    showAccountSwitcher = true
                                },
                                modifier = Modifier.testTag("menu_switch_account_btn")
                            )
                            DropdownMenuItem(
                                text = { Text(walletLabel, color = Color.White) },
                                leadingIcon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = StadiumGold) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenJlWallet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(hx.themesTitle, color = Color.White) },
                                leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null, tint = LaneTeal) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenInAppThemes()
                                }
                            )
                            if (canOpenTeamsCenter) {
                                DropdownMenuItem(
                                    text = { Text(teamsLabel, color = Color.White) },
                                    leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = ProfileOrange) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenTeamsCommandCenter()
                                    }
                                )
                            }
                            if (canOpenAdminConsole) {
                                DropdownMenuItem(
                                    text = { Text(adminStrings.adminConsoleTitle, color = StadiumGoldBright, fontWeight = FontWeight.Bold) },
                                    leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = StadiumGoldBright) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenAdminConsole()
                                    }
                                )
                            }
                            HorizontalDivider(color = ProfileBorder)
                            DropdownMenuItem(
                                text = { Text(strings.signOut, color = HeartRed, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = HeartRed) },
                                onClick = {
                                    showMoreMenu = false
                                    onSignOut()
                                }
                            )
                        }
                    }
                    }
                }
            }

            // Sleek Compact Header (Avatar + Stats + Name/Handle/Badge/Bio + 2 Buttons ONLY)
            item(key = "profile_header") {
                val headerContent: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSovereignAdmin) Color.Transparent else ProfileBg)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                contentAlignment = Alignment.BottomEnd,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = vipAvatarInteraction,
                                        indication = null,
                                        enabled = !isProcessingAvatar && !isBusy
                                    ) {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("change_avatar_button")
                            ) {
                                if (isSovereignAdmin) {
                                    SovereignAvatarFrame(displayModePaused = displayModePaused, size = 84.dp) {
                                        AthleteAvatar(
                                            name = profile.displayName.ifBlank { "J" },
                                            avatarPreset = profile.avatarPreset,
                                            avatarBase64 = profile.avatarBase64,
                                            size = 76.dp,
                                            hasStoryRing = false
                                        )
                                    }
                                } else {
                                    val ringModifier = if (vipActive) {
                                        Modifier
                                            .border(
                                                width = if (vipAvatarPressed) 3.dp else 2.dp,
                                                color = if (vipAvatarPressed) StadiumGoldBright else StadiumGold.copy(alpha = 0.85f),
                                                shape = CircleShape
                                            )
                                            .padding(3.dp)
                                    } else Modifier
                                    Box(modifier = ringModifier) {
                                        AthleteAvatar(
                                            name = profile.displayName.ifBlank { "J" },
                                            avatarPreset = profile.avatarPreset,
                                            avatarBase64 = profile.avatarBase64,
                                            size = 76.dp,
                                            hasStoryRing = !vipActive
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(ProfileOrange)
                                        .border(2.dp, ProfileBg, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isProcessingAvatar) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(12.dp))
                                    } else {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = strings.changePhoto, tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.width(18.dp))
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatColumn(value = myPosts.size.toString(), label = strings.postsStat)
                                Box(modifier = Modifier.clickable { showFollowersDialog = true }.testTag("profile_followers_stat")) {
                                    StatColumn(
                                        value = if (followRequests.isNotEmpty()) "${followersList.size}+" else followersList.size.toString(),
                                        label = svStrings.followersStat
                                    )
                                }
                                Box(modifier = Modifier.clickable { showFollowingDialog = true }.testTag("profile_following_stat")) {
                                    StatColumn(value = followingCount.toString(), label = svStrings.followingStat)
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        val resolvedDisplayName = profile.safePublicDisplayName("")
                        val resolvedHandle = profile.safePublicHandle("")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isProfileLoading) {
                                CircularProgressIndicator(
                                    color = ProfileOrange,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp).testTag("profile_loading_indicator")
                                )
                                Text(
                                    text = when (selectedLanguage) {
                                        AppLanguage.AR -> "جارٍ تحميل البيانات..."
                                        AppLanguage.FR -> "Chargement du profil..."
                                        AppLanguage.EN -> "Loading profile..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF9EA5B4)
                                )
                            } else {
                                val customNameBrush = if (!isProJlVerified) kairoTextColorPreset.brush(isDarkTheme = true) else null
                                Text(
                                    text = resolvedDisplayName.ifBlank { "—" },
                                    style = when {
                                        isProJlVerified -> MaterialTheme.typography.titleMedium.copy(brush = ProJlNameBrush)
                                        customNameBrush != null -> MaterialTheme.typography.titleMedium.copy(brush = customNameBrush)
                                        else -> MaterialTheme.typography.titleMedium
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isProJlVerified || customNameBrush != null) Color.Unspecified else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("profile_display_name")
                                )
                            }
                            if (kairoBadgePreset != null && !isProfileLoading) {
                                KairoBadgeIconPill(
                                    preset = kairoBadgePreset,
                                    size = 15.dp
                                )
                            }
                            if (isProJlVerified && !isProfileLoading) {
                                ProJlBadge(language = selectedLanguage)
                            }
                            if (vipActive) {
                                Surface(
                                    color = StadiumGold.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, StadiumGoldBright.copy(alpha = 0.65f)),
                                    modifier = Modifier.testTag("profile_vip_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Filled.WorkspacePremium, contentDescription = rbacStrings.vipBadgeLabel, tint = StadiumGoldBright, modifier = Modifier.size(11.dp))
                                        Text(
                                            text = if (vipDaysLeft == -1L) rbacStrings.vipBadgeLabel else "${vipDaysLeft}d",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StadiumGoldBright,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (resolvedHandle.isNotBlank()) "@$resolvedHandle" else "—",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isProJlVerified) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isProJlVerified) ProJlUsernameColor else ProfileOrange,
                                modifier = Modifier.testTag("profile_username_text")
                            )
                            if (com.example.data.RoleExperienceConfig.canViewTrainingSport(currentUserRole) &&
                                showSportsStats &&
                                profile.specialty.isNotBlank()
                            ) {
                                Surface(
                                    color = ProfileCard,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, ProfileBorder),
                                    modifier = Modifier.testTag("profile_sport_badge")
                                ) {
                                    Text(
                                        text = com.example.data.RoleExperienceConfig.trainingSportLabel(profile.specialty, selectedLanguage),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD6DCE8),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (activityIndicatorEnabled) {
                                Text("●", style = MaterialTheme.typography.labelSmall, color = LaneTeal)
                            }
                        }

                        if (cosmeticTitle != CosmeticTitle.NONE) {
                            Text(
                                text = "✦ ${svStrings.cosmeticTitleLabel(cosmeticTitle)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StadiumGoldBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 2.dp).testTag("profile_cosmetic_title_badge")
                            )
                        }

                        if (profile.bio.isNotBlank()) {
                            Text(
                                text = kairoTextColorPreset.buildStyledText(profile.bio, isDarkTheme = true),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = bioFont.fontFamily,
                                    fontWeight = bioFont.fontWeight,
                                    fontStyle = bioFont.fontStyle
                                ),
                                color = if (kairoTextColorPreset == KairoTextColorPreset.DEFAULT) Color(0xFFE1E4EA) else Color.Unspecified,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        // STRICTLY TWO ACTION BUTTONS: Edit Profile & Share Profile
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ProfileBorder),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("edit_profile_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = ProfileOrange, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.editProfile, color = Color.White, maxLines = 1, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = { showShareDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ProfileBorder),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_share_qr_button")
                            ) {
                                Icon(Icons.Filled.QrCode2, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.shareProfile, color = Color.White, maxLines = 1, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (pinnedCard != null && pinnedCard.isActive) {
                            Spacer(Modifier.height(10.dp))
                            val cardsStrings = remember(selectedLanguage) {
                                com.example.localization.profileCardsStringsFor(selectedLanguage)
                            }
                            com.example.ui.components.PinnedProfileCardBanner(
                                card = pinnedCard,
                                profile = profile,
                                strings = cardsStrings,
                                onClick = onOpenCardsTab
                            )
                        }

                        // Direct read-only account summary from users/{uid} (no forced setup screen)
                        Spacer(Modifier.height(10.dp))
                        val displayEmail = userEmailForPrivacySection.ifBlank { profile.email }.ifBlank { "—" }
                        val displayUid = profile.userId.ifBlank { currentUserId }.ifBlank { "—" }
                        val displayBirth = profile.birthDate?.takeIf { it.isNotBlank() }
                            ?: profile.birthYear?.toString()
                            ?: "—"
                        val displayGender = when (AthleteGender.fromKey(profile.gender)) {
                            AthleteGender.MALE -> strings.genderMale
                            AthleteGender.FEMALE -> strings.genderFemale
                            null -> "—"
                        }
                        val displayHandleInfo = if (resolvedHandle.isNotBlank()) "@$resolvedHandle" else "—"
                        val lblUsername = when (selectedLanguage) {
                            AppLanguage.AR -> "اسم المستخدم"
                            AppLanguage.FR -> "Nom d'utilisateur"
                            AppLanguage.EN -> "Username"
                        }
                        val lblBirth = when (selectedLanguage) {
                            AppLanguage.AR -> "تاريخ الميلاد"
                            AppLanguage.FR -> "Date de naissance"
                            AppLanguage.EN -> "Birth date"
                        }
                        val lblGender = strings.genderLabel
                        val lblEmail = when (selectedLanguage) {
                            AppLanguage.AR -> "البريد الإلكتروني"
                            AppLanguage.FR -> "E-mail"
                            AppLanguage.EN -> "Email"
                        }
                        Surface(
                            color = Color(0xFF181B22),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ProfileBorder),
                            modifier = Modifier.fillMaxWidth().testTag("profile_account_details_card")
                        ) {
                            if (isProfileLoading) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = ProfileOrange,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when (selectedLanguage) {
                                            AppLanguage.AR -> "جارٍ جلب بيانات الحساب..."
                                            AppLanguage.FR -> "Chargement des données..."
                                            AppLanguage.EN -> "Fetching account details..."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF9EA5B4)
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ProfileInfoRow(
                                        label = lblUsername,
                                        value = displayHandleInfo,
                                        valueColor = if (isProJlVerified) ProJlUsernameColor else Color.White
                                    )
                                    ProfileInfoRow(
                                        lblBirth,
                                        if (!profile.ageGroup.isNullOrBlank() && displayBirth != "—") {
                                            "$displayBirth (${profile.ageGroup})"
                                        } else {
                                            displayBirth
                                        }
                                    )
                                    ProfileInfoRow(lblGender, displayGender)
                                    ProfileInfoRow(lblEmail, displayEmail)
                                    ProfileInfoRow("UID", displayUid)
                                }
                            }
                        }

                        // Compact Official Badges strip (if granted)
                        if (officialBadges.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            BadgeShowcaseRow(
                                selectedLanguage = selectedLanguage,
                                badges = officialBadges,
                                targetUid = currentUserId,
                                targetRole = currentUserRole,
                                viewerIsVerifiedAdmin = isVerifiedAdminViewer
                            )
                        }

                        // Compact Highlights / Stories Strip
                        val myHighlights = remember(highlightStories, currentUserId) {
                            highlightStories.filter { it.highlightsOnly && it.authorUid == currentUserId }
                        }
                        if (myHighlights.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(myHighlights, key = { it.id }) { st ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(60.dp)
                                            .clickable { onOpenHighlightStory(st) }
                                            .testTag("profile_highlight_${st.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(CircleShape)
                                                .border(1.5.dp, ProfileOrange, CircleShape)
                                                .padding(2.dp)
                                        ) {
                                            TrackMediaImage(
                                                mediaPreset = st.mediaPreset,
                                                photoBase64 = st.photoBase64,
                                                contentDescription = st.caption,
                                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                                            )
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = st.caption.ifBlank { jpStrings.highlightsBadge },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB5BAC6),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Personal Bests chips (strictly hidden for isolated Member role)
                        val pbList = if (showSportsStats) listOfNotNull(
                            profile.best100m?.takeIf { it.isNotBlank() }?.let { strings.best100mLabel to it },
                            profile.best200m?.takeIf { it.isNotBlank() }?.let { strings.best200mLabel to it },
                            profile.best400m?.takeIf { it.isNotBlank() }?.let { strings.best400mLabel to it },
                            profile.bestLongJump?.takeIf { it.isNotBlank() }?.let { strings.bestLongJumpLabel to it }
                        ) else emptyList()
                        if (pbList.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(pbList) { (eventLabel, mark) ->
                                    Surface(
                                        color = ProfileCard,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, StadiumGold.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(eventLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                                            Text(mark, fontFamily = BarlowCondensedFontFamily, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = StadiumGoldBright)
                                        }
                                    }
                                }
                            }
                        }
                        // Athlete-ONLY shareable Personal Records Card trigger (strictly hidden for non-athletes)
                        if (isAthleteAccount) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { showPrShareDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StadiumGold.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("athlete_pr_share_card_btn")
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(chatSessionStrings.prCardButtonLabel, color = StadiumGoldBright, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (isSovereignAdmin) {
                    OledGeometricHeaderSurface(displayModePaused = displayModePaused) { headerContent() }
                } else {
                    headerContent()
                }
            }

            // Content Tabs: Posts / Saved / Vault
            item(key = "profile_tabs") {
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = ProfileBg,
                    contentColor = ProfileOrange,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[activeTab]),
                            color = ProfileOrange
                        )
                    }
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        selectedContentColor = ProfileOrange,
                        unselectedContentColor = Color(0xFF9EA5B4),
                        icon = { Icon(Icons.Filled.GridOn, contentDescription = strings.tabPosts) },
                        text = { Text(strings.tabPosts, maxLines = 1) }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        selectedContentColor = ProfileOrange,
                        unselectedContentColor = Color(0xFF9EA5B4),
                        icon = { Icon(Icons.Filled.Bookmark, contentDescription = strings.tabSaved) },
                        text = { Text(strings.tabSaved, maxLines = 1) }
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        selectedContentColor = ProfileOrange,
                        unselectedContentColor = Color(0xFF9EA5B4),
                        icon = { Icon(Icons.Filled.WorkspacePremium, contentDescription = svStrings.tabVault) },
                        text = { Text(svStrings.tabVault, maxLines = 1) },
                        modifier = Modifier.testTag("profile_tab_vault")
                    )
                }
            }

            if (activeTab == 1) {
                item(key = "saved_folders_bar") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FilterChip(
                                selected = selectedFolderId == null,
                                onClick = { selectedFolderId = null },
                                label = { Text("${strings.folderAll} (${savedPosts.size})") },
                                modifier = Modifier.testTag("saved_folder_all")
                            )
                        }
                        items(savedFolders, key = { it.id }) { folder ->
                            val count = savedPosts.count { savedFolderMap[it.id] == folder.id }
                            FilterChip(
                                selected = selectedFolderId == folder.id,
                                onClick = { selectedFolderId = if (selectedFolderId == folder.id) null else folder.id },
                                leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("${folder.name} ($count)") },
                                modifier = Modifier.testTag("saved_folder_${folder.id}")
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showNewFolderDialog = true },
                                leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(strings.newFolder) },
                                modifier = Modifier.testTag("create_saved_folder_chip")
                            )
                        }
                    }
                    selectedFolderId?.let { activeFid ->
                        val activeFolder = savedFolders.firstOrNull { it.id == activeFid }
                        if (activeFolder != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(activeFolder.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ProfileOrange)
                                TextButton(onClick = { onDeleteSavedFolder(activeFolder.id); selectedFolderId = null }) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.deleteFolder)
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == 2) {
                item(key = "profile_vault_content") {
                    VaultSectionContent(
                        s = svStrings,
                        transactions = myTransactions,
                        referrals = myReferrals,
                        jlnsPlusActive = jlnsPlusActive,
                        jlnsPlusRemainingDays = jlnsPlusRemainingDays,
                        selectedCosmeticTitle = cosmeticTitle,
                        tiltEnabled = effectiveTilt,
                        onSelectCosmeticTitle = onSelectCosmeticTitle
                    )
                }
            } else if (displayedPosts.isEmpty()) {
                item(key = "profile_empty") {
                    Surface(
                        color = ProfileCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ProfileBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                            .testTag("profile_empty_state_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(ProfileOrange.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (activeTab == 0) Icons.Filled.AddAPhoto else Icons.Filled.Bookmark,
                                    contentDescription = null,
                                    tint = ProfileOrange,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = if (activeTab == 0) strings.noUserPosts else strings.noSavedPosts,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (activeTab == 0) emptyStrings.emptyPostsSubtitle else emptyStrings.emptySavedSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9EA5B4),
                                textAlign = TextAlign.Center
                            )
                            if (activeTab == 0) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = onCreatePostClick, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp).testTag("empty_state_create_post_btn")) {
                                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(emptyStrings.createShotAction, maxLines = 1)
                                    }
                                    OutlinedButton(onClick = onExploreTeamClick, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp).testTag("empty_state_explore_team_btn")) {
                                        Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(emptyStrings.exploreTeamAction, maxLines = 1)
                                    }
                                }
                            } else {
                                OutlinedButton(onClick = onExploreTeamClick, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp).testTag("saved_empty_explore_team_btn")) {
                                    Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(emptyStrings.exploreTeamAction, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            } else {
                items(rows) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        row.forEach { post ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clickable {
                                        if (activeTab == 1) folderAssignPost = post else onTogglePinPost(post, pinnedCount)
                                    }
                            ) {
                                TrackMediaImage(
                                    mediaPreset = post.mediaPreset,
                                    photoBase64 = post.photoBase64,
                                    contentDescription = post.caption,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (activeTab == 0 && post.pinned) {
                                    Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(999.dp), modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                                        Icon(Icons.Filled.PushPin, contentDescription = jpStrings.pinnedBadge, tint = StadiumGold, modifier = Modifier.padding(4.dp).size(13.dp))
                                    }
                                }
                                if (activeTab == 0 && post.profileOnly) {
                                    Surface(color = Color.Black.copy(alpha = 0.68f), shape = RoundedCornerShape(999.dp), modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                                        Icon(Icons.Filled.Lock, contentDescription = jpStrings.profileOnlyBadge, tint = Color.White, modifier = Modifier.padding(4.dp).size(13.dp))
                                    }
                                }
                                if (activeTab == 1 && savedFolderMap[post.id] != null) {
                                    Surface(color = Color.Black.copy(alpha = 0.6f), shape = RoundedCornerShape(999.dp), modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                                        Icon(Icons.Filled.Folder, contentDescription = null, tint = StadiumGold, modifier = Modifier.padding(4.dp).size(13.dp))
                                    }
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    if (showSettingsScreen) {
        ProfileSettingsScreen(
            profile = profile,
            currentUserId = currentUserId,
            selectedLanguage = selectedLanguage,
            isDarkTheme = isDarkTheme,
            notifAnnouncements = notifAnnouncements,
            notifTeamChat = notifTeamChat,
            notifActivity = notifActivity,
            isVerifiedCoach = isVerifiedCoach,
            isEligibleCoachEmail = isEligibleCoachEmail,
            canOpenAdminConsole = canOpenAdminConsole,
            adminDemoMode = adminDemoMode,
            isBusy = isBusy,
            jlBalance = jlBalance,
            currentPlanTier = currentPlanTier,
            planExpiresAtMs = planExpiresAtMs,
            nowMs = nowMs,
            linkedPhone = linkedPhone,
            phoneVerified = phoneVerified,
            coachInbox = coachInbox,
            economyFrozen = economyFrozen,
            displayModePaused = displayModePaused,
            deviceSessionId = deviceSessionId,
            sessionsRevokedAtMs = sessionsRevokedAtMs,
            currentUserRole = currentUserRole,
            myVerificationStatus = myVerificationStatus,
            isSuperAdminControlsVisible = isSuperAdminControlsVisible,
            targetUserRole = targetUserRole,
            myReferrals = myReferrals,
            visitorsCount = profileVisitors.size,
            luxuryTiltEnabled = luxuryTiltEnabled,
            avatar3dMode = avatar3dMode,
            mediaQualityKey = mediaQualityKey,
            startTabKey = startTabKey,
            vipFrameEnabled = vipFrameEnabled,
            expiredStickyNotice = expiredStickyNotice,
            userEmailForPrivacySection = userEmailForPrivacySection,
            activityIndicatorEnabled = activityIndicatorEnabled,
            remoteCapability = remoteCapability,
            canOpenTeamsCenter = canOpenTeamsCenter,
            myTeamCreationRequest = myTeamCreationRequest,
            myPicodeRequest = myPicodeRequest,
            savedAccounts = savedAccounts,
            blockedUids = blockedUids,
            athletesForBlockList = athletesForBlockList,
            registeredSessions = registeredSessions,
            onUnblockUser = onUnblockUser,
            onRevokeOtherSessions = onRevokeOtherSessions,
            onOpenAccountSwitcher = { showAccountSwitcher = true },
            onAddAccount = {
                showSettingsScreen = false
                onAddAccount()
            },
            onSelectLanguage = onSelectLanguage,
            onToggleDarkTheme = onToggleDarkTheme,
            onToggleNotifAnnouncements = onToggleNotifAnnouncements,
            onToggleNotifTeamChat = onToggleNotifTeamChat,
            onToggleNotifActivity = onToggleNotifActivity,
            onConfirmIdentity = onConfirmIdentity,
            onAvatarError = onAvatarError,
            onLinkCopied = onLinkCopied,
            onOpenCoachPanel = onOpenCoachPanel,
            onToggleAdminDemoMode = onToggleAdminDemoMode,
            onOpenAdminConsole = onOpenAdminConsole,
            onOpenAdminTab = onOpenAdminTab,
            onOpenJlWallet = onOpenJlWallet,
            onSaveLinkedPhone = onSaveLinkedPhone,
            onToggleDisplayModePaused = onToggleDisplayModePaused,
            onOpenTerms = onOpenTerms,
            onAskProfileAi = onAskProfileAi,
            onSignOutAllDevices = onSignOutAllDevices,
            onRequestProfileVerification = onRequestProfileVerification,
            onAdminSaveRole = onAdminSaveRole,
            onAdminSaveBlueBadge = onAdminSaveBlueBadge,
            onAdminSaveFeatureOverrides = onAdminSaveFeatureOverrides,
            onTogglePrivateAccount = onTogglePrivateAccount,
            onToggleVisitorLog = onToggleVisitorLog,
            onToggleLuxuryEffects = onToggleLuxuryEffects,
            onOpenVisitorsDialog = { showVisitorsDialog = true },
            onToggleAvatar3dMode = onToggleAvatar3dMode,
            onChangeMediaQuality = onChangeMediaQuality,
            onChangeStartTab = onChangeStartTab,
            onToggleVipFrame = onToggleVipFrame,
            onToggleActivityIndicator = onToggleActivityIndicator,
            onOpenInAppThemes = onOpenInAppThemes,
            onOpenRemoteController = onOpenRemoteController,
            onOpenLiveGames = onOpenLiveGames,
            onOpenFourDraws = onOpenFourDraws,
            onOpenTeamsCommandCenter = onOpenTeamsCommandCenter,
            onSignOut = {
                showSettingsScreen = false
                onSignOut()
            },
            onDismiss = { showSettingsScreen = false }
        )
    }

    if (showAccountSwitcher) {
        AccountSwitcherDialog(
            language = selectedLanguage,
            currentUserId = currentUserId,
            accounts = savedAccounts,
            onSwitchAccount = { entry ->
                showAccountSwitcher = false
                showSettingsScreen = false
                onSwitchAccount(entry)
            },
            onAddAccount = {
                showAccountSwitcher = false
                showSettingsScreen = false
                onAddAccount()
            },
            onRemoveAccount = onRemoveSavedAccount,
            onDismiss = { showAccountSwitcher = false }
        )
    }

    if (showShareDialog) {
        ProfileShareDialog(profile = profile, onLinkCopied = { onLinkCopied(strings.linkCopied) }, onDismiss = { showShareDialog = false })
    }

    if (showPrShareDialog && isAthleteAccount) {
        val records = listOfNotNull(
            profile.best100m?.takeIf { it.isNotBlank() }?.let { strings.best100mLabel to it },
            profile.best200m?.takeIf { it.isNotBlank() }?.let { strings.best200mLabel to it },
            profile.best400m?.takeIf { it.isNotBlank() }?.let { strings.best400mLabel to it },
            profile.bestLongJump?.takeIf { it.isNotBlank() }?.let { strings.bestLongJumpLabel to it }
        )
        com.example.ui.components.AthletePrShareDialog(
            profile = profile,
            specialtyLabel = strings.disciplineLabel(TrackDiscipline.fromKey(profile.specialty)),
            records = records,
            strings = chatSessionStrings,
            cancelLabel = strings.cancel,
            onShareAsStory = { b64, caption ->
                onSharePrCardAsStory?.invoke(b64, caption)
            },
            onShareAsReel = { caption ->
                onSharePrCardAsReel?.invoke(caption)
            },
            onDismiss = { showPrShareDialog = false }
        )
    }

    if (showFollowersDialog) {
        FollowersAndRequestsDialog(
            s = svStrings,
            title = "${svStrings.followersStat} (${followersList.size})",
            followers = followersList,
            followingProfiles = null,
            pendingRequests = followRequests,
            onRespondRequest = onRespondFollowRequest,
            onDismiss = { showFollowersDialog = false }
        )
    }

    if (showFollowingDialog) {
        FollowersAndRequestsDialog(
            s = svStrings,
            title = "${svStrings.followingStat} ($followingCount)",
            followers = null,
            followingProfiles = followingProfiles,
            pendingRequests = emptyList(),
            onRespondRequest = { _, _ -> },
            onDismiss = { showFollowingDialog = false }
        )
    }

    if (showVisitorsDialog) {
        ProfileVisitorsDialog(
            s = svStrings,
            visitors = profileVisitors,
            visitorLogEnabled = profile.visitorLogEnabled,
            onClearLog = onClearVisitorLog,
            onDismiss = { showVisitorsDialog = false }
        )
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(strings.newFolder) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { if (it.length <= 40) folderName = it },
                    label = { Text(strings.folderNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_folder_name_input")
                )
            },
            confirmButton = {
                Button(onClick = { onCreateSavedFolder(folderName.trim()); showNewFolderDialog = false }, enabled = folderName.trim().isNotBlank()) {
                    Text(strings.save)
                }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text(strings.cancel) } }
        )
    }

    folderAssignPost?.let { post ->
        val currentFolderId = savedFolderMap[post.id].orEmpty()
        AlertDialog(
            onDismissRequest = { folderAssignPost = null },
            title = { Text(strings.moveToFolderTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onAssignSavedPostFolder(post.id, ""); folderAssignPost = null }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text(strings.removeFromFolder)
                    }
                    savedFolders.forEach { folder ->
                        val isAssigned = folder.id == currentFolderId
                        Surface(
                            onClick = { onAssignSavedPostFolder(post.id, folder.id); folderAssignPost = null },
                            color = if (isAssigned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(folder.name, fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    TextButton(onClick = { folderAssignPost = null; showNewFolderDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.newFolder)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { folderAssignPost = null }) { Text(strings.close) } }
        )
    }

    if (showEditDialog) {
        var displayName by remember(profile) { mutableStateOf(profile.displayName) }
        var handle by remember(profile) { mutableStateOf(profile.handle) }
        var bio by remember(profile) { mutableStateOf(profile.bio) }
        var selectedSportKey by remember(profile) { mutableStateOf(profile.specialty.trim()) }
        var avatarPreset by remember(profile) { mutableStateOf(profile.avatarPreset) }
        var best100m by remember(profile) { mutableStateOf(profile.best100m.orEmpty()) }
        var best200m by remember(profile) { mutableStateOf(profile.best200m.orEmpty()) }
        var best400m by remember(profile) { mutableStateOf(profile.best400m.orEmpty()) }
        var bestLongJump by remember(profile) { mutableStateOf(profile.bestLongJump.orEmpty()) }
        var selectedGender by remember(profile) { mutableStateOf(AthleteGender.fromKey(profile.gender)) }
        var selectedBirthDate by remember(profile) { mutableStateOf(profile.birthDate) }
        var selectedBirthYear by remember(profile) { mutableStateOf(profile.birthYear) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editProfile) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isProcessingAvatar && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_change_avatar_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.changePhoto)
                    }
                    Text(strings.hdAvatarHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("flame", "gold", "teal", "navy").forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .clickable { avatarPreset = preset }
                                    .border(width = if (avatarPreset == preset) 3.dp else 0.dp, color = ProfileOrange, shape = RoundedCornerShape(99.dp))
                                    .padding(2.dp)
                            ) {
                                AthleteAvatar(name = displayName.ifBlank { "J" }, avatarPreset = preset, size = 38.dp)
                            }
                        }
                    }
                    OutlinedTextField(value = displayName, onValueChange = { if (it.length <= 60) displayName = it }, label = { Text(strings.displayNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = handle, onValueChange = { if (it.length <= 32) handle = it }, label = { Text(strings.handleLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bio, onValueChange = { if (it.length <= 220) bio = it }, label = { Text(if (showSportsStats) strings.bioLabel else rbacStrings.bioSimpleLabel) }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Text(
                        text = com.example.data.RoleExperienceConfig.trainingSportFieldLabel(selectedLanguage),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(com.example.data.RoleExperienceConfig.trainingSportOptions, key = { it.key.ifBlank { "none" } }) { opt ->
                            FilterChip(
                                selected = selectedSportKey.equals(opt.key, ignoreCase = true),
                                onClick = { selectedSportKey = opt.key },
                                label = { Text(opt.label(selectedLanguage)) },
                                modifier = Modifier.testTag("edit_sport_${opt.key.ifBlank { "none" }.lowercase()}")
                            )
                        }
                    }
                    Text(strings.genderLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    GenderSelectorRow(selected = selectedGender, maleLabel = strings.genderMale, femaleLabel = strings.genderFemale, onSelect = { selectedGender = it }, modifier = Modifier.fillMaxWidth())
                    com.example.ui.components.BirthDateSelectorRow(
                        selectedBirthDateIso = selectedBirthDate,
                        fallbackBirthYear = selectedBirthYear,
                        language = selectedLanguage,
                        onBirthDateChanged = { iso, year, _ ->
                            selectedBirthDate = iso
                            selectedBirthYear = year
                        },
                        testTagPrefix = "profile_birth_date"
                    )
                    if (showSportsStats) {
                        Text(strings.personalBests, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = best100m, onValueChange = { if (it.length <= 20) best100m = it }, label = { Text(strings.best100mLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = best200m, onValueChange = { if (it.length <= 20) best200m = it }, label = { Text(strings.best200mLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = best400m, onValueChange = { if (it.length <= 20) best400m = it }, label = { Text(strings.best400mLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = bestLongJump, onValueChange = { if (it.length <= 20) bestLongJump = it }, label = { Text(strings.bestLongJumpLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(displayName, handle, bio, selectedSportKey, avatarPreset, best100m, best200m, best400m, bestLongJump, selectedGender, selectedBirthDate)
                    showEditDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = BarlowCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9EA5B4),
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileInfoRow(
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9EA5B4)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
