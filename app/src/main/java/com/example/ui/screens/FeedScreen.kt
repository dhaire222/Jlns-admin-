package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.example.ui.components.JlsnAppLogo
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import com.example.data.AthleteProfile
import com.example.data.CoachAnnouncement
import com.example.data.KairoTextColorPreset
import com.example.data.Post
import com.example.data.Story
import com.example.data.TrackDiscipline
import com.example.data.UiState
import com.example.localization.LocalAppStrings
import com.example.localization.adminStringsFor
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.TrackMediaImage
import com.example.ui.components.VerifiedJlsnBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.HeartRed
import com.example.ui.theme.StadiumGold
import kotlinx.coroutines.delay

@Composable
fun FeedScreen(
    postsState: UiState<List<Post>>,
    storiesState: UiState<List<Story>>,
    likedIds: Set<String>,
    savedIds: Set<String>,
    currentUser: AthleteProfile,
    currentUserId: String,
    athletesMap: Map<String, AthleteProfile>,
    coachUids: Set<String>,
    isVerifiedCoach: Boolean,
    latestAnnouncement: CoachAnnouncement?,
    isBusy: Boolean,
    onToggleLike: (Post) -> Unit,
    onToggleSave: (Post) -> Unit,
    onOpenComments: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post, String) -> Unit = { _, _ -> },
    onOpenStory: (Story) -> Unit,
    onCreatePostClick: () -> Unit,
    onCreateStoryClick: () -> Unit,
    onSeedStarterHighlights: () -> Unit,
    onOpenClubEvents: () -> Unit,
    notes: List<com.example.data.StoryNote> = emptyList(),
    adminUids: Set<String> = emptySet(),
    vipActive: Boolean = false,
    onAddOrUpdateNote: (text: String, mood: String, song: com.example.data.ExternalSongRef?, closeFriends: Boolean, durationHours: Int) -> Unit = { _, _, _, _, _ -> },
    onReplyToNote: (com.example.data.StoryNote, String) -> Unit = { _, _ -> },
    onOpenAuthorProfile: ((String) -> Unit)? = null,
    postColorsMap: Map<String, String> = emptyMap(),
    currentUserTextColorKey: String = "DEFAULT",
    jlnsPlusActive: Boolean = false,
    publicTeamStories: List<com.example.data.TeamPublicStory> = emptyList(),
    publicTeamPosts: List<com.example.data.TeamPublicPost> = emptyList(),
    teamsMap: Map<String, com.example.data.TeamRecord> = emptyMap(),
    onOpenPublicTeamStory: (com.example.data.TeamPublicStory) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val px = remember(strings.language) { com.example.localization.profileExperienceStringsFor(strings.language) }
    val adminStrings = remember(strings.language) { adminStringsFor(strings.language) }
    var reportTargetPost by remember { mutableStateOf<Post?>(null) }
    val rawStories = (storiesState as? UiState.Success)?.data.orEmpty()
    val stories = remember(rawStories, currentUserId, isVerifiedCoach) {
        rawStories
            .filter { st ->
                !st.highlightsOnly &&
                    !com.example.data.ImageUtils.isLegacyTrackPresetMedia(st.mediaPreset, st.photoBase64) &&
                    (st.authorUid == currentUserId || isVerifiedCoach || st.audienceUids.isEmpty() || st.audienceUids.contains(currentUserId))
            }
            .sortedByDescending { it.priorityBoost }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "stories_tray") {
                StoriesTray(
                    currentUser = currentUser,
                    stories = stories,
                    athletesMap = athletesMap,
                    coachUids = coachUids,
                    onAddStory = onCreateStoryClick,
                    onOpenStory = onOpenStory
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                com.example.ui.components.StoryNotesBar(
                    currentUser = currentUser,
                    notes = notes,
                    athletesMap = athletesMap,
                    adminUids = adminUids,
                    vipActive = vipActive,
                    s = px,
                    onAddOrUpdateNote = onAddOrUpdateNote,
                    onReplyToNote = onReplyToNote,
                    onOpenAuthorProfile = { uid -> onOpenAuthorProfile?.invoke(uid) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (latestAnnouncement != null) {
                item(key = "coach_announcement_banner") {
                    val isUrgent = latestAnnouncement.priority == "URGENT"
                    Surface(
                        onClick = onOpenClubEvents,
                        color = if (isUrgent) HeartRed.copy(alpha = 0.12f) else StadiumGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .border(
                                1.dp,
                                if (isUrgent) HeartRed.copy(alpha = 0.45f) else StadiumGold.copy(alpha = 0.5f),
                                RoundedCornerShape(14.dp)
                            )
                            .testTag("feed_announcement_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = if (isUrgent) HeartRed else StadiumGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = latestAnnouncement.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = latestAnnouncement.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            CoachVerifiedBadge(label = strings.coachBadge)
                        }
                    }
                }
            }

            if (publicTeamStories.isNotEmpty()) {
                item(key = "public_team_stories_strip") {
                    PublicTeamStoriesStrip(
                        selectedLanguage = strings.language,
                        stories = publicTeamStories,
                        teamsMap = teamsMap,
                        onOpenStory = onOpenPublicTeamStory
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            if (publicTeamPosts.isNotEmpty()) {
                items(publicTeamPosts.take(5), key = { "feed_tpost_${it.id}" }) { tPost ->
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        TeamPublicPostCard(
                            post = tPost,
                            team = teamsMap[tPost.teamId],
                            selectedLanguage = strings.language
                        )
                    }
                }
            }

            when (postsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.genericError,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = postsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val posts = postsState.data.filter { post ->
                        (!post.hidden || isVerifiedCoach || post.authorUid == currentUserId) &&
                            !post.profileOnly &&
                            !com.example.data.ImageUtils.isLegacyTrackPresetMedia(post.mediaPreset, post.photoBase64)
                    }
                    if (posts.isEmpty()) {
                        item(key = "empty_feed") {
                            EmptyFeedCard(
                                isBusy = isBusy,
                                onCreateFirstPost = onCreatePostClick,
                                onSeedHighlights = onSeedStarterHighlights
                            )
                        }
                    } else {
                        items(posts, key = { it.id }) { post ->
                            val authorProfile = athletesMap[post.authorUid]
                            val authorAvatar = authorProfile?.avatarBase64
                            val authorHasBlueBadge = authorProfile?.let { it.blueBadge || it.isVerified || it.verifiedBadge } == true
                            val resolvedCaptionPreset = remember(post.id, post.authorUid, currentUserId, postColorsMap, currentUserTextColorKey, jlnsPlusActive) {
                                val savedKey = postColorsMap[post.id]
                                when {
                                    !savedKey.isNullOrBlank() -> KairoTextColorPreset.fromKey(savedKey)
                                    post.authorUid == currentUserId && jlnsPlusActive -> KairoTextColorPreset.fromKey(currentUserTextColorKey)
                                    else -> KairoTextColorPreset.DEFAULT
                                }
                            }
                            PostCard(
                                post = post,
                                authorAvatarBase64 = authorAvatar,
                                isAuthorCoach = coachUids.contains(post.authorUid),
                                authorHasBlueBadge = authorHasBlueBadge,
                                isLiked = likedIds.contains(post.id),
                                isSaved = savedIds.contains(post.id),
                                canDelete = post.authorUid == currentUserId || isVerifiedCoach,
                                isCoachDelete = post.authorUid != currentUserId && isVerifiedCoach,
                                onToggleLike = { onToggleLike(post) },
                                onToggleSave = { onToggleSave(post) },
                                onOpenComments = { onOpenComments(post) },
                                onDeletePost = { onDeletePost(post) },
                                onReportPost = if (post.authorUid != currentUserId) {
                                    { reportTargetPost = post }
                                } else null,
                                onAuthorClick = onOpenAuthorProfile?.let { cb -> { cb(post.authorUid) } },
                                captionColorPreset = resolvedCaptionPreset
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }

    reportTargetPost?.let { target ->
        val finalStrings = remember(strings.language) { com.example.localization.finalPackageStringsFor(strings.language) }
        com.example.ui.components.QuickReportDialog(
            strings = finalStrings,
            sendLabel = strings.send,
            cancelLabel = strings.cancel,
            onSubmit = { reason ->
                onReportPost(target, reason)
                reportTargetPost = null
            },
            onDismiss = { reportTargetPost = null }
        )
    }
}

@Composable
private fun StoriesTray(
    currentUser: AthleteProfile,
    stories: List<Story>,
    athletesMap: Map<String, AthleteProfile>,
    coachUids: Set<String>,
    onAddStory: () -> Unit,
    onOpenStory: (Story) -> Unit
) {
    val strings = LocalAppStrings.current
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "add_story_bubble") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable(onClick = onAddStory)
                    .testTag("add_story_button")
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    AthleteAvatar(
                        name = currentUser.displayName.ifBlank { "J" },
                        avatarPreset = currentUser.avatarPreset,
                        avatarBase64 = currentUser.avatarBase64,
                        size = 64.dp,
                        hasStoryRing = false
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = strings.yourStory,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.yourStory,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(stories, key = { it.id }) { story ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable { onOpenStory(story) }
                    .testTag("story_item_${story.id}")
            ) {
                Box(
                    modifier = if (story.priorityBoost) {
                        Modifier
                            .clip(CircleShape)
                            .border(2.dp, com.example.ui.theme.StadiumGoldBright, CircleShape)
                            .padding(2.dp)
                    } else Modifier
                ) {
                    AthleteAvatar(
                        name = story.authorName.ifBlank { "J" },
                        avatarPreset = story.authorAvatarPreset,
                        avatarBase64 = athletesMap[story.authorUid]?.avatarBase64,
                        size = 64.dp,
                        hasStoryRing = !story.priorityBoost
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = story.authorName.split(" ").firstOrNull() ?: story.authorName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PostCard(
    post: Post,
    authorAvatarBase64: String? = null,
    isAuthorCoach: Boolean = false,
    authorHasBlueBadge: Boolean = false,
    isLiked: Boolean,
    isSaved: Boolean,
    canDelete: Boolean,
    isCoachDelete: Boolean = false,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenComments: () -> Unit,
    onDeletePost: () -> Unit,
    onReportPost: (() -> Unit)? = null,
    onAuthorClick: (() -> Unit)? = null,
    captionColorPreset: KairoTextColorPreset = KairoTextColorPreset.DEFAULT,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adminStrings = remember(strings.language) { adminStringsFor(strings.language) }
    val context = LocalContext.current
    val discipline = remember(post.discipline) { TrackDiscipline.fromKey(post.discipline) }

    var menuExpanded by remember { mutableStateOf(false) }
    var showBurstHeart by remember { mutableStateOf(false) }

    val heartScale by animateFloatAsState(
        targetValue = if (showBurstHeart) 1.15f else 0.4f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "burst_scale"
    )
    val heartAlpha by animateFloatAsState(
        targetValue = if (showBurstHeart) 0.95f else 0f,
        label = "burst_alpha"
    )

    val likeBtnScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "like_btn_scale"
    )

    LaunchedEffect(showBurstHeart) {
        if (showBurstHeart) {
            delay(650L)
            showBurstHeart = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (onAuthorClick != null) {
                            Modifier.clickable(onClick = onAuthorClick)
                        } else Modifier
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
            AthleteAvatar(
                name = post.authorName.ifBlank { "J" },
                avatarPreset = post.authorAvatarPreset,
                avatarBase64 = authorAvatarBase64,
                size = 38.dp,
                hasStoryRing = isAuthorCoach
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = post.authorName.ifBlank { "Kairo Member" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isAuthorCoach) {
                        CoachVerifiedBadge(label = strings.coachBadge)
                    } else if (authorHasBlueBadge) {
                        VerifiedJlsnBadge()
                    }
                }
                val subtitle = listOfNotNull(
                    strings.disciplineLabel(discipline),
                    post.location.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("post_menu_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (canDelete) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isCoachDelete) strings.coachDeleteLabel else strings.deletePost,
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeletePost()
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text(if (isSaved) strings.removedFromBookmarks else strings.savedToBookmarks) },
                            leadingIcon = {
                                Icon(
                                    if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleSave()
                            }
                        )
                    }
                    if (onReportPost != null) {
                        DropdownMenuItem(
                            text = { Text(adminStrings.reportPostAction, color = StadiumGold) },
                            leadingIcon = {
                                Icon(Icons.Filled.Flag, contentDescription = null, tint = StadiumGold)
                            },
                            onClick = {
                                menuExpanded = false
                                onReportPost()
                            }
                        )
                    }
                }
            }
        }

        if (post.hidden) {
            Surface(
                color = HeartRed.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = adminStrings.hiddenPostBanner,
                    style = MaterialTheme.typography.labelSmall,
                    color = HeartRed,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // User photo media only (text-only posts skip the image box cleanly)
        if (!post.photoBase64.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .pointerInput(post.id, isLiked) {
                        detectTapGestures(
                            onDoubleTap = {
                                showBurstHeart = true
                                if (!isLiked) onToggleLike()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                TrackMediaImage(
                    mediaPreset = post.mediaPreset,
                    photoBase64 = post.photoBase64,
                    contentDescription = post.caption.ifBlank { strings.teamBadge },
                    modifier = Modifier.fillMaxSize()
                )

            // Bottom subtle vignette for badge readability
            if (!post.statLabel.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                Surface(
                    color = Color(0xFF0E131D).copy(alpha = 0.82f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = StadiumGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = post.statLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (heartAlpha > 0.01f) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(92.dp)
                        .scale(heartScale)
                        .alpha(heartAlpha)
                )
            }
            }
        } else if (!post.statLabel.isNullOrBlank()) {
            Surface(
                color = StadiumGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = StadiumGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = post.statLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Action row (Like, Comment, Share, Save)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier.testTag("like_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = strings.likesCount(post.likesCount.toInt()),
                    tint = if (isLiked) HeartRed else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(25.dp)
                        .scale(likeBtnScale)
                )
            }

            IconButton(
                onClick = onOpenComments,
                modifier = Modifier.testTag("comment_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = strings.commentsTitle,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(23.dp)
                )
            }

            IconButton(
                onClick = {
                    val shareText = buildString {
                        append("Kairo — ${post.authorName}")
                        if (!post.statLabel.isNullOrBlank()) append(" (${post.statLabel})")
                        if (post.caption.isNotBlank()) append("\n${post.caption}")
                    }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_SUBJECT, strings.sharePostSubject)
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, strings.sharePostSubject))
                },
                modifier = Modifier.testTag("share_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = strings.sharePostSubject,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.testTag("save_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = strings.savedToBookmarks,
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Likes, caption, comments link & time
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = strings.likesCount(post.likesCount.toInt()),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (post.caption.isNotBlank()) {
                val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val captionBrush = captionColorPreset.brush(isDarkSurface)
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            append(post.authorHandle.ifBlank { post.authorName })
                            append("  ")
                        }
                        if (captionBrush != null) {
                            withStyle(SpanStyle(brush = captionBrush)) {
                                append(post.caption)
                            }
                        } else {
                            append(post.caption)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = strings.viewAllComments(post.commentsCount.toInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clickable(onClick = onOpenComments)
                    .padding(vertical = 2.dp)
            )

            Text(
                text = formatRelativeTime(post.createdAt, strings),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyFeedCard(
    isBusy: Boolean,
    onCreateFirstPost: () -> Unit,
    onSeedHighlights: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            JlsnAppLogo(
                size = 64.dp,
                cornerRadius = 18.dp,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                borderWidth = 1.dp,
                elevation = 8.dp,
                contentDescription = strings.appTitle
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = strings.emptyFeedTitle,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.emptyFeedBody,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onCreateFirstPost,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_create_first_post")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.createFirstPost)
            }
        }
    }
}
