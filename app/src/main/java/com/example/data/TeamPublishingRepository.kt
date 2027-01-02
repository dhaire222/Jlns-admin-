package com.example.data

import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Repository for Private Team Public Publishing (Posts & 24h Stories), Viewer Log,
 * Private 24h Story Archive, Dynamic Team Verification Badges, and Global Role Badges.
 *
 * SECURITY:
 * - Non-admin writes go strictly through Cloud Functions (`us-central1`) using Firebase ID token
 *   + `idempotencyKey`. Never fakes a successful badge or verification write on client failure!
 * - Reads of expired/archived stories are blocked both here and in `/firestore.rules`.
 * - Viewer records (`team_public_stories/{storyId}/views/{viewerUid}`) are append-only for self.
 */
class TeamPublishingRepository(private val db: FirebaseFirestore) {

    fun observeBadgeGlobalConfig(): Flow<BadgeGlobalConfig> = callbackFlow {
        val reg = db.collection("badge_config").document("global")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) {
                    trySend(BadgeGlobalConfig())
                    return@addSnapshotListener
                }
                val rawBadges = (snap.get("roleBadges") as? Map<*, *>)
                    ?.entries?.associate { it.key.toString() to it.value.toString() }.orEmpty()
                val rawModes = (snap.get("roleModes") as? Map<*, *>)
                    ?.entries?.associate { it.key.toString() to it.value.toString() }.orEmpty()
                trySend(
                    BadgeGlobalConfig(
                        defaultBadge = snap.getString("defaultBadge")
                            ?: RoleBadgeKey.BLUE_VERIFIED_STANDARD.key,
                        roleBadges = rawBadges,
                        roleModes = rawModes,
                        updatedBy = snap.getString("updatedBy").orEmpty(),
                        updatedReason = snap.getString("updatedReason").orEmpty(),
                        updatedAtMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                    )
                )
            }
        awaitClose { reg.remove() }
    }

    fun observePublicTeamPosts(): Flow<List<TeamPublicPost>> = callbackFlow {
        val reg = db.collection("team_public_posts")
            .whereEqualTo("visibility", TeamPublishScope.PUBLIC.key)
            .whereEqualTo("hidden", false)
            .whereEqualTo("archived", false)
            .limit(40)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(TeamPublicPost::class.java)?.copy(id = doc.id)
                }.orEmpty().sortedByDescending { it.createdAtMs }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeTeamPostsForTeam(teamId: String): Flow<List<TeamPublicPost>> = callbackFlow {
        if (teamId.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val reg = db.collection("team_public_posts")
            .whereEqualTo("teamId", teamId)
            .whereEqualTo("archived", false)
            .limit(40)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(TeamPublicPost::class.java)?.copy(id = doc.id)
                }.orEmpty().filter { !it.hidden }.sortedByDescending { it.createdAtMs }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeActivePublicTeamStories(): Flow<List<TeamPublicStory>> = callbackFlow {
        val reg = db.collection("team_public_stories")
            .whereEqualTo("visibility", TeamPublishScope.PUBLIC.key)
            .whereEqualTo("archived", false)
            .whereEqualTo("hidden", false)
            .whereGreaterThan("expiresAt", Timestamp.now())
            .limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val nowMs = System.currentTimeMillis()
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(TeamPublicStory::class.java)?.copy(id = doc.id)
                }.orEmpty().filter { !it.isExpired(nowMs) }.sortedByDescending { it.createdAtMs }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeStoriesArchive(teamIdFilter: String? = null): Flow<List<TeamStoryArchiveItem>> = callbackFlow {
        val baseQuery: Query = if (!teamIdFilter.isNullOrBlank()) {
            db.collection("team_stories_archive").whereEqualTo("teamId", teamIdFilter).limit(50)
        } else {
            db.collection("team_stories_archive").limit(50)
        }
        val reg = baseQuery.addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                doc.toObject(TeamStoryArchiveItem::class.java)?.copy(id = doc.id)
            }.orEmpty().sortedByDescending { it.archivedAt?.toDate()?.time ?: 0L }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun recordStoryView(
        storyId: String,
        viewer: AthleteProfile,
        viewerRole: JlsnRole
    ): Result<Unit> = runCatching {
        val uid = viewer.userId.ifBlank { viewer.id }
        if (storyId.isBlank() || uid.isBlank()) return@runCatching
        val ref = db.collection("team_public_stories")
            .document(storyId)
            .collection("views")
            .document(uid)
        ref.set(
            mapOf(
                "viewerUid" to uid,
                "viewerName" to viewer.safePublicDisplayName().take(48),
                "viewerRole" to RoleBadgeKey.roleKeyFor(viewerRole),
                "viewerAvatarPreset" to viewer.avatarPreset.ifBlank { "flame" },
                "viewedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun fetchStoryViewers(storyId: String): Result<List<TeamStoryViewEntry>> = runCatching {
        if (storyId.isBlank()) return@runCatching emptyList()
        val snap = db.collection("team_public_stories")
            .document(storyId)
            .collection("views")
            .limit(100)
            .get()
            .await()
        snap.documents.mapNotNull { doc ->
            doc.toObject(TeamStoryViewEntry::class.java)?.copy(
                viewerUid = doc.getString("viewerUid").orEmpty().ifBlank { doc.id }
            )
        }.sortedByDescending { it.viewedAtMs }
    }

    suspend fun publishTeamPost(
        teamId: String,
        scope: TeamPublishScope,
        caption: String,
        mediaPreset: String,
        idempotencyKey: String = "tpost_${teamId}_${UUID.randomUUID().toString().take(10)}"
    ): Result<String> = postCallable(
        functionName = "publishTeamPost",
        payload = JSONObject().apply {
            put("teamId", teamId)
            put("visibility", scope.key)
            put("caption", caption.trim().take(600))
            put("mediaPreset", mediaPreset.ifBlank { "ember" })
            put("idempotencyKey", idempotencyKey)
        }
    ).map { it.optString("postId", "ok") }

    suspend fun publishTeamStory24h(
        teamId: String,
        scope: TeamPublishScope,
        caption: String,
        mediaPreset: String,
        idempotencyKey: String = "tstory_${teamId}_${UUID.randomUUID().toString().take(10)}"
    ): Result<String> = postCallable(
        functionName = "publishTeamStory24h",
        payload = JSONObject().apply {
            put("teamId", teamId)
            put("visibility", scope.key)
            put("caption", caption.trim().take(300))
            put("mediaPreset", mediaPreset.ifBlank { "gold" })
            put("idempotencyKey", idempotencyKey)
        }
    ).map { it.optString("storyId", "ok") }

    suspend fun adminUpdateTeamVerification(
        teamId: String,
        isTeamVerified: Boolean,
        badgeStyle: TeamVerifiedBadgeStyle,
        allowPublicPosts: Boolean,
        allowPublicStories: Boolean,
        adminReason: String,
        idempotencyKey: String = "adm_tv_${teamId}_${UUID.randomUUID().toString().take(10)}"
    ): Result<JSONObject> = postCallable(
        functionName = "adminUpdateTeamVerification",
        payload = JSONObject().apply {
            put("teamId", teamId)
            put("isTeamVerified", isTeamVerified)
            put("teamVerifiedBadgeStyle", badgeStyle.key)
            put("allowPublicPosts", allowPublicPosts)
            put("allowPublicStories", allowPublicStories)
            put("adminReason", adminReason.trim().take(240))
            put("idempotencyKey", idempotencyKey)
        }
    )

    suspend fun adminUpdateBadgeConfig(
        mode: String, // "set_default" | "set_role" | "inherit_default"
        roleKey: String = "",
        badgeKey: String,
        adminReason: String,
        idempotencyKey: String = "adm_bg_${mode}_${UUID.randomUUID().toString().take(10)}"
    ): Result<JSONObject> = postCallable(
        functionName = "adminUpdateBadgeConfig",
        payload = JSONObject().apply {
            put("mode", mode)
            if (roleKey.isNotBlank()) put("role", roleKey)
            put("badgeKey", badgeKey)
            put("adminReason", adminReason.trim().take(240))
            put("idempotencyKey", idempotencyKey)
        }
    )

    suspend fun adminModerateTeamContent(
        contentType: String, // "post" | "story"
        targetId: String,
        action: String, // "hide" | "archive" | "delete"
        adminReason: String,
        idempotencyKey: String = "adm_mod_${contentType}_${UUID.randomUUID().toString().take(10)}"
    ): Result<JSONObject> = postCallable(
        functionName = "adminModerateTeamContent",
        payload = JSONObject().apply {
            put("contentType", contentType)
            put("targetId", targetId)
            put("action", action)
            put("adminReason", adminReason.trim().take(240))
            put("idempotencyKey", idempotencyKey)
        }
    )

    private suspend fun postCallable(functionName: String, payload: JSONObject): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            runCatching {
                val projectId = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull().orEmpty()
                require(projectId.isNotBlank()) { "PROJECT_ID_MISSING" }
                val user = FirebaseAuth.getInstance().currentUser ?: error("UNAUTHENTICATED")
                val idToken = user.getIdToken(false).await().token.orEmpty()
                require(idToken.isNotBlank()) { "TOKEN_MISSING" }
                val endpoint = "https://us-central1-$projectId.cloudfunctions.net/$functionName"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer $idToken")
                }
                val body = JSONObject().put("data", payload).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                conn.disconnect()
                if (code !in 200..299) {
                    val err = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
                    error(if (!err.isNullOrBlank()) err else "HTTP_$code")
                }
                JSONObject(raw).optJSONObject("result") ?: JSONObject()
            }
        }
}
