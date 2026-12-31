package com.example.data

import androidx.annotation.Keep
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Isolated draw ticket sections (Zero Cross-Leakage between roles).
 *
 * SECURITY MIRROR:
 * - Client filtering is UX-only. Server Cloud Functions (`executeScopedDraw`, `adminGrantScopedTickets`)
 *   and Firestore Transactions MUST validate role membership and strictly reject cross-section access.
 * - Tickets are strictly non-transferable, non-giftable, non-sellable, and non-shareable between users
 *   (including `team_manager`, `coach`, and `moderator`).
 * - Only verified `jlns-admin` (UID: O1MrBd5ctxecoX97JUuzkwgQjrX2 | daiaareziouk86@gmail.com)
 *   may manually grant tickets, always with mandatory `adminReason` and `audit_logs` entry.
 */
enum class DrawTicketSection(val key: String) {
    MEMBER_DRAW("member_draw"),
    ATHLETE_COACH_DRAW("athlete_coach_draw"),
    TEAM_DRAW("team_draw"),
    MODERATOR_DRAW("moderator_draw"),
    EVENT_DRAW("event_draw");

    companion object {
        fun fromKey(raw: String?): DrawTicketSection =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: MEMBER_DRAW
    }
}

/**
 * The 4 completely independent draw pools.
 */
enum class DrawPoolKind(val key: String) {
    JOUR("jour"),
    FRIDAY("friday"),
    WIN_LOSS("win_loss"),
    RARE_TOKEN("rare_token");

    companion object {
        fun fromKey(raw: String?): DrawPoolKind =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: JOUR
    }
}

/**
 * Independent admin-controlled enable/disable flags for each of the 4 draws.
 */
@Keep
data class DrawToggleFlags(
    val jourEnabled: Boolean = true,
    val fridayEnabled: Boolean = true,
    val winLossEnabled: Boolean = true,
    val rareTokenEnabled: Boolean = true
) {
    fun isEnabled(kind: DrawPoolKind): Boolean = when (kind) {
        DrawPoolKind.JOUR -> jourEnabled
        DrawPoolKind.FRIDAY -> fridayEnabled
        DrawPoolKind.WIN_LOSS -> winLossEnabled
        DrawPoolKind.RARE_TOKEN -> rareTokenEnabled
    }

    companion object {
        fun fromSystemConfig(config: SystemConfig): DrawToggleFlags = DrawToggleFlags(
            jourEnabled = config.jourDrawEnabled,
            fridayEnabled = config.fridayDrawEnabled,
            winLossEnabled = config.winLossDrawEnabled,
            rareTokenEnabled = config.rareTokenEnabled
        )
    }
}

/**
 * Read-only view of a user's section-isolated ticket balances and free-spin timestamps.
 */
@Keep
data class ScopedTicketSnapshot(
    val sectionTickets: Map<String, Long> = emptyMap(),
    val poolTickets: Map<String, Long> = emptyMap(),
    val lastJourFreeDate: String = "",
    val lastFridayFreeDate: String = "",
    val rareTokens: Long = 0L,
    val balanceJl: Long = 0L
) {
    fun ticketsFor(section: DrawTicketSection, pool: DrawPoolKind): Long {
        val scopedKey = "${section.key}_${pool.key}"
        return (poolTickets[scopedKey] ?: 0L).coerceAtLeast(0L)
    }

    fun totalTicketsInSection(section: DrawTicketSection): Long {
        val explicit = (sectionTickets[section.key] ?: 0L).coerceAtLeast(0L)
        val sumPools = DrawPoolKind.entries.sumOf { ticketsFor(section, it) }
        return maxOf(explicit, sumPools)
    }
}

enum class ScopedDrawError {
    DISABLED_BY_ADMIN,
    REST_DAY_JOUR,
    NOT_FRIDAY,
    TEAM_CLOSED,
    ADMIN_EXCLUDED,
    CROSS_SECTION_FORBIDDEN,
    INSUFFICIENT_TICKETS,
    INSUFFICIENT_JL_BALANCE,
    ALREADY_USED_FREE_TODAY,
    DUPLICATE_REQUEST,
    TRANSACTION_FAILED
}

data class ScopedDrawOutcome(
    val pool: DrawPoolKind,
    val section: DrawTicketSection,
    val outcomeKind: DrawOutcomeKind,
    val jlDelta: Long = 0L,
    val rareTokenDelta: Long = 0L,
    val ticketDelta: Long = 0L,
    val usedFreeSpin: Boolean = false,
    val wonSectionTicket: DrawTicketSection? = null,
    val error: ScopedDrawError? = null,
    val detail: String = ""
)

