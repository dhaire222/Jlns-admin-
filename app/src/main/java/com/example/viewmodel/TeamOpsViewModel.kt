package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceStatus
import com.example.data.DailyAttendance
import com.example.data.EmergencyCategory
import com.example.data.EmergencyContact
import com.example.data.EquipmentItem
import com.example.data.EquipmentStatus
import com.example.data.TeamNote
import com.example.data.TeamOpsRepository
import com.example.data.TeamScheduleEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class TeamOpsViewModel(
    private val repo: TeamOpsRepository
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _opsToast = MutableStateFlow<String?>(null)
    val opsToast: StateFlow<String?> = _opsToast.asStateFlow()

    val equipment: StateFlow<List<EquipmentItem>> = repo.observeEquipment()
        .safeCatch(emptyList(), "equipment")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val schedules: StateFlow<List<TeamScheduleEntry>> = repo.observeSchedules()
        .safeCatch(emptyList(), "team_schedules")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val attendance: StateFlow<DailyAttendance?> = _selectedDateKey
        .flatMapLatest { key ->
            repo.observeAttendanceForDate(key).safeCatch(null, "attendance/$key")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val notes: StateFlow<List<TeamNote>> = repo.observeNotes()
        .safeCatch(emptyList(), "team_notes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val emergencyContacts: StateFlow<List<EmergencyContact>> = repo.observeEmergencyContacts()
        .safeCatch(emptyList(), "emergency_contacts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectAttendanceDate(dateKey: String) {
        if (dateKey.isNotBlank()) {
            _selectedDateKey.value = dateKey
        }
    }

    fun clearToast() {
        _opsToast.value = null
    }

    fun postToast(msg: String) {
        _opsToast.value = msg
    }

    fun saveEquipment(
        itemId: String?,
        name: String,
        quantity: Long,
        status: EquipmentStatus,
        notes: String,
        successMsg: String
    ) {
        viewModelScope.launch {
            repo.saveEquipment(itemId, name, quantity, status, notes)
                .onSuccess { _opsToast.value = successMsg }
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteEquipment(itemId: String) {
        viewModelScope.launch {
            repo.deleteEquipment(itemId)
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun addSchedule(
        title: String,
        dateKey: String,
        timeLabel: String,
        location: String,
        meetingPoint: String,
        transportNote: String,
        successMsg: String
    ) {
        viewModelScope.launch {
            repo.addSchedule(title, dateKey, timeLabel, location, meetingPoint, transportNote)
                .onSuccess { _opsToast.value = successMsg }
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteSchedule(scheduleId: String) {
        viewModelScope.launch {
            repo.deleteSchedule(scheduleId)
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun markAttendance(
        athleteUid: String,
        status: AttendanceStatus,
        successMsg: String,
        teamClosed: Boolean = false,
        blockedClosedMsg: String = "Team closed — attendance paused",
        restDayMsg: String = "Rest day (Fri/Sat Africa/Algiers)",
        nowMs: Long = System.currentTimeMillis()
    ) {
        // Server mirror: Cloud Function / Firestore rules also block writes when isTeamClosed == true.
        if (teamClosed) {
            _opsToast.value = blockedClosedMsg
            return
        }
        // Respect Fri/Sat team rest days in Africa/Algiers without altering core streak logic.
        if (com.example.data.TeamsCommandEngine.isTeamRestDayAlgiers(nowMs)) {
            _opsToast.value = restDayMsg
            return
        }
        val dateKey = _selectedDateKey.value
        val current = attendance.value?.records.orEmpty()
        viewModelScope.launch {
            repo.setAthleteAttendance(dateKey, current, athleteUid, status)
                .onSuccess { _opsToast.value = successMsg }
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun addNote(authorName: String, text: String, successMsg: String) {
        viewModelScope.launch {
            repo.addNote(authorName, text)
                .onSuccess { _opsToast.value = successMsg }
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun toggleNoteDone(noteId: String, done: Boolean) {
        viewModelScope.launch {
            repo.toggleNoteDone(noteId, done)
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repo.deleteNote(noteId)
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun addEmergencyContact(
        name: String,
        roleLabel: String,
        phone: String,
        category: EmergencyCategory,
        successMsg: String
    ) {
        viewModelScope.launch {
            repo.addEmergencyContact(name, roleLabel, phone, category)
                .onSuccess { _opsToast.value = successMsg }
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteEmergencyContact(contactId: String) {
        viewModelScope.launch {
            repo.deleteEmergencyContact(contactId)
                .onFailure { _opsToast.value = it.localizedMessage ?: "Error" }
        }
    }

    private fun <T> Flow<T>.safeCatch(fallback: T, tag: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w("TeamOpsViewModel", "Error observing $tag", firestoreError ?: error)
        emit(fallback)
    }

    companion object {
        fun todayKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
