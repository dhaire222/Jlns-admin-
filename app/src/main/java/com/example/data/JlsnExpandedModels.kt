package com.example.data

import androidx.annotation.Keep
import java.security.SecureRandom
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

// ---------------- 1. Safe Account Identity (NEVER show email as username) ----------------

private fun looksLikeEmail(value: String): Boolean {
    val t = value.trim()
    return t.contains("@") && t.substringAfter("@").contains(".")
}

/**
 * Returns a clean public display name. Never exposes an email address as a username;
 * handles empty and loading states safely.
 */
fun AthleteProfile.safePublicDisplayName(fallback: String = "JLSN Member"): String {
    val candidate = displayName.trim()
    if (candidate.isNotBlank() && !looksLikeEmail(candidate)) return candidate
    val handleClean = handle.trim().removePrefix("@")
    if (handleClean.isNotBlank() && !looksLikeEmail(handleClean)) return handleClean
    return fallback
}

/**
 * Returns a clean `@handle` without exposing an email address.
 */
fun AthleteProfile.safePublicHandle(fallback: String = "jlsn_user"): String {
    val clean = handle.trim().removePrefix("@")
    if (clean.isNotBlank() && !looksLikeEmail(clean)) return clean
    val uidPart = userId.ifBlank { id }.filter { it.isLetterOrDigit() }.take(6).lowercase()
    return if (uidPart.isNotBlank()) "jlsn_$uidPart" else fallback
}

// ---------------- 2. Role-Scoped In-App Themes / Wraps (JL-paid, no launcher change) ----------------

enum class ThemeScopeCategory {
    ALL,
    MEMBER_SOCIAL,
    ATHLETICS_TRACK,
    TEAM_MANAGER_ORG,
    MODERATOR_HIGH_CONTRAST
}

enum class InAppThemePreset(
    val key: String,
    val scope: ThemeScopeCategory,
    val costJl: Long,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val accentHex: Long,
    val cardHex: Long
) {
    DEFAULT("DEFAULT", ThemeScopeCategory.ALL, 0L, 0xFF0E1117L, 0xFF0B0D12L, 0xFFFF8A2BL, 0xFF161B24L),
    // Member — calm social themes (zero sports/races/GUID)
    SOCIAL_DUSK("SOCIAL_DUSK", ThemeScopeCategory.MEMBER_SOCIAL, 180L, 0xFF141320L, 0xFF0B0C12L, 0xFFE6A259L, 0xFF1D1B2BL),
    WARM_AMBER("WARM_AMBER", ThemeScopeCategory.MEMBER_SOCIAL, 220L, 0xFF1D150FL, 0xFF0E0B09L, 0xFFFFB04AL, 0xFF241B14L),
    CALM_SLATE("CALM_SLATE", ThemeScopeCategory.MEMBER_SOCIAL, 160L, 0xFF11181FL, 0xFF0A0F14L, 0xFF4FB3C2L, 0xFF17212BL),
    // Athlete & Coach — track & athletics themes
    TRACK_EMBER("TRACK_EMBER", ThemeScopeCategory.ATHLETICS_TRACK, 250L, 0xFF231109L, 0xFF0D0E13L, 0xFFFF6D2DL, 0xFF211510L),
    GOLD_LANE("GOLD_LANE", ThemeScopeCategory.ATHLETICS_TRACK, 320L, 0xFF1C1709L, 0xFF0C0E13L, 0xFFF2C14EL, 0xFF1E1A0FL),
    STADIUM_NIGHT("STADIUM_NIGHT", ThemeScopeCategory.ATHLETICS_TRACK, 280L, 0xFF0B1420L, 0xFF090B10L, 0xFF33B5A0L, 0xFF131D2AL),
    // Team Manager — organizational squad themes (own teamId scope)
    SQUAD_COMMAND("SQUAD_COMMAND", ThemeScopeCategory.TEAM_MANAGER_ORG, 260L, 0xFF12181EL, 0xFF0A0D12L, 0xFF3BA99CL, 0xFF18222AL),
    ROSTER_TEAL("ROSTER_TEAL", ThemeScopeCategory.TEAM_MANAGER_ORG, 240L, 0xFF0A1D1BL, 0xFF0A0E12L, 0xFF42C5B6L, 0xFF112423L),
    // Moderator — high-legibility dark review themes
    TRIAGE_OBSIDIAN("TRIAGE_OBSIDIAN", ThemeScopeCategory.MODERATOR_HIGH_CONTRAST, 190L, 0xFF0A0B0EL, 0xFF07080BL, 0xFFFFA73BL, 0xFF14161CL),
    MOD_CONTRAST("MOD_CONTRAST", ThemeScopeCategory.MODERATOR_HIGH_CONTRAST, 210L, 0xFF101318L, 0xFF080A0EL, 0xFF66C7FFL, 0xFF181C24L);

    companion object {
        fun fromKey(raw: String?): InAppThemePreset =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: DEFAULT

        /** Strict Zero Cross-Leakage filtering per RBAC role. */
        fun visibleForRole(role: JlsnRole, isTeamManager: Boolean, isVerifiedAdmin: Boolean): List<InAppThemePreset> {
            if (isVerifiedAdmin && role == JlsnRole.ADMIN) return entries
            return entries.filter { preset ->
                when (preset.scope) {
                    ThemeScopeCategory.ALL -> true
                    ThemeScopeCategory.MEMBER_SOCIAL -> role == JlsnRole.MEMBER
                    ThemeScopeCategory.ATHLETICS_TRACK -> role == JlsnRole.ATHLETE || role == JlsnRole.COACH
                    ThemeScopeCategory.TEAM_MANAGER_ORG -> isTeamManager
                    ThemeScopeCategory.MODERATOR_HIGH_CONTRAST -> role == JlsnRole.MODERATOR
                }
            }
        }
    }
}

