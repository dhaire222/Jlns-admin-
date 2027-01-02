package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp

/**
 * Private Team Public Publishing (Posts & 24h Stories), Story Viewer Log & Archive,
 * Dynamic Team Verification Badges (5 styles, separate from user `isVerified`), and
 * Role Badge System (6 options per role) with Inherit-then-Override.
 *
 * SECURITY MIRROR:
 * All server mutations MUST be enforced in `/functions/src/index.ts` (using `runTransaction`,
 * `idempotencyKey`, and mandatory `adminReason`) and `/firestore.rules`:
 *  - Only `team_manager` or `coach` belonging to the SAME active team (`GUID 01-99`) can publish.
 *  - `member` accounts and users outside the team can NEVER publish or edit team content.
 *  - Team verification flags (`isTeamVerified`, `teamVerifiedBadgeStyle`, `allowPublicPosts`,
 *    `allowPublicStories`) and global role badge config (`badge_config/global`) are strictly
 *    read-only for clients and mutable ONLY by verified `jlns-admin`
 *    (`daiaareziouk86@gmail.com` | UID `O1MrBd5ctxecoX97JUuzkwgQjrX2`, `email_verified == true`).
 *  - Badges are purely visual and have ZERO effect on JL balance, Apex TKN, draw tickets,
 *    `member` isolation from team spaces, or the `picode` gate.
 */

const val TEAM_STORY_TTL_MS: Long = 86_400_000L // Strictly 24 hours

enum class TeamVerifiedBadgeStyle(val key: String) {
    SHIELD_ORANGE_GOLD("shield_orange_gold"),
    HEXAGON_MEDAL("hexagon_medal"),
    GUID_CAPSULE("guid_capsule"),
    DOUBLE_CHECK_PLATINUM("double_check_platinum"),
    MINIMAL_WHITE_SHIELD("minimal_white_shield");

    companion object {
        fun fromKey(raw: String?): TeamVerifiedBadgeStyle =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
                ?: SHIELD_ORANGE_GOLD
    }
}

enum class BadgeInheritMode(val key: String) {
    INHERIT_DEFAULT("inherit_default"),
    CUSTOM("custom");

    companion object {
        fun fromKey(raw: String?): BadgeInheritMode =
            if (raw.equals(CUSTOM.key, ignoreCase = true)) CUSTOM else INHERIT_DEFAULT
    }
}

enum class RoleBadgeKey(val key: String, val ownerRoleKey: String?) {
    // Shared default across all 5 categories
    BLUE_VERIFIED_STANDARD("blue_verified_standard", null),

    // moderator (5 custom + standard)
    MOD_SCALE_FLAME("mod_scale_flame", "moderator"),
    MOD_SHIELD_COBALT("mod_shield_cobalt", "moderator"),
    MOD_WATCH_HEX("mod_watch_hex", "moderator"),
    MOD_SENTINEL_RING("mod_sentinel_ring", "moderator"),
    MOD_CREST_MONO("mod_crest_mono", "moderator"),

    // team_manager (5 custom + standard)
    MGR_CROWN_ORANGE("mgr_crown_orange", "team_manager"),
    MGR_VAULT_SHIELD("mgr_vault_shield", "team_manager"),
    MGR_GUID_TAG("mgr_guid_tag", "team_manager"),
    MGR_HEX_COMMAND("mgr_hex_command", "team_manager"),
    MGR_DUAL_CHECK("mgr_dual_check", "team_manager"),

    // coach (5 custom + standard)
    COACH_WHISTLE_CHECK("coach_whistle_check", "coach"),
    COACH_TRACK_SHIELD("coach_track_shield", "coach"),
    COACH_HEX_PRO("coach_hex_pro", "coach"),
    COACH_BAR_STRIPE("coach_bar_stripe", "coach"),
    COACH_SILVER_SEAL("coach_silver_seal", "coach"),

    // athlete (5 custom + standard)
    ATH_BOLT_CHECK("ath_bolt_check", "athlete"),
    ATH_LANE_BADGE("ath_lane_badge", "athlete"),
    ATH_CREST_GOLD("ath_crest_gold", "athlete"),
    ATH_PULSE_RING("ath_pulse_ring", "athlete"),
    ATH_CARBON_CHECK("ath_carbon_check", "athlete"),

