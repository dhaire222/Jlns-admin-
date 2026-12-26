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

/**
 * Zero-trust Firestore repository for Team JLSN administrative features:
 * Roles & Permissions, Verification & Join Center, Moderation Queue,
 * Account Status Management, Immutable Audit Log, and Official Bulletin Reads.
 */
class AdminRepository(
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

    fun observeRoles(): Flow<Map<String, JlsnRole>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("roles")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associate { it.userId.ifBlank { it.id } to JlsnRole.fromKey(it.role) }
                }
                .logAndRethrow(uid, OperationType.LIST, "roles")
        )
    }

    fun observeVerificationRequests(): Flow<List<VerificationRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("verification_requests")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<VerificationRequest> {
                                when (it.status) {
                                    "PENDING" -> 0
                                    "REVIEW" -> 1
                                    else -> 2
                                }
                            }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logAndRethrow(uid, OperationType.LIST, "verification_requests")
        )
    }

    fun observeReports(): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ModerationReport> { if (it.status == "OPEN") 0 else 1 }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logAndRethrow(uid, OperationType.LIST, "reports")
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLogEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("audit_logs")
                .whereEqualTo("team", JlsnRepository.TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, "audit_logs")
        )
    }

    fun observeReadAnnouncementIds(userId: String, announcementIds: List<String>): Flow<Set<String>> = flow {
        if (announcementIds.isEmpty()) {
            emit(emptySet())
            return@flow
        }
        val readIds = mutableSetOf<String>()
        try {
            for (annId in announcementIds.take(25)) {
                val snap = db.collection("announcements")
                    .document(annId)
                    .collection("reads")
                    .document(userId)
                    .get()
                    .await()
                if (snap.exists()) readIds.add(annId)
            }
            emit(readIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "announcements/reads")
            emit(emptySet())
        }
    }

    suspend fun appendAuditLog(
        actor: AthleteProfile,
        actorRole: JlsnRole,
        actionType: String,
        targetLabel: String,
        details: String = ""
    ): Result<Unit> {
        var path = "audit_logs"
        return try {
            val uid = requireUserId()
            val ref = db.collection("audit_logs").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "team" to JlsnRepository.TEAM_JLSN,
                "actorUid" to uid,
                "actorName" to actor.displayName.ifBlank { "JLSN Admin" }.take(60),
                "actorRole" to actorRole.key,
                "actionType" to actionType.take(50),
                "targetLabel" to targetLabel.ifBlank { "-" }.take(120),
                "createdAt" to FieldValue.serverTimestamp()
            )
            val cleanDetails = details.trim().take(300)
            if (cleanDetails.isNotBlank()) {
                payload["details"] = cleanDetails
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignRole(
        actor: AthleteProfile,
        actorRole: JlsnRole,
        targetUid: String,
        targetName: String,
        newRole: JlsnRole
    ): Result<Unit> {
        val path = "roles/$targetUid"
        return try {
            val uid = requireUserId()
            db.collection("roles").document(targetUid).set(
                mapOf(
                    "team" to JlsnRepository.TEAM_JLSN,
                    "userId" to targetUid,
                    "role" to newRole.key,
                    "assignedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                actor = actor,
                actorRole = actorRole,
                actionType = "ROLE_CHANGED",
                targetLabel = targetName,
                details = "Role → ${newRole.key}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewVerificationRequest(
        actor: AthleteProfile,
        actorRole: JlsnRole,
        request: VerificationRequest,
        newStatus: String,
        reason: String
    ): Result<Unit> {
        val reqUid = request.userId.ifBlank { request.id }
        val path = "verification_requests/$reqUid"
        return try {
            val uid = requireUserId()
            val safeStatus = when (newStatus) {
                "APPROVED", "REJECTED", "REVIEW" -> newStatus
                else -> "PENDING"
            }
            val payload = mutableMapOf<String, Any>(
                "status" to safeStatus,
                "reviewedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanReason = reason.trim().take(220)
            if (cleanReason.isNotBlank()) {
                payload["reviewReason"] = cleanReason
            }
            val batch = db.batch()
            batch.update(db.collection("verification_requests").document(reqUid), payload)
            val userUpdates = mutableMapOf<String, Any>(
                "verifiedBadge" to (safeStatus == "APPROVED"),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(db.collection("users").document(reqUid), userUpdates)
            batch.commit().await()

            val action = when (safeStatus) {
                "APPROVED" -> "VERIFICATION_APPROVED"
                "REJECTED" -> "VERIFICATION_REJECTED"
                else -> "VERIFICATION_REVIEW"
            }
            appendAuditLog(
                actor = actor,
                actorRole = actorRole,
                actionType = action,
                targetLabel = request.displayName,
                details = cleanReason.ifBlank { safeStatus }
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewJoinRequestWithReason(
        actor: AthleteProfile,
        actorRole: JlsnRole,
        request: JoinRequest,
        newStatus: String,
        reason: String
    ): Result<Unit> {
        val reqUid = request.userId.ifBlank { request.id }
        val path = "join_requests/$reqUid"
        return try {
            val uid = requireUserId()
            val safeStatus = when (newStatus) {
                "APPROVED", "REJECTED", "REVIEW" -> newStatus
                else -> "PENDING"
            }
            val payload = mutableMapOf<String, Any>(
                "status" to safeStatus,
                "reviewedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanReason = reason.trim().take(220)
            if (cleanReason.isNotBlank()) {
                payload["reviewReason"] = cleanReason
            }
            db.collection("join_requests").document(reqUid).update(payload).await()
            val action = when (safeStatus) {
                "APPROVED" -> "JOIN_APPROVED"
                "REJECTED" -> "JOIN_REJECTED"
                else -> "JOIN_REVIEW"
            }
            appendAuditLog(
                actor = actor,
                actorRole = actorRole,
                actionType = action,
                targetLabel = request.displayName,
                details = cleanReason.ifBlank { safeStatus }
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reporter: AthleteProfile,
        targetType: String,
        targetId: String,
        parentPostId: String?,
        targetAuthorUid: String,
        targetAuthorName: String,
        targetPreview: String,
        reason: String
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(220)
            require(cleanReason.length >= 2) { "Report reason required" }
            val ref = db.collection("reports").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "team" to JlsnRepository.TEAM_JLSN,
                "targetType" to if (targetType == "COMMENT") "COMMENT" else "POST",
                "targetId" to targetId.take(128),
                "targetAuthorUid" to targetAuthorUid.take(128),
                "targetAuthorName" to targetAuthorName.ifBlank { "Member" }.take(60),
                "targetPreview" to targetPreview.trim().take(300),
                "reporterUid" to uid,
                "reporterName" to reporter.displayName.ifBlank { "Member" }.take(60),
                "reason" to cleanReason,
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!parentPostId.isNullOrBlank()) {
                payload["parentPostId"] = parentPostId.take(128)
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun handleModerationReport(
        actor: AthleteProfile,
        actorRole: JlsnRole,
        report: ModerationReport,
        action: String,
        note: String,
        targetCurrentWarnings: Long
    ): Result<Unit> {
        val path = "reports/${report.id}"
        return try {
            val uid = requireUserId()
            val cleanNote = note.trim().take(220)
            val batch = db.batch()
            val status = when (action) {
                "DISMISS" -> "DISMISSED"
                "HIDE" -> "HIDDEN"
                "DELETE" -> "DELETED"
                "WARN" -> "WARNED"
                else -> "OPEN"
            }
            val reportPayload = mutableMapOf<String, Any>(
                "status" to status,
                "handledByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNote.isNotBlank()) {
                reportPayload["moderatorNote"] = cleanNote
            }
            batch.update(db.collection("reports").document(report.id), reportPayload)

            when (action) {
                "HIDE" -> if (report.targetType == "POST" && report.targetId.isNotBlank()) {
                    batch.update(
                        db.collection("posts").document(report.targetId),
                        mapOf(
                            "hidden" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                "DELETE" -> if (report.targetType == "POST" && report.targetId.isNotBlank()) {
                    batch.delete(db.collection("posts").document(report.targetId))
                } else if (report.targetType == "COMMENT" && !report.parentPostId.isNullOrBlank() && report.targetId.isNotBlank()) {
                    batch.delete(
                        db.collection("posts").document(report.parentPostId)
                            .collection("comments").document(report.targetId)
                    )
                }
                "WARN" -> if (report.targetAuthorUid.isNotBlank()) {
                    batch.update(
                        db.collection("users").document(report.targetAuthorUid),
                        mapOf(
                            "warningsCount" to targetCurrentWarnings + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()

            val auditAction = when (action) {
                "DISMISS" -> "REPORT_DISMISSED"
                "HIDE" -> "CONTENT_HIDDEN"
                "DELETE" -> "CONTENT_DELETED"
                "WARN" -> "MEMBER_WARNED"
                else -> "REPORT_UPDATED"
            }
            appendAuditLog(
                actor = actor,
                actorRole = actorRole,
                actionType = auditAction,
                targetLabel = "${report.targetType} • ${report.targetAuthorName}",
                details = cleanNote.ifBlank { report.reason }
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountStatus(
        actor: AthleteProfile,
        actorRole: JlsnRole,
        targetUid: String,
        targetName: String,
        status: AccountStatus,
        reason: String
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "accountStatus" to status.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val action = when (status) {
                AccountStatus.ACTIVE -> "ACCOUNT_ACTIVATED"
                AccountStatus.SUSPENDED -> "ACCOUNT_SUSPENDED"
                AccountStatus.REMOVED -> "ACCOUNT_REMOVED"
            }
            appendAuditLog(
                actor = actor,
                actorRole = actorRole,
                actionType = action,
                targetLabel = targetName,
                details = reason.trim().ifBlank { status.key }
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishOfficialAnnouncement(
        actor: AthleteProfile,
        actorRole: JlsnRole,
        title: String,
        body: String,
        priority: String,
        pinned: Boolean
    ): Result<Unit> {
        var path = "announcements"
        return try {
            val uid = requireUserId()
            val ref = db.collection("announcements").document()
            path = ref.path
            val safePriority = if (priority == "URGENT") "URGENT" else "NORMAL"
            ref.set(
                mapOf(
                    "team" to JlsnRepository.TEAM_JLSN,
                    "authorUid" to uid,
                    "authorName" to actor.displayName.ifBlank { "JLSN Admin" }.take(60),
                    "title" to title.trim().take(80),
                    "body" to body.trim().take(500),
                    "priority" to safePriority,
                    "pinned" to pinned,
                    "isOfficial" to true,
                    "readCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                actor = actor,
                actorRole = actorRole,
                actionType = "ANNOUNCEMENT_PUBLISHED",
                targetLabel = title.trim().take(80),
                details = if (pinned) "Official pinned • $safePriority" else "Official • $safePriority"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAnnouncementRead(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId/reads"
        return try {
            val uid = requireUserId()
            val annRef = db.collection("announcements").document(announcementId)
            val readRef = annRef.collection("reads").document(uid)
            val existing = readRef.get().await()
            if (existing.exists()) return Result.success(Unit)
            val batch = db.batch()
            batch.set(
                readRef,
                mapOf(
                    "userId" to uid,
                    "readAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(annRef, mapOf("readCount" to FieldValue.increment(1L)))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