// ---------------- 3. Short-Lived In-App Remote Controller ----------------

enum class RemoteCapability {
    NONE,
    CARD_DISPLAY_ONLY,
    STOPWATCH_AND_3D_AVATAR,
    TEAM_VOICE_AND_EVENTS,
    READ_ONLY_MONITOR,
    FULL_ACCESS
}

@Keep
data class RemoteSession(
    val code: String = "",
    val ownerUid: String = "",
    val capability: RemoteCapability = RemoteCapability.NONE,
    val expiresAtMs: Long = 0L,
    val stopwatchRunning: Boolean = false,
    val stopwatchElapsedMs: Long = 0L,
    val splitMarksMs: List<Long> = emptyList(),
    val cardRotationDeg: Float = 0f,
    val teamVoiceActive: Boolean = false
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = code.isBlank() || expiresAtMs <= nowMs
}

object RemoteControllerPolicy {
    const val SESSION_TTL_MS = 10L * 60_000L // 10 minutes short-lived session, zero background service

    fun resolveCapability(
        role: JlsnRole,
        overrides: Map<String, Boolean>,
        isTeamManager: Boolean,
        isVerifiedAdmin: Boolean
    ): RemoteCapability {
        if (isVerifiedAdmin && role == JlsnRole.ADMIN) return RemoteCapability.FULL_ACCESS
        if (isTeamManager) return RemoteCapability.TEAM_VOICE_AND_EVENTS
        return when (role) {
            JlsnRole.MEMBER -> if (overrides[FeatureKey.REMOTE_CONTROL.key] == true) {
                RemoteCapability.CARD_DISPLAY_ONLY
            } else {
                RemoteCapability.NONE
            }
            JlsnRole.ATHLETE, JlsnRole.COACH -> RemoteCapability.STOPWATCH_AND_3D_AVATAR
            JlsnRole.TEAM_MANAGER -> RemoteCapability.TEAM_VOICE_AND_EVENTS
            JlsnRole.MODERATOR -> RemoteCapability.READ_ONLY_MONITOR
            JlsnRole.ADMIN -> RemoteCapability.NONE // requires verified super admin flag
        }
    }

    fun generateShortCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        return buildString(6) {
            repeat(6) { append(alphabet[rng.nextInt(alphabet.length)]) }
        }
    }
}

// ---------------- 4. Voice & Video Call Policy (blocks jlns-admin strictly) ----------------

enum class CallMode(val key: String) {
    AUDIO("AUDIO"),
    VIDEO("VIDEO")
}

object CallAccessPolicy {
    data class CallDecision(
        val allowed: Boolean,
        val videoAllowed: Boolean,
        val reasonKey: String,
        val isGroupVoice: Boolean = false
    )

