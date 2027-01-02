package com.example.data

import androidx.annotation.Keep
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

/**
 * Teams Command Center — Lifecycle, Self-Assigned GUID (01..99), Treasury (10,000 JL default),
 * Admin-Managed Package Catalog, Team Creation Requests, and Session-Only `picode` Gate.
 *
 * SECURITY MIRROR:
 * All mutations below execute inside deterministic local state mirrored to `audit_logs`
 * with explicit `idempotencyKey` and mandatory `adminReason` (>= 3 chars).
 * In production backend, every write MUST run via Cloud Functions + Firestore Transactions
 * checking `request.auth.uid`, `email_verified == true`, role, `teamId`, and `isTeamClosed`,
 * while `/firestore.rules` blocks direct client mutations to closed teams, treasury, GUID, and picode hashes.
 */

enum class TeamAuditCategory(val key: String) {
    ALL("ALL"),
    LIFECYCLE("LIFECYCLE"),
    GUID("GUID"),
    TREASURY("TREASURY"),
    PICODE("PICODE"),
    REQUESTS("REQUESTS")
}

@Keep
data class TeamRecord(
    val teamId: String = "t_${UUID.randomUUID().toString().take(8)}",
    val guid: String = "01", // Auto-assigned "01".."99" by system/admin only
    val previousGuid: String = "",
    val name: String = "",
    val bio: String = "",
    val teamEmblemId: String = "flame",
    val status: String = "active", // "active" | "closed"
    val isTeamClosed: Boolean = false,
    val acceptingJoinRequests: Boolean = true,
    val teamManagerUid: String = "",
    val coachUids: Set<String> = emptySet(),
    val athleteUids: Set<String> = emptySet(),
    val teamTreasuryJL: Long = 10_000L,
    val teamTreasuryApexTkn: Long = 0L,
    val picodeHash: String = "",
    val picodeSalt: String = "",
    // Display preview strictly gated in UI to active team_manager & verified jlns-admin
    val picodeVaultPreview: String = "",
    val picodeVersion: Int = 1,
    val failedGateAttempts: Int = 0,
    val gateCooldownUntilMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    // Dynamic Team Verification Badge & Public Publishing flags (server-only / jlns-admin controlled)
    val isTeamVerified: Boolean = false,
    val teamVerifiedBadgeStyle: String = TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD.key,
    val teamVerifiedReason: String = "",
    val teamVerifiedAtMs: Long = 0L,
    val teamVerifiedBy: String = "",
    val allowPublicPosts: Boolean = true,
    val allowPublicStories: Boolean = true
)

@Keep
data class TeamPackageItem(
    val id: String = "pkg_${UUID.randomUUID().toString().take(6)}",
    val title: String = "",
    val description: String = "",
    val costJl: Long = 250L,
    val durationDays: Int = 30,
    val enabled: Boolean = true
)

