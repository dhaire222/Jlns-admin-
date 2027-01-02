package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Internal JL economy, subscriptions, feature flags, rare visual tokens, loot draws,
 * private coach inbox, and group chat models.
 * Zero real-money payments: all values are 100% internal JLSN Track credits.
 */
enum class PlanTier(
    val key: String,
    val costJl: Long,
    val durationDays: Int,
    val loyaltyDiscountPct: Int = 0
) {
    FREE("FREE", 0L, 0, 0),
    WEEKLY("WEEKLY", 250L, 7, 0),
    MONTHLY("MONTHLY", 850L, 30, 0),
    YEARLY("YEARLY", 7500L, 365, 0),
    PRO_JL("PRO_JL", 14000L, 365, 12);

    companion object {
        fun fromKey(raw: String?): PlanTier =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: FREE
    }
}

enum class JlTaskId(
    val key: String,
    val baseRewardJl: Long,
    val countsTowardDailyCap: Boolean = true
) {
    DAILY_LOGIN("DAILY_LOGIN", 10L, true),
    ATTENDANCE_DONE("ATTENDANCE_DONE", 15L, true),
    DAILY_INTERACTION("DAILY_INTERACTION", 10L, true),
    UPLOAD_STORY_OR_REEL("UPLOAD_STORY_OR_REEL", 15L, true),
    WEEKLY_STREAK_7D("WEEKLY_STREAK_7D", 30L, false);

    companion object {
        const val BASE_DAILY_CAP = 50L
        const val MODERATOR_MULTIPLIER = 1.70
        const val PRO_JL_MULTIPLIER = 1.50
        const val PRO_JL_STREAK_BONUS = 50L
        const val DAILY_GIFT_CAP = 400L
        const val DAILY_TRANSFER_CAP_JL = 400L
        const val WEEKLY_TRANSFER_CAP_JL = 1600L
        const val ALGIERS_TZ_ID = "Africa/Algiers"

        fun algiersDateKey(nowMs: Long = System.currentTimeMillis()): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone(ALGIERS_TZ_ID)
            return sdf.format(Date(nowMs))
        }

        fun algiersWeekKey(nowMs: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance(TimeZone.getTimeZone(ALGIERS_TZ_ID), Locale.US).apply {
                firstDayOfWeek = Calendar.MONDAY
                minimalDaysInFirstWeek = 4
                timeInMillis = nowMs
            }
            val weekYear = if (cal.get(Calendar.MONTH) == Calendar.DECEMBER && cal.get(Calendar.WEEK_OF_YEAR) == 1) {
                cal.get(Calendar.YEAR) + 1
            } else if (cal.get(Calendar.MONTH) == Calendar.JANUARY && cal.get(Calendar.WEEK_OF_YEAR) >= 52) {
                cal.get(Calendar.YEAR) - 1
            } else {
                cal.get(Calendar.YEAR)
            }
            return String.format(Locale.US, "%04d-W%02d", weekYear, cal.get(Calendar.WEEK_OF_YEAR))
        }

        fun isAlgiersRestDay(nowMs: Long = System.currentTimeMillis()): Boolean {
            val cal = Calendar.getInstance(TimeZone.getTimeZone(ALGIERS_TZ_ID), Locale.US).apply {
                timeInMillis = nowMs
            }
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            return dow == Calendar.FRIDAY || dow == Calendar.SATURDAY
        }

        fun utcDateKey(nowMs: Long = System.currentTimeMillis()): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date(nowMs))
        }

        /** Mandatory non-duplication deterministic idempotency key for ALL roles. */
        fun claimDocId(uid: String, taskId: JlTaskId, dateKey: String): String =
            "${uid}_${taskId.key}_$dateKey"
    }
}

/** Clear display state for every daily task row in JlWalletScreen. */
enum class TaskClaimStatus {
    AVAILABLE,
    COMPLETED_TODAY,
    PENDING_COACH,
    PENDING_CONTENT,
    PENDING_INTERACTION,
    PENDING_STREAK,
    REST_DAY,
    ECONOMY_FROZEN
}

@Keep
@IgnoreExtraProperties
data class JlTransferLimitsState(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val dayKey: String = "",
    val dailyUsed: Long = 0L,
    val weekKey: String = "",
    val weeklyUsed: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun usedTodayFor(currentDayKey: String): Long =
        if (dayKey == currentDayKey) dailyUsed.coerceAtLeast(0L) else 0L

    fun usedThisWeekFor(currentWeekKey: String): Long =
        if (weekKey == currentWeekKey) weeklyUsed.coerceAtLeast(0L) else 0L
}

data class TransferEligibleUser(
    val uid: String,
    val displayName: String,
    val handle: String,
    val avatarPreset: String,
    val roleKey: String,
    val isMutual: Boolean
)