    /**
     * Enforces role-scoped call privacy & strict `jlns-admin` exclusion.
     * - `jlns-admin`: strictly blocked in UI and signaling layer.
     * - `team_manager`: group voice (`isGroupVoice = true`, audio-only) inside own `teamId` ONLY.
     * - `moderator`: audio-only (`videoAllowed = false`) within moderation scope.
     * - `athlete` / `coach`: audio/video for followers or same team.
     * - `member`: audio/video for followers/friends only.
     * Server signaling layer MUST mirror these exact checks before accepting any SDP/offer.
     */
    fun evaluateCall(
        callerUid: String,
        callerRole: JlsnRole,
        callerIsTeamManager: Boolean,
        targetProfile: AthleteProfile?,
        targetUid: String,
        isFollowingTarget: Boolean,
        sameTeam: Boolean,
        adminUids: Set<String>
    ): CallDecision {
        if (targetUid.isBlank() || targetUid == callerUid) {
            return CallDecision(false, false, "SELF_CALL_BLOCKED")
        }
        if (isJlnsAdminTarget(targetProfile, targetUid, adminUids)) {
            return CallDecision(false, false, "ADMIN_PROTECTED_NO_CALL")
        }
        return when {
            callerIsTeamManager || callerRole == JlsnRole.TEAM_MANAGER -> CallDecision(
                allowed = sameTeam,
                videoAllowed = false,
                reasonKey = if (sameTeam) "TEAM_GROUP_VOICE_OK" else "TEAM_SCOPE_ONLY",
                isGroupVoice = sameTeam
            )
            callerRole == JlsnRole.MODERATOR -> CallDecision(true, false, "MOD_AUDIO_ONLY")
            callerRole == JlsnRole.ATHLETE || callerRole == JlsnRole.COACH -> {
                val ok = isFollowingTarget || sameTeam
                CallDecision(ok, ok, if (ok) "OK" else "FOLLOW_OR_TEAM_REQUIRED")
            }
            callerRole == JlsnRole.MEMBER -> CallDecision(isFollowingTarget, isFollowingTarget, if (isFollowingTarget) "OK" else "FOLLOW_REQUIRED")
            else -> CallDecision(false, false, "FORBIDDEN")
        }
    }
}

// ---------------- 4b. Lightweight @Mention Extraction & Isolated Friendly Challenges ----------------

private val MENTION_REGEX = Regex("@([A-Za-z0-9_.-]{2,32})")

/** Extracts unique clean `@handle` mentions without triggering extra network queries. */
fun extractMentions(text: String): List<String> =
    MENTION_REGEX.findAll(text).map { it.groupValues[1] }.distinct().take(10).toList()

object FriendlyChallengePolicy {
    /**
     * Friendly challenges are strictly isolated from `jlns-admin` and blocked accounts.
     * Server mirror: dispatch via Cloud Function with Idempotency Key and zero JL wagering.
     */
    fun canChallenge(
        callerUid: String,
        targetProfile: AthleteProfile?,
        targetUid: String,
        isBlocked: Boolean,
        adminUids: Set<String>
    ): Boolean {
        if (targetUid.isBlank() || targetUid == callerUid || isBlocked) return false
        if (isJlnsAdminTarget(targetProfile, targetUid, adminUids)) return false
        return true
    }
}

// ---------------- 5. JLNS Badge Studio Models ----------------

enum class BadgeScope(val key: String) {
    COMMUNITY("COMMUNITY"),
    ATHLETICS("ATHLETICS"),
    TEAM_IDENTITY("TEAM_IDENTITY"),
    MODERATION_DISPLAY("MODERATION_DISPLAY");

    companion object {
        fun fromKey(raw: String?): BadgeScope =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: COMMUNITY
    }
}

@Keep
data class JlnsBadgeItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String = "",
    val description: String = "",
    val scope: String = BadgeScope.COMMUNITY.key,
    val accentHex: Long = 0xFFF2C14EL,
    val archived: Boolean = false,
    val grantedUids: Set<String> = emptySet(),
    val frozenUids: Set<String> = emptySet()
) {
    fun isVisibleTo(uid: String, role: JlsnRole, isVerifiedAdmin: Boolean): Boolean {
        if (isVerifiedAdmin) return true
        if (archived || frozenUids.contains(uid)) return false
        val badgeScope = BadgeScope.fromKey(scope)
        val roleMatch = when (badgeScope) {
            BadgeScope.COMMUNITY -> role == JlsnRole.MEMBER || grantedUids.contains(uid)
            BadgeScope.ATHLETICS -> role == JlsnRole.ATHLETE || role == JlsnRole.COACH
            BadgeScope.TEAM_IDENTITY -> role == JlsnRole.COACH || role == JlsnRole.ATHLETE
            BadgeScope.MODERATION_DISPLAY -> role == JlsnRole.MODERATOR
        }
        return roleMatch && (grantedUids.isEmpty() || grantedUids.contains(uid))
    }
}

