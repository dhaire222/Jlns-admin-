package com.example

import android.content.Context
import android.content.Intent
import com.example.data.safePublicDisplayName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountStatus
import com.example.data.AdminRepository
import com.example.data.AthleteProfile
import com.example.data.EconomyRepository
import com.example.data.FeatureKey
import com.example.data.JlsnRepository
import com.example.data.JlsnRole
import com.example.data.ProfileVerificationStatus
import com.example.data.TeamOpsRepository
import com.example.data.UiState
import com.example.data.authStateFlow
import com.example.data.isFeatureVisible
import com.example.data.safePublicDisplayName
import com.example.data.safePublicHandle
import com.example.data.signOut
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.PreferencesRepository
import com.example.localization.adminStringsFor
import com.example.localization.economyStringsFor
import com.example.localization.rbacStringsFor
import com.example.localization.reelsAndDhaivStringsFor
import com.example.localization.stringsFor
import com.example.localization.teamOpsStringsFor
import com.example.ui.components.JlsnAppLogo
import com.example.ui.components.JlsnWordmark
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClubEventsScreen
import com.example.ui.screens.CoachPanelScreen
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.JlWalletScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.StoryViewerOverlay
import com.example.ui.screens.SuspendedAccountScreen
import com.example.ui.screens.admin.AdminConsoleScreen
import com.example.ui.theme.HeartRed
import com.example.ui.theme.JlsnTrackTheme
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.EconomyViewModel
import com.example.viewmodel.JlsnViewModel
import com.example.viewmodel.TeamOpsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

enum class JlsnTab(val tag: String) {
    FEED("nav_feed"),
    EXPLORE("nav_explore"),
    CREATE("nav_create"),
    CARDS("nav_cards"),
    EVENTS("nav_events"),
    PROFILE("nav_profile")
}