object ScopedDrawPolicy {
    const val JOUR_TICKET_WIN_PCT = 25 // 25% win +1 same-section ticket; 75% 0 JL (total = 100%)
    const val WIN_LOSS_MIN_BALANCE_JL = 100L // Prevents negative balance on worst outcome (-100 JL)
    const val RARE_TOKEN_MIN = 0L
    const val RARE_TOKEN_MAX = 5L
    const val RANK1_JOUR_TICKETS = 2L
    const val RANK2_WINLOSS_TICKETS = 1L

    private val algiersTz: TimeZone = TimeZone.getTimeZone("Africa/Algiers")
    private val rng = SecureRandom()

    fun isVerifiedJlnsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean =
        uid == SuperAdminPolicy.SUPER_ADMIN_UID &&
            email.equals(SuperAdminPolicy.SUPER_ADMIN_EMAIL, ignoreCase = true) &&
            emailVerified

    /**
     * Resolves the PRIMARY isolated draw section for a user role.
     * - `member`: strictly `member_draw` (zero team_draw, zero sports, zero GUID!).
     * - `athlete` / `coach`: `athlete_coach_draw`.
     * - `team_manager`: `team_draw`.
     * - `moderator`: `moderator_draw`.
     */
    fun primarySectionForRole(role: JlsnRole, isTeamManagerFlag: Boolean): DrawTicketSection =
        when {
            isTeamManagerFlag || role == JlsnRole.TEAM_MANAGER -> DrawTicketSection.TEAM_DRAW
            role == JlsnRole.MODERATOR -> DrawTicketSection.MODERATOR_DRAW
            role == JlsnRole.ATHLETE || role == JlsnRole.COACH -> DrawTicketSection.ATHLETE_COACH_DRAW
            else -> DrawTicketSection.MEMBER_DRAW
        }

    /**
     * Returns ONLY the sections visible to this user (Zero Cross-Leakage).
     * - `member` NEVER sees `team_draw`, `athlete_coach_draw`, or `moderator_draw`.
     * - `event_draw` appears only if the user holds event tickets granted by jlns-admin (or is admin).
     */
    fun visibleSectionsForUser(
        role: JlsnRole,
        isTeamManagerFlag: Boolean,
        hasActiveTeamGuid: Boolean,
        isVerifiedAdmin: Boolean,
        snapshot: ScopedTicketSnapshot? = null
    ): List<DrawTicketSection> {
        if (isVerifiedAdmin) {
            return DrawTicketSection.entries
        }
        val list = mutableListOf<DrawTicketSection>()
        when {
            isTeamManagerFlag || role == JlsnRole.TEAM_MANAGER -> {
                list.add(DrawTicketSection.TEAM_DRAW)
            }
            role == JlsnRole.MODERATOR -> {
                list.add(DrawTicketSection.MODERATOR_DRAW)
            }
            role == JlsnRole.ATHLETE || role == JlsnRole.COACH -> {
                list.add(DrawTicketSection.ATHLETE_COACH_DRAW)
                if (hasActiveTeamGuid) {
                    list.add(DrawTicketSection.TEAM_DRAW)
                }
            }
            else -> {
                // MEMBER: strictly isolated to member_draw (zero sports / zero team_draw / zero GUID)
                list.add(DrawTicketSection.MEMBER_DRAW)
            }
        }
        val eventBalance = snapshot?.totalTicketsInSection(DrawTicketSection.EVENT_DRAW) ?: 0L
        if (eventBalance > 0L && !list.contains(DrawTicketSection.EVENT_DRAW)) {
            list.add(DrawTicketSection.EVENT_DRAW)
        }
        return list.distinct()
    }

    /**
     * Strictly determines whether a team GUID (01-99) badge may be displayed in the draws UI.
     * Always FALSE for `member` role.
     */
    fun canShowTeamGuid(
        role: JlsnRole,
        isTeamManagerFlag: Boolean,
        teamGuid: String,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (teamGuid.isBlank() && !isVerifiedAdmin) return false
        if (role == JlsnRole.MEMBER && !isTeamManagerFlag && !isVerifiedAdmin) return false
        return isVerifiedAdmin ||
            isTeamManagerFlag ||
            role == JlsnRole.TEAM_MANAGER ||
            role == JlsnRole.ATHLETE ||
            role == JlsnRole.COACH
    }