@Keep
@IgnoreExtraProperties
data class JlWallet(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val balance: Long = 0L,
    val rareTokens: Long = 0L,
    val drawTickets: Long = 0L,
    val dailyEarned: Long = 0L,
    val lastTaskDate: String = "",
    val streakDays: Long = 0L,
    val isCanary: Boolean = false,
    // SECURITY: Read-only on client. Managed exclusively via Firestore Transaction / Cloud Functions.
    val scopedTickets: Map<String, Long> = emptyMap(),
    val poolTickets: Map<String, Long> = emptyMap(),
    val lastJourFreeDate: String = "",
    val lastFridayFreeDate: String = "",
    val ownedCustomItems: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JlTransaction(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val actorUid: String = "",
    val type: String = "TASK_REWARD", // TASK_REWARD, PLAN_PURCHASE, ADMIN_GRANT, ADMIN_DEDUCT, GIFT_SENT, GIFT_RECEIVED, ROLLBACK, LOOT_REWARD, CUSTOM_ITEM
    val delta: Long = 0L,
    val reason: String = "",
    val referenceId: String = "",
    val idempotencyKey: String? = null,
    val counterpartyUid: String? = null,
    val note: String? = null,
    val rolledBack: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSubscription(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val userId: String = "",
    val tier: String = "FREE",
    val activePlan: String? = null,
    val subscriptionTier: String? = null,
    val source: String = "DEFAULT", // DEFAULT, JL_PURCHASE, ADMIN_GRANT, ADMIN_GRANT_EXTEND, LOOT_TRIAL
    val expiresAt: Timestamp? = null,
    val planExpiresAt: Timestamp? = null,
    val displayModePaused: Boolean = false,
    // SECURITY: Read-only on client. Managed exclusively by server-side Cloud Functions / jlns-admin.
    val jlnsPlusExpiresAt: Timestamp? = null,
    val jlnsPlusFrozen: Boolean = false,
    val jlnsPlusDurationDays: Long = 0L,
    val jlnsPlusSource: String? = null,
    val jlnsPlusLastTxKey: String? = null,
    val adminReason: String? = null,
    val reminder3dSentAt: Timestamp? = null,
    val expiredNoticeSentAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SystemConfig(
    @DocumentId val id: String = "jlsn",
    val economyFrozen: Boolean = false,
    val lootEnabled: Boolean = true,
    val rareTokenEnabled: Boolean = true,
    // Four independent draw toggles (exclusive to jlns-admin)
    val jourDrawEnabled: Boolean = true,
    val fridayDrawEnabled: Boolean = true,
    val winLossDrawEnabled: Boolean = true,
    val moderatorDiscountPct: Long = 25L,
    val lootJlBonusWeight: Long = 60L,
    val lootFrameWeight: Long = 30L,
    val lootProTrialWeight: Long = 10L,
    val emergencyBannerText: String = "",
    val emergencyBannerActive: Boolean = false,
    val canaryUids: List<String> = emptyList(),
    // JLNS ++ plan prices in JL coins (editable strictly by jlns-admin)
    val jlnsPlusPrice7d: Long = 250L,
    val jlnsPlusPrice30d: Long = 800L,
    val jlnsPlusPrice90d: Long = 2000L,
    // Apex TKN Referral program config (editable strictly by jlns-admin)
    val referralProgramEnabled: Boolean = true,
    val referralRewardApexTkn: Long = 1L,
    val referralMonthlyCap: Long = 10L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomShopItem(
    val id: String,
    val category: String, // PROFILE_THEME, CHAT_THEME, EMOJI_PACK, REACTION_FX
    val costRareTokens: Long,
    val titleAr: String,
    val titleFr: String,
    val titleEn: String,
    val accentHex: Long
)

@Keep
@IgnoreExtraProperties
data class LootDrawResult(
    val id: String,
    val rewardType: String, // JL_BONUS, TEMP_FRAME, PRO_TRIAL
    val label: String,
    val amountJl: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class CoachInboxItem(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatGroup(
    @DocumentId val id: String = "",
    val team: String = "JLSN",
    val name: String = "",
    val description: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class RemainingCountdown(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val expired: Boolean
) {
    companion object {
        fun fromExpiryMs(expiryMs: Long?, nowMs: Long = System.currentTimeMillis()): RemainingCountdown? {
            if (expiryMs == null || expiryMs <= 0L) return null
            val diff = expiryMs - nowMs
            if (diff <= 0L) return RemainingCountdown(0L, 0L, 0L, true)
            val totalMinutes = diff / 60_000L
            val days = totalMinutes / (60L * 24L)
            val hours = (totalMinutes % (60L * 24L)) / 60L
            val minutes = totalMinutes % 60L
            return RemainingCountdown(days, hours, minutes, false)
        }
    }
}

object RareShopCatalog {
    val items: List<CustomShopItem> = listOf(
        CustomShopItem("theme_track_gold", "PROFILE_THEME", 2L, "ثيم المضمار الذهبي", "Thème Piste Or", "Gold Track Theme", 0xFFF5C451L),
        CustomShopItem("theme_flame_dark", "PROFILE_THEME", 3L, "ثيم اللهب الداكن", "Thème Flamme Sombre", "Dark Flame Theme", 0xFFFF6B4AL),
        CustomShopItem("chat_sprint_ember", "CHAT_THEME", 2L, "خلفية دردشة السباق", "Thème Chat Sprint", "Sprint Chat Theme", 0xFFD9381EL),
        CustomShopItem("emoji_athletics_pack", "EMOJI_PACK", 1L, "حزمة إيموجي العدو", "Pack Emoji Athlé", "Athletics Emoji Pack", 0xFF34D399L),
        CustomShopItem("fx_medal_burst", "REACTION_FX", 3L, "تفاعل الميدالية المتحرك", "Réaction Médaille", "Medal Reaction FX", 0xFFD99B26L)
    )
}