private fun resolveFirestoreSafe(context: Context): Result<FirebaseFirestore> {
    return try {
        val appCtx = context.applicationContext ?: context
        if (!ensureFirebaseInitialized(appCtx)) {
            return Result.failure(
                IllegalStateException(lastFirebaseInitError ?: "Firebase is not initialized.")
            )
        }
        val dbId = appCtx.getString(R.string.firestore_database_id).trim()
        if (dbId.isBlank() || dbId == "(default)") {
            return Result.failure(
                IllegalStateException("Missing firestore_database_id configuration.")
            )
        }
        Result.success(FirebaseFirestore.getInstance(dbId))
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

class MainActivity : ComponentActivity() {
    private val prefs by lazy { PreferencesRepository(applicationContext) }
    private var pendingProfileShareId by mutableStateOf<String?>(null)
    private var pendingChatPeerUid by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingProfileShareId = com.example.data.ProfileLinkConfig.extractShareIdFromIntent(intent)
        pendingChatPeerUid = NotificationHelper.extractChatPeerUidFromIntent(intent)

        runCatching { CrashReporter.install(this) }
        val initialFirebaseReady = runCatching { ensureFirebaseInitialized(this) }.getOrDefault(false)
        if (initialFirebaseReady) {
            runCatching { configureAppCheck(this, intent) }
        }

        runCatching { enableEdgeToEdge() }
        setContent {
            val scope = rememberCoroutineScope()

            val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.AR)
            val darkPref by prefs.darkThemeFlow.collectAsStateWithLifecycle(initialValue = null)
            val notifAnnouncements by prefs.notifAnnouncementsFlow.collectAsStateWithLifecycle(initialValue = true)
            val notifTeamChat by prefs.notifTeamChatFlow.collectAsStateWithLifecycle(initialValue = true)
            val notifActivity by prefs.notifActivityFlow.collectAsStateWithLifecycle(initialValue = true)
            val adminDemoMode by prefs.adminDemoModeFlow.collectAsStateWithLifecycle(initialValue = false)
            val dataSaverEnabled by prefs.dataSaverFlow.collectAsStateWithLifecycle(initialValue = true)
            val displayModePaused by prefs.displayModePausedFlow.collectAsStateWithLifecycle(initialValue = false)
            val soundConfirmEnabled by prefs.soundConfirmFlow.collectAsStateWithLifecycle(initialValue = false)
            val linkedPhone by prefs.linkedPhoneFlow.collectAsStateWithLifecycle(initialValue = "")
            val phoneVerified by prefs.phoneVerifiedFlow.collectAsStateWithLifecycle(initialValue = false)
            val termsAccepted by prefs.termsAcceptedFlow.collectAsStateWithLifecycle(initialValue = null as Boolean?)
            val deviceSessionId by prefs.deviceSessionIdFlow.collectAsStateWithLifecycle(initialValue = "S-01")
            val sessionsRevokedAtMs by prefs.sessionsRevokedAtMsFlow.collectAsStateWithLifecycle(initialValue = "")
            val apexExpiresMs by prefs.customColorsExpiresAtMsFlow.collectAsStateWithLifecycle(initialValue = 0L)
            val apexFrozen by prefs.customColorsFrozenFlow.collectAsStateWithLifecycle(initialValue = false)
            val apexActiveSlot by prefs.customColorsActiveSlotFlow.collectAsStateWithLifecycle(initialValue = "A")
            val apexPresetAStyle by prefs.presetABubbleStyleFlow.collectAsStateWithLifecycle(initialValue = "TRACK_GOLD")
            val apexPresetBStyle by prefs.presetBBubbleStyleFlow.collectAsStateWithLifecycle(initialValue = "EMBER_OUTLINE")
            val apexPresetAHex by prefs.presetAAccentHexFlow.collectAsStateWithLifecycle(initialValue = "FFB300")
            val apexPresetBHex by prefs.presetBAccentHexFlow.collectAsStateWithLifecycle(initialValue = "FF6A1A")
            val apexBase = remember(
                apexExpiresMs, apexFrozen, apexActiveSlot,
                apexPresetAStyle, apexPresetBStyle, apexPresetAHex, apexPresetBHex
            ) {
                com.example.ui.components.ApexCustomizationState(
                    expiresAtMs = apexExpiresMs,
                    frozen = apexFrozen,
                    activeSlot = apexActiveSlot,
                    presetABubbleStyle = apexPresetAStyle,
                    presetBBubbleStyle = apexPresetBStyle,
                    presetAAccentHex = apexPresetAHex,
                    presetBAccentHex = apexPresetBHex
                )
            }
            val useDark = darkPref ?: isSystemInDarkTheme()
            val strings = remember(language) { stringsFor(language) }

            var lastCrash by remember {
                mutableStateOf(runCatching { CrashReporter.readLastCrash(this@MainActivity) }.getOrNull().orEmpty())
            }

            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalLayoutDirection provides language.layoutDirection
            ) {
                JlsnTrackTheme(darkTheme = useDark) {
                    if (lastCrash.isNotBlank()) {
                        val crashTitle = when (language) {
                            AppLanguage.AR -> "سجل آخر خطأ"
                            AppLanguage.FR -> "Rapport du dernier incident"
                            AppLanguage.EN -> "Last Crash Report"
                        }
                        val crashButton = when (language) {
                            AppLanguage.AR -> "مسح والمتابعة"
                            AppLanguage.FR -> "Effacer et continuer"
                            AppLanguage.EN -> "Clear & Continue"
                        }
                        AlertDialog(
                            onDismissRequest = {
                                CrashReporter.clearLastCrash(this@MainActivity)
                                lastCrash = ""
                            },
                            title = { Text(crashTitle) },
                            text = { Text(lastCrash.take(2500)) },
                            confirmButton = {
                                TextButton(onClick = {
                                    CrashReporter.clearLastCrash(this@MainActivity)
                                    lastCrash = ""
                                }) {
                                    Text(crashButton)
                                }
                            }
                        )
                    }

                    AppNavigation(
                        firebaseInitiallyReady = initialFirebaseReady,
                        selectedLanguage = language,
                        isDarkTheme = useDark,
                        notifAnnouncements = notifAnnouncements,
                        notifTeamChat = notifTeamChat,
                        notifActivity = notifActivity,
                        adminDemoMode = adminDemoMode,
                        dataSaverEnabled = dataSaverEnabled,
                        displayModePaused = displayModePaused,
                        soundConfirmEnabled = soundConfirmEnabled,
                        linkedPhone = linkedPhone,
                        phoneVerified = phoneVerified,
                        onSelectLanguage = { lang -> scope.launch { prefs.setLanguage(lang) } },
                        onToggleDarkTheme = { dark -> scope.launch { prefs.setDarkTheme(dark) } },
                        onToggleNotifAnnouncements = { en -> scope.launch { prefs.setNotifAnnouncements(en) } },
                        onToggleNotifTeamChat = { en -> scope.launch { prefs.setNotifTeamChat(en) } },
                        onToggleNotifActivity = { en -> scope.launch { prefs.setNotifActivity(en) } },
                        onToggleAdminDemoMode = { en -> scope.launch { prefs.setAdminDemoMode(en) } },
                        onToggleDataSaver = { en -> scope.launch { prefs.setDataSaver(en) } },
                        onToggleDisplayModePaused = { en -> scope.launch { prefs.setDisplayModePaused(en) } },
                        onToggleSoundConfirm = { en -> scope.launch { prefs.setSoundConfirm(en) } },
                        onSaveLinkedPhone = { phone, ver -> scope.launch { prefs.setLinkedPhone(phone, ver) } },
                        termsAccepted = termsAccepted,
                        deviceSessionId = deviceSessionId,
                        sessionsRevokedAtMs = sessionsRevokedAtMs,
                        onAcceptTerms = { scope.launch { prefs.setTermsAccepted(true) } },
                        onRevokeSessionsLocal = { scope.launch { prefs.revokeAllLocalSessions() } },
                        apexCustomizationBase = apexBase,
                        onSwitchApexSlot = { slot -> scope.launch { prefs.setCustomColorsActiveSlot(slot) } },
                        onSaveApexPreset = { slot, style, hex -> scope.launch { prefs.saveApexPreset(slot, style, hex) } },
                        onUpdateApexExpiry = { ms -> scope.launch { prefs.setCustomColorsExpiry(ms) } },
                        onUpdateApexFrozen = { fr -> scope.launch { prefs.setCustomColorsFrozen(fr) } },
                        pendingShareId = pendingProfileShareId,
                        onConsumePendingShareId = { pendingProfileShareId = null },
                        pendingChatPeerUid = pendingChatPeerUid,
                        onConsumePendingChatPeerUid = { pendingChatPeerUid = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.example.data.ProfileLinkConfig.extractShareIdFromIntent(intent)?.let { shareId ->
            pendingProfileShareId = shareId
        }
        NotificationHelper.extractChatPeerUidFromIntent(intent)?.let { peerUid ->
            pendingChatPeerUid = peerUid
        }
    }
}

@Composable
private fun AppNavigation(
    firebaseInitiallyReady: Boolean,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    notifAnnouncements: Boolean,
    notifTeamChat: Boolean,
    notifActivity: Boolean,
    adminDemoMode: Boolean,
    dataSaverEnabled: Boolean,
    displayModePaused: Boolean,
    soundConfirmEnabled: Boolean,
    linkedPhone: String,
    phoneVerified: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNotifAnnouncements: (Boolean) -> Unit,
    onToggleNotifTeamChat: (Boolean) -> Unit,
    onToggleNotifActivity: (Boolean) -> Unit,
    onToggleAdminDemoMode: (Boolean) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onToggleDisplayModePaused: (Boolean) -> Unit,
    onToggleSoundConfirm: (Boolean) -> Unit,
    onSaveLinkedPhone: (String, Boolean) -> Unit,
    termsAccepted: Boolean? = null,
    deviceSessionId: String = "S-01",
    sessionsRevokedAtMs: String = "",
    onAcceptTerms: () -> Unit = {},
    onRevokeSessionsLocal: () -> Unit = {},
    apexCustomizationBase: com.example.ui.components.ApexCustomizationState = com.example.ui.components.ApexCustomizationState(),
    onSwitchApexSlot: (String) -> Unit = {},
    onSaveApexPreset: (String, String, String) -> Unit = { _, _, _ -> },
    onUpdateApexExpiry: (Long) -> Unit = {},
    onUpdateApexFrozen: (Boolean) -> Unit = {},
    pendingShareId: String? = null,
    onConsumePendingShareId: () -> Unit = {},
    pendingChatPeerUid: String? = null,
    onConsumePendingChatPeerUid: () -> Unit = {}
) {
    val navContext = LocalContext.current
    var retryKey by remember { mutableIntStateOf(0) }
    var runtimeStartupError by remember { mutableStateOf<String?>(null) }

    val authResult = remember(firebaseInitiallyReady, retryKey) {
        try {
            val ready = firebaseInitiallyReady || ensureFirebaseInitialized(navContext)
            if (!ready) {
                Result.failure<FirebaseAuth>(
                    IllegalStateException(lastFirebaseInitError ?: "Firebase failed to initialize.")
                )
            } else {
                val instance = Firebase.auth
                // Probe currentUser inside try/catch to catch misconfigured Auth early.
                instance.currentUser
                Result.success(instance)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
    val auth = authResult.getOrNull()
    val authInitError = runtimeStartupError ?: authResult.exceptionOrNull()?.let {
        it.localizedMessage?.take(160) ?: it::class.java.simpleName
    }
    if (auth == null) {
        StartupRecoveryScreen(
            selectedLanguage = selectedLanguage,
            errorDetail = authInitError,
            onRetry = {
                runtimeStartupError = null
                runCatching {
                    if (ensureFirebaseInitialized(navContext)) {
                        configureAppCheck(navContext)
                    }
                }
                retryKey++
            }
        )
        return
    }
    val safeAuthFlow = remember(auth) {
        auth.authStateFlow().catch { t ->
            runtimeStartupError = t.localizedMessage?.take(160) ?: t::class.java.simpleName
            emit(null)
        }
    }
    val initialUser = remember(auth) { runCatching { auth.currentUser }.getOrNull() }
    val currentUser by safeAuthFlow.collectAsStateWithLifecycle(initialValue = initialUser)
    val user = currentUser
    var pendingJoinAsAthlete by remember { mutableStateOf(false) }
    var pendingSignupMeta by remember { mutableStateOf<com.example.data.PendingSignupMeta?>(null) }
    var authSessionNonce by remember { mutableIntStateOf(0) }
    var skipAutoSignInOnAuth by remember { mutableStateOf(false) }
    var prefillAuthEmail by remember { mutableStateOf("") }
    val multiAccountStore = remember(navContext) { com.example.data.MultiAccountStore(navContext) }
    var savedAccounts by remember { mutableStateOf(multiAccountStore.listAccounts()) }

    if (user == null) {
        val authCtx = LocalContext.current
        val authScope = rememberCoroutineScope()
        val authPrefs = remember(authCtx) { PreferencesRepository(authCtx.applicationContext) }
        AuthScreen(
            selectedLanguage = selectedLanguage,
            onSelectLanguage = onSelectLanguage,
            onAuthSuccess = { meta ->
                pendingJoinAsAthlete = meta.requestJoinAsAthlete
                pendingSignupMeta = meta
                skipAutoSignInOnAuth = false
                prefillAuthEmail = ""
                authSessionNonce++
            },
            onReferralCodeSubmitted = { code ->
                authScope.launch { authPrefs.setPendingReferralCode(code) }
            },
            skipAutoSignIn = skipAutoSignInOnAuth,
            prefillIdentifier = prefillAuthEmail,
            savedAccounts = savedAccounts
        )
    } else {
        val firestoreResult = remember(navContext, user.uid, retryKey) {
            resolveFirestoreSafe(navContext)
        }
        val firestoreDb = firestoreResult.getOrNull()
        if (firestoreDb == null) {
            StartupRecoveryScreen(
                selectedLanguage = selectedLanguage,
                errorDetail = firestoreResult.exceptionOrNull()?.let {
                    it.localizedMessage?.take(160) ?: it::class.java.simpleName
                },
                onRetry = {
                    runtimeStartupError = null
                    runCatching {
                        if (ensureFirebaseInitialized(navContext)) {
                            configureAppCheck(navContext)
                        }
                    }
                    retryKey++
                }
            )
            return
        }
        key(user.uid, authSessionNonce) {
            JlsnAuthenticatedShell(
                currentUserId = user.uid,
                firebaseAuth = auth,
                firestoreDb = firestoreDb,
                selectedLanguage = selectedLanguage,
                isDarkTheme = isDarkTheme,
                notifAnnouncements = notifAnnouncements,
                notifTeamChat = notifTeamChat,
                notifActivity = notifActivity,
                adminDemoMode = BuildConfig.DEBUG && adminDemoMode,
                initialRequestJoinAsAthlete = pendingJoinAsAthlete,
                onConsumeJoinRequestFlag = { pendingJoinAsAthlete = false },
                pendingSignupMeta = pendingSignupMeta,
                onConsumeSignupMeta = { pendingSignupMeta = null },
                dataSaverEnabled = dataSaverEnabled,
                displayModePaused = displayModePaused,
                soundConfirmEnabled = soundConfirmEnabled,
                linkedPhone = linkedPhone,
                phoneVerified = phoneVerified,
                onSelectLanguage = onSelectLanguage,
                onToggleDarkTheme = onToggleDarkTheme,
                onToggleNotifAnnouncements = onToggleNotifAnnouncements,
                onToggleNotifTeamChat = onToggleNotifTeamChat,
                onToggleNotifActivity = onToggleNotifActivity,
                onToggleAdminDemoMode = onToggleAdminDemoMode,
                onToggleDataSaver = onToggleDataSaver,
                onToggleDisplayModePaused = onToggleDisplayModePaused,
                onToggleSoundConfirm = onToggleSoundConfirm,
                onSaveLinkedPhone = onSaveLinkedPhone,
                termsAccepted = termsAccepted,
                deviceSessionId = deviceSessionId,
                sessionsRevokedAtMs = sessionsRevokedAtMs,
                onAcceptTerms = onAcceptTerms,
                onRevokeSessionsLocal = onRevokeSessionsLocal,
                apexCustomizationBase = apexCustomizationBase,
                onSwitchApexSlot = onSwitchApexSlot,
                onSaveApexPreset = onSaveApexPreset,
                onUpdateApexExpiry = onUpdateApexExpiry,
                onUpdateApexFrozen = onUpdateApexFrozen,
                sessionNonce = authSessionNonce,
                savedAccounts = savedAccounts,
                onSavedAccountsChanged = { savedAccounts = it },
                onPrepareAccountSwitch = { email, skipAuto ->
                    com.example.data.MultiAccountStore.clearActiveSessionCaches(navContext)
                    prefillAuthEmail = email
                    skipAutoSignInOnAuth = skipAuto
                    authSessionNonce++
                },
                pendingShareId = pendingShareId,
                onConsumePendingShareId = onConsumePendingShareId,
                pendingChatPeerUid = pendingChatPeerUid,
                onConsumePendingChatPeerUid = onConsumePendingChatPeerUid
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JlsnAuthenticatedShell(
    currentUserId: String,
    firebaseAuth: FirebaseAuth,
    firestoreDb: FirebaseFirestore,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    notifAnnouncements: Boolean,
    notifTeamChat: Boolean,
    notifActivity: Boolean,
    adminDemoMode: Boolean,
    initialRequestJoinAsAthlete: Boolean = false,
    onConsumeJoinRequestFlag: () -> Unit = {},
    pendingSignupMeta: com.example.data.PendingSignupMeta? = null,
    onConsumeSignupMeta: () -> Unit = {},
    dataSaverEnabled: Boolean,
    displayModePaused: Boolean,
    soundConfirmEnabled: Boolean,
    linkedPhone: String,
    phoneVerified: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNotifAnnouncements: (Boolean) -> Unit,
    onToggleNotifTeamChat: (Boolean) -> Unit,
    onToggleNotifActivity: (Boolean) -> Unit,
    onToggleAdminDemoMode: (Boolean) -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onToggleDisplayModePaused: (Boolean) -> Unit,
    onToggleSoundConfirm: (Boolean) -> Unit,
    onSaveLinkedPhone: (String, Boolean) -> Unit,
    termsAccepted: Boolean? = null,
    deviceSessionId: String = "S-01",
    sessionsRevokedAtMs: String = "",
    onAcceptTerms: () -> Unit = {},
    onRevokeSessionsLocal: () -> Unit = {},
    apexCustomizationBase: com.example.ui.components.ApexCustomizationState = com.example.ui.components.ApexCustomizationState(),
    onSwitchApexSlot: (String) -> Unit = {},
    onSaveApexPreset: (String, String, String) -> Unit = { _, _, _ -> },
    onUpdateApexExpiry: (Long) -> Unit = {},
    onUpdateApexFrozen: (Boolean) -> Unit = {},
    sessionNonce: Int = 0,
    savedAccounts: List<com.example.data.SavedAccountEntry> = emptyList(),
    onSavedAccountsChanged: (List<com.example.data.SavedAccountEntry>) -> Unit = {},
    onPrepareAccountSwitch: (prefillEmail: String, skipAutoSignIn: Boolean) -> Unit = { _, _ -> },
    pendingShareId: String? = null,
    onConsumePendingShareId: () -> Unit = {},
    pendingChatPeerUid: String? = null,
    onConsumePendingChatPeerUid: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val adminStrings = remember(selectedLanguage) { adminStringsFor(selectedLanguage) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    val jpPrefs = remember(context) { PreferencesRepository(context.applicationContext) }
    val jpStrings = remember(selectedLanguage) { com.example.localization.jlnsPlusStringsFor(selectedLanguage) }
    val jpGhostStory by jpPrefs.jlnsPlusGhostStoryFlow.collectAsStateWithLifecycle(initialValue = false)
    val jpGhostChat by jpPrefs.jlnsPlusGhostChatFlow.collectAsStateWithLifecycle(initialValue = false)
    val jpStoryFont by jpPrefs.jlnsPlusStoryFontFlow.collectAsStateWithLifecycle(initialValue = "DEFAULT")
    val jpBioFont by jpPrefs.jlnsPlusBioFontFlow.collectAsStateWithLifecycle(initialValue = "DEFAULT")
    val jpChatFont by jpPrefs.jlnsPlusChatFontFlow.collectAsStateWithLifecycle(initialValue = "DEFAULT")
    val jpAppIconKey by jpPrefs.jlnsPlusAppIconFlow.collectAsStateWithLifecycle(initialValue = "DEFAULT")
    val jpBadgeIconKey by jpPrefs.kairoBadgeIconFlow.collectAsStateWithLifecycle(initialValue = "NONE")
    val jpTextColorKey by jpPrefs.kairoTextColorFlow.collectAsStateWithLifecycle(initialValue = "DEFAULT")
    val jpPostColorsMap by jpPrefs.kairoPostColorsMapFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val jpLocalExpiryMs by jpPrefs.jlnsPlusLocalExpiresAtMsFlow.collectAsStateWithLifecycle(initialValue = 0L)
    val jpLocalFrozen by jpPrefs.jlnsPlusLocalFrozenFlow.collectAsStateWithLifecycle(initialValue = false)
    val avatar3dEnabledPref by jpPrefs.avatar3dEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val mediaQualityPref by jpPrefs.mediaQualityFlow.collectAsStateWithLifecycle(initialValue = "STANDARD")
    val startTabPref by jpPrefs.startTabFlow.collectAsStateWithLifecycle(initialValue = "FEED")
    val vipFrameEnabledPref by jpPrefs.vipFrameEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val storyNotesRaw by jpPrefs.storyNotesRawFlow.collectAsStateWithLifecycle(initialValue = "")
    val chatWallpapersRaw by jpPrefs.chatWallpapersRawFlow.collectAsStateWithLifecycle(initialValue = "")
    val mutedUids by jpPrefs.mutedUidsFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val blockedUids by jpPrefs.blockedUidsFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val pinnedMessagesRaw by jpPrefs.pinnedMessagesRawFlow.collectAsStateWithLifecycle(initialValue = "")
    val mutedUntilRaw by jpPrefs.mutedUntilRawFlow.collectAsStateWithLifecycle(initialValue = "")
    val deletedMsgIds by jpPrefs.deletedMsgIdsFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val registeredSessionsRaw by jpPrefs.registeredSessionsRawFlow.collectAsStateWithLifecycle(initialValue = "")
    val pinnedMessagesMap = remember(pinnedMessagesRaw) { com.example.data.ChatStickyCodec.decodePinnedMap(pinnedMessagesRaw) }
    val mutedUntilMap = remember(mutedUntilRaw) { com.example.data.ChatStickyCodec.decodeMuteMap(mutedUntilRaw) }
    val registeredSessions = remember(registeredSessionsRaw, deviceSessionId) {
        com.example.data.ChatStickyCodec.decodeSessions(registeredSessionsRaw, deviceSessionId)
    }
    LaunchedEffect(deviceSessionId) {
        jpPrefs.ensureCurrentSessionRegistered(deviceSessionId)
    }
    val chatSessionStrings = remember(selectedLanguage) { com.example.localization.chatAndSessionStringsFor(selectedLanguage) }
    val activeInAppThemePref by jpPrefs.activeInAppThemeFlow.collectAsStateWithLifecycle(initialValue = "DEFAULT")
    val ownedInAppThemesPref by jpPrefs.ownedInAppThemesFlow.collectAsStateWithLifecycle(initialValue = setOf("DEFAULT"))
    val liveGamesEnabledPref by jpPrefs.liveGamesEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val customBadgesRawPref by jpPrefs.customBadgesRawFlow.collectAsStateWithLifecycle(initialValue = "")
    val activityIndicatorEnabledPref by jpPrefs.activityIndicatorEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val teamsCommandStateRawPref by jpPrefs.teamsCommandStateRawFlow.collectAsStateWithLifecycle(initialValue = "")
    val teamsCommandState = remember(teamsCommandStateRawPref) {
        com.example.data.TeamsStoreCodec.decode(teamsCommandStateRawPref)
    }
    val closedTeamIds = remember(teamsCommandState.teams) {
        teamsCommandState.teams.filter { it.isTeamClosed }.map { it.teamId }.toSet()
    }
    val officialBadges = remember(customBadgesRawPref) { com.example.data.ExpandedStoreCodec.decodeBadges(customBadgesRawPref) }
    val activeInAppTheme = remember(activeInAppThemePref) { com.example.data.InAppThemePreset.fromKey(activeInAppThemePref) }
    val hxStrings = remember(selectedLanguage) { com.example.localization.expandedHubStringsFor(selectedLanguage) }
    val storyNotes = remember(storyNotesRaw) { com.example.data.StickyStoreCodec.decodeNotes(storyNotesRaw) }
    val chatWallpapers = remember(chatWallpapersRaw) { com.example.data.StickyStoreCodec.decodeStringMap(chatWallpapersRaw) }
    val pxStrings = remember(selectedLanguage) { com.example.localization.profileExperienceStringsFor(selectedLanguage) }

    val viewModel: JlsnViewModel = viewModel(
        key = "${currentUserId}_$sessionNonce",
        factory = viewModelFactory {
            initializer {
                JlsnViewModel(
                    repository = JlsnRepository(firestoreDb, firebaseAuth),
                    currentUserId = currentUserId,
                    initialLanguage = selectedLanguage
                )
            }
        }
    )

    val adminViewModel: AdminViewModel = viewModel(
        key = "${currentUserId}_admin_$sessionNonce",
        factory = viewModelFactory {
            initializer {
                AdminViewModel(
                    adminRepo = AdminRepository(firestoreDb, firebaseAuth),
                    currentUserId = currentUserId,
                    isRootCoachEmail = viewModel.isEligibleCoachEmail
                )
            }
        }
    )

    val teamOpsViewModel: TeamOpsViewModel = viewModel(
        key = "${currentUserId}_ops_$sessionNonce",
        factory = viewModelFactory {
            initializer {
                TeamOpsViewModel(repo = TeamOpsRepository(firestoreDb, firebaseAuth))
            }
        }
    )
    val opsStrings = remember(selectedLanguage) { teamOpsStringsFor(selectedLanguage) }
    val economyStrings = remember(selectedLanguage) { economyStringsFor(selectedLanguage) }
    val reelsStrings = remember(selectedLanguage) { reelsAndDhaivStringsFor(selectedLanguage) }
    val finalPkgStrings = remember(selectedLanguage) { com.example.localization.finalPackageStringsFor(selectedLanguage) }
    val isOnline = com.example.ui.components.rememberIsOnline()
    val profileAiRepo = remember { com.example.data.ProfileAiRepository() }

    val economyViewModel: EconomyViewModel = viewModel(
        key = "${currentUserId}_economy_$sessionNonce",
        factory = viewModelFactory {
            initializer {
                EconomyViewModel(
                    repo = EconomyRepository(firestoreDb),
                    currentUserId = currentUserId,
                    isJlnsAdmin = viewModel.isEligibleCoachEmail,
                    firebaseProjectId = firestoreDb.app.options.projectId.orEmpty()
                )
            }
        }
    )

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val athletesState by viewModel.athletesState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val savedFolders by viewModel.savedFoldersState.collectAsStateWithLifecycle()
    val savedFolderMap by viewModel.savedFolderMap.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val coachesState by viewModel.coachesState.collectAsStateWithLifecycle()
    val myPrivateVerification by viewModel.myCoachPrivateVerification.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val trainingPlansState by viewModel.trainingPlansState.collectAsStateWithLifecycle()
    val teamChatState by viewModel.teamChatState.collectAsStateWithLifecycle()
    val myJoinRequest by viewModel.myJoinRequest.collectAsStateWithLifecycle()
    val joinRequests by viewModel.joinRequestsState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeChatPeerUid by viewModel.activeChatPeerUid.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val activeCommentPostId by viewModel.activeCommentPostId.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val athletes = (athletesState as? UiState.Success)?.data.orEmpty()
    val athletesMap = remember(athletes) {
        athletes.associateBy { it.userId.ifBlank { it.id } }
    }
    val isProfileLoading = (athletesState is UiState.Loading) ||
        (athletesState is UiState.Success && !athletesMap.containsKey(currentUserId) && athletes.isEmpty())
    val currentAthlete = athletesMap[currentUserId]
        ?: AthleteProfile(id = currentUserId, userId = currentUserId, displayName = "", handle = "", bio = "", specialty = "")

    LaunchedEffect(currentUserId, currentAthlete.displayName, currentAthlete.handle, currentAthlete.avatarPreset) {
        val fbUser = firebaseAuth.currentUser
        val provider = if (fbUser?.providerData?.any { it.providerId == "google.com" } == true) "google" else "password"
        val updated = com.example.data.MultiAccountStore(context).recordAccount(
            com.example.data.SavedAccountEntry(
                uid = currentUserId,
                email = fbUser?.email.orEmpty().ifBlank { currentAthlete.email },
                displayName = currentAthlete.safePublicDisplayName(""),
                handle = currentAthlete.safePublicHandle(""),
                avatarPreset = currentAthlete.avatarPreset.ifBlank { "flame" },
                provider = provider,
                lastActiveMs = System.currentTimeMillis()
            )
        )
        onSavedAccountsChanged(updated)
    }

    val coaches = (coachesState as? UiState.Success)?.data.orEmpty()
    val coachUids = remember(coaches) {
        coaches.map { it.userId.ifBlank { it.id } }.toSet()
    }
    val myCoachDoc = remember(coaches, currentUserId) {
        coaches.firstOrNull { it.userId == currentUserId || it.id == currentUserId }
    }
    val isVerifiedCoach = myCoachDoc != null
    val isEligibleCoachEmail = viewModel.isEligibleCoachEmail

    val rolesMap by adminViewModel.rolesMap.collectAsStateWithLifecycle()
    val currentUserRole by adminViewModel.currentUserRole.collectAsStateWithLifecycle()
    val verificationRequests by adminViewModel.verificationRequests.collectAsStateWithLifecycle()
    val myVerificationRequest by viewModel.myVerificationRequest.collectAsStateWithLifecycle()
    val reports by adminViewModel.reports.collectAsStateWithLifecycle()
    val auditLogs by adminViewModel.auditLogs.collectAsStateWithLifecycle()
    val readAnnouncementIds by adminViewModel.readAnnouncementIds.collectAsStateWithLifecycle()
    val adminDemoState by adminViewModel.demoState.collectAsStateWithLifecycle()
    val adminToast by adminViewModel.adminToast.collectAsStateWithLifecycle()
    val isAdminBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()
    val rbacStrings = remember(selectedLanguage) { rbacStringsFor(selectedLanguage) }
    val showTeamTab = remember(currentUserRole, currentAthlete.featureOverrides) {
        isFeatureVisible(currentUserRole, currentAthlete.featureOverrides, FeatureKey.TEAM)
    }
    val myVerificationStatus = remember(myVerificationRequest, currentAthlete.profileVerificationStatus) {
        val fromReq = myVerificationRequest?.status
        if (!fromReq.isNullOrBlank()) ProfileVerificationStatus.fromKey(fromReq)
        else ProfileVerificationStatus.fromKey(currentAthlete.profileVerificationStatus)
    }

    val opsEquipment by teamOpsViewModel.equipment.collectAsStateWithLifecycle()
    val opsSchedules by teamOpsViewModel.schedules.collectAsStateWithLifecycle()
    val opsAttendance by teamOpsViewModel.attendance.collectAsStateWithLifecycle()
    val opsSelectedDate by teamOpsViewModel.selectedDateKey.collectAsStateWithLifecycle()
    val opsNotes by teamOpsViewModel.notes.collectAsStateWithLifecycle()
    val opsContacts by teamOpsViewModel.emergencyContacts.collectAsStateWithLifecycle()
    val opsToast by teamOpsViewModel.opsToast.collectAsStateWithLifecycle()

    val isAdminEmail = isEligibleCoachEmail
    val hasLiveAdminAccess = isAdminEmail
    val canOpenAdminConsole = isAdminEmail
    val jlnsAdminUids = remember(rolesMap, isAdminEmail, currentUserId) {
        rolesMap.filterValues { it == JlsnRole.ADMIN }.keys +
            if (isAdminEmail) setOf(currentUserId) else emptySet()
    }

    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val latestAnnouncement = announcements.firstOrNull()

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val allStories = (storiesState as? UiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(JlsnTab.FEED) }
    var startTabApplied by remember { mutableStateOf(false) }
    LaunchedEffect(startTabPref) {
        if (!startTabApplied && startTabPref.isNotBlank()) {
            currentTab = when (startTabPref) {
                "EXPLORE" -> JlsnTab.EXPLORE
                "PROFILE" -> JlsnTab.PROFILE
                else -> JlsnTab.FEED
            }
            startTabApplied = true
        }
    }
    var createInStoryMode by remember { mutableStateOf(false) }
    var activeStoryIndex by remember { mutableStateOf<Int?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val ecoWallet by economyViewModel.wallet.collectAsStateWithLifecycle()
    val ecoBonus by economyViewModel.localBonusBalance.collectAsStateWithLifecycle()
    val ecoRareTokens by economyViewModel.localRareTokens.collectAsStateWithLifecycle()
    val ecoDrawTickets by economyViewModel.localDrawTickets.collectAsStateWithLifecycle()
    val ecoNowMs by economyViewModel.nowMs.collectAsStateWithLifecycle()
    val ecoConfig by economyViewModel.systemConfig.collectAsStateWithLifecycle()
    val ecoRemoteClaims by economyViewModel.remoteClaimedTasks.collectAsStateWithLifecycle()
    val ecoLocalClaims by economyViewModel.localClaimedTasks.collectAsStateWithLifecycle()
    val ecoRemoteReceipts by economyViewModel.transactions.collectAsStateWithLifecycle()
    val ecoLocalReceipts by economyViewModel.localReceipts.collectAsStateWithLifecycle()
    val ecoOwnedItems by economyViewModel.ownedCustomItems.collectAsStateWithLifecycle()
    val ecoLastDraw by economyViewModel.lastDrawResult.collectAsStateWithLifecycle()
    val ecoReels by economyViewModel.reels.collectAsStateWithLifecycle()
    val ecoDeletedReelIds by economyViewModel.deletedReelIds.collectAsStateWithLifecycle()
    val ecoReelUploading by economyViewModel.reelUploading.collectAsStateWithLifecycle()
    val ecoReelUploadProgress by economyViewModel.reelUploadProgress.collectAsStateWithLifecycle()
    val ecoReelUploadError by economyViewModel.reelUploadError.collectAsStateWithLifecycle()
    var focusedReelId by remember { mutableStateOf<String?>(null) }
    var fallbackSharedReel by remember { mutableStateOf<com.example.data.ReelItem?>(null) }
    val ecoLikedReelIds by economyViewModel.likedReelIds.collectAsStateWithLifecycle()
    val ecoCoachInbox by economyViewModel.coachInbox.collectAsStateWithLifecycle()
    val ecoDhaivResult by economyViewModel.dhaivResult.collectAsStateWithLifecycle()
    val ecoDhaivLoading by economyViewModel.dhaivLoading.collectAsStateWithLifecycle()
    val ecoDhaivError by economyViewModel.dhaivError.collectAsStateWithLifecycle()
    val ecoBannerDismissed by economyViewModel.emergencyBannerDismissed.collectAsStateWithLifecycle()
    val ecoToast by economyViewModel.toast.collectAsStateWithLifecycle()

    val ecoSub by economyViewModel.subscription.collectAsStateWithLifecycle()
    val ecoTierOverride by economyViewModel.localActiveTierOverride.collectAsStateWithLifecycle()
    val ecoExpOverride by economyViewModel.localExpiresAtMsOverride.collectAsStateWithLifecycle()
    val ecoJpExpOverride by economyViewModel.localJlnsPlusExpiryOverride.collectAsStateWithLifecycle()
    val ecoJpFrzOverride by economyViewModel.localJlnsPlusFrozenOverride.collectAsStateWithLifecycle()

    val effectiveSubState = remember(
        ecoSub,
        ecoTierOverride,
        ecoExpOverride,
        ecoJpExpOverride,
        ecoJpFrzOverride,
        jpLocalExpiryMs,
        jpLocalFrozen,
        adminDemoMode,
        ecoNowMs
    ) {
        com.example.data.resolveEffectiveSubscriptionState(
            sub = ecoSub,
            tierOverride = ecoTierOverride,
            planExpiryOverrideMs = ecoExpOverride,
            jpExpiryOverrideMs = ecoJpExpOverride,
            jpFrozenOverride = ecoJpFrzOverride,
            localPrefJpExpiryMs = jpLocalExpiryMs,
            localPrefJpFrozen = jpLocalFrozen,
            isDemoSession = BuildConfig.DEBUG && adminDemoMode,
            nowMs = ecoNowMs
        )
    }

    val ecoSyncedBalance by economyViewModel.syncedBalanceOverride.collectAsStateWithLifecycle()
    val ecoIsPurchasing by economyViewModel.isPurchasing.collectAsStateWithLifecycle()
    val effectiveJlBalance = if (BuildConfig.DEBUG && adminDemoMode) {
        (ecoWallet?.balance ?: 0L) + ecoBonus
    } else {
        ecoSyncedBalance ?: (ecoWallet?.balance ?: 0L)
    }
    val effectivePlanTier = effectiveSubState.activeTier
    val effectiveExpiresMs = effectiveSubState.effectiveHeroExpiresAtMs
    val allClaimedTasks = ecoRemoteClaims + ecoLocalClaims
    val allReceipts = remember(ecoLocalReceipts, ecoRemoteReceipts) { ecoLocalReceipts + ecoRemoteReceipts }

    var showMessages by remember { mutableStateOf(false) }
    var showCoachPanel by remember { mutableStateOf(false) }
    var showAdminConsole by remember { mutableStateOf(false) }
    var adminInitialTab by remember { mutableIntStateOf(0) }
    var showJlWallet by remember { mutableStateOf(false) }
    var showReels by remember { mutableStateOf(false) }
    val flagActivity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    val secureScreenOpen = showReels || showMessages
    androidx.compose.runtime.DisposableEffect(secureScreenOpen) {
        val window = flagActivity?.window
        if (secureScreenOpen) {
            com.example.ui.components.SecureFlagGuard.acquire(window)
        }
        onDispose {
            if (secureScreenOpen) {
                com.example.ui.components.SecureFlagGuard.release(window)
            }
        }
    }
    var showVoiceRoom by remember { mutableStateOf(false) }
    var showMarketplace by remember { mutableStateOf(false) }
    var showTeamNewsResults by remember { mutableStateOf(false) }
    var voiceRoomAiLocked by remember { mutableStateOf(false) }
    var showTermsReview by remember { mutableStateOf(false) }
    var aiTargetProfile by remember { mutableStateOf<AthleteProfile?>(null) }
    var activeMemberProfileUid by remember { mutableStateOf<String?>(null) }
    var deepLinkedProfileFallback by remember { mutableStateOf<com.example.data.ProfileLinkConfig.ResolvedProfileLink?>(null) }
    var showInAppThemes by remember { mutableStateOf(false) }
    var showRemoteController by remember { mutableStateOf(false) }
    var showLiveGames by remember { mutableStateOf(false) }
    var showFourDraws by remember { mutableStateOf(false) }
    var showBadgeStudio by remember { mutableStateOf(false) }
    var showTeamBadgeControlSheet by remember { mutableStateOf(false) }
    var activePublicTeamStory by remember { mutableStateOf<com.example.data.TeamPublicStory?>(null) }
    var showTeamsCommandCenter by remember { mutableStateOf(false) }
    // Strictly session-only in memory (NEVER persisted to DataStore).
    var unlockedTeamSession by remember { mutableStateOf<com.example.data.GateUnlockSession?>(null) }
    var activeCallSession by remember { mutableStateOf<Triple<AthleteProfile, com.example.data.CallMode, Boolean>?>(null) }
    // Invalidate open voice/video call, live voice room, or picode gate session immediately on team closure,
    // membership revocation, or picodeVersion rotation. (jlns-admin direct DM/call/invite block remains enforced in call UI.)
    LaunchedEffect(closedTeamIds, teamsCommandState.teams, activeCallSession, showVoiceRoom, unlockedTeamSession) {
        val myTeamRecord = teamsCommandState.teams.firstOrNull { it.teamId == currentAthlete.team }
        val myChannelRevoked = closedTeamIds.contains(currentAthlete.team) ||
            (myTeamRecord != null && com.example.data.TeamsCommandEngine.shouldForceCloseChannel(
                team = myTeamRecord,
                actorUid = currentUserId,
                sessionPicodeVersion = unlockedTeamSession?.picodeVersion
            ))
        if (showVoiceRoom && !isAdminEmail && myChannelRevoked) {
            showVoiceRoom = false
        }
        activeCallSession?.let { (peer, _, _) ->
            val peerClosed = closedTeamIds.contains(peer.team) ||
                teamsCommandState.teams.firstOrNull { it.teamId == peer.team }?.isTeamClosed == true
            if (peerClosed || (!isAdminEmail && myChannelRevoked)) {
                activeCallSession = null
            }
        }
        unlockedTeamSession?.let { sess ->
            val team = teamsCommandState.teams.firstOrNull { it.teamId == sess.teamId }
            if (team == null || team.isTeamClosed || team.picodeVersion != sess.picodeVersion) {
                unlockedTeamSession = null
            }
        }
    }
    // Session-scoped deltas for preview rolls & theme purchases (server mirror: atomic Firestore transactions).
    var sessionDrawJlDelta by remember { mutableStateOf(0L) }
    var sessionDrawTicketDelta by remember { mutableStateOf(0L) }
    var sessionDrawRareDelta by remember { mutableStateOf(0L) }
    val saveableStateHolder = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(pendingShareId) {
        val shareId = pendingShareId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        com.example.data.ProfileLinkConfig.resolveShareIdToProfileLink(firestoreDb, shareId)
            .onSuccess { resolved ->
                deepLinkedProfileFallback = resolved
                activeMemberProfileUid = resolved.uid
            }
            .onFailure {
                val msg = when (selectedLanguage) {
                    AppLanguage.AR -> "لم يتم العثور على هذا الملف الشخصي أو أن الرابط غير صالح."
                    AppLanguage.FR -> "Profil introuvable ou lien invalide."
                    AppLanguage.EN -> "Profile not found or link is invalid."
                }
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        onConsumePendingShareId()
    }
    val systemPowerSave = com.example.ui.components.rememberIsSystemPowerSaveMode()
    val liveApexCustomization = remember(apexCustomizationBase, displayModePaused, systemPowerSave, ecoNowMs) {
        apexCustomizationBase.copy(
            displayModePaused = displayModePaused,
            powerSaveActive = systemPowerSave,
            nowMs = ecoNowMs
        )
    }

    val closeAllOverlays: () -> Unit = {
        showMessages = false
        showCoachPanel = false
        showAdminConsole = false
        showJlWallet = false
        showReels = false
        showVoiceRoom = false
        showMarketplace = false
        showTeamNewsResults = false
        showTermsReview = false
        showInAppThemes = false
        showRemoteController = false
        showLiveGames = false
        showFourDraws = false
        showBadgeStudio = false
        showTeamsCommandCenter = false
        unlockedTeamSession = null
        activeCallSession = null
        aiTargetProfile = null
        activeMemberProfileUid = null
        activeStoryIndex = null
    }

    val openMemberProfile: (String) -> Unit = { uid ->
        if (uid.isNotBlank()) {
            closeAllOverlays()
            activeMemberProfileUid = uid
        }
    }

    val svStrings = remember(selectedLanguage) { com.example.localization.socialVaultStringsFor(selectedLanguage) }
    val appDb = firestoreDb
    val socialRepo = remember(appDb, firebaseAuth) {
        com.example.data.SocialAndReferralRepository(appDb, firebaseAuth)
    }
    val jlsnDirectRepo = remember(appDb, firebaseAuth) { JlsnRepository(appDb, firebaseAuth) }

    val cosmeticTitlePref by jpPrefs.cosmeticTitleFlow.collectAsStateWithLifecycle(initialValue = "NONE")
    val luxuryEffectsPref by jpPrefs.luxuryEffectsEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val pendingReferralCode by jpPrefs.pendingReferralCodeFlow.collectAsStateWithLifecycle(initialValue = "")

    val myReferrals by remember(socialRepo, currentUserId) {
        socialRepo.observeMyReferrals(currentUserId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val adminReferrals by remember(socialRepo, hasLiveAdminAccess) {
        if (hasLiveAdminAccess) socialRepo.observeAllReferralsForAdmin()
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val myFollowers by remember(socialRepo, currentUserId) {
        socialRepo.observeFollowers(currentUserId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val openDirectChat: (String) -> Unit = { peerUid ->
        val peerProfile = athletesMap[peerUid]
        val existingPeers = (conversationsState as? UiState.Success)?.data
            ?.mapNotNull { c -> c.participantUids.firstOrNull { it != currentUserId } }
            ?.toSet()
            .orEmpty()
        val myFollowerUids = myFollowers.map { it.followerUid.ifBlank { it.id } }.toSet()
        if (!isAdminEmail && com.example.data.isJlnsAdminTarget(peerProfile, peerUid, jlnsAdminUids)) {
            scope.launch { snackbarHostState.showSnackbar(pxStrings.adminProtectedNoDm) }
        } else if (
            !com.example.data.RoleExperienceConfig.canMessagePeer(
                currentUserId = currentUserId,
                peerUid = peerUid,
                peerProfile = peerProfile,
                adminUids = jlnsAdminUids,
                followingIds = followingIds,
                followerIds = myFollowerUids,
                existingConversationPeerUids = existingPeers
            )
        ) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    com.example.data.RoleExperienceConfig.followRequiredToDmMessage(selectedLanguage)
                )
            }
        } else {
            closeAllOverlays()
            viewModel.openChat(peerUid)
            showMessages = true
        }
    }
    val followRequests by remember(socialRepo, currentUserId) {
        socialRepo.observeIncomingFollowRequests(currentUserId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val profileVisitors by remember(socialRepo, currentUserId) {
        socialRepo.observeProfileVisitors(currentUserId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val mnStrings = remember(selectedLanguage) { com.example.localization.marketNewsStringsFor(selectedLanguage) }
    val mnRepo = remember(appDb, firebaseAuth) {
        com.example.data.MarketAndNewsRepository(appDb, firebaseAuth)
    }
    val showMarketFeature = remember(currentUserRole, currentAthlete.featureOverrides) {
        isFeatureVisible(currentUserRole, currentAthlete.featureOverrides, FeatureKey.MARKET)
    }
    val publicListings by remember(mnRepo) {
        mnRepo.observePublicListings()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val myListings by remember(mnRepo, currentUserId) {
        mnRepo.observeMyListings(currentUserId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val adminListings by remember(mnRepo, hasLiveAdminAccess) {
        if (hasLiveAdminAccess) mnRepo.observeAllListingsForAdmin()
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val teamNewsItems by remember(mnRepo, hasLiveAdminAccess) {
        mnRepo.observeTeamNews(hasLiveAdminAccess)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val teamResultItems by remember(mnRepo, hasLiveAdminAccess) {
        mnRepo.observeTeamResults(hasLiveAdminAccess)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var marketReviewProcessingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var marketReviewError by remember { mutableStateOf<String?>(null) }
    val teamPubBundle = com.example.ui.screens.rememberTeamPublishingBundle(
        db = appDb,
        currentUid = currentUserId,
        isVerifiedAdmin = hasLiveAdminAccess,
        managedTeamId = currentAthlete.team.takeIf { it.isNotBlank() }
    )
    val cardsBundle = com.example.ui.screens.rememberProfileCardsBundle(
        db = appDb,
        currentUid = currentUserId,
        isVerifiedAdmin = hasLiveAdminAccess
    )
    val cardsStrings = remember(selectedLanguage) {
        com.example.localization.profileCardsStringsFor(selectedLanguage)
    }
    val teamsByIdMap = remember(teamsCommandState.teams) {
        teamsCommandState.teams.associateBy { it.teamId }
    }

    val jpEffectiveExpTop = effectiveSubState.jlnsPlusExpiresAtMs
    val jpEffectiveFrzTop = effectiveSubState.jlnsPlusFrozen
    val effectiveTempPerks = remember(
        jpEffectiveExpTop,
        jpEffectiveFrzTop,
        currentAthlete,
        jpGhostStory,
        jpGhostChat,
        jpChatFont,
        jpStoryFont,
        jpBioFont,
        ecoNowMs
    ) {
        com.example.data.resolveEffectiveTemporaryPerks(
            jlnsPlusExpiresAtMs = jpEffectiveExpTop,
            jlnsPlusFrozen = jpEffectiveFrzTop,
            profile = currentAthlete,
            savedGhostStory = jpGhostStory,
            savedGhostChat = jpGhostChat,
            savedChatFont = jpChatFont,
            savedStoryFont = jpStoryFont,
            savedBioFont = jpBioFont,
            nowMs = ecoNowMs
        )
    }
    val jpActiveTop = effectiveTempPerks.jlnsPlusActive
    val jpRemainingDaysTop = if (jpActiveTop && jpEffectiveExpTop > ecoNowMs) {
        ((jpEffectiveExpTop - ecoNowMs) / 86_400_000L).coerceAtLeast(1L)
    } else 0L

    // Strictly revert alternate launcher icon when remote subscription expires or is frozen/revoked
    LaunchedEffect(ecoSub, effectiveSubState.isJlnsPlusActive, jpAppIconKey) {
        if (ecoSub != null && !effectiveSubState.isJlnsPlusActive && !jpAppIconKey.equals("DEFAULT", ignoreCase = true)) {
            jpPrefs.setJlnsPlusAppIcon("DEFAULT")
            runCatching {
                com.example.data.AppIconManager.applyAppIcon(
                    context.applicationContext,
                    com.example.data.JlnsPlusAppIcon.DEFAULT
                )
            }
        }
    }

    LaunchedEffect(pendingReferralCode, currentUserId, athletes.size) {
        val clean = pendingReferralCode.trim()
        if (clean.isNotBlank() && athletes.isNotEmpty() && !adminDemoMode) {
            socialRepo.submitPendingReferralClaim(currentAthlete, athletes, clean)
            jpPrefs.setPendingReferralCode("")
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    LaunchedEffect(adminToast) {
        val msg = adminToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            adminViewModel.clearToast()
        }
    }

    LaunchedEffect(opsToast) {
        val msg = opsToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            teamOpsViewModel.clearToast()
        }
    }

    LaunchedEffect(ecoToast) {
        val msg = ecoToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            economyViewModel.clearToast()
        }
    }

    LaunchedEffect(isVerifiedCoach) {
        adminViewModel.syncCoachState(isVerifiedCoach)
    }

    LaunchedEffect(announcements) {
        adminViewModel.syncAnnouncements(announcements.map { it.id })
    }

    LaunchedEffect(initialRequestJoinAsAthlete) {
        if (initialRequestJoinAsAthlete) {
            onConsumeJoinRequestFlag()
            viewModel.submitJoinRequest(
                specialty = com.example.data.TrackDiscipline.SPRINT,
                note = "Requested athlete membership during sign-up",
                successMsg = rbacStrings.joinRequestSubmittedMsg
            )
        }
    }

    val authEnhancementStrings = remember(selectedLanguage) {
        com.example.localization.authEnhancementStringsFor(selectedLanguage)
    }
    com.example.ui.components.SignupMetadataCoordinator(
        firestoreDb = firestoreDb,
        currentUserId = currentUserId,
        currentHandle = currentAthlete.handle,
        currentEmail = firebaseAuth.currentUser?.email.orEmpty(),
        currentGenderKey = currentAthlete.gender,
        currentBirthDate = currentAthlete.birthDate,
        currentBirthYear = currentAthlete.birthYear,
        language = selectedLanguage,
        isProfileLoaded = currentAthlete.userId == currentUserId,
        pendingMeta = pendingSignupMeta,
        authStrings = authEnhancementStrings,
        onConsumeMeta = onConsumeSignupMeta,
        onError = { errMsg ->
            scope.launch { snackbarHostState.showSnackbar(errMsg) }
        }
    )

    LaunchedEffect(isAdminEmail, showTeamTab, currentTab) {
        if (!isAdminEmail) {
            showAdminConsole = false
        }
        if (currentTab == JlsnTab.EVENTS && !showTeamTab) {
            currentTab = JlsnTab.FEED
        }
    }

    LaunchedEffect(adminDemoMode, currentAthlete.userId) {
        if (BuildConfig.DEBUG) {
            adminViewModel.syncDemoMode(adminDemoMode, currentAthlete)
        }
    }

    val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* graceful: user can enable later in system settings */ }

    LaunchedEffect(selectedLanguage) {
        NotificationHelper.ensureChannels(context.applicationContext, selectedLanguage)
        viewModel.onLanguageSynced(selectedLanguage)
    }

    LaunchedEffect(currentUserId) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            NotificationHelper.needsRuntimePrompt(context)
        ) {
            runCatching {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(pendingChatPeerUid) {
        val peerUid = pendingChatPeerUid?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        openDirectChat(peerUid)
        onConsumePendingChatPeerUid()
    }

    JlsnMessageNotificationWatcher(
        context = context,
        selectedLanguage = selectedLanguage,
        currentUserId = currentUserId,
        notifEnabled = notifTeamChat,
        showMessages = showMessages,
        activeChatPeerUid = activeChatPeerUid,
        blockedUids = blockedUids,
        conversationsState = conversationsState
    )

    BackHandler(
        enabled = currentTab != JlsnTab.FEED &&
            activeStoryIndex == null &&
            activeMemberProfileUid == null &&
            !showMessages &&
            !showCoachPanel &&
            !showAdminConsole &&
            !showJlWallet &&
            !showReels
    ) {
        currentTab = JlsnTab.FEED
    }

    val navItems = remember(strings, rbacStrings, cardsStrings, showTeamTab) {
        listOf(
            Triple(JlsnTab.FEED, strings.navFeed, Pair(Icons.Filled.Home, Icons.Outlined.Home)),
            Triple(JlsnTab.EXPLORE, strings.navExplore, Pair(Icons.Filled.Search, Icons.Outlined.Search)),
            Triple(JlsnTab.CREATE, strings.navCreate, Pair(Icons.Filled.AddBox, Icons.Outlined.AddBox)),
            Triple(JlsnTab.CARDS, cardsStrings.navLabel, Pair(Icons.Filled.Style, Icons.Outlined.Style)),
            if (showTeamTab) {
                Triple(JlsnTab.EVENTS, rbacStrings.teamTabLabel, Pair(Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth))
            } else {
                Triple(JlsnTab.EVENTS, rbacStrings.reelsTabLabel, Pair(Icons.Filled.OndemandVideo, Icons.Outlined.OndemandVideo))
            },
            Triple(JlsnTab.PROFILE, strings.navProfile, Pair(Icons.Filled.Person, Icons.Outlined.Person))
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(
        com.example.ui.components.LocalBadgeGlobalConfig provides teamPubBundle.badgeConfig
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = if (activeInAppTheme != com.example.data.InAppThemePreset.DEFAULT && isDarkTheme) {
                androidx.compose.ui.graphics.Color(activeInAppTheme.bgBottomHex)
            } else {
                MaterialTheme.colorScheme.background
            },
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    if (!isOnline) {
                        com.example.ui.components.OfflineCacheBanner(text = finalPkgStrings.offlineBannerText)
                    }
                    if (ecoConfig.emergencyBannerActive && !ecoBannerDismissed && ecoConfig.emergencyBannerText.isNotBlank()) {
                        Surface(color = HeartRed.copy(alpha = 0.9f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ecoConfig.emergencyBannerText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { economyViewModel.dismissEmergencyBanner() },
                                    modifier = Modifier.testTag("dismiss_emergency_banner_btn")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    TopAppBar(
                        title = {
                            JlsnWordmark(
                                activeBadgeIcon = if (effectiveSubState.isJlnsPlusActive) {
                                    com.example.data.KairoIconPreset.fromKey(jpBadgeIconKey)
                                } else null
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        actions = {
                            Surface(
                                color = StadiumGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(999.dp),
                                onClick = { showJlWallet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 2.dp)
                                    .testTag("topbar_jl_wallet_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = economyStrings.walletTitle, tint = StadiumGoldBright, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "$effectiveJlBalance",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = StadiumGoldBright,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    viewModel.closeChat()
                                    showMessages = true
                                },
                                modifier = Modifier.testTag("topbar_notifications_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = rbacStrings.notificationsLabel,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier.testTag("topbar_more_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = rbacStrings.moreMenuLabel,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(reelsStrings.reelsTitle) },
                                        leadingIcon = { Icon(Icons.Filled.OndemandVideo, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            showReels = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.messagesTitle) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            viewModel.closeChat()
                                            showMessages = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(economyStrings.walletTitle) },
                                        leadingIcon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = StadiumGold) },
                                        onClick = {
                                            showMoreMenu = false
                                            showJlWallet = true
                                        }
                                    )
                                    if (showMarketFeature) {
                                        DropdownMenuItem(
                                            text = { Text(mnStrings.marketTitle) },
                                            leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null, tint = StadiumGoldBright) },
                                            onClick = {
                                                showMoreMenu = false
                                                showMarketplace = true
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(mnStrings.newsResultsTitle) },
                                        leadingIcon = { Icon(Icons.Filled.Campaign, contentDescription = null, tint = StadiumGold) },
                                        onClick = {
                                            showMoreMenu = false
                                            showTeamNewsResults = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.navCreate) },
                                        leadingIcon = { Icon(Icons.Outlined.AddBox, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            createInStoryMode = false
                                            currentTab = JlsnTab.CREATE
                                        }
                                    )
                                    if (isAdminEmail) {
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(adminStrings.adminConsoleTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                                            leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                            onClick = {
                                                showMoreMenu = false
                                                if (adminDemoMode) adminViewModel.ensureDemoState(currentAthlete)
                                                adminInitialTab = 0
                                                showAdminConsole = true
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                    AppLanguage.entries.forEach { lang ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = lang.nativeLabel,
                                                    fontWeight = if (lang == selectedLanguage) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                onSelectLanguage(lang)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navItems.forEach { (tab, label, icons) ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab == JlsnTab.CREATE) createInStoryMode = false
                                        if (tab == JlsnTab.EVENTS && !showTeamTab) {
                                            showReels = true
                                        } else {
                                            currentTab = tab
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.size(8.dp))
                        navItems.forEach { (tab, label, icons) ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == JlsnTab.CREATE) createInStoryMode = false
                                    if (tab == JlsnTab.EVENTS && !showTeamTab) {
                                        showReels = true
                                    } else {
                                        currentTab = tab
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                    Spacer(Modifier.width(1.dp))
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    saveableStateHolder.SaveableStateProvider(key = currentTab.name) {
                        when (currentTab) {
                            JlsnTab.FEED -> FeedScreen(
                                postsState = postsState,
                                storiesState = storiesState,
                                likedIds = likedIds,
                                savedIds = savedIds,
                                currentUser = currentAthlete,
                                currentUserId = currentUserId,
                                athletesMap = athletesMap,
                                coachUids = coachUids,
                                isVerifiedCoach = isVerifiedCoach,
                                latestAnnouncement = latestAnnouncement,
                                isBusy = isBusy,
                                onToggleLike = { viewModel.toggleLike(it) },
                                onToggleSave = {
                                    viewModel.toggleSave(
                                        postId = it.id,
                                        savedMsg = strings.savedToBookmarks,
                                        removedMsg = strings.removedFromBookmarks
                                    )
                                },
                                onOpenComments = { viewModel.openComments(it.id) },
                                onDeletePost = { viewModel.deletePost(it, strings.postDeleted) },
                                onReportPost = { post, reason ->
                                    adminViewModel.submitReport(
                                        reporter = currentAthlete,
                                        targetType = "POST",
                                        targetId = post.id,
                                        parentPostId = null,
                                        targetAuthorUid = post.authorUid,
                                        targetAuthorName = post.authorName,
                                        targetPreview = post.caption,
                                        reason = reason,
                                        successMsg = adminStrings.reportSubmitted
                                    )
                                },
                                onOpenStory = { story ->
                                    val idx = allStories.indexOfFirst { it.id == story.id }
                                    if (idx >= 0) activeStoryIndex = idx
                                },
                                onCreatePostClick = {
                                    createInStoryMode = false
                                    currentTab = JlsnTab.CREATE
                                },
                                onCreateStoryClick = {
                                    createInStoryMode = true
                                    currentTab = JlsnTab.CREATE
                                },
                                onSeedStarterHighlights = {
                                    viewModel.seedStarterHighlights(strings.starterHighlightsLoaded)
                                },
                                onOpenClubEvents = {
                                    if (showTeamTab) currentTab = JlsnTab.EVENTS else showReels = true
                                },
                                notes = storyNotes.filter { !blockedUids.contains(it.authorUid) },
                                adminUids = jlnsAdminUids,
                                vipActive = effectiveTempPerks.vipActive,
                                onAddOrUpdateNote = { text, mood, song, closeFriends, durationHours ->
                                    val now = System.currentTimeMillis()
                                    val clampedDur = if (effectiveTempPerks.vipActive) durationHours.coerceIn(12, 48) else 24
                                    val newNote = com.example.data.StoryNote(
                                        authorUid = currentUserId,
                                        authorName = currentAthlete.displayName.ifBlank { "JLSN" },
                                        authorHandle = currentAthlete.handle,
                                        authorRole = currentUserRole.key,
                                        text = text,
                                        moodEmoji = mood,
                                        song = song,
                                        closeFriendsOnly = closeFriends,
                                        durationHours = clampedDur,
                                        createdAtMs = now,
                                        expiresAtMs = now + clampedDur * 3_600_000L
                                    )
                                    val updated = listOf(newNote) + storyNotes.filterNot { it.authorUid == currentUserId }
                                    scope.launch {
                                        jpPrefs.saveStoryNotesRaw(com.example.data.StickyStoreCodec.encodeNotes(updated))
                                        snackbarHostState.showSnackbar(pxStrings.noteSavedMsg)
                                    }
                                },
                                onReplyToNote = { note, replyText ->
                                    val author = athletesMap[note.authorUid]
                                    if (!isAdminEmail && com.example.data.isJlnsAdminTarget(author, note.authorUid, jlnsAdminUids)) {
                                        scope.launch { snackbarHostState.showSnackbar(pxStrings.adminProtectedNoDm) }
                                    } else {
                                        viewModel.sendDirectMessage(
                                            otherUid = note.authorUid,
                                            otherName = note.authorName,
                                            text = "Note: $replyText"
                                        )
                                        scope.launch { snackbarHostState.showSnackbar(pxStrings.noteReplySentMsg) }
                                    }
                                },
                                onOpenAuthorProfile = openMemberProfile,
                                postColorsMap = jpPostColorsMap,
                                currentUserTextColorKey = jpTextColorKey,
                                jlnsPlusActive = effectiveSubState.isJlnsPlusActive,
                                publicTeamStories = teamPubBundle.publicStories,
                                publicTeamPosts = teamPubBundle.publicPosts,
                                teamsMap = teamsByIdMap,
                                onOpenPublicTeamStory = { activePublicTeamStory = it }
                            )

                            JlsnTab.EXPLORE -> ExploreScreen(
                                postsState = postsState,
                                athletesState = athletesState,
                                followingIds = followingIds,
                                likedIds = likedIds,
                                savedIds = savedIds,
                                currentUserId = currentUserId,
                                coachUids = coachUids,
                                isVerifiedCoach = isVerifiedCoach,
                                onToggleFollow = { viewModel.toggleFollow(it) },
                                onMessageAthlete = openDirectChat,
                                onToggleLike = { viewModel.toggleLike(it) },
                                onToggleSave = {
                                    viewModel.toggleSave(
                                        postId = it.id,
                                        savedMsg = strings.savedToBookmarks,
                                        removedMsg = strings.removedFromBookmarks
                                    )
                                },
                                onOpenComments = { viewModel.openComments(it.id) },
                                onDeletePost = { viewModel.deletePost(it, strings.postDeleted) },
                                onAskAiForAthlete = { target -> aiTargetProfile = target },
                                onToggleFollowProfile = { target, isCurrentlyFollowing ->
                                    scope.launch {
                                        socialRepo.toggleFollowOrRequest(currentAthlete, target, isCurrentlyFollowing)
                                            .onSuccess { res ->
                                                val msg = when (res) {
                                                    "REQUESTED" -> svStrings.requestedBtn
                                                    "FOLLOWED" -> svStrings.unfollowBtn
                                                    else -> svStrings.followBtn
                                                }
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                    }
                                },
                                onRecordProfileVisit = { target ->
                                    scope.launch {
                                        socialRepo.recordProfileVisit(currentAthlete, target, effectiveTempPerks.ghostStoryEffective)
                                    }
                                },
                                closedTeamIds = closedTeamIds,
                                currentUserRole = currentUserRole,
                                onOpenMemberProfile = { target ->
                                    openMemberProfile(target.userId.ifBlank { target.id })
                                }
                            )

                            JlsnTab.CREATE -> {
                                val isJpActive = effectiveSubState.isJlnsPlusActive
                                CreatePostScreen(
                                    startInStoryMode = createInStoryMode,
                                    isBusy = isBusy,
                                    jlnsPlusActive = isJpActive,
                                    currentUserRole = currentUserRole,
                                    defaultStoryFontKey = effectiveTempPerks.customStoryFontEffective,
                                    kairoTextColorKey = if (isJpActive) jpTextColorKey else "DEFAULT",
                                    teammates = athletes.filter { (it.userId.ifBlank { it.id }) != currentUserId },
                                    onOpenJlnsPlusPlans = { showJlWallet = true },
                                    onPublishPost = { caption, discipline, location, stat, preset, base64 ->
                                        viewModel.createPost(
                                            caption = caption,
                                            discipline = discipline,
                                            location = location,
                                            statLabel = stat,
                                            mediaPreset = preset,
                                            photoBase64 = base64,
                                            successMsg = strings.publishedSuccess,
                                            onDone = { currentTab = JlsnTab.FEED }
                                        )
                                    },
                                    onPublishPostEx = { caption, discipline, location, stat, preset, base64, profileOnly ->
                                        viewModel.createPost(
                                            caption = caption,
                                            discipline = discipline,
                                            location = location,
                                            statLabel = stat,
                                            mediaPreset = preset,
                                            photoBase64 = base64,
                                            successMsg = strings.publishedSuccess,
                                            profileOnly = profileOnly,
                                            onDone = { currentTab = JlsnTab.FEED }
                                        )
                                    },
                                    onPublishStory = { caption, discipline, preset, base64 ->
                                        viewModel.createStory(
                                            caption = caption,
                                            discipline = discipline,
                                            mediaPreset = preset,
                                            photoBase64 = base64,
                                            successMsg = strings.publishedSuccess,
                                            onDone = { currentTab = JlsnTab.FEED }
                                        )
                                    },
                                    onPublishStoryEx = { caption, discipline, preset, base64, durationHrs, boost, hlOnly, audience, fontKey, alertUid ->
                                        viewModel.createStory(
                                            caption = caption,
                                            discipline = discipline,
                                            mediaPreset = preset,
                                            photoBase64 = base64,
                                            successMsg = strings.publishedSuccess,
                                            durationHours = durationHrs,
                                            priorityBoost = boost,
                                            highlightsOnly = hlOnly,
                                            audienceUids = audience,
                                            fontStyle = fontKey,
                                            watchAlertUid = alertUid,
                                            onDone = { currentTab = JlsnTab.FEED }
                                        )
                                    },
                                    onValidationError = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }

                            JlsnTab.CARDS -> com.example.ui.screens.ProfileCardsScreen(
                                selectedLanguage = selectedLanguage,
                                currentUser = currentAthlete,
                                currentUserId = currentUserId,
                                jlBalance = effectiveJlBalance,
                                walletFrozen = ecoConfig.economyFrozen,
                                isVerifiedAdmin = hasLiveAdminAccess,
                                athletes = athletes,
                                bundle = cardsBundle,
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )

                            JlsnTab.EVENTS -> if (!showTeamTab) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = pxStrings.memberIsolationBadge,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else ClubEventsScreen(
                                eventsState = eventsState,
                                announcementsState = announcementsState,
                                trainingPlansState = trainingPlansState,
                                teamChatState = teamChatState,
                                postsState = postsState,
                                athletesMap = athletesMap,
                                coachUids = coachUids,
                                adminUids = jlnsAdminUids,
                                myJoinRequest = myJoinRequest,
                                pendingRequestsCount = joinRequests.count { it.status == "PENDING" },
                                defaultSpecialty = com.example.data.TrackDiscipline.fromKey(currentAthlete.specialty),
                                currentUserId = currentUserId,
                                isVerifiedCoach = isVerifiedCoach,
                                canOpenAdminConsole = canOpenAdminConsole,
                                readAnnouncementIds = readAnnouncementIds,
                                extraAnnouncements = if (adminDemoMode) adminDemoState?.announcements.orEmpty() else emptyList(),
                                isBusy = isBusy,
                                onCreateEvent = { title, discipline, location, dateLabel, notes ->
                                    viewModel.createEvent(
                                        title = title,
                                        discipline = discipline,
                                        location = location,
                                        dateLabel = dateLabel,
                                        notes = notes,
                                        successMsg = strings.eventCreated,
                                        onDone = {}
                                    )
                                },
                                onDeleteEvent = { viewModel.deleteEvent(it) },
                                onDeleteAnnouncement = { viewModel.deleteAnnouncement(it) },
                                onToggleAnnouncementPin = { id, pinned -> viewModel.toggleAnnouncementPin(id, pinned) },
                                onMarkAnnouncementRead = { annId -> adminViewModel.markAnnouncementRead(annId) },
                                onDeleteTrainingPlan = { viewModel.deleteTrainingPlan(it) },
                                onSendTeamChat = { text -> viewModel.sendTeamChatMessage(text) },
                                onSendTeamChatWithReply = { text, replyTo ->
                                    viewModel.sendTeamChatMessage(text, replyTo = replyTo)
                                },
                                onDeleteTeamChat = { id ->
                                    scope.launch { jpPrefs.markMessageDeleted(id) }
                                    viewModel.deleteTeamChatMessage(id)
                                },
                                deletedMsgIds = deletedMsgIds,
                                teamChatPinnedMessage = pinnedMessagesMap[com.example.data.ChatStickyCodec.TEAM_CHAT_PIN_KEY],
                                teamChatMuted = com.example.data.ChatStickyCodec.isMutedNow(
                                    mutedUntilMap,
                                    com.example.data.ChatStickyCodec.TEAM_CHAT_MUTE_KEY
                                ),
                                onPinTeamChatMessage = { ref ->
                                    scope.launch {
                                        jpPrefs.setPinnedMessage(com.example.data.ChatStickyCodec.TEAM_CHAT_PIN_KEY, ref)
                                        snackbarHostState.showSnackbar(chatSessionStrings.pinnedToast)
                                    }
                                },
                                onUnpinTeamChatMessage = {
                                    scope.launch {
                                        jpPrefs.clearPinnedMessage(com.example.data.ChatStickyCodec.TEAM_CHAT_PIN_KEY)
                                        snackbarHostState.showSnackbar(chatSessionStrings.unpinnedToast)
                                    }
                                },
                                onMuteTeamChat = { opt ->
                                    scope.launch {
                                        jpPrefs.setMuteDuration(com.example.data.ChatStickyCodec.TEAM_CHAT_MUTE_KEY, opt)
                                        snackbarHostState.showSnackbar("${chatSessionStrings.mutedToast} (${chatSessionStrings.muteLabel(opt)})")
                                    }
                                },
                                onUnmuteTeamChat = {
                                    scope.launch {
                                        jpPrefs.unmuteChat(com.example.data.ChatStickyCodec.TEAM_CHAT_MUTE_KEY)
                                        snackbarHostState.showSnackbar(chatSessionStrings.unmutedToast)
                                    }
                                },
                                onSubmitJoinRequest = { specialty, note ->
                                    viewModel.submitJoinRequest(specialty, note, strings.joinRequestSent)
                                },
                                onWithdrawJoinRequest = { reqUid -> viewModel.deleteJoinRequest(reqUid) },
                                onOpenCoachPanel = { showCoachPanel = true },
                                onOpenAdminConsole = {
                                    if (adminDemoMode) adminViewModel.ensureDemoState(currentAthlete)
                                    adminInitialTab = 0
                                    showAdminConsole = true
                                },
                                equipment = opsEquipment,
                                schedules = opsSchedules,
                                attendance = opsAttendance,
                                selectedAttendanceDate = opsSelectedDate,
                                teamNotes = opsNotes,
                                emergencyContacts = opsContacts,
                                onSelectAttendanceDate = { teamOpsViewModel.selectAttendanceDate(it) },
                                onSaveEquipment = { id, name, qty, status, notes ->
                                    teamOpsViewModel.saveEquipment(id, name, qty, status, notes, opsStrings.equipmentSaved)
                                },
                                onDeleteEquipment = { teamOpsViewModel.deleteEquipment(it) },
                                onAddSchedule = { title, dateKey, timeLabel, loc, meet, note ->
                                    teamOpsViewModel.addSchedule(title, dateKey, timeLabel, loc, meet, note, opsStrings.scheduleAdded)
                                },
                                onDeleteSchedule = { teamOpsViewModel.deleteSchedule(it) },
                                onMarkAttendance = { uid, status ->
                                    if (!isOnline) {
                                        teamOpsViewModel.postToast(finalPkgStrings.offlineActionBlockedToast)
                                    } else {
                                        val closedMsg = when (selectedLanguage) {
                                            AppLanguage.AR -> "الفريق مغلق — الحضور والستريك متوقفان."
                                            AppLanguage.FR -> "Équipe fermée — présence et série en pause."
                                            AppLanguage.EN -> "Team closed — attendance and streak paused."
                                        }
                                        val restMsg = when (selectedLanguage) {
                                            AppLanguage.AR -> "يوم راحة (الجمعة/السبت بتوقيت الجزائر) — الستريك محفوظ."
                                            AppLanguage.FR -> "Jour de repos (Ven/Sam Alger) — série protégée."
                                            AppLanguage.EN -> "Rest day (Fri/Sat Algiers) — streak protected."
                                        }
                                        teamOpsViewModel.markAttendance(
                                            athleteUid = uid,
                                            status = status,
                                            successMsg = opsStrings.attendanceUpdated,
                                            teamClosed = closedTeamIds.contains(currentAthlete.team),
                                            blockedClosedMsg = closedMsg,
                                            restDayMsg = restMsg
                                        )
                                    }
                                },
                                onAddTeamNote = { text ->
                                    teamOpsViewModel.addNote(currentAthlete.displayName, text, opsStrings.noteAdded)
                                },
                                onToggleTeamNoteDone = { id, done -> teamOpsViewModel.toggleNoteDone(id, done) },
                                onDeleteTeamNote = { id -> teamOpsViewModel.deleteNote(id) },
                                onAddEmergencyContact = { name, role, phone, cat ->
                                    teamOpsViewModel.addEmergencyContact(name, role, phone, cat, opsStrings.contactAdded)
                                },
                                onDeleteEmergencyContact = { teamOpsViewModel.deleteEmergencyContact(it) },
                                onShowOpsToast = { teamOpsViewModel.postToast(it) },
                                onOpenVoiceRoom = { showVoiceRoom = true },
                                onStartTeamCall = { mode -> com.example.agora.CallLaunchBus.requestTeamCall(mode) },
                                marketNewsStrings = mnStrings,
                                isJlnsAdmin = hasLiveAdminAccess,
                                teamNewsItems = teamNewsItems,
                                teamResultItems = teamResultItems,
                                onSubmitTeamNews = { title, body, cat, pinned, songTitle, songUrl, thumb, reason ->
                                    scope.launch {
                                        mnRepo.submitTeamNews(currentAthlete, hasLiveAdminAccess, title, body, cat, pinned, songTitle, songUrl, thumb, reason)
                                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.savedMsg) }
                                            .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                                    }
                                },
                                onAdminUpdateTeamNews = { item, status, pin, reason ->
                                    scope.launch {
                                        mnRepo.adminManageNewsTransaction(currentAthlete, item, status, pin, reason)
                                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                                            .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                                    }
                                },
                                onAdminEditTeamNews = { item, title, body, cat, pinned, songTitle, songUrl, thumb, reason ->
                                    scope.launch {
                                        mnRepo.adminEditNewsTransaction(currentAthlete, item, title, body, cat, pinned, songTitle, songUrl, thumb, reason)
                                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                                            .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                                    }
                                },
                                onSubmitTeamResult = { event, opp, valStr, date, season, compType, status, reason ->
                                    scope.launch {
                                        mnRepo.submitTeamResult(currentAthlete, hasLiveAdminAccess, event, opp, valStr, date, season, compType, status, reason)
                                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.savedMsg) }
                                            .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                                    }
                                },
                                onAdminUpdateTeamResult = { item, status, reason ->
                                    scope.launch {
                                        mnRepo.adminManageResultTransaction(currentAthlete, item, status, reason)
                                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                                            .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                                    }
                                },
                                onAdminEditTeamResult = { item, event, opp, valStr, date, season, compType, status, reason ->
                                    scope.launch {
                                        mnRepo.adminEditResultTransaction(currentAthlete, item, event, opp, valStr, date, season, compType, status, reason)
                                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                                            .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                                    }
                                }
                            )

                            JlsnTab.PROFILE -> ProfileScreen(
                                profile = currentAthlete,
                                isProfileLoading = isProfileLoading,
                                pinnedCard = cardsBundle.myPinnedCard,
                                onOpenCardsTab = { currentTab = JlsnTab.CARDS },
                                postsState = postsState,
                                savedIds = savedIds,
                                savedFolders = savedFolders,
                                savedFolderMap = savedFolderMap,
                                followingCount = followingIds.size,
                                teamCount = athletes.size,
                                currentUserId = currentUserId,
                                selectedLanguage = selectedLanguage,
                                isDarkTheme = isDarkTheme,
                                notifAnnouncements = notifAnnouncements,
                                notifTeamChat = notifTeamChat,
                                notifActivity = notifActivity,
                                onSelectLanguage = onSelectLanguage,
                                onToggleDarkTheme = onToggleDarkTheme,
                                onToggleNotifAnnouncements = onToggleNotifAnnouncements,
                                onToggleNotifTeamChat = onToggleNotifTeamChat,
                                onToggleNotifActivity = onToggleNotifActivity,
                                onCreateSavedFolder = { name ->
                                    viewModel.createSavedFolder(name, strings.folderCreated)
                                },
                                onDeleteSavedFolder = { folderId ->
                                    viewModel.deleteSavedFolder(folderId)
                                },
                                onAssignSavedPostFolder = { postId, folderId ->
                                    viewModel.assignSavedPostFolder(postId, folderId, strings.movedToFolder)
                                },
                                onUpdateProfile = { name, handle, bio, specialty, preset, b100, b200, b400, bLj, gender, birthDate ->
                                    viewModel.updateProfile(
                                        displayName = name,
                                        handle = handle,
                                        bio = bio,
                                        specialty = specialty,
                                        avatarPreset = preset,
                                        avatarBase64 = null,
                                        best100m = b100,
                                        best200m = b200,
                                        best400m = b400,
                                        bestLongJump = bLj,
                                        gender = gender,
                                        birthDate = birthDate,
                                        successMsg = strings.profileUpdated,
                                        usernameTakenMsg = authEnhancementStrings.usernameTakenError,
                                        usernameInvalidMsg = authEnhancementStrings.usernameNormalizedHint,
                                        onDone = {}
                                    )
                                },
                                onConfirmIdentity = { gender ->
                                    viewModel.confirmIdentity(
                                        gender = gender,
                                        successMsg = strings.identityConfirmedSuccess
                                    )
                                },
                                onUpdateAvatar = { base64 ->
                                    viewModel.updateAvatar(base64, strings.avatarUpdated)
                                },
                                onAvatarError = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onLinkCopied = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                isVerifiedCoach = isVerifiedCoach,
                                isEligibleCoachEmail = isEligibleCoachEmail,
                                canOpenAdminConsole = canOpenAdminConsole,
                                adminDemoMode = adminDemoMode,
                                isBusy = isBusy,
                                onOpenCoachPanel = { showCoachPanel = true },
                                onToggleAdminDemoMode = { enabled ->
                                    if (BuildConfig.DEBUG) {
                                        onToggleAdminDemoMode(enabled)
                                        adminViewModel.syncDemoMode(enabled, currentAthlete)
                                    }
                                },
                                onOpenAdminConsole = {
                                    if (BuildConfig.DEBUG && adminDemoMode) adminViewModel.ensureDemoState(currentAthlete)
                                    adminInitialTab = 0
                                    showAdminConsole = true
                                },
                                onCreatePostClick = {
                                    createInStoryMode = false
                                    currentTab = JlsnTab.CREATE
                                },
                                onExploreTeamClick = {
                                    currentTab = JlsnTab.EXPLORE
                                },
                                jlBalance = effectiveJlBalance,
                                currentPlanTier = effectivePlanTier,
                                planExpiresAtMs = effectiveExpiresMs,
                                nowMs = ecoNowMs,
                                linkedPhone = linkedPhone,
                                phoneVerified = phoneVerified,
                                coachInbox = ecoCoachInbox,
                                onOpenJlWallet = { showJlWallet = true },
                                onSaveLinkedPhone = onSaveLinkedPhone,
                                economyFrozen = ecoConfig.economyFrozen,
                                displayModePaused = displayModePaused,
                                onToggleDisplayModePaused = { paused ->
                                    onToggleDisplayModePaused(paused)
                                    economyViewModel.setDisplayModePausedRemote(paused)
                                },
                                onOpenAdminTab = { tabIdx ->
                                    if (adminDemoMode) adminViewModel.ensureDemoState(currentAthlete)
                                    adminInitialTab = tabIdx
                                    showAdminConsole = true
                                },
                                deviceSessionId = deviceSessionId,
                                sessionsRevokedAtMs = sessionsRevokedAtMs,
                                onOpenTerms = { showTermsReview = true },
                                onAskProfileAi = { aiTargetProfile = currentAthlete },
                                currentUserRole = currentUserRole,
                                myVerificationStatus = myVerificationStatus,
                                onRequestProfileVerification = {
                                    viewModel.submitProfileVerificationRequest(
                                        note = "Profile verification requested from app",
                                        successMsg = rbacStrings.verificationRequestedToast
                                    )
                                },
                                isSuperAdminControlsVisible = isAdminEmail,
                                targetUserRole = currentUserRole,
                                onAdminSaveRole = { newRole, reason ->
                                    adminViewModel.updateUserRoleWithReason(
                                        actor = currentAthlete,
                                        targetUid = currentUserId,
                                        targetName = currentAthlete.displayName,
                                        newRole = newRole,
                                        reason = reason,
                                        successMsg = rbacStrings.adminSavedSuccess
                                    )
                                },
                                onAdminSaveBlueBadge = { enabled, reason ->
                                    adminViewModel.toggleBlueBadgeWithReason(
                                        actor = currentAthlete,
                                        targetUid = currentUserId,
                                        targetName = currentAthlete.displayName,
                                        enabled = enabled,
                                        reason = reason,
                                        successMsg = rbacStrings.adminSavedSuccess
                                    )
                                },
                                onAdminSaveFeatureOverrides = { overrides, reason ->
                                    adminViewModel.updateFeatureOverridesWithReason(
                                        actor = currentAthlete,
                                        targetUid = currentUserId,
                                        targetName = currentAthlete.displayName,
                                        overrides = overrides,
                                        reason = reason,
                                        successMsg = rbacStrings.adminSavedSuccess
                                    )
                                },
                                onSignOutAllDevices = {
                                    onRevokeSessionsLocal()
                                    adminViewModel.recordCustomAudit(
                                        currentAthlete,
                                        "SESSIONS_REVOKED",
                                        "self",
                                        "Revoked local & requested cross-device sign-out"
                                    )
                                    scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.sessionsRevokedToast) }
                                    signOut(credentialManager = credentialManager, scope = scope) {
                                        onPrepareAccountSwitch("", true)
                                    }
                                },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope) {
                                        onPrepareAccountSwitch("", true)
                                    }
                                },
                                jlnsPlusActive = effectiveSubState.isJlnsPlusActive,
                                bioFontKey = effectiveTempPerks.customBioFontEffective,
                                kairoBadgeIconKey = jpBadgeIconKey,
                                kairoTextColorKey = jpTextColorKey,
                                highlightStories = allStories,
                                onOpenHighlightStory = { story ->
                                    val idx = allStories.indexOfFirst { it.id == story.id }
                                    if (idx >= 0) activeStoryIndex = idx
                                },
                                onTogglePinPost = { post, currentPinned ->
                                    viewModel.togglePinPost(
                                        post = post,
                                        currentPinnedCount = currentPinned,
                                        maxPinnedMsg = jpStrings.maxPinnedReachedMsg,
                                        okMsg = if (post.pinned) jpStrings.unpinPostBtn else jpStrings.pinPostBtn
                                    )
                                },
                                followersList = myFollowers,
                                followingProfiles = athletes.filter { followingIds.contains(it.userId.ifBlank { it.id }) },
                                followRequests = followRequests,
                                profileVisitors = profileVisitors,
                                myReferrals = myReferrals,
                                myTransactions = ecoRemoteReceipts,
                                jlnsPlusRemainingDays = jpRemainingDaysTop,
                                luxuryTiltEnabled = luxuryEffectsPref && !displayModePaused && !systemPowerSave,
                                selectedCosmeticTitleKey = if (currentAthlete.cosmeticTitle != "NONE") currentAthlete.cosmeticTitle else cosmeticTitlePref,
                                onSelectCosmeticTitle = { title ->
                                    scope.launch {
                                        jpPrefs.setCosmeticTitle(title.key)
                                        socialRepo.updatePrivacyAndCosmetics(cosmeticTitleKey = title.key)
                                    }
                                },
                                onTogglePrivateAccount = { priv ->
                                    scope.launch {
                                        socialRepo.updatePrivacyAndCosmetics(isPrivateAccount = priv)
                                    }
                                },
                                onToggleVisitorLog = { en ->
                                    scope.launch {
                                        jpPrefs.setVisitorLogEnabled(en)
                                        socialRepo.updatePrivacyAndCosmetics(visitorLogEnabled = en)
                                    }
                                },
                                onToggleLuxuryEffects = { en ->
                                    scope.launch { jpPrefs.setLuxuryEffectsEnabled(en) }
                                },
                                onRespondFollowRequest = { req, accept ->
                                    scope.launch {
                                        socialRepo.respondToFollowRequest(currentAthlete, req, accept)
                                    }
                                },
                                onClearVisitorLog = {
                                    scope.launch { socialRepo.clearMyVisitorLog() }
                                },
                                avatar3dMode = avatar3dEnabledPref,
                                onToggleAvatar3dMode = { en -> scope.launch { jpPrefs.setAvatar3dEnabled(en) } },
                                mediaQualityKey = mediaQualityPref,
                                onChangeMediaQuality = { q -> scope.launch { jpPrefs.setMediaQuality(q) } },
                                startTabKey = startTabPref,
                                onChangeStartTab = { t -> scope.launch { jpPrefs.setStartTab(t) } },
                                vipFrameEnabled = vipFrameEnabledPref,
                                onToggleVipFrame = { en -> scope.launch { jpPrefs.setVipFrameEnabled(en) } },
                                expiredStickyNotice = effectiveTempPerks.expiredNoticeNeeded,
                                userEmailForPrivacySection = firebaseAuth.currentUser?.email.orEmpty().ifBlank { currentAthlete.email },
                                activityIndicatorEnabled = activityIndicatorEnabledPref,
                                onToggleActivityIndicator = { en -> scope.launch { jpPrefs.setActivityIndicatorEnabled(en) } },
                                officialBadges = officialBadges,
                                isVerifiedAdminViewer = isAdminEmail,
                                remoteCapability = com.example.data.RemoteControllerPolicy.resolveCapability(
                                    role = currentUserRole,
                                    overrides = currentAthlete.featureOverrides,
                                    isTeamManager = com.example.data.isTeamManagerKey(currentAthlete.role) ||
                                        currentUserRole == com.example.data.JlsnRole.TEAM_MANAGER,
                                    isVerifiedAdmin = isAdminEmail
                                ),
                                onOpenInAppThemes = { showInAppThemes = true },
                                onOpenRemoteController = { showRemoteController = true },
                                onOpenLiveGames = { showLiveGames = true },
                                onOpenFourDraws = { showFourDraws = true },
                                canOpenTeamsCenter = isAdminEmail ||
                                    com.example.data.isTeamManagerKey(currentAthlete.role) ||
                                    currentUserRole == com.example.data.JlsnRole.TEAM_MANAGER ||
                                    currentUserRole != com.example.data.JlsnRole.MEMBER,
                                onOpenTeamsCommandCenter = { showTeamsCommandCenter = true },
                                myTeamCreationRequest = teamsCommandState.creationRequests
                                    .filter { it.requesterUid == currentUserId }
                                    .maxByOrNull { it.createdAtMs },
                                myPicodeRequest = teamsCommandState.picodeRequests
                                    .filter { it.requesterUid == currentUserId }
                                    .maxByOrNull { it.createdAtMs },
                                savedAccounts = savedAccounts,
                                onSwitchAccount = { entry ->
                                    val prefill = if (entry.provider == "google") "" else entry.email
                                    signOut(credentialManager = credentialManager, scope = scope) {
                                        onPrepareAccountSwitch(prefill, true)
                                    }
                                },
                                onAddAccount = {
                                    signOut(credentialManager = credentialManager, scope = scope) {
                                        onPrepareAccountSwitch("", true)
                                    }
                                },
                                onRemoveSavedAccount = { uid ->
                                    val updated = com.example.data.MultiAccountStore(context).removeAccount(uid)
                                    onSavedAccountsChanged(updated)
                                },
                                blockedUids = blockedUids,
                                athletesForBlockList = athletes,
                                registeredSessions = registeredSessions,
                                onUnblockUser = { uid ->
                                    scope.launch {
                                        if (blockedUids.contains(uid)) jpPrefs.toggleBlockedUid(uid)
                                        snackbarHostState.showSnackbar(chatSessionStrings.unblockedToast)
                                    }
                                },
                                onRevokeOtherSessions = {
                                    scope.launch {
                                        jpPrefs.revokeOtherSessions(deviceSessionId)
                                        adminViewModel.recordCustomAudit(
                                            currentAthlete,
                                            "OTHER_SESSIONS_REVOKED",
                                            "self",
                                            "Revoked other registered device sessions"
                                        )
                                        snackbarHostState.showSnackbar(chatSessionStrings.sessionsRevokeOthersDoneToast)
                                    }
                                },
                                onSharePrCardAsStory = { photoBase64, caption ->
                                    viewModel.createStory(
                                        caption = caption,
                                        discipline = com.example.data.TrackDiscipline.fromKey(currentAthlete.specialty),
                                        mediaPreset = "gold",
                                        photoBase64 = photoBase64,
                                        successMsg = chatSessionStrings.prCardSharedStoryToast,
                                        onDone = { currentTab = JlsnTab.FEED }
                                    )
                                },
                                onSharePrCardAsReel = { caption ->
                                    viewModel.createStory(
                                        caption = caption,
                                        discipline = com.example.data.TrackDiscipline.fromKey(currentAthlete.specialty),
                                        mediaPreset = "ember",
                                        photoBase64 = null,
                                        successMsg = chatSessionStrings.prCardSharedReelToast,
                                        onDone = { showReels = true }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    } // end CompositionLocalProvider(LocalBadgeGlobalConfig)

    val commentPost = activeCommentPostId?.let { id -> allPosts.firstOrNull { it.id == id } }
    if (commentPost != null) {
        CommentsBottomSheet(
            post = commentPost,
            commentsState = activeCommentsState,
            athletesMap = athletesMap,
            coachUids = coachUids,
            adminUids = jlnsAdminUids,
            isVerifiedCoach = isVerifiedCoach,
            currentUserId = currentUserId,
            onAddComment = { text -> viewModel.addComment(commentPost.id, text) },
            onDeleteComment = { comment -> viewModel.deleteComment(commentPost, comment) },
            onReportComment = { comment, reason ->
                adminViewModel.submitReport(
                    reporter = currentAthlete,
                    targetType = "COMMENT",
                    targetId = comment.id,
                    parentPostId = commentPost.id,
                    targetAuthorUid = comment.authorUid,
                    targetAuthorName = comment.authorName,
                    targetPreview = comment.text,
                    reason = reason,
                    successMsg = adminStrings.reportSubmitted
                )
            },
            onDismiss = { viewModel.closeComments() }
        )
    }

    val storyIdx = activeStoryIndex
    if (storyIdx != null && allStories.isNotEmpty()) {
        val jpActiveNow = effectiveSubState.isJlnsPlusActive
        StoryViewerOverlay(
            stories = allStories,
            initialIndex = storyIdx,
            athletesMap = athletesMap,
            isVerifiedCoach = isVerifiedCoach,
            currentUserId = currentUserId,
            jlnsPlusActive = jpActiveNow,
            ghostStoryMode = jpActiveNow && jpGhostStory,
            storyViewersFlowProvider = { sid -> viewModel.observeStoryViewers(sid) },
            onRecordStoryView = { st ->
                viewModel.recordStoryView(st, jpActiveNow && jpGhostStory) { alert ->
                    scope.launch {
                        snackbarHostState.showSnackbar(String.format(jpStrings.watchAlertBannerFormat, alert.watcherName))
                    }
                }
            },
            onSuperLikeStory = { st, inc ->
                viewModel.superLikeStory(st, inc, jpActiveNow && jpGhostStory)
            },
            onIndexChange = { activeStoryIndex = it },
            onLikeStory = { viewModel.likeStory(it) },
            onDeleteStory = { id ->
                viewModel.deleteStory(id) { activeStoryIndex = null }
            },
            onDismiss = { activeStoryIndex = null }
        )
    }

    if (showMessages) {
        JlsnMessagesOverlayHost(
            selectedLanguage = selectedLanguage,
            followingIds = followingIds,
            followerIds = myFollowers.map { it.followerUid.ifBlank { it.id } }.toSet(),
            currentUserRole = currentUserRole,
            conversationsState = conversationsState,
            messagesState = activeMessagesState,
            athletes = athletes,
            coachUids = coachUids,
            currentUserId = currentUserId,
            activePeerUid = activeChatPeerUid,
            currentAthlete = currentAthlete,
            viewModel = viewModel,
            adminViewModel = adminViewModel,
            jpPrefs = jpPrefs,
            scope = scope,
            snackbarHostState = snackbarHostState,
            chatSessionStrings = chatSessionStrings,
            adminReportSubmittedMsg = adminStrings.reportSubmitted,
            jpActiveNow = effectiveSubState.isJlnsPlusActive,
            customChatFontEffective = effectiveTempPerks.customChatFontEffective,
            customChatTextColorKey = if (effectiveSubState.isJlnsPlusActive) jpTextColorKey else "DEFAULT",
            deletedMsgIds = deletedMsgIds,
            pinnedMessagesMap = pinnedMessagesMap,
            mutedUntilMap = mutedUntilMap,
            blockedUids = blockedUids,
            apexCustomization = liveApexCustomization,
            onSwitchApexSlot = onSwitchApexSlot,
            jlnsPlusActive = effectiveTempPerks.jlnsPlusActive,
            ghostChatEnabled = effectiveTempPerks.ghostChatEffective,
            adminUids = jlnsAdminUids,
            chatWallpapers = chatWallpapers,
            mediaQualityKey = mediaQualityPref,
            onOpenPeerProfile = openMemberProfile,
            deletedReelIds = ecoDeletedReelIds,
            onOpenSharedReel = { msg ->
                val rid = msg.reelId
                if (!rid.isNullOrBlank() && !ecoDeletedReelIds.contains(rid) && !msg.videoUrl.isNullOrBlank()) {
                    focusedReelId = rid
                    fallbackSharedReel = com.example.data.ReelItem(
                        id = rid,
                        authorName = msg.reelAuthorName.orEmpty(),
                        caption = msg.reelCaption.orEmpty(),
                        videoUrl = msg.videoUrl,
                        thumbnailUrl = msg.thumbnailUrl
                    )
                    showMessages = false
                    showReels = true
                }
            },
            onDismiss = {
                viewModel.closeChat()
                showMessages = false
            }
        )
    }

    if (showCoachPanel) {
        CoachPanelScreen(
            isVerifiedCoach = isVerifiedCoach,
            isEligibleCoachEmail = isEligibleCoachEmail,
            myCoachDoc = myCoachDoc,
            myPrivateVerification = myPrivateVerification,
            myVerificationRequest = verificationRequests.firstOrNull {
                it.userId == currentUserId || it.id == currentUserId
            },
            myAccountStatus = AccountStatus.fromKey(currentAthlete.accountStatus),
            announcementsState = announcementsState,
            trainingPlansState = trainingPlansState,
            joinRequests = joinRequests,
            athletes = athletes,
            coachUids = coachUids,
            currentUserId = currentUserId,
            isBusy = isBusy,
            onVerifyCoach = { title, licenseId, faceBase64, idBase64 ->
                viewModel.verifyAsCoach(
                    coachTitle = title,
                    licenseId = licenseId,
                    coachPhotoBase64 = faceBase64,
                    nationalIdPhotoBase64 = idBase64,
                    successMsg = strings.coachVerifiedSuccess,
                    notAuthorizedMsg = strings.coachNotAuthorized
                )
            },
            onSaveMissingIdDocs = { faceBase64, idBase64 ->
                viewModel.saveCoachPrivateVerification(
                    coachPhotoBase64 = faceBase64,
                    nationalIdPhotoBase64 = idBase64,
                    successMsg = strings.idDocsSavedSuccess,
                    errorMsg = strings.genericError
                )
            },
            onDeletePrivateDocs = {
                scope.launch {
                    jlsnDirectRepo.deleteCoachPrivateVerification(currentUserId)
                        .onSuccess { snackbarHostState.showSnackbar(svStrings.docsDeletedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(strings.genericError) }
                }
            },
            onShowMessage = { msg -> viewModel.showMessage(msg) },
            onCreateAnnouncement = { title, body, priority ->
                viewModel.createAnnouncement(
                    title = title,
                    body = body,
                    priority = priority,
                    successMsg = strings.officialAnnouncementCreated
                )
            },
            onToggleAnnouncementPin = { id, pinned -> viewModel.toggleAnnouncementPin(id, pinned) },
            onDeleteAnnouncement = { viewModel.deleteAnnouncement(it) },
            onCreateTrainingPlan = { title, discipline, targetLabel, details ->
                viewModel.createTrainingPlan(
                    title = title,
                    discipline = discipline,
                    targetLabel = targetLabel,
                    workoutDetails = details,
                    successMsg = strings.trainingPlanCreated
                )
            },
            onDeleteTrainingPlan = { viewModel.deleteTrainingPlan(it) },
            onUpdateAthletePb = { targetUid, b100, b200, b400, bLj ->
                viewModel.coachUpdateAthletePb(
                    targetUid = targetUid,
                    best100m = b100,
                    best200m = b200,
                    best400m = b400,
                    bestLongJump = bLj,
                    successMsg = strings.officialPbUpdated
                )
            },
            onReviewJoinRequest = { reqUid, status ->
                viewModel.reviewJoinRequest(reqUid, status, strings.requestUpdated)
            },
            onMessageAthlete = openDirectChat,
            onDismiss = { showCoachPanel = false }
        )
    }

    if (showAdminConsole && isAdminEmail) {
        AdminConsoleOverlayHost(
            adminStrings = adminStrings,
            strings = strings,
            economyStrings = economyStrings,
            reelsStrings = reelsStrings,
            finalPkgStrings = finalPkgStrings,
            jpStrings = jpStrings,
            rbacStrings = rbacStrings,
            mnStrings = mnStrings,
            selectedLanguage = selectedLanguage,
            hasLiveAdminAccess = hasLiveAdminAccess,
            adminDemoMode = adminDemoMode,
            adminDemoState = adminDemoState,
            currentUserRole = currentUserRole,
            currentAthlete = currentAthlete,
            adminInitialTab = adminInitialTab,
            displayModePaused = displayModePaused,
            athletes = athletes,
            rolesMap = rolesMap,
            verificationRequests = verificationRequests,
            joinRequests = joinRequests,
            reports = reports,
            auditLogs = auditLogs,
            announcements = announcements,
            isAdminBusy = isAdminBusy,
            ecoConfig = ecoConfig,
            ecoDhaivResult = ecoDhaivResult,
            ecoDhaivLoading = ecoDhaivLoading,
            ecoDhaivError = ecoDhaivError,
            opsAttendance = opsAttendance,
            effectivePlanTier = effectivePlanTier,
            adminReferrals = adminReferrals,
            adminListings = adminListings,
            teamNewsItems = teamNewsItems,
            teamResultItems = teamResultItems,
            marketReviewProcessingIds = marketReviewProcessingIds,
            marketReviewError = marketReviewError,
            liveGamesEnabledPref = liveGamesEnabledPref,
            adminViewModel = adminViewModel,
            economyViewModel = economyViewModel,
            socialRepo = socialRepo,
            mnRepo = mnRepo,
            jpPrefs = jpPrefs,
            snackbarHostState = snackbarHostState,
            onToggleAdminDemoMode = onToggleAdminDemoMode,
            onUpdateApexFrozen = onUpdateApexFrozen,
            onUpdateApexExpiry = onUpdateApexExpiry,
            onSetMarketReviewError = { marketReviewError = it },
            onSetMarketReviewProcessingIds = { marketReviewProcessingIds = it },
            onOpenBadgeStudio = { showBadgeStudio = true },
            onOpenTeamBadgeControl = { showTeamBadgeControlSheet = true },
            onOpenThemesManager = { showInAppThemes = true },
            onOpenDrawsOverview = { showFourDraws = true },
            onOpenTeamsCenter = { showTeamsCommandCenter = true },
            onDismiss = { showAdminConsole = false }
        )
    }

    if (showJlWallet) {
        JlWalletOverlayHost(
            economyStrings = economyStrings,
            jpStrings = jpStrings,
            finalPkgStrings = finalPkgStrings,
            selectedLanguage = selectedLanguage,
            currentUserId = currentUserId,
            currentAthlete = currentAthlete,
            currentUserRole = currentUserRole,
            effectiveJlBalance = effectiveJlBalance,
            effectivePlanTier = effectivePlanTier,
            effectiveExpiresMs = effectiveExpiresMs,
            effectiveSubState = effectiveSubState,
            effectiveTempPerks = effectiveTempPerks,
            ecoWallet = ecoWallet,
            ecoRareTokens = ecoRareTokens,
            ecoDrawTickets = ecoDrawTickets,
            ecoNowMs = ecoNowMs,
            allClaimedTasks = allClaimedTasks,
            allReceipts = allReceipts,
            ecoLocalReceipts = ecoLocalReceipts,
            ecoOwnedItems = ecoOwnedItems,
            ecoLastDraw = ecoLastDraw,
            ecoConfig = ecoConfig,
            ecoIsPurchasing = ecoIsPurchasing,
            displayModePaused = displayModePaused,
            soundConfirmEnabled = soundConfirmEnabled,
            isOnline = isOnline,
            liveApexCustomization = liveApexCustomization,
            jpGhostStory = jpGhostStory,
            jpGhostChat = jpGhostChat,
            jpStoryFont = jpStoryFont,
            jpBioFont = jpBioFont,
            jpChatFont = jpChatFont,
            jpAppIconKey = jpAppIconKey,
            jpBadgeIconKey = jpBadgeIconKey,
            jpTextColorKey = jpTextColorKey,
            jpLocalExpiryMs = jpLocalExpiryMs,
            jpLocalFrozen = jpLocalFrozen,
            allStories = allStories,
            ecoReels = ecoReels,
            likedIds = likedIds,
            ecoLikedReelIds = ecoLikedReelIds,
            savedIds = savedIds,
            athletes = athletes,
            followingIds = followingIds,
            myFollowers = myFollowers,
            economyViewModel = economyViewModel,
            adminViewModel = adminViewModel,
            jpPrefs = jpPrefs,
            snackbarHostState = snackbarHostState,
            onToggleDisplayModePaused = onToggleDisplayModePaused,
            onToggleSoundConfirm = onToggleSoundConfirm,
            onSwitchApexSlot = onSwitchApexSlot,
            onSaveApexPreset = onSaveApexPreset,
            onDismiss = { showJlWallet = false }
        )
    }

    if (showReels) {
        val convList = (conversationsState as? UiState.Success)?.data.orEmpty()
        ReelsScreen(
            strings = reelsStrings,
            reels = ecoReels,
            likedIds = ecoLikedReelIds,
            dataSaverEnabled = dataSaverEnabled,
            currentRole = currentUserRole,
            currentUserId = currentUserId,
            isVerifiedSuperAdmin = isAdminEmail,
            extendedDurationAllowed = effectiveTempPerks.jlnsPlusActive || effectiveTempPerks.vipActive || isAdminEmail,
            athletes = athletes,
            conversations = convList,
            adminUids = jlnsAdminUids,
            blockedUids = blockedUids,
            initialReelId = focusedReelId,
            deletedReelIds = ecoDeletedReelIds,
            fallbackSharedReel = fallbackSharedReel,
            isUploading = ecoReelUploading,
            uploadProgress = ecoReelUploadProgress,
            uploadError = ecoReelUploadError,
            onClearUploadError = { economyViewModel.clearReelUploadError() },
            onToggleDataSaver = onToggleDataSaver,
            onToggleLike = { economyViewModel.toggleReelLike(it) },
            onUploadReel = { selected, caption, discipline, onDone ->
                economyViewModel.uploadAndPublishReel(
                    authorName = currentAthlete.displayName,
                    role = currentUserRole,
                    caption = caption,
                    discipline = discipline,
                    selected = selected,
                    isExtendedAllowed = effectiveTempPerks.jlnsPlusActive || effectiveTempPerks.vipActive || isAdminEmail,
                    okMsg = strings.publishedSuccess,
                    onDone = onDone
                )
            },
            onTagQuality = { id, tag ->
                economyViewModel.tagReelQuality(id, tag, adminStrings.reviewActionSaved)
            },
            onLoadMore = { economyViewModel.loadMoreReels() },
            onShareReelToUser = { reel, peerUid, peerName ->
                if (blockedUids.contains(peerUid)) {
                    scope.launch { snackbarHostState.showSnackbar(chatSessionStrings.blockedCannotSendToast) }
                } else {
                    val preview = when (selectedLanguage) {
                        AppLanguage.AR -> "شارك مقطع Reel"
                        AppLanguage.FR -> "A partagé un Reel"
                        AppLanguage.EN -> "Shared a Reel"
                    }
                    val sentMsg = when (selectedLanguage) {
                        AppLanguage.AR -> "تمت مشاركة المقطع مع $peerName"
                        AppLanguage.FR -> "Reel envoyé à $peerName"
                        AppLanguage.EN -> "Reel shared with $peerName"
                    }
                    viewModel.sendReelDirectMessage(peerUid, peerName, reel, preview, sentMsg) {
                        economyViewModel.incrementReelShareCount(reel.id)
                    }
                }
            },
            onDeleteReel = { reel ->
                val ok = when (selectedLanguage) {
                    AppLanguage.AR -> "تم حذف المقطع"
                    AppLanguage.FR -> "Reel supprimé"
                    AppLanguage.EN -> "Reel deleted"
                }
                val denied = when (selectedLanguage) {
                    AppLanguage.AR -> "لا تملك صلاحية حذف هذا المقطع"
                    AppLanguage.FR -> "Suppression non autorisée"
                    AppLanguage.EN -> "Not allowed to delete this Reel"
                }
                economyViewModel.deleteReel(reel, ok, denied)
            },
            onReportReel = { reel, reason ->
                adminViewModel.submitReport(
                    reporter = currentAthlete,
                    targetType = "POST",
                    targetId = reel.id,
                    parentPostId = null,
                    targetAuthorUid = reel.resolvedAuthorUid,
                    targetAuthorName = reel.authorName.ifBlank { "Member" },
                    targetPreview = "[REEL] ${reel.caption.take(260)}",
                    reason = reason,
                    successMsg = adminStrings.reportSubmitted
                )
            },
            onOpenAuthorProfile = openMemberProfile,
            onDismiss = {
                focusedReelId = null
                fallbackSharedReel = null
                showReels = false
            }
        )
    }

    if (showVoiceRoom) {
        com.example.ui.screens.DhaivVoiceRoomScreen(
            language = selectedLanguage,
            currentUserId = currentUserId,
            currentUserName = currentAthlete.displayName,
            currentUserRole = if (isAdminEmail) JlsnRole.ADMIN else currentUserRole,
            isJlnsAdmin = isAdminEmail,
            athletes = athletes,
            aiLockedByAdmin = voiceRoomAiLocked,
            onToggleAiLock = { locked -> voiceRoomAiLocked = locked },
            onAuditLog = { act, target, details ->
                adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
            },
            onLeave = { reasonMsg ->
                showVoiceRoom = false
                if (!reasonMsg.isNullOrBlank()) {
                    scope.launch { snackbarHostState.showSnackbar(reasonMsg) }
                }
            }
        )
    }

    if (showMarketplace && showMarketFeature) {
        com.example.ui.screens.MarketplaceScreen(
            s = mnStrings,
            currentUserId = currentUserId,
            isJlnsAdmin = hasLiveAdminAccess,
            publicListings = publicListings,
            myListings = myListings,
            adminListings = adminListings,
            onSubmitListing = { title, desc, price, hasDisc, mode, discVal, photos ->
                scope.launch {
                    mnRepo.submitListing(currentAthlete, title, desc, price, hasDisc, mode, discVal, photos)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketSubmittedPendingMsg) }
                        .onFailure { snackbarHostState.showSnackbar(mnStrings.marketInvalidInputMsg) }
                }
            },
            onSellerToggleSold = { listing, markSold ->
                scope.launch {
                    mnRepo.sellerToggleSoldOrResubmit(listing, markSold = markSold)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketSoldUpdatedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onSellerResubmit = { listing ->
                scope.launch {
                    mnRepo.sellerToggleSoldOrResubmit(listing, resubmitForReview = true)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketSubmittedPendingMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onSellerEditResubmit = { listing, title, desc, price, hasDisc, mode, discVal, photos ->
                scope.launch {
                    mnRepo.sellerUpdateAndResubmit(listing, title, desc, price, hasDisc, mode, discVal, photos)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketSubmittedPendingMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onAdminReview = { listing, approve, reason ->
                scope.launch {
                    mnRepo.adminReviewListingTransaction(currentAthlete, listing, approve, reason)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onDismiss = { showMarketplace = false }
        )
    }

    if (showTeamNewsResults) {
        com.example.ui.components.TeamNewsResultsOverlay(
            s = mnStrings,
            isJlnsAdmin = hasLiveAdminAccess,
            newsItems = teamNewsItems,
            resultItems = teamResultItems,
            onSubmitNews = { title, body, cat, pinned, songTitle, songUrl, thumb, reason ->
                scope.launch {
                    mnRepo.submitTeamNews(currentAthlete, hasLiveAdminAccess, title, body, cat, pinned, songTitle, songUrl, thumb, reason)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.savedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onAdminUpdateNews = { item, status, pin, reason ->
                scope.launch {
                    mnRepo.adminManageNewsTransaction(currentAthlete, item, status, pin, reason)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onAdminEditNews = { item, title, body, cat, pinned, songTitle, songUrl, thumb, reason ->
                scope.launch {
                    mnRepo.adminEditNewsTransaction(currentAthlete, item, title, body, cat, pinned, songTitle, songUrl, thumb, reason)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onSubmitResult = { event, opp, valStr, date, season, compType, status, reason ->
                scope.launch {
                    mnRepo.submitTeamResult(currentAthlete, hasLiveAdminAccess, event, opp, valStr, date, season, compType, status, reason)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.savedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onAdminUpdateResult = { item, status, reason ->
                scope.launch {
                    mnRepo.adminManageResultTransaction(currentAthlete, item, status, reason)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onAdminEditResult = { item, event, opp, valStr, date, season, compType, status, reason ->
                scope.launch {
                    mnRepo.adminEditResultTransaction(currentAthlete, item, event, opp, valStr, date, season, compType, status, reason)
                        .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: strings.genericError) }
                }
            },
            onDismiss = { showTeamNewsResults = false }
        )
    }

    val myStatus = AccountStatus.fromKey(currentAthlete.accountStatus)
    if (!isAdminEmail && (myStatus == AccountStatus.SUSPENDED || myStatus == AccountStatus.REMOVED)) {
        SuspendedAccountScreen(
            economyStrings = economyStrings,
            status = myStatus,
            reason = currentAthlete.suspensionReason,
            suspendedUntilMs = currentAthlete.suspendedUntil?.toDate()?.time,
            nowMs = ecoNowMs,
            onSignOut = { signOut(credentialManager = credentialManager, scope = scope) }
        )
    }

    var allowInitialTermsModal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        kotlinx.coroutines.delay(400L)
        allowInitialTermsModal = true
    }
    if ((allowInitialTermsModal && termsAccepted == false) || showTermsReview) {
        com.example.ui.components.TermsAndFairPlayDialog(
            strings = finalPkgStrings,
            requireExplicitAccept = termsAccepted == false,
            onAccept = {
                onAcceptTerms()
                showTermsReview = false
            },
            onDismiss = { showTermsReview = false },
            language = selectedLanguage
        )
    }

    aiTargetProfile?.let { target ->
        val targetUid = target.userId.ifBlank { target.id }
        val isOwn = targetUid == currentUserId
        val viewerRole = if (isAdminEmail) JlsnRole.ADMIN else currentUserRole
        val canViewTarget = isOwn || viewerRole == JlsnRole.COACH || viewerRole == JlsnRole.MODERATOR || viewerRole == JlsnRole.ADMIN
        val attSummary = opsAttendance?.records?.get(targetUid)?.let { st ->
            "${opsAttendance?.dateKey}: $st"
        }
        val streakText = if (ecoConfig.economyFrozen) "Paused during economy freeze (admin review)" else "Active daily streak (platform rules)"
        com.example.ui.components.ProfileAiDialog(
            strings = finalPkgStrings,
            targetDisplayName = target.displayName.ifBlank { "JLSN Athlete" },
            isOnline = isOnline,
            hasPermission = canViewTarget,
            onAsk = { question ->
                if (isAdminEmail && !isOwn) {
                    adminViewModel.recordCustomAudit(
                        currentAthlete,
                        "PROFILE_AI_QUERY",
                        target.displayName.take(40),
                        "Admin queried read-only AI summary"
                    )
                }
                profileAiRepo.analyzeProfile(
                    viewerRole = viewerRole,
                    isViewingOwnProfile = isOwn,
                    targetProfile = target,
                    attendanceSummary = attSummary,
                    planTierLabel = if (isOwn) effectivePlanTier.name else null,
                    jlBalance = if (isOwn) effectiveJlBalance else null,
                    streakStatusLabel = if (isOwn) streakText else null,
                    question = question,
                    language = selectedLanguage
                )
            },
            onDismiss = { aiTargetProfile = null }
        )
    }

    activeMemberProfileUid?.let { targetUid ->
        val targetProfile = athletesMap[targetUid]
            ?: if (targetUid == currentUserId) currentAthlete
            else if (deepLinkedProfileFallback?.uid == targetUid) deepLinkedProfileFallback!!.toPublicProfileFallback()
            else AthleteProfile(
                id = targetUid,
                userId = targetUid,
                displayName = ""
            )
        val targetRole = rolesMap[targetUid] ?: JlsnRole.fromKey(targetProfile.role)
        val targetPosts = remember(allPosts, targetUid) {
            allPosts.filter { it.authorUid == targetUid }
        }
        val targetActiveNote = remember(storyNotes, targetUid, ecoNowMs) {
            storyNotes.firstOrNull { it.authorUid == targetUid && !it.isExpired(ecoNowMs) }
        }
        val targetPinnedCard by remember(cardsBundle.repo, targetUid) {
            cardsBundle.repo.observePinnedCardForUser(targetUid)
        }.collectAsStateWithLifecycle(initialValue = null)
        com.example.ui.screens.MemberProfileScreen(
            targetProfile = targetProfile,
            targetRole = targetRole,
            currentUser = currentAthlete,
            currentUserRole = currentUserRole,
            isTargetProJlActive = (targetUid == currentUserId) &&
                effectivePlanTier == com.example.data.PlanTier.PRO_JL &&
                (effectiveExpiresMs == null || effectiveExpiresMs > ecoNowMs),
            pinnedCard = targetPinnedCard,
            isViewerVerifiedAdmin = isAdminEmail,
            adminUids = jlnsAdminUids,
            posts = targetPosts,
            followersCount = if (targetUid == currentUserId) myFollowers.size else 0,
            followingCount = if (targetUid == currentUserId) followingIds.size else 0,
            isFollowingInitial = followingIds.contains(targetUid),
            isMuted = mutedUids.contains(targetUid),
            isBlocked = blockedUids.contains(targetUid),
            isOnline = isOnline,
            avatar3dMode = avatar3dEnabledPref,
            activeNote = targetActiveNote,
            selectedLanguage = selectedLanguage,
            isAdminBusy = isAdminBusy,
            onToggleAvatar3dMode = { en -> scope.launch { jpPrefs.setAvatar3dEnabled(en) } },
            onToggleFollowOptimistic = { profile, wasFollowing ->
                scope.launch {
                    socialRepo.toggleFollowOrRequest(currentAthlete, profile, wasFollowing)
                        .onSuccess { res ->
                            val msg = when (res) {
                                "REQUESTED" -> svStrings.requestedBtn
                                "FOLLOWED" -> svStrings.unfollowBtn
                                else -> svStrings.followBtn
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                }
            },
            onMessageMember = openDirectChat,
            onOpenEditOwnProfile = {
                activeMemberProfileUid = null
                deepLinkedProfileFallback = null
                currentTab = JlsnTab.PROFILE
            },
            onToggleMute = { uid -> scope.launch { jpPrefs.toggleMutedUid(uid) } },
            onToggleBlock = { uid -> scope.launch { jpPrefs.toggleBlockedUid(uid) } },
            onReportMember = { profile, reason ->
                adminViewModel.submitReport(
                    reporter = currentAthlete,
                    targetType = "USER",
                    targetId = targetUid,
                    parentPostId = null,
                    targetAuthorUid = targetUid,
                    targetAuthorName = profile.displayName,
                    targetPreview = "[PROFILE] @${profile.handle}",
                    reason = reason,
                    successMsg = adminStrings.reportSubmitted
                )
            },
            onAdminSaveRole = { newRole, reason ->
                adminViewModel.updateUserRoleWithReason(
                    actor = currentAthlete,
                    targetUid = targetUid,
                    targetName = targetProfile.displayName,
                    newRole = newRole,
                    reason = reason,
                    successMsg = rbacStrings.adminSavedSuccess
                )
            },
            onAdminSaveBlueBadge = { enabled, reason ->
                adminViewModel.toggleBlueBadgeWithReason(
                    actor = currentAthlete,
                    targetUid = targetUid,
                    targetName = targetProfile.displayName,
                    enabled = enabled,
                    reason = reason,
                    successMsg = rbacStrings.adminSavedSuccess
                )
            },
            onAdminSaveFeatureOverrides = { overrides, reason ->
                adminViewModel.updateFeatureOverridesWithReason(
                    actor = currentAthlete,
                    targetUid = targetUid,
                    targetName = targetProfile.displayName,
                    overrides = overrides,
                    reason = reason,
                    successMsg = rbacStrings.adminSavedSuccess
                )
            },
            onAdminManageVip = { action, days, reason ->
                adminViewModel.manageVipWithReason(
                    actor = currentAthlete,
                    targetUid = targetUid,
                    targetName = targetProfile.displayName,
                    action = action,
                    durationDays = days,
                    reason = reason,
                    successMsg = rbacStrings.adminSavedSuccess
                )
            },
            officialBadges = officialBadges,
            onStartCall = { peer, mode, videoAllowed ->
                val peerUid = peer.userId.ifBlank { peer.id }
                val sameTeam = currentAthlete.team.isNotBlank() && currentAthlete.team == peer.team
                val decision = com.example.data.CallAccessPolicy.evaluateCall(
                    callerUid = currentUserId,
                    callerRole = currentUserRole,
                    callerIsTeamManager = com.example.data.isTeamManagerKey(currentAthlete.role) ||
                        currentUserRole == com.example.data.JlsnRole.TEAM_MANAGER,
                    targetProfile = peer,
                    targetUid = peerUid,
                    isFollowingTarget = followingIds.contains(peerUid),
                    sameTeam = sameTeam,
                    adminUids = jlnsAdminUids
                )
                if (!decision.allowed) {
                    val msg = if (decision.reasonKey == "ADMIN_PROTECTED_NO_CALL") hxStrings.callAdminBlockedMsg else hxStrings.callFollowRequiredMsg
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                } else {
                    activeCallSession = Triple(peer, mode, videoAllowed && decision.videoAllowed)
                }
            },
            onBack = {
                activeMemberProfileUid = null
                deepLinkedProfileFallback = null
            }
        )
    }

    // ---------------- Expanded Feature Overlays ----------------
    val displayBalanceJl = (effectiveJlBalance + sessionDrawJlDelta).coerceAtLeast(0L)
    val displayDrawTickets = ((ecoWallet?.drawTickets ?: 0L) + ecoDrawTickets + sessionDrawTicketDelta).coerceAtLeast(0L)
    val displayRareTokens = ((ecoWallet?.rareTokens ?: 0L) + ecoRareTokens + sessionDrawRareDelta).coerceAtLeast(0L)

    ExpandedFeatureOverlays(
        selectedLanguage = selectedLanguage,
        currentUserId = currentUserId,
        currentAthlete = currentAthlete,
        currentUserRole = currentUserRole,
        isAdminEmail = isAdminEmail,
        jlnsAdminUids = jlnsAdminUids,
        athletes = athletes,
        activeMemberProfileUid = activeMemberProfileUid,
        activeInAppThemePref = activeInAppThemePref,
        ownedInAppThemesPref = ownedInAppThemesPref,
        liveGamesEnabledPref = liveGamesEnabledPref,
        officialBadges = officialBadges,
        teamsCommandState = teamsCommandState,
        closedTeamIds = closedTeamIds,
        unlockedTeamSession = unlockedTeamSession,
        displayBalanceJl = displayBalanceJl,
        displayDrawTickets = displayDrawTickets,
        displayRareTokens = displayRareTokens,
        effectiveJlBalance = effectiveJlBalance,
        showInAppThemes = showInAppThemes,
        showRemoteController = showRemoteController,
        showLiveGames = showLiveGames,
        showFourDraws = showFourDraws,
        showBadgeStudio = showBadgeStudio,
        showTeamsCommandCenter = showTeamsCommandCenter,
        activeCallSession = activeCallSession,
        jpPrefs = jpPrefs,
        adminViewModel = adminViewModel,
        onAdjustDrawDeltas = { jlDelta, ticketDelta, rareDelta ->
            sessionDrawJlDelta = (sessionDrawJlDelta + jlDelta).coerceAtLeast(-effectiveJlBalance)
            sessionDrawTicketDelta += ticketDelta
            sessionDrawRareDelta = (sessionDrawRareDelta + rareDelta).coerceAtLeast(0L)
        },
        onPurchaseThemeJl = { costJl -> sessionDrawJlDelta -= costJl },
        onDismissThemes = { showInAppThemes = false },
        onDismissRemote = { showRemoteController = false },
        onDismissGames = { showLiveGames = false },
        onDismissDraws = { showFourDraws = false },
        onDismissBadgeStudio = { showBadgeStudio = false },
        onHangUpCall = { activeCallSession = null },
        onUnlockSession = { unlockedTeamSession = it },
        onDismissTeamsCenter = { showTeamsCommandCenter = false },
        followingIds = followingIds,
        blockedUids = blockedUids,
        drawFlags = com.example.data.DrawToggleFlags.fromSystemConfig(ecoConfig),
        teamPubBundle = teamPubBundle,
        showTeamBadgeControlSheet = showTeamBadgeControlSheet,
        activePublicTeamStory = activePublicTeamStory,
        onOpenTeamBadgeControl = { showTeamBadgeControlSheet = true },
        onDismissTeamBadgeControl = { showTeamBadgeControlSheet = false },
        onDismissPublicTeamStory = { activePublicTeamStory = null }
    )
}

@Composable
private fun ExpandedFeatureOverlays(
    selectedLanguage: AppLanguage,
    currentUserId: String,
    currentAthlete: AthleteProfile,
    currentUserRole: com.example.data.JlsnRole,
    isAdminEmail: Boolean,
    jlnsAdminUids: Set<String>,
    athletes: List<AthleteProfile>,
    activeMemberProfileUid: String?,
    activeInAppThemePref: String,
    ownedInAppThemesPref: Set<String>,
    liveGamesEnabledPref: Boolean,
    officialBadges: List<com.example.data.JlnsBadgeItem>,
    teamsCommandState: com.example.data.TeamsCommandState,
    closedTeamIds: Set<String>,
    unlockedTeamSession: com.example.data.GateUnlockSession?,
    displayBalanceJl: Long,
    displayDrawTickets: Long,
    displayRareTokens: Long,
    effectiveJlBalance: Long,
    showInAppThemes: Boolean,
    showRemoteController: Boolean,
    showLiveGames: Boolean,
    showFourDraws: Boolean,
    showBadgeStudio: Boolean,
    showTeamsCommandCenter: Boolean,
    activeCallSession: Triple<AthleteProfile, com.example.data.CallMode, Boolean>?,
    jpPrefs: PreferencesRepository,
    adminViewModel: AdminViewModel,
    onAdjustDrawDeltas: (Long, Long, Long) -> Unit,
    onPurchaseThemeJl: (Long) -> Unit,
    onDismissThemes: () -> Unit,
    onDismissRemote: () -> Unit,
    onDismissGames: () -> Unit,
    onDismissDraws: () -> Unit,
    onDismissBadgeStudio: () -> Unit,
    onHangUpCall: () -> Unit,
    onUnlockSession: (com.example.data.GateUnlockSession?) -> Unit,
    onDismissTeamsCenter: () -> Unit,
    followingIds: Set<String> = emptySet(),
    blockedUids: Set<String> = emptySet(),
    drawFlags: com.example.data.DrawToggleFlags = com.example.data.DrawToggleFlags(),
    teamPubBundle: com.example.ui.screens.TeamPublishingBundle,
    showTeamBadgeControlSheet: Boolean = false,
    activePublicTeamStory: com.example.data.TeamPublicStory? = null,
    onOpenTeamBadgeControl: () -> Unit = {},
    onDismissTeamBadgeControl: () -> Unit = {},
    onDismissPublicTeamStory: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val overlayContext = androidx.compose.ui.platform.LocalContext.current

    if (showInAppThemes) {
        com.example.ui.screens.InAppThemesDialog(
            selectedLanguage = selectedLanguage,
            currentRole = currentUserRole,
            isTeamManager = com.example.data.isTeamManagerKey(currentAthlete.role) ||
                currentUserRole == com.example.data.JlsnRole.TEAM_MANAGER,
            isVerifiedAdmin = isAdminEmail,
            activeThemeKey = activeInAppThemePref,
            ownedThemeKeys = ownedInAppThemesPref,
            balanceJl = displayBalanceJl,
            onSelectOrPurchase = { preset, isAlreadyOwned ->
                scope.launch {
                    if (!isAlreadyOwned && preset.costJl > 0L && !isAdminEmail) {
                        // Server mirror: real purchase must run via atomic Firestore transaction checking balance.
                        onPurchaseThemeJl(preset.costJl)
                        jpPrefs.addOwnedInAppTheme(preset.key)
                    }
                    jpPrefs.setActiveInAppTheme(preset.key)
                    onDismissThemes()
                }
            },
            onDismiss = onDismissThemes
        )
    }

    if (showRemoteController) {
        com.example.ui.screens.RemoteControllerScreen(
            selectedLanguage = selectedLanguage,
            currentUid = currentUserId,
            capability = com.example.data.RemoteControllerPolicy.resolveCapability(
                role = currentUserRole,
                overrides = currentAthlete.featureOverrides,
                isTeamManager = com.example.data.isTeamManagerKey(currentAthlete.role) ||
                    currentUserRole == com.example.data.JlsnRole.TEAM_MANAGER,
                isVerifiedAdmin = isAdminEmail
            ),
            onBack = onDismissRemote
        )
    }

    if (showLiveGames) {
        val playerSafeName = remember(currentAthlete) {
            with(currentAthlete) {
                val clean = displayName.trim()
                if (clean.isNotBlank() && !clean.contains("@")) clean
                else handle.trim().removePrefix("@").takeIf { it.isNotBlank() && !it.contains("@") } ?: "JLSN Member"
            }
        }
        com.example.ui.screens.LiveGamesHubScreen(
            selectedLanguage = selectedLanguage,
            playerDisplayName = playerSafeName,
            gamesEnabled = liveGamesEnabledPref,
            isVerifiedAdmin = isAdminEmail,
            onAdminToggleGames = { en ->
                scope.launch {
                    jpPrefs.setLiveGamesEnabled(en)
                    adminViewModel.recordCustomAudit(currentAthlete, "LIVE_GAMES_SWITCH", "live_games", "enabled=$en")
                }
            },
            closedTeamIds = closedTeamIds,
            playerTeamId = currentAthlete.team,
            currentUid = currentUserId,
            userRole = currentUserRole,
            isTeamManagerFlag = com.example.data.isTeamManagerKey(currentAthlete.role) ||
                currentUserRole == com.example.data.JlsnRole.TEAM_MANAGER,
            onBack = onDismissGames
        )
    }

    if (showFourDraws) {
        val isTmFlag = com.example.data.isTeamManagerKey(currentAthlete.role) ||
            currentUserRole == com.example.data.JlsnRole.TEAM_MANAGER
        val ownTeamGuid = remember(teamsCommandState.teams, currentAthlete.team, currentUserRole, isTmFlag, isAdminEmail) {
            if (!com.example.data.ScopedDrawPolicy.canShowTeamGuid(currentUserRole, isTmFlag, "00", isAdminEmail)) {
                ""
            } else {
                teamsCommandState.teams.firstOrNull { it.teamId == currentAthlete.team }?.guid.orEmpty()
            }
        }
        com.example.ui.screens.FourDrawsDetailScreen(
            selectedLanguage = selectedLanguage,
            balanceJl = displayBalanceJl,
            drawTickets = displayDrawTickets,
            rareTokens = displayRareTokens,
            isTeamClosed = closedTeamIds.contains(currentAthlete.team),
            currentUid = currentUserId,
            actorDisplayName = currentAthlete.safePublicDisplayName(),
            userRole = currentUserRole,
            isTeamManagerFlag = isTmFlag,
            isVerifiedAdmin = isAdminEmail,
            teamGuid = ownTeamGuid,
            drawFlags = drawFlags,
            onApplyLocalDrawResult = { result ->
                onAdjustDrawDeltas(result.jlDelta, result.ticketDelta, result.rareTokenDelta)
            },
            onBack = onDismissDraws
        )
    }

    if (showBadgeStudio && isAdminEmail) {
        com.example.ui.screens.BadgeStudioDialog(
            selectedLanguage = selectedLanguage,
            badges = officialBadges,
            targetMemberUid = activeMemberProfileUid ?: currentUserId,
            isVerifiedAdmin = isAdminEmail,
            onUpdateBadges = { updated ->
                scope.launch {
                    jpPrefs.saveCustomBadgesRaw(com.example.data.ExpandedStoreCodec.encodeBadges(updated))
                    adminViewModel.recordCustomAudit(currentAthlete, "BADGE_STUDIO_UPDATE", "badges", "count=${updated.size}")
                }
            },
            onDismiss = onDismissBadgeStudio
        )
    }

    com.example.agora.JlsnCallOverlaysHost(
        selectedLanguage = selectedLanguage,
        currentUserId = currentUserId,
        currentAthlete = currentAthlete,
        currentUserRole = currentUserRole,
        athletes = athletes,
        followingIds = followingIds,
        jlnsAdminUids = jlnsAdminUids,
        blockedUids = blockedUids,
        legacyActiveCall = activeCallSession,
        onClearLegacyCall = onHangUpCall,
        onShowMessage = { msg ->
            android.widget.Toast.makeText(
                overlayContext,
                msg,
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    )

    if (showTeamsCommandCenter) {
        com.example.ui.screens.TeamsCommandCenterScreen(
            selectedLanguage = selectedLanguage,
            state = teamsCommandState,
            currentUser = currentAthlete,
            currentUserRole = currentUserRole,
            isVerifiedAdmin = isAdminEmail,
            members = athletes,
            unlockedSession = unlockedTeamSession,
            onUpdateState = { nextState, auditSummary ->
                scope.launch {
                    jpPrefs.saveTeamsCommandStateRaw(com.example.data.TeamsStoreCodec.encode(nextState))
                    if (isAdminEmail) {
                        val latestAudit = nextState.auditEvents.firstOrNull()
                        adminViewModel.recordCustomAudit(
                            currentAthlete,
                            latestAudit?.action ?: "TEAMS_COMMAND_OP",
                            latestAudit?.teamId?.ifBlank { "teams_command" } ?: "teams_command",
                            auditSummary.ifBlank { latestAudit?.details.orEmpty() }
                        )
                    }
                }
            },
            onUnlockSession = onUnlockSession,
            publicTeamStories = teamPubBundle.publicStories,
            archiveItems = teamPubBundle.archiveItems,
            onPublishAsTeam = { targetTeam, isStory, pubScope, caption, mediaPreset ->
                scope.launch {
                    val res = if (isStory) {
                        teamPubBundle.repo.publishTeamStory24h(targetTeam.teamId, pubScope, caption, mediaPreset)
                    } else {
                        teamPubBundle.repo.publishTeamPost(targetTeam.teamId, pubScope, caption, mediaPreset)
                    }
                    res.onFailure { err ->
                        android.widget.Toast.makeText(overlayContext, err.localizedMessage ?: "ERR_PUBLISH", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            },
            onRecordStoryView = { sid ->
                scope.launch { teamPubBundle.repo.recordStoryView(sid, currentAthlete, currentUserRole) }
            },
            onLoadStoryViewers = { sid ->
                teamPubBundle.repo.fetchStoryViewers(sid).getOrDefault(emptyList())
            },
            onAdminModerateTeamStory = if (isAdminEmail) { sid, action ->
                scope.launch {
                    teamPubBundle.repo.adminModerateTeamContent("story", sid, action, "admin_teams_center")
                }
            } else null,
            onOpenAdminBadgeControl = if (isAdminEmail) onOpenTeamBadgeControl else null,
            onBack = onDismissTeamsCenter
        )
    }

    com.example.ui.screens.TeamAdminBadgeSheetHost(
        visible = showTeamBadgeControlSheet,
        selectedLanguage = selectedLanguage,
        isVerifiedAdmin = isAdminEmail,
        teamsCommandState = teamsCommandState,
        bundle = teamPubBundle,
        onUpdateLocalTeamsState = { nextState, auditSummary ->
            scope.launch {
                jpPrefs.saveTeamsCommandStateRaw(com.example.data.TeamsStoreCodec.encode(nextState))
                adminViewModel.recordCustomAudit(currentAthlete, "TEAM_VERIFY_BADGE_UPDATE", "teams", auditSummary)
            }
        },
        onShowMessage = { msg ->
            android.widget.Toast.makeText(overlayContext, msg, android.widget.Toast.LENGTH_SHORT).show()
        },
        onDismiss = onDismissTeamBadgeControl
    )

    com.example.ui.screens.PublicTeamStoryModalHost(
        story = activePublicTeamStory,
        teams = teamsCommandState.teams,
        selectedLanguage = selectedLanguage,
        currentAthlete = currentAthlete,
        currentUserRole = currentUserRole,
        isVerifiedAdmin = isAdminEmail,
        bundle = teamPubBundle,
        onShowMessage = { msg ->
            android.widget.Toast.makeText(overlayContext, msg, android.widget.Toast.LENGTH_SHORT).show()
        },
        onDismiss = onDismissPublicTeamStory
    )
}

@Composable
private fun AdminConsoleOverlayHost(
    adminStrings: com.example.localization.AdminStrings,
    strings: com.example.localization.AppStrings,
    economyStrings: com.example.localization.EconomyStrings,
    reelsStrings: com.example.localization.ReelsAndDhaivStrings,
    finalPkgStrings: com.example.localization.FinalPackageStrings,
    jpStrings: com.example.localization.JlnsPlusStrings,
    rbacStrings: com.example.localization.RbacStrings,
    mnStrings: com.example.localization.MarketNewsStrings,
    selectedLanguage: AppLanguage,
    hasLiveAdminAccess: Boolean,
    adminDemoMode: Boolean,
    adminDemoState: com.example.data.AdminPreviewState?,
    currentUserRole: com.example.data.JlsnRole,
    currentAthlete: AthleteProfile,
    adminInitialTab: Int,
    displayModePaused: Boolean,
    athletes: List<AthleteProfile>,
    rolesMap: Map<String, com.example.data.JlsnRole>,
    verificationRequests: List<com.example.data.VerificationRequest>,
    joinRequests: List<com.example.data.JoinRequest>,
    reports: List<com.example.data.ModerationReport>,
    auditLogs: List<com.example.data.AuditLogEntry>,
    announcements: List<com.example.data.CoachAnnouncement>,
    isAdminBusy: Boolean,
    ecoConfig: com.example.data.SystemConfig,
    ecoDhaivResult: com.example.data.DhaivAnalysisResult?,
    ecoDhaivLoading: Boolean,
    ecoDhaivError: String?,
    opsAttendance: com.example.data.DailyAttendance?,
    effectivePlanTier: com.example.data.PlanTier,
    adminReferrals: List<com.example.data.ReferralEntry>,
    adminListings: List<com.example.data.MarketListing>,
    teamNewsItems: List<com.example.data.TeamNewsItem>,
    teamResultItems: List<com.example.data.TeamResultItem>,
    marketReviewProcessingIds: Set<String>,
    marketReviewError: String?,
    liveGamesEnabledPref: Boolean,
    adminViewModel: AdminViewModel,
    economyViewModel: com.example.viewmodel.EconomyViewModel,
    socialRepo: com.example.data.SocialAndReferralRepository,
    mnRepo: com.example.data.MarketAndNewsRepository,
    jpPrefs: PreferencesRepository,
    snackbarHostState: SnackbarHostState,
    onToggleAdminDemoMode: (Boolean) -> Unit,
    onUpdateApexFrozen: (Boolean) -> Unit,
    onUpdateApexExpiry: (Long) -> Unit,
    onSetMarketReviewError: (String?) -> Unit,
    onSetMarketReviewProcessingIds: (Set<String>) -> Unit,
    onOpenBadgeStudio: () -> Unit,
    onOpenTeamBadgeControl: () -> Unit = {},
    onOpenThemesManager: () -> Unit,
    onOpenDrawsOverview: () -> Unit,
    onOpenTeamsCenter: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeRoles = if (adminDemoMode) adminDemoState?.roles ?: rolesMap else rolesMap
    val activeMembers = if (adminDemoMode) adminDemoState?.members ?: athletes else athletes
    val activeVerifyReqs = if (adminDemoMode) adminDemoState?.verificationRequests ?: verificationRequests else verificationRequests
    val activeJoinReqs = if (adminDemoMode) adminDemoState?.joinRequests ?: joinRequests else joinRequests
    val activeReports = if (adminDemoMode) adminDemoState?.reports ?: reports else reports
    val activeAuditLogs = if (adminDemoMode) adminDemoState?.auditLogs ?: auditLogs else auditLogs
    val activeAnnouncements = if (adminDemoMode) adminDemoState?.announcements ?: announcements else announcements

    AdminConsoleScreen(
        adminStrings = adminStrings,
        hasLiveAccess = hasLiveAdminAccess,
        isDemoMode = adminDemoMode,
        currentUserRole = currentUserRole,
        initialTab = adminInitialTab,
        displayModePaused = displayModePaused,
        members = activeMembers,
        rolesMap = activeRoles,
        verificationRequests = activeVerifyReqs,
        joinRequests = activeJoinReqs,
        reports = activeReports,
        auditLogs = activeAuditLogs,
        announcements = activeAnnouncements,
        isBusy = isAdminBusy,
        onToggleDemoMode = { enabled ->
            if (BuildConfig.DEBUG) {
                onToggleAdminDemoMode(enabled)
                adminViewModel.syncDemoMode(enabled, currentAthlete)
            }
        },
        onAssignRole = { targetUid, targetName, newRole ->
            adminViewModel.assignRole(
                actor = currentAthlete,
                targetUid = targetUid,
                targetName = targetName,
                newRole = newRole,
                successMsg = adminStrings.roleUpdated
            )
        },
        onReviewVerification = { req, status, reason ->
            adminViewModel.reviewVerification(
                actor = currentAthlete,
                request = req,
                status = status,
                reason = reason,
                successMsg = adminStrings.reviewActionSaved
            )
        },
        onReviewJoin = { req, status, reason ->
            adminViewModel.reviewJoinRequest(
                actor = currentAthlete,
                request = req,
                status = status,
                reason = reason,
                successMsg = adminStrings.reviewActionSaved
            )
        },
        onHandleReport = { report, action, note, warnings ->
            adminViewModel.handleReport(
                actor = currentAthlete,
                report = report,
                action = action,
                note = note,
                targetCurrentWarnings = warnings,
                successMsg = adminStrings.reviewActionSaved
            )
        },
        onUpdateMemberStatus = { targetUid, targetName, status, reason ->
            adminViewModel.updateMemberStatus(
                actor = currentAthlete,
                targetUid = targetUid,
                targetName = targetName,
                status = status,
                reason = reason,
                successMsg = adminStrings.memberStatusUpdated
            )
        },
        onExportCsv = { list ->
            val csv = AdminViewModel.buildMembersCsv(list, activeRoles)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "JLSN_Track_Members.csv")
                putExtra(Intent.EXTRA_TEXT, csv)
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, adminStrings.exportCsv))
            }
            adminViewModel.recordCsvExport(currentAthlete, list.size)
            adminViewModel.postToast(adminStrings.csvExported)
        },
        onPublishBulletin = { title, body, priority, pinned ->
            adminViewModel.publishOfficialAnnouncement(
                actor = currentAthlete,
                title = title,
                body = body,
                priority = priority,
                pinned = pinned,
                successMsg = adminStrings.bulletinPublished
            )
        },
        economyStrings = economyStrings,
        reelsStrings = reelsStrings,
        systemConfig = ecoConfig,
        dhaivResult = ecoDhaivResult,
        dhaivLoading = ecoDhaivLoading,
        dhaivError = ecoDhaivError,
        onAdjustJl = { uid, delta, reason ->
            economyViewModel.adminAdjustJl(uid, delta, reason, adminStrings.memberStatusUpdated)
        },
        onGrantPlan = { uid, tier, days ->
            economyViewModel.adminGrantPlan(uid, tier, days, adminStrings.memberStatusUpdated)
        },
        onSaveSystemConfig = { cfg ->
            economyViewModel.adminSaveSystemConfig(cfg, adminStrings.memberStatusUpdated)
        },
        onSuspendUser = { uid, status, hours, reason ->
            economyViewModel.adminSuspendMember(uid, status, hours, reason, adminStrings.memberStatusUpdated)
        },
        onExportSeasonReport = {
            val reportText = buildString {
                appendLine("JLSN Track Seasonal Report")
                appendLine("Members: ${activeMembers.size}")
                appendLine("Open Reports: ${activeReports.count { it.status == "OPEN" }}")
                appendLine("Pending Verifications: ${activeVerifyReqs.count { it.status == "PENDING" }}")
                appendLine("Economy Frozen: ${ecoConfig.economyFrozen}")
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "JLSN_Season_Report.txt")
                putExtra(Intent.EXTRA_TEXT, reportText)
            }
            runCatching { context.startActivity(Intent.createChooser(shareIntent, economyStrings.adminExportSeasonReport)) }
        },
        onExportMonthlyCsv = {
            val csv = com.example.ui.components.buildMonthlyBackupCsv(
                members = activeMembers,
                attendance = opsAttendance,
                reports = activeReports,
                systemConfig = ecoConfig,
                currentPlanTier = effectivePlanTier
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "JLSN_Track_Monthly_Backup.csv")
                putExtra(Intent.EXTRA_TEXT, csv)
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, finalPkgStrings.backupExportCsvBtn))
                adminViewModel.recordCustomAudit(currentAthlete, "MONTHLY_CSV_EXPORT", "${activeMembers.size} members", "Exported monthly summary CSV")
                adminViewModel.postToast(finalPkgStrings.backupExportedToast)
            }.onFailure {
                adminViewModel.postToast(finalPkgStrings.backupExportError)
            }
        },
        onExportMonthlyPdf = {
            com.example.ui.components.exportMonthlySummaryPdf(
                context = context,
                title = finalPkgStrings.backupExportPdfBtn,
                members = activeMembers,
                attendance = opsAttendance,
                reports = activeReports,
                systemConfig = ecoConfig,
                currentPlanTier = effectivePlanTier
            ).onSuccess {
                adminViewModel.recordCustomAudit(currentAthlete, "MONTHLY_PDF_EXPORT", "${activeMembers.size} members", "Exported monthly summary PDF")
                adminViewModel.postToast(finalPkgStrings.backupExportedToast)
            }.onFailure {
                adminViewModel.postToast(finalPkgStrings.backupExportError)
            }
        },
        onDhaivTriage = {
            economyViewModel.runDhaivTriage(activeReports, selectedLanguage) { act, target, details ->
                adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
            }
        },
        onDhaivVerifyCheck = {
            economyViewModel.runDhaivVerifyCheck(activeVerifyReqs, selectedLanguage) { act, target, details ->
                adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
            }
        },
        onDhaivDailyBrief = {
            economyViewModel.runDhaivDailyBrief(
                membersCount = activeMembers.size,
                openReports = activeReports.count { it.status == "OPEN" },
                pendingVerify = activeVerifyReqs.count { it.status == "PENDING" || it.status == "REVIEW" },
                lang = selectedLanguage
            ) { act, target, details ->
                adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
            }
        },
        onAdjustApexTokens = { targetUid, action, amount, reason ->
            val updStrings = com.example.localization.updatePackageStringsFor(selectedLanguage)
            economyViewModel.adminAdjustApexTokens(
                targetUid = targetUid,
                action = action,
                amount = amount,
                reason = reason,
                okMsg = updStrings.adminApexReceiptSaved,
                onAuditLog = { act, target, details ->
                    adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
                }
            )
        },
        onSetApexFreeze = { targetUid, frozen, reason ->
            val updStrings = com.example.localization.updatePackageStringsFor(selectedLanguage)
            economyViewModel.adminSetApexFreeze(
                targetUid = targetUid,
                frozen = frozen,
                reason = reason,
                okMsg = updStrings.adminApexReceiptSaved,
                onLocalApplied = { fr -> onUpdateApexFrozen(fr) },
                onAuditLog = { act, target, details ->
                    adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
                }
            )
        },
        onSetApexDuration = { targetUid, days, reason ->
            val updStrings = com.example.localization.updatePackageStringsFor(selectedLanguage)
            economyViewModel.adminSetApexDuration(
                targetUid = targetUid,
                durationDays = days,
                reason = reason,
                okMsg = updStrings.adminApexReceiptSaved,
                onLocalApplied = { ms -> onUpdateApexExpiry(ms) },
                onAuditLog = { act, target, details ->
                    adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
                }
            )
        },
        onManageJlnsPlus = { targetUid, action, days, reason ->
            economyViewModel.adminManageJlnsPlus(
                adminName = currentAthlete.displayName,
                targetUid = targetUid,
                action = action,
                durationDays = days,
                reason = reason,
                okMsg = jpStrings.adminSuccessMsg,
                onLocalApplied = { expMs, frz ->
                    scope.launch {
                        jpPrefs.setJlnsPlusLocalExpiry(expMs)
                        jpPrefs.setJlnsPlusLocalFrozen(frz)
                    }
                },
                onAuditLog = { act, target, details ->
                    adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
                }
            )
        },
        onSaveJlnsPlusPrices = { p7, p30, p90 ->
            economyViewModel.adminSaveJlnsPlusPrices(
                price7d = p7,
                price30d = p30,
                price90d = p90,
                okMsg = jpStrings.adminSuccessMsg,
                onAuditLog = { act, target, details ->
                    adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
                }
            )
        },
        adminReferrals = adminReferrals,
        onSaveReferralConfig = { enabled, rewardApex, monthlyCap ->
            economyViewModel.adminSaveSystemConfig(
                ecoConfig.copy(
                    referralProgramEnabled = enabled,
                    referralRewardApexTkn = rewardApex,
                    referralMonthlyCap = monthlyCap
                ),
                adminStrings.memberStatusUpdated
            )
        },
        onManageReferral = { entry, action, reason ->
            scope.launch {
                socialRepo.adminManageReferralTransaction(
                    actor = currentAthlete,
                    entry = entry,
                    action = action,
                    rewardAmount = ecoConfig.referralRewardApexTkn,
                    monthlyCap = ecoConfig.referralMonthlyCap,
                    reason = reason
                ).onSuccess {
                    snackbarHostState.showSnackbar(adminStrings.reviewActionSaved)
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: strings.genericError)
                }
            }
        },
        onSaveRoleWithReason = { targetUid, targetName, newRole, reason ->
            adminViewModel.updateUserRoleWithReason(
                actor = currentAthlete,
                targetUid = targetUid,
                targetName = targetName,
                newRole = newRole,
                reason = reason,
                successMsg = rbacStrings.adminSavedSuccess
            )
        },
        onManageVip = { targetUid, targetName, action, durationDays, reason ->
            adminViewModel.manageVipWithReason(
                actor = currentAthlete,
                targetUid = targetUid,
                targetName = targetName,
                action = action,
                durationDays = durationDays,
                reason = reason,
                successMsg = rbacStrings.adminSavedSuccess
            )
        },
        marketNewsStrings = mnStrings,
        adminMarketListings = adminListings,
        adminTeamNews = teamNewsItems,
        adminTeamResults = teamResultItems,
        marketReviewProcessingIds = marketReviewProcessingIds,
        marketReviewError = marketReviewError,
        onClearMarketReviewError = { onSetMarketReviewError(null) },
        onAdminReviewListing = { listing, approve, reason ->
            if (!hasLiveAdminAccess) {
                onSetMarketReviewError("Exclusive jlns-admin privilege required")
            } else {
                onSetMarketReviewError(null)
                onSetMarketReviewProcessingIds(marketReviewProcessingIds + listing.id)
                scope.launch {
                    try {
                        mnRepo.adminReviewListingTransaction(currentAthlete, listing, approve, reason)
                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                            .onFailure { err ->
                                val msg = err.localizedMessage ?: strings.genericError
                                onSetMarketReviewError(msg)
                                snackbarHostState.showSnackbar(msg)
                            }
                    } finally {
                        onSetMarketReviewProcessingIds(marketReviewProcessingIds - listing.id)
                    }
                }
            }
        },
        onAdminReviewNews = { item, status, pin, reason ->
            if (!hasLiveAdminAccess) {
                onSetMarketReviewError("Exclusive jlns-admin privilege required")
            } else {
                onSetMarketReviewError(null)
                onSetMarketReviewProcessingIds(marketReviewProcessingIds + item.id)
                scope.launch {
                    try {
                        mnRepo.adminManageNewsTransaction(currentAthlete, item, status, pin, reason)
                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                            .onFailure { err ->
                                val msg = err.localizedMessage ?: strings.genericError
                                onSetMarketReviewError(msg)
                                snackbarHostState.showSnackbar(msg)
                            }
                    } finally {
                        onSetMarketReviewProcessingIds(marketReviewProcessingIds - item.id)
                    }
                }
            }
        },
        onAdminReviewResult = { item, status, reason ->
            if (!hasLiveAdminAccess) {
                onSetMarketReviewError("Exclusive jlns-admin privilege required")
            } else {
                onSetMarketReviewError(null)
                onSetMarketReviewProcessingIds(marketReviewProcessingIds + item.id)
                scope.launch {
                    try {
                        mnRepo.adminManageResultTransaction(currentAthlete, item, status, reason)
                            .onSuccess { snackbarHostState.showSnackbar(mnStrings.marketReviewedMsg) }
                            .onFailure { err ->
                                val msg = err.localizedMessage ?: strings.genericError
                                onSetMarketReviewError(msg)
                                snackbarHostState.showSnackbar(msg)
                            }
                    } finally {
                        onSetMarketReviewProcessingIds(marketReviewProcessingIds - item.id)
                    }
                }
            }
        },
        liveGamesEnabled = liveGamesEnabledPref,
        onToggleLiveGames = { en ->
            scope.launch {
                jpPrefs.setLiveGamesEnabled(en)
                adminViewModel.recordCustomAudit(currentAthlete, "LIVE_GAMES_SWITCH", "live_games", "enabled=$en")
            }
        },
        onOpenBadgeStudio = onOpenBadgeStudio,
        onOpenTeamBadgeControl = onOpenTeamBadgeControl,
        onOpenThemesManager = onOpenThemesManager,
        onOpenDrawsOverview = onOpenDrawsOverview,
        onOpenTeamsCenter = onOpenTeamsCenter,
        onDismiss = onDismiss
    )
}

@Composable
private fun StartupRecoveryScreen(
    selectedLanguage: AppLanguage,
    errorDetail: String? = null,
    onRetry: () -> Unit
) {
    val title = when (selectedLanguage) {
        AppLanguage.AR -> "تعذر تهيئة الاتصال السحابي"
        AppLanguage.FR -> "Connexion cloud indisponible"
        AppLanguage.EN -> "Cloud Startup Unavailable"
    }
    val message = when (selectedLanguage) {
        AppLanguage.AR -> "تعذر بدء خدمات التطبيق على هذا الجهاز. تحقق من اتصال الإنترنت أو إعدادات Firebase ثم أعد المحاولة."
        AppLanguage.FR -> "Impossible de démarrer les services sur cet appareil. Vérifiez votre connexion ou la configuration Firebase puis réessayez."
        AppLanguage.EN -> "Could not start app services on this device. Check your internet connection or Firebase configuration and try again."
    }
    val retryLabel = when (selectedLanguage) {
        AppLanguage.AR -> "إعادة المحاولة"
        AppLanguage.FR -> "Réessayer"
        AppLanguage.EN -> "Retry"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            JlsnAppLogo(
                size = 56.dp,
                cornerRadius = 16.dp,
                borderColor = StadiumGoldBright.copy(alpha = 0.45f),
                borderWidth = 1.dp,
                elevation = 8.dp,
                contentDescription = "JLSN Track"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = title,
                tint = StadiumGoldBright,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!errorDetail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("startup_retry_button")
            ) {
                Text(retryLabel)
            }
        }
    }
}

@Composable
private fun JlsnMessagesOverlayHost(
    selectedLanguage: AppLanguage = AppLanguage.AR,
    followingIds: Set<String> = emptySet(),
    followerIds: Set<String> = emptySet(),
    currentUserRole: JlsnRole = JlsnRole.MEMBER,
    conversationsState: com.example.data.UiState<List<com.example.data.Conversation>>,
    messagesState: com.example.data.UiState<List<com.example.data.DirectMessage>>,
    athletes: List<AthleteProfile>,
    coachUids: Set<String>,
    currentUserId: String,
    activePeerUid: String?,
    currentAthlete: AthleteProfile,
    viewModel: JlsnViewModel,
    adminViewModel: com.example.viewmodel.AdminViewModel,
    jpPrefs: PreferencesRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    snackbarHostState: SnackbarHostState,
    chatSessionStrings: com.example.localization.ChatAndSessionStrings,
    adminReportSubmittedMsg: String,
    jpActiveNow: Boolean,
    customChatFontEffective: String,
    customChatTextColorKey: String = "DEFAULT",
    deletedMsgIds: Set<String>,
    pinnedMessagesMap: Map<String, com.example.data.PinnedMessageRef>,
    mutedUntilMap: Map<String, Long>,
    blockedUids: Set<String>,
    apexCustomization: com.example.ui.components.ApexCustomizationState,
    onSwitchApexSlot: (String) -> Unit,
    jlnsPlusActive: Boolean,
    ghostChatEnabled: Boolean,
    adminUids: Set<String>,
    chatWallpapers: Map<String, String>,
    mediaQualityKey: String,
    onOpenPeerProfile: ((String) -> Unit)?,
    deletedReelIds: Set<String>,
    onOpenSharedReel: (com.example.data.DirectMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val hostContext = androidx.compose.ui.platform.LocalContext.current
    MessagesScreen(
        conversationsState = conversationsState,
        messagesState = messagesState,
        athletes = athletes,
        coachUids = coachUids,
        currentUserId = currentUserId,
        activePeerUid = activePeerUid,
        followingIds = followingIds,
        followerIds = followerIds,
        currentUserRole = currentUserRole,
        onSelectPeer = { viewModel.openChat(it) },
        onBackFromChat = { viewModel.closeChat() },
        onSendMessage = { peerUid, peerName, text ->
            if (blockedUids.contains(peerUid)) {
                scope.launch { snackbarHostState.showSnackbar(chatSessionStrings.blockedCannotSendToast) }
            } else {
                val encodedStyle = if (jpActiveNow) {
                    com.example.data.KairoFontColorCodec.encode(customChatFontEffective, customChatTextColorKey)
                } else null
                viewModel.sendDirectMessage(
                    otherUid = peerUid,
                    otherName = peerName,
                    text = text,
                    fontStyle = encodedStyle
                )
            }
        },
        onSendMessageWithReply = { peerUid, peerName, text, replyTo ->
            if (blockedUids.contains(peerUid)) {
                scope.launch { snackbarHostState.showSnackbar(chatSessionStrings.blockedCannotSendToast) }
            } else {
                val encodedStyle = if (jpActiveNow) {
                    com.example.data.KairoFontColorCodec.encode(customChatFontEffective, customChatTextColorKey)
                } else null
                viewModel.sendDirectMessage(
                    otherUid = peerUid,
                    otherName = peerName,
                    text = text,
                    fontStyle = encodedStyle,
                    replyTo = replyTo
                )
            }
        },
        onSendMediaMessage = { peerUid, peerName, messageType, previewLabel, audioUrl, durationSec, imageUrl, storagePath, viewLimit, replyTo, onResult ->
            if (blockedUids.contains(peerUid)) {
                scope.launch { snackbarHostState.showSnackbar(chatSessionStrings.blockedCannotSendToast) }
                onResult(kotlin.Result.failure(IllegalStateException(chatSessionStrings.blockedCannotSendToast)))
            } else {
                viewModel.sendMediaDirectMessage(
                    otherUid = peerUid,
                    otherName = peerName,
                    messageType = messageType,
                    previewLabel = previewLabel,
                    audioUrl = audioUrl,
                    durationSec = durationSec,
                    imageUrl = imageUrl,
                    storagePath = storagePath,
                    viewLimit = viewLimit,
                    replyTo = replyTo,
                    onResult = onResult
                )
            }
        },
        onRecordCameraView = { convId, msgId, onResult ->
            viewModel.recordCameraImageView(convId, msgId, onResult)
        },
        onDeleteMessage = { convId, msgId ->
            scope.launch { jpPrefs.markMessageDeleted(msgId) }
            viewModel.deleteDirectMessage(convId, msgId)
        },
        onDeleteMessageObj = { msg ->
            scope.launch { jpPrefs.markMessageDeleted(msg.id) }
            viewModel.deleteDirectMessage(
                conversationId = msg.conversationId,
                messageId = msg.id,
                audioUrl = msg.audioUrl,
                imageUrl = msg.imageUrl,
                storagePath = msg.storagePath
            )
        },
        deletedMsgIds = deletedMsgIds,
        pinnedMessages = pinnedMessagesMap,
        mutedUntilMap = mutedUntilMap,
        blockedUids = blockedUids,
        onPinMessage = { chatKey, ref -> scope.launch { jpPrefs.setPinnedMessage(chatKey, ref) } },
        onUnpinMessage = { chatKey -> scope.launch { jpPrefs.clearPinnedMessage(chatKey) } },
        onMuteChat = { chatKey, opt -> scope.launch { jpPrefs.setMuteDuration(chatKey, opt) } },
        onUnmuteChat = { chatKey -> scope.launch { jpPrefs.unmuteChat(chatKey) } },
        onToggleBlockUser = { peerUid -> scope.launch { jpPrefs.toggleBlockedUid(peerUid) } },
        onReportMessage = { msg, peerName, reason ->
            adminViewModel.submitReport(
                reporter = currentAthlete,
                targetType = "COMMENT",
                targetId = msg.id,
                parentPostId = msg.conversationId,
                targetAuthorUid = msg.senderUid,
                targetAuthorName = peerName,
                targetPreview = "[DM] ${msg.text.take(260)}",
                reason = reason,
                successMsg = adminReportSubmittedMsg
            )
        },
        onDismiss = onDismiss,
        apexCustomization = apexCustomization,
        onSwitchApexSlot = onSwitchApexSlot,
        jlnsPlusActive = jlnsPlusActive,
        ghostChatEnabled = ghostChatEnabled,
        chatFontKey = customChatFontEffective,
        chatTextColorKey = customChatTextColorKey,
        adminUids = adminUids,
        chatWallpapers = chatWallpapers,
        mediaQualityKey = mediaQualityKey,
        onSetChatWallpaper = { peerUid, presetKey ->
            val updated = chatWallpapers + (peerUid to presetKey)
            scope.launch {
                jpPrefs.saveChatWallpapersRaw(com.example.data.StickyStoreCodec.encodeStringMap(updated))
            }
        },
        onChangeMediaQuality = { q -> scope.launch { jpPrefs.setMediaQuality(q) } },
        onOpenPeerProfile = onOpenPeerProfile,
        deletedReelIds = deletedReelIds,
        onOpenSharedReel = onOpenSharedReel,
        onMarkSeen = { convId, ids -> viewModel.markMessagesSeen(convId, ids) },
        onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        onOpenGroupCall = { com.example.agora.CallLaunchBus.openGroupPicker() },
        onStartDirectCall = { peerUid, mode ->
            val peer = athletes.firstOrNull { (it.userId.ifBlank { it.id }) == peerUid }
            if (peer != null) {
                val cs = com.example.localization.callStringsFor(selectedLanguage)
                com.example.agora.startValidatedDirectCallFromChat(
                    peer = peer,
                    mode = mode,
                    currentUserId = currentUserId,
                    currentAthlete = currentAthlete,
                    currentUserRole = com.example.data.JlsnRole.fromKey(currentAthlete.role),
                    followingIds = followingIds,
                    blockedUids = blockedUids,
                    adminUids = adminUids,
                    selectedLanguage = selectedLanguage,
                    onBlockedMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                    onProceed = { (targetPeer, callMode, videoOk) ->
                        scope.launch {
                            val callsRepo = com.example.data.CallsRepository(hostContext)
                            val callerSafeName = currentAthlete.safePublicDisplayName()
                            val receiverSafeName = targetPeer.safePublicDisplayName()
                            val res = callsRepo.createDirectCall(
                                callerId = currentUserId,
                                callerName = callerSafeName,
                                receiverId = peerUid,
                                receiverName = receiverSafeName,
                                mode = callMode,
                                adminUids = adminUids
                            )
                            res.onSuccess { doc ->
                                com.example.agora.CallLaunchBus.openActiveCall(
                                    com.example.agora.ActiveAgoraCallRequest(
                                        targetProfile = targetPeer,
                                        mode = callMode,
                                        videoAllowed = videoOk,
                                        callDoc = doc
                                    )
                                )
                            }.onFailure {
                                snackbarHostState.showSnackbar(cs.signalingError)
                            }
                        }
                    }
                )
            }
        }
    )
}

@Composable
private fun JlWalletOverlayHost(
    economyStrings: com.example.localization.EconomyStrings,
    jpStrings: com.example.localization.JlnsPlusStrings,
    finalPkgStrings: com.example.localization.FinalPackageStrings,
    selectedLanguage: AppLanguage,
    currentUserId: String,
    currentAthlete: AthleteProfile,
    currentUserRole: JlsnRole,
    effectiveJlBalance: Long,
    effectivePlanTier: com.example.data.PlanTier,
    effectiveExpiresMs: Long?,
    effectiveSubState: com.example.data.EffectiveSubscriptionState,
    effectiveTempPerks: com.example.data.EffectiveTemporaryPerks,
    ecoWallet: com.example.data.JlWallet?,
    ecoRareTokens: Long,
    ecoDrawTickets: Long,
    ecoNowMs: Long,
    allClaimedTasks: Set<String>,
    allReceipts: List<com.example.data.JlTransaction>,
    ecoLocalReceipts: List<com.example.data.JlTransaction>,
    ecoOwnedItems: Set<String>,
    ecoLastDraw: com.example.data.LootDrawResult?,
    ecoConfig: com.example.data.SystemConfig,
    ecoIsPurchasing: Boolean,
    displayModePaused: Boolean,
    soundConfirmEnabled: Boolean,
    isOnline: Boolean,
    liveApexCustomization: com.example.ui.components.ApexCustomizationState,
    jpGhostStory: Boolean,
    jpGhostChat: Boolean,
    jpStoryFont: String,
    jpBioFont: String,
    jpChatFont: String,
    jpAppIconKey: String,
    jpBadgeIconKey: String,
    jpTextColorKey: String,
    jpLocalExpiryMs: Long,
    jpLocalFrozen: Boolean,
    allStories: List<com.example.data.Story>,
    ecoReels: List<com.example.data.ReelItem>,
    likedIds: Set<String>,
    ecoLikedReelIds: Set<String>,
    savedIds: Set<String>,
    athletes: List<AthleteProfile>,
    followingIds: Set<String>,
    myFollowers: List<com.example.data.FollowerEntry>,
    economyViewModel: EconomyViewModel,
    adminViewModel: AdminViewModel,
    jpPrefs: PreferencesRepository,
    snackbarHostState: SnackbarHostState,
    onToggleDisplayModePaused: (Boolean) -> Unit,
    onToggleSoundConfirm: (Boolean) -> Unit,
    onSwitchApexSlot: (String) -> Unit,
    onSaveApexPreset: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ecoClaimingTaskKey by economyViewModel.claimingTaskKey.collectAsStateWithLifecycle()
    val ecoIsTransferring by economyViewModel.isTransferring.collectAsStateWithLifecycle()
    val ecoTransferLimits by economyViewModel.transferLimits.collectAsStateWithLifecycle()
    val ecoAttendanceStatus by economyViewModel.todayAttendanceStatus.collectAsStateWithLifecycle()
    val ecoTodayKey by economyViewModel.todayKey.collectAsStateWithLifecycle()
    val ecoWeekKey by economyViewModel.weekKey.collectAsStateWithLifecycle()

    val hasPublishedToday = remember(allStories, ecoReels, currentUserId, ecoTodayKey) {
        val storyToday = allStories.any { s ->
            s.authorUid == currentUserId &&
                (s.createdAt?.toDate()?.time?.let { com.example.data.JlTaskId.algiersDateKey(it) == ecoTodayKey } == true)
        }
        val reelToday = ecoReels.any { r ->
            !r.deleted && !r.hidden && r.resolvedAuthorUid == currentUserId &&
                (r.createdAt?.toDate()?.time?.let { com.example.data.JlTaskId.algiersDateKey(it) == ecoTodayKey } == true)
        }
        storyToday || reelToday
    }
    val hasInteractedToday = remember(likedIds, ecoLikedReelIds, savedIds) {
        likedIds.isNotEmpty() || ecoLikedReelIds.isNotEmpty() || savedIds.isNotEmpty()
    }
    val currentStreakDays = ecoWallet?.streakDays ?: 0L

    val followerUidSet = remember(myFollowers) {
        myFollowers.map { it.followerUid.ifBlank { it.id } }.filter { it.isNotBlank() }.toSet()
    }
    val transferCandidates = remember(athletes, followingIds, followerUidSet, currentUserId) {
        val eligibleUids = (followingIds + followerUidSet) - currentUserId
        eligibleUids.mapNotNull { uid ->
            val profile = athletes.firstOrNull { it.userId.ifBlank { it.id } == uid }
            if (profile != null) {
                com.example.data.TransferEligibleUser(
                    uid = uid,
                    displayName = profile.displayName.ifBlank { profile.handle },
                    handle = profile.handle,
                    avatarPreset = profile.avatarPreset,
                    roleKey = profile.role,
                    isMutual = followingIds.contains(uid) && followerUidSet.contains(uid)
                )
            } else null
        }.sortedWith(compareByDescending<com.example.data.TransferEligibleUser> { it.isMutual }.thenBy { it.displayName.lowercase() })
    }
    val remDailyTransfer = remember(ecoTransferLimits, ecoTodayKey, ecoLocalReceipts) {
        economyViewModel.remainingDailyTransferJl()
    }
    val remWeeklyTransfer = remember(ecoTransferLimits, ecoWeekKey, ecoLocalReceipts) {
        economyViewModel.remainingWeeklyTransferJl()
    }
    val customStrings = remember(selectedLanguage) {
        com.example.localization.customizationStringsFor(selectedLanguage)
    }
    val customizationSnapshot by jpPrefs.customizationSnapshotFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.CustomizationStateSnapshot()
    )
    val mergedOwnedItems = remember(ecoWallet?.ownedCustomItems, ecoOwnedItems) {
        ecoOwnedItems + ecoWallet?.ownedCustomItems.orEmpty().toSet()
    }
    val isVerifiedAdminUser = com.example.data.SuperAdminPolicy.isSuperAdminUser(
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    )
    val allowedCustomSections = remember(currentUserRole, currentAthlete.team, currentAthlete.featureOverrides, isVerifiedAdminUser) {
        com.example.data.CustomizationAccessPolicy.allowedSections(
            role = currentUserRole,
            teamGuid = currentAthlete.team,
            featureOverrides = currentAthlete.featureOverrides,
            isVerifiedAdmin = isVerifiedAdminUser
        )
    }

    JlWalletScreen(
        economyStrings = economyStrings,
        language = selectedLanguage,
        balanceJl = effectiveJlBalance,
        rareTokens = (ecoWallet?.rareTokens ?: 0L) + ecoRareTokens,
        drawTickets = (ecoWallet?.drawTickets ?: 0L) + ecoDrawTickets,
        currentTier = effectivePlanTier,
        currentRole = currentUserRole,
        expiresAtMs = effectiveExpiresMs,
        nowMs = ecoNowMs,
        claimedTaskKeys = allClaimedTasks,
        receipts = allReceipts,
        ownedItemIds = mergedOwnedItems,
        lastDrawResult = ecoLastDraw,
        systemConfig = ecoConfig,
        displayModePaused = displayModePaused,
        soundConfirmEnabled = soundConfirmEnabled,
        taskRewardProvider = { task -> economyViewModel.effectiveTaskReward(task, currentUserRole, effectivePlanTier) },
        planCostProvider = { tier -> economyViewModel.effectivePlanCost(tier, currentUserRole, effectivePlanTier) },
        planDiscountPctProvider = { tier -> economyViewModel.effectiveDiscountPct(tier, currentUserRole, effectivePlanTier) },
        taskStatusProvider = { task ->
            @Suppress("UNUSED_VARIABLE")
            val attSnapshot = ecoAttendanceStatus
            economyViewModel.resolveTaskStatus(
                task = task,
                claimedKeys = allClaimedTasks,
                hasPublishedToday = hasPublishedToday,
                hasInteractedToday = hasInteractedToday,
                streakDays = currentStreakDays,
                nowMs = ecoNowMs
            )
        },
        claimingTaskKey = ecoClaimingTaskKey,
        transferCandidates = transferCandidates,
        remainingDailyTransferJl = remDailyTransfer,
        remainingWeeklyTransferJl = remWeeklyTransfer,
        isTransferring = ecoIsTransferring,
        onTransferJl = { recipientUid, recipientName, amountJl, giftNote, onDone ->
            if (!isOnline) {
                scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.offlineActionBlockedToast) }
                onDone(false)
            } else {
                val isEligible = followingIds.contains(recipientUid) || followerUidSet.contains(recipientUid)
                economyViewModel.transferJlToFollower(
                    senderName = currentAthlete.displayName.ifBlank { currentAthlete.handle },
                    recipientUid = recipientUid,
                    recipientName = recipientName,
                    isFollowEligible = isEligible,
                    amountJl = amountJl,
                    giftNote = giftNote,
                    language = selectedLanguage,
                    onComplete = onDone
                )
            }
        },
        onClaimTask = { task ->
            if (!isOnline) {
                scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.offlineActionBlockedToast) }
            } else {
                economyViewModel.claimDailyTask(
                    task = task,
                    role = currentUserRole,
                    successMsg = economyStrings.taskClaimedToast,
                    alreadyDoneMsg = economyStrings.taskAlreadyDoneToast,
                    frozenMsg = economyStrings.economyFrozenBanner,
                    hasPublishedToday = hasPublishedToday,
                    hasInteractedToday = hasInteractedToday,
                    streakDays = currentStreakDays,
                    language = selectedLanguage
                )
            }
        },
        onPurchasePlan = { tier ->
            if (!isOnline) {
                scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.offlineActionBlockedToast) }
            } else {
                val missing = (economyViewModel.effectivePlanCost(tier, currentUserRole, effectivePlanTier) - effectiveJlBalance).coerceAtLeast(0L)
                economyViewModel.purchasePlanWithJl(
                    tier = tier,
                    actorName = currentAthlete.displayName,
                    role = currentUserRole,
                    successMsg = economyStrings.purchaseSuccessToast,
                    frozenMsg = economyStrings.economyFrozenBanner,
                    insufficientMsg = String.format(economyStrings.insufficientJlFormat, missing),
                    language = selectedLanguage,
                    onAuditLog = { act, target, details ->
                        adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
                    }
                )
            }
        },
        onToggleDisplayModePaused = { paused ->
            onToggleDisplayModePaused(paused)
            economyViewModel.setDisplayModePausedRemote(paused)
        },
        onToggleSoundConfirm = onToggleSoundConfirm,
        onBuyCustomItem = { id, cost ->
            if (!isOnline) {
                scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.offlineActionBlockedToast) }
            } else {
                economyViewModel.purchaseCustomItem(id, cost, economyStrings.ownedBadge, economyStrings.featureDisabledNotice)
            }
        },
        allowedCustomizationSections = allowedCustomSections,
        customizationSnapshot = customizationSnapshot,
        teamGuid = currentAthlete.team,
        onBuyScopedCustomItem = { item ->
            if (!isOnline) {
                scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.offlineActionBlockedToast) }
            } else {
                economyViewModel.purchaseScopedCustomItem(
                    item = item,
                    allowedSections = allowedCustomSections,
                    successMsg = customStrings.itemPurchasedMsg,
                    insufficientMsg = customStrings.insufficientApexMsg,
                    roleBlockedMsg = customStrings.roleBlockedMsg,
                    frozenMsg = economyStrings.economyFrozenBanner
                )
            }
        },
        onActivateScopedCustomItem = { item ->
            scope.launch {
                jpPrefs.activateCustomItem(item.type, item.id)
                snackbarHostState.showSnackbar(customStrings.itemActivatedMsg)
            }
        },
        onSelectSecondaryTitle = { titleKey ->
            scope.launch {
                jpPrefs.setSecondaryCosmeticTitle(titleKey)
                snackbarHostState.showSnackbar(customStrings.titleUpdatedMsg)
            }
        },
        onUpdateStopwatchSettings = { splitColorId, highContrast, altBeep ->
            scope.launch {
                jpPrefs.setStopwatchPreferences(splitColorId, highContrast, altBeep)
                snackbarHostState.showSnackbar(customStrings.itemActivatedMsg)
            }
        },
        onSpinDraw = {
            if (!isOnline) {
                scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.offlineActionBlockedToast) }
            } else {
                economyViewModel.spinLootDraw(economyStrings.featureDisabledNotice, economyStrings.drawNoTickets)
            }
        },
        isOnline = isOnline,
        apexCustomization = liveApexCustomization,
        onSwitchApexSlot = onSwitchApexSlot,
        onSaveApexPreset = onSaveApexPreset,
        jlnsPlusExpiresAtMs = effectiveSubState.jlnsPlusExpiresAtMs,
        jlnsPlusFrozen = effectiveSubState.jlnsPlusFrozen,
        jlnsPlusPriceProvider = { plan -> economyViewModel.effectiveJlnsPlusPrice(plan) },
        jlnsPlusGhostStory = jpGhostStory,
        jlnsPlusGhostChat = jpGhostChat,
        jlnsPlusStoryFont = jpStoryFont,
        jlnsPlusBioFont = jpBioFont,
        jlnsPlusChatFont = jpChatFont,
        jlnsPlusAppIconKey = jpAppIconKey,
        onPurchaseJlnsPlus = { plan ->
            if (!isOnline) {
                scope.launch { snackbarHostState.showSnackbar(finalPkgStrings.offlineActionBlockedToast) }
            } else {
                economyViewModel.purchaseJlnsPlusPlan(
                    plan = plan,
                    actorName = currentAthlete.displayName,
                    role = currentUserRole,
                    localPrefExpiryMs = jpLocalExpiryMs,
                    localPrefFrozen = jpLocalFrozen,
                    successMsg = jpStrings.purchaseSuccessMsg,
                    insufficientMsg = jpStrings.insufficientJlMsg,
                    frozenMsg = jpStrings.frozenCannotPurchaseMsg,
                    language = selectedLanguage,
                    onLocalApplied = { expMs, frz ->
                        scope.launch {
                            jpPrefs.setJlnsPlusLocalExpiry(expMs)
                            jpPrefs.setJlnsPlusLocalFrozen(frz)
                        }
                    },
                    onAuditLog = { act, target, details ->
                        adminViewModel.recordCustomAudit(currentAthlete, act, target, details)
                    }
                )
            }
        },
        onJlnsPlusGhostStoryChange = { en -> scope.launch { jpPrefs.setJlnsPlusGhostStory(en) } },
        onJlnsPlusGhostChatChange = { en -> scope.launch { jpPrefs.setJlnsPlusGhostChat(en) } },
        onJlnsPlusStoryFontChange = { k -> scope.launch { jpPrefs.setJlnsPlusStoryFont(k) } },
        onJlnsPlusBioFontChange = { k -> scope.launch { jpPrefs.setJlnsPlusBioFont(k) } },
        onJlnsPlusChatFontChange = { k -> scope.launch { jpPrefs.setJlnsPlusChatFont(k) } },
        onJlnsPlusAppIconChange = { icon ->
            scope.launch { jpPrefs.setJlnsPlusAppIcon(icon.key) }
            runCatching { com.example.data.AppIconManager.applyAppIcon(context.applicationContext, icon) }
            scope.launch { snackbarHostState.showSnackbar(jpStrings.iconAppliedMsg) }
        },
        kairoBadgeIconKey = jpBadgeIconKey,
        kairoTextColorKey = jpTextColorKey,
        onKairoBadgeIconChange = { preset ->
            if (effectiveSubState.isJlnsPlusActive) {
                scope.launch { jpPrefs.setKairoBadgeIcon(preset.key) }
            }
        },
        onKairoTextColorChange = { preset ->
            if (effectiveSubState.isJlnsPlusActive || preset == com.example.data.KairoTextColorPreset.DEFAULT) {
                scope.launch { jpPrefs.setKairoTextColor(preset.key) }
            }
        },
        expiredStickyNotice = effectiveTempPerks.expiredNoticeNeeded,
        vipActive = effectiveTempPerks.vipActive,
        subscriptionState = effectiveSubState,
        isPurchasing = ecoIsPurchasing,
        onDismiss = onDismiss
    )
}



