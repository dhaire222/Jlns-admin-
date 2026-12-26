package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TeamOpsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logAndRethrow(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    // 1. Equipment & Supplies
    fun observeEquipment(): Flow<List<EquipmentItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("equipment")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EquipmentItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, "equipment")
        )
    }

    suspend fun saveEquipment(
        itemId: String?,
        name: String,
        quantity: Long,
        status: EquipmentStatus,
        notes: String
    ): Result<Unit> {
        var path = "equipment"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotBlank()) { "Name required" }
            val safeQty = quantity.coerceIn(0L, 9999L)
            val cleanNotes = notes.trim().take(160)

            val ref = if (itemId.isNullOrBlank()) {
                db.collection("equipment").document()
            } else {
                db.collection("equipment").document(itemId)
            }
            path = ref.path

            val payload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "quantity" to safeQty,
                "status" to status.key,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes.isNotBlank()) payload["notes"] = cleanNotes

            if (itemId.isNullOrBlank()) {
                payload["team"] = JlsnRepository.TEAM_JLSN
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEquipment(itemId: String): Result<Unit> {
        val path = "equipment/$itemId"
        return try {
            requireUserId()
            db.collection("equipment").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // 2. Schedule & Transport
    fun observeSchedules(): Flow<List<TeamScheduleEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("team_schedules")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeamScheduleEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<TeamScheduleEntry> { it.dateKey }.thenBy { it.timeLabel })
                }
                .logAndRethrow(uid, OperationType.LIST, "team_schedules")
        )
    }

    suspend fun addSchedule(
        title: String,
        dateKey: String,
        timeLabel: String,
        location: String,
        meetingPoint: String,
        transportNote: String
    ): Result<Unit> {
        var path = "team_schedules"
        return try {
            val uid = requireUserId()
            val ref = db.collection("team_schedules").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "team" to JlsnRepository.TEAM_JLSN,
                "creatorUid" to uid,
                "title" to title.trim().take(80),
                "dateKey" to dateKey.trim().take(20),
                "timeLabel" to timeLabel.trim().take(24),
                "location" to location.trim().take(80),
                "meetingPoint" to meetingPoint.trim().take(100),
                "createdAt" to FieldValue.serverTimestamp()
            )
            val cleanNote = transportNote.trim().take(160)
            if (cleanNote.isNotBlank()) payload["transportNote"] = cleanNote
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSchedule(scheduleId: String): Result<Unit> {
        val path = "team_schedules/$scheduleId"
        return try {
            requireUserId()
            db.collection("team_schedules").document(scheduleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // 3. Daily Attendance (Coach-only writes enforced by firestore.rules)
    fun observeAttendanceForDate(dateKey: String): Flow<DailyAttendance?> = flow {
        val uid = requireUserId()
        val path = "attendance/$dateKey"
        emitAll(
            db.collection("attendance").document(dateKey)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DailyAttendance::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    suspend fun setAthleteAttendance(
        dateKey: String,
        currentRecords: Map<String, String>,
        athleteUid: String,
        status: AttendanceStatus
    ): Result<Unit> {
        val path = "attendance/$dateKey"
        return try {
            val uid = requireUserId()
            val updated = currentRecords.toMutableMap().apply {
                this[athleteUid] = status.key
            }
            db.collection("attendance").document(dateKey).set(
                mapOf(
                    "team" to JlsnRepository.TEAM_JLSN,
                    "dateKey" to dateKey,
                    "records" to updated,
                    "markedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // 4. Shared Team Quick Notes
    fun observeNotes(): Flow<List<TeamNote>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("team_notes")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeamNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<TeamNote> { it.done }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logAndRethrow(uid, OperationType.LIST, "team_notes")
        )
    }

    suspend fun addNote(authorName: String, text: String): Result<Unit> {
        var path = "team_notes"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(240)
            require(cleanText.isNotBlank()) { "Note required" }
            val ref = db.collection("team_notes").document()
            path = ref.path
            ref.set(
                mapOf(
                    "team" to JlsnRepository.TEAM_JLSN,
                    "authorUid" to uid,
                    "authorName" to authorName.ifBlank { "JLSN Member" }.take(60),
                    "text" to cleanText,
                    "done" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNoteDone(noteId: String, done: Boolean): Result<Unit> {
        val path = "team_notes/$noteId"
        return try {
            requireUserId()
            db.collection("team_notes").document(noteId).update(
                mapOf(
                    "done" to done,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        val path = "team_notes/$noteId"
        return try {
            requireUserId()
            db.collection("team_notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // 5. Emergency & Services Directory
    fun observeEmergencyContacts(): Flow<List<EmergencyContact>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("emergency_contacts")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EmergencyContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.category }
                }
                .logAndRethrow(uid, OperationType.LIST, "emergency_contacts")
        )
    }

    suspend fun addEmergencyContact(
        name: String,
        roleLabel: String,
        phone: String,
        category: EmergencyCategory
    ): Result<Unit> {
        var path = "emergency_contacts"
        return try {
            val uid = requireUserId()
            val ref = db.collection("emergency_contacts").document()
            path = ref.path
            ref.set(
                mapOf(
                    "team" to JlsnRepository.TEAM_JLSN,
                    "creatorUid" to uid,
                    "name" to name.trim().take(60),
                    "roleLabel" to roleLabel.trim().take(50),
                    "phone" to phone.trim().take(30),
                    "category" to category.key,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEmergencyContact(contactId: String): Result<Unit> {
        val path = "emergency_contacts/$contactId"
        return try {
            requireUserId()
            db.collection("emergency_contacts").document(contactId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
