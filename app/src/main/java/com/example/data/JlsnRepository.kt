package com.example.data

import android.content.Context
import com.example.R
import com.example.localization.AppLanguage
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
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class JlsnRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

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

    fun observePosts(): Flow<List<Post>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, "posts")
        )
    }

    fun observeStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, "stories")
        )
    }

    fun observeAthletes(): Flow<List<AthleteProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AthleteProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logAndRethrow(uid, OperationType.LIST, "users")
        )
    }

    fun observeEvents(): Flow<List<ClubEvent>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("events")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClubEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, "events")
        )
    }

    fun observeComments(postId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeLikedPostIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/likes"
        emitAll(
            db.collection("users").document(userId).collection("likes")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeSavedPostIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/saved"
        emitAll(
            db.collection("users").document(userId).collection("saved")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/following"
        emitAll(
            db.collection("users").document(userId).collection("following")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun isEligibleCoachEmail(): Boolean =
        SuperAdminPolicy.isSuperAdminUser(auth.currentUser)

    fun observeCoaches(): Flow<List<CoachVerification>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("coaches")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CoachVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, "coaches")
        )
    }

    fun observeMyCoachPrivateVerification(userId: String): Flow<CoachPrivateVerification?> = flow {
        val path = "coaches/$userId/private/verification"
        emitAll(
            db.collection("coaches").document(userId)
                .collection("private").document("verification")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CoachPrivateVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeAnnouncements(): Flow<List<CoachAnnouncement>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("announcements")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CoachAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<CoachAnnouncement> { it.pinned }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logAndRethrow(uid, OperationType.LIST, "announcements")
        )
    }

    fun observeSavedFolders(userId: String): Flow<List<SavedFolder>> = flow {
        val path = "users/$userId/saved_folders"
        emitAll(
            db.collection("users").document(userId).collection("saved_folders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedFolder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeSavedFolderMap(userId: String): Flow<Map<String, String>> = flow {
        val path = "users/$userId/saved"
        emitAll(
            db.collection("users").document(userId).collection("saved")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        val folderId = doc.getString("folderId")
                        if (!folderId.isNullOrBlank()) doc.id to folderId else null
                    }.toMap()
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeTeamChat(): Flow<List<TeamChatMessage>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("team_chat")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeamChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, "team_chat")
        )
    }

    fun observeMyJoinRequest(userId: String): Flow<JoinRequest?> = flow {
        val path = "join_requests/$userId"
        emitAll(
            db.collection("join_requests").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeJoinRequests(): Flow<List<JoinRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("join_requests")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<JoinRequest> { if (it.status == "PENDING") 0 else 1 }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logAndRethrow(uid, OperationType.LIST, "join_requests")
        )
    }

    fun observeTrainingPlans(): Flow<List<TrainingPlan>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("training_plans")
                .whereEqualTo("team", TEAM_JLSN)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TrainingPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, "training_plans")
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .map { parseConversation(it) }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(userId, OperationType.LIST, "conversations")
        )
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<DirectMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .map { parseDirectMessage(it) }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    /**
     * Manual snapshot coercion prevents deserialization crashes when Firestore documents hold
     * mixed types (e.g. `viewLimit` written as Int `1`/`2` or String `"forever"`, or `seenAt` maps).
     */
    private fun parseConversation(doc: DocumentSnapshot): Conversation {
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val participantUids = (doc.get("participantUids") as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()
        val participantNames = (doc.get("participantNames") as? Map<*, *>)
            ?.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                val vs = v as? String ?: return@mapNotNull null
                ks to vs
            }?.toMap().orEmpty()
        val lastReadAt = (doc.get("lastReadAt") as? Map<*, *>)
            ?.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                ks to (v as? Timestamp)
            }?.toMap().orEmpty()
        val lastSeenAt = (doc.get("lastSeenAt") as? Map<*, *>)
            ?.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                ks to (v as? Timestamp)
            }?.toMap().orEmpty()
        return Conversation(
            id = doc.id,
            team = doc.getString("team") ?: TEAM_JLSN,
            participantUids = participantUids,
            participantNames = participantNames,
            lastMessage = doc.getString("lastMessage").orEmpty(),
            lastSenderUid = doc.getString("lastSenderUid").orEmpty(),
            lastReadAt = lastReadAt,
            lastSeenAt = lastSeenAt,
            createdAt = doc.getTimestamp("createdAt", est),
            updatedAt = doc.getTimestamp("updatedAt", est)
        )
    }

    private fun parseDirectMessage(doc: DocumentSnapshot): DirectMessage {
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        val rawViewLimit = doc.get("viewLimit")
        val normalizedViewLimit = when (rawViewLimit) {
            is Number -> when (rawViewLimit.toInt()) {
                1 -> "1"
                2 -> "2"
                else -> "forever"
            }
            is String -> when (rawViewLimit.trim().lowercase()) {
                "1" -> "1"
                "2" -> "2"
                else -> "forever"
            }
            else -> "forever"
        }
        val viewedByMap = when (val raw = doc.get("viewedBy")) {
            is Map<*, *> -> raw.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                val count = when (v) {
                    is Number -> v.toInt()
                    is Boolean -> if (v) 1 else 0
                    else -> 0
                }
                ks to count
            }.toMap()
            is List<*> -> raw.mapNotNull { it as? String }.associateWith { 1 }
            else -> emptyMap()
        }
        val seenByMap = (doc.get("seenBy") as? Map<*, *>)
            ?.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                val seen = v as? Boolean ?: return@mapNotNull null
                ks to seen
            }?.toMap().orEmpty()
        val seenAtMap = (doc.get("seenAt") as? Map<*, *>)
            ?.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                ks to (v as? Timestamp)
            }?.toMap().orEmpty()
        val seenByUids = (doc.get("seenByUids") as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()
        val participantUids = (doc.get("participantUids") as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()
        return DirectMessage(
            id = doc.id,
            conversationId = doc.getString("conversationId").orEmpty(),
            participantUids = participantUids,
            senderUid = doc.getString("senderUid").orEmpty(),
            senderName = doc.getString("senderName").orEmpty(),
            text = doc.getString("text").orEmpty(),
            fontStyle = doc.getString("fontStyle"),
            type = doc.getString("type") ?: "text",
            reelId = doc.getString("reelId"),
            videoUrl = doc.getString("videoUrl"),
            thumbnailUrl = doc.getString("thumbnailUrl"),
            reelCaption = doc.getString("reelCaption"),
            reelAuthorName = doc.getString("reelAuthorName"),
            audioUrl = doc.getString("audioUrl"),
            duration = (doc.get("duration") as? Number)?.toInt() ?: 0,
            imageUrl = doc.getString("imageUrl"),
            storagePath = doc.getString("storagePath"),
            viewLimit = normalizedViewLimit,
            viewedBy = viewedByMap,
            seenByUids = seenByUids,
            seenBy = seenByMap,
            seenAt = seenAtMap,
            deletedForEveryone = doc.getBoolean("deletedForEveryone") == true,
            deletedBy = doc.getString("deletedBy"),
            deletedAt = doc.getTimestamp("deletedAt", est),
            createdAt = doc.getTimestamp("createdAt", est)
        )
    }

    suspend fun ensureAthleteProfile(
        language: AppLanguage,
        signupMeta: PendingSignupMeta? = null
    ): Result<Unit> {
        val user = FirebaseAuth.getInstance().currentUser
            ?: return Result.failure(IllegalStateException("Not signed in (currentUser is null)"))
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        val privateRef = docRef.collection("private").document("info")
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val chosenHandle = normalizeUsername(signupMeta?.rawUsername.orEmpty())
                    .takeIf { isValidNormalizedUsername(it) }
                    ?: normalizeUsername(user.email?.substringBefore('@').orEmpty())
                        .takeIf { isValidNormalizedUsername(it) }
                    ?: "user_${uid.filter { it.isLetterOrDigit() }.take(8).lowercase()}"
                val cleanName = user.displayName?.trim()
                    ?.takeIf { it.isNotBlank() && !it.contains("@") }
                    ?.take(60)
                    ?: chosenHandle

                val profilePayload = mutableMapOf<String, Any>(
                    "team" to TEAM_JLSN,
                    "userId" to uid,
                    "displayName" to cleanName,
                    "handle" to chosenHandle,
                    "bio" to "",
                    "specialty" to "",
                    "avatarPreset" to "flame",
                    // RBAC & VIP defaults — enforced server-side in firestore.rules create rule
                    "role" to JlsnRole.MEMBER.key,
                    "blueBadge" to false,
                    "isVerified" to false,
                    "verifiedBadge" to false,
                    "profileVerificationStatus" to ProfileVerificationStatus.UNVERIFIED.key,
                    "featureOverrides" to emptyMap<String, Boolean>(),
                    "vipStatus" to VipStatus.NONE.key,
                    "postsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.email?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }?.let {
                    profilePayload["email"] = it
                }
                signupMeta?.gender?.let { profilePayload["gender"] = it.key }
                val validBirthIso = signupMeta?.birthDate?.takeIf { parseBirthDateIso(it) != null }
                if (validBirthIso != null) {
                    profilePayload["birthDate"] = validBirthIso
                    val parsedYear = parseBirthDateIso(validBirthIso)?.first
                    if (parsedYear != null) {
                        profilePayload["birthYear"] = parsedYear
                        computeSportsAgeGroupFromDate(validBirthIso, parsedYear)?.let {
                            profilePayload["ageGroup"] = it
                        }
                    }
                } else if (signupMeta?.birthYear != null && isValidBirthYear(signupMeta.birthYear)) {
                    profilePayload["birthYear"] = signupMeta.birthYear
                    computeSportsAgeGroup(signupMeta.birthYear)?.let {
                        profilePayload["ageGroup"] = it
                    }
                }
                try {
                    docRef.set(profilePayload).await()
                } catch (createErr: com.google.firebase.firestore.FirebaseFirestoreException) {
                    // Fallback if deployed firestore.rules doesn't yet whitelist birthDate/birthYear/ageGroup
                    if (createErr.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        android.util.Log.w(
                            "JlsnRepository",
                            "Create on ${docRef.path} denied with extended fields (${createErr.message}); retrying core fields"
                        )
                        profilePayload.remove("birthDate")
                        profilePayload.remove("birthYear")
                        profilePayload.remove("ageGroup")
                        docRef.set(profilePayload).await()
                    } else {
                        throw createErr
                    }
                }
            }

            val privatePayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "language" to language.code,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            user.email?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }?.let {
                privatePayload["email"] = it
            }
            val privSnap = privateRef.get().await()
            if (!privSnap.exists()) {
                privateRef.set(privatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(IllegalStateException("Firestore ${e.code.name} at ${docRef.path}: ${e.localizedMessage ?: e.message}", e))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(IllegalStateException("Failed saving ${docRef.path}: ${e.localizedMessage ?: e::class.java.simpleName}", e))
        }
    }

    suspend fun syncLanguagePreference(language: AppLanguage): Result<Unit> {
        return try {
            val uid = requireUserId()
            val privateRef = db.collection("users").document(uid).collection("private").document("info")
            val snap = privateRef.get().await()
            if (snap.exists()) {
                privateRef.update(
                    mapOf(
                        "language" to language.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "language" to language.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/info")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        specialty: String,
        avatarPreset: String,
        avatarBase64: String?,
        best100m: String,
        best200m: String,
        best400m: String,
        bestLongJump: String,
        gender: AthleteGender? = null,
        birthDate: String? = null
    ): Result<Unit> {
        val currentUser = FirebaseAuth.getInstance().currentUser
            ?: return Result.failure(IllegalStateException("PERMISSION_DENIED: no authenticated user (auth.currentUser == null)"))
        val uid = currentUser.uid
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        return try {
            val normalizedHandle = normalizeUsername(handle)
            if (!isValidNormalizedUsername(normalizedHandle)) {
                return Result.failure(IllegalArgumentException(USERNAME_ERROR_INVALID))
            }
            val safeName = displayName.trim().ifBlank { normalizedHandle }.take(60)
            // Send ONLY owner-editable fields whitelisted by firestore.rules (no role, badges, VIP, postsCount, userId, team, createdAt).
            // Optional "training sport" is persisted into the whitelisted `specialty` field (<= 40 chars);
            // mirror to a dedicated `trainingSport` field when deployed rules whitelist it.
            val payload = mutableMapOf<String, Any>(
                "displayName" to safeName,
                "handle" to normalizedHandle,
                "bio" to bio.trim().take(220),
                "specialty" to specialty.trim().take(40),
                "avatarPreset" to avatarPreset.take(30),
                "best100m" to best100m.trim().take(20),
                "best200m" to best200m.trim().take(20),
                "best400m" to best400m.trim().take(20),
                "bestLongJump" to bestLongJump.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (gender != null) {
                payload["gender"] = gender.key
            }
            val parsedBirth = parseBirthDateIso(birthDate)
            if (parsedBirth != null && !birthDate.isNullOrBlank()) {
                payload["birthDate"] = birthDate.trim()
                payload["birthYear"] = parsedBirth.first
                computeSportsAgeGroupFromDate(birthDate, parsedBirth.first)?.let {
                    payload["ageGroup"] = it
                }
            }
            if (!avatarBase64.isNullOrBlank() && avatarBase64.length <= 420_000) {
                payload["avatarBase64"] = avatarBase64
            }

            // Write directly to users/{currentUid} first so a missing /usernames rule never blocks saving the user's profile.
            try {
                docRef.update(payload).await()
            } catch (updateErr: com.google.firebase.firestore.FirebaseFirestoreException) {
                when (updateErr.code) {
                    com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND -> {
                        val createDoc = payload.toMutableMap().apply {
                            put("team", TEAM_JLSN)
                            put("userId", uid)
                            put("postsCount", 0L)
                            put("createdAt", FieldValue.serverTimestamp())
                        }
                        currentUser.email?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }?.let {
                            createDoc["email"] = it
                        }
                        docRef.set(createDoc).await()
                    }
                    com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                        if (payload.containsKey("birthDate") || payload.containsKey("birthYear") || payload.containsKey("ageGroup")) {
                            val coreOnly = payload.toMutableMap().apply {
                                remove("birthDate")
                                remove("birthYear")
                                remove("ageGroup")
                            }
                            try {
                                docRef.update(coreOnly).await()
                                return Result.failure(
                                    IllegalStateException(
                                        "PERMISSION_DENIED at $path for birthDate/birthYear/ageGroup — deploy updated firestore.rules (other fields saved)."
                                    )
                                )
                            } catch (inner: Exception) {
                                throw updateErr
                            }
                        } else {
                            throw updateErr
                        }
                    }
                    else -> throw updateErr
                }
            }

            // Best-effort atomic reservation in usernames/{normalizedHandle} (does not block profile save if rule isn't deployed yet).
            try {
                UsernameRegistry.reserveUsernameAtomic(
                    db = db,
                    uid = uid,
                    newRawUsername = normalizedHandle,
                    profilePatch = emptyMap(),
                    useSetMergeForUser = true
                )
            } catch (reserveErr: Exception) {
                android.util.Log.w(
                    "JlsnRepository",
                    "Optional username index reserve skipped for usernames/$normalizedHandle: ${reserveErr.localizedMessage}"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(
                IllegalStateException(
                    "Firestore ${e.code.name} at $path: ${e.localizedMessage ?: e.message}",
                    e
                )
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(
                IllegalStateException(
                    "Failed updating $path: ${e.localizedMessage ?: e::class.java.simpleName}",
                    e
                )
            )
        }
    }

    suspend fun confirmIdentity(gender: AthleteGender): Result<Unit> {
        var path = "users/identity"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "gender" to gender.key,
                    "identityConfirmed" to true,
                    "identityConfirmedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateAvatar(avatarBase64: String): Result<Unit> {
        var path = "users/avatar"
        return try {
            val uid = requireUserId()
            require(avatarBase64.isNotBlank() && avatarBase64.length <= 420_000) {
                "Avatar image exceeds size limit"
            }
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "avatarBase64" to avatarBase64,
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

    suspend fun createPost(
        author: AthleteProfile,
        caption: String,
        discipline: TrackDiscipline,
        location: String,
        statLabel: String,
        mediaPreset: String,
        photoBase64: String?,
        profileOnly: Boolean = false
    ): Result<Unit> {
        var path = "posts"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document()
            path = postRef.path
            val payload = mutableMapOf<String, Any>(
                "team" to TEAM_JLSN,
                "authorUid" to uid,
                "authorName" to author.displayName.ifBlank { "JLSN Athlete" }.take(60),
                "authorHandle" to author.handle.ifBlank { "jlsn_athlete" }.take(32),
                "authorAvatarPreset" to author.avatarPreset.ifBlank { "flame" }.take(30),
                "authorSpecialty" to author.specialty.ifBlank { TrackDiscipline.SPRINT.key }.take(40),
                "caption" to caption.trim().take(600),
                "discipline" to discipline.key,
                "location" to location.trim().take(80),
                "mediaPreset" to when {
                    !photoBase64.isNullOrBlank() -> ImageUtils.PRESET_CUSTOM
                    mediaPreset.isNotBlank() && !ImageUtils.isLegacyTrackPresetMedia(mediaPreset, photoBase64) -> mediaPreset.take(30)
                    else -> ImageUtils.PRESET_TEXT_ONLY
                },
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "profileOnly" to profileOnly,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanStat = statLabel.trim().take(40)
            if (cleanStat.isNotBlank()) {
                payload["statLabel"] = cleanStat
            }
            if (!photoBase64.isNullOrBlank() && photoBase64.length <= 450_000) {
                payload["photoBase64"] = photoBase64
            }

            val userRef = db.collection("users").document(uid)
            val batch = db.batch()
            batch.set(postRef, payload)
            batch.update(
                userRef,
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(post: Post, currentPostsCount: Long): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            require(post.id.isNotBlank()) { "Post ID required" }
            val postRef = db.collection("posts").document(post.id)
            val userRef = db.collection("users").document(uid)
            val batch = db.batch()
            batch.delete(postRef)
            if (post.authorUid == uid && currentPostsCount > 0L) {
                batch.update(
                    userRef,
                    mapOf(
                        "postsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(post: Post, currentlyLiked: Boolean): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            require(post.id.isNotBlank()) { "Post ID required" }
            val likeRef = db.collection("users").document(uid).collection("likes").document(post.id)
            val postRef = db.collection("posts").document(post.id)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                if (post.likesCount > 0L) {
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSave(postId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/saved/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID required" }
            val ref = db.collection("users").document(uid).collection("saved").document(postId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(postId: String, author: AthleteProfile, text: String): Result<Unit> {
        val path = "posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(300)
            require(cleanText.isNotBlank()) { "Comment cannot be empty" }
            val commentRef = db.collection("posts").document(postId).collection("comments").document()
            val postRef = db.collection("posts").document(postId)
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "team" to TEAM_JLSN,
                    "postId" to postId,
                    "authorUid" to uid,
                    "authorName" to author.displayName.ifBlank { "JLSN Athlete" }.take(60),
                    "authorHandle" to author.handle.ifBlank { "jlsn_athlete" }.take(32),
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(post: Post, comment: Comment): Result<Unit> {
        val path = "posts/${post.id}/comments/${comment.id}"
        return try {
            requireUserId()
            val commentRef = db.collection("posts").document(post.id).collection("comments").document(comment.id)
            val postRef = db.collection("posts").document(post.id)
            val batch = db.batch()
            batch.delete(commentRef)
            if (post.commentsCount > 0L) {
                batch.update(
                    postRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinPost(postId: String, pinned: Boolean): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            db.collection("posts").document(postId)
                .update(mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        author: AthleteProfile,
        caption: String,
        discipline: TrackDiscipline,
        mediaPreset: String,
        photoBase64: String?,
        durationHours: Int = 24,
        priorityBoost: Boolean = false,
        highlightsOnly: Boolean = false,
        audienceUids: List<String> = emptyList(),
        fontStyle: String = "DEFAULT",
        watchAlertUid: String? = null
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val ref = db.collection("stories").document()
            path = ref.path
            val safeDuration = if (durationHours in listOf(24, 48, 72)) durationHours else 24
            val payload = mutableMapOf<String, Any>(
                "team" to TEAM_JLSN,
                "authorUid" to uid,
                "authorName" to author.displayName.ifBlank { "JLSN Athlete" }.take(60),
                "authorAvatarPreset" to author.avatarPreset.ifBlank { "flame" }.take(30),
                "caption" to caption.trim().take(180),
                "discipline" to discipline.key,
                "mediaPreset" to when {
                    !photoBase64.isNullOrBlank() -> ImageUtils.PRESET_CUSTOM
                    mediaPreset.isNotBlank() && !ImageUtils.isLegacyTrackPresetMedia(mediaPreset, photoBase64) -> mediaPreset.take(30)
                    else -> ImageUtils.PRESET_TEXT_ONLY
                },
                "likesCount" to 0L,
                "durationHours" to safeDuration,
                "priorityBoost" to priorityBoost,
                "highlightsOnly" to highlightsOnly,
                "audienceUids" to audienceUids.distinct().take(100),
                "fontStyle" to fontStyle.take(30),
                "superLikesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!watchAlertUid.isNullOrBlank()) {
                payload["watchAlertUid"] = watchAlertUid.trim().take(128)
            }
            if (!photoBase64.isNullOrBlank() && photoBase64.length <= 450_000) {
                payload["photoBase64"] = photoBase64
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

    suspend fun likeStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId)
                .update(mapOf("likesCount" to FieldValue.increment(1L)))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun superLikeStory(storyId: String, increment: Boolean): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId)
                .update(mapOf("superLikesCount" to FieldValue.increment(if (increment) 1L else -1L)))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Records a story view with exact server timestamp & rewatch count.
     * Strictly skips writing when Ghost Story View is enabled by the viewer.
     */
    suspend fun recordStoryView(
        storyId: String,
        viewer: AthleteProfile,
        isGhostMode: Boolean,
        superLiked: Boolean = false
    ): Result<Unit> {
        if (isGhostMode) return Result.success(Unit)
        val path = "stories/$storyId/viewers"
        return try {
            val uid = requireUserId()
            val viewerRef = db.collection("stories").document(storyId).collection("viewers").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(viewerRef)
                val prevCount = snap.getLong("rewatchCount") ?: 0L
                val prevSuper = snap.getBoolean("superLiked") ?: false
                val payload = mutableMapOf<String, Any>(
                    "viewerUid" to uid,
                    "username" to viewer.handle.ifBlank { "jlsn_user" }.take(40),
                    "fullName" to viewer.displayName.ifBlank { "JLSN Athlete" }.take(80),
                    "rewatchCount" to (prevCount + 1L).coerceAtMost(10_000L),
                    "superLiked" to (prevSuper || superLiked),
                    "watchedAt" to FieldValue.serverTimestamp()
                )
                tx.set(viewerRef, payload)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeStoryViewers(storyId: String): kotlinx.coroutines.flow.Flow<List<StoryViewerEntry>> =
        kotlinx.coroutines.flow.callbackFlow {
            val reg = db.collection("stories").document(storyId).collection("viewers")
                .limit(100)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    val list = snap?.documents?.mapNotNull { it.toObject(StoryViewerEntry::class.java) }.orEmpty()
                        .sortedByDescending { it.watchedAt?.toDate()?.time ?: 0L }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(targetUid: String, currentlyFollowing: Boolean): Result<Unit> {
        var path = "users/following/$targetUid"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid) { "Cannot follow yourself" }
            val ref = db.collection("users").document(uid).collection("following").document(targetUid)
            path = ref.path
            if (currentlyFollowing) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "followerUid" to uid,
                        "targetUid" to targetUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createEvent(
        creator: AthleteProfile,
        title: String,
        discipline: TrackDiscipline,
        location: String,
        dateLabel: String,
        notes: String
    ): Result<Unit> {
        var path = "events"
        return try {
            val uid = requireUserId()
            val ref = db.collection("events").document()
            path = ref.path
            ref.set(
                mapOf(
                    "team" to TEAM_JLSN,
                    "creatorUid" to uid,
                    "creatorName" to creator.displayName.ifBlank { "JLSN Coach" }.take(60),
                    "title" to title.trim().take(80),
                    "discipline" to discipline.key,
                    "location" to location.trim().take(80),
                    "dateLabel" to dateLabel.trim().take(40),
                    "notes" to notes.trim().take(260),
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

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        val path = "events/$eventId"
        return try {
            requireUserId()
            db.collection("events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterMoments(author: AthleteProfile, language: AppLanguage): Result<Unit> {
        // Legacy built-in track preset seeding removed permanently — feeds rely strictly on real user media.
        return Result.success(Unit)
    }

    @Suppress("unused")
    private suspend fun legacySeedStarterMomentsDisabled(author: AthleteProfile, language: AppLanguage): Result<Unit> {
        return try {
            val uid = requireUserId()
            ensureAthleteProfile(language)
            val batch = db.batch()
            val userRef = db.collection("users").document(uid)

            val starterPosts = when (language) {
                AppLanguage.AR -> listOf(
                    Triple(
                        "انطلاقات صباحية نارية مع فريق JLSN! تركيز كامل على ردّة الفعل.",
                        TrackDiscipline.SPRINT,
                        Triple("ملعب JLSN الرئيسي", "100م • 10.84ث", ImageUtils.PRESET_SPRINT)
                    ),
                    Triple(
                        "إيقاع الحواجز الثلاثية في الحصة المسائية. ثبات وانسجام عالٍ!",
                        TrackDiscipline.HURDLES,
                        Triple("مضمار الجري الشرقي", "110م ح • 14.12ث", ImageUtils.PRESET_HURDLES)
                    ),
                    Triple(
                        "تسليم العصا المثالي في تمرين التتابع 4×100م — روح واحدة، فريق واحد!",
                        TrackDiscipline.RELAY,
                        Triple("مضمار التتابع", "4×100م • 41.20ث", ImageUtils.PRESET_RELAY)
                    )
                )
                AppLanguage.FR -> listOf(
                    Triple(
                        "Départs explosifs ce matin avec la team JLSN ! Focus réaction.",
                        TrackDiscipline.SPRINT,
                        Triple("Stade Principal JLSN", "100m • 10.84s", ImageUtils.PRESET_SPRINT)
                    ),
                    Triple(
                        "Travail de rythme sur les haies en séance du soir. Belle fluidité !",
                        TrackDiscipline.HURDLES,
                        Triple("Piste Est", "110m H • 14.12s", ImageUtils.PRESET_HURDLES)
                    ),
                    Triple(
                        "Passage de témoin parfait au relais 4×100m — une seule équipe !",
                        TrackDiscipline.RELAY,
                        Triple("Zone de Relais", "4×100m • 41.20s", ImageUtils.PRESET_RELAY)
                    )
                )
                AppLanguage.EN -> listOf(
                    Triple(
                        "Explosive morning block starts with Team JLSN! All focus on drive phase.",
                        TrackDiscipline.SPRINT,
                        Triple("JLSN Main Stadium", "100m • 10.84s", ImageUtils.PRESET_SPRINT)
                    ),
                    Triple(
                        "Evening hurdle rhythm session on lane 4. Crisp clearance all round!",
                        TrackDiscipline.HURDLES,
                        Triple("East Track", "110mH • 14.12s", ImageUtils.PRESET_HURDLES)
                    ),
                    Triple(
                        "Clean golden baton exchange in 4×100m relay prep. One club, one pace!",
                        TrackDiscipline.RELAY,
                        Triple("Relay Zone", "4×100m • 41.20s", ImageUtils.PRESET_RELAY)
                    )
                )
            }

            starterPosts.forEach { (caption, discipline, meta) ->
                val ref = db.collection("posts").document()
                batch.set(
                    ref,
                    mapOf(
                        "team" to TEAM_JLSN,
                        "authorUid" to uid,
                        "authorName" to author.displayName.ifBlank { "JLSN Athlete" }.take(60),
                        "authorHandle" to author.handle.ifBlank { "jlsn_athlete" }.take(32),
                        "authorAvatarPreset" to author.avatarPreset.ifBlank { "flame" }.take(30),
                        "authorSpecialty" to author.specialty.ifBlank { TrackDiscipline.SPRINT.key }.take(40),
                        "caption" to caption,
                        "discipline" to discipline.key,
                        "location" to meta.first,
                        "statLabel" to meta.second,
                        "mediaPreset" to meta.third,
                        "likesCount" to 0L,
                        "commentsCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val storyRef = db.collection("stories").document()
            batch.set(
                storyRef,
                mapOf(
                    "team" to TEAM_JLSN,
                    "authorUid" to uid,
                    "authorName" to author.displayName.ifBlank { "JLSN" }.take(60),
                    "authorAvatarPreset" to author.avatarPreset.ifBlank { "flame" }.take(30),
                    "caption" to when (language) {
                        AppLanguage.AR -> "أجواء المساء في مضمار JLSN"
                        AppLanguage.FR -> "Soirée sous les projecteurs JLSN"
                        AppLanguage.EN -> "Dusk lights over the JLSN track"
                    },
                    "discipline" to TrackDiscipline.TRAINING.key,
                    "mediaPreset" to ImageUtils.PRESET_STADIUM,
                    "likesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val eventRef = db.collection("events").document()
            batch.set(
                eventRef,
                mapOf(
                    "team" to TEAM_JLSN,
                    "creatorUid" to uid,
                    "creatorName" to author.displayName.ifBlank { "JLSN Coach" }.take(60),
                    "title" to when (language) {
                        AppLanguage.AR -> "حصة السرعة والتتابع الجماعية"
                        AppLanguage.FR -> "Séance Vitesse & Relais 4×100m"
                        AppLanguage.EN -> "Team Speed & 4×100m Relay Session"
                    },
                    "discipline" to TrackDiscipline.RELAY.key,
                    "location" to when (language) {
                        AppLanguage.AR -> "ملعب JLSN الرئيسي"
                        else -> "JLSN Main Track"
                    },
                    "dateLabel" to when (language) {
                        AppLanguage.AR -> "السبت 17:30"
                        AppLanguage.FR -> "Sam 17:30"
                        AppLanguage.EN -> "Sat 17:30"
                    },
                    "notes" to when (language) {
                        AppLanguage.AR -> "إحضار أحذية المسامير وكمية كافية من الماء."
                        AppLanguage.FR -> "Apportez vos pointes et de l'eau."
                        AppLanguage.EN -> "Bring spikes, water, and warm-up gear."
                    },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.update(
                userRef,
                mapOf(
                    "postsCount" to FieldValue.increment(starterPosts.size.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "posts")
            Result.failure(e)
        }
    }

    // --- Coach One-Time Verification & Coach-Only Features ---

    suspend fun verifyAsCoach(
        coachTitle: String,
        licenseId: String,
        coachPhotoBase64: String,
        nationalIdPhotoBase64: String
    ): Result<Unit> {
        var path = "coaches"
        return try {
            val uid = requireUserId()
            val cleanTitle = coachTitle.trim().take(60)
            val cleanLicense = licenseId.trim().take(40)
            require(cleanTitle.length >= 2) { "Coach title required" }
            require(cleanLicense.isNotBlank()) { "License ID required" }
            require(coachPhotoBase64.length in 16..340_000) { "Valid coach portrait photo required" }
            require(nationalIdPhotoBase64.length in 16..460_000) { "Valid national ID card photo required" }

            val coachRef = db.collection("coaches").document(uid)
            val privateRef = coachRef.collection("private").document("verification")
            path = coachRef.path

            // TODO(backend-storage): For production hardening, upload portrait and national ID
            // images directly to an encrypted private Cloud Storage bucket
            // (`coach_verifications/{uid}/portrait.jpg` and `national_id.jpg`) instead of
            // Firestore Base64 fields, enforcing Storage Security Rules / server-side RBAC
            // (request.auth.uid == uid for write; custom-claim admin reviewer only for read).
            // Schedule a server-side Cloud Function or Storage lifecycle rule to purge raw
            // ID files automatically after verification review concludes while retaining only
            // the public coach certification status metadata.
            val batch = db.batch()
            batch.set(
                coachRef,
                mapOf(
                    "team" to TEAM_JLSN,
                    "userId" to uid,
                    "coachTitle" to cleanTitle,
                    "licenseId" to cleanLicense,
                    "certifiedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                privateRef,
                mapOf(
                    "userId" to uid,
                    "coachPhotoBase64" to coachPhotoBase64,
                    "nationalIdPhotoBase64" to nationalIdPhotoBase64,
                    "submittedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCoachPrivateVerification(
        coachPhotoBase64: String,
        nationalIdPhotoBase64: String
    ): Result<Unit> {
        var path = "coaches/private/verification"
        return try {
            val uid = requireUserId()
            require(coachPhotoBase64.length in 16..340_000) { "Valid coach portrait photo required" }
            require(nationalIdPhotoBase64.length in 16..650_000) { "Valid national ID card photo required" }
            val privateRef = db.collection("coaches").document(uid)
                .collection("private").document("verification")
            path = privateRef.path
            privateRef.set(
                mapOf(
                    "userId" to uid,
                    "coachPhotoBase64" to coachPhotoBase64,
                    "nationalIdPhotoBase64" to nationalIdPhotoBase64,
                    "submittedAt" to FieldValue.serverTimestamp()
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

    /**
     * Deletes private identity verification images after review completes.
     * Restricted in `/firestore.rules` strictly to document owner or verified `jlns-admin`.
     */
    suspend fun deleteCoachPrivateVerification(targetUid: String): Result<Unit> {
        var path = "coaches/$targetUid/private/verification"
        return try {
            val uid = requireUserId()
            val ownerUid = targetUid.ifBlank { uid }
            val privateRef = db.collection("coaches").document(ownerUid)
                .collection("private").document("verification")
            path = privateRef.path
            privateRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createAnnouncement(
        coach: AthleteProfile,
        title: String,
        body: String,
        priority: String
    ): Result<Unit> {
        var path = "announcements"
        return try {
            val uid = requireUserId()
            val ref = db.collection("announcements").document()
            path = ref.path
            val safePriority = if (priority == "URGENT") "URGENT" else "NORMAL"
            ref.set(
                mapOf(
                    "team" to TEAM_JLSN,
                    "authorUid" to uid,
                    "authorName" to coach.displayName.ifBlank { "JLSN Coach" }.take(60),
                    "title" to title.trim().take(80),
                    "body" to body.trim().take(500),
                    "priority" to safePriority,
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

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createTrainingPlan(
        coach: AthleteProfile,
        title: String,
        discipline: TrackDiscipline,
        targetLabel: String,
        workoutDetails: String
    ): Result<Unit> {
        var path = "training_plans"
        return try {
            val uid = requireUserId()
            val ref = db.collection("training_plans").document()
            path = ref.path
            ref.set(
                mapOf(
                    "team" to TEAM_JLSN,
                    "coachUid" to uid,
                    "coachName" to coach.displayName.ifBlank { "JLSN Coach" }.take(60),
                    "title" to title.trim().take(80),
                    "discipline" to discipline.key,
                    "targetLabel" to targetLabel.trim().take(60),
                    "workoutDetails" to workoutDetails.trim().take(600),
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

    suspend fun deleteTrainingPlan(planId: String): Result<Unit> {
        val path = "training_plans/$planId"
        return try {
            requireUserId()
            db.collection("training_plans").document(planId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun coachUpdateAthletePb(
        targetUid: String,
        best100m: String,
        best200m: String,
        best400m: String,
        bestLongJump: String
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "best100m" to best100m.trim().take(20),
                    "best200m" to best200m.trim().take(20),
                    "best400m" to best400m.trim().take(20),
                    "bestLongJump" to bestLongJump.trim().take(20),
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

    // --- Direct Messages (1-on-1 Participant-Isolated) ---

    suspend fun sendDirectMessage(
        otherUid: String,
        otherName: String,
        myProfile: AthleteProfile,
        text: String,
        conversationKnownToExist: Boolean,
        fontStyle: String? = null,
        replyTo: MessageReplyRef? = null
    ): Result<Unit> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(otherUid.isNotBlank() && otherUid != uid) { "Invalid recipient" }
            // Security: mirror server protection — block non-admin direct messages to jlns-admin.
            if (uid != SuperAdminPolicy.SUPER_ADMIN_UID && otherUid == SuperAdminPolicy.SUPER_ADMIN_UID) {
                error("ADMIN_PROTECTED_NO_DM")
            }
            val rawBody = text.trim()
            require(rawBody.isNotBlank()) { "Message cannot be empty" }
            val cleanText = ReplyMessageCodec.encode(replyTo, rawBody, maxTotalLength = 600)
            // Enforce hard 60-second ceiling for encoded voice messages BEFORE write/upload.
            if (rawBody.startsWith("[JLNS_VOICE:")) {
                val parsedDuration = VoiceNotePolicy.parseVoiceDurationSec(rawBody)
                require(parsedDuration != null && VoiceNotePolicy.isDurationAllowed(parsedDuration)) {
                    "VOICE_DURATION_EXCEEDS_60S"
                }
            }

            val conversationId = conversationIdFor(uid, otherUid)
            val sortedUids = listOf(uid, otherUid).sorted()
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val myName = myProfile.displayName.ifBlank { "JLSN Athlete" }.take(60)
            val safeOtherName = otherName.ifBlank { "JLSN Athlete" }.take(60)
            val participantNames = mapOf(uid to myName, otherUid to safeOtherName)
            val messagePayload = mutableMapOf<String, Any>(
                "conversationId" to conversationId,
                "participantUids" to sortedUids,
                "senderUid" to uid,
                "senderName" to myName,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!fontStyle.isNullOrBlank() && fontStyle != "DEFAULT") {
                messagePayload["fontStyle"] = fontStyle.take(30)
            }
            // Keep conversation preview clean without the reply header token.
            val lastMsgPreview = rawBody.take(300)

            suspend fun writeCreateBatch() {
                val batch = db.batch()
                batch.set(
                    convRef,
                    mapOf(
                        "team" to TEAM_JLSN,
                        "participantUids" to sortedUids,
                        "participantNames" to participantNames,
                        "lastMessage" to lastMsgPreview,
                        "lastSenderUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(msgRef, messagePayload)
                batch.commit().await()
            }

            suspend fun writeUpdateBatch() {
                val batch = db.batch()
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessage" to lastMsgPreview,
                        "lastSenderUid" to uid,
                        "participantNames" to participantNames,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(msgRef, messagePayload)
                batch.commit().await()
            }

            if (conversationKnownToExist) {
                try {
                    writeUpdateBatch()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        writeCreateBatch()
                    } else {
                        throw e
                    }
                }
            } else {
                writeCreateBatch()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Soft-deletes a DM message for both participants (`deletedForEveryone = true`),
     * clears sensitive media links, and triggers best-effort Firebase Storage deletion.
     *
     * Server / Rules alignment note (firestore.rules left unchanged as instructed):
     * Deployed `conversations/{conversationId}/messages/{messageId}` update rules must verify
     * `request.auth != null && resource.data.senderUid == request.auth.uid` and allow setting
     * `deletedForEveryone`, `deletedBy`, `deletedAt`, and emptying `text`/`audioUrl`/`imageUrl`/`storagePath`.
     */
    suspend fun deleteDirectMessage(
        conversationId: String,
        messageId: String,
        audioUrl: String? = null,
        imageUrl: String? = null,
        storagePath: String? = null
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            msgRef.update(
                mapOf(
                    "deletedForEveryone" to true,
                    "deletedBy" to uid,
                    "deletedAt" to FieldValue.serverTimestamp(),
                    "text" to "",
                    "audioUrl" to "",
                    "imageUrl" to "",
                    "storagePath" to "",
                    "videoUrl" to "",
                    "thumbnailUrl" to ""
                )
            ).await()
            // Best-effort Storage cleanup: never fails the Firestore soft-delete operation.
            val targetUrl = audioUrl?.takeIf { it.isNotBlank() } ?: imageUrl?.takeIf { it.isNotBlank() }
            if (!storagePath.isNullOrBlank() || !targetUrl.isNullOrBlank()) {
                com.example.ui.components.ChatMediaStorageHelper.deleteStorageObjectBestEffort(
                    storagePath = storagePath,
                    downloadUrl = targetUrl
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Sends a verified media message (`type: "audio" | "image" | "camera_image"`) backed by
     * original-quality Firebase Storage download URLs.
     *
     * Server / Rules alignment note (firestore.rules left unchanged as instructed):
     * Deployed rules on `conversations/{conversationId}/messages/{messageId}` must allow authenticated
     * participants (`senderUid == request.auth.uid && request.auth.uid in participantUids`) to write
     * `type`, `audioUrl`, `duration`, `imageUrl`, `storagePath`, `viewLimit`, `viewedBy`, `seenBy`, `seenAt`.
     * Firebase Storage rules should restrict `chats/{conversationId}/{allPaths}` to conversation participants.
     */
    suspend fun sendMediaDirectMessage(
        otherUid: String,
        otherName: String,
        myProfile: AthleteProfile,
        messageType: String,
        previewLabel: String,
        conversationKnownToExist: Boolean,
        audioUrl: String? = null,
        durationSec: Int = 0,
        imageUrl: String? = null,
        storagePath: String? = null,
        viewLimit: String = "forever",
        replyTo: MessageReplyRef? = null
    ): Result<Unit> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(otherUid.isNotBlank() && otherUid != uid) { "Invalid recipient" }
            if (uid != SuperAdminPolicy.SUPER_ADMIN_UID && otherUid == SuperAdminPolicy.SUPER_ADMIN_UID) {
                error("ADMIN_PROTECTED_NO_DM")
            }
            val safeType = messageType.trim().lowercase()
            require(safeType in setOf("audio", "image", "camera_image")) { "INVALID_MEDIA_TYPE" }
            if (safeType == "audio") {
                require(!audioUrl.isNullOrBlank()) { "AUDIO_URL_REQUIRED" }
                require(VoiceNotePolicy.isDurationAllowed(durationSec)) { "VOICE_DURATION_OUT_OF_RANGE" }
            } else {
                require(!imageUrl.isNullOrBlank()) { "IMAGE_URL_REQUIRED" }
            }

            val conversationId = conversationIdFor(uid, otherUid)
            val sortedUids = listOf(uid, otherUid).sorted()
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val myName = myProfile.displayName.ifBlank { "JLSN Athlete" }.take(60)
            val safeOtherName = otherName.ifBlank { "JLSN Athlete" }.take(60)
            val participantNames = mapOf(uid to myName, otherUid to safeOtherName)
            val cleanPreview = previewLabel.trim().take(120).ifBlank { safeType }
            val cleanText = ReplyMessageCodec.encode(replyTo, cleanPreview, maxTotalLength = 600)

            val messagePayload = mutableMapOf<String, Any>(
                "conversationId" to conversationId,
                "participantUids" to sortedUids,
                "senderUid" to uid,
                "senderName" to myName,
                "text" to cleanText,
                "type" to safeType,
                "seenByUids" to listOf(uid),
                "seenBy" to mapOf(uid to true),
                "seenAt" to mapOf(uid to FieldValue.serverTimestamp()),
                "deletedForEveryone" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!storagePath.isNullOrBlank()) {
                messagePayload["storagePath"] = storagePath
            }
            if (safeType == "audio") {
                messagePayload["audioUrl"] = audioUrl.orEmpty()
                messagePayload["duration"] = durationSec.coerceIn(1, VoiceNotePolicy.MAX_VOICE_DURATION_SEC)
            } else {
                messagePayload["imageUrl"] = imageUrl.orEmpty()
                if (safeType == "camera_image") {
                    // Store numeric 1/2 when limited, or "forever" string when permanent.
                    val storedLimit: Any = when (viewLimit.trim().lowercase()) {
                        "1" -> 1
                        "2" -> 2
                        else -> "forever"
                    }
                    messagePayload["viewLimit"] = storedLimit
                    messagePayload["viewedBy"] = emptyMap<String, Int>()
                }
            }

            suspend fun writeCreateBatch() {
                val batch = db.batch()
                batch.set(
                    convRef,
                    mapOf(
                        "team" to TEAM_JLSN,
                        "participantUids" to sortedUids,
                        "participantNames" to participantNames,
                        "lastMessage" to cleanPreview,
                        "lastSenderUid" to uid,
                        "lastReadAt" to mapOf(uid to FieldValue.serverTimestamp()),
                        "lastSeenAt" to mapOf(uid to FieldValue.serverTimestamp()),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(msgRef, messagePayload)
                batch.commit().await()
            }

            suspend fun writeUpdateBatch() {
                val batch = db.batch()
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessage" to cleanPreview,
                        "lastSenderUid" to uid,
                        "participantNames" to participantNames,
                        "lastReadAt.$uid" to FieldValue.serverTimestamp(),
                        "lastSeenAt.$uid" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(msgRef, messagePayload)
                batch.commit().await()
            }

            if (conversationKnownToExist) {
                try {
                    writeUpdateBatch()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) writeCreateBatch() else throw e
                }
            } else {
                writeCreateBatch()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically records a view for a limited `camera_image` (`viewLimit` 1 or 2).
     * Strictly counts views for the **receiver only** — sender views never decrement the limit.
     *
     * Server / Rules alignment note (firestore.rules left unchanged as instructed):
     * Deployed rules should ensure `request.auth.uid in resource.data.participantUids` and
     * `request.auth.uid != resource.data.senderUid` when updating `viewedBy.{uid}`.
     */
    suspend fun recordCameraImageView(
        conversationId: String,
        messageId: String,
        myUid: String
    ): Result<Boolean> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            if (uid != myUid) return Result.success(false)
            val msgRef = db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
            val allowed = db.runTransaction { tx ->
                val snap = tx.get(msgRef)
                if (!snap.exists()) return@runTransaction false
                val senderUid = snap.getString("senderUid").orEmpty()
                if (senderUid == uid) return@runTransaction true // Never consume sender's own view
                if (snap.getBoolean("deletedForEveryone") == true) return@runTransaction false
                val limit = when (val raw = snap.get("viewLimit")) {
                    is Number -> raw.toInt().takeIf { it == 1 || it == 2 }
                    is String -> raw.trim().toIntOrNull()?.takeIf { it == 1 || it == 2 }
                    else -> null
                } ?: return@runTransaction true // "forever"
                val existingViewedBy = snap.get("viewedBy") as? Map<*, *>
                val currentCount = (existingViewedBy?.get(uid) as? Number)?.toInt() ?: 0
                if (currentCount >= limit) {
                    return@runTransaction false
                }
                tx.update(msgRef, "viewedBy.$uid", currentCount + 1)
                true
            }.await()
            Result.success(allowed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Shares a Reel inside a 1-on-1 DM conversation with `type: "reel"`, preserving
     * `ADMIN_PROTECTED_NO_DM` block and updating `lastMessage` preview.
     */
    suspend fun sendReelDirectMessage(
        otherUid: String,
        otherName: String,
        myProfile: AthleteProfile,
        reel: ReelItem,
        previewLabel: String,
        conversationKnownToExist: Boolean
    ): Result<Unit> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(otherUid.isNotBlank() && otherUid != uid) { "Invalid recipient" }
            if (uid != SuperAdminPolicy.SUPER_ADMIN_UID && otherUid == SuperAdminPolicy.SUPER_ADMIN_UID) {
                error("ADMIN_PROTECTED_NO_DM")
            }
            require(reel.isPlayable) { "REEL_UNAVAILABLE" }

            val conversationId = conversationIdFor(uid, otherUid)
            val sortedUids = listOf(uid, otherUid).sorted()
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val myName = myProfile.displayName.ifBlank { "JLSN Athlete" }.take(60)
            val safeOtherName = otherName.ifBlank { "JLSN Athlete" }.take(60)
            val participantNames = mapOf(uid to myName, otherUid to safeOtherName)
            val lastMsgPreview = previewLabel.trim().take(120).ifBlank { "Shared a Reel" }

            val messagePayload = mutableMapOf<String, Any>(
                "conversationId" to conversationId,
                "participantUids" to sortedUids,
                "senderUid" to uid,
                "senderName" to myName,
                "text" to lastMsgPreview,
                "type" to "reel",
                "reelId" to reel.id,
                "videoUrl" to reel.videoUrl.orEmpty(),
                "reelCaption" to reel.caption.take(300),
                "reelAuthorName" to reel.authorName.ifBlank { "JLSN Athlete" }.take(60),
                "seenByUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!reel.thumbnailUrl.isNullOrBlank()) {
                messagePayload["thumbnailUrl"] = reel.thumbnailUrl
            }

            suspend fun writeCreateBatch() {
                val batch = db.batch()
                batch.set(
                    convRef,
                    mapOf(
                        "team" to TEAM_JLSN,
                        "participantUids" to sortedUids,
                        "participantNames" to participantNames,
                        "lastMessage" to lastMsgPreview,
                        "lastSenderUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(msgRef, messagePayload)
                batch.commit().await()
            }

            suspend fun writeUpdateBatch() {
                val batch = db.batch()
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessage" to lastMsgPreview,
                        "lastSenderUid" to uid,
                        "participantNames" to participantNames,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(msgRef, messagePayload)
                batch.commit().await()
            }

            if (conversationKnownToExist) {
                try {
                    writeUpdateBatch()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) writeCreateBatch() else throw e
                }
            } else {
                writeCreateBatch()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Best-effort Instagram-style read receipt (`Vu / تمت المشاهدة`) update triggered ONLY when
     * the conversation screen is actively open and resumed in the foreground.
     *
     * Server / Rules alignment note (firestore.rules left unchanged as instructed):
     * Deployed rules should restrict updates of `seenBy.{uid}`, `seenAt.{uid}`, `seenByUids` on
     * messages and `lastReadAt.{uid}`, `lastSeenAt.{uid}` on conversations to authenticated participants.
     */
    suspend fun markDirectMessagesSeen(
        conversationId: String,
        messageIds: List<String>,
        myUid: String
    ) {
        if (conversationId.isBlank() || myUid.isBlank()) return
        runCatching {
            val convDocRef = db.collection("conversations").document(conversationId)
            val msgsRef = convDocRef.collection("messages")
            val batch = db.batch()
            messageIds.take(25).forEach { msgId ->
                batch.update(
                    msgsRef.document(msgId),
                    mapOf(
                        "seenBy.$myUid" to true,
                        "seenAt.$myUid" to FieldValue.serverTimestamp(),
                        "seenByUids" to FieldValue.arrayUnion(myUid)
                    )
                )
            }
            batch.update(
                convDocRef,
                mapOf(
                    "lastReadAt.$myUid" to FieldValue.serverTimestamp(),
                    "lastSeenAt.$myUid" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }
    }

    // --- Saved Folders ---

    suspend fun createSavedFolder(name: String): Result<Unit> {
        var path = "users/saved_folders"
        return try {
            val uid = requireUserId()
            val clean = name.trim().take(40)
            require(clean.isNotBlank()) { "Folder name required" }
            val ref = db.collection("users").document(uid).collection("saved_folders").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to clean,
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

    suspend fun deleteSavedFolder(folderId: String): Result<Unit> {
        var path = "users/saved_folders/$folderId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("saved_folders").document(folderId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun assignSavedPostFolder(postId: String, folderId: String): Result<Unit> {
        var path = "users/saved/$postId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("saved").document(postId)
            path = ref.path
            ref.update(mapOf("folderId" to folderId.take(128))).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Coach Announcement Pinning ---

    suspend fun toggleAnnouncementPin(announcementId: String, pinned: Boolean): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId)
                .update(mapOf("pinned" to pinned))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Shared Team Quick Chat ---

    suspend fun sendTeamChatMessage(
        sender: AthleteProfile,
        text: String,
        replyTo: MessageReplyRef? = null
    ): Result<Unit> {
        var path = "team_chat"
        return try {
            val uid = requireUserId()
            val rawBody = text.trim()
            require(rawBody.isNotBlank()) { "Message cannot be empty" }
            val cleanText = ReplyMessageCodec.encode(
                replyTo = replyTo,
                bodyText = rawBody,
                maxTotalLength = ReplyMessageCodec.maxTeamLimit()
            )
            val ref = db.collection("team_chat").document()
            path = ref.path
            ref.set(
                mapOf(
                    "team" to TEAM_JLSN,
                    "senderUid" to uid,
                    "senderName" to sender.displayName.ifBlank { "JLSN Athlete" }.take(60),
                    "senderAvatarPreset" to sender.avatarPreset.ifBlank { "flame" }.take(30),
                    "text" to cleanText,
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

    /**
     * Soft-deletes a team chat message for everyone (`deletedForEveryone = true`).
     * Server / Rules alignment note (firestore.rules left unchanged as instructed):
     * Deployed `team_chat/{messageId}` update rules should allow only the sender or verified coach
     * to set `deletedForEveryone`, `deletedBy`, `deletedAt`, and empty `text`.
     */
    suspend fun deleteTeamChatMessage(messageId: String): Result<Unit> {
        val path = "team_chat/$messageId"
        return try {
            val uid = requireUserId()
            db.collection("team_chat").document(messageId)
                .update(
                    mapOf(
                        "deletedForEveryone" to true,
                        "deletedBy" to uid,
                        "deletedAt" to FieldValue.serverTimestamp(),
                        "text" to ""
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Join Requests & Coach Inbox ---

    suspend fun submitJoinRequest(
        profile: AthleteProfile,
        specialty: TrackDiscipline,
        note: String
    ): Result<Unit> {
        var path = "join_requests"
        return try {
            val uid = requireUserId()
            val ref = db.collection("join_requests").document(uid)
            path = ref.path
            ref.set(
                mapOf(
                    "team" to TEAM_JLSN,
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "JLSN Athlete" }.take(60),
                    "specialty" to specialty.key,
                    "note" to note.trim().take(220),
                    "status" to "PENDING",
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

    suspend fun reviewJoinRequest(requestUid: String, status: String): Result<Unit> {
        val path = "join_requests/$requestUid"
        return try {
            val coachUid = requireUserId()
            val safeStatus = when (status) {
                "APPROVED", "REJECTED" -> status
                else -> "PENDING"
            }
            db.collection("join_requests").document(requestUid)
                .update(
                    mapOf(
                        "status" to safeStatus,
                        "reviewedByUid" to coachUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteJoinRequest(requestUid: String): Result<Unit> {
        val path = "join_requests/$requestUid"
        return try {
            requireUserId()
            db.collection("join_requests").document(requestUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMyVerificationRequest(userId: String): Flow<VerificationRequest?> = flow {
        val path = "verification_requests/$userId"
        emitAll(
            db.collection("verification_requests").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    /**
     * Submits a profile verification request into `verification_requests/{uid}`.
     * Strictly independent from Blue Badge (`blueBadge`/`isVerified`), roles, and VIP.
     * Reviewed exclusively by `jlns-admin`.
     */
    suspend fun submitProfileVerificationRequest(
        profile: AthleteProfile,
        note: String = ""
    ): Result<Unit> {
        var path = "verification_requests"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Not signed in")
            val uid = user.uid
            val ref = db.collection("verification_requests").document(uid)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                val curStatus = existing.getString("status").orEmpty().lowercase()
                if (curStatus == "pending" || curStatus == "verified" || curStatus == "approved") {
                    return Result.success(Unit)
                }
                // Previous request was rejected — delete so the user can cleanly submit a new pending doc
                ref.delete().await()
            }
            val payload = mutableMapOf<String, Any>(
                "team" to TEAM_JLSN,
                "userId" to uid,
                "uid" to uid,
                "displayName" to profile.displayName.ifBlank { "JLSN Member" }.take(60),
                "requestedRole" to "profile",
                "note" to note.trim().take(220),
                "status" to ProfileVerificationStatus.PENDING.key,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            user.email?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }?.let {
                payload["email"] = it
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

    companion object {
        const val TEAM_JLSN = "JLSN"
        const val OFFICIAL_COACH_EMAIL = SuperAdminPolicy.SUPER_ADMIN_EMAIL

        fun conversationIdFor(uidA: String, uidB: String): String =
            listOf(uidA, uidB).sorted().joinToString("_")
    }
}

