package com.example.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Repository for:
 *  1. Apex TKN Referrals (server/transaction-aligned with strict idempotency & anti-self-referral)
 *  2. Followers / Following / Private Account Follow Requests
 *  3. Ghost-aware, throttled Profile Visitors («من زار ملفي»)
 *  4. Cosmetic Title & Privacy preference updates on the owner's profile doc
 *
 * SECURITY:
 *  - Client code can NEVER self-qualify a referral, alter Apex TKN balances, or edit follower counters.
 *  - All reward approvals, freezes, revocations, and caps are enforced by `/firestore.rules`
 *    exclusively for verified `jlns-admin` (`daiaareziouk86@gmail.com`) or Cloud Functions Admin SDK.
 */
class SocialAndReferralRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    // 30-minute in-memory cooldown map to prevent excessive Firestore writes on repeated profile opens
    private val recentVisitTimestamps = ConcurrentHashMap<String, Long>()
    private val visitCooldownMs = 30L * 60L * 1000L

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Authentication required")

    // -------------------- Referrals (Apex TKN) --------------------

    fun observeMyReferrals(referrerUid: String): Flow<List<ReferralEntry>> = callbackFlow {
        if (referrerUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("referrals")
            .whereEqualTo("referrerUid", referrerUid)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(ReferralEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllReferralsForAdmin(): Flow<List<ReferralEntry>> = callbackFlow {
        val reg = db.collection("referrals")
            .whereEqualTo("team", "JLSN")
            .limit(120)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(ReferralEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /**
     * Records a PENDING referral claim for a newly invited user.
     * Reward is NOT released until `jlns-admin` / server verifies account & approves via Transaction.
     */
    suspend fun submitPendingReferralClaim(
        invitedProfile: AthleteProfile,
        allMembers: List<AthleteProfile>,
        rawCode: String
    ): Result<Unit> {
        val cleanCode = rawCode.trim().uppercase()
        if (cleanCode.isBlank()) return Result.success(Unit)
        return try {
            val uid = requireUid()
            require(isValidReferralCodeFormat(cleanCode)) { "INVALID_REFERRAL_CODE_FORMAT" }
            val myCode = referralCodeForUid(uid)
            require(cleanCode != myCode) { "SELF_REFERRAL_FORBIDDEN" }

            // Resolve referrer UID from known directory
            val matched = allMembers.firstOrNull { member ->
                val memberUid = member.userId.ifBlank { member.id }
                memberUid != uid && referralCodeForUid(memberUid) == cleanCode
            } ?: return Result.failure(IllegalArgumentException("REFERRER_NOT_FOUND"))

            val referrerUid = matched.userId.ifBlank { matched.id }
            val refDoc = db.collection("referrals").document(uid)
            val monthKey = utcMonthKey()
            val idempotencyKey = "REF_${referrerUid}_${uid}"

            db.runTransaction { tx ->
                val existing = tx.get(refDoc)
                if (existing.exists()) return@runTransaction // create-once idempotency
                tx.set(
                    refDoc,
                    mapOf(
                        "team" to "JLSN",
                        "referrerUid" to referrerUid,
                        "referrerCode" to cleanCode,
                        "invitedUid" to uid,
                        "invitedName" to invitedProfile.displayName.ifBlank { "JLSN Member" }.take(60),
                        "status" to "PENDING",
                        "rewardApexTkn" to 0L,
                        "monthKey" to monthKey,
                        "idempotencyKey" to idempotencyKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "referrals")
            Result.failure(e)
        }
    }

    /**
     * Exclusive `jlns-admin` Transaction to QUALIFY/PAY, FREEZE, or REVOKE a referral reward.
     * Enforces mandatory reason, monthly cap, idempotency, wallet transaction receipt, and audit_logs.
     */
    suspend fun adminManageReferralTransaction(
        actor: AthleteProfile,
        entry: ReferralEntry,
        action: String, // "APPROVE", "FREEZE", "REVOKE"
        rewardAmount: Long,
        monthlyCap: Long,
        reason: String
    ): Result<Unit> {
        val invitedUid = entry.invitedUid.ifBlank { entry.id }
        val path = "referrals/$invitedUid"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Not signed in")
            require(SuperAdminPolicy.isSuperAdminUser(user)) { "Exclusive jlns-admin privilege required" }
            val cleanReason = reason.trim().take(240)
            require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }

            // Anti-duplicate / monthly cap check prior to atomic transaction (single-field query avoids missing composite index)
            if (action == "APPROVE" && monthlyCap > 0L) {
                val targetMonth = entry.monthKey.ifBlank { utcMonthKey() }
                val monthSnap = db.collection("referrals")
                    .whereEqualTo("referrerUid", entry.referrerUid)
                    .get().await()
                val alreadyQualifiedCount = monthSnap.documents.count {
                    it.getString("monthKey") == targetMonth &&
                        it.getString("status") == "QUALIFIED" &&
                        it.id != invitedUid
                }
                require(alreadyQualifiedCount < monthlyCap) { "MONTHLY_CAP_REACHED" }
            }

            val refDoc = db.collection("referrals").document(invitedUid)
            val walletRef = db.collection("jl_wallets").document(entry.referrerUid)
            val txRef = db.collection("jl_transactions").document()
            val auditRef = db.collection("audit_logs").document()

            db.runTransaction { tx ->
                val refSnap = tx.get(refDoc)
                val currentStatus = refSnap.getString("status") ?: "PENDING"
                val prevReward = (refSnap.get("rewardApexTkn") as? Number)?.toLong() ?: 0L
                val walletSnap = tx.get(walletRef)
                val currentRare = (walletSnap.get("rareTokens") as? Number)?.toLong() ?: 0L

                val (nextStatus, nextReward, walletDelta) = when (action.uppercase()) {
                    "APPROVE" -> {
                        if (currentStatus == "QUALIFIED") return@runTransaction // idempotent guard
                        Triple("QUALIFIED", rewardAmount.coerceIn(1L, 100L), rewardAmount.coerceIn(1L, 100L))
                    }
                    "FREEZE" -> Triple("FROZEN", prevReward, 0L)
                    else -> {
                        val deduct = if (currentStatus == "QUALIFIED" && prevReward > 0L) -prevReward else 0L
                        Triple("REVOKED", 0L, deduct)
                    }
                }

                tx.update(
                    refDoc,
                    mapOf(
                        "status" to nextStatus,
                        "rewardApexTkn" to nextReward,
                        "reason" to cleanReason,
                        "reviewedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (walletDelta != 0L) {
                    val newRare = (currentRare + walletDelta).coerceAtLeast(0L)
                    val balance = (walletSnap.get("balance") as? Number)?.toLong() ?: 0L
                    tx.set(
                        walletRef,
                        mapOf(
                            "team" to "JLSN",
                            "userId" to entry.referrerUid,
                            "balance" to balance,
                            "rareTokens" to newRare,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                    tx.set(
                        txRef,
                        mapOf(
                            "team" to "JLSN",
                            "userId" to entry.referrerUid,
                            "actorUid" to user.uid,
                            "type" to if (walletDelta > 0) "REFERRAL_APEX_REWARD" else "REFERRAL_APEX_REVOKE",
                            "delta" to walletDelta,
                            "reason" to "Referral [$invitedUid]: $cleanReason".take(240),
                            "referenceId" to entry.idempotencyKey.ifBlank { UUID.randomUUID().toString().take(10) },
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    auditRef,
                    mapOf(
                        "team" to "JLSN",
                        "actorUid" to user.uid,
                        "actorName" to actor.displayName.ifBlank { "jlns-admin" }.take(60),
                        "actorRole" to JlsnRole.ADMIN.key,
                        "actionType" to "REFERRAL_$nextStatus",
                        "targetLabel" to entry.invitedName.ifBlank { invitedUid }.take(120),
                        "details" to "referrer=${entry.referrerUid} delta=${walletDelta}TKN | $cleanReason".take(300),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------- Followers / Following / Private Account --------------------

    fun observeFollowers(targetUid: String): Flow<List<FollowerEntry>> = callbackFlow {
        if (targetUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("users").document(targetUid).collection("followers")
            .limit(200)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(FollowerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeIncomingFollowRequests(ownerUid: String): Flow<List<FollowRequestEntry>> = callbackFlow {
        if (ownerUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("users").document(ownerUid).collection("follow_requests")
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(FollowRequestEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty()
                    .filter { it.status == "PENDING" }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun toggleFollowOrRequest(
        actor: AthleteProfile,
        target: AthleteProfile,
        currentlyFollowing: Boolean
    ): Result<String> {
        val targetUid = target.userId.ifBlank { target.id }
        val path = "users/$targetUid/followers"
        return try {
            val uid = requireUid()
            require(targetUid.isNotBlank() && targetUid != uid) { "Cannot follow yourself" }
            // Security: mirror server protection — block follow/social requests to jlns-admin.
            if (!currentlyFollowing && uid != SuperAdminPolicy.SUPER_ADMIN_UID && isJlnsAdminTarget(target, targetUid)) {
                error("ADMIN_PROTECTED_NO_FOLLOW")
            }

            val followingRef = db.collection("users").document(uid).collection("following").document(targetUid)
            val followerRef = db.collection("users").document(targetUid).collection("followers").document(uid)
            val requestRef = db.collection("users").document(targetUid).collection("follow_requests").document(uid)

            if (currentlyFollowing) {
                db.runTransaction { tx ->
                    tx.delete(followingRef)
                    tx.delete(followerRef)
                }.await()
                Result.success("UNFOLLOWED")
            } else if (target.isPrivateAccount) {
                requestRef.set(
                    mapOf(
                        "requesterUid" to uid,
                        "requesterName" to actor.displayName.ifBlank { "JLSN Member" }.take(60),
                        "requesterHandle" to actor.handle.ifBlank { "member" }.take(32),
                        "targetUid" to targetUid,
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success("REQUESTED")
            } else {
                db.runTransaction { tx ->
                    tx.set(
                        followingRef,
                        mapOf(
                            "followerUid" to uid,
                            "targetUid" to targetUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        followerRef,
                        mapOf(
                            "followerUid" to uid,
                            "followerName" to actor.displayName.ifBlank { "JLSN Member" }.take(60),
                            "followerHandle" to actor.handle.ifBlank { "member" }.take(32),
                            "targetUid" to targetUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
                Result.success("FOLLOWED")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFollowRequest(
        ownerProfile: AthleteProfile,
        req: FollowRequestEntry,
        accept: Boolean
    ): Result<Unit> {
        val ownerUid = ownerProfile.userId.ifBlank { ownerProfile.id }
        val path = "users/$ownerUid/follow_requests/${req.requesterUid}"
        return try {
            val uid = requireUid()
            require(uid == ownerUid) { "Owner only" }
            val reqRef = db.collection("users").document(uid).collection("follow_requests").document(req.requesterUid)
            val followerRef = db.collection("users").document(uid).collection("followers").document(req.requesterUid)

            db.runTransaction { tx ->
                tx.update(reqRef, mapOf("status" to if (accept) "ACCEPTED" else "REJECTED"))
                if (accept) {
                    tx.set(
                        followerRef,
                        mapOf(
                            "followerUid" to req.requesterUid,
                            "followerName" to req.requesterName.ifBlank { "JLSN Member" }.take(60),
                            "followerHandle" to req.requesterHandle.ifBlank { "member" }.take(32),
                            "targetUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacyAndCosmetics(
        isPrivateAccount: Boolean? = null,
        visitorLogEnabled: Boolean? = null,
        cosmeticTitleKey: String? = null
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val payload = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (isPrivateAccount != null) payload["isPrivateAccount"] = isPrivateAccount
            if (visitorLogEnabled != null) payload["visitorLogEnabled"] = visitorLogEnabled
            if (cosmeticTitleKey != null) payload["cosmeticTitle"] = CosmeticTitle.fromKey(cosmeticTitleKey).key
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users")
            Result.failure(e)
        }
    }

    // -------------------- Profile Visitors («من زار ملفي») --------------------

    fun observeProfileVisitors(ownerUid: String): Flow<List<ProfileVisitorEntry>> = callbackFlow {
        if (ownerUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("users").document(ownerUid).collection("profile_visitors")
            .limit(40)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(ProfileVisitorEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.orEmpty().sortedByDescending { it.visitedAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /**
     * Records a lightweight profile visit when opening another member's profile.
     * - Skips self-visits.
     * - Skips when viewer has JLNS ++ Ghost Mode enabled.
     * - Skips when target has disabled their visitor log.
     * - Throttled per target with a 30-minute cooldown to save Firestore reads/writes.
     */
    suspend fun recordProfileVisit(
        viewer: AthleteProfile,
        target: AthleteProfile,
        viewerGhostModeActive: Boolean
    ): Result<Unit> {
        if (viewerGhostModeActive || !target.visitorLogEnabled) return Result.success(Unit)
        val viewerUid = auth.currentUser?.uid ?: return Result.success(Unit)
        val targetUid = target.userId.ifBlank { target.id }
        if (targetUid.isBlank() || targetUid == viewerUid) return Result.success(Unit)

        val cacheKey = "${viewerUid}_$targetUid"
        val now = System.currentTimeMillis()
        val last = recentVisitTimestamps[cacheKey] ?: 0L
        if (now - last < visitCooldownMs) return Result.success(Unit)
        recentVisitTimestamps[cacheKey] = now

        val path = "users/$targetUid/profile_visitors/$viewerUid"
        return try {
            db.collection("users").document(targetUid)
                .collection("profile_visitors").document(viewerUid)
                .set(
                    mapOf(
                        "visitorUid" to viewerUid,
                        "visitorName" to viewer.displayName.ifBlank { "JLSN Member" }.take(60),
                        "visitorHandle" to viewer.handle.ifBlank { "member" }.take(32),
                        "targetUid" to targetUid,
                        "visitedAt" to FieldValue.serverTimestamp()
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

    suspend fun clearMyVisitorLog(): Result<Unit> {
        return try {
            val uid = requireUid()
            val snap = db.collection("users").document(uid).collection("profile_visitors").limit(40).get().await()
            snap.documents.forEach { it.reference.delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "profile_visitors")
            Result.failure(e)
        }
    }
}
