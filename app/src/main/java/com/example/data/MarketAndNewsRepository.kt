package com.example.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore repository for:
 *  - Member Marketplace (`/market_listings/{id}`)
 *  - Team News (`/team_news/{id}`)
 *  - Team Results (`/team_results/{id}`)
 *
 * SECURITY:
 *  - Marketplace listings ALWAYS start as `"pending_approval"`.
 *  - Only verified `jlns-admin` (`daiaareziouk86@gmail.com` / UID `O1MrBd5ctxecoX97JUuzkwgQjrX2` / email_verified)
 *    can approve/reject listings, publish/edit/pin official news, or approve/edit official results.
 *  - Every admin mutation executes inside a Firestore Transaction with mandatory reason (>= 3 chars)
 *    and appends an immutable record to `/audit_logs`.
 *  - Single-field queries avoid missing Firestore composite indexes on production projects.
 */
class MarketAndNewsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Authentication required")

    private fun requireSuperAdmin() {
        val user = auth.currentUser ?: throw IllegalStateException("Not signed in")
        require(SuperAdminPolicy.isSuperAdminUser(user)) { "Exclusive jlns-admin privilege required" }
    }

    // -------------------- Marketplace --------------------

    fun observePublicListings(): Flow<List<MarketListing>> = callbackFlow {
        val reg = db.collection("market_listings")
            .whereIn("status", listOf("approved", "sold"))
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(MarketListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyListings(sellerUid: String): Flow<List<MarketListing>> = callbackFlow {
        if (sellerUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("market_listings")
            .whereEqualTo("sellerUid", sellerUid)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(MarketListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllListingsForAdmin(): Flow<List<MarketListing>> = callbackFlow {
        val reg = db.collection("market_listings")
            .whereEqualTo("team", "JLSN")
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(MarketListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.orEmpty().sortedByDescending {
                    (if (it.status == "pending_approval") 1_000_000_000_000L else 0L) +
                        (it.createdAt?.toDate()?.time ?: 0L)
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun submitListing(
        seller: AthleteProfile,
        title: String,
        description: String,
        price: Double,
        hasDiscount: Boolean,
        discountMode: String,
        discountValue: Double,
        photosBase64: List<String>
    ): Result<Unit> {
        val path = "market_listings"
        return try {
            val uid = requireUid()
            val cleanTitle = title.trim().take(80)
            val cleanDesc = description.trim().take(800)
            require(cleanTitle.length >= 2 && cleanDesc.length >= 4 && price > 0.0) { "INVALID_LISTING" }
            val safeMode = if (discountMode.equals("FIXED", true)) "FIXED" else "PERCENT"
            val safeDisc = if (hasDiscount) discountValue.coerceAtLeast(0.0) else 0.0
            val finalPrice = computeMarketFinalPrice(price, hasDiscount, safeMode, safeDisc)
            val safePhotos = photosBase64.take(4).filter { it.length in 16..180_000 }

            db.collection(path).document().set(
                mapOf(
                    "team" to "JLSN",
                    "sellerUid" to uid,
                    "sellerName" to seller.displayName.ifBlank { "JLSN Member" }.take(60),
                    "sellerHandle" to seller.handle.ifBlank { "member" }.take(32),
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "price" to price,
                    "currency" to "DZD",
                    "hasDiscount" to hasDiscount,
                    "discountMode" to safeMode,
                    "discountValue" to safeDisc,
                    "finalPrice" to finalPrice,
                    "photosBase64" to safePhotos,
                    "status" to "pending_approval",
                    "reviewReason" to "",
                    "reviewedByUid" to "",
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

    suspend fun sellerToggleSoldOrResubmit(
        listing: MarketListing,
        markSold: Boolean? = null,
        resubmitForReview: Boolean = false
    ): Result<Unit> {
        val path = "market_listings/${listing.id}"
        return try {
            val uid = requireUid()
            require(listing.sellerUid == uid) { "SELLER_ONLY" }
            val ref = db.collection("market_listings").document(listing.id)
            val nextStatus = when {
                resubmitForReview -> "pending_approval"
                markSold == true -> "sold"
                else -> "approved"
            }
            ref.update(
                mapOf(
                    "status" to nextStatus,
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

    /**
     * Allows the seller to edit their listing fields and atomically return status to `pending_approval`
     * so `jlns-admin` must re-approve before edited content becomes public again.
     */
    suspend fun sellerUpdateAndResubmit(
        listing: MarketListing,
        title: String,
        description: String,
        price: Double,
        hasDiscount: Boolean,
        discountMode: String,
        discountValue: Double,
        photosBase64: List<String>
    ): Result<Unit> {
        val path = "market_listings/${listing.id}"
        return try {
            val uid = requireUid()
            require(listing.sellerUid == uid) { "SELLER_ONLY" }
            val cleanTitle = title.trim().take(80)
            val cleanDesc = description.trim().take(800)
            require(cleanTitle.length >= 2 && cleanDesc.length >= 4 && price > 0.0) { "INVALID_LISTING" }
            val safeMode = if (discountMode.equals("FIXED", true)) "FIXED" else "PERCENT"
            val safeDisc = if (hasDiscount) discountValue.coerceAtLeast(0.0) else 0.0
            val finalPrice = computeMarketFinalPrice(price, hasDiscount, safeMode, safeDisc)
            val safePhotos = photosBase64.take(4).filter { it.length in 16..180_000 }

            db.collection("market_listings").document(listing.id).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "price" to price,
                    "hasDiscount" to hasDiscount,
                    "discountMode" to safeMode,
                    "discountValue" to safeDisc,
                    "finalPrice" to finalPrice,
                    "photosBase64" to safePhotos,
                    "status" to "pending_approval",
                    "reviewReason" to "",
                    "reviewedByUid" to "",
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

    suspend fun adminReviewListingTransaction(
        actor: AthleteProfile,
        listing: MarketListing,
        approve: Boolean,
        reason: String
    ): Result<Unit> {
        val path = "market_listings/${listing.id}"
        return try {
            requireSuperAdmin()
            val adminUid = requireUid()
            val cleanReason = reason.trim().take(240)
            require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }
            require(listing.id.isNotBlank()) { "Invalid listing ID" }

            val ref = db.collection("market_listings").document(listing.id)
            val nextStatus = if (approve) "approved" else "rejected"
            // Deterministic Idempotency Key (safe for Firestore doc ID, zero duplicate audit logs on retry)
            val idempotencyKey = "mkt_${listing.id}_${nextStatus}_${cleanReason.hashCode().toUInt().toString(16)}"
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(100)
            val auditRef = db.collection("audit_logs").document(idempotencyKey)
            val safeTargetLabel = listing.title.trim().ifBlank { listing.id }.take(120)
            val safeActorName = actor.displayName.trim().ifBlank { "jlns-admin" }.take(60)
            val safeDetails = "idem=$idempotencyKey | seller=${listing.sellerUid} | $cleanReason".take(300)

            // Note: jlns-admin is explicitly allowed to approve/publish or reject even its own listing (no self-block).
            // Server enforcement is mirrored identically inside /firestore.rules (isJlnsAdmin()).
            db.runTransaction { tx ->
                val listingSnap = tx.get(ref)
                if (!listingSnap.exists()) {
                    throw IllegalStateException("Listing no longer exists")
                }
                val auditSnap = tx.get(auditRef)
                val alreadyApplied = listingSnap.getString("status") == nextStatus &&
                    listingSnap.getString("reviewReason") == cleanReason &&
                    listingSnap.getString("reviewedByUid") == adminUid
                if (alreadyApplied && auditSnap.exists()) {
                    return@runTransaction
                }

                tx.update(
                    ref,
                    mapOf(
                        "status" to nextStatus,
                        "reviewReason" to cleanReason,
                        "reviewedByUid" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (!auditSnap.exists()) {
                    // Keys match firestore.rules /audit_logs hasOnly(...) constraint exactly.
                    tx.set(
                        auditRef,
                        mapOf(
                            "team" to "JLSN",
                            "actorUid" to adminUid,
                            "actorName" to safeActorName,
                            "actorRole" to JlsnRole.ADMIN.key,
                            "actionType" to "MARKET_${nextStatus.uppercase()}",
                            "targetLabel" to safeTargetLabel,
                            "details" to safeDetails,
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

    // -------------------- Team News --------------------

    fun observeTeamNews(isAdmin: Boolean): Flow<List<TeamNewsItem>> = callbackFlow {
        val q = if (isAdmin) {
            db.collection("team_news").whereEqualTo("team", "JLSN").limit(80)
        } else {
            db.collection("team_news").whereEqualTo("status", "published").limit(60)
        }
        val reg = q.addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                doc.toObject(TeamNewsItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.copy(id = doc.id)
            }.orEmpty().sortedWith(
                compareByDescending<TeamNewsItem> { it.pinned }
                    .thenByDescending { it.status == "pending_review" }
                    .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
            )
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun submitTeamNews(
        actor: AthleteProfile,
        isAdmin: Boolean,
        title: String,
        body: String,
        category: String,
        pinned: Boolean,
        songTitle: String,
        songRefUrl: String,
        thumbnailBase64: String?,
        reason: String
    ): Result<Unit> {
        val path = "team_news"
        return try {
            val uid = requireUid()
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(1500)
            require(cleanTitle.length >= 2 && cleanBody.length >= 4) { "INVALID_NEWS" }
            val safeCat = if (category in listOf("official", "training", "report")) category else "official"
            val safeUrl = if (isSafeExternalHttpsUrl(songRefUrl)) songRefUrl.trim() else ""
            val safeThumb = thumbnailBase64?.takeIf { it.length in 16..260_000 }
            val initialStatus = if (isAdmin && SuperAdminPolicy.isSuperAdminUser(auth.currentUser)) "published" else "pending_review"

            val newsRef = db.collection(path).document()
            val payload = mutableMapOf<String, Any>(
                "team" to "JLSN",
                "authorUid" to uid,
                "authorName" to actor.displayName.ifBlank { "JLSN Member" }.take(60),
                "title" to cleanTitle,
                "body" to cleanBody,
                "category" to safeCat,
                "pinned" to (initialStatus == "published" && pinned),
                "songTitle" to songTitle.trim().take(80),
                "songRefUrl" to safeUrl,
                "status" to initialStatus,
                "reviewReason" to if (initialStatus == "published") reason.trim().take(240) else "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeThumb != null) payload["thumbnailBase64"] = safeThumb

            if (initialStatus == "published") {
                val cleanReason = reason.trim().take(240)
                require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }
                val auditRef = db.collection("audit_logs").document()
                db.runTransaction { tx ->
                    tx.set(newsRef, payload)
                    tx.set(
                        auditRef,
                        mapOf(
                            "team" to "JLSN",
                            "actorUid" to uid,
                            "actorName" to actor.displayName.ifBlank { "jlns-admin" }.take(60),
                            "actorRole" to JlsnRole.ADMIN.key,
                            "actionType" to "TEAM_NEWS_PUBLISHED",
                            "targetLabel" to cleanTitle,
                            "details" to cleanReason,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
            } else {
                newsRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminManageNewsTransaction(
        actor: AthleteProfile,
        item: TeamNewsItem,
        newStatus: String? = null,
        togglePin: Boolean? = null,
        reason: String
    ): Result<Unit> {
        val path = "team_news/${item.id}"
        return try {
            requireSuperAdmin()
            val adminUid = requireUid()
            val cleanReason = reason.trim().take(240)
            require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }

            val ref = db.collection("team_news").document(item.id)
            val auditRef = db.collection("audit_logs").document()
            db.runTransaction { tx ->
                val updates = mutableMapOf<String, Any>(
                    "reviewReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (newStatus != null) updates["status"] = newStatus
                if (togglePin != null) updates["pinned"] = togglePin
                tx.update(ref, updates)
                tx.set(
                    auditRef,
                    mapOf(
                        "team" to "JLSN",
                        "actorUid" to adminUid,
                        "actorName" to actor.displayName.ifBlank { "jlns-admin" }.take(60),
                        "actorRole" to JlsnRole.ADMIN.key,
                        "actionType" to "TEAM_NEWS_UPDATED",
                        "targetLabel" to item.title.take(120),
                        "details" to "status=${newStatus ?: item.status} pin=${togglePin ?: item.pinned} | $cleanReason".take(300),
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

    suspend fun adminEditNewsTransaction(
        actor: AthleteProfile,
        item: TeamNewsItem,
        title: String,
        body: String,
        category: String,
        pinned: Boolean,
        songTitle: String,
        songRefUrl: String,
        thumbnailBase64: String?,
        reason: String
    ): Result<Unit> {
        val path = "team_news/${item.id}"
        return try {
            requireSuperAdmin()
            val adminUid = requireUid()
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(1500)
            val cleanReason = reason.trim().take(240)
            require(cleanTitle.length >= 2 && cleanBody.length >= 4) { "INVALID_NEWS" }
            require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }
            val safeCat = if (category in listOf("official", "training", "report")) category else "official"
            val safeUrl = if (isSafeExternalHttpsUrl(songRefUrl)) songRefUrl.trim() else ""
            val safeThumb = thumbnailBase64?.takeIf { it.length in 16..260_000 }

            val ref = db.collection("team_news").document(item.id)
            val auditRef = db.collection("audit_logs").document()
            db.runTransaction { tx ->
                val updates = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "category" to safeCat,
                    "pinned" to pinned,
                    "songTitle" to songTitle.trim().take(80),
                    "songRefUrl" to safeUrl,
                    "reviewReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeThumb != null) {
                    updates["thumbnailBase64"] = safeThumb
                } else {
                    updates["thumbnailBase64"] = FieldValue.delete()
                }
                tx.update(ref, updates)
                tx.set(
                    auditRef,
                    mapOf(
                        "team" to "JLSN",
                        "actorUid" to adminUid,
                        "actorName" to actor.displayName.ifBlank { "jlns-admin" }.take(60),
                        "actorRole" to JlsnRole.ADMIN.key,
                        "actionType" to "TEAM_NEWS_EDITED",
                        "targetLabel" to cleanTitle,
                        "details" to "pin=$pinned cat=$safeCat | $cleanReason".take(300),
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

    // -------------------- Team Results --------------------

    fun observeTeamResults(isAdmin: Boolean): Flow<List<TeamResultItem>> = callbackFlow {
        val q = if (isAdmin) {
            db.collection("team_results").whereEqualTo("team", "JLSN").limit(80)
        } else {
            db.collection("team_results")
                .whereIn("status", listOf("official", "win", "podium"))
                .limit(60)
        }
        val reg = q.addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                doc.toObject(TeamResultItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.copy(id = doc.id)
            }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun submitTeamResult(
        actor: AthleteProfile,
        isAdmin: Boolean,
        eventTitle: String,
        opponent: String,
        resultValue: String,
        dateLabel: String,
        season: String,
        competitionType: String,
        desiredStatus: String,
        reason: String
    ): Result<Unit> {
        val path = "team_results"
        return try {
            val uid = requireUid()
            val cleanEvent = eventTitle.trim().take(100)
            val cleanRes = resultValue.trim().take(60)
            require(cleanEvent.length >= 2 && cleanRes.isNotBlank()) { "INVALID_RESULT" }
            val safeComp = if (competitionType in listOf("track", "relay", "friendly", "championship")) competitionType else "track"
            val adminVerified = isAdmin && SuperAdminPolicy.isSuperAdminUser(auth.currentUser)
            val status = if (adminVerified) {
                if (desiredStatus in listOf("official", "win", "podium")) desiredStatus else "official"
            } else {
                "pending_review"
            }

            val ref = db.collection(path).document()
            val payload = mapOf(
                "team" to "JLSN",
                "authorUid" to uid,
                "authorName" to actor.displayName.ifBlank { "JLSN Member" }.take(60),
                "eventTitle" to cleanEvent,
                "opponent" to opponent.trim().take(80),
                "resultValue" to cleanRes,
                "dateLabel" to dateLabel.trim().take(40),
                "season" to season.trim().ifBlank { "2026" }.take(16),
                "competitionType" to safeComp,
                "status" to status,
                "reviewReason" to if (adminVerified) reason.trim().take(240) else "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (adminVerified) {
                val cleanReason = reason.trim().take(240)
                require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }
                val auditRef = db.collection("audit_logs").document()
                db.runTransaction { tx ->
                    tx.set(ref, payload)
                    tx.set(
                        auditRef,
                        mapOf(
                            "team" to "JLSN",
                            "actorUid" to uid,
                            "actorName" to actor.displayName.ifBlank { "jlns-admin" }.take(60),
                            "actorRole" to JlsnRole.ADMIN.key,
                            "actionType" to "TEAM_RESULT_APPROVED",
                            "targetLabel" to cleanEvent,
                            "details" to "$cleanRes | $cleanReason".take(300),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
            } else {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminManageResultTransaction(
        actor: AthleteProfile,
        item: TeamResultItem,
        newStatus: String,
        reason: String
    ): Result<Unit> {
        val path = "team_results/${item.id}"
        return try {
            requireSuperAdmin()
            val adminUid = requireUid()
            val cleanReason = reason.trim().take(240)
            require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }

            val ref = db.collection("team_results").document(item.id)
            val auditRef = db.collection("audit_logs").document()
            db.runTransaction { tx ->
                tx.update(
                    ref,
                    mapOf(
                        "status" to newStatus,
                        "reviewReason" to cleanReason,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    auditRef,
                    mapOf(
                        "team" to "JLSN",
                        "actorUid" to adminUid,
                        "actorName" to actor.displayName.ifBlank { "jlns-admin" }.take(60),
                        "actorRole" to JlsnRole.ADMIN.key,
                        "actionType" to "TEAM_RESULT_UPDATED",
                        "targetLabel" to item.eventTitle.take(120),
                        "details" to "status=$newStatus | $cleanReason".take(300),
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

    suspend fun adminEditResultTransaction(
        actor: AthleteProfile,
        item: TeamResultItem,
        eventTitle: String,
        opponent: String,
        resultValue: String,
        dateLabel: String,
        season: String,
        competitionType: String,
        status: String,
        reason: String
    ): Result<Unit> {
        val path = "team_results/${item.id}"
        return try {
            requireSuperAdmin()
            val adminUid = requireUid()
            val cleanEvent = eventTitle.trim().take(100)
            val cleanRes = resultValue.trim().take(60)
            val cleanReason = reason.trim().take(240)
            require(cleanEvent.length >= 2 && cleanRes.isNotBlank()) { "INVALID_RESULT" }
            require(cleanReason.length >= 3) { "Reason required (min 3 chars)" }
            val safeComp = if (competitionType in listOf("track", "relay", "friendly", "championship")) competitionType else "track"
            val safeStatus = if (status in listOf("official", "win", "podium", "pending_review", "rejected")) status else item.status

            val ref = db.collection("team_results").document(item.id)
            val auditRef = db.collection("audit_logs").document()
            db.runTransaction { tx ->
                tx.update(
                    ref,
                    mapOf(
                        "eventTitle" to cleanEvent,
                        "opponent" to opponent.trim().take(80),
                        "resultValue" to cleanRes,
                        "dateLabel" to dateLabel.trim().take(40),
                        "season" to season.trim().ifBlank { "2026" }.take(16),
                        "competitionType" to safeComp,
                        "status" to safeStatus,
                        "reviewReason" to cleanReason,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    auditRef,
                    mapOf(
                        "team" to "JLSN",
                        "actorUid" to adminUid,
                        "actorName" to actor.displayName.ifBlank { "jlns-admin" }.take(60),
                        "actorRole" to JlsnRole.ADMIN.key,
                        "actionType" to "TEAM_RESULT_EDITED",
                        "targetLabel" to cleanEvent,
                        "details" to "$cleanRes status=$safeStatus | $cleanReason".take(300),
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
}
