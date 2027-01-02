package com.example.data

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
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
 * Firestore & Cloud Functions Repository for Profile-Linked Sports Cards.
 *
 * SECURITY:
 *  - Regular user purchases go strictly through `purchaseProfileCardWithJl` Cloud Function
 *    (`us-central1`) so clients NEVER edit JL balances or forge ownership/serial numbers.
 *  - Verified `jlns-admin` (`daiaareziouk86@gmail.com` | UID `O1MrBd5ctxecoX97JUuzkwgQjrX2`)
 *    performs catalog CRUD, grants, freezes, unfreezes, and revocations inside atomic
 *    `db.runTransaction` with mandatory `adminReason` (>= 3 chars) and `audit_logs` entry.
 *  - Card owners can ONLY toggle `isPinned` on their own ACTIVE card (enforced in `/firestore.rules`).
 */
class ProfileCardsRepository(private val db: FirebaseFirestore) {

    fun observePublishedCatalog(): Flow<List<ProfileCardCatalogItem>> = callbackFlow {
        val reg = db.collection("profile_cards_catalog")
            .whereEqualTo("isPublished", true)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(ProfileCardCatalogItem::class.java)?.copy(id = doc.id)
                }.orEmpty()
                    .filter { it.isVisibleInStore }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllCatalogForAdmin(): Flow<List<ProfileCardCatalogItem>> = callbackFlow {
        val reg = db.collection("profile_cards_catalog")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(ProfileCardCatalogItem::class.java)?.copy(id = doc.id)
                }.orEmpty().sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyOwnedCards(uid: String): Flow<List<UserOwnedCard>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val reg = db.collection("user_owned_cards")
            .whereEqualTo("ownerUid", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(UserOwnedCard::class.java)?.copy(id = doc.id)
                }.orEmpty().sortedWith(
                    compareByDescending<UserOwnedCard> { it.isPinned }
                        .thenByDescending { it.acquiredAt?.toDate()?.time ?: 0L }
                )
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePinnedCardForUser(uid: String): Flow<UserOwnedCard?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val reg = db.collection("user_owned_cards")
            .whereEqualTo("ownerUid", uid)
            .whereEqualTo("isPinned", true)
            .whereEqualTo("status", CardOwnershipStatus.ACTIVE.key)
            .limit(1)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val card = snap?.documents?.firstOrNull()?.let { doc ->
                    doc.toObject(UserOwnedCard::class.java)?.copy(id = doc.id)
                }
                trySend(card)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllOwnedCardsForAdmin(): Flow<List<UserOwnedCard>> = callbackFlow {
        val reg = db.collection("user_owned_cards")
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(UserOwnedCard::class.java)?.copy(id = doc.id)
                }.orEmpty().sortedByDescending { it.acquiredAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /**
     * Manual JL purchase using server-side Cloud Function `purchaseProfileCardWithJl`.
     * Verified `jlns-admin` can fall back to atomic Firestore transaction if CF is not yet deployed.
     */
    suspend fun purchaseCard(
        uid: String,
        card: ProfileCardCatalogItem,
        isVerifiedAdmin: Boolean,
        idempotencyKey: String = "cardbuy_${uid}_${card.id}_${UUID.randomUUID().toString().take(8)}"
    ): Result<CardPurchaseReceipt> {
        val cfRes = callPurchaseCardFunction(card.id, idempotencyKey)
        if (cfRes.isSuccess) return cfRes
        val errMsg = cfRes.exceptionOrNull()?.message.orEmpty()
        val isNotDeployed = errMsg.contains("HTTP_404") ||
            errMsg.contains("HTTP_503") ||
            errMsg.contains("NOT_FOUND") ||
            errMsg.contains("UNAVAILABLE")
        if (isVerifiedAdmin && isNotDeployed) {
            return adminFallbackPurchaseTransaction(uid, card.id, idempotencyKey)
        }
        return cfRes
    }

    private suspend fun callPurchaseCardFunction(
        cardId: String,
        idempotencyKey: String
    ): Result<CardPurchaseReceipt> = withContext(Dispatchers.IO) {
        runCatching {
            val projectId = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull().orEmpty()
            require(projectId.isNotBlank()) { "PROJECT_ID_MISSING" }
            val user = FirebaseAuth.getInstance().currentUser ?: error("UNAUTHENTICATED")
            val idToken = user.getIdToken(false).await().token.orEmpty()
            require(idToken.isNotBlank()) { "TOKEN_MISSING" }
            val endpoint = "https://us-central1-$projectId.cloudfunctions.net/purchaseProfileCardWithJl"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            val body = JSONObject().put(
                "data",
                JSONObject()
                    .put("cardId", cardId)
                    .put("idempotencyKey", idempotencyKey)
            ).toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(raw).optJSONObject("error")?.optString("message") }.getOrNull()
                error(if (!msg.isNullOrBlank()) msg else "HTTP_$code")
            }
            val r = JSONObject(raw).optJSONObject("result") ?: error("MALFORMED_RESPONSE")
            CardPurchaseReceipt(
                ownershipId = r.optString("ownershipId"),
                cardId = r.optString("cardId"),
                cardTitle = r.optString("cardTitle"),
                serialNumber = r.optLong("serialNumber", 1L),
                verificationId = r.optString("verificationId"),
                editionStamp = r.optString("editionStamp", "S27-V1"),
                paidJl = r.optLong("paidJl", 0L),
                remainingJl = r.optLong("remainingJl", 0L),
                referenceId = r.optString("referenceId"),
                idempotencyKey = r.optString("idempotencyKey")
            )
        }
    }

    private suspend fun adminFallbackPurchaseTransaction(
        uid: String,
        cardId: String,
        idempotencyKey: String
    ): Result<CardPurchaseReceipt> = runCatching {
        val ownershipId = ProfileCardsPolicy.ownershipDocId(uid, cardId)
        val cardRef = db.collection("profile_cards_catalog").document(cardId)
        val walletRef = db.collection("jl_wallets").document(uid)
        val ownedRef = db.collection("user_owned_cards").document(ownershipId)
        val txRef = db.collection("jl_transactions").document()
        val auditRef = db.collection("audit_logs").document()
        val refId = ProfileCardsPolicy.newReferenceId()

        db.runTransaction { tx ->
            val ownedSnap = tx.get(ownedRef)
            if (ownedSnap.exists()) throw IllegalStateException("CARD_ALREADY_OWNED")
            val cardSnap = tx.get(cardRef)
            if (!cardSnap.exists()) throw IllegalStateException("CARD_NOT_FOUND")
            val price = (cardSnap.getLong("priceJl") ?: 0L).coerceAtLeast(0L)
            val maxSupply = (cardSnap.getLong("maxSupply") ?: 0L).coerceAtLeast(0L)
            val minted = (cardSnap.getLong("mintedCount") ?: 0L).coerceAtLeast(0L)
            if (maxSupply > 0L && minted >= maxSupply) throw IllegalStateException("CARD_SOLD_OUT")
            val walletSnap = tx.get(walletRef)
            if (walletSnap.getBoolean("frozen") == true) throw IllegalStateException("WALLET_FROZEN")
            val balance = (walletSnap.getLong("balance") ?: 0L).coerceAtLeast(0L)
            if (balance < price) throw IllegalStateException("INSUFFICIENT_JL")

            val nextBalance = balance - price
            val serial = minted + 1L
            val edition = cardSnap.getString("editionStamp").orEmpty().ifBlank { "S27-V1" }
            val verifyId = ProfileCardsPolicy.computeVerificationId(uid, cardId, edition, serial)
            val title = cardSnap.getString("title").orEmpty()

            tx.set(
                walletRef,
                mapOf("team" to "JLSN", "userId" to uid, "balance" to nextBalance, "updatedAt" to FieldValue.serverTimestamp()),
                SetOptions.merge()
            )
            tx.update(cardRef, mapOf("mintedCount" to serial, "updatedReason" to "Card mint #$serial", "updatedAt" to FieldValue.serverTimestamp()))
            tx.set(
                ownedRef,
                mapOf(
                    "team" to "JLSN",
                    "ownerUid" to uid,
                    "cardId" to cardId,
                    "cardTitle" to title,
                    "cardSubtitle" to cardSnap.getString("subtitle").orEmpty(),
                    "category" to cardSnap.getString("category").orEmpty().ifBlank { CardCategory.PERFORMANCE_IDENTITY.key },
                    "rarity" to cardSnap.getString("rarity").orEmpty().ifBlank { CardRarity.BASIC.key },
                    "seasonTag" to cardSnap.getString("seasonTag").orEmpty().ifBlank { "2027" },
                    "editionStamp" to edition,
                    "serialNumber" to serial,
                    "verificationId" to verifyId,
                    "accentHex" to cardSnap.getString("accentHex").orEmpty().ifBlank { "FF6B2C" },
                    "secondaryHex" to cardSnap.getString("secondaryHex").orEmpty().ifBlank { "FFB74D" },
                    "emblemKey" to cardSnap.getString("emblemKey").orEmpty().ifBlank { "flame" },
                    "status" to CardOwnershipStatus.ACTIVE.key,
                    "isPinned" to false,
                    "paidJl" to price,
                    "referenceId" to refId,
                    "idempotencyKey" to idempotencyKey,
                    "grantedByAdmin" to false,
                    "adminReason" to "Admin purchase #$serial",
                    "acquiredAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "actorUid" to uid,
                    "type" to "CARD_PURCHASE",
                    "delta" to -price,
                    "reason" to "Card: $title (#$serial)",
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
                    "actionType" to "CARD_PURCHASE",
                    "targetLabel" to "$cardId#$serial",
                    "details" to "paid=$price verify=$verifyId ref=$refId idem=$idempotencyKey",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            CardPurchaseReceipt(ownershipId, cardId, title, serial, verifyId, edition, price, nextBalance, refId, idempotencyKey)
        }.await()
    }

    /**
     * Pins or unpins an ACTIVE owned card on the owner's Profile ID.
     * Unpins any previously pinned card owned by the same user atomically.
     */
    suspend fun togglePinOwnedCard(
        ownerUid: String,
        targetCard: UserOwnedCard,
        pin: Boolean,
        allMyCards: List<UserOwnedCard>
    ): Result<Unit> = runCatching {
        require(targetCard.ownerUid == ownerUid && targetCard.isActive) { "CARD_NOT_ACTIVE" }
        val batch = db.batch()
        if (pin) {
            allMyCards.filter { it.isPinned && it.id != targetCard.id }.forEach { other ->
                batch.update(
                    db.collection("user_owned_cards").document(other.id),
                    mapOf("isPinned" to false, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
        }
        batch.update(
            db.collection("user_owned_cards").document(targetCard.id),
            mapOf("isPinned" to pin, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
    }

    // ---------------- Exclusive jlns-admin Catalog & Ownership Operations ----------------

    suspend fun adminUpsertCatalogCard(
        adminUid: String,
        card: ProfileCardCatalogItem,
        adminReason: String
    ): Result<String> = runCatching {
        val cleanReason = adminReason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        require(card.title.trim().length >= 2) { "TITLE_REQUIRED" }
        val docId = card.id.ifBlank { "card_${UUID.randomUUID().toString().take(8)}" }
        val cardRef = db.collection("profile_cards_catalog").document(docId)
        val auditRef = db.collection("audit_logs").document()

        db.runTransaction { tx ->
            val snap = tx.get(cardRef)
            val existingMinted = if (snap.exists()) (snap.getLong("mintedCount") ?: 0L) else 0L
            tx.set(
                cardRef,
                mapOf(
                    "team" to "JLSN",
                    "title" to card.title.trim().take(60),
                    "subtitle" to card.subtitle.trim().take(120),
                    "description" to card.description.trim().take(240),
                    "category" to card.category,
                    "rarity" to card.rarity,
                    "priceJl" to card.priceJl.coerceIn(0L, 1_000_000L),
                    "maxSupply" to card.maxSupply.coerceIn(0L, 1_000_000L),
                    "mintedCount" to existingMinted,
                    "seasonTag" to card.seasonTag.trim().take(20).ifBlank { "2027" },
                    "editionStamp" to card.editionStamp.trim().take(24).ifBlank { "S27-V1" },
                    "accentHex" to card.accentHex.ifBlank { "FF6B2C" },
                    "secondaryHex" to card.secondaryHex.ifBlank { "FFB74D" },
                    "emblemKey" to card.emblemKey.ifBlank { "flame" },
                    "isPublished" to card.isPublished,
                    "isHidden" to card.isHidden,
                    "createdBy" to (if (snap.exists()) snap.getString("createdBy").orEmpty() else adminUid),
                    "updatedReason" to cleanReason,
                    "createdAt" to (snap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to adminUid,
                    "actorName" to "jlns-admin",
                    "actorRole" to "ADMIN",
                    "actionType" to if (snap.exists()) "CARD_CATALOG_UPDATED" else "CARD_CATALOG_CREATED",
                    "targetLabel" to "${card.title} ($docId)",
                    "details" to "price=${card.priceJl} rarity=${card.rarity} supply=${card.maxSupply} hidden=${card.isHidden} | $cleanReason",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            docId
        }.await()
    }

    suspend fun adminDeleteCatalogCard(
        adminUid: String,
        card: ProfileCardCatalogItem,
        adminReason: String
    ): Result<Unit> = runCatching {
        val cleanReason = adminReason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        val batch = db.batch()
        batch.delete(db.collection("profile_cards_catalog").document(card.id))
        batch.set(
            db.collection("audit_logs").document(),
            mapOf(
                "team" to "JLSN",
                "actorUid" to adminUid,
                "actorName" to "jlns-admin",
                "actorRole" to "ADMIN",
                "actionType" to "CARD_CATALOG_DELETED",
                "targetLabel" to "${card.title} (${card.id})",
                "details" to cleanReason,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun adminGrantCard(
        adminUid: String,
        targetUid: String,
        card: ProfileCardCatalogItem,
        adminReason: String
    ): Result<String> = runCatching {
        val cleanReason = adminReason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        require(targetUid.isNotBlank()) { "TARGET_REQUIRED" }
        val ownershipId = ProfileCardsPolicy.ownershipDocId(targetUid, card.id)
        val cardRef = db.collection("profile_cards_catalog").document(card.id)
        val ownedRef = db.collection("user_owned_cards").document(ownershipId)
        val auditRef = db.collection("audit_logs").document()
        val refId = ProfileCardsPolicy.newReferenceId()

        db.runTransaction { tx ->
            if (tx.get(ownedRef).exists()) throw IllegalStateException("CARD_ALREADY_OWNED")
            val cardSnap = tx.get(cardRef)
            val minted = (cardSnap.getLong("mintedCount") ?: 0L).coerceAtLeast(0L)
            val serial = minted + 1L
            val edition = card.editionStamp.ifBlank { "S27-V1" }
            val verifyId = ProfileCardsPolicy.computeVerificationId(targetUid, card.id, edition, serial)

            if (cardSnap.exists()) {
                tx.update(cardRef, mapOf("mintedCount" to serial, "updatedReason" to "Admin grant #$serial", "updatedAt" to FieldValue.serverTimestamp()))
            }
            tx.set(
                ownedRef,
                mapOf(
                    "team" to "JLSN",
                    "ownerUid" to targetUid,
                    "cardId" to card.id,
                    "cardTitle" to card.title,
                    "cardSubtitle" to card.subtitle,
                    "category" to card.category,
                    "rarity" to card.rarity,
                    "seasonTag" to card.seasonTag,
                    "editionStamp" to edition,
                    "serialNumber" to serial,
                    "verificationId" to verifyId,
                    "accentHex" to card.accentHex,
                    "secondaryHex" to card.secondaryHex,
                    "emblemKey" to card.emblemKey,
                    "status" to CardOwnershipStatus.ACTIVE.key,
                    "isPinned" to false,
                    "paidJl" to 0L,
                    "referenceId" to refId,
                    "idempotencyKey" to "admgrant_${ownershipId}_$refId",
                    "grantedByAdmin" to true,
                    "adminReason" to cleanReason,
                    "acquiredAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to adminUid,
                    "actorName" to "jlns-admin",
                    "actorRole" to "ADMIN",
                    "actionType" to "CARD_ADMIN_GRANT",
                    "targetLabel" to "$targetUid:${card.id}#$serial",
                    "details" to "verify=$verifyId | $cleanReason",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            ownershipId
        }.await()
    }

    suspend fun adminUpdateOwnershipStatus(
        adminUid: String,
        ownedCard: UserOwnedCard,
        newStatus: CardOwnershipStatus,
        adminReason: String
    ): Result<Unit> = runCatching {
        val cleanReason = adminReason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        val ownedRef = db.collection("user_owned_cards").document(ownedCard.id)
        val auditRef = db.collection("audit_logs").document()

        db.runTransaction { tx ->
            if (!tx.get(ownedRef).exists()) throw IllegalStateException("CARD_NOT_FOUND")
            tx.update(
                ownedRef,
                mapOf(
                    "status" to newStatus.key,
                    "isPinned" to if (newStatus == CardOwnershipStatus.ACTIVE) ownedCard.isPinned else false,
                    "adminReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to adminUid,
                    "actorName" to "jlns-admin",
                    "actorRole" to "ADMIN",
                    "actionType" to "CARD_STATUS_${newStatus.key}",
                    "targetLabel" to "${ownedCard.ownerUid}:${ownedCard.cardId}${ownedCard.formattedSerial}",
                    "details" to "prev=${ownedCard.status} new=${newStatus.key} | $cleanReason",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }
}
