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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.automirrored.filled.Chat
import com.example.data.AthleteGender
import com.example.data.AthleteProfile
import com.example.data.Post
import com.example.data.TrackDiscipline
import com.example.data.UiState
import com.example.localization.LocalAppStrings
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.GenderBadge
import com.example.ui.components.TrackMediaImage
import com.example.ui.components.VerifiedJlsnBadge

@Composable
fun ExploreScreen(
    postsState: UiState<List<Post>>,
    athletesState: UiState<List<AthleteProfile>>,
    followingIds: Set<String>,
    likedIds: Set<String>,
    savedIds: Set<String>,
    currentUserId: String,
    coachUids: Set<String>,
    isVerifiedCoach: Boolean,
    onToggleFollow: (String) -> Unit,
    onMessageAthlete: (String) -> Unit,
    onToggleLike: (Post) -> Unit,
    onToggleSave: (Post) -> Unit,
    onOpenComments: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onAskAiForAthlete: ((AthleteProfile) -> Unit)? = null,
    onToggleFollowProfile: ((AthleteProfile, Boolean) -> Unit)? = null,
    onRecordProfileVisit: ((AthleteProfile) -> Unit)? = null,
    onOpenMemberProfile: ((AthleteProfile) -> Unit)? = null,
    closedTeamIds: Set<String> = emptySet(),
    currentUserRole: com.example.data.JlsnRole = com.example.data.JlsnRole.MEMBER,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val px = remember(strings.language) { com.example.localization.profileExperienceStringsFor(strings.language) }
    var query by remember { mutableStateOf("") }
    var selectedDiscipline by remember { mutableStateOf<TrackDiscipline?>(null) }
    var roleFilter by remember { mutableStateOf("ALL") } // ALL, COACH, RUNNER, VERIFIED
    var activeOnly by remember { mutableStateOf(false) }
    var focusedPost by remember { mutableStateOf<Post?>(null) }
    var focusedAthlete by remember { mutableStateOf<AthleteProfile?>(null) }
    var visiblePostsLimit by remember { mutableStateOf(18) }
    var visibleAthletesLimit by remember { mutableStateOf(12) }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val allAthletes = (athletesState as? UiState.Success)?.data.orEmpty()
    val activeAuthorUids = remember(allPosts) { allPosts.map { it.authorUid }.toSet() }

    val filteredPosts by remember(allPosts, query, selectedDiscipline, roleFilter, activeOnly, coachUids, allAthletes, closedTeamIds) {
        derivedStateOf {
            val verifiedUids = allAthletes
                .filter { it.identityConfirmed || coachUids.contains(it.userId.ifBlank { it.id }) }
                .map { it.userId.ifBlank { it.id } }
                .toSet()
            allPosts.filter { post ->
                val notClosedTeam = closedTeamIds.isEmpty() || !closedTeamIds.contains(post.team)
                val matchesDiscipline = selectedDiscipline == null ||
                    post.discipline.equals(selectedDiscipline!!.key, ignoreCase = true)
                val matchesRole = when (roleFilter) {
                    "COACH" -> coachUids.contains(post.authorUid)
                    "RUNNER" -> !coachUids.contains(post.authorUid)
                    "VERIFIED" -> verifiedUids.contains(post.authorUid)
                    else -> true
                }
                val matchesActivity = !activeOnly || post.likesCount > 0L || post.commentsCount > 0L
                val q = query.trim()
                val matchesQuery = q.isBlank() ||
                    post.caption.contains(q, ignoreCase = true) ||
                    post.authorName.contains(q, ignoreCase = true) ||
                    post.location.contains(q, ignoreCase = true) ||
                    (post.statLabel?.contains(q, ignoreCase = true) == true)
                notClosedTeam &&
                    !com.example.data.ImageUtils.isLegacyTrackPresetMedia(post.mediaPreset, post.photoBase64) &&
                    matchesDiscipline &&
                    matchesRole &&
                    matchesActivity &&
                    matchesQuery
            }
        }
    }

    val filteredAthletes by remember(allAthletes, query, roleFilter, activeOnly, coachUids, activeAuthorUids, closedTeamIds) {
        derivedStateOf {
            val q = query.trim()
            allAthletes.filter { athlete ->
                val notClosedTeam = closedTeamIds.isEmpty() || !closedTeamIds.contains(athlete.team)
                val uid = athlete.userId.ifBlank { athlete.id }
                val isCoach = coachUids.contains(uid)
                val isVerified = athlete.identityConfirmed || isCoach
                val isActive = athlete.postsCount > 0L || activeAuthorUids.contains(uid)
                val matchesRole = when (roleFilter) {
                    "COACH" -> isCoach
                    "RUNNER" -> !isCoach
                    "VERIFIED" -> isVerified
                    else -> true
                }
                val matchesActivity = !activeOnly || isActive
                val matchesQuery = q.isBlank() ||
                    athlete.displayName.contains(q, ignoreCase = true) ||
                    athlete.handle.contains(q, ignoreCase = true) ||
                    athlete.specialty.contains(q, ignoreCase = true)
                notClosedTeam && matchesRole && matchesActivity && matchesQuery
            }
        }
    }

    val visibleAthletes = remember(filteredAthletes, visibleAthletesLimit) {
        filteredAthletes.take(visibleAthletesLimit)
    }
    val visiblePosts = remember(filteredPosts, visiblePostsLimit) {
        filteredPosts.take(visiblePostsLimit)
    }
    val chunkedRows = remember(visiblePosts) { visiblePosts.chunked(3) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "explore_search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.searchPlaceholder) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = strings.close)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("explore_search_input")
                )
            }

            item(key = "explore_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedDiscipline == null,
                            onClick = { selectedDiscipline = null },
                            label = { Text(strings.allDisciplines) },
                            modifier = Modifier.testTag("filter_all")
                        )
                    }
                    items(TrackDiscipline.entries) { discipline ->
                        FilterChip(
                            selected = selectedDiscipline == discipline,
                            onClick = {
                                selectedDiscipline = if (selectedDiscipline == discipline) null else discipline
                            },
                            label = { Text(strings.disciplineLabel(discipline)) },
                            modifier = Modifier.testTag("filter_${discipline.key.lowercase()}")
                        )
                    }
                }
            }

            item(key = "explore_role_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val roleItems = listOf(
                        "ALL" to strings.filterAllRoles,
                        "COACH" to strings.filterCoachRole,
                        "RUNNER" to strings.filterRunnerRole,
                        "VERIFIED" to strings.filterVerifiedRole
                    )
                    items(roleItems) { (key, label) ->
                        FilterChip(
                            selected = roleFilter == key,
                            onClick = { roleFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("role_filter_${key.lowercase()}")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeOnly,
                            onClick = { activeOnly = !activeOnly },
                            label = { Text(strings.filterActiveOnly) },
                            modifier = Modifier.testTag("activity_filter_active")
                        )
                    }
                }
            }

            if (filteredAthletes.isNotEmpty()) {
                item(key = "athletes_heading") {
                    Text(
                        text = strings.teammatesTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)
                    )
                }
                item(key = "athletes_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(visibleAthletes, key = { it.userId.ifBlank { it.id } }) { athlete ->
                            val targetUid = athlete.userId.ifBlank { athlete.id }
                            val isMe = targetUid == currentUserId
                            val isFollowing = followingIds.contains(targetUid)
                            AthleteDirectoryCard(
                                athlete = athlete,
                                viewerRole = currentUserRole,
                                isMe = isMe,
                                isCoach = coachUids.contains(targetUid),
                                isFollowing = isFollowing,
                                onToggleFollow = {
                                    if (onToggleFollowProfile != null) onToggleFollowProfile(athlete, isFollowing)
                                    else onToggleFollow(targetUid)
                                },
                                onMessage = { onMessageAthlete(targetUid) },
                                onAskAi = onAskAiForAthlete?.let { cb -> { cb(athlete) } },
                                onOpenProfile = {
                                    if (!isMe) onRecordProfileVisit?.invoke(athlete)
                                    if (onOpenMemberProfile != null) {
                                        onOpenMemberProfile(athlete)
                                    } else {
                                        focusedAthlete = athlete
                                    }
                                }
                            )
                        }
                        if (filteredAthletes.size > visibleAthletesLimit) {
                            item(key = "load_more_athletes") {
                                OutlinedButton(
                                    onClick = { visibleAthletesLimit += 12 },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("explore_load_more_athletes")
                                ) {
                                    Text(px.loadMoreLabel)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            if (filteredPosts.isEmpty()) {
                item(key = "explore_empty") {
                    Text(
                        text = strings.noPostsMatch,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp)
                    )
                }
            } else {
                items(chunkedRows) { rowPosts ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rowPosts.forEach { post ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clickable { focusedPost = post }
                                    .testTag("explore_grid_${post.id}")
                            ) {
                                if (!post.photoBase64.isNullOrBlank()) {
                                    TrackMediaImage(
                                        mediaPreset = post.mediaPreset,
                                        photoBase64 = post.photoBase64,
                                        contentDescription = post.caption,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFF161B24))
                                            .padding(8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = post.caption,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.88f),
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.50f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Favorite,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = post.likesCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                        repeat(3 - rowPosts.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (filteredPosts.size > visiblePostsLimit) {
                    item(key = "explore_load_more_posts") {
                        OutlinedButton(
                            onClick = { visiblePostsLimit += 18 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .height(48.dp)
                                .testTag("explore_load_more_posts")
                        ) {
                            Text(px.loadMoreLabel)
                        }
                    }
                }
            }
        }
    }

    focusedPost?.let { post ->
        val freshPost = allPosts.firstOrNull { it.id == post.id } ?: post
        Dialog(
            onDismissRequest = { focusedPost = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = { focusedPost = null }) {
                            Icon(Icons.Filled.Close, contentDescription = strings.close)
                        }
                    }
                    val authorProfile = allAthletes.firstOrNull { (it.userId.ifBlank { it.id }) == freshPost.authorUid }
                    PostCard(
                        post = freshPost,
                        authorAvatarBase64 = authorProfile?.avatarBase64,
                        isAuthorCoach = coachUids.contains(freshPost.authorUid),
                        isLiked = likedIds.contains(freshPost.id),
                        isSaved = savedIds.contains(freshPost.id),
                        canDelete = freshPost.authorUid == currentUserId || isVerifiedCoach,
                        isCoachDelete = freshPost.authorUid != currentUserId && isVerifiedCoach,
                        onToggleLike = { onToggleLike(freshPost) },
                        onToggleSave = { onToggleSave(freshPost) },
                        onOpenComments = {
                            focusedPost = null
                            onOpenComments(freshPost)
                        },
                        onDeletePost = {
                            onDeletePost(freshPost)
                            focusedPost = null
                        },
                        onAuthorClick = if (onOpenMemberProfile != null && authorProfile != null) {
                            {
                                focusedPost = null
                                onOpenMemberProfile(authorProfile)
                            }
                        } else null
                    )
                }
            }
        }
    }

    focusedAthlete?.let { member ->
        val memberUid = member.userId.ifBlank { member.id }
        val isMe = memberUid == currentUserId
        val isFollowing = followingIds.contains(memberUid)
        val sv = remember(strings.language) { com.example.localization.socialVaultStringsFor(strings.language) }
        val titleEnum = remember(member.cosmeticTitle) { com.example.data.CosmeticTitle.fromKey(member.cosmeticTitle) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { focusedAthlete = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AthleteAvatar(
                        name = member.displayName.ifBlank { "J" },
                        avatarPreset = member.avatarPreset,
                        avatarBase64 = member.avatarBase64,
                        size = 44.dp,
                        hasStoryRing = false
                    )
                    Column {
                        Text(member.displayName.ifBlank { "JLSN" }, fontWeight = FontWeight.Bold)
                        Text("@${member.handle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (titleEnum != com.example.data.CosmeticTitle.NONE) {
                        Text(
                            text = "✦ ${sv.cosmeticTitleLabel(titleEnum)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = com.example.ui.theme.StadiumGoldBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (member.isPrivateAccount && !isMe && !isFollowing) {
                        Text(sv.privateAccountLockedNote, style = MaterialTheme.typography.bodySmall, color = com.example.ui.theme.StadiumGold)
                    } else if (member.bio.isNotBlank()) {
                        Text(member.bio, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                if (!isMe) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (onToggleFollowProfile != null) onToggleFollowProfile(member, isFollowing)
                            else onToggleFollow(memberUid)
                        }) {
                            Text(
                                when {
                                    isFollowing -> sv.unfollowBtn
                                    member.isPrivateAccount -> sv.requestedBtn
                                    else -> sv.followBtn
                                }
                            )
                        }
                        OutlinedButton(onClick = {
                            focusedAthlete = null
                            onMessageAthlete(memberUid)
                        }) {
                            Text(strings.messageAthlete)
                        }
                    }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { focusedAthlete = null }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun AthleteDirectoryCard(
    athlete: AthleteProfile,
    viewerRole: com.example.data.JlsnRole = com.example.data.JlsnRole.MEMBER,
    isMe: Boolean,
    isCoach: Boolean,
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    onMessage: () -> Unit,
    onAskAi: (() -> Unit)? = null,
    onOpenProfile: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val rbacStrings = remember(strings.language) { com.example.localization.rbacStringsFor(strings.language) }
    val showSport = com.example.data.RoleExperienceConfig.canViewTrainingSport(viewerRole) && athlete.specialty.isNotBlank()
    val targetRole = remember(athlete.role) { com.example.data.JlsnRole.fromKey(athlete.role) }
    val targetUid = athlete.userId.ifBlank { athlete.id }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(164.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable { onOpenProfile() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AthleteAvatar(
                name = athlete.displayName.ifBlank { "J" },
                avatarPreset = athlete.avatarPreset,
                avatarBase64 = athlete.avatarBase64,
                size = 54.dp,
                hasStoryRing = true
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = athlete.displayName.ifBlank { "JLSN" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(3.dp))
                VerifiedJlsnBadge()
            }
            if (isCoach) {
                Spacer(Modifier.height(3.dp))
                CoachVerifiedBadge(label = strings.coachBadge)
            } else if (showSport) {
                Text(
                    text = com.example.data.RoleExperienceConfig.trainingSportLabel(athlete.specialty, strings.language),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = rbacStrings.roleLabel(targetRole),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val athleteGender = remember(athlete.gender) { AthleteGender.fromKey(athlete.gender) }
            if (athleteGender != null) {
                Spacer(Modifier.height(4.dp))
                GenderBadge(
                    gender = athleteGender,
                    label = strings.genderLabel(athleteGender)
                )
            }
            Spacer(Modifier.height(10.dp))
            if (!isMe) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isFollowing) {
                        OutlinedButton(
                            onClick = onToggleFollow,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(strings.following, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = onToggleFollow,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(strings.follow, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = onMessage,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("explore_msg_button_$targetUid")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = strings.messageAthlete,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
            if (onAskAi != null) {
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.TextButton(
                    onClick = onAskAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("explore_ask_ai_$targetUid")
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = com.example.ui.theme.StadiumGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("AI", style = MaterialTheme.typography.labelSmall, color = com.example.ui.theme.StadiumGold)
                }
            }
        }
    }
}
