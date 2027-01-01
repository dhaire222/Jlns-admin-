package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AthleteGender
import com.example.data.AthleteProfile
import com.example.data.ExternalSongProvider
import com.example.data.ExternalSongRef
import com.example.data.StoryNote
import com.example.data.VoiceNotePolicy
import com.example.data.isJlnsAdminTarget
import com.example.data.isSafeExternalSongUrl
import com.example.localization.ProfileExperienceStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

// -------------------- 1. Lightweight 3D / Lite Avatar Stage --------------------

/**
 * Interactive profile-header-only 3D-style avatar stage (NEVER loaded inside Feed or Reels).
 * Supports touch drag rotation, short tap bounce pose, and instant «3D / خفيف» switch
 * falling back smoothly to the static [AthleteAvatar] when offline or Lite is selected.
 */
@Composable
fun Avatar3dStage(
    profile: AthleteProfile,
    use3dMode: Boolean,
    isOnline: Boolean,
    hasVipFrame: Boolean,
    s: ProfileExperienceStrings,
    onToggle3dMode: (Boolean) -> Unit,
    onAvatarTap: () -> Unit = {}
) {
    var yawDeg by remember(profile.userId) { mutableFloatStateOf(0f) }
    var bounceTrigger by remember { mutableStateOf(false) }
    val scaleAnim by animateFloatAsState(
        targetValue = if (bounceTrigger) 1.07f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "avatar_tap_bounce"
    )
    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger) {
            delay(280L)
            bounceTrigger = false
        }
    }

    val effective3d = use3dMode && isOnline
    val gender = remember(profile.gender) { AthleteGender.fromKey(profile.gender) }
    val accentColor = when {
        hasVipFrame -> StadiumGoldBright
        gender == AthleteGender.FEMALE -> Color(0xFFFF8F5A)
        else -> StadiumGold
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(124.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (effective3d) 0.24f else 0.12f),
                            Color(0xFF10141D)
                        )
                    )
                )
                .border(
                    width = if (hasVipFrame) 2.dp else 1.dp,
                    color = accentColor.copy(alpha = if (hasVipFrame) 0.85f else 0.45f),
                    shape = RoundedCornerShape(28.dp)
                )
                .pointerInput(effective3d) {
                    if (effective3d) {
                        detectDragGestures { _, dragAmount ->
                            yawDeg = (yawDeg + dragAmount.x * 0.45f).coerceIn(-38f, 38f)
                        }
                    }
                }
                .clickable {
                    bounceTrigger = true
                    onAvatarTap()
                }
                .testTag("profile_avatar_3d_stage")
        ) {
            if (effective3d) {
                // Lightweight orbital ring projection around avatar simulating 3D .glb doll stage
                Canvas(modifier = Modifier.size(112.dp)) {
                    val rad = Math.toRadians(yawDeg.toDouble())
                    val rx = (size.width * 0.44f)
                    val ry = (size.height * 0.18f)
                    val cx = size.width / 2f
                    val cy = size.height / 2f + 16f
                    drawOval(
                        color = accentColor.copy(alpha = 0.45f),
                        topLeft = Offset(cx - rx, cy - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                    )
                    val dotX = cx + (rx * cos(rad)).toFloat()
                    val dotY = cy + (ry * sin(rad)).toFloat()
                    drawCircle(
                        color = StadiumGoldBright,
                        radius = 5f,
                        center = Offset(dotX, dotY)
                    )
                }
            }

            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = scaleAnim
                    scaleY = scaleAnim
                    if (effective3d) {
                        rotationY = yawDeg
                        cameraDistance = 12f * density
                    }
                }
            ) {
                AthleteAvatar(
                    name = profile.displayName.ifBlank { "J" },
                    avatarPreset = profile.avatarPreset,
                    avatarBase64 = profile.avatarBase64,
                    size = 84.dp,
                    hasStoryRing = hasVipFrame
                )
            }

            if (effective3d) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Filled.ViewInAr,
                            contentDescription = null,
                            tint = StadiumGoldBright,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "3D",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Sticky 3D / Lite switcher
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = use3dMode,
                onClick = { onToggle3dMode(true) },
                label = { Text(s.avatar3dToggle) },
                modifier = Modifier.testTag("avatar_mode_3d_chip")
            )
            FilterChip(
                selected = !use3dMode,
                onClick = { onToggle3dMode(false) },
                label = { Text(s.avatarLiteToggle) },
                modifier = Modifier.testTag("avatar_mode_lite_chip")
            )
        }
        Text(
            text = if (effective3d) s.avatar3dTapHint else s.avatar3dFallbackHint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

// -------------------- 2. Story-Style Notes Bar + Composer + Quick Reply --------------------

@Composable
fun StoryNotesBar(
    currentUser: AthleteProfile,
    notes: List<StoryNote>,
    athletesMap: Map<String, AthleteProfile>,
    adminUids: Set<String>,
    vipActive: Boolean,
    s: ProfileExperienceStrings,
    onAddOrUpdateNote: (text: String, mood: String, song: ExternalSongRef?, closeFriends: Boolean, durationHours: Int) -> Unit,
    onReplyToNote: (note: StoryNote, replyText: String) -> Unit,
    onOpenAuthorProfile: (String) -> Unit
) {
    val nowMs = System.currentTimeMillis()
    val activeNotes = remember(notes, nowMs) {
        notes.filter { !it.isExpired(nowMs) }.sortedByDescending { it.createdAtMs }
    }
    var showComposer by remember { mutableStateOf(false) }
    var selectedNote by remember { mutableStateOf<StoryNote?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 6.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "add_note_chip") {
                Surface(
                    onClick = { showComposer = true },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .testTag("add_story_note_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = s.addNoteBtn, tint = StadiumGoldBright, modifier = Modifier.size(16.dp))
                        Text(s.addNoteBtn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            items(activeNotes, key = { it.id }) { note ->
                val isClose = note.closeFriendsOnly
                Surface(
                    onClick = { selectedNote = note },
                    color = if (isClose) LaneTeal.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (isClose) LaneTeal.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(14.dp)
                        )
                        .testTag("story_note_${note.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (note.moodEmoji.isNotBlank()) {
                            Text(note.moodEmoji, style = MaterialTheme.typography.bodyMedium)
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = note.authorName.split(" ").firstOrNull() ?: "JLSN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                if (isClose) {
                                    Text(
                                        text = s.closeFriendsTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LaneTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (note.song != null) {
                                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = StadiumGoldBright, modifier = Modifier.size(12.dp))
                                }
                            }
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        var text by remember { mutableStateOf("") }
        var mood by remember { mutableStateOf("🔥") }
        var closeFriends by remember { mutableStateOf(false) }
        var durationHours by remember { mutableIntStateOf(24) }
        var attachedSong by remember { mutableStateOf<ExternalSongRef?>(null) }
        var showSongDialog by remember { mutableStateOf(false) }
        val moods = listOf("🔥", "🏃", "💪", "⚡", "🎯", "😴")

        AlertDialog(
            onDismissRequest = { showComposer = false },
            title = { Text(s.addNoteBtn, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { if (it.length <= 60) text = it },
                        label = { Text(s.notePlaceholder) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("story_note_input")
                    )
                    Text(s.noteMoodLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(moods) { m ->
                            FilterChip(
                                selected = mood == m,
                                onClick = { mood = m },
                                label = { Text(m) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(s.noteCloseFriendsLabel, style = MaterialTheme.typography.bodySmall)
                        Switch(checked = closeFriends, onCheckedChange = { closeFriends = it })
                    }
                    if (vipActive) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(s.noteDurationLabel, style = MaterialTheme.typography.labelSmall)
                            listOf(24, 48).forEach { hrs ->
                                FilterChip(
                                    selected = durationHours == hrs,
                                    onClick = { durationHours = hrs },
                                    label = { Text("${hrs}h") }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showSongDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(attachedSong?.trackTitle ?: s.attachSongBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = text.trim().isNotBlank(),
                    onClick = {
                        onAddOrUpdateNote(text.trim(), mood, attachedSong, closeFriends, durationHours)
                        showComposer = false
                    },
                    modifier = Modifier.testTag("story_note_submit_btn")
                ) {
                    Text(s.voiceSendBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showComposer = false }) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        )

        if (showSongDialog) {
            ExternalSongAttachmentDialog(
                s = s,
                onAttach = {
                    attachedSong = it
                    showSongDialog = false
                },
                onDismiss = { showSongDialog = false }
            )
        }
    }

    selectedNote?.let { note ->
        val authorProfile = athletesMap[note.authorUid]
        val isTargetAdmin = isJlnsAdminTarget(authorProfile, note.authorUid, adminUids)
        val isOwnNote = note.authorUid == currentUser.userId.ifBlank { currentUser.id }
        var replyText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { selectedNote = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable {
                        selectedNote = null
                        if (note.authorUid.isNotBlank()) onOpenAuthorProfile(note.authorUid)
                    }
                ) {
                    Text(note.moodEmoji, style = MaterialTheme.typography.titleLarge)
                    Column {
                        Text(note.authorName.ifBlank { "JLSN" }, fontWeight = FontWeight.Bold)
                        Text("@${note.authorHandle.ifBlank { "member" }} • ${note.durationHours}h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(note.text, style = MaterialTheme.typography.bodyLarge)
                    note.song?.let { ExternalSongChip(song = it, s = s) }
                    if (isTargetAdmin && !isOwnNote) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                            Text(s.adminProtectedNoDm, style = MaterialTheme.typography.labelSmall, color = StadiumGold)
                        }
                    } else if (!isOwnNote) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { if (it.length <= 200) replyText = it },
                            placeholder = { Text(s.noteReplyPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("note_reply_input")
                        )
                    }
                }
            },
            confirmButton = {
                if (!isOwnNote && !isTargetAdmin) {
                    Button(
                        enabled = replyText.trim().isNotBlank(),
                        onClick = {
                            onReplyToNote(note, replyText.trim())
                            selectedNote = null
                        }
                    ) {
                        Text(s.voiceSendBtn)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedNote = null }) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        )
    }
}

// -------------------- 3. External Song Attachment (Spotify / YouTube Music) --------------------

@Composable
fun ExternalSongChip(
    song: ExternalSongRef,
    s: ProfileExperienceStrings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val provider = ExternalSongProvider.fromKey(song.provider)
    val badgeColor = if (provider == ExternalSongProvider.SPOTIFY) Color(0xFF1DB954) else Color(0xFFFF4E45)
    Surface(
        onClick = {
            if (isSafeExternalSongUrl(song.externalUrl)) {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(song.externalUrl.trim()))
                    context.startActivity(intent)
                }
            }
        },
        color = badgeColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.MusicNote, contentDescription = provider.label, tint = badgeColor, modifier = Modifier.size(16.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(song.trackTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${song.artistName} • ${provider.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = s.songOpenExternalBtn, tint = badgeColor, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
fun ExternalSongAttachmentDialog(
    s: ProfileExperienceStrings,
    onAttach: (ExternalSongRef) -> Unit,
    onDismiss: () -> Unit
) {
    var provider by remember { mutableStateOf(ExternalSongProvider.SPOTIFY) }
    var track by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var startSec by remember { mutableStateOf("0") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.externalSongTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExternalSongProvider.entries.forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = { provider = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = track,
                    onValueChange = { if (it.length <= 60) track = it },
                    label = { Text(s.songTrackLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { if (it.length <= 50) artist = it },
                    label = { Text(s.songArtistLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        showError = false
                    },
                    label = { Text(s.songUrlLabel) },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) ({ Text(s.songUrlInvalidHint) }) else null,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startSec,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) startSec = it },
                    label = { Text(s.songStartSecLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ref = ExternalSongRef(
                        provider = provider.key,
                        trackTitle = track.trim(),
                        artistName = artist.trim(),
                        externalUrl = url.trim(),
                        startSec = startSec.toIntOrNull()?.coerceIn(0, 600) ?: 0
                    )
                    if (ref.isValid()) onAttach(ref) else showError = true
                }
            ) {
                Text(s.attachSongBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    )
}

// -------------------- 4. 60-Second Voice Note Recorder & Bubble --------------------

/**
 * Lightweight 60-second voice recorder UI enforcing [VoiceNotePolicy.MAX_VOICE_DURATION_SEC].
 * Auto-stops at `01:00` with a localized notice and Send / Redo controls.
 */
@Composable
fun VoiceNoteRecorderBar(
    s: ProfileExperienceStrings,
    onSendVoice: (durationSec: Int) -> Unit,
    onSendVoiceClip: ((RecordedVoiceClip) -> Unit)? = null,
    micMutedMsg: String = "",
    minDurationMsg: String = "",
    recordErrorMsg: String = "",
    onPermissionDenied: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val recorder = remember { RealVoiceNoteRecorder() }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var hitMaxLimit by remember { mutableStateOf(false) }
    var pendingClip by remember { mutableStateOf<RecordedVoiceClip?>(null) }

    fun discardPendingClip() {
        pendingClip?.let { runCatching { it.file.delete() } }
        pendingClip = null
    }

    fun finishRecording() {
        if (!isRecording) return
        isRecording = false
        recorder.stopAndFinalize()
            .onSuccess { clip ->
                discardPendingClip()
                pendingClip = clip
                elapsedSec = clip.durationSec
            }
            .onFailure {
                elapsedSec = 0
                hitMaxLimit = false
                if (minDurationMsg.isNotBlank()) onPermissionDenied(minDurationMsg)
            }
    }

    fun beginRecording() {
        discardPendingClip()
        elapsedSec = 0
        hitMaxLimit = false
        if (recorder.isMicMuted(context)) {
            if (micMutedMsg.isNotBlank()) onPermissionDenied(micMutedMsg)
        }
        recorder.start(context)
            .onSuccess {
                isRecording = true
            }
            .onFailure {
                isRecording = false
                if (recordErrorMsg.isNotBlank()) onPermissionDenied(recordErrorMsg)
            }
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            discardPendingClip()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginRecording()
        } else {
            onPermissionDenied(s.voicePermissionNeededMsg)
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording && elapsedSec < VoiceNotePolicy.MAX_VOICE_DURATION_SEC) {
            delay(1000L)
            elapsedSec++
            if (elapsedSec >= VoiceNotePolicy.MAX_VOICE_DURATION_SEC) {
                hitMaxLimit = true
                finishRecording()
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (hitMaxLimit) StadiumGoldBright else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .testTag("voice_recorder_bar")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = if (isRecording) HeartRed else StadiumGoldBright,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "${VoiceNotePolicy.formatTimer(elapsedSec)} / 01:00",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (hitMaxLimit) StadiumGoldBright else MaterialTheme.colorScheme.onSurface
                )
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(12) { idx ->
                        val active = idx <= (elapsedSec % 12)
                        val barH = if (isRecording && active) (10 + (idx % 4) * 4).dp else (6 + (idx % 3) * 3).dp
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(barH)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (isRecording && active) StadiumGoldBright else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        )
                    }
                }
                IconButton(
                    onClick = {
                        recorder.stopAndDiscard()
                        discardPendingClip()
                        onCancel()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            if (hitMaxLimit) {
                Text(
                    text = s.voiceLimitReachedMsg,
                    style = MaterialTheme.typography.labelSmall,
                    color = StadiumGoldBright,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isRecording && pendingClip == null) {
                    Button(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                beginRecording()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("voice_start_btn")
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.voiceRecordBtn)
                    }
                } else if (isRecording) {
                    Button(
                        onClick = { finishRecording() },
                        modifier = Modifier.height(48.dp).testTag("voice_stop_btn")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.voiceStopBtn)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                beginRecording()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("voice_redo_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.voiceRedoBtn)
                    }
                    Button(
                        onClick = {
                            val clip = pendingClip
                            if (clip != null && clip.file.exists() && clip.file.length() > 0L && clip.durationSec >= 1) {
                                pendingClip = null
                                if (onSendVoiceClip != null) {
                                    onSendVoiceClip(clip)
                                } else {
                                    runCatching { clip.file.delete() }
                                    onSendVoice(VoiceNotePolicy.validateDurationSec(clip.durationSec))
                                }
                            } else if (minDurationMsg.isNotBlank()) {
                                onPermissionDenied(minDurationMsg)
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("voice_send_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.voiceSendBtn)
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceNoteBubble(
    durationSec: Int,
    caption: String,
    isMine: Boolean,
    s: ProfileExperienceStrings
) {
    var playing by remember { mutableStateOf(false) }
    var progressSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(playing) {
        while (playing && progressSec < durationSec) {
            delay(1000L)
            progressSec++
            if (progressSec >= durationSec) {
                playing = false
                progressSec = 0
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = { playing = !playing },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = s.voicePlayingLabel,
                    tint = if (isMine) MaterialTheme.colorScheme.onPrimary else StadiumGoldBright
                )
            }
            Column {
                Text(
                    text = "${s.voiceNoteBadge} • ${VoiceNotePolicy.formatTimer(if (playing) progressSec else durationSec)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (caption.isNotBlank()) caption else "≤ 01:00",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