// ---------------- 6. Four Live Games ----------------

enum class LiveGameType(val key: String, val labelEn: String, val labelFr: String, val labelAr: String) {
    REACTION_SPRINT("REACTION_SPRINT", "Reaction Sprint Duel", "Duel Sprint Réaction", "تحدي سرعة الاستجابة"),
    TRIVIA_CLASH("TRIVIA_CLASH", "Trivia Clash", "Clash Trivia", "صراع المعلومات"),
    CONNECT_4_BLITZ("CONNECT_4_BLITZ", "Connect 4 Blitz", "Puissance 4 Blitz", "كونكت 4 السريعة"),
    CARD_FLIP_MEMORY("CARD_FLIP_MEMORY", "Card Flip Memory Pro", "Mémoire Cartes Pro", "ذاكرة البطاقات")
}

@Keep
data class GameLeaderboardEntry(
    val rank: Int,
    val displayName: String,
    val score: Int,
    val prizeJl: Long,
    val teamId: String = ""
)

// ---------------- 7. Four Independent Draws (Africa/Algiers timezone) ----------------

enum class DrawOutcomeKind {
    REST_DAY_WAIT,
    TICKET_WON,
    JL_WON,
    NO_PRIZE,
    RARE_TOKEN_WON,
    INSUFFICIENT_TICKETS,
    WRONG_DAY
}

data class DrawRollResult(
    val kind: DrawOutcomeKind,
    val jlDelta: Long = 0L,
    val rareTokenDelta: Long = 0L,
    val ticketDelta: Long = 0L,
    val label: String = ""
)

object DrawsEngine {
    private val algiersTz: TimeZone = TimeZone.getTimeZone("Africa/Algiers")
    private val rng = SecureRandom()