    fun algiersDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(algiersTz).apply { timeInMillis = nowMs }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun algiersWeekKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(algiersTz).apply {
            firstDayOfWeek = Calendar.SUNDAY
            timeInMillis = nowMs
        }
        return String.format(
            Locale.US,
            "%04d-W%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.WEEK_OF_YEAR)
        )
    }

    fun isJourOpenAlgiers(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance(algiersTz).apply { timeInMillis = nowMs }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return dow in Calendar.SUNDAY..Calendar.THURSDAY
    }

    fun isFridayOpenAlgiers(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance(algiersTz).apply { timeInMillis = nowMs }
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
    }

    /**
     * Exact probability roll for `jour` (total = 100%):
     * - 25%: +1 draw ticket inside the caller's OWN section (non-transferable).
     * - 75%: Better luck / 0 JL.
     */
    fun computeJourRoll(section: DrawTicketSection, usedFreeSpin: Boolean): ScopedDrawOutcome {
        val r = rng.nextInt(100)
        return if (r < JOUR_TICKET_WIN_PCT) {
            ScopedDrawOutcome(
                pool = DrawPoolKind.JOUR,
                section = section,
                outcomeKind = DrawOutcomeKind.TICKET_WON,
                ticketDelta = if (usedFreeSpin) 1L else 0L, // +1 net on free spin, +1 won -1 spent on ticket spin
                wonSectionTicket = section,
                usedFreeSpin = usedFreeSpin,
                detail = "+1 ${section.key} ticket"
            )
        } else {
            ScopedDrawOutcome(
                pool = DrawPoolKind.JOUR,
                section = section,
                outcomeKind = DrawOutcomeKind.NO_PRIZE,
                ticketDelta = if (usedFreeSpin) 0L else -1L,
                usedFreeSpin = usedFreeSpin,
                detail = "0 JL"
            )
        }
    }

    /**
     * Exact probability roll for `friday` (total = 100.00%, NEVER grants tickets):
     * - 10,000 JL : 0.01%  (1 / 10,000)
     * - 500 JL    : 1.50%  (150 / 10,000)
     * - 200 JL    : 10.00% (1,000 / 10,000)
     * - 100 JL    : 50.00% (5,000 / 10,000)
     * - 0 JL      : 38.49% (3,849 / 10,000)
     */
    fun computeFridayRoll(section: DrawTicketSection): ScopedDrawOutcome {
        val r = rng.nextInt(10_000)
        val jl = when {
            r == 0 -> 10_000L
            r in 1..150 -> 500L
            r in 151..1_150 -> 200L
            r in 1_151..6_150 -> 100L
            else -> 0L
        }
        return ScopedDrawOutcome(
            pool = DrawPoolKind.FRIDAY,
            section = section,
            outcomeKind = if (jl > 0L) DrawOutcomeKind.JL_WON else DrawOutcomeKind.NO_PRIZE,
            jlDelta = jl,
            ticketDelta = 0L,
            usedFreeSpin = true,
            detail = if (jl > 0L) "+$jl JL" else "0 JL"
        )
    }

    /**
     * Ticket-only Win/Loss roll (-100 / -50 / +25 / +50 JL).
     * Never grants tickets. Caller/Transaction MUST enforce `balanceJl >= 100L` before deducting.
     */
    fun computeWinLossRoll(section: DrawTicketSection, currentBalanceJl: Long): ScopedDrawOutcome {
        if (currentBalanceJl < WIN_LOSS_MIN_BALANCE_JL) {
            return ScopedDrawOutcome(
                pool = DrawPoolKind.WIN_LOSS,
                section = section,
                outcomeKind = DrawOutcomeKind.NO_PRIZE,
                error = ScopedDrawError.INSUFFICIENT_JL_BALANCE
            )
        }
        val options = listOf(-100L, -50L, 25L, 50L)
        val delta = options[rng.nextInt(options.size)]
        return ScopedDrawOutcome(
            pool = DrawPoolKind.WIN_LOSS,
            section = section,
            outcomeKind = if (delta >= 0L) DrawOutcomeKind.JL_WON else DrawOutcomeKind.NO_PRIZE,
            jlDelta = delta,
            ticketDelta = -1L,
            detail = if (delta >= 0L) "+$delta JL" else "$delta JL"
        )
    }

    /**
     * Ticket-only Rare Token roll: strictly integer [0..5] max, isolated from JL balance.
     */
    fun computeRareTokenRoll(section: DrawTicketSection): ScopedDrawOutcome {
        val tokens = rng.nextInt(6).toLong().coerceIn(RARE_TOKEN_MIN, RARE_TOKEN_MAX)
        return ScopedDrawOutcome(
            pool = DrawPoolKind.RARE_TOKEN,
            section = section,
            outcomeKind = if (tokens > 0L) DrawOutcomeKind.RARE_TOKEN_WON else DrawOutcomeKind.NO_PRIZE,
            rareTokenDelta = tokens,
            ticketDelta = -1L,
            detail = "+$tokens Rare TKN"
        )
    }
}