    // member (5 custom + standard)
    MEM_CIRCLE_CHECK("mem_circle_check", "member"),
    MEM_FROST_TAG("mem_frost_tag", "member"),
    MEM_OUTLINE_TICK("mem_outline_tick", "member"),
    MEM_QUIET_PILL("mem_quiet_pill", "member"),
    MEM_SLATE_SEAL("mem_slate_seal", "member");

    companion object {
        fun fromKey(raw: String?): RoleBadgeKey =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
                ?: BLUE_VERIFIED_STANDARD

        /** Exact 5 supported badge role categories. */
        val SUPPORTED_ROLES: List<JlsnRole> = listOf(
            JlsnRole.MODERATOR,
            JlsnRole.TEAM_MANAGER,
            JlsnRole.COACH,
            JlsnRole.ATHLETE,
            JlsnRole.MEMBER
        )

        /** Canonical lowercase key matching Firestore & Cloud Functions. */
        fun roleKeyFor(role: JlsnRole): String = when (role) {
            JlsnRole.MODERATOR -> "moderator"
            JlsnRole.TEAM_MANAGER -> "team_manager"
            JlsnRole.COACH -> "coach"
            JlsnRole.ATHLETE -> "athlete"
            else -> "member"
        }

        /** Always returns the exact 6 badge keys valid for [role]. */
        fun allowedForRole(role: JlsnRole): List<RoleBadgeKey> {
            val rk = roleKeyFor(role)
            return listOf(BLUE_VERIFIED_STANDARD) + entries.filter { it.ownerRoleKey == rk }
        }
    }
}

@Keep
data class BadgeGlobalConfig(
    val defaultBadge: String = RoleBadgeKey.BLUE_VERIFIED_STANDARD.key,
    val roleBadges: Map<String, String> = emptyMap(),
    val roleModes: Map<String, String> = emptyMap(),
    val updatedBy: String = "",
    val updatedReason: String = "",
    val updatedAtMs: Long = 0L
) {
    fun modeFor(role: JlsnRole): BadgeInheritMode =
        BadgeInheritMode.fromKey(roleModes[RoleBadgeKey.roleKeyFor(role)])

    /**
     * Inherit-then-Override resolution:
     * - If a role is set to `custom` and its assigned key belongs to that role's 6 options, use it.
     * - Otherwise inherit `defaultBadge` (falling back to `blue_verified_standard` if invalid).
     */
    fun resolveEffectiveBadge(role: JlsnRole): RoleBadgeKey {
        val rk = RoleBadgeKey.roleKeyFor(role)
        val mode = BadgeInheritMode.fromKey(roleModes[rk])
        if (mode == BadgeInheritMode.CUSTOM) {
            val customKey = RoleBadgeKey.fromKey(roleBadges[rk])
            val allowed = RoleBadgeKey.allowedForRole(role)
            if (allowed.contains(customKey)) return customKey
        }
        return RoleBadgeKey.fromKey(defaultBadge)
    }

    fun isDefaultSafeKey(key: String): Boolean =
        RoleBadgeKey.entries.any { it.key == key }
}

enum class TeamPublishScope(val key: String) {
    TEAM_ONLY("team_only"),
    PUBLIC("public");

    companion object {
        fun fromKey(raw: String?): TeamPublishScope =
            if (raw.equals(PUBLIC.key, ignoreCase = true)) PUBLIC else TEAM_ONLY
    }
}

@Keep
data class TeamPublicPost(
    val id: String = "",
    val team: String = "JLSN",
    val teamId: String = "",
    val authorTeamGuid: String = "",
    val teamName: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: String = "coach",
    val visibility: String = TeamPublishScope.TEAM_ONLY.key, // "team_only" | "public"
    val caption: String = "",
    val mediaPreset: String = "ember",
    val photoBase64: String? = null,
    val hidden: Boolean = false,
    val archived: Boolean = false,
    val reviewedFlag: Boolean = false,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    val isTeamVerifiedSnapshot: Boolean = false,
    val teamBadgeStyleSnapshot: String = TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD.key,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val isPublic: Boolean get() = visibility.equals(TeamPublishScope.PUBLIC.key, ignoreCase = true)
    val createdAtMs: Long get() = createdAt?.toDate()?.time ?: 0L
}

