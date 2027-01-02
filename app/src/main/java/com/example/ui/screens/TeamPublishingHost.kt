package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AthleteProfile
import com.example.data.BadgeGlobalConfig
import com.example.data.JlsnRole
import com.example.data.RoleBadgeKey
import com.example.data.TeamPublicPost
import com.example.data.TeamPublicStory
import com.example.data.TeamPublishScope
import com.example.data.TeamPublishingRepository
import com.example.data.TeamRecord
import com.example.data.TeamStoryArchiveItem
import com.example.data.TeamStoryViewEntry
import com.example.data.TeamVerifiedBadgeStyle
import com.example.data.TeamsCommandState
import com.example.localization.AppLanguage
import com.example.localization.teamBadgeStringsFor
import com.example.ui.screens.admin.AdminBadgeAndTeamControlSheet
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

/**
 * Lightweight state container holding live Firestore streams for:
 *  - `badge_config/global` (inherit-then-override role badges)
 *  - `team_public_posts`
 *  - active `team_public_stories` (24h server-timed)
 *  - `team_stories_archive` (staff / admin only)
 *
 * Extracted outside `JlsnAuthenticatedShell` to keep `MainActivity.kt` compact and avoid
 * JVM 64KB `MethodTooLargeException`.
 */
class TeamPublishingBundle(
    val repo: TeamPublishingRepository,
    val badgeConfig: BadgeGlobalConfig,
    val publicPosts: List<TeamPublicPost>,
    val publicStories: List<TeamPublicStory>,
    val archiveItems: List<TeamStoryArchiveItem>
)

@Composable
fun rememberTeamPublishingBundle(
    db: FirebaseFirestore,
    currentUid: String,
    isVerifiedAdmin: Boolean,
    managedTeamId: String?
): TeamPublishingBundle {
    val repo = remember(db) { TeamPublishingRepository(db) }
    val badgeConfig by remember(repo, currentUid) {
        repo.observeBadgeGlobalConfig()
    }.collectAsStateWithLifecycle(initialValue = BadgeGlobalConfig())
    val publicPosts by remember(repo, currentUid) {
        repo.observePublicTeamPosts()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val publicStories by remember(repo, currentUid) {
        repo.observeActivePublicTeamStories()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val archiveItems by remember(repo, currentUid, isVerifiedAdmin, managedTeamId) {
        if (isVerifiedAdmin || !managedTeamId.isNullOrBlank()) {
            repo.observeStoriesArchive(if (isVerifiedAdmin) null else managedTeamId)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    return TeamPublishingBundle(repo, badgeConfig, publicPosts, publicStories, archiveItems)
}

@Composable
fun TeamAdminBadgeSheetHost(
    visible: Boolean,
    selectedLanguage: AppLanguage,
    isVerifiedAdmin: Boolean,
    teamsCommandState: TeamsCommandState,
    bundle: TeamPublishingBundle,
    onUpdateLocalTeamsState: (TeamsCommandState, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible || !isVerifiedAdmin) return
    val scope = rememberCoroutineScope()
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    AdminBadgeAndTeamControlSheet(
        selectedLanguage = selectedLanguage,
        isVerifiedAdmin = isVerifiedAdmin,
        teams = teamsCommandState.teams,
        badgeConfig = bundle.badgeConfig,
        publicPosts = bundle.publicPosts,
        publicStories = bundle.publicStories,
        archiveItems = bundle.archiveItems,
        onSaveTeamVerification = { teamId, isVer, style, allowPosts, allowStories, reason ->
            scope.launch {
                bundle.repo.adminUpdateTeamVerification(teamId, isVer, style, allowPosts, allowStories, reason)
                    .onSuccess { onShowMessage(tbs.adminSavedMsg) }
                    .onFailure { onShowMessage(it.localizedMessage ?: tbs.adminReasonRequired) }
                // Sync local team display mirror so changes reflect immediately on-device
                val nextTeams = teamsCommandState.teams.map { t ->
                    if (t.teamId == teamId) t.copy(
                        isTeamVerified = isVer,
                        teamVerifiedBadgeStyle = style.key,
                        teamVerifiedReason = reason,
                        teamVerifiedAtMs = System.currentTimeMillis(),
                        allowPublicPosts = allowPosts,
                        allowPublicStories = allowStories
                    ) else t
                }
                onUpdateLocalTeamsState(
                    teamsCommandState.copy(teams = nextTeams),
                    "TEAM_VERIFY:$teamId:$isVer:${style.key}:$reason"
                )
            }
        },
        onSetDefaultBadge = { badgeKey, reason ->
            scope.launch {
                bundle.repo.adminUpdateBadgeConfig("set_default", "", badgeKey.key, reason)
                    .onSuccess { onShowMessage(tbs.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "ERR_BADGE_UPDATE") }
            }
        },
        onSetRoleBadge = { role, badgeKey, reason ->
            scope.launch {
                bundle.repo.adminUpdateBadgeConfig("set_role", RoleBadgeKey.roleKeyFor(role), badgeKey.key, reason)
                    .onSuccess { onShowMessage(tbs.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "ERR_BADGE_UPDATE") }
            }
        },
        onResetRoleToInherit = { role, reason ->
            scope.launch {
                bundle.repo.adminUpdateBadgeConfig("inherit_default", RoleBadgeKey.roleKeyFor(role), RoleBadgeKey.BLUE_VERIFIED_STANDARD.key, reason)
                    .onSuccess { onShowMessage(tbs.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "ERR_BADGE_UPDATE") }
            }
        },
        onModerateContent = { contentType, targetId, action, reason ->
            scope.launch {
                bundle.repo.adminModerateTeamContent(contentType, targetId, action, reason)
                    .onSuccess { onShowMessage(tbs.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "ERR_MODERATE") }
            }
        },
        onDismiss = onDismiss
    )
}

@Composable
fun PublicTeamStoryModalHost(
    story: TeamPublicStory?,
    teams: List<TeamRecord>,
    selectedLanguage: AppLanguage,
    currentAthlete: AthleteProfile,
    currentUserRole: JlsnRole,
    isVerifiedAdmin: Boolean,
    bundle: TeamPublishingBundle,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (story == null) return
    val scope = rememberCoroutineScope()
    val tbs = remember(selectedLanguage) { teamBadgeStringsFor(selectedLanguage) }
    val team = remember(teams, story.teamId) { teams.firstOrNull { it.teamId == story.teamId } }
    TeamStoryViewerOverlay(
        story = story,
        team = team,
        selectedLanguage = selectedLanguage,
        actorUid = currentAthlete.userId.ifBlank { currentAthlete.id },
        isVerifiedAdmin = isVerifiedAdmin,
        onRecordSelfView = { sid ->
            scope.launch { bundle.repo.recordStoryView(sid, currentAthlete, currentUserRole) }
        },
        onLoadViewers = { sid ->
            bundle.repo.fetchStoryViewers(sid).getOrDefault(emptyList())
        },
        onAdminModerate = if (isVerifiedAdmin) { action ->
            scope.launch {
                bundle.repo.adminModerateTeamContent("story", story.id, action, "admin_story_overlay")
                    .onSuccess { onShowMessage(tbs.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "ERR_MODERATE") }
                onDismiss()
            }
        } else null,
        onDismiss = onDismiss
    )
}
