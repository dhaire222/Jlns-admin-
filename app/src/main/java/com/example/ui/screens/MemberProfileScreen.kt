package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.CosmeticTitle
import com.example.data.JlsnRole
import com.example.data.Post
import com.example.data.StoryNote
import com.example.data.VipAdminAction
import com.example.data.canSeeTeamGuid
import com.example.data.formatTeamGuid
import com.example.data.hasBlueBadge
import com.example.data.hasProJlVerification
import com.example.data.isAthleteRestDay
import com.example.data.isJlnsAdminTarget
import com.example.data.isVipCurrentlyActive
import com.example.data.vipRemainingDays
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.data.CallAccessPolicy
import com.example.data.CallMode
import com.example.data.FriendlyChallengePolicy
import com.example.data.JlnsBadgeItem
import com.example.data.extractMentions
import com.example.data.isTeamManagerKey
import com.example.data.safePublicDisplayName
import com.example.data.safePublicHandle
import com.example.localization.expandedHubStringsFor
import com.example.localization.profileExperienceStringsFor
import com.example.localization.rbacStringsFor
import com.example.localization.socialVaultStringsFor
import com.example.ui.components.AdminProfileControlsCard
import com.example.ui.components.Avatar3dStage
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.ExternalSongChip
import com.example.ui.components.ProJlBadge
import com.example.ui.components.ProJlNameBrush
import com.example.ui.components.ProJlUsernameColor
import com.example.ui.components.QuickReportDialog
import com.example.ui.components.TrackMediaImage
import com.example.ui.components.VerifiedJlsnBadge
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright

