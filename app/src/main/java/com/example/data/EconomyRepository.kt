package com.example.data

import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository for JL Economy, Subscriptions, System Feature Flags,
 * Reels pagination, Coach Inbox, and Group Chats.
 *
 * SECURITY NOTE:
 *  - Client mutations for JL balances, plan grants, economy freeze, and feature flags
 *    are restricted in /firestore.rules exclusively to verified jlns-admin
 *    (daiaareziouk86@gmail.com) or server-side Cloud Functions (see /functions/src/index.ts).
 *  - reminder3dSentAt and expiredNoticeSentAt are strictly READ-ONLY on client.
 */
class EconomyRepository(private val db: FirebaseFirestore) {

    fun observeWallet(uid: String): Flow<JlWallet?> = callbackFlow {
        val reg = db.collection("jl_wallets").document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(null)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(JlWallet::class.java))
        }
        awaitClose { reg.remove() }
    }

    fun observeSubscription(uid: String): Flow<UserSubscription?> = callbackFlow {
        val reg = db.collection("subscriptions").document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(null)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(UserSubscription::class.java))
        }
        awaitClose { reg.remove() }
    }

    fun observeSystemConfig(): Flow<SystemConfig> = callbackFlow {
        val reg = db.collection("system_config").document("jlsn").addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(SystemConfig())
                return@addSnapshotListener
            }
            trySend(snap?.toObject(SystemConfig::class.java) ?: SystemConfig())
        }
        awaitClose { reg.remove() }
    }

    fun observeMyTaskClaims(uid: String, dateKey: String): Flow<Set<String>> = callbackFlow {
        val reg = db.collection("jl_task_claims")
            .whereEqualTo("userId", uid)
            .whereEqualTo("dateKey", dateKey)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptySet())
                    return@addSnapshotListener
                }
                val done = snap?.documents?.mapNotNull { it.getString("taskId") }?.toSet().orEmpty()
                trySend(done)
            }
        awaitClose { reg.remove() }
    }

    fun observeTransactions(uid: String, isAdmin: Boolean): Flow<List<JlTransaction>> = callbackFlow {
        val query: Query = if (isAdmin) {
            db.collection("jl_transactions")
                .whereEqualTo("team", "JLSN")
                .limit(60)
        } else {
            db.collection("jl_transactions")
                .whereEqualTo("userId", uid)
                .limit(40)
        }
        val reg = query.addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { it.toObject(JlTransaction::class.java) }.orEmpty()
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeReels(limitCount: Long): Flow<List<ReelItem>> = callbackFlow {
        val reg = db.collection("reels")
            .whereEqualTo("team", "JLSN")
            .limit(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(ReelItem::class.java) }.orEmpty()
                    .filter { !it.hidden && !it.deleted }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /** Tracks soft-deleted or blanked reels so DM bubbles immediately render unavailable state. */
    fun observeDeletedReelIds(): Flow<Set<String>> = callbackFlow {
        val reg = db.collection("reels")
            .whereEqualTo("team", "JLSN")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptySet())
                    return@addSnapshotListener
                }
                val ids = snap?.documents?.mapNotNull { doc ->
                    val deleted = doc.getBoolean("deleted") == true
                    val hidden = doc.getBoolean("hidden") == true
                    val videoUrl = doc.getString("videoUrl").orEmpty()
                    if (deleted || hidden || videoUrl.isBlank()) doc.id else null
                }?.toSet().orEmpty()
                trySend(ids)
            }
        awaitClose { reg.remove() }
    }

    fun observeCoachInbox(uid: String): Flow<List<CoachInboxItem>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("coach_inbox")
            .limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(CoachInboxItem::class.java) }.orEmpty()
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeChatGroups(): Flow<List<ChatGroup>> = callbackFlow {
        val reg = db.collection("chat_groups")
            .whereEqualTo("team", "JLSN")
            .limit(20)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(ChatGroup::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createIdempotentTaskClaim(
        uid: String,
        task: JlTaskId,
        dateKey: String,
        amount: Long
    ): Result<String> = runCatching {
        val docId = JlTaskId.claimDocId(uid, task, dateKey)
        val ref = db.collection("jl_task_claims").document(docId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.exists()) {
                throw IllegalStateException("ALREADY_CLAIMED")
            }
            tx.set(
                ref,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "taskId" to task.key,
                    "dateKey" to dateKey,
                    "amount" to amount,
                    "claimedAt" to FieldValue.serverTimestamp()
                )
            )
            docId
        }.await()
    }

    suspend fun adminAdjustBalance(
        adminUid: String,
        targetUid: String,
        delta: Long,
        reason: String,
        currentBalance: Long
    ): Result<Unit> = runCatching {
        val newBalance = (currentBalance + delta).coerceAtLeast(0L)
        val walletRef = db.collection("jl_wallets").document(targetUid)
        walletRef.set(
            mapOf(
                "team" to "JLSN",
                "userId" to targetUid,
                "balance" to newBalance,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
        val txRef = db.collection("jl_transactions").document()
        txRef.set(
            mapOf(
                "team" to "JLSN",
                "userId" to targetUid,
                "actorUid" to adminUid,
                "type" to if (delta >= 0) "ADMIN_GRANT" else "ADMIN_DEDUCT",
                "delta" to delta,
                "reason" to reason.trim().take(240),
                "referenceId" to UUID.randomUUID().toString().take(8).uppercase(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun adminGrantPlan(
        targetUid: String,
        tier: PlanTier,
        durationDays: Int
    ): Result<Unit> = runCatching {
        val expiresMs = if (tier == PlanTier.FREE) 0L else System.currentTimeMillis() + durationDays * 86_400_000L
        val payload = mutableMapOf<String, Any>(
            "team" to "JLSN",
            "userId" to targetUid,
            "tier" to tier.key,
            "source" to "ADMIN_GRANT",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (expiresMs > 0L) {
            payload["expiresAt"] = Timestamp(java.util.Date(expiresMs))
        }
        // Note: reminder3dSentAt and expiredNoticeSentAt are intentionally NOT written from client.
        db.collection("subscriptions").document(targetUid)
            .set(payload, com.google.firebase.firestore.SetOptions.merge())
            .await()
    }

    suspend fun updateSystemConfig(config: SystemConfig): Result<Unit> = runCatching {
        db.collection("system_config").document("jlsn").set(
            mapOf(
                "economyFrozen" to config.economyFrozen,
                "lootEnabled" to config.lootEnabled,
                "rareTokenEnabled" to config.rareTokenEnabled,
                "moderatorDiscountPct" to config.moderatorDiscountPct,
                "lootJlBonusWeight" to config.lootJlBonusWeight,
                "lootFrameWeight" to config.lootFrameWeight,
                "lootProTrialWeight" to config.lootProTrialWeight,
                "emergencyBannerText" to config.emergencyBannerText.take(220),
                "emergencyBannerActive" to config.emergencyBannerActive,
                "canaryUids" to config.canaryUids,
                "jlnsPlusPrice7d" to config.jlnsPlusPrice7d.coerceAtLeast(1L),
                "jlnsPlusPrice30d" to config.jlnsPlusPrice30d.coerceAtLeast(1L),
                "jlnsPlusPrice90d" to config.jlnsPlusPrice90d.coerceAtLeast(1L),
                "referralProgramEnabled" to config.referralProgramEnabled,
                "referralRewardApexTkn" to config.referralRewardApexTkn.coerceIn(0L, 100L),
                "referralMonthlyCap" to config.referralMonthlyCap.coerceIn(0L, 500L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun publishReel(
        authorUid: String,
        authorName: String,
        authorRole: String,
        caption: String,
        discipline: String,
        mediaPreset: String,
        durationSec: Int
    ): Result<Unit> = runCatching {
        db.collection("reels").document().set(
            mapOf(
                "team" to "JLSN",
                "authorUid" to authorUid,
                "authorId" to authorUid,
                "authorName" to authorName,
                "authorRole" to authorRole,
                "caption" to caption.trim().take(300),
                "discipline" to discipline,
                "mediaPreset" to mediaPreset,
                "thumbnailPreset" to mediaPreset,
                "durationSec" to durationSec.coerceIn(1, 60),
                "duration" to durationSec.coerceIn(1, 60),
                "deleted" to false,
                "hidden" to false,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Uploads a validated short MP4/WebM clip (+ optional JPEG thumbnail) to Firebase Storage
     * and creates the matching Firestore document in `reels/{reelId}`.
     */
    suspend fun uploadAndPublishReel(
        authorUid: String,
        authorName: String,
        authorRole: String,
        caption: String,
        discipline: String,
        videoUri: Uri,
        mimeType: String,
        sizeBytes: Long,
        durationSec: Int,
        bitrateKbps: Int?,
        thumbnailJpeg: ByteArray?,
        isExtendedAllowed: Boolean,
        onProgress: (Float) -> Unit
    ): Result<String> = runCatching {
        require(authorUid.isNotBlank()) { "Sign in required" }
        require(ReelUploadPolicy.isValidMime(mimeType)) { "Unsupported video format (MP4/WebM only)" }
        if (sizeBytes > 0L) {
            require(ReelUploadPolicy.isValidSize(sizeBytes)) { "Video exceeds 35 MB limit" }
        }
        require(ReelUploadPolicy.isValidDuration(durationSec, isExtendedAllowed)) { "Video duration exceeds allowed limit" }

        val reelDocRef = db.collection("reels").document()
        val reelId = reelDocRef.id
        val ext = if (mimeType.lowercase().contains("webm")) "webm" else "mp4"
        val storage = FirebaseStorage.getInstance()
        val videoPath = "reels/$authorUid/$reelId.$ext"
        val videoRef = storage.reference.child(videoPath)
        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType.lowercase())
            .build()

        val uploadTask = videoRef.putFile(videoUri, metadata)
        uploadTask.addOnProgressListener { snap ->
            val total = snap.totalByteCount.coerceAtLeast(1L)
            onProgress((snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 0.92f))
        }
        uploadTask.await()
        val videoUrl = videoRef.downloadUrl.await().toString()

        var thumbnailUrl: String? = null
        var thumbPath: String? = null
        if (thumbnailJpeg != null && thumbnailJpeg.isNotEmpty()) {
            runCatching {
                thumbPath = "reels/$authorUid/${reelId}_thumb.jpg"
                val thumbRef = storage.reference.child(thumbPath!!)
                val thumbMeta = StorageMetadata.Builder().setContentType("image/jpeg").build()
                thumbRef.putBytes(thumbnailJpeg, thumbMeta).await()
                thumbnailUrl = thumbRef.downloadUrl.await().toString()
            }
        }
        onProgress(0.96f)

        val payload = mutableMapOf<String, Any>(
            "team" to "JLSN",
            "authorUid" to authorUid,
            "authorId" to authorUid,
            "authorName" to authorName.ifBlank { "JLSN Athlete" }.take(60),
            "authorRole" to authorRole,
            "caption" to caption.trim().take(300),
            "discipline" to discipline,
            "mediaPreset" to discipline.lowercase(),
            "thumbnailPreset" to discipline.lowercase(),
            "durationSec" to durationSec.coerceIn(1, 60),
            "duration" to durationSec.coerceIn(1, 60),
            "videoUrl" to videoUrl,
            "storagePath" to videoPath,
            "hidden" to false,
            "deleted" to false,
            "likesCount" to 0L,
            "commentsCount" to 0L,
            "sharesCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (!thumbnailUrl.isNullOrBlank()) payload["thumbnailUrl"] = thumbnailUrl!!
        if (!thumbPath.isNullOrBlank()) payload["thumbnailStoragePath"] = thumbPath!!
        if (bitrateKbps != null && bitrateKbps > 0) payload["bitrateKbps"] = bitrateKbps

        reelDocRef.set(payload).await()
        onProgress(1f)
        reelId
    }

    /**
     * Deletes a Reel strictly for its author OR verified `jlns-admin`.
     * Soft-marks `deleted: true` and clears `videoUrl` so shared DM bubbles safely display
     * "unavailable / deleted", with best-effort Firebase Storage cleanup that never breaks deletion.
     * Server security rules MUST enforce the same authorUid / SuperAdmin guard.
     */
    suspend fun deleteReel(reel: ReelItem, currentUid: String): Result<Unit> = runCatching {
        val isVerifiedAdmin = SuperAdminPolicy.isSuperAdminUser(FirebaseAuth.getInstance().currentUser)
        require(ReelUploadPolicy.canDeleteReel(reel, currentUid, isVerifiedAdmin)) {
            "FORBIDDEN_DELETE_REEL"
        }
        val docRef = db.collection("reels").document(reel.id)
        try {
            docRef.update(
                mapOf(
                    "deleted" to true,
                    "hidden" to true,
                    "videoUrl" to "",
                    "thumbnailUrl" to "",
                    "deletedByUid" to currentUid,
                    "deletedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            docRef.delete().await()
        }
        // Best-effort Storage cleanup (never fail reel deletion if file is already missing)
        val storage = runCatching { FirebaseStorage.getInstance() }.getOrNull()
        val videoPath = reel.storagePath?.takeIf { it.isNotBlank() }
        if (videoPath != null) {
            runCatching { storage?.reference?.child(videoPath)?.delete()?.await() }
        } else {
            reel.videoUrl?.takeIf { it.startsWith("https://") }?.let { url ->
                runCatching { storage?.getReferenceFromUrl(url)?.delete()?.await() }
            }
        }
        val thumbPath = reel.thumbnailStoragePath?.takeIf { it.isNotBlank() }
        if (thumbPath != null) {
            runCatching { storage?.reference?.child(thumbPath)?.delete()?.await() }
        } else {
            reel.thumbnailUrl?.takeIf { it.startsWith("https://") }?.let { url ->
                runCatching { storage?.getReferenceFromUrl(url)?.delete()?.await() }
            }
        }
    }

    suspend fun incrementReelShareCount(reelId: String): Result<Unit> = runCatching {
        if (reelId.isBlank()) return@runCatching
        db.collection("reels").document(reelId).update("sharesCount", FieldValue.increment(1L)).await()
    }

    suspend fun toggleReelLike(reelId: String, increment: Boolean): Result<Unit> = runCatching {
        db.collection("reels").document(reelId).update(
            "likesCount",
            FieldValue.increment(if (increment) 1L else -1L)
        ).await()
    }

    suspend fun tagReelQuality(reelId: String, tag: String): Result<Unit> = runCatching {
        db.collection("reels").document(reelId).update("qualityTag", tag).await()
    }

    suspend fun sendCoachInboxMessage(
        targetUid: String,
        fromUid: String,
        fromName: String,
        title: String,
        body: String
    ): Result<Unit> = runCatching {
        db.collection("users").document(targetUid).collection("coach_inbox").document().set(
            mapOf(
                "fromUid" to fromUid,
                "fromName" to fromName,
                "title" to title.trim().take(80),
                "body" to body.trim().take(400),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun createChatGroup(
        creatorUid: String,
        creatorName: String,
        name: String,
        description: String
    ): Result<Unit> = runCatching {
        db.collection("chat_groups").document().set(
            mapOf(
                "team" to "JLSN",
                "name" to name.trim().take(60),
                "description" to description.trim().take(160),
                "creatorUid" to creatorUid,
                "creatorName" to creatorName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun adminSuspendUser(
        targetUid: String,
        status: AccountStatus,
        durationHours: Long?,
        reason: String
    ): Result<Unit> = runCatching {
        val updates = mutableMapOf<String, Any>(
            "accountStatus" to status.key,
            "suspensionReason" to reason.trim().take(260),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (status == AccountStatus.SUSPENDED && durationHours != null && durationHours > 0L) {
            updates["suspendedUntil"] = Timestamp(java.util.Date(System.currentTimeMillis() + durationHours * 3_600_000L))
        }
        db.collection("users").document(targetUid).update(updates).await()
    }

    suspend fun updateDisplayModePaused(uid: String, paused: Boolean): Result<Unit> = runCatching {
        db.collection("subscriptions").document(uid).update(
            mapOf(
                "displayModePaused" to paused,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Manual JL plan purchase executed inside an atomic Firestore transaction.
     *
     * SECURITY NOTE:
     *  - Production non-admin purchases MUST execute via the `purchasePlanWithJl` Cloud Function
     *    in `/functions/src/index.ts` (Admin SDK), which verifies balance, computes discounts
     *    server-side, resets `reminder3dSentAt` and `expiredNoticeSentAt`, and rejects tampered prices.
     *  - Client rules in `/firestore.rules` strictly deny non-admin writes to `jl_wallets` and
     *    block ALL client writes to `reminder3dSentAt` / `expiredNoticeSentAt`.
     */
    suspend fun purchasePlanWithJlTransaction(
        uid: String,
        actorName: String,
        actorRole: String,
        tier: PlanTier,
        expectedFinalCostJl: Long,
        currentTier: PlanTier,
        moderatorDiscountPct: Long
    ): Result<JlTransaction> = runCatching {
        require(tier != PlanTier.FREE && tier.durationDays > 0) { "Invalid paid tier" }
        val walletRef = db.collection("jl_wallets").document(uid)
        val subRef = db.collection("subscriptions").document(uid)
        val txRef = db.collection("jl_transactions").document()
        val auditRef = db.collection("audit_logs").document()
        val refId = UUID.randomUUID().toString().take(8).uppercase()

        val createdTx = db.runTransaction { tx ->
            val walletSnap = tx.get(walletRef)
            val subSnap = tx.get(subRef)
            val balance = walletSnap.getLong("balance") ?: 0L

            val modDisc = if (actorRole == "MODERATOR") moderatorDiscountPct.coerceIn(0L, 50L) else 0L
            val loyDisc = if (tier == currentTier && tier.loyaltyDiscountPct > 0) tier.loyaltyDiscountPct.toLong() else 0L
            val bestDisc = maxOf(modDisc, loyDisc)
            val serverCost = (tier.costJl * (100L - bestDisc)) / 100L

            if (expectedFinalCostJl != serverCost) {
                throw IllegalStateException("PRICE_MISMATCH")
            }
            if (balance < serverCost) {
                throw IllegalStateException("INSUFFICIENT_JL")
            }

            val existingExpiryMs = subSnap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
            val baseStartMs = maxOf(System.currentTimeMillis(), existingExpiryMs)
            val newExpiryMs = baseStartMs + tier.durationDays * 86_400_000L

            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "balance" to (balance - serverCost),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )

            // reminder3dSentAt & expiredNoticeSentAt are intentionally NOT modified from client.
            // The server Cloud Function resets them on renewal.
            tx.set(
                subRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "tier" to tier.key,
                    "source" to "JL_PURCHASE",
                    "expiresAt" to Timestamp(java.util.Date(newExpiryMs)),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )

            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "actorUid" to uid,
                    "type" to "PLAN_PURCHASE",
                    "delta" to -serverCost,
                    "reason" to "Plan ${tier.key} (${tier.durationDays}d) via JL",
                    "referenceId" to refId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to uid,
                    "actorName" to actorName.take(60).ifBlank { "JLSN Member" },
                    "actorRole" to actorRole.take(30),
                    "actionType" to "PLAN_PURCHASE_JL",
                    "targetLabel" to tier.key,
                    "details" to "Purchased ${tier.key} (${tier.durationDays}d) for $serverCost JL (ref #$refId)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            JlTransaction(
                id = txRef.id,
                team = "JLSN",
                userId = uid,
                actorUid = uid,
                type = "PLAN_PURCHASE",
                delta = -serverCost,
                reason = "Plan ${tier.key} (${tier.durationDays}d) via JL",
                referenceId = refId,
                createdAt = Timestamp.now()
            )
        }.await()
        createdTx
    }

    /**
     * Full Apex TKN (Rare Token) administration restricted exclusively to jlns-admin (daiaareziouk86@gmail.com).
     *
     * SECURITY NOTE:
     *  - Production writes MUST be enforced by Firestore rules (`/jl_wallets/{uid}` -> `isJlnsAdmin()`)
     *    and/or server Cloud Functions (Admin SDK).
     *  - Allowed temporary customization pack durations are strictly 7 / 15 / 30 / 90 / 120 / 365 days.
     */
    suspend fun adminAdjustApexTokensTransaction(
        adminUid: String,
        targetUid: String,
        action: String, // "GRANT" | "DEDUCT" | "SET" | "REVOKE_ALL"
        amount: Long,
        reason: String
    ): Result<Long> = runCatching {
        val cleanReason = reason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        val walletRef = db.collection("jl_wallets").document(targetUid)
        val txRef = db.collection("jl_transactions").document()
        val refId = UUID.randomUUID().toString().take(8).uppercase()

        db.runTransaction { tx ->
            val snap = tx.get(walletRef)
            val current = snap.getLong("rareTokens") ?: 0L
            val next = when (action) {
                "GRANT" -> (current + amount.coerceAtLeast(0L)).coerceAtMost(100_000L)
                "DEDUCT" -> (current - amount.coerceAtLeast(0L)).coerceAtLeast(0L)
                "SET" -> amount.coerceIn(0L, 100_000L)
                "REVOKE_ALL" -> 0L
                else -> throw IllegalArgumentException("INVALID_APEX_ACTION")
            }
            val delta = next - current
            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "rareTokens" to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "actorUid" to adminUid,
                    "type" to "APEX_TKN_$action",
                    "delta" to delta,
                    "reason" to "[Apex TKN $action] $cleanReason (new=$next)",
                    "referenceId" to refId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            next
        }.await()
    }

    suspend fun adminSetApexFreezeTransaction(
        adminUid: String,
        targetUid: String,
        frozen: Boolean,
        reason: String
    ): Result<Unit> = runCatching {
        val cleanReason = reason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        val walletRef = db.collection("jl_wallets").document(targetUid)
        val txRef = db.collection("jl_transactions").document()
        val refId = UUID.randomUUID().toString().take(8).uppercase()

        db.runTransaction { tx ->
            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "apexFrozen" to frozen,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "actorUid" to adminUid,
                    "type" to if (frozen) "APEX_TKN_FREEZE" else "APEX_TKN_UNFREEZE",
                    "delta" to 0L,
                    "reason" to "[Apex TKN ${if (frozen) "FREEZE" else "UNFREEZE"}] $cleanReason",
                    "referenceId" to refId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    suspend fun adminSetApexDurationTransaction(
        adminUid: String,
        targetUid: String,
        durationDays: Int,
        reason: String
    ): Result<Long> = runCatching {
        require(durationDays in ALLOWED_APEX_DURATION_DAYS) { "INVALID_DURATION_DAYS" }
        val cleanReason = reason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        val expiresMs = System.currentTimeMillis() + durationDays * 86_400_000L
        val walletRef = db.collection("jl_wallets").document(targetUid)
        val txRef = db.collection("jl_transactions").document()
        val refId = UUID.randomUUID().toString().take(8).uppercase()

        db.runTransaction { tx ->
            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "customColorsExpiresAt" to Timestamp(java.util.Date(expiresMs)),
                    "customColorsDurationDays" to durationDays,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "actorUid" to adminUid,
                    "type" to "APEX_PACK_DURATION",
                    "delta" to 0L,
                    "reason" to "[Apex Pack ${durationDays}d] $cleanReason",
                    "referenceId" to refId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            expiresMs
        }.await()
    }

    /**
     * Manual JLNS ++ activation/extension using internal JL coins ONLY (zero real money).
     *
     * SECURITY NOTE:
     *  - `/firestore.rules` strictly blocks non-admin clients from mutating `jlnsPlusExpiresAt`,
     *    `jlnsPlusFrozen`, `jlnsPlusDurationDays`, `jlnsPlusSource`, or `jlnsPlusLastTxKey`.
     *  - Production non-admin purchases MUST execute via a server-side Cloud Function (Admin SDK)
     *    enforcing idempotency (`idempotencyKey`), authoritative pricing from `system_config/jlsn`,
     *    and atomic wallet deduction + receipt + audit log creation.
     */
    suspend fun purchaseJlnsPlusWithJlTransaction(
        uid: String,
        actorName: String,
        actorRole: String,
        plan: JlnsPlusPlan,
        idempotencyKey: String,
        expectedPriceJl: Long
    ): Result<Pair<JlTransaction, Long>> = runCatching {
        val walletRef = db.collection("jl_wallets").document(uid)
        val subRef = db.collection("subscriptions").document(uid)
        val cfgRef = db.collection("system_config").document("jlsn")
        val txRef = db.collection("jl_transactions").document()
        val auditRef = db.collection("audit_logs").document()
        val refId = UUID.randomUUID().toString().take(8).uppercase()

        db.runTransaction { tx ->
            val walletSnap = tx.get(walletRef)
            val subSnap = tx.get(subRef)
            val cfgSnap = tx.get(cfgRef)

            if (subSnap.getString("jlnsPlusLastTxKey") == idempotencyKey) {
                throw IllegalStateException("DUPLICATE_TX")
            }
            if (subSnap.getBoolean("jlnsPlusFrozen") == true) {
                throw IllegalStateException("JLNS_PLUS_FROZEN")
            }

            val priceField = when (plan) {
                JlnsPlusPlan.DAYS_7 -> "jlnsPlusPrice7d"
                JlnsPlusPlan.DAYS_30 -> "jlnsPlusPrice30d"
                JlnsPlusPlan.DAYS_90 -> "jlnsPlusPrice90d"
            }
            val serverPrice = (cfgSnap.getLong(priceField) ?: plan.defaultPriceJl).coerceAtLeast(1L)
            if (expectedPriceJl != serverPrice) {
                throw IllegalStateException("PRICE_MISMATCH")
            }
            val balance = walletSnap.getLong("balance") ?: 0L
            if (balance < serverPrice) {
                throw IllegalStateException("INSUFFICIENT_JL")
            }

            val existingExpiryMs = subSnap.getTimestamp("jlnsPlusExpiresAt")?.toDate()?.time ?: 0L
            val baseStartMs = maxOf(System.currentTimeMillis(), existingExpiryMs)
            val newExpiryMs = baseStartMs + plan.days * 86_400_000L

            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "balance" to (balance - serverPrice),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                subRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "tier" to (subSnap.getString("tier") ?: PlanTier.FREE.key),
                    "jlnsPlusExpiresAt" to Timestamp(java.util.Date(newExpiryMs)),
                    "jlnsPlusFrozen" to false,
                    "jlnsPlusDurationDays" to plan.days,
                    "jlnsPlusSource" to "JL_PURCHASE",
                    "jlnsPlusLastTxKey" to idempotencyKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "actorUid" to uid,
                    "type" to "JLNS_PLUS_PURCHASE",
                    "delta" to -serverPrice,
                    "reason" to "JLNS ++ (${plan.days}d) via JL",
                    "referenceId" to refId,
                    "idempotencyKey" to idempotencyKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to uid,
                    "actorName" to actorName.take(60).ifBlank { "JLSN Member" },
                    "actorRole" to actorRole.take(30),
                    "actionType" to "JLNS_PLUS_PURCHASE",
                    "targetLabel" to plan.id,
                    "details" to "Activated/extended JLNS ++ ${plan.days}d for $serverPrice JL (ref #$refId)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val receipt = JlTransaction(
                id = txRef.id,
                team = "JLSN",
                userId = uid,
                actorUid = uid,
                type = "JLNS_PLUS_PURCHASE",
                delta = -serverPrice,
                reason = "JLNS ++ (${plan.days}d) via JL",
                referenceId = refId,
                idempotencyKey = idempotencyKey,
                createdAt = Timestamp.now()
            )
            receipt to newExpiryMs
        }.await()
    }

    /**
     * Exclusive `jlns-admin` (`daiaareziouk86@gmail.com`) control over any member's JLNS ++ status.
     * Actions: GRANT_EXTEND | FREEZE | UNFREEZE | REVOKE. Mandatory reason >= 3 chars + audit log.
     */
    suspend fun adminManageJlnsPlusTransaction(
        adminUid: String,
        adminName: String,
        targetUid: String,
        action: String,
        durationDays: Long,
        reason: String
    ): Result<Pair<Long, Boolean>> = runCatching {
        val cleanReason = reason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        require(targetUid.isNotBlank()) { "TARGET_REQUIRED" }

        val subRef = db.collection("subscriptions").document(targetUid)
        val txRef = db.collection("jl_transactions").document()
        val auditRef = db.collection("audit_logs").document()
        val refId = UUID.randomUUID().toString().take(8).uppercase()

        db.runTransaction { tx ->
            val subSnap = tx.get(subRef)
            val currentExpiryMs = subSnap.getTimestamp("jlnsPlusExpiresAt")?.toDate()?.time ?: 0L
            val currentFrozen = subSnap.getBoolean("jlnsPlusFrozen") ?: false
            val nowMs = System.currentTimeMillis()

            val (nextExpiryMs, nextFrozen) = when (action) {
                "GRANT_EXTEND" -> {
                    val safeDays = durationDays.coerceIn(1L, 3650L)
                    val baseStart = maxOf(nowMs, currentExpiryMs)
                    (baseStart + safeDays * 86_400_000L) to false
                }
                "FREEZE" -> currentExpiryMs to true
                "UNFREEZE" -> currentExpiryMs to false
                "REVOKE" -> nowMs to false
                else -> throw IllegalArgumentException("INVALID_JLNS_PLUS_ACTION")
            }

            val payload = mutableMapOf<String, Any>(
                "team" to "JLSN",
                "userId" to targetUid,
                "tier" to (subSnap.getString("tier") ?: PlanTier.FREE.key),
                "jlnsPlusFrozen" to nextFrozen,
                "jlnsPlusSource" to "ADMIN_$action",
                "jlnsPlusDurationDays" to durationDays.coerceIn(0L, 3650L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (action == "GRANT_EXTEND" || action == "REVOKE") {
                payload["jlnsPlusExpiresAt"] = Timestamp(java.util.Date(nextExpiryMs))
            }

            tx.set(subRef, payload, com.google.firebase.firestore.SetOptions.merge())
            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "actorUid" to adminUid,
                    "type" to "JLNS_PLUS_ADMIN_$action",
                    "delta" to 0L,
                    "reason" to "[JLNS ++ $action] $cleanReason",
                    "referenceId" to refId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to adminUid,
                    "actorName" to adminName.take(60).ifBlank { "jlns-admin" },
                    "actorRole" to "ADMIN",
                    "actionType" to "JLNS_PLUS_$action",
                    "targetLabel" to targetUid,
                    "details" to "[days=$durationDays, frozen=$nextFrozen] $cleanReason (ref #$refId)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            nextExpiryMs to nextFrozen
        }.await()
    }

    companion object {
        val ALLOWED_APEX_DURATION_DAYS = listOf(7, 15, 30, 90, 120, 365)
    }
}
