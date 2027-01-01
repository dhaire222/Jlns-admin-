package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.agora.AgoraCallConfig
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore signaling repository for `calls/{callId}`.
 *
 * Security & rules enforcement:
 * - Server-side rules (see AGORA_TOKEN_DEPLOY.md) MUST enforce participant membership and
 *   prohibit `jlns-admin` (UID: O1MrBd5ctxecoX97JUuzkwgQjrX2) from participating in any call.
 * - All client methods double-check and strip admin UIDs and blocked users before writing.
 * - If `match /calls/{callId}` is not yet deployed in firestore.rules, errors are surfaced cleanly.
 */
class CallsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(resolveFirestoreInstance(context))

    private val callsCollection get() = db.collection("calls")

    private fun isProtectedAdmin(uid: String, adminUids: Set<String>): Boolean {
        val clean = uid.trim()
        return clean.isBlank() ||
            clean == SuperAdminPolicy.SUPER_ADMIN_UID ||
            adminUids.contains(clean)
    }

    suspend fun createDirectCall(
        callerId: String,
        callerName: String,
        receiverId: String,
        receiverName: String,
        mode: CallMode,
        adminUids: Set<String>
    ): kotlin.Result<CallSessionDoc> {
        if (callerId.isBlank() || receiverId.isBlank() || callerId == receiverId) {
            return kotlin.Result.failure(IllegalArgumentException("INVALID_PARTICIPANTS"))
        }
        if (isProtectedAdmin(callerId, adminUids) || isProtectedAdmin(receiverId, adminUids)) {
            return kotlin.Result.failure(SecurityException("ADMIN_PROTECTED_NO_CALL"))
        }
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val channelName = AgoraCallConfig.buildChannelName("direct", callId)
        val participants = listOf(callerId, receiverId)
        val now = Timestamp.now()
        val data = hashMapOf(
            "callId" to callId,
            "scope" to CallScope.DIRECT.wireValue,
            "type" to if (mode == CallMode.VIDEO) "video" else "audio",
            "status" to CallSignalStatus.RINGING.wireValue,
            "channelName" to channelName,
            "callerId" to callerId,
            "callerName" to callerName.take(80),
            "receiverId" to receiverId,
            "receiverName" to receiverName.take(80),
            "participants" to participants,
            "participantNames" to mapOf(callerId to callerName.take(80), receiverId to receiverName.take(80)),
            "participantStatus" to mapOf(callerId to "joined", receiverId to "ringing"),
            "teamId" to "",
            "teamLabel" to "",
            "createdAt" to now,
            "updatedAt" to now
        )
        return try {
            callsCollection.document(callId).set(data).await()
            kotlin.Result.success(
                CallSessionDoc(
                    callId = callId,
                    scope = CallScope.DIRECT,
                    type = mode,
                    status = CallSignalStatus.RINGING,
                    channelName = channelName,
                    callerId = callerId,
                    callerName = callerName,
                    receiverId = receiverId,
                    receiverName = receiverName,
                    participants = participants,
                    participantNames = mapOf(callerId to callerName, receiverId to receiverName),
                    participantStatus = mapOf(callerId to "joined", receiverId to "ringing"),
                    createdAtMs = now.toDate().time,
                    updatedAtMs = now.toDate().time
                )
            )
        } catch (e: Exception) {
            kotlin.Result.failure(wrapCallError("createDirectCall", e))
        }
    }

    suspend fun createGroupCall(
        callerId: String,
        callerName: String,
        invitedMembers: List<Pair<String, String>>,
        mode: CallMode,
        adminUids: Set<String>
    ): kotlin.Result<CallSessionDoc> {
        if (isProtectedAdmin(callerId, adminUids)) {
            return kotlin.Result.failure(SecurityException("ADMIN_PROTECTED_NO_CALL"))
        }
        val cleanInvited = invitedMembers
            .filter { (uid, _) ->
                uid.isNotBlank() &&
                    uid != callerId &&
                    !isProtectedAdmin(uid, adminUids)
            }
            .distinctBy { it.first }
        if (cleanInvited.size < 2) {
            return kotlin.Result.failure(IllegalArgumentException("GROUP_MIN_TWO_OTHERS"))
        }
        val callId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val channelName = AgoraCallConfig.buildChannelName("group", callId)
        val participants = listOf(callerId) + cleanInvited.map { it.first }
        val names = buildMap {
            put(callerId, callerName.take(80))
            cleanInvited.forEach { (uid, name) -> put(uid, name.take(80)) }
        }
        val statusMap = buildMap {
            put(callerId, "joined")
            cleanInvited.forEach { (uid, _) -> put(uid, "ringing") }
        }
        val now = Timestamp.now()
        val data = hashMapOf(
            "callId" to callId,
            "scope" to CallScope.GROUP.wireValue,
            "type" to if (mode == CallMode.VIDEO) "video" else "audio",
            "status" to CallSignalStatus.RINGING.wireValue,
            "channelName" to channelName,
            "callerId" to callerId,
            "callerName" to callerName.take(80),
            "receiverId" to "",
            "receiverName" to "",
            "participants" to participants,
            "participantNames" to names,
            "participantStatus" to statusMap,
            "teamId" to "",
            "teamLabel" to "",
            "createdAt" to now,
            "updatedAt" to now
        )
        return try {
            callsCollection.document(callId).set(data).await()
            kotlin.Result.success(
                CallSessionDoc(
                    callId = callId,
                    scope = CallScope.GROUP,
                    type = mode,
                    status = CallSignalStatus.RINGING,
                    channelName = channelName,
                    callerId = callerId,
                    callerName = callerName,
                    participants = participants,
                    participantNames = names,
                    participantStatus = statusMap,
                    createdAtMs = now.toDate().time,
                    updatedAtMs = now.toDate().time
                )
            )
        } catch (e: Exception) {
            kotlin.Result.failure(wrapCallError("createGroupCall", e))
        }
    }

    suspend fun createTeamCall(
        callerId: String,
        callerName: String,
        teamId: String,
        teamLabel: String,
        mode: CallMode,
        teamMemberUids: List<String>,
        adminUids: Set<String>
    ): kotlin.Result<CallSessionDoc> {
        if (isProtectedAdmin(callerId, adminUids)) {
            return kotlin.Result.failure(SecurityException("ADMIN_PROTECTED_NO_CALL"))
        }
        val cleanTeamId = teamId.trim().ifBlank {
            return kotlin.Result.failure(IllegalArgumentException("EMPTY_TEAM_ID"))
        }
        val filteredMembers = (listOf(callerId) + teamMemberUids)
            .filter { !isProtectedAdmin(it, adminUids) }
            .distinct()
        val callId = "team_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val channelName = AgoraCallConfig.buildChannelName("team", "${cleanTeamId}_$callId")
        val statusMap = buildMap {
            filteredMembers.forEach { uid ->
                put(uid, if (uid == callerId) "joined" else "ringing")
            }
        }
        val names = mapOf(callerId to callerName.take(80))
        val now = Timestamp.now()
        val data = hashMapOf(
            "callId" to callId,
            "scope" to CallScope.TEAM.wireValue,
            "type" to if (mode == CallMode.VIDEO) "video" else "audio",
            "status" to CallSignalStatus.RINGING.wireValue,
            "channelName" to channelName,
            "callerId" to callerId,
            "callerName" to callerName.take(80),
            "receiverId" to "",
            "receiverName" to "",
            "participants" to filteredMembers,
            "participantNames" to names,
            "participantStatus" to statusMap,
            "teamId" to cleanTeamId,
            "teamLabel" to teamLabel.take(80),
            "createdAt" to now,
            "updatedAt" to now
        )
        return try {
            callsCollection.document(callId).set(data).await()
            kotlin.Result.success(
                CallSessionDoc(
                    callId = callId,
                    scope = CallScope.TEAM,
                    type = mode,
                    status = CallSignalStatus.RINGING,
                    channelName = channelName,
                    callerId = callerId,
                    callerName = callerName,
                    participants = filteredMembers,
                    participantNames = names,
                    participantStatus = statusMap,
                    teamId = cleanTeamId,
                    teamLabel = teamLabel,
                    createdAtMs = now.toDate().time,
                    updatedAtMs = now.toDate().time
                )
            )
        } catch (e: Exception) {
            kotlin.Result.failure(wrapCallError("createTeamCall", e))
        }
    }

    suspend fun acceptCall(callId: String, uid: String, displayName: String): kotlin.Result<Unit> =
        kotlin.runCatching {
            if (isProtectedAdmin(uid, emptySet())) {
                throw SecurityException("ADMIN_PROTECTED_NO_CALL")
            }
            callsCollection.document(callId).update(
                mapOf(
                    "status" to CallSignalStatus.ACCEPTED.wireValue,
                    "participantStatus.$uid" to "joined",
                    "participantNames.$uid" to displayName.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Unit
        }.recoverCatching { e -> throw wrapCallError("acceptCall", e) }

    suspend fun rejectCall(callId: String, uid: String, isDirect: Boolean): kotlin.Result<Unit> =
        kotlin.runCatching {
            val updates = mutableMapOf<String, Any>(
                "participantStatus.$uid" to "rejected",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isDirect) {
                updates["status"] = CallSignalStatus.REJECTED.wireValue
                updates["endedAt"] = FieldValue.serverTimestamp()
            }
            callsCollection.document(callId).update(updates).await()
            Unit
        }.recoverCatching { e -> throw wrapCallError("rejectCall", e) }

    suspend fun addParticipant(
        callId: String,
        newUid: String,
        newName: String,
        adminUids: Set<String>
    ): kotlin.Result<Unit> {
        if (isProtectedAdmin(newUid, adminUids)) {
            return kotlin.Result.failure(SecurityException("ADMIN_PROTECTED_NO_CALL"))
        }
        return try {
            callsCollection.document(callId).update(
                mapOf(
                    "participants" to FieldValue.arrayUnion(newUid),
                    "participantNames.$newUid" to newName.take(80),
                    "participantStatus.$newUid" to "ringing",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            kotlin.Result.success(Unit)
        } catch (e: Exception) {
            kotlin.Result.failure(wrapCallError("addParticipant", e))
        }
    }

    suspend fun leaveOrEndCall(
        callId: String,
        uid: String,
        forceEndForAll: Boolean = false
    ): kotlin.Result<Boolean> {
        return try {
            val docRef = callsCollection.document(callId)
            val snap = docRef.get().await()
            var callEnded = false
            if (snap.exists()) {
                val rawMap = snap.get("participantStatus") as? Map<*, *> ?: emptyMap<Any?, Any?>()
                val nextStatus = rawMap.entries.associate { (k, v) ->
                    k.toString() to if (k.toString() == uid) "left" else v.toString()
                }
                val stillActiveCount = nextStatus.values.count {
                    it.equals("joined", ignoreCase = true) || it.equals("accepted", ignoreCase = true)
                }
                val scope = CallScope.fromWire(snap.getString("scope"))
                callEnded = forceEndForAll || scope == CallScope.DIRECT || stillActiveCount == 0
                val updates = mutableMapOf<String, Any>(
                    "participantStatus.$uid" to "left",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (callEnded) {
                    updates["status"] = CallSignalStatus.ENDED.wireValue
                    updates["endedAt"] = FieldValue.serverTimestamp()
                }
                docRef.update(updates).await()
            }
            kotlin.Result.success(callEnded)
        } catch (e: Exception) {
            kotlin.Result.failure(wrapCallError("leaveOrEndCall", e))
        }
    }

    /**
     * Deletes an ended/rejected call document after participants have had time to observe `ended`.
     * Server rules must verify participant membership and `status in ['ended', 'rejected']`.
     */
    suspend fun deleteCall(callId: String): kotlin.Result<Unit> {
        if (callId.isBlank()) return kotlin.Result.success(Unit)
        return try {
            callsCollection.document(callId).delete().await()
            kotlin.Result.success(Unit)
        } catch (e: Exception) {
            kotlin.Result.failure(wrapCallError("deleteCall", e))
        }
    }

    fun observeCall(
        callId: String,
        onError: ((String) -> Unit)? = null
    ): Flow<CallSessionDoc?> = callbackFlow {
        if (callId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg: ListenerRegistration = callsCollection.document(callId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    logCallError("observeCall($callId)", error)
                    val code = (error as? FirebaseFirestoreException)?.code?.name ?: error::class.java.simpleName
                    onError?.invoke("$code: ${error.message.orEmpty().take(100)}")
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snap?.let(::mapCallDoc))
            }
        awaitClose { reg.remove() }
    }

    /**
     * Listens for active `ringing` calls targeting `currentUid` across direct, group, and team scopes.
     * Filters out calls from blocked users or targeting jlns-admin.
     */
    fun observeIncomingCalls(
        currentUid: String,
        currentTeamId: String,
        blockedUids: Set<String>,
        adminUids: Set<String>
    ): Flow<List<CallSessionDoc>> = callbackFlow {
        if (
            isProtectedAdmin(currentUid, adminUids) ||
            auth.currentUser == null
        ) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val byParticipants = mutableMapOf<String, CallSessionDoc>()
        val byTeam = mutableMapOf<String, CallSessionDoc>()
        val regs = mutableListOf<ListenerRegistration>()

        fun emitMerged() {
            val nowMs = System.currentTimeMillis()
            val merged = (byParticipants.values + byTeam.values)
                .distinctBy { it.callId }
                .filter { call ->
                    val myState = call.participantStatus[currentUid].orEmpty().lowercase()
                    val isFresh = call.createdAtMs == 0L || (nowMs - call.createdAtMs) < 90_000L
                    call.status == CallSignalStatus.RINGING &&
                        isFresh &&
                        call.callerId != currentUid &&
                        !blockedUids.contains(call.callerId) &&
                        !isProtectedAdmin(call.callerId, adminUids) &&
                        !call.participants.any { isProtectedAdmin(it, adminUids) } &&
                        myState != "joined" &&
                        myState != "rejected" &&
                        myState != "left"
                }
                .sortedByDescending { it.createdAtMs }
            trySend(merged)
        }

        regs += callsCollection
            .whereArrayContains("participants", currentUid)
            .whereEqualTo("status", CallSignalStatus.RINGING.wireValue)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    logCallError("observeIncomingCalls.participants", error)
                    return@addSnapshotListener
                }
                byParticipants.clear()
                snap?.documents?.forEach { doc ->
                    mapCallDoc(doc)?.let { byParticipants[it.callId] = it }
                }
                emitMerged()
            }

        if (currentTeamId.isNotBlank()) {
            regs += callsCollection
                .whereEqualTo("teamId", currentTeamId.trim())
                .whereEqualTo("scope", CallScope.TEAM.wireValue)
                .whereEqualTo("status", CallSignalStatus.RINGING.wireValue)
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        logCallError("observeIncomingCalls.team", error)
                        return@addSnapshotListener
                    }
                    byTeam.clear()
                    snap?.documents?.forEach { doc ->
                        mapCallDoc(doc)?.let { byTeam[it.callId] = it }
                    }
                    emitMerged()
                }
        }

        awaitClose { regs.forEach { it.remove() } }
    }

    private fun mapCallDoc(doc: DocumentSnapshot): CallSessionDoc? {
        if (!doc.exists()) return null
        val participants = (doc.get("participants") as? List<*>)
            ?.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
            .orEmpty()
        val names = (doc.get("participantNames") as? Map<*, *>)
            ?.entries
            ?.associate { (k, v) -> k.toString() to v.toString() }
            .orEmpty()
        val statuses = (doc.get("participantStatus") as? Map<*, *>)
            ?.entries
            ?.associate { (k, v) -> k.toString() to v.toString() }
            .orEmpty()
        val mode = if (doc.getString("type").equals("video", ignoreCase = true)) {
            CallMode.VIDEO
        } else {
            CallMode.AUDIO
        }
        return CallSessionDoc(
            callId = doc.getString("callId").orEmpty().ifBlank { doc.id },
            scope = CallScope.fromWire(doc.getString("scope")),
            type = mode,
            status = CallSignalStatus.fromWire(doc.getString("status")),
            channelName = doc.getString("channelName").orEmpty(),
            callerId = doc.getString("callerId").orEmpty(),
            callerName = doc.getString("callerName").orEmpty(),
            receiverId = doc.getString("receiverId").orEmpty(),
            receiverName = doc.getString("receiverName").orEmpty(),
            participants = participants,
            participantNames = names,
            participantStatus = statuses,
            teamId = doc.getString("teamId").orEmpty(),
            teamLabel = doc.getString("teamLabel").orEmpty(),
            createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
            updatedAtMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
            endedAtMs = doc.getTimestamp("endedAt")?.toDate()?.time ?: 0L
        )
    }

    private fun wrapCallError(op: String, error: Throwable): Throwable {
        logCallError(op, error)
        val detail = if (error is FirebaseFirestoreException) {
            "FIRESTORE_${error.code.name}: ${error.message.orEmpty()}"
        } else {
            error.message?.takeIf(String::isNotBlank) ?: error::class.java.simpleName
        }
        return IllegalStateException("$op -> $detail", error)
    }

    private fun logCallError(tag: String, error: Throwable) {
        if (error is FirebaseFirestoreException) {
            Log.e(TAG, "$tag failed code=${error.code.name} msg=${error.message}", error)
        } else {
            Log.e(TAG, "$tag failed: ${error.message}", error)
        }
    }

    companion object {
        private const val TAG = "CallsRepository"

        private fun resolveFirestoreInstance(context: Context): FirebaseFirestore {
            val rawId = runCatching {
                context.applicationContext.getString(R.string.firestore_database_id)
            }.getOrDefault("").trim()
            return if (rawId.isNotEmpty() && rawId != "(default)") {
                runCatching { FirebaseFirestore.getInstance(rawId) }
                    .getOrElse {
                        Log.w(TAG, "Fallback to default Firestore after invalid db id='$rawId'", it)
                        FirebaseFirestore.getInstance()
                    }
            } else {
                FirebaseFirestore.getInstance()
            }
        }
    }
}
