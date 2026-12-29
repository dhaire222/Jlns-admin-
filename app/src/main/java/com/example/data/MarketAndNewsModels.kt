package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Member-to-member Marketplace listing (`/market_listings/{listingId}`).
 *
 * SECURITY:
 *  - Every new listing is created strictly with `status = "pending_approval"`.
 *  - Only `jlns-admin` (`daiaareziouk86@gmail.com` / UID `O1MrBd5ctxecoX97JUuzkwgQjrX2` / verified email)
 *    can transition `status` to `"approved"` or `"rejected"` with a mandatory reason & `audit_logs` entry.
 *  - Once `"approved"`, ONLY the seller may toggle `"sold"` or edit & return the listing to `"pending_approval"`.
 */
@Keep
@IgnoreExtraProperties
data class MarketListing(
    val id: String = "",
    val team: String = "JLSN",
    val sellerUid: String = "",
    val sellerName: String = "",
    val sellerHandle: String = "",
    val title: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val currency: String = "DZD",
    val hasDiscount: Boolean = false,
    val discountMode: String = "PERCENT", // "PERCENT" or "FIXED"
    val discountValue: Double = 0.0,
    val finalPrice: Double = 0.0,
    val photosBase64: List<String> = emptyList(),
    val status: String = "pending_approval", // pending_approval | approved | rejected | sold
    val reviewReason: String = "",
    val reviewedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

fun computeMarketFinalPrice(
    basePrice: Double,
    hasDiscount: Boolean,
    discountMode: String,
    discountValue: Double
): Double {
    val safeBase = basePrice.coerceAtLeast(0.0)
    if (!hasDiscount || discountValue <= 0.0) return safeBase
    val raw = if (discountMode.equals("PERCENT", ignoreCase = true)) {
        safeBase * (1.0 - (discountValue.coerceIn(0.0, 95.0) / 100.0))
    } else {
        safeBase - discountValue
    }
    return kotlin.math.round(raw.coerceAtLeast(0.0) * 100.0) / 100.0
}

/**
 * Team News & Official Updates (`/team_news/{newsId}`).
 * `status`: `"published"` (visible to team), `"pending_review"` (member suggestion), `"rejected"`.
 * Only `jlns-admin` may publish, edit, pin, approve, or delete official items.
 */
@Keep
@IgnoreExtraProperties
data class TeamNewsItem(
    val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorName: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "official", // official | training | report
    val pinned: Boolean = false,
    val thumbnailBase64: String? = null,
    val songTitle: String = "",
    val songRefUrl: String = "",
    val status: String = "pending_review", // published | pending_review | rejected
    val reviewReason: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

/**
 * Match / Race Results (`/team_results/{resultId}`).
 * `status`: `"official"` | `"win"` | `"podium"` | `"pending_review"` | `"rejected"`.
 * Only `jlns-admin` may approve or edit official results (logged to `audit_logs`).
 */
@Keep
@IgnoreExtraProperties
data class TeamResultItem(
    val id: String = "",
    val team: String = "JLSN",
    val authorUid: String = "",
    val authorName: String = "",
    val eventTitle: String = "",
    val opponent: String = "",
    val resultValue: String = "",
    val dateLabel: String = "",
    val season: String = "2026",
    val competitionType: String = "track", // track | relay | friendly | championship
    val status: String = "pending_review", // official | win | podium | pending_review | rejected
    val reviewReason: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

fun isSafeExternalHttpsUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length <= 240
}
