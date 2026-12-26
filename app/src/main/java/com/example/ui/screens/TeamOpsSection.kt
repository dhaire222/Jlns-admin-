package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AthleteProfile
import com.example.data.AttendanceStatus
import com.example.data.DailyAttendance
import com.example.data.EmergencyCategory
import com.example.data.EmergencyContact
import com.example.data.EquipmentItem
import com.example.data.EquipmentStatus
import com.example.data.TeamNote
import com.example.data.TeamScheduleEntry
import com.example.localization.LocalAppStrings
import com.example.localization.TeamOpsStrings
import com.example.localization.teamOpsStringsFor
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun TeamOpsSection(
    equipment: List<EquipmentItem>,
    schedules: List<TeamScheduleEntry>,
    attendance: DailyAttendance?,
    selectedDateKey: String,
    notes: List<TeamNote>,
    emergencyContacts: List<EmergencyContact>,
    athletes: List<AthleteProfile>,
    currentUserId: String,
    isVerifiedCoach: Boolean,
    onSelectAttendanceDate: (String) -> Unit,
    onSaveEquipment: (id: String?, name: String, qty: Long, status: EquipmentStatus, notes: String) -> Unit,
    onDeleteEquipment: (String) -> Unit,
    onAddSchedule: (title: String, dateKey: String, timeLabel: String, location: String, meetingPoint: String, transportNote: String) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onMarkAttendance: (athleteUid: String, status: AttendanceStatus) -> Unit,
    onAddNote: (String) -> Unit,
    onToggleNoteDone: (noteId: String, done: Boolean) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddContact: (name: String, roleLabel: String, phone: String, category: EmergencyCategory) -> Unit,
    onDeleteContact: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val opsStrings = remember(strings.language) { teamOpsStringsFor(strings.language) }
    var activeTool by remember { mutableIntStateOf(0) }

    val toolChips = listOf(
        Pair(opsStrings.chipEquipment, Icons.Filled.FitnessCenter),
        Pair(opsStrings.chipSchedule, Icons.Filled.CalendarMonth),
        Pair(opsStrings.chipAttendance, Icons.Filled.FactCheck),
        Pair(opsStrings.chipNotes, Icons.Filled.StickyNote2),
        Pair(opsStrings.chipEmergency, Icons.Filled.PhoneInTalk)
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("team_ops_section")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.EventNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = opsStrings.sectionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(toolChips.indices.toList()) { idx ->
                    val (label, icon) = toolChips[idx]
                    FilterChip(
                        selected = activeTool == idx,
                        onClick = { activeTool = idx },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("team_ops_chip_$idx")
                    )
                }
            }

            when (activeTool) {
                0 -> EquipmentToolPanel(
                    opsStrings = opsStrings,
                    items = equipment,
                    currentUserId = currentUserId,
                    isVerifiedCoach = isVerifiedCoach,
                    onSave = onSaveEquipment,
                    onDelete = onDeleteEquipment
                )
                1 -> ScheduleToolPanel(
                    opsStrings = opsStrings,
                    schedules = schedules,
                    defaultDateKey = selectedDateKey,
                    currentUserId = currentUserId,
                    isVerifiedCoach = isVerifiedCoach,
                    onAdd = onAddSchedule,
                    onDelete = onDeleteSchedule
                )
                2 -> AttendanceToolPanel(
                    opsStrings = opsStrings,
                    attendance = attendance,
                    selectedDateKey = selectedDateKey,
                    athletes = athletes,
                    isVerifiedCoach = isVerifiedCoach,
                    onSelectDate = onSelectAttendanceDate,
                    onMark = onMarkAttendance
                )
                3 -> NotesToolPanel(
                    opsStrings = opsStrings,
                    notes = notes,
                    currentUserId = currentUserId,
                    isVerifiedCoach = isVerifiedCoach,
                    onAdd = onAddNote,
                    onToggleDone = onToggleNoteDone,
                    onDelete = onDeleteNote
                )
                else -> EmergencyToolPanel(
                    opsStrings = opsStrings,
                    contacts = emergencyContacts,
                    currentUserId = currentUserId,
                    isVerifiedCoach = isVerifiedCoach,
                    onAdd = onAddContact,
                    onDelete = onDeleteContact,
                    onShowToast = onShowToast
                )
            }
        }
    }
}

