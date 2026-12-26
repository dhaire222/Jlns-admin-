package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.Story
import com.example.data.TrackDiscipline
import com.example.localization.LocalAppStrings
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.TrackMediaImage
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.HeartRed

@Composable
fun StoryViewerOverlay(
    stories: List<Story>,
    initialIndex: Int,
    athletesMap: Map<String, AthleteProfile>,
    isVerifiedCoach: Boolean,
    currentUserId: String,
    onIndexChange: (Int) -> Unit,
    onLikeStory: (String) -> Unit,
    onDeleteStory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val strings = LocalAppStrings.current
    if (stories.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val safeIndex = initialIndex.coerceIn(0, stories.lastIndex)
    val currentStory = stories[safeIndex]
    val progress = remember(currentStory.id) { Animatable(0f) }

    LaunchedEffect(currentStory.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 5500, easing = LinearEasing)
        )
        if (safeIndex < stories.lastIndex) {
            onIndexChange(safeIndex + 1)
        } else {
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(safeIndex, stories.size) {
                detectTapGestures { offset ->
                    if (offset.x < size.width / 3f) {
                        if (safeIndex > 0) onIndexChange(safeIndex - 1)
                    } else {
                        if (safeIndex < stories.lastIndex) onIndexChange(safeIndex + 1) else onDismiss()
                    }
                }
            }
    ) {
        TrackMediaImage(
            mediaPreset = currentStory.mediaPreset,
            photoBase64 = currentStory.photoBase64,
            contentDescription = currentStory.caption,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.65f),
                        0.25f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.80f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val barValue = when {
                            idx < safeIndex -> 1f
                            idx == safeIndex -> progress.value
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { barValue },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AthleteAvatar(
                        name = currentStory.authorName.ifBlank { "J" },
                        avatarPreset = currentStory.authorAvatarPreset,
                        avatarBase64 = athletesMap[currentStory.authorUid]?.avatarBase64,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentStory.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatRelativeTime(currentStory.createdAt, strings),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    if (currentStory.authorUid == currentUserId || isVerifiedCoach) {
                        IconButton(
                            onClick = { onDeleteStory(currentStory.id) },
                            modifier = Modifier.testTag("delete_story_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = strings.delete,
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_story_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close,
                            tint = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = strings.disciplineLabel(TrackDiscipline.fromKey(currentStory.discipline)),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (currentStory.caption.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = currentStory.caption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { onLikeStory(currentStory.id) },
                        modifier = Modifier.testTag("like_story_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = strings.likesCount(currentStory.likesCount.toInt()),
                            tint = HeartRed,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = currentStory.likesCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}
