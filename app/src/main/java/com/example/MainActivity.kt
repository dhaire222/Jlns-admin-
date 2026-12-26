package com.example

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
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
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
import com.example.data.JlsnRepository
import com.example.data.JlsnRole
import com.example.data.TeamOpsRepository
import com.example.data.UiState
import com.example.data.authStateFlow
import com.example.data.signOut
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.PreferencesRepository
import com.example.localization.adminStringsFor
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
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StoryViewerOverlay
import com.example.ui.screens.admin.AdminConsoleScreen
import com.example.ui.theme.JlsnTrackTheme
import com.example.viewmodel.AdminViewModel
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

class MainActivity : ComponentActivity() {
    private val prefs by lazy { PreferencesRepository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val scope = rememberCoroutineScope()

            val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.AR)
            val darkPref by prefs.darkThemeFlow.collectAsStateWithLifecycle(initialValue = null)
            val notifAnnouncements by prefs.notifAnnouncementsFlow.collectAsStateWithLifecycle(initialValue = true)
            val notifTeamChat by prefs.notifTeamChatFlow.collectAsStateWithLifecycle(initialValue = true)
            val notifActivity by prefs.notifActivityFlow.collectAsStateWithLifecycle(initialValue = true)
            val adminDemoMode by prefs.adminDemoModeFlow.collectAsStateWithLifecycle(initialValue = false)
            val useDark = darkPref ?: isSystemInDarkTheme()
            val strings = remember(language) { stringsFor(language) }

            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalLayoutDirection provides language.layoutDirection
            ) {
                JlsnTrackTheme(darkTheme = useDark) {
                    AppNavigation(
                        selectedLanguage = language,
                        isDarkTheme = useDark,
                        notifAnnouncements = notifAnnouncements,
                        notifTeamChat = notifTeamChat,
                        notifActivity = notifActivity,
                        adminDemoMode = adminDemoMode,
                        onSelectLanguage = { lang -> scope.launch { prefs.setLanguage(lang) } },
                        onToggleDarkTheme = { dark -> scope.launch { prefs.setDarkTheme(dark) } },
                        onToggleNotifAnnouncements = { en -> scope.launch { prefs.setNotifAnnouncements(en) } },
                        onToggleNotifTeamChat = { en -> scope.launch { prefs.setNotifTeamChat(en) } },
                        onToggleNotifActivity = { en -> scope.launch { prefs.setNotifActivity(en) } },
                        onToggleAdminDemoMode = { en -> scope.launch { prefs.setAdminDemoMode(en) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppNavigation(
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    notifAnnouncements: Boolean,
    notifTeamChat: Boolean,
    notifActivity: Boolean,
    adminDemoMode: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNotifAnnouncements: (Boolean) -> Unit,
    onToggleNotifTeamChat: (Boolean) -> Unit,
    onToggleNotifActivity: (Boolean) -> Unit,
    onToggleAdminDemoMode: (Boolean) -> Unit
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(
            selectedLanguage = selectedLanguage,
            onSelectLanguage = onSelectLanguage,
            onAuthSuccess = {}
        )
    } else {
        key(user.uid) {
            JlsnAuthenticatedShell(
                currentUserId = user.uid,
                selectedLanguage = selectedLanguage,
                isDarkTheme = isDarkTheme,
                notifAnnouncements = notifAnnouncements,
                notifTeamChat = notifTeamChat,
                notifActivity = notifActivity,
                adminDemoMode = adminDemoMode,
                onSelectLanguage = onSelectLanguage,
                onToggleDarkTheme = onToggleDarkTheme,
                onToggleNotifAnnouncements = onToggleNotifAnnouncements,
                onToggleNotifTeamChat = onToggleNotifTeamChat,
                onToggleNotifActivity = onToggleNotifActivity,
                onToggleAdminDemoMode = onToggleAdminDemoMode
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JlsnAuthenticatedShell(
    currentUserId: String,
    selectedLanguage: AppLanguage,
    isDarkTheme: Boolean,
    notifAnnouncements: Boolean,
    notifTeamChat: Boolean,
    notifActivity: Boolean,
    adminDemoMode: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNotifAnnouncements: (Boolean) -> Unit,
    onToggleNotifTeamChat: (Boolean) -> Unit,
    onToggleNotifActivity: (Boolean) -> Unit,
    onToggleAdminDemoMode: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val adminStrings = remember(selectedLanguage) { adminStringsFor(selectedLanguage) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: JlsnViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JlsnViewModel(
                    repository = JlsnRepository(db),
                    currentUserId = currentUserId,
                    initialLanguage = selectedLanguage
                )
            }
        }
    )

    val adminViewModel: AdminViewModel = viewModel(
        key = "${currentUserId}_admin",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AdminViewModel(
                    adminRepo = AdminRepository(db),
                    currentUserId = currentUserId,
                    isRootCoachEmail = viewModel.isEligibleCoachEmail
                )
            }
        }
    )

    val teamOpsViewModel: TeamOpsViewModel = viewModel(
        key = "${currentUserId}_ops",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TeamOpsViewModel(repo = TeamOpsRepository(db))
            }
        }
    )
    val opsStrings = remember(selectedLanguage) { teamOpsStringsFor(selectedLanguage) }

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
    val currentAthlete = athletesMap[currentUserId]
        ?: AthleteProfile(id = currentUserId, userId = currentUserId, displayName = "JLSN Athlete")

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
    val reports by adminViewModel.reports.collectAsStateWithLifecycle()
    val auditLogs by adminViewModel.auditLogs.collectAsStateWithLifecycle()
    val readAnnouncementIds by adminViewModel.readAnnouncementIds.collectAsStateWithLifecycle()
    val adminDemoState by adminViewModel.demoState.collectAsStateWithLifecycle()
    val adminToast by adminViewModel.adminToast.collectAsStateWithLifecycle()
    val isAdminBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()

    val opsEquipment by teamOpsViewModel.equipment.collectAsStateWithLifecycle()
    val opsSchedules by teamOpsViewModel.schedules.collectAsStateWithLifecycle()
    val opsAttendance by teamOpsViewModel.attendance.collectAsStateWithLifecycle()
    val opsSelectedDate by teamOpsViewModel.selectedDateKey.collectAsStateWithLifecycle()
    val opsNotes by teamOpsViewModel.notes.collectAsStateWithLifecycle()
    val opsContacts by teamOpsViewModel.emergencyContacts.collectAsStateWithLifecycle()
    val opsToast by teamOpsViewModel.opsToast.collectAsStateWithLifecycle()

    // Admin Console entry is strictly visible ONLY for daiaareziouk86@gmail.com
    val isAdminEmail = isEligibleCoachEmail
    val hasLiveAdminAccess = isAdminEmail
    val canOpenAdminConsole = isAdminEmail

    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val latestAnnouncement = announcements.firstOrNull()

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val allStories = (storiesState as? UiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(JlsnTab.FEED) }
    var createInStoryMode by remember { mutableStateOf(false) }
    var activeStoryIndex by remember { mutableStateOf<Int?>(null) }
    var showLangMenu by remember { mutableStateOf(false) }
    var showMessages by remember { mutableStateOf(false) }
    var showCoachPanel by remember { mutableStateOf(false) }
    var showAdminConsole by remember { mutableStateOf(false) }

    val openDirectChat: (String) -> Unit = { peerUid ->
        viewModel.openChat(peerUid)
        showCoachPanel = false
        showAdminConsole = false
        showMessages = true
    }

    val snackbarHostState = remember { SnackbarHostState() }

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

    LaunchedEffect(isVerifiedCoach) {
        adminViewModel.syncCoachState(isVerifiedCoach)
    }

    LaunchedEffect(announcements) {
        adminViewModel.syncAnnouncements(announcements.map { it.id })
    }

    LaunchedEffect(isAdminEmail) {
        if (!isAdminEmail) {
            showAdminConsole = false
        }
    }

    LaunchedEffect(adminDemoMode, currentAthlete.userId) {
        adminViewModel.syncDemoMode(adminDemoMode, currentAthlete)
    }

    LaunchedEffect(selectedLanguage) {
        viewModel.onLanguageSynced(selectedLanguage)
    }

    BackHandler(enabled = currentTab != JlsnTab.FEED && activeStoryIndex == null && !showMessages && !showCoachPanel && !showAdminConsole) {
        currentTab = JlsnTab.FEED
    }

    val navItems = listOf(
        Triple(JlsnTab.FEED, strings.navFeed, Pair(Icons.Filled.Home, Icons.Outlined.Home)),
        Triple(JlsnTab.EXPLORE, strings.navExplore, Pair(Icons.Filled.Search, Icons.Outlined.Search)),
        Triple(JlsnTab.CREATE, strings.navCreate, Pair(Icons.Filled.AddBox, Icons.Outlined.AddBox)),
        Triple(JlsnTab.EVENTS, strings.navEvents, Pair(Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth)),
        Triple(JlsnTab.PROFILE, strings.navProfile, Pair(Icons.Filled.Person, Icons.Outlined.Person))
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { JlsnWordmark() },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    actions = {
                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(999.dp),
                                onClick = { showLangMenu = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 4.dp)
                                    .testTag("topbar_language_button")
                            ) {
                                Text(
                                    text = selectedLanguage.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showLangMenu,
                                onDismissRequest = { showLangMenu = false }
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = lang.nativeLabel,
                                                fontWeight = if (lang == selectedLanguage) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showLangMenu = false
                                            onSelectLanguage(lang)
                                        }
                                    )
                                }
                            }
                        }
                        if (isAdminEmail) {
                            IconButton(
                                onClick = {
                                    if (adminDemoMode) adminViewModel.ensureDemoState(currentAthlete)
                                    showAdminConsole = true
                                },
                                modifier = Modifier.testTag("topbar_admin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = adminStrings.adminConsoleTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                viewModel.closeChat()
                                showMessages = true
                            },
                            modifier = Modifier.testTag("topbar_messages_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Chat,
                                contentDescription = strings.messagesTitle,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                createInStoryMode = false
                                currentTab = JlsnTab.CREATE
                            },
                            modifier = Modifier.testTag("topbar_create_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddBox,
                                contentDescription = strings.navCreate,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                )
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
                                        currentTab = tab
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
                                    currentTab = tab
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
                            onOpenClubEvents = { currentTab = JlsnTab.EVENTS }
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
                            onDeletePost = { viewModel.deletePost(it, strings.postDeleted) }
                        )

                        JlsnTab.CREATE -> CreatePostScreen(
                            startInStoryMode = createInStoryMode,
                            isBusy = isBusy,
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
                            onValidationError = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )

                        JlsnTab.EVENTS -> ClubEventsScreen(
                            eventsState = eventsState,
                            announcementsState = announcementsState,
                            trainingPlansState = trainingPlansState,
                            teamChatState = teamChatState,
                            postsState = postsState,
                            athletesMap = athletesMap,
                            coachUids = coachUids,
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
                            onDeleteTeamChat = { id -> viewModel.deleteTeamChatMessage(id) },
                            onSubmitJoinRequest = { specialty, note ->
                                viewModel.submitJoinRequest(specialty, note, strings.joinRequestSent)
                            },
                            onWithdrawJoinRequest = { reqUid -> viewModel.deleteJoinRequest(reqUid) },
                            onOpenCoachPanel = { showCoachPanel = true },
                            onOpenAdminConsole = {
                                if (adminDemoMode) adminViewModel.ensureDemoState(currentAthlete)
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
                                teamOpsViewModel.markAttendance(uid, status, opsStrings.attendanceUpdated)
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
                            onShowOpsToast = { teamOpsViewModel.postToast(it) }
                        )

                        JlsnTab.PROFILE -> ProfileScreen(
                            profile = currentAthlete,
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
                            onUpdateProfile = { name, handle, bio, specialty, preset, b100, b200, b400, bLj, gender ->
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
                                    successMsg = strings.profileUpdated,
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
                                onToggleAdminDemoMode(enabled)
                                adminViewModel.syncDemoMode(enabled, currentAthlete)
                            },
                            onOpenAdminConsole = {
                                if (adminDemoMode) adminViewModel.ensureDemoState(currentAthlete)
                                showAdminConsole = true
                            },
                            onCreatePostClick = {
                                createInStoryMode = false
                                currentTab = JlsnTab.CREATE
                            },
                            onExploreTeamClick = {
                                currentTab = JlsnTab.EXPLORE
                            },
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            }
                        )
                    }
                }
            }
        }
    }

    // Active comments modal sheet
    val commentPost = activeCommentPostId?.let { id -> allPosts.firstOrNull { it.id == id } }
    if (commentPost != null) {
        CommentsBottomSheet(
            post = commentPost,
            commentsState = activeCommentsState,
            athletesMap = athletesMap,
            coachUids = coachUids,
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

    // Full-screen Story Viewer overlay
    val storyIdx = activeStoryIndex
    if (storyIdx != null && allStories.isNotEmpty()) {
        StoryViewerOverlay(
            stories = allStories,
            initialIndex = storyIdx,
            athletesMap = athletesMap,
            isVerifiedCoach = isVerifiedCoach,
            currentUserId = currentUserId,
            onIndexChange = { activeStoryIndex = it },
            onLikeStory = { viewModel.likeStory(it) },
            onDeleteStory = { id ->
                viewModel.deleteStory(id) { activeStoryIndex = null }
            },
            onDismiss = { activeStoryIndex = null }
        )
    }

    // Direct Messages overlay
    if (showMessages) {
        MessagesScreen(
            conversationsState = conversationsState,
            messagesState = activeMessagesState,
            athletes = athletes,
            coachUids = coachUids,
            currentUserId = currentUserId,
            activePeerUid = activeChatPeerUid,
            onSelectPeer = { viewModel.openChat(it) },
            onBackFromChat = { viewModel.closeChat() },
            onSendMessage = { peerUid, peerName, text ->
                viewModel.sendDirectMessage(peerUid, peerName, text)
            },
            onDeleteMessage = { convId, msgId ->
                viewModel.deleteDirectMessage(convId, msgId)
            },
            onDismiss = {
                viewModel.closeChat()
                showMessages = false
            }
        )
    }

    // Coach One-Time Verification & Console overlay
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

    // Admin Console overlay (visible & accessible strictly for daiaareziouk86@gmail.com)
    if (showAdminConsole && isAdminEmail) {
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
            members = activeMembers,
            rolesMap = activeRoles,
            verificationRequests = activeVerifyReqs,
            joinRequests = activeJoinReqs,
            reports = activeReports,
            auditLogs = activeAuditLogs,
            announcements = activeAnnouncements,
            isBusy = isAdminBusy,
            onToggleDemoMode = { enabled ->
                onToggleAdminDemoMode(enabled)
                adminViewModel.syncDemoMode(enabled, currentAthlete)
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
            onDismiss = { showAdminConsole = false }
        )
    }
}
