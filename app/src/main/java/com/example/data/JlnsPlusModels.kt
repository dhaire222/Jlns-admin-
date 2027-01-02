package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * JLNS ++ subscription plans purchasable manually with internal JL coins only
 * (zero real money). Prices are stored in `system_config/jlsn` and editable
 * strictly by `jlns-admin` (`daiaareziouk86@gmail.com`).
 */
enum class JlnsPlusPlan(
    val id: String,
    val days: Long,
    val defaultPriceJl: Long
) {
    DAYS_7("jlns_plus_7d", 7L, 250L),
    DAYS_30("jlns_plus_30d", 30L, 800L),
    DAYS_90("jlns_plus_90d", 90L, 2000L);

    companion object {
        fun fromId(id: String?): JlnsPlusPlan? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Lightweight font style choices for JLNS ++ Stories, Profile Bio, and Chat bubbles.
 * Uses built-in system FontFamily presets to stay fast and zero-download on mid/low-end phones.
 */
enum class JlnsPlusFontStyle(
    val key: String,
    val fontFamily: FontFamily,
    val fontWeight: FontWeight = FontWeight.Normal,
    val fontStyle: FontStyle = FontStyle.Normal
) {
    DEFAULT("DEFAULT", FontFamily.Default, FontWeight.Normal, FontStyle.Normal),
    SERIF("SERIF", FontFamily.Serif, FontWeight.Medium, FontStyle.Normal),
    MONO("MONO", FontFamily.Monospace, FontWeight.Medium, FontStyle.Normal),
    CURSIVE("CURSIVE", FontFamily.Cursive, FontWeight.SemiBold, FontStyle.Normal),
    ITALIC("ITALIC", FontFamily.Serif, FontWeight.Normal, FontStyle.Italic),
    BOLD("BOLD", FontFamily.SansSerif, FontWeight.ExtraBold, FontStyle.Normal);

    companion object {
        fun fromKey(key: String?): JlnsPlusFontStyle {
            val fontPart = key?.trim()?.substringBefore("|").orEmpty()
            return entries.firstOrNull { it.key.equals(fontPart, ignoreCase = true) } ?: DEFAULT
        }
    }
}

/**
 * Alternate launcher icon aliases registered in AndroidManifest.xml.
 */
enum class JlnsPlusAppIcon(
    val key: String,
    val aliasClassName: String
) {
    DEFAULT("DEFAULT", "com.example.LauncherDefault"),
    GOLD("GOLD", "com.example.LauncherGold"),
    EMBER("EMBER", "com.example.LauncherEmber");

    companion object {
        fun fromKey(key: String?): JlnsPlusAppIcon =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * Firestore document under `stories/{storyId}/viewers/{viewerUid}`.
 * Never written when the viewer has Ghost Story View enabled.
 */
@Keep
@IgnoreExtraProperties
data class StoryViewerEntry(
    val viewerUid: String = "",
    val username: String = "",
    val fullName: String = "",
    val avatarUrl: String? = null,
    val watchedAt: Timestamp? = null,
    val rewatchCount: Long = 1L,
    val superLiked: Boolean = false
)

/**
 * Lightweight in-app alert emitted when a selected user watches the owner's story.
 */
data class JlnsPlusWatchAlert(
    val storyId: String,
    val watcherName: String,
    val watcherUid: String,
    val timestampMs: Long
)

enum class PlanLockReason {
    NONE,
    NOT_ACTIVATED,
    EXPIRED,
    FROZEN
}

/**
 * Unified single source of truth for plan & JLNS ++ active status evaluated strictly against `nowMs`.
 *
 * SECURITY / SERVER CONTRACT:
 *  - Identical expiry check (`nowMs < expiresAtMs && !frozen`) is enforced server-side in
 *    `/functions/src/index.ts` (`claimDailyTask`, `sendSubscriptionReminders`, `syncMySubscriptionStatus`).
 *  - VIP badges are tracked separately (`profile.isVipCurrentlyActive`) and NEVER imply an active paid plan or JLNS ++.
 */
data class EffectiveSubscriptionState(
    val rawTier: PlanTier,
    val activeTier: PlanTier,
    val planExpiresAtMs: Long,
    val isPaidTierActive: Boolean,
    val jlnsPlusExpiresAtMs: Long,
    val jlnsPlusFrozen: Boolean,
    val isJlnsPlusActive: Boolean,
    val jlnsPlusLockReason: PlanLockReason,
    val isAnyPaidOrPlusActive: Boolean,
    val effectiveHeroExpiresAtMs: Long?,
    val hasExpiredHistory: Boolean,
    val nextExpiryTransitionMs: Long?
)

fun resolveEffectiveSubscriptionState(
    sub: UserSubscription?,
    tierOverride: PlanTier? = null,
    planExpiryOverrideMs: Long? = null,
    jpExpiryOverrideMs: Long? = null,
    jpFrozenOverride: Boolean? = null,
    localPrefJpExpiryMs: Long = 0L,
    localPrefJpFrozen: Boolean = false,
    isDemoSession: Boolean = false,
    nowMs: Long = System.currentTimeMillis()
): EffectiveSubscriptionState {
    // Base paid tier (WEEKLY / MONTHLY / YEARLY / PRO_JL)
    val remoteBaseTier = PlanTier.fromKey(sub?.tier)
    val rawTier = tierOverride ?: remoteBaseTier
    val remotePlanExpMs = maxOf(
        sub?.planExpiresAt?.toDate()?.time ?: 0L,
        sub?.expiresAt?.toDate()?.time ?: 0L
    )
    // If subscription doc explicitly represents JLNS_PLUS admin grant only while tier == FREE, keep paid tier separate.
    val planExpMs = planExpiryOverrideMs ?: if (rawTier != PlanTier.FREE) remotePlanExpMs else 0L
    val isPaidTierActive = rawTier != PlanTier.FREE && planExpMs > nowMs
    val activeTier = if (isPaidTierActive) rawTier else PlanTier.FREE

    // JLNS ++ (strictly authoritative from remote Firestore in production; local cache only in Debug Demo)
    val remoteJpExpMs = sub?.jlnsPlusExpiresAt?.toDate()?.time ?: 0L
    val jpExpFromDoc = if (remoteJpExpMs > 0L) {
        remoteJpExpMs
    } else if (
        sub?.activePlan.equals("JLNS_PLUS", ignoreCase = true) ||
        sub?.subscriptionTier.equals("JLNS_PLUS", ignoreCase = true) ||
        sub?.jlnsPlusSource?.startsWith("ADMIN_GRANT") == true
    ) {
        remotePlanExpMs
    } else {
        0L
    }
    val jpExpMs = jpExpiryOverrideMs ?: if (isDemoSession) maxOf(jpExpFromDoc, localPrefJpExpiryMs) else jpExpFromDoc
    val jpFrozen = jpFrozenOverride ?: if (isDemoSession) localPrefJpFrozen else (sub?.jlnsPlusFrozen ?: false)
    val isJpActive = isJlnsPlusActive(jpExpMs, jpFrozen, nowMs)
    val jpLockReason = when {
        jpFrozen -> PlanLockReason.FROZEN
        isJpActive -> PlanLockReason.NONE
        jpExpMs > 0L && jpExpMs <= nowMs -> PlanLockReason.EXPIRED
        else -> PlanLockReason.NOT_ACTIVATED
    }

    val planExpired = rawTier != PlanTier.FREE && planExpMs > 0L && planExpMs <= nowMs
    val jpExpired = jpExpMs > 0L && jpExpMs <= nowMs
    val heroExpiry = when {
        isJpActive && isPaidTierActive -> maxOf(jpExpMs, planExpMs)
        isJpActive -> jpExpMs
        isPaidTierActive -> planExpMs
        else -> null
    }
    val futureExpiries = listOfNotNull(
        planExpMs.takeIf { it > nowMs },
        jpExpMs.takeIf { it > nowMs }
    )
    return EffectiveSubscriptionState(
        rawTier = rawTier,
        activeTier = activeTier,
        planExpiresAtMs = planExpMs,
        isPaidTierActive = isPaidTierActive,
        jlnsPlusExpiresAtMs = jpExpMs,
        jlnsPlusFrozen = jpFrozen,
        isJlnsPlusActive = isJpActive,
        jlnsPlusLockReason = jpLockReason,
        isAnyPaidOrPlusActive = isPaidTierActive || isJpActive,
        effectiveHeroExpiresAtMs = heroExpiry,
        hasExpiredHistory = (planExpired || jpExpired) && !isPaidTierActive && !isJpActive,
        nextExpiryTransitionMs = futureExpiries.minOrNull()
    )
}

/**
 * Server-aligned check: JLNS ++ is active strictly when not frozen and
 * `jlnsPlusExpiresAt` is in the future. Grants ZERO admin or moderator privileges.
 */
fun isJlnsPlusActive(
    expiresAtMs: Long,
    frozen: Boolean,
    nowMs: Long = System.currentTimeMillis()
): Boolean = !frozen && expiresAtMs > nowMs

fun remainingJlnsPlusDays(
    expiresAtMs: Long,
    nowMs: Long = System.currentTimeMillis()
): Long {
    val diff = expiresAtMs - nowMs
    if (diff <= 0L) return 0L
    return ((diff + 86_399_999L) / 86_400_000L).coerceAtLeast(1L)
}

const val MAX_PINNED_POSTS = 6
