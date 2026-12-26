package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.example.data.ImageUtils
import com.example.data.TrackDiscipline
import com.example.localization.LocalAppStrings
import com.example.ui.components.TrackMediaImage
import kotlinx.coroutines.launch

@Composable
fun CreatePostScreen(
    startInStoryMode: Boolean,
    isBusy: Boolean,
    onPublishPost: (
        caption: String,
        discipline: TrackDiscipline,
        location: String,
        statLabel: String,
        mediaPreset: String,
        photoBase64: String?
    ) -> Unit,
    onPublishStory: (
        caption: String,
        discipline: TrackDiscipline,
        mediaPreset: String,
        photoBase64: String?
    ) -> Unit,
    onValidationError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isStoryMode by remember(startInStoryMode) { mutableStateOf(startInStoryMode) }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var statLabel by remember { mutableStateOf("") }
    var selectedDiscipline by remember { mutableStateOf(TrackDiscipline.SPRINT) }
    var selectedPreset by remember { mutableStateOf(ImageUtils.PRESET_SPRINT) }
    var pickedBase64 by remember { mutableStateOf<String?>(null) }
    var isCompressing by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isCompressing = true
            scope.launch {
                val compressed = ImageUtils.compressUriToBase64(context, uri)
                isCompressing = false
                if (compressed != null) {
                    pickedBase64 = compressed
                    selectedPreset = ImageUtils.PRESET_CUSTOM
                } else {
                    onValidationError(strings.photoTooLargeError)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = strings.createTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !isStoryMode,
                    onClick = { isStoryMode = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("mode_post_tab")
                ) {
                    Text(strings.modePost)
                }
                SegmentedButton(
                    selected = isStoryMode,
                    onClick = { isStoryMode = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("mode_story_tab")
                ) {
                    Text(strings.modeStory)
                }
            }

            // Preview image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isStoryMode) 9f / 11f else 4f / 3f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                TrackMediaImage(
                    mediaPreset = if (selectedPreset == ImageUtils.PRESET_CUSTOM) ImageUtils.PRESET_SPRINT else selectedPreset,
                    photoBase64 = pickedBase64,
                    contentDescription = strings.createTitle,
                    modifier = Modifier.fillMaxSize()
                )
                if (isCompressing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
                if (!isStoryMode && statLabel.isNotBlank()) {
                    Surface(
                        color = Color(0xFF0E131D).copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = Color(0xFFF5C451), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(statLabel.trim(), color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pick_photo_button")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.pickFromGallery)
            }

            Text(
                text = strings.orChooseTrackShot,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(ImageUtils.trackPresets) { preset ->
                    val label = when (preset) {
                        ImageUtils.PRESET_HURDLES -> strings.presetHurdles
                        ImageUtils.PRESET_RELAY -> strings.presetRelay
                        ImageUtils.PRESET_STADIUM -> strings.presetStadium
                        else -> strings.presetSprint
                    }
                    val selected = selectedPreset == preset && pickedBase64 == null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(84.dp)
                            .clickable {
                                pickedBase64 = null
                                selectedPreset = preset
                            }
                            .testTag("preset_$preset")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            TrackMediaImage(
                                mediaPreset = preset,
                                photoBase64 = null,
                                contentDescription = label,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            Text(
                text = strings.disciplineLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TrackDiscipline.entries) { discipline ->
                    FilterChip(
                        selected = selectedDiscipline == discipline,
                        onClick = { selectedDiscipline = discipline },
                        label = { Text(strings.disciplineLabel(discipline)) }
                    )
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= if (isStoryMode) 180 else 600) caption = it },
                label = { Text(strings.captionLabel) },
                placeholder = { Text(strings.captionPlaceholder) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_caption_input")
            )

            if (!isStoryMode) {
                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 80) location = it },
                    label = { Text(strings.locationLabel) },
                    placeholder = { Text(strings.locationPlaceholder) },
                    leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_location_input")
                )

                OutlinedTextField(
                    value = statLabel,
                    onValueChange = { if (it.length <= 40) statLabel = it },
                    label = { Text(strings.statBadgeLabel) },
                    placeholder = { Text(strings.statBadgePlaceholder) },
                    leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_stat_input")
                )
            }

            Button(
                onClick = {
                    val presetToSave = if (pickedBase64 != null) ImageUtils.PRESET_CUSTOM else selectedPreset
                    if (caption.trim().isBlank() && pickedBase64 == null) {
                        onValidationError(strings.captionRequired)
                        return@Button
                    }
                    if (isStoryMode) {
                        onPublishStory(
                            caption,
                            selectedDiscipline,
                            presetToSave,
                            pickedBase64
                        )
                    } else {
                        onPublishPost(
                            caption,
                            selectedDiscipline,
                            location,
                            statLabel,
                            presetToSave,
                            pickedBase64
                        )
                    }
                    caption = ""
                    location = ""
                    statLabel = ""
                    pickedBase64 = null
                    selectedPreset = ImageUtils.PRESET_SPRINT
                },
                enabled = !isBusy && !isCompressing,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(strings.publishing)
                } else {
                    Text(
                        text = strings.publish,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
