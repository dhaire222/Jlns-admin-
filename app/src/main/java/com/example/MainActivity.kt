package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class JlsnTab(val tag: String) {
    FEED("nav_feed"),
    EXPLORE("nav_explore"),
    CREATE("nav_create"),
    EVENTS("nav_events"),
    PROFILE("nav_profile")
}

private fun resolveFirestore(context: Context): FirebaseFirestore {
    val appCtx = context.applicationContext
    val dbId = runCatching {
        val resId = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
        if (resId != 0) appCtx.getString(resId).trim() else ""
    }.getOrDefault("")

    if (dbId.isNotBlank() && dbId != "(default)") {
        runCatching { return FirebaseFirestore.getInstance(dbId) }
    }
    return FirebaseFirestore.getInstance()
}

class MainActivity : ComponentActivity() {
    private val prefs by lazy { PreferencesRepository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runCatching { CrashReporter.install(this) }
        runCatching { configureAppCheck(this) }

        enableEdgeToEdge()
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
                        AlertDialog(
                            onDismissRequest = {
                                runCatching { CrashReporter.clearLastCrash(this@MainActivity) }
                                lastCrash = ""
                            },
                            title = { Text("سجل آخر انهيار (CrashReporter)") },
                            text = { Text(lastCrash.take(2500)) },
                            confirmButton = {
                                TextButton(onClick = {
                                    runCatching { CrashReporter.clearLastCrash(this@MainActivity) }
                                    lastCrash = ""
                                }) {
                                    Text("مسح والمتابعة")
                                }
                            }
                        )
                    }

                    AppNavigation(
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
                        onUpdateApexFrozen = { fr -> scope.launch { prefs.setCustomColorsFrozen(fr) } }
                    )
                }
            }
        }
    }
}
