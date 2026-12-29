package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Purely cosmetic switchable profile titles for Luxury Polish.
 * SECURITY: Never grants admin, moderator, coach, VIP, JL, or Apex TKN privileges.
 */
enum class CosmeticTitle(val key: String) {
    NONE("NONE"),
    TRACK_LEGEND("TRACK_LEGEND"),
    SPRINT_STAR("SPRINT_STAR"),
    CLUB_AMBASSADOR("CLUB_AMBASSADOR"),
    NIGHT_RUNNER("NIGHT_RUNNER"),
    MARATHON_HEART("MARATHON_HEART");

    companion object {
        fun fromKey(raw: String?): CosmeticTitle =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: NONE
    }
}

/**
 * Firestore document at `referrals/{invitedUid}`.
 * One referral document per invited user (create-once idempotency).
 * Direct client writes to QUALIFIED status or Apex TKN balances are strictly blocked
 * in `/firestore.rules` — only `jlns-admin` or server-side Cloud Functions may approve/freeze/revoke.
 */
@Keep
@IgnoreExtraProperties
data class ReferralEntry(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val referrerUid: String = "",
    val referrerCode: String = "",
    val invitedUid: String = "",
    val invitedName: String = "",
    val status: String = "PENDING", // PENDING, QUALIFIED, FROZEN, REVOKED
    val rewardApexTkn: Long = 0L,
    val monthKey: String = "",
    val idempotencyKey: String = "",
    val reason: String? = null,
    val reviewedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Firestore document at `users/{targetUid}/followers/{followerUid}`.
 */
@Keep
@IgnoreExtraProperties
data class FollowerEntry(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val followerName: String = "",
    val followerHandle: String = "",
    val targetUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Firestore document at `users/{targetUid}/follow_requests/{requesterUid}`.
 * Created when target has `isPrivateAccount == true`.
 */
@Keep
@IgnoreExtraProperties
data class FollowRequestEntry(
    @DocumentId val id: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val requesterHandle: String = "",
    val targetUid: String = "",
    val status: String = "PENDING", // PENDING, ACCEPTED, REJECTED
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Firestore document at `users/{targetUid}/profile_visitors/{visitorUid}`.
 * Respects JLNS ++ Ghost Mode (never recorded when viewer is in Ghost Mode)
 * and target's `visitorLogEnabled` privacy setting.
 */
@Keep
@IgnoreExtraProperties
data class ProfileVisitorEntry(
    @DocumentId val id: String = "",
    val visitorUid: String = "",
    val visitorName: String = "",
    val visitorHandle: String = "",
    val targetUid: String = "",
    @ServerTimestamp val visitedAt: Timestamp? = null
)

/**
 * Generates a clean, shareable uppercase referral code derived deterministically from a user UID.
 */
fun referralCodeForUid(uid: String): String {
    val clean = uid.filter { it.isLetterOrDigit() }.uppercase()
    if (clean.length < 6) return "JLSN-${clean.padEnd(6, 'X')}"
    return "JLSN-${clean.take(6)}"
}

fun isValidReferralCodeFormat(raw: String): Boolean {
    val normalized = raw.trim().uppercase()
    return normalized.matches(Regex("^JLSN-[A-Z0-9]{4,12}$"))
}

fun utcMonthKey(nowMs: Long = System.currentTimeMillis()): String {
    val sdf = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
    return sdf.format(java.util.Date(nowMs))
}