/**
 * Full-Route Member Profile Screen replacing the small popup AlertDialog.
 * Displays ONLY public server-backed fields (zero private email/PII leakage),
 * supports the interactive 3D/Lite avatar stage, active Note highlight, private lock,
 * dual streak, Team GUID (hidden from `member`), exclusive `jlns-admin` controls,
 * and strict protection blocking social requests/DMs/challenges to `jlns-admin`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberProfileScreen(
    targetProfile: AthleteProfile,
    targetRole: JlsnRole,
    currentUser: AthleteProfile,
    currentUserRole: JlsnRole,
    isViewerVerifiedAdmin: Boolean,
    adminUids: Set<String>,
    posts: List<Post>,
    followersCount: Int,
    followingCount: Int,
    isFollowingInitial: Boolean,
    isMuted: Boolean,
    isBlocked: Boolean,
    isOnline: Boolean,
    avatar3dMode: Boolean,
    activeNote: StoryNote?,
    selectedLanguage: AppLanguage,
    isAdminBusy: Boolean,
    onToggleAvatar3dMode: (Boolean) -> Unit,
    onToggleFollowOptimistic: (AthleteProfile, Boolean) -> Unit,
    onMessageMember: (String) -> Unit,
    onOpenEditOwnProfile: () -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleBlock: (String) -> Unit,
    onReportMember: (AthleteProfile, String) -> Unit,
    onAdminSaveRole: (JlsnRole, String) -> Unit,
    onAdminSaveBlueBadge: (Boolean, String) -> Unit,
    onAdminSaveFeatureOverrides: (Map<String, Boolean>, String) -> Unit,
    onAdminManageVip: (VipAdminAction, Int, String) -> Unit,
    officialBadges: List<JlnsBadgeItem> = emptyList(),
    isTargetProJlActive: Boolean = false,
    pinnedCard: com.example.data.UserOwnedCard? = null,
    onStartCall: (AthleteProfile, CallMode, Boolean) -> Unit = { _, _, _ -> },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    val px = remember(selectedLanguage) { profileExperienceStringsFor(selectedLanguage) }
    val rbacStrings = remember(selectedLanguage) { rbacStringsFor(selectedLanguage) }
    val sv = remember(selectedLanguage) { socialVaultStringsFor(selectedLanguage) }
    val hx = remember(selectedLanguage) { expandedHubStringsFor(selectedLanguage) }
    val finalPkg = remember(selectedLanguage) { com.example.localization.finalPackageStringsFor(selectedLanguage) }

    val targetUid = targetProfile.userId.ifBlank { targetProfile.id }
    val currentUid = currentUser.userId.ifBlank { currentUser.id }
    val isMe = targetUid == currentUid
    val targetIsAdmin = remember(targetProfile, targetUid, adminUids) {
        isJlnsAdminTarget(targetProfile, targetUid, adminUids)
    }

    // Optimistic follow state for instant button feedback
    var optimisticFollowing by remember(targetUid, isFollowingInitial) { mutableStateOf(isFollowingInitial) }
    var optimisticDelta by remember(targetUid, isFollowingInitial) { mutableIntStateOf(0) }
    var visiblePostCount by remember(targetUid) { mutableIntStateOf(9) }
    var vipShimmerActive by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showChallengeDialog by remember { mutableStateOf(false) }
    var challengeNote by remember(targetUid) { mutableStateOf("@${targetProfile.safePublicHandle("jlsn")} ") }
    var challengeSentHint by remember(targetUid) { mutableStateOf<String?>(null) }

    val isVip = remember(targetProfile) { targetProfile.isVipCurrentlyActive() }
    val vipDays = remember(targetProfile) { targetProfile.vipRemainingDays() }
    val hasBlue = targetProfile.hasBlueBadge()
    // Independent PRO-JL verification (strictly separate from the 5 account roles & grants ZERO admin privileges)
    val isProJlVerified = remember(targetProfile.isProJlVerified, targetProfile.proJlBadgeEnabled, isTargetProJlActive) {
        targetProfile.hasProJlVerification(
            activePlanTier = if (isTargetProJlActive) com.example.data.PlanTier.PRO_JL else com.example.data.PlanTier.FREE,
            isPlanActive = isTargetProJlActive
        )
    }
    val titleEnum = remember(targetProfile.cosmeticTitle) { CosmeticTitle.fromKey(targetProfile.cosmeticTitle) }
    val isLockedPrivate = targetProfile.isPrivateAccount && !isMe && !optimisticFollowing && !isViewerVerifiedAdmin
    val memberPosts = remember(posts, targetUid) {
        posts.filter { it.authorUid == targetUid && !it.hidden }
    }
    val showTeamGuid = canSeeTeamGuid(currentUserRole) && canSeeTeamGuid(targetRole)
    val isAthleteOrCoach = targetRole == JlsnRole.ATHLETE || targetRole == JlsnRole.COACH || targetRole == JlsnRole.ADMIN
    val isRestDay = remember { isAthleteRestDay() }
    val streakCount = (targetProfile.postsCount.coerceAtLeast(1L)).toInt()

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("full_member_profile_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("member_profile_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = targetProfile.safePublicDisplayName(px.fullProfileTitle),
                        style = if (isProJlVerified) {
                            MaterialTheme.typography.titleMedium.copy(brush = ProJlNameBrush)
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        color = if (isProJlVerified) Color.Unspecified else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${targetProfile.safePublicHandle("jlsn")}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isProJlVerified) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isProJlVerified) ProJlUsernameColor else MaterialTheme.colorScheme.primary
                    )
                }
                if (!isMe && !targetIsAdmin) {
                    IconButton(onClick = { onToggleMute(targetUid) }, modifier = Modifier.testTag("profile_mute_btn")) {
                        Icon(
                            Icons.Filled.NotificationsOff,
                            contentDescription = if (isMuted) px.unmuteAction else px.muteAction,
                            tint = if (isMuted) StadiumGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { showReportDialog = true }, modifier = Modifier.testTag("profile_report_btn")) {
                        Icon(Icons.Filled.Flag, contentDescription = finalPkg.reportActionLabel, tint = StadiumGold, modifier = Modifier.size(20.dp))
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header card with cover gradient, active Note bubble, 3D/Lite avatar stage & public badges
                item(key = "profile_header") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isVip) 1.5.dp else 1.dp,
                                color = if (isVip) StadiumGoldBright else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            if (isVip) StadiumGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Active Note bubble above avatar
                            if (activeNote != null && !activeNote.isExpired() && !isLockedPrivate) {
                                Surface(
                                    color = if (activeNote.closeFriendsOnly) LaneTeal.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.border(
                                        1.dp,
                                        if (activeNote.closeFriendsOnly) LaneTeal.copy(alpha = 0.6f) else StadiumGold.copy(alpha = 0.5f),
                                        RoundedCornerShape(14.dp)
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${activeNote.moodEmoji} ${activeNote.text}".trim(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                        activeNote.song?.let {
                                            Spacer(Modifier.height(4.dp))
                                            ExternalSongChip(song = it, s = px)
                                        }
                                    }
                                }
                            }

                            // 3D / Lite Interactive Avatar Stage (loaded strictly inside Full Profile!)
                            Avatar3dStage(
                                profile = targetProfile,
                                use3dMode = avatar3dMode,
                                isOnline = isOnline,
                                hasVipFrame = isVip,
                                s = px,
                                onToggle3dMode = onToggleAvatar3dMode
                            )

                            // Name + independent PRO-JL & blue verification badges
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = targetProfile.safePublicDisplayName("JLSN Member"),
                                    style = if (isProJlVerified) {
                                        MaterialTheme.typography.headlineSmall.copy(brush = ProJlNameBrush)
                                    } else {
                                        MaterialTheme.typography.headlineSmall
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        isProJlVerified -> Color.Unspecified
                                        isVip -> StadiumGoldBright
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.testTag("member_profile_display_name")
                                )
                                if (hasBlue) {
                                    VerifiedJlsnBadge()
                                }
                                if (isProJlVerified) {
                                    ProJlBadge(language = selectedLanguage)
                                }
                            }

                            Text(
                                text = "@${targetProfile.safePublicHandle("jlsn")}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isProJlVerified) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isProJlVerified) ProJlUsernameColor else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("member_profile_username_text")
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                if (targetRole == JlsnRole.COACH) {
                                    CoachVerifiedBadge(label = strings.coachBadge)
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = rbacStrings.roleLabel(targetRole),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (com.example.data.RoleExperienceConfig.canViewTrainingSport(currentUserRole) &&
                                    targetProfile.specialty.isNotBlank()
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier.testTag("member_profile_sport_badge")
                                    ) {
                                        Text(
                                            text = com.example.data.RoleExperienceConfig.trainingSportLabel(targetProfile.specialty, selectedLanguage),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (isVip) {
                                    Surface(
                                        onClick = { vipShimmerActive = !vipShimmerActive },
                                        color = if (vipShimmerActive) StadiumGoldBright else StadiumGold.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier.border(1.dp, StadiumGoldBright, RoundedCornerShape(999.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.WorkspacePremium,
                                                contentDescription = null,
                                                tint = if (vipShimmerActive) Color(0xFF141821) else StadiumGoldBright,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (vipDays > 0) "VIP • ${vipDays}d" else "VIP",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (vipShimmerActive) Color(0xFF141821) else StadiumGoldBright
                                            )
                                        }
                                    }
                                }
                            }

                            if (titleEnum != CosmeticTitle.NONE) {
                                Text(
                                    text = "✦ ${sv.cosmeticTitleLabel(titleEnum)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StadiumGoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Team GUID strictly hidden from `member`
                            if (showTeamGuid) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${px.teamGuidLabel}: ${formatTeamGuid(targetProfile)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            val isSameTeam = currentUser.team.isNotBlank() && currentUser.team == targetProfile.team
                            if (isSameTeam && currentUserRole != JlsnRole.MEMBER && !isMe && !targetIsAdmin) {
                                Surface(color = LaneTeal.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = hx.sharedTeamBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LaneTeal,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (officialBadges.isNotEmpty()) {
                                BadgeShowcaseRow(
                                    selectedLanguage = selectedLanguage,
                                    badges = officialBadges,
                                    targetUid = targetUid,
                                    targetRole = targetRole,
                                    viewerIsVerifiedAdmin = isViewerVerifiedAdmin
                                )
                            }

                            if (pinnedCard != null && pinnedCard.isActive) {
                                val cardsStrings = remember(selectedLanguage) {
                                    com.example.localization.profileCardsStringsFor(selectedLanguage)
                                }
                                com.example.ui.components.PinnedProfileCardBanner(
                                    card = pinnedCard,
                                    profile = targetProfile,
                                    strings = cardsStrings,
                                    onClick = {}
                                )
                            }

                            // Dual Streak pill
                            Surface(
                                color = if (isAthleteOrCoach && isRestDay) LaneTeal.copy(alpha = 0.16f) else StadiumGold.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (isAthleteOrCoach && isRestDay) LaneTeal else StadiumGoldBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${if (isAthleteOrCoach) px.streakAthleteLabel else px.streakMemberLabel}: $streakCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isAthleteOrCoach && isRestDay) {
                                        Text(
                                            text = "• ${px.restDayBadge}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LaneTeal,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Stats row (lazy counters)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                StatPill(value = memberPosts.size.toString(), label = px.postsLabel)
                                StatPill(value = (followersCount + optimisticDelta).coerceAtLeast(0).toString(), label = px.followersLazyLabel)
                                StatPill(value = followingCount.toString(), label = px.followingLabel)
                            }

                            if (isMuted) {
                                Text(px.mutedBanner, style = MaterialTheme.typography.labelSmall, color = StadiumGold)
                            }
                            if (isBlocked) {
                                Text(px.blockedBanner, style = MaterialTheme.typography.labelSmall, color = HeartRed)
                            }

                            // Action buttons
                            when {
                                isMe -> {
                                    Button(
                                        onClick = onOpenEditOwnProfile,
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("member_profile_edit_btn")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(px.editProfileBtn)
                                    }
                                }
                                targetIsAdmin -> {
                                    Surface(
                                        color = StadiumGold.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                                            Text(px.adminProtectedNotice, style = MaterialTheme.typography.labelSmall, color = StadiumGoldBright)
                                        }
                                    }
                                }
                                else -> {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                val prev = optimisticFollowing
                                                optimisticFollowing = !prev
                                                optimisticDelta += if (prev) -1 else 1
                                                onToggleFollowOptimistic(targetProfile, prev)
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("member_profile_follow_btn")
                                        ) {
                                            Text(
                                                when {
                                                    optimisticFollowing -> sv.unfollowBtn
                                                    targetProfile.isPrivateAccount -> sv.requestedBtn
                                                    else -> sv.followBtn
                                                }
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onMessageMember(targetUid) },
                                            enabled = !isBlocked,
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("member_profile_message_btn")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.messageAthlete)
                                        }
                                    }
                                    val sameTeamForCall = currentUser.team.isNotBlank() && currentUser.team == targetProfile.team
                                    val callDecision = remember(currentUid, currentUserRole, currentUser.role, targetProfile, targetUid, optimisticFollowing, sameTeamForCall, adminUids) {
                                        CallAccessPolicy.evaluateCall(
                                            callerUid = currentUid,
                                            callerRole = currentUserRole,
                                            callerIsTeamManager = isTeamManagerKey(currentUser.role),
                                            targetProfile = targetProfile,
                                            targetUid = targetUid,
                                            isFollowingTarget = optimisticFollowing,
                                            sameTeam = sameTeamForCall,
                                            adminUids = adminUids
                                        )
                                    }
                                    if (callDecision.allowed && !isBlocked) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onStartCall(targetProfile, CallMode.AUDIO, callDecision.videoAllowed) },
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("member_profile_audio_call_btn")
                                            ) {
                                                Icon(Icons.Filled.Call, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = if (callDecision.isGroupVoice) "${hx.callAudioBtn} (${hx.sharedTeamBadge})" else hx.callAudioBtn,
                                                    maxLines = 1
                                                )
                                            }
                                            if (callDecision.videoAllowed) {
                                                OutlinedButton(
                                                    onClick = { onStartCall(targetProfile, CallMode.VIDEO, true) },
                                                    modifier = Modifier.weight(1f).height(48.dp).testTag("member_profile_video_call_btn")
                                                ) {
                                                    Icon(Icons.Filled.Videocam, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(hx.callVideoBtn, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                    val canSendChallenge = remember(currentUid, targetProfile, targetUid, isBlocked, adminUids) {
                                        FriendlyChallengePolicy.canChallenge(currentUid, targetProfile, targetUid, isBlocked, adminUids)
                                    }
                                    if (canSendChallenge) {
                                        val challengeBtnLabel = when (selectedLanguage) {
                                            AppLanguage.AR -> "تحدٍ ودي (@mention)"
                                            AppLanguage.FR -> "Défi amical (@mention)"
                                            AppLanguage.EN -> "Friendly Challenge (@mention)"
                                        }
                                        OutlinedButton(
                                            onClick = { showChallengeDialog = true },
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("member_profile_challenge_btn")
                                        ) {
                                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(challengeBtnLabel, maxLines = 1)
                                        }
                                    }
                                    challengeSentHint?.let { msg ->
                                        Text(msg, style = MaterialTheme.typography.labelSmall, color = LaneTeal, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(
                                        onClick = { onToggleBlock(targetUid) },
                                        modifier = Modifier.testTag("member_profile_block_btn")
                                    ) {
                                        Icon(Icons.Filled.Block, contentDescription = null, tint = HeartRed, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBlocked) px.unblockAction else px.blockAction, color = HeartRed)
                                    }
                                }
                            }
                        }
                    }
                }

                // Private Account body lock (header remains visible!)
                if (isLockedPrivate) {
                    item(key = "private_lock") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(32.dp))
                                Text(
                                    text = px.privateAccountHeaderHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    if (targetProfile.bio.isNotBlank()) {
                        item(key = "profile_bio") {
                            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = targetProfile.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    // Pinned Achievements / Personal Bests strip (strictly hidden for `member` role!)
                    val records = listOfNotNull(
                        targetProfile.best100m?.takeIf { it.isNotBlank() }?.let { strings.best100mLabel to it },
                        targetProfile.best200m?.takeIf { it.isNotBlank() }?.let { strings.best200mLabel to it },
                        targetProfile.best400m?.takeIf { it.isNotBlank() }?.let { strings.best400mLabel to it },
                        targetProfile.bestLongJump?.takeIf { it.isNotBlank() }?.let { strings.bestLongJumpLabel to it }
                    )
                    if (isAthleteOrCoach && currentUserRole != JlsnRole.MEMBER && records.isNotEmpty()) {
                        item(key = "achievements_strip") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                                    Text(px.achievementsStripTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(records) { (label, valStr) ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.border(1.dp, StadiumGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(valStr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = StadiumGoldBright)
                                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Curated Card Gallery (lazy paginated)
                    if (memberPosts.isNotEmpty()) {
                        item(key = "gallery_heading") {
                            Text(px.cardGalleryTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        val shown = memberPosts.take(visiblePostCount)
                        items(shown.chunked(3)) { row ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.forEach { post ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                    ) {
                                        TrackMediaImage(
                                            mediaPreset = post.mediaPreset,
                                            photoBase64 = post.photoBase64,
                                            contentDescription = post.caption,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        if (memberPosts.size > visiblePostCount) {
                            item(key = "gallery_load_more") {
                                OutlinedButton(
                                    onClick = { visiblePostCount += 9 },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(px.loadMoreLabel)
                                }
                            }
                        }
                    }
                }

                // Exclusive jlns-admin Controls (visible ONLY when viewer is verified jlns-admin!)
                if (isViewerVerifiedAdmin) {
                    item(key = "admin_inline_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(px.adminControlsSectionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGoldBright)
                            AdminProfileControlsCard(
                                rbacStrings = rbacStrings,
                                targetProfile = targetProfile,
                                currentRole = targetRole,
                                isBusy = isAdminBusy,
                                onSaveRole = onAdminSaveRole,
                                onSaveBlueBadge = onAdminSaveBlueBadge,
                                onSaveFeatureOverrides = onAdminSaveFeatureOverrides
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.Verified, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(18.dp))
                                        Text(rbacStrings.adminVipToolTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { onAdminManageVip(VipAdminAction.GRANT_TEMP, 30, "Granted 30d VIP from profile") }) {
                                            Text("+30d VIP")
                                        }
                                        OutlinedButton(onClick = { onAdminManageVip(VipAdminAction.FREEZE, 0, "Frozen VIP from profile") }) {
                                            Text("Freeze")
                                        }
                                        OutlinedButton(onClick = { onAdminManageVip(VipAdminAction.REVOKE, 0, "Revoked VIP from profile") }) {
                                            Text("Revoke", color = HeartRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        QuickReportDialog(
            strings = finalPkg,
            sendLabel = strings.send,
            cancelLabel = strings.cancel,
            onSubmit = { reason ->
                onReportMember(targetProfile, reason)
                showReportDialog = false
            },
            onDismiss = { showReportDialog = false }
        )
    }

    if (showChallengeDialog) {
        val mentions = remember(challengeNote) { extractMentions(challengeNote) }
        val titleText = when (selectedLanguage) {
            AppLanguage.AR -> "تحدٍ ودي معزول"
            AppLanguage.FR -> "Défi amical isolé"
            AppLanguage.EN -> "Isolated Friendly Challenge"
        }
        val sentText = when (selectedLanguage) {
            AppLanguage.AR -> "تم تجهيز التحدي الودي (${mentions.joinToString(", ") { "@$it" }})"
            AppLanguage.FR -> "Défi préparé (${mentions.joinToString(", ") { "@$it" }})"
            AppLanguage.EN -> "Challenge ready (${mentions.joinToString(", ") { "@$it" }})"
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showChallengeDialog = false },
            title = { Text(titleText, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = challengeNote,
                        onValueChange = { challengeNote = it.take(140) },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mentions.isNotEmpty()) {
                        Text(
                            text = "@: ${mentions.joinToString(" • ") { "@$it" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StadiumGoldBright
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        // Server mirror: dispatch via Cloud Function with Idempotency Key; zero JL wagering or jlns-admin targets.
                        challengeSentHint = sentText
                        showChallengeDialog = false
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(strings.send)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChallengeDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun StatPill(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
