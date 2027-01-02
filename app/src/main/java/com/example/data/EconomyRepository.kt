package com.example.data

import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.UUID

enum class CloudPurchaseErrorType {
    NETWORK,
    FUNCTION_NOT_DEPLOYED,
    UNAUTHENTICATED,
    EMAIL_NOT_VERIFIED,
    PERMISSION_DENIED,
    INSUFFICIENT_JL,
    FROZEN,
    PRICE_MISMATCH,
    DUPLICATE_TX,
    FAILED_PRECONDITION,
    UNKNOWN
}

class PurchasePlanException(
    val type: CloudPurchaseErrorType,
    override val message: String
) : Exception(message)

data class CloudPurchaseResponse(
    val planId: String,
    val tier: String,
    val activePlan: String,
    val chargedJl: Long,
    val remainingJl: Long,
    val expiresAtMs: Long,
    val referenceId: String,
    val idempotencyKey: String,
    val isJlnsPlus: Boolean
)

data class CloudTaskClaimResponse(
    val awarded: Long,
    val claimId: String,
    val dateKey: String,
    val referenceId: String,
    val balance: Long,
    val dailyEarned: Long
)

data class CloudTransferResponse(
    val recipientUid: String,
    val amountJl: Long,
    val remainingBalance: Long,
    val dailyUsed: Long,
    val weeklyUsed: Long,
    val remainingDaily: Long,
    val remainingWeekly: Long,
    val dayKey: String,
    val weekKey: String,
    val referenceId: String,
    val idempotencyKey: String
)

enum class CloudEconomyErrorType {
    NETWORK,
    FUNCTION_NOT_DEPLOYED,
    UNAUTHENTICATED,
    PERMISSION_DENIED,
    FOLLOW_REQUIRED,
    INVALID_RECIPIENT,
    INVALID_AMOUNT,
    DAILY_CAP_EXCEEDED,
    WEEKLY_CAP_EXCEEDED,
    INSUFFICIENT_JL,
    ALREADY_CLAIMED,
    REST_DAY_ALGIERS,
    PENDING_COACH,
    PENDING_CONTENT,
    PENDING_INTERACTION,
    STREAK_NOT_REACHED,
    FROZEN,
    DUPLICATE_TX,
    UNKNOWN
}

class CloudEconomyException(
    val type: CloudEconomyErrorType,
    override val message: String
) : Exception(message)