@Composable
private fun EquipmentToolPanel(
    opsStrings: TeamOpsStrings,
    items: List<EquipmentItem>,
    currentUserId: String,
    isVerifiedCoach: Boolean,
    onSave: (id: String?, name: String, qty: Long, status: EquipmentStatus, notes: String) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var dialogItem by remember { mutableStateOf<EquipmentItem?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
                dialogItem = null
                showDialog = true
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ops_add_equipment_btn")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(opsStrings.addEquipment)
        }

        if (items.isEmpty()) {
            EmptyOpsNote(opsStrings.noEquipment)
        } else {
            items.forEach { eq ->
                val status = EquipmentStatus.fromKey(eq.status)
                val accent = when (status) {
                    EquipmentStatus.READY -> LaneTeal
                    EquipmentStatus.MAINTENANCE -> StadiumGold
                    EquipmentStatus.LOW -> HeartRed
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (status == EquipmentStatus.MAINTENANCE) Icons.Filled.Build else Icons.Filled.FitnessCenter,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(eq.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${opsStrings.equipmentQtyLabel}: ${eq.quantity}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = accent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = opsStrings.equipmentStatusLabel(status),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            eq.notes?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = {
                            dialogItem = eq
                            showDialog = true
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = opsStrings.editEquipment, modifier = Modifier.size(18.dp))
                        }
                        if (eq.updatedByUid == currentUserId || isVerifiedCoach) {
                            IconButton(onClick = { onDelete(eq.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        val editing = dialogItem
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var qtyText by remember(editing) { mutableStateOf((editing?.quantity ?: 1L).toString()) }
        var status by remember(editing) { mutableStateOf(EquipmentStatus.fromKey(editing?.status)) }
        var notes by remember(editing) { mutableStateOf(editing?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) opsStrings.addEquipment else opsStrings.editEquipment) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 80) name = it },
                        label = { Text(opsStrings.equipmentNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { raw ->
                            qtyText = raw.filter { it.isDigit() }.take(4)
                        },
                        label = { Text(opsStrings.equipmentQtyLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EquipmentStatus.entries) { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(opsStrings.equipmentStatusLabel(st)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= 160) notes = it },
                        label = { Text(opsStrings.equipmentNotesLabel) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = qtyText.toLongOrNull() ?: 0L
                        onSave(editing?.id, name, qty, status, notes)
                        showDialog = false
                    },
                    enabled = name.trim().isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ScheduleToolPanel(
    opsStrings: TeamOpsStrings,
    schedules: List<TeamScheduleEntry>,
    defaultDateKey: String,
    currentUserId: String,
    isVerifiedCoach: Boolean,
    onAdd: (title: String, dateKey: String, timeLabel: String, location: String, meetingPoint: String, transportNote: String) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showAddDialog by remember { mutableStateOf(false) }
    var filterDate by remember { mutableStateOf<String?>(null) }

    val availableDates = remember(schedules) {
        schedules.map { it.dateKey }.distinct().sorted()
    }
    val visibleSchedules = remember(schedules, filterDate) {
        val f = filterDate
        if (f == null) schedules else schedules.filter { it.dateKey == f }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { showAddDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ops_add_schedule_btn")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(opsStrings.addSchedule)
        }

        if (availableDates.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = filterDate == null,
                        onClick = { filterDate = null },
                        label = { Text(opsStrings.allDaysChip) }
                    )
                }
                items(availableDates) { dateKey ->
                    FilterChip(
                        selected = filterDate == dateKey,
                        onClick = { filterDate = if (filterDate == dateKey) null else dateKey },
                        label = { Text(dateKey) }
                    )
                }
            }
        }

        if (visibleSchedules.isEmpty()) {
            EmptyOpsNote(opsStrings.noSchedules)
        } else {
            visibleSchedules.forEach { entry ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = entry.timeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            Text(
                                text = entry.dateKey.takeLast(5),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(14.dp))
                                Text(entry.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.DirectionsBus, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "${opsStrings.meetingPointPrefix} ${entry.meetingPoint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            entry.transportNote?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (entry.creatorUid == currentUserId || isVerifiedCoach) {
                            IconButton(onClick = { onDelete(entry.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var dateKey by remember { mutableStateOf(defaultDateKey) }
        var timeLabel by remember { mutableStateOf("08:00") }
        var location by remember { mutableStateOf("") }
        var meetingPoint by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(opsStrings.addSchedule) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text(opsStrings.scheduleTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dateKey,
                            onValueChange = { if (it.length <= 20) dateKey = it },
                            label = { Text(opsStrings.scheduleDateLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = timeLabel,
                            onValueChange = { if (it.length <= 24) timeLabel = it },
                            label = { Text(opsStrings.scheduleTimeLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    OutlinedTextField(
                        value = location,
                        onValueChange = { if (it.length <= 80) location = it },
                        label = { Text(opsStrings.scheduleLocationLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = meetingPoint,
                        onValueChange = { if (it.length <= 100) meetingPoint = it },
                        label = { Text(opsStrings.scheduleMeetingLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 160) note = it },
                        label = { Text(opsStrings.scheduleTransportLabel) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdd(title, dateKey, timeLabel, location, meetingPoint, note)
                        showAddDialog = false
                    },
                    enabled = title.trim().isNotBlank() &&
                        dateKey.trim().isNotBlank() &&
                        timeLabel.trim().isNotBlank() &&
                        location.trim().isNotBlank() &&
                        meetingPoint.trim().isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun AttendanceToolPanel(
    opsStrings: TeamOpsStrings,
    attendance: DailyAttendance?,
    selectedDateKey: String,
    athletes: List<AthleteProfile>,
    isVerifiedCoach: Boolean,
    onSelectDate: (String) -> Unit,
    onMark: (athleteUid: String, status: AttendanceStatus) -> Unit
) {
    val dateOptions = remember {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        listOf(-1, 0, 1).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            fmt.format(c.time) to offset
        }
    }
    val records = attendance?.records.orEmpty()
    val presentCount = records.values.count { it == AttendanceStatus.PRESENT.key }
    val absentCount = records.values.count { it == AttendanceStatus.ABSENT.key }
    val lateCount = records.values.count { it == AttendanceStatus.LATE.key }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isVerifiedCoach) {
            Surface(
                color = StadiumGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = StadiumGold, modifier = Modifier.size(16.dp))
                    Text(
                        text = opsStrings.attendanceCoachOnlyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Date pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(dateOptions) { (key, offset) ->
                FilterChip(
                    selected = selectedDateKey == key,
                    onClick = { onSelectDate(key) },
                    label = { Text(if (offset == 0) "${opsStrings.todayLabel} ($key)" else key) }
                )
            }
        }

        // Numeric summary strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryCounterChip(
                label = opsStrings.attendancePresent,
                count = presentCount,
                color = LaneTeal,
                modifier = Modifier.weight(1f)
            )
            SummaryCounterChip(
                label = opsStrings.attendanceAbsent,
                count = absentCount,
                color = HeartRed,
                modifier = Modifier.weight(1f)
            )
            SummaryCounterChip(
                label = opsStrings.attendanceLate,
                count = lateCount,
                color = StadiumGold,
                modifier = Modifier.weight(1f)
            )
        }

        athletes.forEach { athlete ->
            val uid = athlete.userId.ifBlank { athlete.id }
            val currentStatus = AttendanceStatus.fromKey(records[uid])
            val badgeColor = when (currentStatus) {
                AttendanceStatus.PRESENT -> LaneTeal
                AttendanceStatus.ABSENT -> HeartRed
                AttendanceStatus.LATE -> StadiumGold
                null -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = athlete.displayName.ifBlank { "JLSN Athlete" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = badgeColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = currentStatus?.let { opsStrings.attendanceLabel(it) } ?: opsStrings.attendanceUnmarked,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (isVerifiedCoach) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AttendanceStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = currentStatus == st,
                                    onClick = { onMark(uid, st) },
                                    label = { Text(opsStrings.attendanceLabel(st), maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("attendance_${uid}_${st.key}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCounterChip(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NotesToolPanel(
    opsStrings: TeamOpsStrings,
    notes: List<TeamNote>,
    currentUserId: String,
    isVerifiedCoach: Boolean,
    onAdd: (String) -> Unit,
    onToggleDone: (noteId: String, done: Boolean) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 240) draft = it },
                placeholder = { Text(opsStrings.addNotePlaceholder, maxLines = 1) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ops_note_input")
            )
            Button(
                onClick = {
                    val clean = draft.trim()
                    if (clean.isNotBlank()) {
                        onAdd(clean)
                        draft = ""
                    }
                },
                enabled = draft.trim().isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ops_add_note_btn")
            ) {
                Text(opsStrings.addNoteBtn)
            }
        }

        if (notes.isEmpty()) {
            EmptyOpsNote(opsStrings.noNotes)
        } else {
            notes.forEach { note ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = note.done,
                            onCheckedChange = { onToggleDone(note.id, it) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (note.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = note.authorName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (note.authorUid == currentUserId || isVerifiedCoach) {
                            IconButton(onClick = { onDelete(note.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmergencyToolPanel(
    opsStrings: TeamOpsStrings,
    contacts: List<EmergencyContact>,
    currentUserId: String,
    isVerifiedCoach: Boolean,
    onAdd: (name: String, roleLabel: String, phone: String, category: EmergencyCategory) -> Unit,
    onDelete: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { showAddDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ops_add_contact_btn")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(opsStrings.addContact)
        }

        if (contacts.isEmpty()) {
            EmptyOpsNote(opsStrings.noContacts)
        } else {
            contacts.forEach { contact ->
                val cat = EmergencyCategory.fromKey(contact.category)
                val catColor = when (cat) {
                    EmergencyCategory.MEDICAL -> HeartRed
                    EmergencyCategory.COACH -> StadiumGold
                    EmergencyCategory.STADIUM -> LaneTeal
                    EmergencyCategory.TRANSPORT -> MaterialTheme.colorScheme.primary
                }
                val catIcon = when (cat) {
                    EmergencyCategory.MEDICAL -> Icons.Filled.LocalHospital
                    EmergencyCategory.COACH -> Icons.Filled.SupportAgent
                    EmergencyCategory.STADIUM -> Icons.Filled.Stadium
                    EmergencyCategory.TRANSPORT -> Icons.Filled.DirectionsBus
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, catColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(catIcon, contentDescription = null, tint = catColor, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${opsStrings.categoryLabel(cat)} • ${contact.roleLabel} • ${contact.phone}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (contact.creatorUid == currentUserId || isVerifiedCoach) {
                                IconButton(onClick = { onDelete(contact.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    // Zero-permission system dialer intent (ACTION_DIAL, never CALL_PHONE)
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone.trim()}"))
                                    runCatching { context.startActivity(dialIntent) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = opsStrings.callNow, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(opsStrings.callNow, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(ClipboardManager::class.java)
                                    cm?.setPrimaryClip(ClipData.newPlainText("phone", contact.phone.trim()))
                                    onShowToast(opsStrings.numberCopied)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = opsStrings.copyNumber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(opsStrings.copyNumber, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var roleLabel by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(EmergencyCategory.MEDICAL) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(opsStrings.addContact) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 60) name = it },
                        label = { Text(opsStrings.contactNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = roleLabel,
                        onValueChange = { if (it.length <= 50) roleLabel = it },
                        label = { Text(opsStrings.contactRoleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 30) phone = it },
                        label = { Text(opsStrings.contactPhoneLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EmergencyCategory.entries) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(opsStrings.categoryLabel(cat)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdd(name, roleLabel, phone, category)
                        showAddDialog = false
                    },
                    enabled = name.trim().isNotBlank() && roleLabel.trim().isNotBlank() && phone.trim().length >= 2
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun EmptyOpsNote(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