@Keep
data class TeamCreationRequest(
    val id: String = "treq_${UUID.randomUUID().toString().take(6)}",
    val requesterUid: String = "",
    val requesterName: String = "",
    val proposedName: String = "",
    val teamEmblemId: String = "flame",
    val bio: String = "",
    val optionalStaffNote: String = "",
    val status: String = "pending", // "pending" | "approved" | "rejected" | "revision"
    val rejectionReason: String = "",
    val revisionNotes: String = "",
    val reviewedBy: String = "",
    val reviewedAtMs: Long = 0L,
    val resubmissionCount: Int = 0,
    val cooldownUntilMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Keep
data class PicodeChangeRequest(
    val id: String = "pcreq_${UUID.randomUUID().toString().take(6)}",
    val teamId: String = "",
    val requesterUid: String = "",
    val proposedPicode: String = "",
    val reason: String = "",
    val status: String = "pending", // "pending" | "approved" | "rejected"
    val adminReason: String = "",
    val cooldownUntilMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Keep
data class TeamTreasuryTx(
    val id: String = UUID.randomUUID().toString().take(8),
    val teamId: String = "",
    val actorUid: String = "",
    val recipientUid: String = "",
    val packageId: String = "",
    val amountJl: Long = 0L,
    val amountApex: Long = 0L,
    val kind: String = "",
    val idempotencyKey: String = "",
    val reason: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Keep
data class TeamAuditEvent(
    val id: String = UUID.randomUUID().toString().take(8),
    val category: String = TeamAuditCategory.LIFECYCLE.key,
    val teamId: String = "",
    val previousGuid: String = "",
    val action: String = "",
    val actorUid: String = "",
    val adminReason: String = "",
    val details: String = "",
    val idempotencyKey: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class TeamsCommandState(
    val teams: List<TeamRecord> = emptyList(),
    val packages: List<TeamPackageItem> = TeamsCommandEngine.defaultPackages(),
    val creationRequests: List<TeamCreationRequest> = emptyList(),
    val picodeRequests: List<PicodeChangeRequest> = emptyList(),
    val treasuryTxs: List<TeamTreasuryTx> = emptyList(),
    val auditEvents: List<TeamAuditEvent> = emptyList(),
    val processedIdempotencyKeys: Set<String> = emptySet()
)

data class TeamOpResult(
    val state: TeamsCommandState,
    val ok: Boolean,
    val messageKey: String,
    val allocatedGuid: String = ""
)

data class GateUnlockSession(
    val teamId: String,
    val picodeVersion: Int,
    val unlockedAtMs: Long = System.currentTimeMillis()
)

object TeamsCommandEngine {
    const val DEFAULT_INITIAL_TREASURY_JL = 10_000L
    const val MAX_GATE_ATTEMPTS = 5
    const val COOLDOWN_MS = 15L * 60_000L // 15 minutes cooldown
    private val algiersTz: TimeZone = TimeZone.getTimeZone("Africa/Algiers")

    fun defaultPackages(): List<TeamPackageItem> = listOf(
        TeamPackageItem("pkg_sprint_7", "Sprint Boost 7d", "Internal squad training pack", 250L, 7, true),
        TeamPackageItem("pkg_squad_30", "Squad Pro 30d", "Monthly team operations pack", 850L, 30, true),
        TeamPackageItem("pkg_elite_90", "Elite Track 90d", "Quarter season athletics pack", 2200L, 90, true)
    )

    fun newSalt(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPicode(picode: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:${picode.trim()}".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Requires >= 8 chars containing letters, digits, and at least one symbol. */
    fun isStrongPicode(raw: String): Boolean {
        val p = raw.trim()
        if (p.length < 8) return false
        val hasLetter = p.any { it.isLetter() }
        val hasDigit = p.any { it.isDigit() }
        val hasSymbol = p.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        return hasLetter && hasDigit && hasSymbol
    }

    fun normalizeKey(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")

    /** Returns lowest free GUID in "01".."99" across active teams; null if pool exhausted. */
    fun allocateFreeGuid(teams: List<TeamRecord>): String? {
        val used = teams.filter { !it.isTeamClosed && it.guid.isNotBlank() }.map { it.guid.padStart(2, '0') }.toSet()
        for (i in 1..99) {
            val candidate = i.toString().padStart(2, '0')
            if (!used.contains(candidate)) return candidate
        }
        return null
    }

    fun isTeamRestDayAlgiers(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance(algiersTz).apply { timeInMillis = nowMs }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return dow == Calendar.FRIDAY || dow == Calendar.SATURDAY
    }

    fun isAttendanceAllowed(team: TeamRecord?, nowMs: Long = System.currentTimeMillis()): Boolean =
        team != null && !team.isTeamClosed && !isTeamRestDayAlgiers(nowMs)

    /** Strict role check for viewing/opening Team Settings. Hidden from coach, athlete, member. */
    fun canAccessTeamSettings(
        team: TeamRecord,
        actorUid: String,
        actorRoleRaw: String?,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (isVerifiedAdmin) return true
        return !team.isTeamClosed && isTeamManagerKey(actorRoleRaw) && team.teamManagerUid == actorUid
    }

    /** Exclusive visibility for `picode` preview behind show/hide toggle. */
    fun canViewPicode(
        team: TeamRecord,
        actorUid: String,
        actorRoleRaw: String?,
        isVerifiedAdmin: Boolean
    ): Boolean = canAccessTeamSettings(team, actorUid, actorRoleRaw, isVerifiedAdmin)

    /** Strictly `jlns-admin` or `team_manager` with `featureOverrides.canCreateTeam == true`. */
    fun canSubmitTeamRequest(
        actorRole: JlsnRole,
        actorRoleRaw: String?,
        overrides: Map<String, Boolean>,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (isVerifiedAdmin) return true
        if (!isTeamManagerKey(actorRoleRaw)) return false
        return overrides["canCreateTeam"] == true
    }

    // ---------------- Guarded Atomic Operations (mirror Cloud Functions) ----------------

    fun closeTeam(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        adminReason: String,
        idempotencyKey: String,
        releaseGuid: Boolean = false
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val cleanReason = adminReason.trim()
        if (cleanReason.length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val target = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val prevGuid = target.guid
        val updated = target.copy(
            status = "closed",
            isTeamClosed = true,
            previousGuid = prevGuid,
            guid = if (releaseGuid) "" else target.guid,
            picodeVersion = target.picodeVersion + 1 // invalidates open voice/picode sessions
        )
        val ev = TeamAuditEvent(
            category = if (releaseGuid) TeamAuditCategory.GUID.key else TeamAuditCategory.LIFECYCLE.key,
            teamId = teamId,
            previousGuid = prevGuid,
            action = if (releaseGuid) "TEAM_CLOSED_GUID_RELEASED" else "TEAM_CLOSED",
            actorUid = actorUid,
            adminReason = cleanReason,
            details = "name=${target.name} | prevGuid=$prevGuid | archived_preserved=true",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.map { if (it.teamId == teamId) updated else it },
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_TEAM_CLOSED"
        )
    }

    fun reopenTeam(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        adminReason: String,
        idempotencyKey: String
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val cleanReason = adminReason.trim()
        if (cleanReason.length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val target = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val desiredGuid = target.guid.ifBlank { target.previousGuid }.padStart(2, '0')
        val conflict = state.teams.any { it.teamId != teamId && !it.isTeamClosed && it.guid.padStart(2, '0') == desiredGuid }
        val finalGuid = if (desiredGuid.length == 2 && desiredGuid != "00" && !conflict) {
            desiredGuid
        } else {
            allocateFreeGuid(state.teams) ?: return TeamOpResult(state, false, "ERR_GUID_POOL_FULL")
        }
        val reassigned = finalGuid != target.guid && target.guid.isNotBlank()
        val updated = target.copy(
            status = "active",
            isTeamClosed = false,
            previousGuid = if (reassigned) target.guid else target.previousGuid,
            guid = finalGuid
        )
        val ev = TeamAuditEvent(
            category = if (reassigned) TeamAuditCategory.GUID.key else TeamAuditCategory.LIFECYCLE.key,
            teamId = teamId,
            previousGuid = target.guid.ifBlank { target.previousGuid },
            action = if (reassigned) "TEAM_REOPENED_GUID_REASSIGNED" else "TEAM_REOPENED",
            actorUid = actorUid,
            adminReason = cleanReason,
            details = "guid=$finalGuid | conflict=$conflict",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.map { if (it.teamId == teamId) updated else it },
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            if (reassigned) "OK_TEAM_REOPENED_NEW_GUID" else "OK_TEAM_REOPENED",
            allocatedGuid = finalGuid
        )
    }

    fun deleteTeamReleaseGuid(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        adminReason: String,
        idempotencyKey: String
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val cleanReason = adminReason.trim()
        if (cleanReason.length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val target = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.GUID.key,
            teamId = teamId,
            previousGuid = target.guid.ifBlank { target.previousGuid },
            action = "TEAM_DELETED_GUID_RELEASED",
            actorUid = actorUid,
            adminReason = cleanReason,
            details = "name=${target.name} | previousGuid=${target.guid}",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.filterNot { it.teamId == teamId },
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_GUID_RELEASED"
        )
    }

    fun adjustTreasuryAdmin(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        deltaJl: Long,
        deltaApex: Long,
        adminReason: String,
        idempotencyKey: String
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val cleanReason = adminReason.trim()
        if (cleanReason.length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val target = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val nextJl = (target.teamTreasuryJL + deltaJl)
        val nextApex = (target.teamTreasuryApexTkn + deltaApex)
        if (nextJl < 0L || nextApex < 0L) return TeamOpResult(state, false, "ERR_NEGATIVE_BALANCE")
        val tx = TeamTreasuryTx(
            teamId = teamId,
            actorUid = actorUid,
            amountJl = deltaJl,
            amountApex = deltaApex,
            kind = "ADMIN_TREASURY_ADJUST",
            idempotencyKey = idempotencyKey,
            reason = cleanReason
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.TREASURY.key,
            teamId = teamId,
            action = "TREASURY_ADMIN_ADJUST",
            actorUid = actorUid,
            adminReason = cleanReason,
            details = "JL=$deltaJl | Apex=$deltaApex | newJL=$nextJl | newApex=$nextApex",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.map {
                    if (it.teamId == teamId) it.copy(teamTreasuryJL = nextJl, teamTreasuryApexTkn = nextApex) else it
                },
                treasuryTxs = listOf(tx) + state.treasuryTxs.take(199),
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_TREASURY_UPDATED"
        )
    }

    /** `team_manager` transfers JL from own active team treasury to same-team coach/athlete ONLY. */
    fun transferJlToMember(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        actorRoleRaw: String?,
        isVerifiedAdmin: Boolean,
        recipientUid: String,
        recipientRole: JlsnRole,
        recipientTeamId: String,
        amountJl: Long,
        idempotencyKey: String
    ): TeamOpResult {
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val target = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        if (target.isTeamClosed) return TeamOpResult(state, false, "ERR_TEAM_CLOSED")
        val isAuthorized = isVerifiedAdmin || (isTeamManagerKey(actorRoleRaw) && target.teamManagerUid == actorUid)
        if (!isAuthorized) return TeamOpResult(state, false, "ERR_FORBIDDEN")
        if (recipientRole != JlsnRole.COACH && recipientRole != JlsnRole.ATHLETE) {
            return TeamOpResult(state, false, "ERR_RECIPIENT_ROLE")
        }
        val inSameTeam = recipientTeamId == teamId || target.coachUids.contains(recipientUid) || target.athleteUids.contains(recipientUid)
        if (!inSameTeam) return TeamOpResult(state, false, "ERR_CROSS_TEAM_BLOCKED")
        if (amountJl <= 0L || amountJl > target.teamTreasuryJL) return TeamOpResult(state, false, "ERR_INSUFFICIENT_TREASURY")
        val tx = TeamTreasuryTx(
            teamId = teamId,
            actorUid = actorUid,
            recipientUid = recipientUid,
            amountJl = -amountJl,
            kind = "TREASURY_TRANSFER_JL",
            idempotencyKey = idempotencyKey,
            reason = "Squad JL distribution"
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.TREASURY.key,
            teamId = teamId,
            action = "TREASURY_JL_DISTRIBUTED",
            actorUid = actorUid,
            adminReason = "Squad distribution",
            details = "to=$recipientUid | amount=$amountJl JL",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.map {
                    if (it.teamId == teamId) it.copy(teamTreasuryJL = it.teamTreasuryJL - amountJl) else it
                },
                treasuryTxs = listOf(tx) + state.treasuryTxs.take(199),
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_TRANSFER_DONE"
        )
    }

    /** `team_manager` purchases an enabled admin-catalog package using `teamTreasuryJL` ONLY. */
    fun purchaseCatalogPackage(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        actorRoleRaw: String?,
        isVerifiedAdmin: Boolean,
        packageId: String,
        recipientUid: String,
        recipientRole: JlsnRole,
        idempotencyKey: String
    ): TeamOpResult {
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val target = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        if (target.isTeamClosed) return TeamOpResult(state, false, "ERR_TEAM_CLOSED")
        val isAuthorized = isVerifiedAdmin || (isTeamManagerKey(actorRoleRaw) && target.teamManagerUid == actorUid)
        if (!isAuthorized) return TeamOpResult(state, false, "ERR_FORBIDDEN")
        if (recipientRole != JlsnRole.COACH && recipientRole != JlsnRole.ATHLETE) {
            return TeamOpResult(state, false, "ERR_RECIPIENT_ROLE")
        }
        val pkg = state.packages.firstOrNull { it.id == packageId && it.enabled }
            ?: return TeamOpResult(state, false, "ERR_PACKAGE_DISABLED")
        if (target.teamTreasuryJL < pkg.costJl) return TeamOpResult(state, false, "ERR_INSUFFICIENT_TREASURY")
        val tx = TeamTreasuryTx(
            teamId = teamId,
            actorUid = actorUid,
            recipientUid = recipientUid,
            packageId = pkg.id,
            amountJl = -pkg.costJl,
            kind = "TREASURY_CATALOG_PURCHASE",
            idempotencyKey = idempotencyKey,
            reason = pkg.title
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.TREASURY.key,
            teamId = teamId,
            action = "TREASURY_PACKAGE_PURCHASED",
            actorUid = actorUid,
            adminReason = pkg.title,
            details = "pkg=${pkg.id} | to=$recipientUid | cost=${pkg.costJl} JL",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.map {
                    if (it.teamId == teamId) it.copy(teamTreasuryJL = it.teamTreasuryJL - pkg.costJl) else it
                },
                treasuryTxs = listOf(tx) + state.treasuryTxs.take(199),
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_PACKAGE_PURCHASED"
        )
    }

    /** Approves a pending team creation request: allocates free GUID (01..99) + 10,000 JL treasury. */
    fun approveTeamCreationRequest(
        state: TeamsCommandState,
        reqId: String,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        coachUid: String,
        initialTreasuryJl: Long = DEFAULT_INITIAL_TREASURY_JL,
        adminReason: String,
        idempotencyKey: String
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        if (adminReason.trim().length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val req = state.creationRequests.firstOrNull { it.id == reqId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val guid = allocateFreeGuid(state.teams) ?: return TeamOpResult(state, false, "ERR_GUID_POOL_FULL")
        val salt = newSalt()
        val initialPicode = "JLSN#$guid${(10..99).random()}"
        val newTeam = TeamRecord(
            guid = guid,
            name = req.proposedName.trim(),
            bio = req.bio.trim(),
            teamEmblemId = req.teamEmblemId,
            teamManagerUid = req.requesterUid,
            coachUids = if (coachUid.isNotBlank()) setOf(coachUid) else emptySet(),
            teamTreasuryJL = initialTreasuryJl.coerceAtLeast(0L),
            picodeSalt = salt,
            picodeHash = hashPicode(initialPicode, salt),
            picodeVaultPreview = initialPicode,
            picodeVersion = 1
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.REQUESTS.key,
            teamId = newTeam.teamId,
            action = "TEAM_REQUEST_APPROVED",
            actorUid = actorUid,
            adminReason = adminReason.trim(),
            details = "name=${newTeam.name} | guid=$guid | initJL=${newTeam.teamTreasuryJL}",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = listOf(newTeam) + state.teams,
                creationRequests = state.creationRequests.map {
                    if (it.id == reqId) it.copy(status = "approved", reviewedBy = actorUid, reviewedAtMs = System.currentTimeMillis()) else it
                },
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_REQUEST_APPROVED",
            allocatedGuid = guid
        )
    }

    /** Approves a `picode` change request: rotates salted SHA-256 hash & bumps `picodeVersion++`. */
    fun approvePicodeChange(
        state: TeamsCommandState,
        reqId: String,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        adminReason: String,
        idempotencyKey: String
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        if (adminReason.trim().length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val req = state.picodeRequests.firstOrNull { it.id == reqId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val team = state.teams.firstOrNull { it.teamId == req.teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        if (!isStrongPicode(req.proposedPicode)) return TeamOpResult(state, false, "ERR_PICODE_WEAK")
        val salt = newSalt()
        val updated = team.copy(
            picodeSalt = salt,
            picodeHash = hashPicode(req.proposedPicode, salt),
            picodeVaultPreview = req.proposedPicode.trim(),
            picodeVersion = team.picodeVersion + 1
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.PICODE.key,
            teamId = team.teamId,
            action = "PICODE_ROTATED",
            actorUid = actorUid,
            adminReason = adminReason.trim(),
            details = "picodeVersion=${updated.picodeVersion} | sessions_invalidated=true",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.map { if (it.teamId == team.teamId) updated else it },
                picodeRequests = state.picodeRequests.map {
                    if (it.id == reqId) it.copy(status = "approved", adminReason = adminReason.trim()) else it
                },
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_PICODE_ROTATED"
        )
    }

    /** Submits a new team creation request with duplicate-pending, cooldown, and resubmission tracking. */
    fun submitCreationRequest(
        state: TeamsCommandState,
        requesterUid: String,
        requesterName: String,
        actorRole: JlsnRole,
        actorRoleRaw: String?,
        overrides: Map<String, Boolean>,
        isVerifiedAdmin: Boolean,
        proposedName: String,
        bio: String,
        nowMs: Long = System.currentTimeMillis()
    ): TeamOpResult {
        if (!canSubmitTeamRequest(actorRole, actorRoleRaw, overrides, isVerifiedAdmin)) {
            return TeamOpResult(state, false, "ERR_FORBIDDEN")
        }
        val cleanName = proposedName.trim()
        if (cleanName.length < 2) return TeamOpResult(state, false, "ERR_NAME_SHORT")
        if (state.creationRequests.any { it.requesterUid == requesterUid && it.status == "pending" }) {
            return TeamOpResult(state, false, "ERR_DUPLICATE_PENDING")
        }
        val latest = state.creationRequests.filter { it.requesterUid == requesterUid }.maxByOrNull { it.createdAtMs }
        if (latest != null && latest.cooldownUntilMs > nowMs && !isVerifiedAdmin) {
            return TeamOpResult(state, false, "ERR_COOLDOWN_ACTIVE")
        }
        val nextResub = if (latest != null && (latest.status == "revision" || latest.status == "rejected")) {
            latest.resubmissionCount + 1
        } else 0
        val req = TeamCreationRequest(
            requesterUid = requesterUid,
            requesterName = requesterName.ifBlank { "JLSN Member" },
            proposedName = cleanName.take(40),
            bio = bio.trim().take(160),
            resubmissionCount = nextResub,
            createdAtMs = nowMs
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.REQUESTS.key,
            teamId = req.id,
            action = "TEAM_REQUEST_SUBMITTED",
            actorUid = requesterUid,
            adminReason = "pending",
            details = "name=${req.proposedName} | resubmission=$nextResub",
            idempotencyKey = "subreq_${req.id}"
        )
        return TeamOpResult(
            state.copy(
                creationRequests = listOf(req) + state.creationRequests,
                auditEvents = listOf(ev) + state.auditEvents.take(199)
            ),
            true,
            "OK_REQUEST_SUBMITTED"
        )
    }

    /** Admin reject / request-revision on a pending team creation request with audit log + cooldown. */
    fun reviewCreationRequestAdmin(
        state: TeamsCommandState,
        reqId: String,
        decision: String, // "rejected" | "revision"
        actorUid: String,
        isVerifiedAdmin: Boolean,
        adminReason: String,
        idempotencyKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val cleanReason = adminReason.trim()
        if (cleanReason.length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val req = state.creationRequests.firstOrNull { it.id == reqId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        if (req.status != "pending") return TeamOpResult(state, false, "ERR_ALREADY_REVIEWED")
        val isRev = decision == "revision"
        val updatedReq = req.copy(
            status = if (isRev) "revision" else "rejected",
            rejectionReason = if (!isRev) cleanReason else "",
            revisionNotes = if (isRev) cleanReason else "",
            reviewedBy = actorUid,
            reviewedAtMs = nowMs,
            resubmissionCount = if (isRev) req.resubmissionCount + 1 else req.resubmissionCount,
            cooldownUntilMs = nowMs + COOLDOWN_MS
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.REQUESTS.key,
            teamId = req.id,
            action = if (isRev) "TEAM_REQUEST_REVISION" else "TEAM_REQUEST_REJECTED",
            actorUid = actorUid,
            adminReason = cleanReason,
            details = "name=${req.proposedName} | resub=${updatedReq.resubmissionCount} | cooldown=15m",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                creationRequests = state.creationRequests.map { if (it.id == reqId) updatedReq else it },
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            if (isRev) "OK_REQUEST_REVISION" else "OK_REQUEST_REJECTED"
        )
    }

    /** Updates team name/bio (GUID remains immutable) and writes an audit record. */
    fun updateTeamIdentityWithAudit(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        actorRoleRaw: String?,
        isVerifiedAdmin: Boolean,
        newName: String,
        newBio: String
    ): TeamOpResult {
        val team = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        if (!canAccessTeamSettings(team, actorUid, actorRoleRaw, isVerifiedAdmin)) {
            return TeamOpResult(state, false, "ERR_FORBIDDEN")
        }
        val cleanName = newName.trim().take(40)
        if (cleanName.length < 2) return TeamOpResult(state, false, "ERR_NAME_SHORT")
        val cleanBio = newBio.trim().take(160)
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.LIFECYCLE.key,
            teamId = teamId,
            previousGuid = team.guid,
            action = "TEAM_IDENTITY_UPDATED",
            actorUid = actorUid,
            adminReason = "Identity update",
            details = "name=$cleanName | guid=${team.guid}",
            idempotencyKey = "idupd_${teamId}_${System.currentTimeMillis()}"
        )
        return TeamOpResult(
            state.copy(
                teams = state.teams.map { if (it.teamId == teamId) it.copy(name = cleanName, bio = cleanBio) else it },
                auditEvents = listOf(ev) + state.auditEvents.take(199)
            ),
            true,
            "OK_IDENTITY_UPDATED"
        )
    }

    /** Submits a picode change request with strength, duplicate-pending, and cooldown checks. */
    fun submitPicodeChangeRequest(
        state: TeamsCommandState,
        teamId: String,
        actorUid: String,
        actorRoleRaw: String?,
        isVerifiedAdmin: Boolean,
        proposedPicode: String,
        reason: String,
        nowMs: Long = System.currentTimeMillis()
    ): TeamOpResult {
        val team = state.teams.firstOrNull { it.teamId == teamId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        if (!canAccessTeamSettings(team, actorUid, actorRoleRaw, isVerifiedAdmin)) {
            return TeamOpResult(state, false, "ERR_FORBIDDEN")
        }
        if (!isStrongPicode(proposedPicode)) return TeamOpResult(state, false, "ERR_PICODE_WEAK")
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.picodeRequests.any { it.teamId == teamId && it.status == "pending" }) {
            return TeamOpResult(state, false, "ERR_DUPLICATE_PENDING")
        }
        val latest = state.picodeRequests.filter { it.teamId == teamId }.maxByOrNull { it.createdAtMs }
        if (latest != null && latest.cooldownUntilMs > nowMs && !isVerifiedAdmin) {
            return TeamOpResult(state, false, "ERR_COOLDOWN_ACTIVE")
        }
        val req = PicodeChangeRequest(
            teamId = teamId,
            requesterUid = actorUid,
            proposedPicode = proposedPicode.trim(),
            reason = cleanReason,
            createdAtMs = nowMs
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.PICODE.key,
            teamId = teamId,
            action = "PICODE_CHANGE_REQUESTED",
            actorUid = actorUid,
            adminReason = cleanReason,
            details = "reqId=${req.id}",
            idempotencyKey = "pcreq_${req.id}"
        )
        return TeamOpResult(
            state.copy(
                picodeRequests = listOf(req) + state.picodeRequests,
                auditEvents = listOf(ev) + state.auditEvents.take(199)
            ),
            true,
            "OK_PICODE_REQUESTED"
        )
    }

    /** Admin rejects a pending picode change request with mandatory reason, cooldown, and audit log. */
    fun rejectPicodeRequestWithAudit(
        state: TeamsCommandState,
        reqId: String,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        adminReason: String,
        idempotencyKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val cleanReason = adminReason.trim()
        if (cleanReason.length < 3) return TeamOpResult(state, false, "ERR_REASON_SHORT")
        if (state.processedIdempotencyKeys.contains(idempotencyKey)) return TeamOpResult(state, true, "OK_IDEMPOTENT")
        val req = state.picodeRequests.firstOrNull { it.id == reqId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.PICODE.key,
            teamId = req.teamId,
            action = "PICODE_REQUEST_REJECTED",
            actorUid = actorUid,
            adminReason = cleanReason,
            details = "reqId=$reqId | cooldown=15m",
            idempotencyKey = idempotencyKey
        )
        return TeamOpResult(
            state.copy(
                picodeRequests = state.picodeRequests.map {
                    if (it.id == reqId) it.copy(status = "rejected", adminReason = cleanReason, cooldownUntilMs = nowMs + COOLDOWN_MS) else it
                },
                auditEvents = listOf(ev) + state.auditEvents.take(199),
                processedIdempotencyKeys = state.processedIdempotencyKeys + idempotencyKey
            ),
            true,
            "OK_PICODE_REJECTED"
        )
    }

    fun addPackageWithAudit(
        state: TeamsCommandState,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        title: String,
        costJl: Long,
        durationDays: Int = 30
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.length < 2 || costJl <= 0L) return TeamOpResult(state, false, "ERR_INVALID_PACKAGE")
        val pkg = TeamPackageItem(
            id = "pkg_${UUID.randomUUID().toString().take(6)}",
            title = cleanTitle,
            costJl = costJl,
            durationDays = durationDays.coerceIn(1, 365),
            enabled = true
        )
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.TREASURY.key,
            teamId = pkg.id,
            action = "TEAM_PACKAGE_ADDED",
            actorUid = actorUid,
            adminReason = cleanTitle,
            details = "cost=$costJl JL | days=${pkg.durationDays}",
            idempotencyKey = "addpkg_${pkg.id}"
        )
        return TeamOpResult(
            state.copy(
                packages = listOf(pkg) + state.packages,
                auditEvents = listOf(ev) + state.auditEvents.take(199)
            ),
            true,
            "OK_PACKAGE_ADDED"
        )
    }

    fun togglePackageWithAudit(
        state: TeamsCommandState,
        actorUid: String,
        isVerifiedAdmin: Boolean,
        packageId: String,
        enabled: Boolean
    ): TeamOpResult {
        if (!isVerifiedAdmin) return TeamOpResult(state, false, "ERR_ADMIN_ONLY")
        val pkg = state.packages.firstOrNull { it.id == packageId } ?: return TeamOpResult(state, false, "ERR_NOT_FOUND")
        val ev = TeamAuditEvent(
            category = TeamAuditCategory.TREASURY.key,
            teamId = packageId,
            action = "TEAM_PACKAGE_TOGGLED",
            actorUid = actorUid,
            adminReason = "${pkg.title}: enabled=$enabled",
            details = "pkg=$packageId | enabled=$enabled",
            idempotencyKey = "tglpkg_${packageId}_${System.currentTimeMillis()}"
        )
        return TeamOpResult(
            state.copy(
                packages = state.packages.map { if (it.id == packageId) it.copy(enabled = enabled) else it },
                auditEvents = listOf(ev) + state.auditEvents.take(199)
            ),
            true,
            "OK_PACKAGE_TOGGLED"
        )
    }

    /** True when an open voice/chat channel must close immediately (closed team, revoked membership, or rotated picodeVersion). */
    fun shouldForceCloseChannel(
        team: TeamRecord?,
        actorUid: String,
        sessionPicodeVersion: Int?
    ): Boolean {
        if (team == null || team.isTeamClosed) return true
        val stillMember = team.teamManagerUid == actorUid ||
            team.coachUids.contains(actorUid) ||
            team.athleteUids.contains(actorUid)
        if (!stillMember) return true
        if (sessionPicodeVersion != null && team.picodeVersion != sessionPicodeVersion) return true
        return false
    }

    /**
     * Exact normalized match for Team Gate UI.
     * Always returns unified generic error key (`ERR_GATE_GENERIC`) so attackers cannot enumerate teams.
     */
    fun verifyGate(
        state: TeamsCommandState,
        query: String,
        picodeInput: String,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<TeamsCommandState, GateUnlockSession?> {
        val norm = normalizeKey(query)
        val team = state.teams.firstOrNull {
            !it.isTeamClosed && (normalizeKey(it.guid) == norm || normalizeKey(it.name) == norm)
        } ?: return state to null
        if (team.gateCooldownUntilMs > nowMs) return state to null
        val match = team.picodeHash.isNotBlank() && hashPicode(picodeInput, team.picodeSalt) == team.picodeHash
        return if (match) {
            val reset = team.copy(failedGateAttempts = 0, gateCooldownUntilMs = 0L)
            state.copy(teams = state.teams.map { if (it.teamId == team.teamId) reset else it }) to
                GateUnlockSession(team.teamId, team.picodeVersion, nowMs)
        } else {
            val nextFails = team.failedGateAttempts + 1
            val cool = if (nextFails >= MAX_GATE_ATTEMPTS) nowMs + COOLDOWN_MS else 0L
            val penalized = team.copy(failedGateAttempts = nextFails, gateCooldownUntilMs = cool)
            state.copy(teams = state.teams.map { if (it.teamId == team.teamId) penalized else it }) to null
        }
    }
}

object TeamsStoreCodec {
    fun encode(state: TeamsCommandState): String = runCatching {
        val root = JSONObject()
        val teamsArr = JSONArray()
        state.teams.forEach { t ->
            teamsArr.put(JSONObject().apply {
                put("teamId", t.teamId); put("guid", t.guid); put("previousGuid", t.previousGuid)
                put("name", t.name); put("bio", t.bio); put("emblem", t.teamEmblemId)
                put("status", t.status); put("closed", t.isTeamClosed); put("joinOpen", t.acceptingJoinRequests)
                put("mgr", t.teamManagerUid); put("coaches", JSONArray(t.coachUids.toList()))
                put("athletes", JSONArray(t.athleteUids.toList()))
                put("jl", t.teamTreasuryJL); put("apex", t.teamTreasuryApexTkn)
                put("hash", t.picodeHash); put("salt", t.picodeSalt); put("preview", t.picodeVaultPreview)
                put("ver", t.picodeVersion); put("fails", t.failedGateAttempts); put("cool", t.gateCooldownUntilMs)
                put("tVer", t.isTeamVerified); put("tBadge", t.teamVerifiedBadgeStyle)
                put("tVerReason", t.teamVerifiedReason); put("tVerAt", t.teamVerifiedAtMs)
                put("tVerBy", t.teamVerifiedBy); put("pubPosts", t.allowPublicPosts)
                put("pubStories", t.allowPublicStories)
            })
        }
        root.put("teams", teamsArr)

        val pkgArr = JSONArray()
        state.packages.forEach { p ->
            pkgArr.put(JSONObject().apply {
                put("id", p.id); put("title", p.title); put("desc", p.description)
                put("cost", p.costJl); put("days", p.durationDays); put("enabled", p.enabled)
            })
        }
        root.put("packages", pkgArr)

        val reqArr = JSONArray()
        state.creationRequests.forEach { r ->
            reqArr.put(JSONObject().apply {
                put("id", r.id); put("uid", r.requesterUid); put("rName", r.requesterName)
                put("pName", r.proposedName); put("emblem", r.teamEmblemId); put("bio", r.bio)
                put("staff", r.optionalStaffNote); put("status", r.status)
                put("rej", r.rejectionReason); put("rev", r.revisionNotes); put("by", r.reviewedBy)
                put("at", r.reviewedAtMs); put("cnt", r.resubmissionCount); put("cool", r.cooldownUntilMs)
            })
        }
        root.put("reqs", reqArr)

        val pcArr = JSONArray()
        state.picodeRequests.forEach { r ->
            pcArr.put(JSONObject().apply {
                put("id", r.id); put("teamId", r.teamId); put("uid", r.requesterUid)
                put("code", r.proposedPicode); put("reason", r.reason); put("status", r.status)
                put("adminReason", r.adminReason); put("cool", r.cooldownUntilMs)
            })
        }
        root.put("picodeReqs", pcArr)

        val auditArr = JSONArray()
        state.auditEvents.take(120).forEach { e ->
            auditArr.put(JSONObject().apply {
                put("id", e.id); put("cat", e.category); put("teamId", e.teamId)
                put("prevGuid", e.previousGuid); put("act", e.action); put("uid", e.actorUid)
                put("reason", e.adminReason); put("det", e.details); put("idem", e.idempotencyKey)
                put("ts", e.timestampMs)
            })
        }
        root.put("audits", auditArr)
        root.put("idems", JSONArray(state.processedIdempotencyKeys.take(200)))
        root.toString()
    }.getOrDefault("")

    fun decode(raw: String): TeamsCommandState {
        if (raw.isBlank()) return TeamsCommandState()
        return runCatching {
            val root = JSONObject(raw)
            val teams = mutableListOf<TeamRecord>()
            val tArr = root.optJSONArray("teams") ?: JSONArray()
            for (i in 0 until tArr.length()) {
                val o = tArr.getJSONObject(i)
                val coaches = mutableSetOf<String>()
                o.optJSONArray("coaches")?.let { a -> for (j in 0 until a.length()) coaches.add(a.getString(j)) }
                val athletes = mutableSetOf<String>()
                o.optJSONArray("athletes")?.let { a -> for (j in 0 until a.length()) athletes.add(a.getString(j)) }
                teams.add(TeamRecord(
                    teamId = o.optString("teamId"), guid = o.optString("guid"),
                    previousGuid = o.optString("previousGuid"), name = o.optString("name"),
                    bio = o.optString("bio"), teamEmblemId = o.optString("emblem", "flame"),
                    status = o.optString("status", "active"), isTeamClosed = o.optBoolean("closed", false),
                    acceptingJoinRequests = o.optBoolean("joinOpen", true), teamManagerUid = o.optString("mgr"),
                    coachUids = coaches, athleteUids = athletes,
                    teamTreasuryJL = o.optLong("jl", 10_000L), teamTreasuryApexTkn = o.optLong("apex", 0L),
                    picodeHash = o.optString("hash"), picodeSalt = o.optString("salt"),
                    picodeVaultPreview = o.optString("preview"), picodeVersion = o.optInt("ver", 1),
                    failedGateAttempts = o.optInt("fails", 0), gateCooldownUntilMs = o.optLong("cool", 0L),
                    isTeamVerified = o.optBoolean("tVer", false),
                    teamVerifiedBadgeStyle = o.optString("tBadge", TeamVerifiedBadgeStyle.SHIELD_ORANGE_GOLD.key),
                    teamVerifiedReason = o.optString("tVerReason", ""),
                    teamVerifiedAtMs = o.optLong("tVerAt", 0L),
                    teamVerifiedBy = o.optString("tVerBy", ""),
                    allowPublicPosts = o.optBoolean("pubPosts", true),
                    allowPublicStories = o.optBoolean("pubStories", true)
                ))
            }
            val pkgs = mutableListOf<TeamPackageItem>()
            val pArr = root.optJSONArray("packages")
            if (pArr != null && pArr.length() > 0) {
                for (i in 0 until pArr.length()) {
                    val o = pArr.getJSONObject(i)
                    pkgs.add(TeamPackageItem(
                        id = o.optString("id"), title = o.optString("title"),
                        description = o.optString("desc"), costJl = o.optLong("cost", 250L),
                        durationDays = o.optInt("days", 30), enabled = o.optBoolean("enabled", true)
                    ))
                }
            }
            val reqs = mutableListOf<TeamCreationRequest>()
            val rArr = root.optJSONArray("reqs") ?: JSONArray()
            for (i in 0 until rArr.length()) {
                val o = rArr.getJSONObject(i)
                reqs.add(TeamCreationRequest(
                    id = o.optString("id"), requesterUid = o.optString("uid"),
                    requesterName = o.optString("rName"), proposedName = o.optString("pName"),
                    teamEmblemId = o.optString("emblem", "flame"), bio = o.optString("bio"),
                    optionalStaffNote = o.optString("staff"), status = o.optString("status", "pending"),
                    rejectionReason = o.optString("rej"), revisionNotes = o.optString("rev"),
                    reviewedBy = o.optString("by"), reviewedAtMs = o.optLong("at", 0L),
                    resubmissionCount = o.optInt("cnt", 0), cooldownUntilMs = o.optLong("cool", 0L)
                ))
            }
            val pcReqs = mutableListOf<PicodeChangeRequest>()
            val pcArr = root.optJSONArray("picodeReqs") ?: JSONArray()
            for (i in 0 until pcArr.length()) {
                val o = pcArr.getJSONObject(i)
                pcReqs.add(PicodeChangeRequest(
                    id = o.optString("id"), teamId = o.optString("teamId"),
                    requesterUid = o.optString("uid"), proposedPicode = o.optString("code"),
                    reason = o.optString("reason"), status = o.optString("status", "pending"),
                    adminReason = o.optString("adminReason"), cooldownUntilMs = o.optLong("cool", 0L)
                ))
            }
            val audits = mutableListOf<TeamAuditEvent>()
            val aArr = root.optJSONArray("audits") ?: JSONArray()
            for (i in 0 until aArr.length()) {
                val o = aArr.getJSONObject(i)
                audits.add(TeamAuditEvent(
                    id = o.optString("id"), category = o.optString("cat"),
                    teamId = o.optString("teamId"), previousGuid = o.optString("prevGuid"),
                    action = o.optString("act"), actorUid = o.optString("uid"),
                    adminReason = o.optString("reason"), details = o.optString("det"),
                    idempotencyKey = o.optString("idem"), timestampMs = o.optLong("ts", 0L)
                ))
            }
            val idems = mutableSetOf<String>()
            root.optJSONArray("idems")?.let { a -> for (i in 0 until a.length()) idems.add(a.getString(i)) }
            TeamsCommandState(
                teams = teams,
                packages = if (pkgs.isNotEmpty()) pkgs else TeamsCommandEngine.defaultPackages(),
                creationRequests = reqs,
                picodeRequests = pcReqs,
                auditEvents = audits,
                processedIdempotencyKeys = idems
            )
        }.getOrDefault(TeamsCommandState())
    }
}