/**
 * Firestore repository for JL Economy, Subscriptions, System Feature Flags,
 * Reels pagination, Coach Inbox, and Group Chats.
 *
 * SECURITY NOTE:
 *  - Client mutations for JL balances, plan grants, economy freeze, and feature flags
 *    are restricted in /firestore.rules exclusively to verified jlns-admin
 *    (daiaareziouk86@gmail.com) or server-side Cloud Functions (see /functions/src/index.ts).
 *  - Non-admin plan purchases execute strictly via the `purchasePlanWithJl` Cloud Function
 *    (region: `us-central1`) with Firebase Auth + `email_verified == true` + `idempotencyKey`.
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

    suspend fun fetchWalletOnce(uid: String): JlWallet? =
        runCatching {
            db.collection("jl_wallets").document(uid).get().await().toObject(JlWallet::class.java)
        }.getOrNull()

    suspend fun fetchSubscriptionOnce(uid: String): UserSubscription? =
        runCatching {
            db.collection("subscriptions").document(uid).get().await().toObject(UserSubscription::class.java)
        }.getOrNull()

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

    /** Observes sender outgoing JL transfer totals (400/day, 1600/week in Africa/Algiers). */
    fun observeTransferLimits(uid: String): Flow<JlTransferLimitsState> = callbackFlow {
        val reg = db.collection("jl_transfer_limits").document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(JlTransferLimitsState(userId = uid))
                return@addSnapshotListener
            }
            trySend(snap?.toObject(JlTransferLimitsState::class.java) ?: JlTransferLimitsState(userId = uid))
        }
        awaitClose { reg.remove() }
    }

    suspend fun fetchTransferLimitsOnce(uid: String): JlTransferLimitsState? =
        runCatching {
            db.collection("jl_transfer_limits").document(uid).get().await()
                .toObject(JlTransferLimitsState::class.java)
        }.getOrNull()

    /** Observes coach-logged attendance status (PRESENT/LATE/ABSENT) for a specific Africa/Algiers dateKey. */
    fun observeTodayAttendanceStatus(uid: String, dateKey: String): Flow<String?> = callbackFlow {
        val reg = db.collection("attendance").document(dateKey).addSnapshotListener { snap, err ->
            if (err != null || snap == null || !snap.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            @Suppress("UNCHECKED_CAST")
            val records = snap.get("records") as? Map<String, Any?>
            trySend(records?.get(uid)?.toString()?.uppercase())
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
        val subRef = db.collection("subscriptions").document(targetUid)
        val safeDays = durationDays.coerceIn(1, 3650)
        db.runTransaction { tx ->
            val snap = tx.get(subRef)
            val nowMs = System.currentTimeMillis()
            val existingExpMs = maxOf(
                snap.getTimestamp("planExpiresAt")?.toDate()?.time ?: 0L,
                snap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
            )
            val nextExpiryMs = if (tier == PlanTier.FREE) {
                nowMs
            } else {
                maxOf(nowMs, existingExpMs) + safeDays * 86_400_000L
            }
            val expTs = Timestamp(java.util.Date(nextExpiryMs))
            val payload = mutableMapOf<String, Any>(
                "team" to "JLSN",
                "userId" to targetUid,
                "tier" to tier.key,
                "activePlan" to tier.key,
                "subscriptionTier" to tier.key,
                "source" to if (tier == PlanTier.FREE) "ADMIN_REVOKE" else "ADMIN_GRANT",
                "expiresAt" to expTs,
                "planExpiresAt" to expTs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Note: reminder3dSentAt and expiredNoticeSentAt are intentionally NOT written from client.
            tx.set(subRef, payload, com.google.firebase.firestore.SetOptions.merge())
        }.await()
    }

    /**
     * Calls the unified server-side `purchasePlanWithJl` Cloud Function (region: `us-central1`).
     * Uses the Firebase Callable HTTPS protocol with the signed-in user's ID token and
     * strictly validates `emailVerified == true` before sending.
     *
     * Never performs any local/fake balance deduction on failure.
     */
    suspend fun callPurchasePlanWithJlFunction(
        projectId: String,
        planId: String,
        idempotencyKey: String,
        expectedFinalCostJl: Long? = null
    ): Result<CloudPurchaseResponse> = withContext(Dispatchers.IO) {
        val cleanProjectId = projectId.trim()
        val cleanPlanId = planId.trim()
        val cleanIdempotencyKey = idempotencyKey.trim()
        if (cleanProjectId.isBlank()) {
            return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.FUNCTION_NOT_DEPLOYED, "Missing Firebase projectId")
            )
        }
        if (cleanPlanId.isBlank()) {
            return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.FAILED_PRECONDITION, "Missing planId")
            )
        }
        if (cleanIdempotencyKey.length !in 6..160) {
            return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.FAILED_PRECONDITION, "Invalid idempotencyKey")
            )
        }
        val user = FirebaseAuth.getInstance().currentUser
            ?: return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.UNAUTHENTICATED, "Authentication required")
            )
        var forceTokenRefresh = false
        if (!user.isEmailVerified) {
            runCatching { user.reload().await() }
            forceTokenRefresh = true
        }
        if (!user.isEmailVerified) {
            return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.EMAIL_NOT_VERIFIED, "EMAIL_NOT_VERIFIED")
            )
        }
        val idToken = try {
            user.getIdToken(forceTokenRefresh).await().token.orEmpty()
        } catch (t: Throwable) {
            return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.UNAUTHENTICATED, t.localizedMessage ?: "Token error")
            )
        }
        if (idToken.isBlank()) {
            return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.UNAUTHENTICATED, "Missing auth token")
            )
        }

        val endpoint = "https://$CLOUD_FUNCTIONS_REGION-$cleanProjectId.cloudfunctions.net/$PURCHASE_PLAN_FUNCTION_NAME"
        val conn = try {
            (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $idToken")
            }
        } catch (e: IOException) {
            return@withContext Result.failure(
                PurchasePlanException(CloudPurchaseErrorType.NETWORK, e.localizedMessage ?: "Network error")
            )
        }

        try {
            val dataObj = JSONObject().apply {
                put("planId", cleanPlanId)
                put("idempotencyKey", cleanIdempotencyKey)
                if (expectedFinalCostJl != null && expectedFinalCostJl > 0L) {
                    put("expectedFinalCostJl", expectedFinalCostJl)
                }
            }
            val bodyJson = JSONObject().put("data", dataObj).toString()
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }

            val statusCode = conn.responseCode
            val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                val parsedErr = runCatching { JSONObject(rawResponse).optJSONObject("error") }.getOrNull()
                val errStatus = parsedErr?.optString("status").orEmpty().uppercase()
                val errMsg = parsedErr?.optString("message").orEmpty()
                val type = when {
                    statusCode == 404 || statusCode == 503 || errStatus == "NOT_FOUND" || errStatus == "UNAVAILABLE" ->
                        CloudPurchaseErrorType.FUNCTION_NOT_DEPLOYED
                    errMsg.contains("EMAIL_NOT_VERIFIED", ignoreCase = true) ->
                        CloudPurchaseErrorType.EMAIL_NOT_VERIFIED
                    statusCode == 401 || errStatus == "UNAUTHENTICATED" ->
                        CloudPurchaseErrorType.UNAUTHENTICATED
                    statusCode == 403 || errStatus == "PERMISSION_DENIED" ->
                        CloudPurchaseErrorType.PERMISSION_DENIED
                    errMsg.contains("INSUFFICIENT_JL", ignoreCase = true) ->
                        CloudPurchaseErrorType.INSUFFICIENT_JL
                    errMsg.contains("FROZEN", ignoreCase = true) ->
                        CloudPurchaseErrorType.FROZEN
                    errMsg.contains("PRICE_MISMATCH", ignoreCase = true) ->
                        CloudPurchaseErrorType.PRICE_MISMATCH
                    errStatus == "ALREADY_EXISTS" || errMsg.contains("DUPLICATE_TX", ignoreCase = true) ->
                        CloudPurchaseErrorType.DUPLICATE_TX
                    errStatus == "FAILED_PRECONDITION" ->
                        CloudPurchaseErrorType.FAILED_PRECONDITION
                    else -> CloudPurchaseErrorType.UNKNOWN
                }
                return@withContext Result.failure(
                    PurchasePlanException(type, errMsg.ifBlank { "HTTP $statusCode ($errStatus)" })
                )
            }

            val root = JSONObject(rawResponse)
            val result = root.optJSONObject("result")
                ?: return@withContext Result.failure(
                    PurchasePlanException(CloudPurchaseErrorType.UNKNOWN, "Malformed server response")
                )

            Result.success(
                CloudPurchaseResponse(
                    planId = result.optString("planId", planId),
                    tier = result.optString("tier", "FREE"),
                    activePlan = result.optString("activePlan", "FREE"),
                    chargedJl = result.optLong("chargedJl", 0L),
                    remainingJl = result.optLong("remainingJl", 0L),
                    expiresAtMs = result.optLong("expiresAtMs", 0L),
                    referenceId = result.optString("referenceId", ""),
                    idempotencyKey = result.optString("idempotencyKey", idempotencyKey),
                    isJlnsPlus = result.optBoolean("isJlnsPlus", false)
                )
            )
        } catch (e: UnknownHostException) {
            Result.failure(PurchasePlanException(CloudPurchaseErrorType.NETWORK, e.localizedMessage ?: "No internet"))
        } catch (e: SocketTimeoutException) {
            Result.failure(PurchasePlanException(CloudPurchaseErrorType.NETWORK, e.localizedMessage ?: "Timeout"))
        } catch (e: IOException) {
            Result.failure(PurchasePlanException(CloudPurchaseErrorType.NETWORK, e.localizedMessage ?: "Network I/O error"))
        } catch (t: Throwable) {
            Result.failure(PurchasePlanException(CloudPurchaseErrorType.UNKNOWN, t.localizedMessage ?: "Purchase error"))
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun postCallableJson(
        projectId: String,
        functionName: String,
        dataObj: JSONObject
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val cleanProjectId = projectId.trim()
        if (cleanProjectId.isBlank()) {
            return@withContext Result.failure(
                CloudEconomyException(CloudEconomyErrorType.FUNCTION_NOT_DEPLOYED, "Missing Firebase projectId")
            )
        }
        val user = FirebaseAuth.getInstance().currentUser
            ?: return@withContext Result.failure(
                CloudEconomyException(CloudEconomyErrorType.UNAUTHENTICATED, "Authentication required")
            )
        val idToken = try {
            user.getIdToken(false).await().token.orEmpty()
        } catch (t: Throwable) {
            return@withContext Result.failure(
                CloudEconomyException(CloudEconomyErrorType.UNAUTHENTICATED, t.localizedMessage ?: "Token error")
            )
        }
        if (idToken.isBlank()) {
            return@withContext Result.failure(
                CloudEconomyException(CloudEconomyErrorType.UNAUTHENTICATED, "Missing auth token")
            )
        }

        val endpoint = "https://$CLOUD_FUNCTIONS_REGION-$cleanProjectId.cloudfunctions.net/$functionName"
        val conn = try {
            (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $idToken")
            }
        } catch (e: IOException) {
            return@withContext Result.failure(
                CloudEconomyException(CloudEconomyErrorType.NETWORK, e.localizedMessage ?: "Network error")
            )
        }

        try {
            val bodyJson = JSONObject().put("data", dataObj).toString()
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }

            val statusCode = conn.responseCode
            val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                val parsedErr = runCatching { JSONObject(rawResponse).optJSONObject("error") }.getOrNull()
                val errStatus = parsedErr?.optString("status").orEmpty().uppercase()
                val errMsg = parsedErr?.optString("message").orEmpty()
                val type = when {
                    statusCode == 404 || statusCode == 503 || errStatus == "NOT_FOUND" || errStatus == "UNAVAILABLE" ->
                        CloudEconomyErrorType.FUNCTION_NOT_DEPLOYED
                    statusCode == 401 || errStatus == "UNAUTHENTICATED" ->
                        CloudEconomyErrorType.UNAUTHENTICATED
                    errMsg.contains("FOLLOW_REQUIRED", true) -> CloudEconomyErrorType.FOLLOW_REQUIRED
                    errMsg.contains("INVALID_RECIPIENT", true) -> CloudEconomyErrorType.INVALID_RECIPIENT
                    errMsg.contains("INVALID_AMOUNT", true) -> CloudEconomyErrorType.INVALID_AMOUNT
                    errMsg.contains("WEEKLY_TRANSFER_CAP_EXCEEDED", true) -> CloudEconomyErrorType.WEEKLY_CAP_EXCEEDED
                    errMsg.contains("DAILY_TRANSFER_CAP_EXCEEDED", true) || errMsg.contains("DAILY_CAP_REACHED", true) ->
                        CloudEconomyErrorType.DAILY_CAP_EXCEEDED
                    errMsg.contains("INSUFFICIENT_JL", true) -> CloudEconomyErrorType.INSUFFICIENT_JL
                    errMsg.contains("ALREADY_CLAIMED", true) -> CloudEconomyErrorType.ALREADY_CLAIMED
                    errMsg.contains("REST_DAY_ALGIERS", true) -> CloudEconomyErrorType.REST_DAY_ALGIERS
                    errMsg.contains("PENDING_COACH", true) -> CloudEconomyErrorType.PENDING_COACH
                    errMsg.contains("PENDING_CONTENT", true) -> CloudEconomyErrorType.PENDING_CONTENT
                    errMsg.contains("PENDING_INTERACTION", true) -> CloudEconomyErrorType.PENDING_INTERACTION
                    errMsg.contains("STREAK_NOT_REACHED", true) -> CloudEconomyErrorType.STREAK_NOT_REACHED
                    errMsg.contains("FROZEN", true) -> CloudEconomyErrorType.FROZEN
                    errStatus == "ALREADY_EXISTS" || errMsg.contains("DUPLICATE_TX", true) ->
                        CloudEconomyErrorType.DUPLICATE_TX
                    statusCode == 403 || errStatus == "PERMISSION_DENIED" ->
                        CloudEconomyErrorType.PERMISSION_DENIED
                    else -> CloudEconomyErrorType.UNKNOWN
                }
                return@withContext Result.failure(
                    CloudEconomyException(type, errMsg.ifBlank { "HTTP $statusCode ($errStatus)" })
                )
            }

            val result = JSONObject(rawResponse).optJSONObject("result")
                ?: return@withContext Result.failure(
                    CloudEconomyException(CloudEconomyErrorType.UNKNOWN, "Malformed server response")
                )
            Result.success(result)
        } catch (e: UnknownHostException) {
            Result.failure(CloudEconomyException(CloudEconomyErrorType.NETWORK, e.localizedMessage ?: "No internet"))
        } catch (e: SocketTimeoutException) {
            Result.failure(CloudEconomyException(CloudEconomyErrorType.NETWORK, e.localizedMessage ?: "Timeout"))
        } catch (e: IOException) {
            Result.failure(CloudEconomyException(CloudEconomyErrorType.NETWORK, e.localizedMessage ?: "Network I/O error"))
        } catch (t: Throwable) {
            Result.failure(CloudEconomyException(CloudEconomyErrorType.UNKNOWN, t.localizedMessage ?: "Server error"))
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Calls the server-side `claimDailyTask` Cloud Function (`us-central1`) for ALL 5 roles
     * with Africa/Algiers date enforcement and deterministic idempotency.
     */
    suspend fun callClaimDailyTaskFunction(
        projectId: String,
        taskId: String,
        hasInteractedToday: Boolean,
        idempotencyKey: String
    ): Result<CloudTaskClaimResponse> {
        val data = JSONObject().apply {
            put("taskId", taskId)
            put("hasInteractedToday", hasInteractedToday)
            put("idempotencyKey", idempotencyKey)
        }
        return postCallableJson(projectId, CLAIM_TASK_FUNCTION_NAME, data).map { res ->
            CloudTaskClaimResponse(
                awarded = res.optLong("awarded", 0L),
                claimId = res.optString("claimId", idempotencyKey),
                dateKey = res.optString("dateKey", JlTaskId.algiersDateKey()),
                referenceId = res.optString("referenceId", ""),
                balance = res.optLong("balance", 0L),
                dailyEarned = res.optLong("dailyEarned", 0L)
            )
        }
    }

    /**
     * Calls the server-side `transferJlToFollower` Cloud Function (`us-central1`).
     * Enforces follow relation, 400 JL/day & 1600 JL/week caps, non-negative personal balance,
     * and zero mixing with `teamTreasuryJL` / `teamTreasuryApexTkn`.
     */
    suspend fun callTransferJlToFollowerFunction(
        projectId: String,
        recipientUid: String,
        amountJl: Long,
        giftNote: String,
        recipientName: String,
        idempotencyKey: String
    ): Result<CloudTransferResponse> {
        val data = JSONObject().apply {
            put("recipientUid", recipientUid.trim())
            put("amountJl", amountJl)
            put("giftNote", giftNote.trim().take(120))
            put("recipientName", recipientName.trim().take(50))
            put("idempotencyKey", idempotencyKey.trim())
        }
        return postCallableJson(projectId, TRANSFER_JL_FUNCTION_NAME, data).map { res ->
            CloudTransferResponse(
                recipientUid = res.optString("recipientUid", recipientUid),
                amountJl = res.optLong("amountJl", amountJl),
                remainingBalance = res.optLong("remainingBalance", 0L),
                dailyUsed = res.optLong("dailyUsed", 0L),
                weeklyUsed = res.optLong("weeklyUsed", 0L),
                remainingDaily = res.optLong("remainingDaily", 0L),
                remainingWeekly = res.optLong("remainingWeekly", 0L),
                dayKey = res.optString("dayKey", JlTaskId.algiersDateKey()),
                weekKey = res.optString("weekKey", JlTaskId.algiersWeekKey()),
                referenceId = res.optString("referenceId", ""),
                idempotencyKey = res.optString("idempotencyKey", idempotencyKey)
            )
        }
    }

    /**
     * Admin-only atomic Firestore fallback for daily task claims when Cloud Functions are not deployed.
     * Non-admin writes to `jl_wallets` and `jl_transactions` are strictly blocked by firestore.rules.
     */
    suspend fun adminClaimDailyTaskTransaction(
        uid: String,
        task: JlTaskId,
        dateKey: String,
        rewardJl: Long
    ): Result<CloudTaskClaimResponse> = runCatching {
        val claimId = JlTaskId.claimDocId(uid, task, dateKey)
        val claimRef = db.collection("jl_task_claims").document(claimId)
        val walletRef = db.collection("jl_wallets").document(uid)
        val txRef = db.collection("jl_transactions").document()
        val refId = txRef.id.take(10).uppercase()
        db.runTransaction { tx ->
            val claimSnap = tx.get(claimRef)
            if (claimSnap.exists()) throw CloudEconomyException(CloudEconomyErrorType.ALREADY_CLAIMED, "ALREADY_CLAIMED")
            val walletSnap = tx.get(walletRef)
            val prevBalance = (walletSnap.getLong("balance") ?: 0L).coerceAtLeast(0L)
            val prevDate = walletSnap.getString("lastTaskDate").orEmpty()
            val prevEarned = if (prevDate == dateKey) (walletSnap.getLong("dailyEarned") ?: 0L).coerceAtLeast(0L) else 0L
            val nextEarned = if (task.countsTowardDailyCap) prevEarned + rewardJl else prevEarned
            val prevStreak = walletSnap.getLong("streakDays") ?: 0L
            val nextBalance = prevBalance + rewardJl
            tx.set(
                claimRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "taskId" to task.key,
                    "dateKey" to dateKey,
                    "amount" to rewardJl,
                    "claimedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "balance" to nextBalance,
                    "dailyEarned" to nextEarned,
                    "lastTaskDate" to dateKey,
                    "streakDays" to if (task == JlTaskId.DAILY_LOGIN) prevStreak + 1L else prevStreak,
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
                    "type" to "TASK_REWARD",
                    "delta" to rewardJl,
                    "reason" to "Task ${task.key} ($dateKey)",
                    "idempotencyKey" to claimId,
                    "referenceId" to refId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            CloudTaskClaimResponse(
                awarded = rewardJl,
                claimId = claimId,
                dateKey = dateKey,
                referenceId = refId,
                balance = nextBalance,
                dailyEarned = nextEarned
            )
        }.await()
    }

    /**
     * Admin-only atomic Firestore fallback for follower JL transfer when Cloud Functions are not deployed.
     * Strictly mirrors server caps (400 JL/day, 1600 JL/week, follow link, personal wallet isolation).
     */
    suspend fun adminTransferJlTransaction(
        senderUid: String,
        senderName: String,
        recipientUid: String,
        recipientName: String,
        amountJl: Long,
        giftNote: String,
        idempotencyKey: String
    ): Result<CloudTransferResponse> = runCatching {
        if (recipientUid.isBlank() || recipientUid == senderUid) {
            throw CloudEconomyException(CloudEconomyErrorType.INVALID_RECIPIENT, "INVALID_RECIPIENT")
        }
        if (amountJl <= 0L) {
            throw CloudEconomyException(CloudEconomyErrorType.INVALID_AMOUNT, "INVALID_AMOUNT")
        }
        val nowMs = System.currentTimeMillis()
        val dayKey = JlTaskId.algiersDateKey(nowMs)
        val weekKey = JlTaskId.algiersWeekKey(nowMs)
        val cleanNote = giftNote.trim().take(120)
        val senderWalletRef = db.collection("jl_wallets").document(senderUid)
        val recipientWalletRef = db.collection("jl_wallets").document(recipientUid)
        val limitsRef = db.collection("jl_transfer_limits").document(senderUid)
        val outTxRef = db.collection("jl_transactions").document()
        val inTxRef = db.collection("jl_transactions").document()
        val refId = outTxRef.id.take(10).uppercase()
        val followA = db.collection("users").document(senderUid).collection("following").document(recipientUid)
        val followB = db.collection("users").document(recipientUid).collection("following").document(senderUid)
        val followerA = db.collection("users").document(senderUid).collection("followers").document(recipientUid)
        val followerB = db.collection("users").document(recipientUid).collection("followers").document(senderUid)

        db.runTransaction { tx ->
            val fA = tx.get(followA).exists()
            val fB = tx.get(followB).exists()
            val frA = tx.get(followerA).exists()
            val frB = tx.get(followerB).exists()
            if (!(fA || fB || frA || frB)) {
                throw CloudEconomyException(CloudEconomyErrorType.FOLLOW_REQUIRED, "FOLLOW_REQUIRED")
            }
            val limitsSnap = tx.get(limitsRef)
            val prevDay = limitsSnap.getString("dayKey").orEmpty()
            val prevWeek = limitsSnap.getString("weekKey").orEmpty()
            val dailyUsed = if (prevDay == dayKey) (limitsSnap.getLong("dailyUsed") ?: 0L).coerceAtLeast(0L) else 0L
            val weeklyUsed = if (prevWeek == weekKey) (limitsSnap.getLong("weeklyUsed") ?: 0L).coerceAtLeast(0L) else 0L
            if (dailyUsed + amountJl > JlTaskId.DAILY_TRANSFER_CAP_JL) {
                throw CloudEconomyException(CloudEconomyErrorType.DAILY_CAP_EXCEEDED, "DAILY_TRANSFER_CAP_EXCEEDED")
            }
            if (weeklyUsed + amountJl > JlTaskId.WEEKLY_TRANSFER_CAP_JL) {
                throw CloudEconomyException(CloudEconomyErrorType.WEEKLY_CAP_EXCEEDED, "WEEKLY_TRANSFER_CAP_EXCEEDED")
            }
            val senderBal = (tx.get(senderWalletRef).getLong("balance") ?: 0L).coerceAtLeast(0L)
            val recipientBal = (tx.get(recipientWalletRef).getLong("balance") ?: 0L).coerceAtLeast(0L)
            if (senderBal < amountJl) {
                throw CloudEconomyException(CloudEconomyErrorType.INSUFFICIENT_JL, "INSUFFICIENT_JL")
            }
            val nextSenderBal = senderBal - amountJl
            val nextDailyUsed = dailyUsed + amountJl
            val nextWeeklyUsed = weeklyUsed + amountJl
            val noteSuffix = if (cleanNote.isNotBlank()) " — \"$cleanNote\"" else ""

            tx.set(
                senderWalletRef,
                mapOf("team" to "JLSN", "userId" to senderUid, "balance" to nextSenderBal, "updatedAt" to FieldValue.serverTimestamp()),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                recipientWalletRef,
                mapOf("team" to "JLSN", "userId" to recipientUid, "balance" to (recipientBal + amountJl), "updatedAt" to FieldValue.serverTimestamp()),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                limitsRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to senderUid,
                    "dayKey" to dayKey,
                    "dailyUsed" to nextDailyUsed,
                    "weekKey" to weekKey,
                    "weeklyUsed" to nextWeeklyUsed,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                outTxRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to senderUid,
                    "actorUid" to senderUid,
                    "counterpartyUid" to recipientUid,
                    "type" to "GIFT_SENT",
                    "delta" to -amountJl,
                    "reason" to "تحويل/إهداء إلى $recipientName$noteSuffix",
                    "note" to cleanNote,
                    "referenceId" to refId,
                    "idempotencyKey" to "${idempotencyKey}_out",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                inTxRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to recipientUid,
                    "actorUid" to senderUid,
                    "counterpartyUid" to senderUid,
                    "type" to "GIFT_RECEIVED",
                    "delta" to amountJl,
                    "reason" to "إهداء/تحويل من $senderName$noteSuffix",
                    "note" to cleanNote,
                    "referenceId" to refId,
                    "idempotencyKey" to "${idempotencyKey}_in",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                db.collection("users").document(recipientUid).collection("coach_inbox").document(inTxRef.id),
                mapOf(
                    "fromUid" to senderUid,
                    "fromName" to senderName,
                    "title" to "+$amountJl JL",
                    "body" to if (cleanNote.isNotBlank()) "$senderName: $cleanNote (#$refId)" else "$senderName (#$refId)",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            CloudTransferResponse(
                recipientUid = recipientUid,
                amountJl = amountJl,
                remainingBalance = nextSenderBal,
                dailyUsed = nextDailyUsed,
                weeklyUsed = nextWeeklyUsed,
                remainingDaily = (JlTaskId.DAILY_TRANSFER_CAP_JL - nextDailyUsed).coerceAtLeast(0L),
                remainingWeekly = (JlTaskId.WEEKLY_TRANSFER_CAP_JL - nextWeeklyUsed).coerceAtLeast(0L),
                dayKey = dayKey,
                weekKey = weekKey,
                referenceId = refId,
                idempotencyKey = idempotencyKey
            )
        }.await()
    }

    suspend fun updateSystemConfig(config: SystemConfig): Result<Unit> = runCatching {
        db.collection("system_config").document("jlsn").set(
            mapOf(
                "economyFrozen" to config.economyFrozen,
                "lootEnabled" to config.lootEnabled,
                "rareTokenEnabled" to config.rareTokenEnabled,
                "jourDrawEnabled" to config.jourDrawEnabled,
                "fridayDrawEnabled" to config.fridayDrawEnabled,
                "winLossDrawEnabled" to config.winLossDrawEnabled,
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

            val existingExpiryMs = maxOf(
                subSnap.getTimestamp("planExpiresAt")?.toDate()?.time ?: 0L,
                subSnap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
            )
            val baseStartMs = maxOf(System.currentTimeMillis(), existingExpiryMs)
            val newExpiryMs = baseStartMs + tier.durationDays * 86_400_000L
            val expTs = Timestamp(java.util.Date(newExpiryMs))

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
                    "activePlan" to tier.key,
                    "subscriptionTier" to tier.key,
                    "source" to "JL_PURCHASE",
                    "expiresAt" to expTs,
                    "planExpiresAt" to expTs,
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
            val expTs = Timestamp(java.util.Date(newExpiryMs))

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
                    "activePlan" to "JLNS_PLUS",
                    "subscriptionTier" to "JLNS_PLUS",
                    "expiresAt" to expTs,
                    "planExpiresAt" to expTs,
                    "jlnsPlusExpiresAt" to expTs,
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
        reason: String,
        idempotencyKey: String = "adm_jp_${targetUid}_${action}_${System.currentTimeMillis() / 10_000L}"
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
            if (idempotencyKey.isNotBlank() && subSnap.getString("jlnsPlusLastTxKey") == idempotencyKey) {
                throw IllegalStateException("DUPLICATE_TX")
            }
            val currentJpExpMs = subSnap.getTimestamp("jlnsPlusExpiresAt")?.toDate()?.time ?: 0L
            val currentPlanExpMs = maxOf(
                subSnap.getTimestamp("planExpiresAt")?.toDate()?.time ?: 0L,
                subSnap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
            )
            val currentFrozen = subSnap.getBoolean("jlnsPlusFrozen") ?: false
            val existingTier = PlanTier.fromKey(subSnap.getString("tier"))
            val nowMs = System.currentTimeMillis()

            val (nextExpiryMs, nextFrozen) = when (action) {
                "GRANT_EXTEND" -> {
                    val safeDays = durationDays.coerceIn(1L, 3650L)
                    // Always extend from max(currentExpiresAt, now) so active plans are never shortened.
                    val baseStart = maxOf(nowMs, currentJpExpMs, currentPlanExpMs)
                    (baseStart + safeDays * 86_400_000L) to false
                }
                "FREEZE" -> currentJpExpMs to true
                "UNFREEZE" -> currentJpExpMs to false
                "REVOKE" -> nowMs to false
                else -> throw IllegalArgumentException("INVALID_JLNS_PLUS_ACTION")
            }

            // Keep `tier` strictly inside firestore.rules enum ['FREE','WEEKLY','MONTHLY','YEARLY','PRO_JL'].
            val nextTierKey = when (action) {
                "REVOKE" -> PlanTier.FREE.key
                else -> existingTier.key
            }
            val nextActivePlan = when (action) {
                "GRANT_EXTEND" -> "JLNS_PLUS"
                "REVOKE" -> PlanTier.FREE.key
                else -> (subSnap.getString("activePlan") ?: subSnap.getString("subscriptionTier") ?: existingTier.key)
            }

            val payload = mutableMapOf<String, Any>(
                "team" to "JLSN",
                "userId" to targetUid,
                "tier" to nextTierKey,
                "activePlan" to nextActivePlan,
                "subscriptionTier" to nextActivePlan,
                "jlnsPlusFrozen" to nextFrozen,
                "jlnsPlusSource" to "ADMIN_$action",
                "jlnsPlusDurationDays" to durationDays.coerceIn(0L, 3650L),
                "jlnsPlusLastTxKey" to idempotencyKey,
                "adminReason" to cleanReason,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (action == "GRANT_EXTEND" || action == "REVOKE") {
                val expTs = Timestamp(java.util.Date(nextExpiryMs))
                payload["jlnsPlusExpiresAt"] = expTs
                payload["planExpiresAt"] = expTs
                payload["expiresAt"] = expTs
                payload["source"] = if (action == "GRANT_EXTEND") "ADMIN_GRANT" else "ADMIN_REVOKE"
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
                    "idempotencyKey" to idempotencyKey,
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
                    "details" to "[days=$durationDays, frozen=$nextFrozen, idem=$idempotencyKey] $cleanReason (ref #$refId)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            nextExpiryMs to nextFrozen
        }.await()
    }

    /**
     * Server-enforced Apex TKN customization purchase with role validation,
     * idempotencyKey double-charge prevention, receipt, and audit_logs entry.
     * Verified `jlns-admin` may fall back to atomic Firestore transaction if CF is not yet deployed.
     */
    suspend fun purchaseCustomItemWithApexTkn(
        uid: String,
        itemId: String,
        sectionKey: String,
        costApexTkn: Long,
        itemTitle: String,
        isVerifiedAdmin: Boolean,
        idempotencyKey: String = "custom_${uid}_${itemId}_${java.util.UUID.randomUUID().toString().take(8)}"
    ): Result<Long> {
        val cfRes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val projectId = runCatching { com.google.firebase.FirebaseApp.getInstance().options.projectId }.getOrNull().orEmpty()
                require(projectId.isNotBlank()) { "PROJECT_ID_MISSING" }
                val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser ?: error("UNAUTHENTICATED")
                val idToken = user.getIdToken(false).await().token.orEmpty()
                require(idToken.isNotBlank()) { "TOKEN_MISSING" }
                val endpoint = "https://$CLOUD_FUNCTIONS_REGION-$projectId.cloudfunctions.net/$PURCHASE_CUSTOM_ITEM_FUNCTION_NAME"
                val conn = (java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer $idToken")
                }
                val body = org.json.JSONObject().put(
                    "data",
                    org.json.JSONObject()
                        .put("itemId", itemId)
                        .put("sectionKey", sectionKey)
                        .put("idempotencyKey", idempotencyKey)
                ).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                conn.disconnect()
                if (code !in 200..299) {
                    val msg = runCatching { org.json.JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
                    error(if (!msg.isNullOrBlank()) msg else "HTTP_$code")
                }
                val r = org.json.JSONObject(raw).optJSONObject("result") ?: error("MALFORMED_RESPONSE")
                r.optLong("remainingApexTkn", 0L)
            }
        }
        if (cfRes.isSuccess) return cfRes
        val errMsg = cfRes.exceptionOrNull()?.message.orEmpty()
        val isNotDeployed = errMsg.contains("HTTP_404") ||
            errMsg.contains("HTTP_503") ||
            errMsg.contains("NOT_FOUND") ||
            errMsg.contains("UNAVAILABLE")
        if (isVerifiedAdmin && isNotDeployed) {
            return runCatching {
                val walletRef = db.collection("jl_wallets").document(uid)
                val txRef = db.collection("jl_transactions").document()
                val auditRef = db.collection("audit_logs").document()
                val refId = txRef.id.take(8).uppercase()
                db.runTransaction { tx ->
                    val snap = tx.get(walletRef)
                    val curOwned = (snap.get("ownedCustomItems") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    if (curOwned.contains(itemId)) throw IllegalStateException("ALREADY_OWNED")
                    val curRare = (snap.getLong("rareTokens") ?: 0L).coerceAtLeast(0L)
                    if (curRare < costApexTkn) throw IllegalStateException("INSUFFICIENT_APEX_TKN")
                    val nextRare = curRare - costApexTkn
                    val nextOwned = curOwned + itemId
                    tx.set(
                        walletRef,
                        mapOf(
                            "team" to "JLSN",
                            "userId" to uid,
                            "balance" to ((snap.getLong("balance") ?: 0L).coerceAtLeast(0L)),
                            "rareTokens" to nextRare,
                            "ownedCustomItems" to nextOwned,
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
                            "type" to "CUSTOM_ITEM",
                            "delta" to 0L,
                            "reason" to "Apex TKN (-$costApexTkn): $itemTitle",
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
                            "actorName" to "jlns-admin",
                            "actorRole" to "ADMIN",
                            "actionType" to "APEX_CUSTOM_ITEM_PURCHASE",
                            "targetLabel" to "$itemId ($sectionKey)",
                            "details" to "cost=$costApexTkn Apex TKN | ref=$refId | idem=$idempotencyKey",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nextRare
                }.await()
            }
        }
        return cfRes
    }

    companion object {
        const val PURCHASE_PLAN_FUNCTION_NAME = "purchasePlanWithJl"
        const val CLAIM_TASK_FUNCTION_NAME = "claimDailyTask"
        const val TRANSFER_JL_FUNCTION_NAME = "transferJlToFollower"
        const val PURCHASE_CUSTOM_ITEM_FUNCTION_NAME = "purchaseCustomItemWithApexTkn"
        const val CLOUD_FUNCTIONS_REGION = "us-central1"
        val ALLOWED_APEX_DURATION_DAYS = listOf(7, 15, 30, 90, 120, 365)
    }
}
