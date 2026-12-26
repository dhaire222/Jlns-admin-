package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.data.AthleteGender
import com.example.data.AthleteProfile
import com.example.data.ImageUtils
import com.example.data.Post
import com.example.data.SavedFolder
import com.example.data.TrackDiscipline
import com.example.data.UiState
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.adminStringsFor
import com.example.localization.coachLifecycleStringsFor
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.GenderBadge
import com.example.ui.components.GenderSelectorRow
import com.example.ui.components.IdentityConfirmedBadge
import com.example.ui.components.LanguageSelectorPills
import com.example.ui.components.TrackMediaImage
import com.example.ui.components.VerifiedJlsnBadge
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import kotlinx.coroutines.launch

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
        gender: AthleteGender?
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
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adminStrings = remember(strings.language) { adminStringsFor(strings.language) }
    val emptyStrings = remember(strings.language) { coachLifecycleStringsFor(strings.language) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var folderAssignPost by remember { mutableStateOf<Post?>(null) }
    var isProcessingAvatar by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingAvatar = true
                val base64 = ImageUtils.compressAvatarToBase64(context, uri)
                isProcessingAvatar = false
                if (base64 != null) {
                    onUpdateAvatar(base64)
                } else {
                    onAvatarError(strings.photoTooLargeError)
                }
            }
        }
    }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val myPosts = remember(allPosts, currentUserId) { allPosts.filter { it.authorUid == currentUserId } }
    val savedPosts = remember(allPosts, savedIds) { allPosts.filter { savedIds.contains(it.id) } }
    val filteredSavedPosts = remember(savedPosts, selectedFolderId, savedFolderMap) {
        val fid = selectedFolderId
        if (fid.isNullOrBlank()) savedPosts
        else savedPosts.filter { savedFolderMap[it.id] == fid }
    }
    val displayedPosts = if (activeTab == 0) myPosts else filteredSavedPosts
    val rows = remember(displayedPosts) { displayedPosts.chunked(3) }

    val discipline = remember(profile.specialty) { TrackDiscipline.fromKey(profile.specialty) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item(key = "profile_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomEnd,
                            modifier = Modifier
                                .clickable(enabled = !isProcessingAvatar && !isBusy) {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("change_avatar_button")
                        ) {
                            AthleteAvatar(
                                name = profile.displayName.ifBlank { "J" },
                                avatarPreset = profile.avatarPreset,
                                avatarBase64 = profile.avatarBase64,
                                size = 86.dp,
                                hasStoryRing = true
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isProcessingAvatar) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = strings.changePhoto,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(20.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatColumn(value = myPosts.size.toString(), label = strings.postsStat)
                            StatColumn(value = followingCount.toString(), label = strings.followingStat)
                            StatColumn(value = teamCount.toString(), label = strings.teamStat)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile.displayName.ifBlank { "JLSN Athlete" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (isVerifiedCoach) {
                            CoachVerifiedBadge(label = strings.coachBadge)
                        } else {
                            VerifiedJlsnBadge()
                        }
                    }
                    Text(
                        text = "@${profile.handle.ifBlank { "jlsn_athlete" }} • ${strings.disciplineLabel(discipline)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val athleteGender = remember(profile.gender) { AthleteGender.fromKey(profile.gender) }
                    if (profile.identityConfirmed || athleteGender != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (profile.identityConfirmed) {
                                IdentityConfirmedBadge(
                                    label = strings.identityConfirmedBadge,
                                    modifier = Modifier.testTag("profile_identity_confirmed_badge")
                                )
                            }
                            if (athleteGender != null) {
                                GenderBadge(
                                    gender = athleteGender,
                                    label = strings.genderLabel(athleteGender),
                                    modifier = Modifier.testTag("profile_gender_badge")
                                )
                            }
                        }
                    }
                    if (profile.bio.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.editProfile, maxLines = 1)
                        }
                        Surface(
                            onClick = { showShareDialog = true },
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_share_qr_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = strings.shareProfile,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.signOut, maxLines = 1)
                        }
                    }

                    // Simple 1-step Identity Confirmation card (pick Male/Female + Confirm)
                    if (!profile.identityConfirmed) {
                        var selectedGender by remember(profile.gender) {
                            mutableStateOf(AthleteGender.fromKey(profile.gender))
                        }
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = LaneTeal.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, LaneTeal.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .testTag("simple_identity_confirm_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(LaneTeal.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.VerifiedUser,
                                            contentDescription = null,
                                            tint = LaneTeal,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.confirmIdentityTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.confirmIdentityHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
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
                                        if (choice != null) {
                                            onConfirmIdentity(choice)
                                        } else {
                                            onAvatarError(strings.selectGenderFirst)
                                        }
                                    },
                                    enabled = !isBusy && selectedGender != null,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("confirm_identity_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.confirmIdentityAction)
                                }
                            }
                        }
                    }

                    // Personal Bests strip
                    val pbList = listOfNotNull(
                        profile.best100m?.takeIf { it.isNotBlank() }?.let { strings.best100mLabel to it },
                        profile.best200m?.takeIf { it.isNotBlank() }?.let { strings.best200mLabel to it },
                        profile.best400m?.takeIf { it.isNotBlank() }?.let { strings.best400mLabel to it },
                        profile.bestLongJump?.takeIf { it.isNotBlank() }?.let { strings.bestLongJumpLabel to it }
                    )
                    if (pbList.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = strings.personalBests,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pbList) { (eventLabel, mark) ->
                                Surface(
                                    color = StadiumGold.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.border(1.dp, StadiumGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(eventLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = mark,
                                            fontFamily = BarlowCondensedFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Coach Verification / Coach Panel entry card
                    if (isVerifiedCoach || isEligibleCoachEmail) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            onClick = onOpenCoachPanel,
                            color = StadiumGold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                .testTag("open_coach_panel_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(StadiumGold.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isVerifiedCoach) Icons.Filled.EmojiEvents else Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = StadiumGold,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isVerifiedCoach) strings.coachPanelTitle else strings.verifyAsCoach,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isVerifiedCoach) strings.coachVerifiedBanner else strings.coachOneTimeNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Admin Console entry card
                    if (canOpenAdminConsole) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            onClick = onOpenAdminConsole,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                    RoundedCornerShape(16.dp)
                                )
                                .testTag("open_admin_console_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = adminStrings.adminConsoleTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (adminDemoMode) adminStrings.demoModeBanner else adminStrings.adminEntrySubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Language & Theme settings card
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.languageSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            LanguageSelectorPills(
                                selected = selectedLanguage,
                                onSelect = onSelectLanguage
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.darkThemeSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Switch(
                                    checked = isDarkTheme,
                                    onCheckedChange = onToggleDarkTheme,
                                    modifier = Modifier.testTag("dark_theme_switch")
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.notificationsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strings.notifAnnouncements, style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = notifAnnouncements,
                                    onCheckedChange = onToggleNotifAnnouncements,
                                    modifier = Modifier.testTag("notif_announcements_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strings.notifTeamChat, style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = notifTeamChat,
                                    onCheckedChange = onToggleNotifTeamChat,
                                    modifier = Modifier.testTag("notif_team_chat_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strings.notifActivity, style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = notifActivity,
                                    onCheckedChange = onToggleNotifActivity,
                                    modifier = Modifier.testTag("notif_activity_switch")
                                )
                            }
                            if (canOpenAdminConsole) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Science,
                                            contentDescription = null,
                                            tint = if (adminDemoMode) StadiumGold else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = adminStrings.demoModeToggleTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = adminStrings.demoModeToggleHint,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = adminDemoMode,
                                        onCheckedChange = onToggleAdminDemoMode,
                                        modifier = Modifier.testTag("admin_demo_mode_switch")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "profile_tabs") {
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Filled.GridOn, contentDescription = strings.tabPosts) },
                        text = { Text(strings.tabPosts) }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Filled.Bookmark, contentDescription = strings.tabSaved) },
                        text = { Text(strings.tabSaved) }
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
                                onClick = {
                                    selectedFolderId = if (selectedFolderId == folder.id) null else folder.id
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("${folder.name} ($count)") },
                                modifier = Modifier.testTag("saved_folder_${folder.id}")
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showNewFolderDialog = true },
                                leadingIcon = {
                                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(strings.newFolder) },
                                modifier = Modifier.testTag("create_saved_folder_chip")
                            )
                        }
                    }
                    selectedFolderId?.let { activeFid ->
                        val activeFolder = savedFolders.firstOrNull { it.id == activeFid }
                        if (activeFolder != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = activeFolder.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    onClick = {
                                        onDeleteSavedFolder(activeFolder.id)
                                        selectedFolderId = null
                                    }
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.deleteFolder)
                                }
                            }
                        }
                    }
                }
            }

            if (displayedPosts.isEmpty()) {
                item(key = "profile_empty") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                            .testTag("profile_empty_state_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (activeTab == 0) Icons.Filled.AddAPhoto else Icons.Filled.Bookmark,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = if (activeTab == 0) strings.noUserPosts else strings.noSavedPosts,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (activeTab == 0) emptyStrings.emptyPostsSubtitle else emptyStrings.emptySavedSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            if (activeTab == 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onCreatePostClick,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("empty_state_create_post_btn")
                                    ) {
                                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(emptyStrings.createShotAction, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onExploreTeamClick,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("empty_state_explore_team_btn")
                                    ) {
                                        Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(emptyStrings.exploreTeamAction, maxLines = 1)
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onExploreTeamClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("saved_empty_explore_team_btn")
                                ) {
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        row.forEach { post ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clickable(enabled = activeTab == 1) {
                                        folderAssignPost = post
                                    }
                            ) {
                                TrackMediaImage(
                                    mediaPreset = post.mediaPreset,
                                    photoBase64 = post.photoBase64,
                                    contentDescription = post.caption,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (activeTab == 1 && savedFolderMap[post.id] != null) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Folder,
                                            contentDescription = null,
                                            tint = StadiumGold,
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        repeat(3 - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showShareDialog) {
        ProfileShareDialog(
            profile = profile,
            onLinkCopied = { onLinkCopied(strings.linkCopied) },
            onDismiss = { showShareDialog = false }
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_folder_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateSavedFolder(folderName.trim())
                        showNewFolderDialog = false
                    },
                    enabled = folderName.trim().isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    folderAssignPost?.let { post ->
        val currentFolderId = savedFolderMap[post.id].orEmpty()
        AlertDialog(
            onDismissRequest = { folderAssignPost = null },
            title = { Text(strings.moveToFolderTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onAssignSavedPostFolder(post.id, "")
                            folderAssignPost = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(strings.removeFromFolder)
                    }
                    savedFolders.forEach { folder ->
                        val isAssigned = folder.id == currentFolderId
                        Surface(
                            onClick = {
                                onAssignSavedPostFolder(post.id, folder.id)
                                folderAssignPost = null
                            },
                            color = if (isAssigned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(folder.name, fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            folderAssignPost = null
                            showNewFolderDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.newFolder)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { folderAssignPost = null }) { Text(strings.close) }
            }
        )
    }

    if (showEditDialog) {
        var displayName by remember(profile) { mutableStateOf(profile.displayName) }
        var handle by remember(profile) { mutableStateOf(profile.handle) }
        var bio by remember(profile) { mutableStateOf(profile.bio) }
        var specialty by remember(profile) { mutableStateOf(TrackDiscipline.fromKey(profile.specialty)) }
        var avatarPreset by remember(profile) { mutableStateOf(profile.avatarPreset) }
        var best100m by remember(profile) { mutableStateOf(profile.best100m.orEmpty()) }
        var best200m by remember(profile) { mutableStateOf(profile.best200m.orEmpty()) }
        var best400m by remember(profile) { mutableStateOf(profile.best400m.orEmpty()) }
        var bestLongJump by remember(profile) { mutableStateOf(profile.bestLongJump.orEmpty()) }
        var selectedGender by remember(profile) { mutableStateOf(AthleteGender.fromKey(profile.gender)) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editProfile) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingAvatar && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dialog_change_avatar_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.changePhoto)
                    }
                    Text(
                        text = strings.hdAvatarHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("flame", "gold", "teal", "navy").forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .clickable { avatarPreset = preset }
                                    .border(
                                        width = if (avatarPreset == preset) 3.dp else 0.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(99.dp)
                                    )
                                    .padding(2.dp)
                            ) {
                                AthleteAvatar(name = displayName.ifBlank { "J" }, avatarPreset = preset, size = 38.dp)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text(strings.displayNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { if (it.length <= 32) handle = it },
                        label = { Text(strings.handleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 220) bio = it },
                        label = { Text(strings.bioLabel) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TrackDiscipline.entries) { d ->
                            FilterChip(
                                selected = specialty == d,
                                onClick = { specialty = d },
                                label = { Text(strings.disciplineLabel(d)) }
                            )
                        }
                    }
                    Text(strings.genderLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    GenderSelectorRow(
                        selected = selectedGender,
                        maleLabel = strings.genderMale,
                        femaleLabel = strings.genderFemale,
                        onSelect = { selectedGender = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strings.personalBests, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = best100m,
                            onValueChange = { if (it.length <= 20) best100m = it },
                            label = { Text(strings.best100mLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = best200m,
                            onValueChange = { if (it.length <= 20) best200m = it },
                            label = { Text(strings.best200mLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = best400m,
                            onValueChange = { if (it.length <= 20) best400m = it },
                            label = { Text(strings.best400mLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bestLongJump,
                            onValueChange = { if (it.length <= 20) bestLongJump = it },
                            label = { Text(strings.bestLongJumpLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(
                            displayName,
                            handle,
                            bio,
                            specialty.key,
                            avatarPreset,
                            best100m,
                            best200m,
                            best400m,
                            bestLongJump,
                            selectedGender
                        )
                        showEditDialog = false
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(strings.cancel)
                }
            }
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
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
