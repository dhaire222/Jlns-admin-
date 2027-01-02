package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import java.security.MessageDigest
import java.util.UUID

/**
 * Profile-Linked Sports Cards Store & Ownership Models.
 *
 * SECURITY ARCHITECTURE:
 *  - ZERO hardcoded default cards: catalog starts empty until verified `jlns-admin`
 *    (`daiaareziouk86@gmail.com` | UID `O1MrBd5ctxecoX97JUuzkwgQjrX2`, `email_verified == true`)
 *    creates, publishes, edits, hides, or deletes cards from inside the app.
 *  - Every owned card is bound directly to `ownerUid` (Profile ID) with deterministic
 *    document ID `${ownerUid}_${cardId}`, sequential `serialNumber`, `editionStamp`,
 *    and SHA-256 `verificationId` tying ownership to the Profile ID.
 *  - Live sports stats & cosmetic title are ALWAYS synced from `AthleteProfile` at render time
 *    without requiring repurchase.
 *  - Client rules in `/firestore.rules` strictly reject transferring ownership, editing
 *    `ownerUid`/`serialNumber`/`verificationId`/`paidJl`/`status`, or mutating JL balances directly.
 */

enum class CardRarity(val key: String) {
    BASIC("basic"),
    RARE("rare"),
    EPIC("epic"),
    SEASONAL_LIMITED("seasonal_limited");

    companion object {
        fun fromKey(raw: String?): CardRarity =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: BASIC
    }
}

enum class CardCategory(val key: String) {
    PERFORMANCE_IDENTITY("performance_identity"),
    SEASON("season"),
    TEAM("team"),
    ACHIEVEMENT("achievement"),
    DISPLAY_FRAME("display_frame");

    companion object {
        fun fromKey(raw: String?): CardCategory =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: PERFORMANCE_IDENTITY
    }
}

enum class CardOwnershipStatus(val key: String) {
    ACTIVE("ACTIVE"),
    FROZEN("FROZEN"),
    REVOKED("REVOKED");

    companion object {
        fun fromKey(raw: String?): CardOwnershipStatus =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

@Keep
data class ProfileCardCatalogItem(
    val id: String = "",
    val team: String = "JLSN",
    val title: String = "",
    val subtitle: String = "",
    val description: String = "",
    val category: String = CardCategory.PERFORMANCE_IDENTITY.key,
    val rarity: String = CardRarity.BASIC.key,
    val priceJl: Long = 100L,
    val maxSupply: Long = 0L, // 0 = unlimited
    val mintedCount: Long = 0L,
    val seasonTag: String = "2027",
    val editionStamp: String = "S27-V1",
    val accentHex: String = "FF6B2C",
    val secondaryHex: String = "FFB74D",
    val emblemKey: String = "flame",
    val isPublished: Boolean = true,
    val isHidden: Boolean = false,
    val createdBy: String = "",
    val updatedReason: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val rarityEnum: CardRarity get() = CardRarity.fromKey(rarity)
    val categoryEnum: CardCategory get() = CardCategory.fromKey(category)
    val isSoldOut: Boolean get() = maxSupply > 0L && mintedCount >= maxSupply
    val remainingSupply: Long? get() = if (maxSupply > 0L) (maxSupply - mintedCount).coerceAtLeast(0L) else null
    val isVisibleInStore: Boolean get() = isPublished && !isHidden
}

@Keep
data class UserOwnedCard(
    val id: String = "", // Deterministic: "${ownerUid}_${cardId}"
    val team: String = "JLSN",
    val ownerUid: String = "",
    val cardId: String = "",
    val cardTitle: String = "",
    val cardSubtitle: String = "",
    val category: String = CardCategory.PERFORMANCE_IDENTITY.key,
    val rarity: String = CardRarity.BASIC.key,
    val seasonTag: String = "2027",
    val editionStamp: String = "S27-V1",
    val serialNumber: Long = 1L,
    val verificationId: String = "", // Deterministic hash linking cardId + ownerUid + serial + edition
    val accentHex: String = "FF6B2C",
    val secondaryHex: String = "FFB74D",
    val emblemKey: String = "flame",
    val status: String = CardOwnershipStatus.ACTIVE.key, // ACTIVE | FROZEN | REVOKED
    val isPinned: Boolean = false,
    val paidJl: Long = 0L,
    val referenceId: String = "",
    val idempotencyKey: String = "",
    val grantedByAdmin: Boolean = false,
    val adminReason: String = "",
    val acquiredAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val rarityEnum: CardRarity get() = CardRarity.fromKey(rarity)
    val categoryEnum: CardCategory get() = CardCategory.fromKey(category)
    val statusEnum: CardOwnershipStatus get() = CardOwnershipStatus.fromKey(status)
    val isActive: Boolean get() = statusEnum == CardOwnershipStatus.ACTIVE
    val formattedSerial: String get() = "#${serialNumber.coerceAtLeast(1L).toString().padStart(4, '0')}"
}

data class CardPurchaseReceipt(
    val ownershipId: String,
    val cardId: String,
    val cardTitle: String,
    val serialNumber: Long,
    val verificationId: String,
    val editionStamp: String,
    val paidJl: Long,
    val remainingJl: Long,
    val referenceId: String,
    val idempotencyKey: String
)

object ProfileCardsPolicy {
    fun ownershipDocId(ownerUid: String, cardId: String): String =
        "${ownerUid.trim()}_${cardId.trim()}"

    fun shortProfileId(uid: String): String =
        uid.trim().take(8).uppercase().ifBlank { "JLSN" }

    /**
     * Generates a deterministic, tamper-evident verification ID tied to the Profile ID,
     * card ID, edition stamp, and sequential serial number.
     */
    fun computeVerificationId(
        ownerUid: String,
        cardId: String,
        editionStamp: String,
        serialNumber: Long
    ): String {
        val raw = "JLSN-CARD|$ownerUid|$cardId|$editionStamp|$serialNumber"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02X".format(it) }
        return "JL-${hex.take(4)}-${hex.substring(4, 8)}"
    }

    fun newReferenceId(): String = UUID.randomUUID().toString().take(8).uppercase()

    /**
     * Builds privacy-safe share text exposing ONLY public athlete identity & card authenticity
     * metadata. Strictly omits email, phone, team picode, private treasury, or balances.
     */
    fun buildSafeShareText(
        profile: AthleteProfile,
        card: UserOwnedCard,
        rarityLabel: String,
        cosmeticTitleLabel: String?
    ): String = buildString {
        appendLine("JLSN Track • ${card.cardTitle}")
        appendLine("${profile.safePublicDisplayName("JLSN Athlete")} (@${profile.safePublicHandle("jlsn")})")
        if (!cosmeticTitleLabel.isNullOrBlank()) {
            appendLine("✦ $cosmeticTitleLabel")
        }
        appendLine("$rarityLabel • ${card.editionStamp} • ${card.formattedSerial}")
        appendLine("ID: ${shortProfileId(card.ownerUid)} • Verify: ${card.verificationId}")
        profile.best100m?.takeIf { it.isNotBlank() }?.let { appendLine("100m: $it") }
        profile.best200m?.takeIf { it.isNotBlank() }?.let { appendLine("200m: $it") }
    }.trim()
}
