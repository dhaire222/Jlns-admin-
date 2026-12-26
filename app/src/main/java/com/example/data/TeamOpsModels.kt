package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class EquipmentStatus(val key: String) {
    READY("READY"),
    MAINTENANCE("MAINTENANCE"),
    LOW("LOW");

    companion object {
        fun fromKey(raw: String?): EquipmentStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: READY
    }
}

enum class AttendanceStatus(val key: String) {
    PRESENT("PRESENT"),
    ABSENT("ABSENT"),
    LATE("LATE");

    companion object {
        fun fromKey(raw: String?): AttendanceStatus? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }
    }
}

enum class EmergencyCategory(val key: String) {
    MEDICAL("MEDICAL"),
    COACH("COACH"),
    STADIUM("STADIUM"),
    TRANSPORT("TRANSPORT");

    companion object {
        fun fromKey(raw: String?): EmergencyCategory =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: MEDICAL
    }
}

@Keep
@IgnoreExtraProperties
data class EquipmentItem(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val name: String = "",
    val quantity: Long = 1L,
    val status: String = "READY",
    val notes: String? = null,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamScheduleEntry(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val creatorUid: String = "",
    val title: String = "",
    val dateKey: String = "",
    val timeLabel: String = "",
    val location: String = "",
    val meetingPoint: String = "",
    val transportNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyAttendance(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val dateKey: String = "",
    val records: Map<String, String> = emptyMap(),
    val markedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamNote(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    val done: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmergencyContact(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val creatorUid: String = "",
    val name: String = "",
    val roleLabel: String = "",
    val phone: String = "",
    val category: String = "MEDICAL",
    @ServerTimestamp val createdAt: Timestamp? = null
)