@Keep
data class TeamPublicStory(
    val id: String = "",
    val team: String = "JLSN",
    val teamId: String = "",
    val authorTeamGuid: String = "",
    val teamName: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: String = "coach",
    val visibility: String = TeamPublishScope.TEAM_ONLY.key,
    val caption: String = "",
    val mediaPreset: String = "gold",
    val photoBase64: String? = null,
    val hidden: Boolean = false,
    val archived: Boolean = false,
    val reviewedFlag: Boolean = false,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    val isTeamVerifiedSnapshot: Boolean = false,
    val teamBadgeStyleSnapshot: String = TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD.key,
    val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val viewsCount: Long = 0L
) {
    val isPublic: Boolean get() = visibility.equals(TeamPublishScope.PUBLIC.key, ignoreCase = true)
    val createdAtMs: Long get() = createdAt?.toDate()?.time ?: 0L
    val expiresAtMs: Long get() = expiresAt?.toDate()?.time ?: (createdAtMs + TEAM_STORY_TTL_MS)
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        archived || hidden || expiresAtMs <= nowMs
}

@Keep
data class TeamStoryViewEntry(
    val viewerUid: String = "",
    val viewerName: String = "",
    val viewerRole: String = "member",
    val viewerAvatarPreset: String = "flame",
    val viewedAt: Timestamp? = null
) {
    val viewedAtMs: Long get() = viewedAt?.toDate()?.time ?: 0L
}

@Keep
data class TeamStoryArchiveItem(
    val id: String = "",
    val originalStoryId: String = "",
    val teamId: String = "",
    val authorTeamGuid: String = "",
    val teamName: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val visibility: String = TeamPublishScope.PUBLIC.key,
    val caption: String = "",
    val mediaPreset: String = "gold",
    val viewsCount: Long = 0L,
    val archivedReason: String = "expired_24h",
    val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val archivedAt: Timestamp? = null
)

/**
 * Authorization helper (UI guard mirrored identically in Cloud Functions + `/firestore.rules`).
 * Strictly requires active team + SAME team membership as `team_manager` or `coach` (or verified `jlns-admin`).
 * Members and cross-team accounts are unconditionally blocked.
 */
object TeamPublishingPolicy {
    fun canPublishToTeam(
        team: TeamRecord?,
        actorUid: String,
        actorRoleRaw: String?,
        actorRole: JlsnRole,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (team == null || team.isTeamClosed) return false
        if (isVerifiedAdmin) return true
        val isManager = (isTeamManagerKey(actorRoleRaw) || actorRole == JlsnRole.TEAM_MANAGER) &&
            team.teamManagerUid == actorUid
        val isTeamCoach = (actorRole == JlsnRole.COACH || actorRoleRaw.equals("coach", ignoreCase = true)) &&
            team.coachUids.contains(actorUid)
        return isManager || isTeamCoach
    }

    fun canPublishPublicPost(
        team: TeamRecord?,
        actorUid: String,
        actorRoleRaw: String?,
        actorRole: JlsnRole,
        isVerifiedAdmin: Boolean
    ): Boolean =
        canPublishToTeam(team, actorUid, actorRoleRaw, actorRole, isVerifiedAdmin) &&
            (isVerifiedAdmin || team?.allowPublicPosts == true)

    fun canPublishPublicStory(
        team: TeamRecord?,
        actorUid: String,
        actorRoleRaw: String?,
        actorRole: JlsnRole,
        isVerifiedAdmin: Boolean
    ): Boolean =
        canPublishToTeam(team, actorUid, actorRoleRaw, actorRole, isVerifiedAdmin) &&
            (isVerifiedAdmin || team?.allowPublicStories == true)

    fun canViewStoryViewers(
        story: TeamPublicStory,
        team: TeamRecord?,
        actorUid: String,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (isVerifiedAdmin) return true
        if (story.authorUid == actorUid) return true
        return team != null && !team.isTeamClosed &&
            (team.teamManagerUid == actorUid || team.coachUids.contains(actorUid))
    }

    fun canReadArchive(
        team: TeamRecord?,
        actorUid: String,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (isVerifiedAdmin) return true
        return team != null && !team.isTeamClosed &&
            (team.teamManagerUid == actorUid || team.coachUids.contains(actorUid))
    }

    fun remainingStoryLabel(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffMs = (expiresAtMs - nowMs).coerceAtLeast(0L)
        if (diffMs == 0L) return "0m"
        val hours = diffMs / 3_600_000L
        val mins = (diffMs % 3_600_000L) / 60_000L
        return if (hours > 0L) "${hours}h ${mins}m" else "${mins.coerceAtLeast(1L)}m"
    }
}
