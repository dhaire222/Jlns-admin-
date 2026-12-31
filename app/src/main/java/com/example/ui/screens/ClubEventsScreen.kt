package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.OutlinedButton
import com.example.data.AthleteProfile
import com.example.data.ClubEvent
import com.example.data.CoachAnnouncement
import com.example.data.JoinRequest
import com.example.data.Post
import com.example.data.AttendanceStatus
import com.example.data.DailyAttendance
import com.example.data.EmergencyCategory
import com.example.data.EmergencyContact
import com.example.data.EquipmentItem
import com.example.data.EquipmentStatus
import com.example.data.TeamChatMessage
import com.example.data.TeamNote
import com.example.data.TeamScheduleEntry
import com.example.data.TrackDiscipline
import com.example.data.TrainingPlan
import com.example.data.UiState
import com.example.localization.LocalAppStrings
import com.example.localization.adminStringsFor
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold

@Composable
fun ClubEventsScreen(
    eventsState: UiState<List<ClubEvent>>,
    announcementsState: UiState<List<CoachAnnouncement>>,
    trainingPlansState: UiState<List<TrainingPlan>>,
    teamChatState: UiState<List<TeamChatMessage>>,
    postsState: UiState<List<Post>>,
    athletesMap: Map<String, AthleteProfile>,
    coachUids: Set<String>,
    adminUids: Set<String> = emptySet(),
    myJoinRequest: JoinRequest?,
    pendingRequestsCount: Int,
    defaultSpecialty: TrackDiscipline,
    currentUserId: String,
    isVerifiedCoach: Boolean,
    canOpenAdminConsole: Boolean = false,
    readAnnouncementIds: Set<String> = emptySet(),
    extraAnnouncements: List<CoachAnnouncement> = emptyList(),
    isBusy: Boolean,
    onCreateEvent: (String, TrackDiscipline, String, String, String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onToggleAnnouncementPin: (String, Boolean) -> Unit,
    onMarkAnnouncementRead: (String) -> Unit = {},
    onDeleteTrainingPlan: (String) -> Unit,
    onSendTeamChat: (String) -> Unit,
    onSendTeamChatWithReply: ((String, com.example.data.MessageReplyRef?) -> Unit)? = null,
    onDeleteTeamChat: (String) -> Unit,
    deletedMsgIds: Set<String> = emptySet(),
    teamChatPinnedMessage: com.example.data.PinnedMessageRef? = null,
    teamChatMuted: Boolean = false,
    onPinTeamChatMessage: (com.example.data.PinnedMessageRef) -> Unit = {},
    onUnpinTeamChatMessage: () -> Unit = {},
    onMuteTeamChat: (com.example.data.MuteDurationOption) -> Unit = {},
    onUnmuteTeamChat: () -> Unit = {},
    onSubmitJoinRequest: (TrackDiscipline, String) -> Unit,
    onWithdrawJoinRequest: (String) -> Unit,
    onOpenCoachPanel: () -> Unit,
    onOpenAdminConsole: () -> Unit = {},
    equipment: List<EquipmentItem> = emptyList(),
    schedules: List<TeamScheduleEntry> = emptyList(),
    attendance: DailyAttendance? = null,
    selectedAttendanceDate: String = "",
    teamNotes: List<TeamNote> = emptyList(),
    emergencyContacts: List<EmergencyContact> = emptyList(),
    onSelectAttendanceDate: (String) -> Unit = {},
    onSaveEquipment: (String?, String, Long, EquipmentStatus, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteEquipment: (String) -> Unit = {},
    onAddSchedule: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteSchedule: (String) -> Unit = {},
    onMarkAttendance: (String, AttendanceStatus) -> Unit = { _, _ -> },
    onAddTeamNote: (String) -> Unit = {},
    onToggleTeamNoteDone: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteTeamNote: (String) -> Unit = {},
    onAddEmergencyContact: (String, String, String, EmergencyCategory) -> Unit = { _, _, _, _ -> },
    onDeleteEmergencyContact: (String) -> Unit = {},
    onShowOpsToast: (String) -> Unit = {},
    onOpenVoiceRoom: () -> Unit = {},
    onStartTeamCall: ((com.example.data.CallMode) -> Unit)? = null,
    marketNewsStrings: com.example.localization.MarketNewsStrings? = null,
    isJlnsAdmin: Boolean = false,
    teamNewsItems: List<com.example.data.TeamNewsItem> = emptyList(),
    teamResultItems: List<com.example.data.TeamResultItem> = emptyList(),
    onSubmitTeamNews: (String, String, String, Boolean, String, String, String?, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAdminUpdateTeamNews: (com.example.data.TeamNewsItem, String?, Boolean?, String) -> Unit = { _, _, _, _ -> },
    onAdminEditTeamNews: (com.example.data.TeamNewsItem, String, String, String, Boolean, String, String, String?, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSubmitTeamResult: (String, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAdminUpdateTeamResult: (com.example.data.TeamResultItem, String, String) -> Unit = { _, _, _ -> },
    onAdminEditTeamResult: (com.example.data.TeamResultItem, String, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adminStrings = remember(strings.language) { adminStringsFor(strings.language) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val announcements = remember(announcementsState, extraAnnouncements) {
        val live = (announcementsState as? UiState.Success)?.data.orEmpty()
        (extraAnnouncements + live).distinctBy { it.id }
            .sortedByDescending { it.pinned }
    }
    val trainingPlans = (trainingPlansState as? UiState.Success)?.data.orEmpty()
    val teamChatMessages = (teamChatState as? UiState.Success)?.data.orEmpty()
    val recentPosts = (postsState as? UiState.Success)?.data.orEmpty()
        .sortedByDescending { it.likesCount + it.commentsCount }
        .take(4)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "events_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.eventsTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.eventsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_event_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addEvent)
                    }
                }
            }

            item(key = "dhaiv_voice_room_entry") {
                val updStrings = remember(strings.language) { com.example.localization.updatePackageStringsFor(strings.language) }
                val cs = remember(strings.language) { com.example.localization.callStringsFor(strings.language) }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(updStrings.voiceRoomTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = StadiumGold)
                                Text(updStrings.voiceRoomSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onOpenVoiceRoom,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("open_dhaiv_voice_room_btn")
                            ) {
                                Text(updStrings.voiceRoomEnterBtn, maxLines = 1)
                            }
                        }
                        if (onStartTeamCall != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onStartTeamCall(com.example.data.CallMode.AUDIO) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("team_audio_call_btn")
                                ) {
                                    Text(cs.teamAudioCallBtn, maxLines = 1)
                                }
                                Button(
                                    onClick = { onStartTeamCall(com.example.data.CallMode.VIDEO) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("team_video_call_btn")
                                ) {
                                    Text(cs.teamVideoCallBtn, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (isVerifiedCoach || canOpenAdminConsole) {
                item(key = "club_coach_shortcut") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isVerifiedCoach) {
                            OutlinedButton(
                                onClick = onOpenCoachPanel,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("club_open_coach_panel")
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (pendingRequestsCount > 0) "${strings.coachPanelTitle} ($pendingRequestsCount)"
                                    else strings.coachPanelTitle,
                                    maxLines = 1
                                )
                            }
                        }
                        if (canOpenAdminConsole) {
                            Button(
                                onClick = onOpenAdminConsole,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("club_open_admin_console")
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(adminStrings.adminConsoleTitle, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (marketNewsStrings != null) {
                item(key = "team_news_results_embedded") {
                    com.example.ui.components.TeamNewsResultsSection(
                        s = marketNewsStrings,
                        isJlnsAdmin = isJlnsAdmin,
                        newsItems = teamNewsItems,
                        resultItems = teamResultItems,
                        onSubmitNews = onSubmitTeamNews,
                        onAdminUpdateNews = onAdminUpdateTeamNews,
                        onAdminEditNews = onAdminEditTeamNews,
                        onSubmitResult = onSubmitTeamResult,
                        onAdminUpdateResult = onAdminUpdateTeamResult,
                        onAdminEditResult = onAdminEditTeamResult
                    )
                }
            }

            item(key = "team_ops_tools") {
                TeamOpsSection(
                    equipment = equipment,
                    schedules = schedules,
                    attendance = attendance,
                    selectedDateKey = selectedAttendanceDate.ifBlank {
                        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                    },
                    notes = teamNotes,
                    emergencyContacts = emergencyContacts,
                    athletes = athletesMap.values.toList(),
                    currentUserId = currentUserId,
                    isVerifiedCoach = isVerifiedCoach,
                    onSelectAttendanceDate = onSelectAttendanceDate,
                    onSaveEquipment = onSaveEquipment,
                    onDeleteEquipment = onDeleteEquipment,
                    onAddSchedule = onAddSchedule,
                    onDeleteSchedule = onDeleteSchedule,
                    onMarkAttendance = onMarkAttendance,
                    onAddNote = onAddTeamNote,
                    onToggleNoteDone = onToggleTeamNoteDone,
                    onDeleteNote = onDeleteTeamNote,
                    onAddContact = onAddEmergencyContact,
                    onDeleteContact = onDeleteEmergencyContact,
                    onShowToast = onShowOpsToast
                )
            }

            if (announcements.isNotEmpty()) {
                item(key = "club_announcements_heading") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(20.dp))
                        Text(strings.announcementsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                items(announcements, key = { "ann_${it.id}" }) { ann ->
                    val isUrgent = ann.priority == "URGENT"
                    val isPinned = ann.pinned
                    Surface(
                        color = when {
                            isUrgent -> HeartRed.copy(alpha = 0.08f)
                            isPinned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else -> StadiumGold.copy(alpha = 0.1f)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isPinned) 1.5.dp else 1.dp,
                                color = when {
                                    isUrgent -> HeartRed.copy(alpha = 0.5f)
                                    isPinned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    else -> StadiumGold.copy(alpha = 0.5f)
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CoachVerifiedBadge(label = strings.coachBadge)
                                    if (isPinned) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.PushPin,
                                                    contentDescription = strings.pinnedLabel,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = strings.pinnedLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (isUrgent) strings.priorityUrgent else formatRelativeTime(ann.createdAt, strings),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUrgent) HeartRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isUrgent) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(ann.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text(ann.body, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                val isRead = readAnnouncementIds.contains(ann.id)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (ann.isOfficial) {
                                        Surface(color = StadiumGold.copy(alpha = 0.2f), shape = RoundedCornerShape(999.dp)) {
                                            Text(
                                                adminStrings.officialBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StadiumGold,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { if (!isRead) onMarkAnnouncementRead(ann.id) },
                                        color = if (isRead) LaneTeal.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier.testTag("mark_read_${ann.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = if (isRead) LaneTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (isRead) adminStrings.readConfirmed else adminStrings.markAsRead,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isRead) LaneTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    if (ann.readCount > 0L) {
                                        Text(
                                            text = adminStrings.readersCount(ann.readCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (isVerifiedCoach) {
                                Column {
                                    IconButton(onClick = { onToggleAnnouncementPin(ann.id, ann.pinned) }) {
                                        Icon(
                                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = if (isPinned) strings.unpinAnnouncement else strings.pinAnnouncement,
                                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "club_quick_chat") {
                TeamQuickChatCard(
                    messages = teamChatMessages,
                    athletesMap = athletesMap,
                    coachUids = coachUids,
                    adminUids = adminUids,
                    currentUserId = currentUserId,
                    isVerifiedCoach = isVerifiedCoach,
                    isBusy = isBusy,
                    onSendMessage = onSendTeamChat,
                    onSendMessageWithReply = onSendTeamChatWithReply,
                    onDeleteMessage = onDeleteTeamChat,
                    deletedMsgIds = deletedMsgIds,
                    pinnedMessage = teamChatPinnedMessage,
                    isMuted = teamChatMuted,
                    onPinMessage = onPinTeamChatMessage,
                    onUnpinMessage = onUnpinTeamChatMessage,
                    onMuteChat = onMuteTeamChat,
                    onUnmuteChat = onUnmuteTeamChat
                )
            }

            if (!isVerifiedCoach) {
                item(key = "club_join_request") {
                    JoinRequestCard(
                        myRequest = myJoinRequest,
                        defaultSpecialty = defaultSpecialty,
                        isBusy = isBusy,
                        onSubmitRequest = onSubmitJoinRequest,
                        onWithdrawRequest = onWithdrawJoinRequest
                    )
                }
            }

            if (trainingPlans.isNotEmpty()) {
                item(key = "club_plans_heading") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(strings.trainingPlansTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                items(trainingPlans, key = { "plan_${it.id}" }) { plan ->
                    val d = TrackDiscipline.fromKey(plan.discipline)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = strings.disciplineLabel(d),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = plan.targetLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(plan.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text(plan.workoutDetails, style = MaterialTheme.typography.bodySmall)
                            }
                            if (isVerifiedCoach) {
                                IconButton(onClick = { onDeleteTrainingPlan(plan.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (events.isEmpty()) {
                item(key = "events_empty") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(strings.emptyEventsTitle, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                strings.emptyEventsBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(events, key = { it.id }) { event ->
                    val discipline = TrackDiscipline.fromKey(event.discipline)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = StadiumGold.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = strings.disciplineLabel(discipline),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = event.dateLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = event.location,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (event.notes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = event.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (event.creatorUid == currentUserId || isVerifiedCoach) {
                                IconButton(onClick = { onDeleteEvent(event.id) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = strings.delete,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (recentPosts.isNotEmpty()) {
                item(key = "club_activity_header") {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = strings.recentClubActivity,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(recentPosts, key = { "act_${it.id}" }) { post ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(HeartRed.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = null, tint = HeartRed, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = post.authorName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = post.caption.ifBlank { post.location },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = strings.likesCount(post.likesCount.toInt()),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var dateLabel by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var discipline by remember { mutableStateOf(TrackDiscipline.TRAINING) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.addEvent) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text(strings.eventTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dateLabel,
                        onValueChange = { if (it.length <= 40) dateLabel = it },
                        label = { Text(strings.eventDateLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { if (it.length <= 80) location = it },
                        label = { Text(strings.eventLocationLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TrackDiscipline.entries) { d ->
                            FilterChip(
                                selected = discipline == d,
                                onClick = { discipline = d },
                                label = { Text(strings.disciplineLabel(d)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= 260) notes = it },
                        label = { Text(strings.eventNotesLabel) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateEvent(title, discipline, location, dateLabel, notes)
                        showCreateDialog = false
                    },
                    enabled = !isBusy && title.trim().length >= 2 && location.trim().isNotBlank() && dateLabel.trim().isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
