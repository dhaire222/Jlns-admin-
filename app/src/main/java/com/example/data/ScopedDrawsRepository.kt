package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Atomic Firestore Transaction repository for the 4 independent, section-isolated draws.
 *
 * SECURITY MIRROR (Server-Side Enforcement):
 * - All mutations run inside Firestore Transactions with `idempotency_keys/{key}` and `audit_logs`.
 * - Zero user-to-user ticket gifting, transfer, selling, or sharing APIs exist.
 * - Client-side direct writes to `ticketBalance`, `balance`, or `rareTokens` are NOT exposed;
 *   production deployments MUST enforce matching checks in Cloud Functions (`functions/src/index.ts`)
 *   and Firestore security rules (left untouched per project constraint).
 * - Exclusive manual ticket gifting is restricted to `jlns-admin`
 *   (daiaareziouk86@gmail.com | UID: O1MrBd5ctxecoX97JUuzkwgQjrX2 | email_verified == true)
 *   with mandatory `adminReason` (>= 3 chars).
 */
class ScopedDrawsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun observeScopedWallet(uid: String): Flow<ScopedTicketSnapshot> = callbackFlow {
        if (uid.isBlank() || auth.currentUser == null) {
            trySend(ScopedTicketSnapshot())
            close()
            return@callbackFlow
        }
        val reg = db.collection("jl_wallets").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) return@addSnapshotListener
                trySend(snap?.let(::mapScopedSnapshot) ?: ScopedTicketSnapshot())
            }
        awaitClose { reg.remove() }
    }

    /**
     * Executes a single spin for one of the 4 independent draws atomically inside a Firestore Transaction
     * with an `idempotencyKey` and `audit_logs` receipt.
     */
    suspend fun executeDrawTransaction(
        uid: String,
        actorName: String,
        actorRole: JlsnRole,
        isTeamManagerFlag: Boolean,
        requestedSection: DrawTicketSection,
        pool: DrawPoolKind,
        useTicketIfAvailable: Boolean,
        isTeamClosed: Boolean,
        idempotencyKey: String = "draw_${uid}_${pool.key}_${UUID.randomUUID().toString().take(12)}"
    ): Result<ScopedDrawOutcome> = runCatching {
        val user = auth.currentUser ?: throw SecurityException("UNAUTHENTICATED")
        if (user.uid != uid) throw SecurityException("UID_MISMATCH")
        // jlns-admin is excluded from player draws/challenges/rooms.
        if (uid == SuperAdminPolicy.SUPER_ADMIN_UID) {
            return@runCatching ScopedDrawOutcome(
                pool = pool,
                section = requestedSection,
                outcomeKind = DrawOutcomeKind.NO_PRIZE,
                error = ScopedDrawError.ADMIN_EXCLUDED
            )
        }
        if (isTeamClosed && requestedSection == DrawTicketSection.TEAM_DRAW) {
            return@runCatching ScopedDrawOutcome(
                pool = pool,
                section = requestedSection,
                outcomeKind = DrawOutcomeKind.NO_PRIZE,
                error = ScopedDrawError.TEAM_CLOSED
            )
        }

        // Strict Zero Cross-Leakage: enforce user's allowed sections before touching Firestore.
        val primary = ScopedDrawPolicy.primarySectionForRole(actorRole, isTeamManagerFlag)
        val allowed = when (actorRole) {
            JlsnRole.MEMBER -> setOf(DrawTicketSection.MEMBER_DRAW, DrawTicketSection.EVENT_DRAW)
            JlsnRole.MODERATOR -> setOf(DrawTicketSection.MODERATOR_DRAW, DrawTicketSection.EVENT_DRAW)
            JlsnRole.ATHLETE, JlsnRole.COACH -> setOf(
                DrawTicketSection.ATHLETE_COACH_DRAW,
                DrawTicketSection.TEAM_DRAW,
                DrawTicketSection.EVENT_DRAW
            )
            JlsnRole.TEAM_MANAGER -> setOf(DrawTicketSection.TEAM_DRAW, DrawTicketSection.EVENT_DRAW)
            else -> setOf(primary)
        }
        if (!allowed.contains(requestedSection)) {
            return@runCatching ScopedDrawOutcome(
                pool = pool,
                section = requestedSection,
                outcomeKind = DrawOutcomeKind.NO_PRIZE,
                error = ScopedDrawError.CROSS_SECTION_FORBIDDEN
            )
        }

        val idemRef = db.collection("idempotency_keys").document(idempotencyKey)
        val walletRef = db.collection("jl_wallets").document(uid)
        val sysRef = db.collection("system_config").document("jlsn")
        val auditRef = db.collection("audit_logs").document()
        val txRef = db.collection("jl_transactions").document()
        val todayKey = ScopedDrawPolicy.algiersDateKey()

        db.runTransaction { tx ->
            val idemSnap = tx.get(idemRef)
            if (idemSnap.exists()) {
                return@runTransaction ScopedDrawOutcome(
                    pool = pool,
                    section = requestedSection,
                    outcomeKind = DrawOutcomeKind.NO_PRIZE,
                    error = ScopedDrawError.DUPLICATE_REQUEST
                )
            }
            val sysSnap = tx.get(sysRef)
            val economyFrozen = sysSnap.getBoolean("economyFrozen") == true
            val enabledField = when (pool) {
                DrawPoolKind.JOUR -> "jourDrawEnabled"
                DrawPoolKind.FRIDAY -> "fridayDrawEnabled"
                DrawPoolKind.WIN_LOSS -> "winLossDrawEnabled"
                DrawPoolKind.RARE_TOKEN -> "rareTokenEnabled"
            }
            val isPoolEnabled = sysSnap.getBoolean(enabledField) ?: true
            if (economyFrozen || !isPoolEnabled) {
                return@runTransaction ScopedDrawOutcome(
                    pool = pool,
                    section = requestedSection,
                    outcomeKind = DrawOutcomeKind.NO_PRIZE,
                    error = ScopedDrawError.DISABLED_BY_ADMIN
                )
            }

            val walletSnap = tx.get(walletRef)
            val snap = mapScopedSnapshot(walletSnap)
            val poolFieldKey = "${requestedSection.key}_${pool.key}"
            val availablePoolTickets = snap.ticketsFor(requestedSection, pool)

            val outcome: ScopedDrawOutcome = when (pool) {
                DrawPoolKind.JOUR -> {
                    if (!ScopedDrawPolicy.isJourOpenAlgiers()) {
                        return@runTransaction ScopedDrawOutcome(
                            pool = pool,
                            section = requestedSection,
                            outcomeKind = DrawOutcomeKind.REST_DAY_WAIT,
                            error = ScopedDrawError.REST_DAY_JOUR
                        )
                    }
                    val canUseFree = snap.lastJourFreeDate != todayKey
                    val useFree = canUseFree && !useTicketIfAvailable
                    if (!useFree) {
                        if (availablePoolTickets <= 0L) {
                            return@runTransaction ScopedDrawOutcome(
                                pool = pool,
                                section = requestedSection,
                                outcomeKind = DrawOutcomeKind.INSUFFICIENT_TICKETS,
                                error = if (canUseFree) ScopedDrawError.INSUFFICIENT_TICKETS else ScopedDrawError.ALREADY_USED_FREE_TODAY
                            )
                        }
                    }
                    ScopedDrawPolicy.computeJourRoll(requestedSection, usedFreeSpin = useFree)
                }

                DrawPoolKind.FRIDAY -> {
                    if (!ScopedDrawPolicy.isFridayOpenAlgiers()) {
                        return@runTransaction ScopedDrawOutcome(
                            pool = pool,
                            section = requestedSection,
                            outcomeKind = DrawOutcomeKind.WRONG_DAY,
                            error = ScopedDrawError.NOT_FRIDAY
                        )
                    }
                    if (snap.lastFridayFreeDate == todayKey) {
                        return@runTransaction ScopedDrawOutcome(
                            pool = pool,
                            section = requestedSection,
                            outcomeKind = DrawOutcomeKind.NO_PRIZE,
                            error = ScopedDrawError.ALREADY_USED_FREE_TODAY
                        )
                    }
                    ScopedDrawPolicy.computeFridayRoll(requestedSection)
                }

                DrawPoolKind.WIN_LOSS -> {
                    if (availablePoolTickets <= 0L) {
                        return@runTransaction ScopedDrawOutcome(
                            pool = pool,
                            section = requestedSection,
                            outcomeKind = DrawOutcomeKind.INSUFFICIENT_TICKETS,
                            error = ScopedDrawError.INSUFFICIENT_TICKETS
                        )
                    }
                    if (snap.balanceJl < ScopedDrawPolicy.WIN_LOSS_MIN_BALANCE_JL) {
                        return@runTransaction ScopedDrawOutcome(
                            pool = pool,
                            section = requestedSection,
                            outcomeKind = DrawOutcomeKind.NO_PRIZE,
                            error = ScopedDrawError.INSUFFICIENT_JL_BALANCE
                        )
                    }
                    ScopedDrawPolicy.computeWinLossRoll(requestedSection, snap.balanceJl)
                }

                DrawPoolKind.RARE_TOKEN -> {
                    if (availablePoolTickets <= 0L) {
                        return@runTransaction ScopedDrawOutcome(
                            pool = pool,
                            section = requestedSection,
                            outcomeKind = DrawOutcomeKind.INSUFFICIENT_TICKETS,
                            error = ScopedDrawError.INSUFFICIENT_TICKETS
                        )
                    }
                    ScopedDrawPolicy.computeRareTokenRoll(requestedSection)
                }
            }

            // Atomic wallet updates (strictly non-negative, rareTokens strictly 0..5 per roll)
            val nextBalance = (snap.balanceJl + outcome.jlDelta).coerceAtLeast(0L)
            val safeRareAdd = outcome.rareTokenDelta.coerceIn(ScopedDrawPolicy.RARE_TOKEN_MIN, ScopedDrawPolicy.RARE_TOKEN_MAX)
            val nextRare = (snap.rareTokens + safeRareAdd).coerceAtLeast(0L)
            val nextPoolTicket = (availablePoolTickets + outcome.ticketDelta).coerceAtLeast(0L)
            val currentSectionTotal = snap.sectionTickets[requestedSection.key] ?: 0L
            val nextSectionTotal = (currentSectionTotal + outcome.ticketDelta).coerceAtLeast(0L)

            val walletUpdates = mutableMapOf<String, Any>(
                "team" to "JLSN",
                "userId" to uid,
                "balance" to nextBalance,
                "rareTokens" to nextRare,
                "poolTickets.$poolFieldKey" to nextPoolTicket,
                "scopedTickets.${requestedSection.key}" to nextSectionTotal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (pool == DrawPoolKind.JOUR && outcome.usedFreeSpin) {
                walletUpdates["lastJourFreeDate"] = todayKey
            }
            if (pool == DrawPoolKind.FRIDAY) {
                walletUpdates["lastFridayFreeDate"] = todayKey
            }

            tx.set(walletRef, walletUpdates, SetOptions.merge())

            tx.set(
                idemRef,
                mapOf(
                    "actorUid" to uid,
                    "action" to "DRAW_${pool.key.uppercase()}",
                    "section" to requestedSection.key,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "actorUid" to uid,
                    "type" to "DRAW_${pool.key.uppercase()}",
                    "delta" to outcome.jlDelta,
                    "reason" to "[${requestedSection.key}/${pool.key}] ${outcome.detail} (rare=+$safeRareAdd, tkt=${outcome.ticketDelta})",
                    "idempotencyKey" to idempotencyKey,
                    "referenceId" to txRef.id.take(8).uppercase(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to uid,
                    "actorName" to actorName.take(60),
                    "actorRole" to actorRole.key,
                    "actionType" to "DRAW_ROLL_${pool.key.uppercase()}",
                    "targetLabel" to requestedSection.key,
                    "details" to "jl=${outcome.jlDelta} rare=+$safeRareAdd ticket=${outcome.ticketDelta} free=${outcome.usedFreeSpin} idem=$idempotencyKey",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            outcome
        }.await()
    }

    /**
     * EXCLUSIVE `jlns-admin` manual ticket grant into an approved isolated section.
     * - Mandatory `adminReason` (>= 3 chars).
     * - Enforces `daiaareziouk86@gmail.com` | UID `O1MrBd5ctxecoX97JUuzkwgQjrX2` | `email_verified == true`.
     * - Atomic Transaction + `idempotencyKey` + `audit_logs`.
     */
    suspend fun adminGrantScopedTickets(
        targetUid: String,
        section: DrawTicketSection,
        pool: DrawPoolKind,
        amount: Long,
        adminReason: String,
        idempotencyKey: String = "admtkt_${targetUid}_${section.key}_${UUID.randomUUID().toString().take(10)}"
    ): Result<Long> = runCatching {
        val user = auth.currentUser ?: throw SecurityException("UNAUTHENTICATED")
        if (!ScopedDrawPolicy.isVerifiedJlnsAdmin(user.uid, user.email, user.isEmailVerified)) {
            throw SecurityException("ADMIN_ONLY_TICKET_GRANT")
        }
        val cleanReason = adminReason.trim().take(240)
        require(cleanReason.length >= 3) { "REASON_REQUIRED" }
        require(targetUid.isNotBlank() && targetUid != SuperAdminPolicy.SUPER_ADMIN_UID) { "INVALID_TARGET" }
        require(amount in 1L..50L) { "INVALID_AMOUNT" }

        val idemRef = db.collection("idempotency_keys").document(idempotencyKey)
        val walletRef = db.collection("jl_wallets").document(targetUid)
        val auditRef = db.collection("audit_logs").document()
        val txRef = db.collection("jl_transactions").document()
        val poolFieldKey = "${section.key}_${pool.key}"

        db.runTransaction { tx ->
            if (tx.get(idemRef).exists()) throw IllegalStateException("DUPLICATE_TX")
            val snap = mapScopedSnapshot(tx.get(walletRef))
            val nextPool = (snap.ticketsFor(section, pool) + amount).coerceAtMost(999L)
            val nextSection = ((snap.sectionTickets[section.key] ?: 0L) + amount).coerceAtMost(999L)

            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "poolTickets.$poolFieldKey" to nextPool,
                    "scopedTickets.${section.key}" to nextSection,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            tx.set(
                idemRef,
                mapOf(
                    "actorUid" to user.uid,
                    "action" to "ADMIN_GRANT_TICKET",
                    "targetUid" to targetUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                txRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to targetUid,
                    "actorUid" to user.uid,
                    "type" to "ADMIN_TICKET_GRANT",
                    "delta" to amount,
                    "reason" to "[${section.key}/${pool.key}] +$amount ticket — $cleanReason",
                    "idempotencyKey" to idempotencyKey,
                    "referenceId" to txRef.id.take(8).uppercase(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to user.uid,
                    "actorName" to "jlns-admin",
                    "actorRole" to "ADMIN",
                    "actionType" to "ADMIN_TICKET_GRANT",
                    "targetLabel" to "$targetUid:${section.key}",
                    "details" to "pool=${pool.key} +$amount | reason=$cleanReason | idem=$idempotencyKey",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            nextPool
        }.await()
    }

    /**
     * EXCLUSIVE `jlns-admin` independent switch toggle for each draw with mandatory audit_logs entry.
     */
    suspend fun adminToggleDraw(
        pool: DrawPoolKind,
        enabled: Boolean,
        adminReason: String = "Admin draw switch toggle"
    ): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw SecurityException("UNAUTHENTICATED")
        if (!ScopedDrawPolicy.isVerifiedJlnsAdmin(user.uid, user.email, user.isEmailVerified)) {
            throw SecurityException("ADMIN_ONLY_DRAW_TOGGLE")
        }
        val field = when (pool) {
            DrawPoolKind.JOUR -> "jourDrawEnabled"
            DrawPoolKind.FRIDAY -> "fridayDrawEnabled"
            DrawPoolKind.WIN_LOSS -> "winLossDrawEnabled"
            DrawPoolKind.RARE_TOKEN -> "rareTokenEnabled"
        }
        val sysRef = db.collection("system_config").document("jlsn")
        val auditRef = db.collection("audit_logs").document()
        db.runTransaction { tx ->
            tx.set(sysRef, mapOf(field to enabled, "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to user.uid,
                    "actorName" to "jlns-admin",
                    "actorRole" to "ADMIN",
                    "actionType" to "DRAW_TOGGLE_${pool.key.uppercase()}",
                    "targetLabel" to field,
                    "details" to "enabled=$enabled | ${adminReason.trim().take(180)}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    /**
     * Idempotently claims weekly Live Games leaderboard ticket reward strictly inside the player's own section.
     * - Rank #1: +2 `jour` tickets (non-transferable).
     * - Rank #2: +1 `win_loss` ticket (non-transferable).
     */
    suspend fun claimWeeklyGameTicketReward(
        uid: String,
        actorName: String,
        actorRole: JlsnRole,
        isTeamManagerFlag: Boolean,
        rank: Int,
        weekKey: String = ScopedDrawPolicy.algiersWeekKey()
    ): Result<Long> = runCatching {
        val user = auth.currentUser ?: throw SecurityException("UNAUTHENTICATED")
        if (user.uid != uid || uid == SuperAdminPolicy.SUPER_ADMIN_UID) {
            throw SecurityException("INVALID_CLAIMANT")
        }
        val (pool, tickets) = when (rank) {
            1 -> DrawPoolKind.JOUR to ScopedDrawPolicy.RANK1_JOUR_TICKETS
            2 -> DrawPoolKind.WIN_LOSS to ScopedDrawPolicy.RANK2_WINLOSS_TICKETS
            else -> return@runCatching 0L
        }
        val section = ScopedDrawPolicy.primarySectionForRole(actorRole, isTeamManagerFlag)
        val idemKey = "wgame_${uid}_${weekKey}_r$rank"
        val idemRef = db.collection("idempotency_keys").document(idemKey)
        val walletRef = db.collection("jl_wallets").document(uid)
        val auditRef = db.collection("audit_logs").document()
        val poolFieldKey = "${section.key}_${pool.key}"

        db.runTransaction { tx ->
            if (tx.get(idemRef).exists()) throw IllegalStateException("ALREADY_CLAIMED_WEEK")
            val snap = mapScopedSnapshot(tx.get(walletRef))
            val nextPool = (snap.ticketsFor(section, pool) + tickets).coerceAtMost(999L)
            val nextSection = ((snap.sectionTickets[section.key] ?: 0L) + tickets).coerceAtMost(999L)
            tx.set(
                walletRef,
                mapOf(
                    "team" to "JLSN",
                    "userId" to uid,
                    "poolTickets.$poolFieldKey" to nextPool,
                    "scopedTickets.${section.key}" to nextSection,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            tx.set(
                idemRef,
                mapOf(
                    "actorUid" to uid,
                    "action" to "WEEKLY_GAME_PRIZE",
                    "rank" to rank,
                    "section" to section.key,
                    "weekKey" to weekKey,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                auditRef,
                mapOf(
                    "team" to "JLSN",
                    "actorUid" to uid,
                    "actorName" to actorName.take(60),
                    "actorRole" to actorRole.key,
                    "actionType" to "WEEKLY_GAME_TICKET_REWARD",
                    "targetLabel" to "$weekKey:#$rank:${section.key}",
                    "details" to "pool=${pool.key} +$tickets (non-transferable) | idem=$idemKey",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tickets
        }.await()
    }

    private fun mapScopedSnapshot(doc: DocumentSnapshot): ScopedTicketSnapshot {
        if (!doc.exists()) return ScopedTicketSnapshot()
        val sectionMap = (doc.get("scopedTickets") as? Map<*, *>)
            ?.entries
            ?.associate { (k, v) -> k.toString() to ((v as? Number)?.toLong() ?: 0L).coerceAtLeast(0L) }
            .orEmpty()
        val poolMap = (doc.get("poolTickets") as? Map<*, *>)
            ?.entries
            ?.associate { (k, v) -> k.toString() to ((v as? Number)?.toLong() ?: 0L).coerceAtLeast(0L) }
            .orEmpty()
        return ScopedTicketSnapshot(
            sectionTickets = sectionMap,
            poolTickets = poolMap,
            lastJourFreeDate = doc.getString("lastJourFreeDate").orEmpty(),
            lastFridayFreeDate = doc.getString("lastFridayFreeDate").orEmpty(),
            rareTokens = (doc.get("rareTokens") as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
            balanceJl = (doc.get("balance") as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        )
    }
}