    fun dayOfWeekAlgiers(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(algiersTz).apply { timeInMillis = nowMs }
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    /** `jour`: Sunday (1) through Thursday (5); Friday (6) and Saturday (7) are rest days. */
    fun isJourOpenAlgiers(nowMs: Long = System.currentTimeMillis()): Boolean {
        val dow = dayOfWeekAlgiers(nowMs)
        return dow in Calendar.SUNDAY..Calendar.THURSDAY
    }

    /** `friday`: Fridays ONLY in Africa/Algiers. */
    fun isFridayOpenAlgiers(nowMs: Long = System.currentTimeMillis()): Boolean =
        dayOfWeekAlgiers(nowMs) == Calendar.FRIDAY

    fun rollJour(nowMs: Long = System.currentTimeMillis()): DrawRollResult {
        if (!isJourOpenAlgiers(nowMs)) {
            return DrawRollResult(DrawOutcomeKind.REST_DAY_WAIT, label = "Fri/Sat Rest Day (Africa/Algiers)")
        }
        val roll = rng.nextInt(100)
        return if (roll < 35) {
            DrawRollResult(DrawOutcomeKind.TICKET_WON, ticketDelta = 1L, label = "+1 Draw Ticket")
        } else {
            DrawRollResult(DrawOutcomeKind.NO_PRIZE, label = "0 — Better luck tomorrow")
        }
    }

    /**
     * Exact Friday draw probabilities:
     * - 10,000 JL : 0.01%  (1 / 10,000)
     * - 500 JL    : 1.50%  (150 / 10,000)
     * - 200 JL    : 10.00% (1,000 / 10,000)
     * - 100 JL    : 50.00% (5,000 / 10,000)
     * - 0 JL      : 38.49% (3,849 / 10,000)
     */
    fun rollFriday(nowMs: Long = System.currentTimeMillis()): DrawRollResult {
        if (!isFridayOpenAlgiers(nowMs)) {
            return DrawRollResult(DrawOutcomeKind.WRONG_DAY, label = "Open Fridays only (Africa/Algiers)")
        }
        val r = rng.nextInt(10_000)
        return when {
            r == 0 -> DrawRollResult(DrawOutcomeKind.JL_WON, jlDelta = 10_000L, label = "+10,000 JL")
            r in 1..150 -> DrawRollResult(DrawOutcomeKind.JL_WON, jlDelta = 500L, label = "+500 JL")
            r in 151..1_150 -> DrawRollResult(DrawOutcomeKind.JL_WON, jlDelta = 200L, label = "+200 JL")
            r in 1_151..6_150 -> DrawRollResult(DrawOutcomeKind.JL_WON, jlDelta = 100L, label = "+100 JL")
            else -> DrawRollResult(DrawOutcomeKind.NO_PRIZE, label = "0 JL")
        }
    }

    /** Ticket-only Win/Loss: -100 / -50 / +25 / +50 JL with strict non-negative balance guard. */
    fun rollWinLoss(currentBalanceJl: Long, availableTickets: Long): DrawRollResult {
        if (availableTickets <= 0L) {
            return DrawRollResult(DrawOutcomeKind.INSUFFICIENT_TICKETS, label = "No tickets")
        }
        val options = listOf(-100L, -50L, 25L, 50L)
        val rawDelta = options[rng.nextInt(options.size)]
        val safeDelta = if (rawDelta < 0L) -minOf(-rawDelta, currentBalanceJl.coerceAtLeast(0L)) else rawDelta
        return DrawRollResult(
            kind = if (safeDelta >= 0L) DrawOutcomeKind.JL_WON else DrawOutcomeKind.NO_PRIZE,
            jlDelta = safeDelta,
            ticketDelta = -1L,
            label = if (safeDelta >= 0L) "+$safeDelta JL" else "$safeDelta JL"
        )
    }

    /** Ticket-only Rare Token draw: 0 to 5 tokens max. */
    fun rollRareToken(availableTickets: Long): DrawRollResult {
        if (availableTickets <= 0L) {
            return DrawRollResult(DrawOutcomeKind.INSUFFICIENT_TICKETS, label = "No tickets")
        }
        val tokens = rng.nextInt(6).toLong() // 0..5 max
        return DrawRollResult(
            kind = if (tokens > 0L) DrawOutcomeKind.RARE_TOKEN_WON else DrawOutcomeKind.NO_PRIZE,
            rareTokenDelta = tokens,
            ticketDelta = -1L,
            label = "+$tokens Apex TKN"
        )
    }
}

object ExpandedStoreCodec {
    fun encodeBadges(list: List<JlnsBadgeItem>): String =
        list.take(30).joinToString("\n~\n") { b ->
            listOf(
                b.id,
                b.title.replace("|", " "),
                b.description.replace("|", " "),
                b.scope,
                b.accentHex.toString(),
                if (b.archived) "1" else "0",
                b.grantedUids.joinToString(","),
                b.frozenUids.joinToString(",")
            ).joinToString("\t|\t")
        }

    fun decodeBadges(raw: String): List<JlnsBadgeItem> {
        if (raw.isBlank()) return defaultBadges()
        val parsed = raw.split("\n~\n").mapNotNull { line ->
            val p = line.split("\t|\t")
            if (p.size < 6) null else JlnsBadgeItem(
                id = p[0],
                title = p[1],
                description = p[2],
                scope = p[3],
                accentHex = p[4].toLongOrNull() ?: 0xFFF2C14EL,
                archived = p[5] == "1",
                grantedUids = p.getOrNull(6).orEmpty().split(",").filter { it.isNotBlank() }.toSet(),
                frozenUids = p.getOrNull(7).orEmpty().split(",").filter { it.isNotBlank() }.toSet()
            )
        }
        return parsed.ifEmpty { defaultBadges() }
    }

    fun defaultBadges(): List<JlnsBadgeItem> = listOf(
        JlnsBadgeItem("b_comm", "JLSN Community", "Verified community emblem (display only).", BadgeScope.COMMUNITY.key, 0xFFFFA73BL),
        JlnsBadgeItem("b_track", "Track Official", "Athletics track level emblem granted by jlns-admin.", BadgeScope.ATHLETICS.key, 0xFFF2C14EL),
        JlnsBadgeItem("b_team", "Squad Identity", "Team GUID affiliation badge (display only, not entry).", BadgeScope.TEAM_IDENTITY.key, 0xFF3BA99CL),
        JlnsBadgeItem("b_mod", "Moderation Emblem", "Official moderator display emblem (no extra powers).", BadgeScope.MODERATION_DISPLAY.key, 0xFF66C7FFL)
    )
}
