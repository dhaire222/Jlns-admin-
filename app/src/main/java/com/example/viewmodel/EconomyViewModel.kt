package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.ChatGroup
import com.example.data.CloudEconomyErrorType
import com.example.data.CloudEconomyException
import com.example.data.CloudPurchaseErrorType
import com.example.data.CoachInboxItem
import com.example.data.CustomizationAccessPolicy
import com.example.data.CustomizationSection
import com.example.data.DhaivAiRepository
import com.example.data.DhaivAnalysisResult
import com.example.data.EconomyRepository
import com.example.data.FirebaseAiLogicDhaivRepository
import com.example.data.JlTaskId
import com.example.data.JlTransaction
import com.example.data.JlTransferLimitsState
import com.example.data.JlWallet
import com.example.data.JlnsPlusPlan
import com.example.data.JlsnRole
import com.example.data.LootDrawResult
import com.example.data.ModerationReport
import com.example.data.PlanTier
import com.example.data.PurchasePlanException
import com.example.data.ReelItem
import com.example.data.ReelUploadPolicy
import com.example.data.ScopedCustomizationItem
import com.example.data.SystemConfig
import com.example.data.TaskClaimStatus
import com.example.data.UserSubscription
import com.example.data.VerificationRequest
import com.example.data.resolveEffectiveSubscriptionState
import com.example.localization.AppLanguage
import com.example.localization.economyStringsFor
import com.example.localization.jlnsPlusStringsFor
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToLong
import kotlin.random.Random

class EconomyViewModel(
    private val repo: EconomyRepository,
    private val currentUserId: String,
    private val isJlnsAdmin: Boolean,
    private val isDemoSession: Boolean = false,
    private val dhaivRepo: DhaivAiRepository = FirebaseAiLogicDhaivRepository(),
    private val firebaseProjectId: String = ""
) : ViewModel() {

    private val _todayKey = MutableStateFlow(JlTaskId.algiersDateKey())
    val todayKey: StateFlow<String> = _todayKey.asStateFlow()

    private val _weekKey = MutableStateFlow(JlTaskId.algiersWeekKey())
    val weekKey: StateFlow<String> = _weekKey.asStateFlow()

    /** Lightweight 60-second clock tick for live subscription countdown without battery drain. */
    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _reelsLimit = MutableStateFlow(ReelUploadPolicy.PAGE_SIZE.toLong())
    private val _localLikedReelIds = MutableStateFlow<Set<String>>(emptySet())
    val likedReelIds: StateFlow<Set<String>> = _localLikedReelIds.asStateFlow()
    private val _locallyDeletedReelIds = MutableStateFlow<Set<String>>(emptySet())

    private val _localClaimedTasks = MutableStateFlow<Set<String>>(emptySet())
    private val _localOwnedItems = MutableStateFlow<Set<String>>(emptySet())
    val ownedCustomItems: StateFlow<Set<String>> = _localOwnedItems.asStateFlow()

    // In Debug Demo Mode, start with 1,200 JL so WEEKLY (250) & MONTHLY (850) are purchasable
    // while YEARLY (7,500) & PRO_JL (14,000) demonstrate the insufficient-balance + jump-to-Tasks flow.
    private val _localBonusBalance = MutableStateFlow(if (isDemoSession) 1200L else 0L)
    private val _localRareTokens = MutableStateFlow(2L)
    private val _localDrawTickets = MutableStateFlow(1L)
    private val _lastDrawResult = MutableStateFlow<LootDrawResult?>(null)
    val lastDrawResult: StateFlow<LootDrawResult?> = _lastDrawResult.asStateFlow()

    private val _localReceipts = MutableStateFlow<List<JlTransaction>>(emptyList())
    val localReceipts: StateFlow<List<JlTransaction>> = _localReceipts.asStateFlow()

    private val _localActiveTierOverride = MutableStateFlow<PlanTier?>(null)
    val localActiveTierOverride: StateFlow<PlanTier?> = _localActiveTierOverride.asStateFlow()

    private val _localExpiresAtMsOverride = MutableStateFlow<Long?>(null)
    val localExpiresAtMsOverride: StateFlow<Long?> = _localExpiresAtMsOverride.asStateFlow()

    private val _localJlnsPlusExpiryOverride = MutableStateFlow<Long?>(null)
    val localJlnsPlusExpiryOverride: StateFlow<Long?> = _localJlnsPlusExpiryOverride.asStateFlow()
    private val _localJlnsPlusFrozenOverride = MutableStateFlow<Boolean?>(null)
    val localJlnsPlusFrozenOverride: StateFlow<Boolean?> = _localJlnsPlusFrozenOverride.asStateFlow()
    private val _localJlnsPlusPricesOverride = MutableStateFlow<Triple<Long, Long, Long>?>(null)

    private val _syncedBalanceOverride = MutableStateFlow<Long?>(null)
    val syncedBalanceOverride: StateFlow<Long?> = _syncedBalanceOverride.asStateFlow()

    private val _isPurchasing = MutableStateFlow(false)
    val isPurchasing: StateFlow<Boolean> = _isPurchasing.asStateFlow()

    private val _claimingTaskKey = MutableStateFlow<String?>(null)
    val claimingTaskKey: StateFlow<String?> = _claimingTaskKey.asStateFlow()

    private val _isTransferring = MutableStateFlow(false)
    val isTransferring: StateFlow<Boolean> = _isTransferring.asStateFlow()

    private val _syncedLimitsOverride = MutableStateFlow<JlTransferLimitsState?>(null)
    private val _localDailyTransferUsed = MutableStateFlow(0L)
    private val _localWeeklyTransferUsed = MutableStateFlow(0L)

    private val _dhaivResult = MutableStateFlow<DhaivAnalysisResult?>(null)
    val dhaivResult: StateFlow<DhaivAnalysisResult?> = _dhaivResult.asStateFlow()

    private val _dhaivLoading = MutableStateFlow(false)
    val dhaivLoading: StateFlow<Boolean> = _dhaivLoading.asStateFlow()

    private val _dhaivError = MutableStateFlow<String?>(null)
    val dhaivError: StateFlow<String?> = _dhaivError.asStateFlow()

    private val _emergencyBannerDismissed = MutableStateFlow(false)
    val emergencyBannerDismissed: StateFlow<Boolean> = _emergencyBannerDismissed.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    val wallet: StateFlow<JlWallet?> = (if (isDemoSession) flowOf(null) else repo.observeWallet(currentUserId))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val subscription: StateFlow<UserSubscription?> = (if (isDemoSession) flowOf(null) else repo.observeSubscription(currentUserId))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val systemConfig: StateFlow<SystemConfig> = (if (isDemoSession) flowOf(SystemConfig()) else repo.observeSystemConfig())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SystemConfig())

    @OptIn(ExperimentalCoroutinesApi::class)
    val remoteClaimedTasks: StateFlow<Set<String>> = (
        if (isDemoSession) flowOf(emptySet())
        else _todayKey.flatMapLatest { key -> repo.observeMyTaskClaims(currentUserId, key) }
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val transferLimits: StateFlow<JlTransferLimitsState> = (
        if (isDemoSession) flowOf(JlTransferLimitsState(userId = currentUserId))
        else repo.observeTransferLimits(currentUserId)
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), JlTransferLimitsState(userId = currentUserId))

    @OptIn(ExperimentalCoroutinesApi::class)
    val todayAttendanceStatus: StateFlow<String?> = (
        if (isDemoSession) flowOf(null)
        else _todayKey.flatMapLatest { key -> repo.observeTodayAttendanceStatus(currentUserId, key) }
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val transactions: StateFlow<List<JlTransaction>> = (if (isDemoSession) flowOf(emptyList()) else repo.observeTransactions(currentUserId, isJlnsAdmin))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val reels: StateFlow<List<ReelItem>> = (
        if (isDemoSession) flowOf(emptyList())
        else _reelsLimit.flatMapLatest { limit -> repo.observeReels(limit) }
    ).combine(_locallyDeletedReelIds) { list, localDeleted ->
        if (localDeleted.isEmpty()) list else list.filterNot { localDeleted.contains(it.id) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val deletedReelIds: StateFlow<Set<String>> = (
        if (isDemoSession) flowOf(emptySet()) else repo.observeDeletedReelIds()
    ).combine(_locallyDeletedReelIds) { remoteDeleted, localDeleted ->
        remoteDeleted + localDeleted
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    private val _reelUploading = MutableStateFlow(false)
    val reelUploading: StateFlow<Boolean> = _reelUploading.asStateFlow()
    private val _reelUploadProgress = MutableStateFlow(0f)
    val reelUploadProgress: StateFlow<Float> = _reelUploadProgress.asStateFlow()
    private val _reelUploadError = MutableStateFlow<String?>(null)
    val reelUploadError: StateFlow<String?> = _reelUploadError.asStateFlow()

    val coachInbox: StateFlow<List<CoachInboxItem>> = (if (isDemoSession) flowOf(emptyList()) else repo.observeCoachInbox(currentUserId))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatGroups: StateFlow<List<ChatGroup>> = (if (isDemoSession) flowOf(emptyList()) else repo.observeChatGroups())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localRareTokens: StateFlow<Long> = _localRareTokens.asStateFlow()
    val localDrawTickets: StateFlow<Long> = _localDrawTickets.asStateFlow()
    val localBonusBalance: StateFlow<Long> = _localBonusBalance.asStateFlow()
    val localClaimedTasks: StateFlow<Set<String>> = _localClaimedTasks.asStateFlow()

    init {
        // Keep remote Firestore subscription as the single source of truth: whenever a fresh
        // document arrives from the server, drop transient local overrides so revokes/expiries
        // take effect immediately even if an older local cache existed.
        if (!isDemoSession) {
            viewModelScope.launch {
                wallet.collect { remoteWallet ->
                    if (remoteWallet != null) {
                        _syncedBalanceOverride.value = null
                    }
                }
            }
            viewModelScope.launch {
                subscription.collect { remoteSub ->
                    if (remoteSub != null) {
                        val remoteUpdatedMs = remoteSub.updatedAt?.toDate()?.time ?: 0L
                        val remotePlanExp = maxOf(
                            remoteSub.planExpiresAt?.toDate()?.time ?: 0L,
                            remoteSub.expiresAt?.toDate()?.time ?: 0L
                        )
                        val remoteJpExp = remoteSub.jlnsPlusExpiresAt?.toDate()?.time ?: 0L
                        if (remoteUpdatedMs > 0L || remotePlanExp > 0L || remoteJpExp > 0L || remoteSub.tier.equals("FREE", true)) {
                            _localActiveTierOverride.value = null
                            _localExpiresAtMsOverride.value = null
                            _localJlnsPlusExpiryOverride.value = null
                            _localJlnsPlusFrozenOverride.value = null
                        }
                        _nowMs.value = System.currentTimeMillis()
                    }
                }
            }
        }
        // Lightweight clock + exact expiry transition scheduler so plans downgrade the moment time runs out.
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                _nowMs.value = now
                val k = JlTaskId.algiersDateKey(now)
                val wk = JlTaskId.algiersWeekKey(now)
                if (k != _todayKey.value) {
                    _todayKey.value = k
                    _localClaimedTasks.value = emptySet()
                    _localDailyTransferUsed.value = 0L
                }
                if (wk != _weekKey.value) {
                    _weekKey.value = wk
                    _localWeeklyTransferUsed.value = 0L
                }
                val nextExpiry = resolveEffectiveSubscriptionState(
                    sub = subscription.value,
                    tierOverride = _localActiveTierOverride.value,
                    planExpiryOverrideMs = _localExpiresAtMsOverride.value,
                    jpExpiryOverrideMs = _localJlnsPlusExpiryOverride.value,
                    jpFrozenOverride = _localJlnsPlusFrozenOverride.value,
                    isDemoSession = isDemoSession,
                    nowMs = now
                ).nextExpiryTransitionMs
                val sleepMs = if (nextExpiry != null && nextExpiry > now) {
                    (nextExpiry - now + 250L).coerceIn(500L, 60_000L)
                } else {
                    60_000L
                }
                delay(sleepMs)
            }
        }
    }

    fun clearToast() { _toast.value = null }
    fun dismissEmergencyBanner() { _emergencyBannerDismissed.value = true }

    fun effectiveBalance(): Long = if (isDemoSession) {
        (wallet.value?.balance ?: 0L) + _localBonusBalance.value
    } else {
        _syncedBalanceOverride.value ?: (wallet.value?.balance ?: 0L)
    }

    fun effectiveSubscriptionState(
        localPrefJpExpiryMs: Long = 0L,
        localPrefJpFrozen: Boolean = false,
        nowMs: Long = _nowMs.value
    ) = resolveEffectiveSubscriptionState(
        sub = subscription.value,
        tierOverride = _localActiveTierOverride.value,
        planExpiryOverrideMs = _localExpiresAtMsOverride.value,
        jpExpiryOverrideMs = _localJlnsPlusExpiryOverride.value,
        jpFrozenOverride = _localJlnsPlusFrozenOverride.value,
        localPrefJpExpiryMs = localPrefJpExpiryMs,
        localPrefJpFrozen = localPrefJpFrozen,
        isDemoSession = isDemoSession,
        nowMs = nowMs
    )

    fun effectiveTier(): PlanTier = effectiveSubscriptionState().activeTier

    fun effectiveExpiresMs(): Long? = effectiveSubscriptionState().effectiveHeroExpiresAtMs

    fun effectiveJlnsPlusPrice(plan: JlnsPlusPlan): Long {
        val local = _localJlnsPlusPricesOverride.value
        val cfg = systemConfig.value
        return when (plan) {
            JlnsPlusPlan.DAYS_7 -> local?.first ?: cfg.jlnsPlusPrice7d.coerceAtLeast(1L)
            JlnsPlusPlan.DAYS_30 -> local?.second ?: cfg.jlnsPlusPrice30d.coerceAtLeast(1L)
            JlnsPlusPlan.DAYS_90 -> local?.third ?: cfg.jlnsPlusPrice90d.coerceAtLeast(1L)
        }
    }

    fun effectiveJlnsPlusExpiresMs(localPrefMs: Long = 0L): Long =
        effectiveSubscriptionState(localPrefJpExpiryMs = localPrefMs).jlnsPlusExpiresAtMs

    fun effectiveJlnsPlusFrozen(localPrefFrozen: Boolean = false): Boolean =
        effectiveSubscriptionState(localPrefJpFrozen = localPrefFrozen).jlnsPlusFrozen

    fun effectiveTaskReward(task: JlTaskId, role: JlsnRole, tier: PlanTier): Long {
        if (task == JlTaskId.WEEKLY_STREAK_7D && tier == PlanTier.PRO_JL) {
            return JlTaskId.PRO_JL_STREAK_BONUS
        }
        val mult = when {
            role == JlsnRole.MODERATOR -> JlTaskId.MODERATOR_MULTIPLIER
            tier == PlanTier.PRO_JL -> JlTaskId.PRO_JL_MULTIPLIER
            else -> 1.0
        }
        return (task.baseRewardJl * mult).roundToLong()
    }

    fun effectiveDiscountPct(tier: PlanTier, role: JlsnRole, currentTier: PlanTier): Long {
        if (tier.costJl == 0L) return 0L
        val modDiscount = if (role == JlsnRole.MODERATOR) systemConfig.value.moderatorDiscountPct.coerceIn(0L, 50L) else 0L
        val loyaltyDiscount = if (tier == currentTier && tier.loyaltyDiscountPct > 0) tier.loyaltyDiscountPct.toLong() else 0L
        return maxOf(modDiscount, loyaltyDiscount)
    }

    fun effectivePlanCost(tier: PlanTier, role: JlsnRole, currentTier: PlanTier): Long {
        if (tier.costJl == 0L) return 0L
        val bestDiscount = effectiveDiscountPct(tier, role, currentTier)
        return (tier.costJl * (100L - bestDiscount)) / 100L
    }

    fun usedDailyTransferJl(): Long {
        val dk = _todayKey.value
        if (isDemoSession) return _localDailyTransferUsed.value.coerceAtLeast(0L)
        return _syncedLimitsOverride.value?.usedTodayFor(dk) ?: transferLimits.value.usedTodayFor(dk)
    }

    fun usedWeeklyTransferJl(): Long {
        val wk = _weekKey.value
        if (isDemoSession) return _localWeeklyTransferUsed.value.coerceAtLeast(0L)
        return _syncedLimitsOverride.value?.usedThisWeekFor(wk) ?: transferLimits.value.usedThisWeekFor(wk)
    }

    fun remainingDailyTransferJl(): Long =
        (JlTaskId.DAILY_TRANSFER_CAP_JL - usedDailyTransferJl()).coerceIn(0L, JlTaskId.DAILY_TRANSFER_CAP_JL)

    fun remainingWeeklyTransferJl(): Long =
        (JlTaskId.WEEKLY_TRANSFER_CAP_JL - usedWeeklyTransferJl()).coerceIn(0L, JlTaskId.WEEKLY_TRANSFER_CAP_JL)

    fun resolveTaskStatus(
        task: JlTaskId,
        claimedKeys: Set<String>,
        hasPublishedToday: Boolean,
        hasInteractedToday: Boolean,
        streakDays: Long,
        nowMs: Long = _nowMs.value
    ): TaskClaimStatus {
        if (systemConfig.value.economyFrozen) return TaskClaimStatus.ECONOMY_FROZEN
        if (claimedKeys.contains(task.key)) return TaskClaimStatus.COMPLETED_TODAY
        return when (task) {
            JlTaskId.DAILY_LOGIN -> TaskClaimStatus.AVAILABLE
            JlTaskId.ATTENDANCE_DONE -> {
                if (JlTaskId.isAlgiersRestDay(nowMs)) {
                    TaskClaimStatus.REST_DAY
                } else {
                    val att = todayAttendanceStatus.value
                    if (isJlnsAdmin || isDemoSession || att == "PRESENT" || att == "LATE") {
                        TaskClaimStatus.AVAILABLE
                    } else {
                        TaskClaimStatus.PENDING_COACH
                    }
                }
            }
            JlTaskId.DAILY_INTERACTION -> {
                if (isJlnsAdmin || isDemoSession || hasInteractedToday) TaskClaimStatus.AVAILABLE
                else TaskClaimStatus.PENDING_INTERACTION
            }
            JlTaskId.UPLOAD_STORY_OR_REEL -> {
                if (isJlnsAdmin || isDemoSession || hasPublishedToday) TaskClaimStatus.AVAILABLE
                else TaskClaimStatus.PENDING_CONTENT
            }
            JlTaskId.WEEKLY_STREAK_7D -> {
                val effectiveStreak = maxOf(streakDays, wallet.value?.streakDays ?: 0L)
                if (isJlnsAdmin || isDemoSession || effectiveStreak >= 7L) TaskClaimStatus.AVAILABLE
                else TaskClaimStatus.PENDING_STREAK
            }
        }
    }

    private fun formatEconomyError(
        err: Throwable,
        language: AppLanguage,
        alreadyDoneMsg: String = "",
        frozenMsg: String = ""
    ): String {
        val es = economyStringsFor(language)
        val js = jlnsPlusStringsFor(language)
        if (err is CloudEconomyException) {
            return when (err.type) {
                CloudEconomyErrorType.NETWORK -> js.errNetwork
                CloudEconomyErrorType.FUNCTION_NOT_DEPLOYED -> js.errFunctionNotDeployed
                CloudEconomyErrorType.UNAUTHENTICATED,
                CloudEconomyErrorType.PERMISSION_DENIED -> js.errPermissionDenied
                CloudEconomyErrorType.FOLLOW_REQUIRED -> es.transferErrFollowRequired
                CloudEconomyErrorType.INVALID_RECIPIENT -> es.transferErrInvalidRecipient
                CloudEconomyErrorType.INVALID_AMOUNT -> es.transferErrInvalidAmount
                CloudEconomyErrorType.DAILY_CAP_EXCEEDED -> es.transferErrDailyCap
                CloudEconomyErrorType.WEEKLY_CAP_EXCEEDED -> es.transferErrWeeklyCap
                CloudEconomyErrorType.INSUFFICIENT_JL -> es.transferErrInsufficient
                CloudEconomyErrorType.ALREADY_CLAIMED -> alreadyDoneMsg.ifBlank { es.taskAlreadyDoneToast }
                CloudEconomyErrorType.REST_DAY_ALGIERS -> es.taskStatusRestDay
                CloudEconomyErrorType.PENDING_COACH -> es.taskStatusPendingCoach
                CloudEconomyErrorType.PENDING_CONTENT -> es.taskStatusPendingContent
                CloudEconomyErrorType.PENDING_INTERACTION -> es.taskStatusPendingInteraction
                CloudEconomyErrorType.STREAK_NOT_REACHED -> es.taskStatusPendingStreak
                CloudEconomyErrorType.FROZEN -> frozenMsg.ifBlank { es.economyFrozenBanner }
                CloudEconomyErrorType.DUPLICATE_TX -> js.errDuplicateTx
                CloudEconomyErrorType.UNKNOWN -> err.message.ifBlank { js.errNetwork }
            }
        }
        return err.localizedMessage ?: js.errNetwork
    }

    fun claimDailyTask(
        task: JlTaskId,
        role: JlsnRole,
        successMsg: String,
        alreadyDoneMsg: String,
        frozenMsg: String,
        hasPublishedToday: Boolean = false,
        hasInteractedToday: Boolean = false,
        streakDays: Long = 0L,
        language: AppLanguage = AppLanguage.AR
    ) {
        if (_claimingTaskKey.value != null) return
        val done = remoteClaimedTasks.value + _localClaimedTasks.value
        val status = resolveTaskStatus(task, done, hasPublishedToday, hasInteractedToday, streakDays)
        val es = economyStringsFor(language)
        when (status) {
            TaskClaimStatus.ECONOMY_FROZEN -> { _toast.value = frozenMsg; return }
            TaskClaimStatus.COMPLETED_TODAY -> { _toast.value = alreadyDoneMsg; return }
            TaskClaimStatus.REST_DAY -> { _toast.value = es.taskStatusRestDay; return }
            TaskClaimStatus.PENDING_COACH -> { _toast.value = es.taskStatusPendingCoach; return }
            TaskClaimStatus.PENDING_CONTENT -> { _toast.value = es.taskStatusPendingContent; return }
            TaskClaimStatus.PENDING_INTERACTION -> { _toast.value = es.taskStatusPendingInteraction; return }
            TaskClaimStatus.PENDING_STREAK -> { _toast.value = es.taskStatusPendingStreak; return }
            TaskClaimStatus.AVAILABLE -> Unit
        }
        val reward = effectiveTaskReward(task, role, effectiveTier())
        val dateKey = _todayKey.value
        if (isDemoSession) {
            recordLocalTaskClaim(task, dateKey, reward, successMsg)
            return
        }
        val idempotencyKey = JlTaskId.claimDocId(currentUserId, task, dateKey)
        viewModelScope.launch {
            _claimingTaskKey.value = task.key
            try {
                repo.callClaimDailyTaskFunction(
                    projectId = firebaseProjectId,
                    taskId = task.key,
                    hasInteractedToday = hasInteractedToday,
                    idempotencyKey = idempotencyKey
                ).onSuccess { res ->
                    _localClaimedTasks.update { it + task.key }
                    _syncedBalanceOverride.value = res.balance
                    repo.fetchWalletOnce(currentUserId)?.let { _syncedBalanceOverride.value = it.balance }
                    _localReceipts.update {
                        listOf(
                            JlTransaction(
                                id = UUID.randomUUID().toString(),
                                team = "JLSN",
                                userId = currentUserId,
                                actorUid = currentUserId,
                                type = "TASK_REWARD",
                                delta = res.awarded,
                                reason = "Task ${task.key} (${res.dateKey})",
                                referenceId = res.referenceId,
                                idempotencyKey = res.claimId,
                                createdAt = Timestamp.now()
                            )
                        ) + it
                    }
                    _toast.value = "$successMsg (+${res.awarded} JL)"
                }.onFailure { err ->
                    Log.w("EconomyViewModel", "claimDailyTask Cloud Function failed", err)
                    val isNotDeployed = err is CloudEconomyException && err.type == CloudEconomyErrorType.FUNCTION_NOT_DEPLOYED
                    if (isJlnsAdmin && isNotDeployed) {
                        // Admin-only atomic Firestore fallback (permitted strictly by firestore.rules)
                        repo.adminClaimDailyTaskTransaction(currentUserId, task, dateKey, reward)
                            .onSuccess { res ->
                                _localClaimedTasks.update { it + task.key }
                                _syncedBalanceOverride.value = res.balance
                                _localReceipts.update {
                                    listOf(
                                        JlTransaction(
                                            id = UUID.randomUUID().toString(),
                                            team = "JLSN",
                                            userId = currentUserId,
                                            actorUid = currentUserId,
                                            type = "TASK_REWARD",
                                            delta = res.awarded,
                                            reason = "Task ${task.key} (${res.dateKey})",
                                            referenceId = res.referenceId,
                                            idempotencyKey = res.claimId,
                                            createdAt = Timestamp.now()
                                        )
                                    ) + it
                                }
                                _toast.value = "$successMsg (+${res.awarded} JL)"
                            }
                            .onFailure { txErr ->
                                _toast.value = formatEconomyError(txErr, language, alreadyDoneMsg, frozenMsg)
                            }
                    } else {
                        _toast.value = formatEconomyError(err, language, alreadyDoneMsg, frozenMsg)
                    }
                }
            } finally {
                _claimingTaskKey.value = null
            }
        }
    }

    private fun recordLocalTaskClaim(task: JlTaskId, dateKey: String, reward: Long, successMsg: String) {
        _localClaimedTasks.update { it + task.key }
        if (isDemoSession) {
            _localBonusBalance.update { it + reward }
        }
        _localReceipts.update {
            listOf(
                JlTransaction(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    actorUid = currentUserId,
                    type = "TASK_REWARD",
                    delta = reward,
                    reason = "${task.key} ($dateKey)",
                    referenceId = UUID.randomUUID().toString().take(8).uppercase(),
                    idempotencyKey = JlTaskId.claimDocId(currentUserId, task, dateKey),
                    createdAt = Timestamp.now()
                )
            ) + it
        }
        _toast.value = "$successMsg (+$reward JL)"
    }

    /**
     * Follower-to-follower personal JL transfer / gift.
     * Strictly isolated from `teamTreasuryJL` and `teamTreasuryApexTkn`.
     * Enforces: follow link, non-self, 400 JL/day, 1600 JL/week (Africa/Algiers),
     * sufficient personal balance, idempotencyKey, and immutable sender/recipient receipts.
     */
    fun transferJlToFollower(
        senderName: String,
        recipientUid: String,
        recipientName: String,
        isFollowEligible: Boolean,
        amountJl: Long,
        giftNote: String,
        language: AppLanguage = AppLanguage.AR,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (_isTransferring.value) return
        val es = economyStringsFor(language)
        if (systemConfig.value.economyFrozen) {
            _toast.value = es.economyFrozenBanner
            onComplete(false)
            return
        }
        if (recipientUid.isBlank() || recipientUid == currentUserId) {
            _toast.value = es.transferErrInvalidRecipient
            onComplete(false)
            return
        }
        if (!isFollowEligible) {
            _toast.value = es.transferErrFollowRequired
            onComplete(false)
            return
        }
        if (amountJl <= 0L) {
            _toast.value = es.transferErrInvalidAmount
            onComplete(false)
            return
        }
        if (amountJl > remainingDailyTransferJl()) {
            _toast.value = es.transferErrDailyCap
            onComplete(false)
            return
        }
        if (amountJl > remainingWeeklyTransferJl()) {
            _toast.value = es.transferErrWeeklyCap
            onComplete(false)
            return
        }
        if (amountJl > effectiveBalance()) {
            _toast.value = es.transferErrInsufficient
            onComplete(false)
            return
        }

        val cleanNote = giftNote.trim().take(120)
        val idempotencyKey = "tr_${currentUserId}_${recipientUid}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

        if (isDemoSession) {
            val refId = UUID.randomUUID().toString().take(8).uppercase()
            val noteSuffix = if (cleanNote.isNotBlank()) " — \"$cleanNote\"" else ""
            _localBonusBalance.update { (it - amountJl).coerceAtLeast(0L) }
            _localDailyTransferUsed.update { it + amountJl }
            _localWeeklyTransferUsed.update { it + amountJl }
            _localReceipts.update {
                listOf(
                    JlTransaction(
                        id = UUID.randomUUID().toString(),
                        team = "JLSN",
                        userId = currentUserId,
                        actorUid = currentUserId,
                        counterpartyUid = recipientUid,
                        type = "GIFT_SENT",
                        delta = -amountJl,
                        reason = "تحويل/إهداء إلى $recipientName$noteSuffix [DEMO]",
                        note = cleanNote,
                        referenceId = refId,
                        idempotencyKey = "${idempotencyKey}_out",
                        createdAt = Timestamp.now()
                    )
                ) + it
            }
            _toast.value = "${es.transferSuccessToast} (#$refId)"
            onComplete(true)
            return
        }

        viewModelScope.launch {
            _isTransferring.value = true
            try {
                repo.callTransferJlToFollowerFunction(
                    projectId = firebaseProjectId,
                    recipientUid = recipientUid,
                    amountJl = amountJl,
                    giftNote = cleanNote,
                    recipientName = recipientName,
                    idempotencyKey = idempotencyKey
                ).onSuccess { res ->
                    _syncedBalanceOverride.value = res.remainingBalance
                    _syncedLimitsOverride.value = JlTransferLimitsState(
                        userId = currentUserId,
                        dayKey = res.dayKey,
                        dailyUsed = res.dailyUsed,
                        weekKey = res.weekKey,
                        weeklyUsed = res.weeklyUsed
                    )
                    repo.fetchWalletOnce(currentUserId)?.let { _syncedBalanceOverride.value = it.balance }
                    repo.fetchTransferLimitsOnce(currentUserId)?.let { _syncedLimitsOverride.value = it }
                    val noteSuffix = if (cleanNote.isNotBlank()) " — \"$cleanNote\"" else ""
                    _localReceipts.update {
                        listOf(
                            JlTransaction(
                                id = UUID.randomUUID().toString(),
                                team = "JLSN",
                                userId = currentUserId,
                                actorUid = currentUserId,
                                counterpartyUid = recipientUid,
                                type = "GIFT_SENT",
                                delta = -res.amountJl,
                                reason = "تحويل/إهداء إلى $recipientName$noteSuffix",
                                note = cleanNote,
                                referenceId = res.referenceId,
                                idempotencyKey = "${res.idempotencyKey}_out",
                                createdAt = Timestamp.now()
                            )
                        ) + it
                    }
                    _toast.value = "${es.transferSuccessToast} (#${res.referenceId})"
                    onComplete(true)
                }.onFailure { err ->
                    Log.w("EconomyViewModel", "transferJlToFollower Cloud Function failed", err)
                    val isNotDeployed = err is CloudEconomyException && err.type == CloudEconomyErrorType.FUNCTION_NOT_DEPLOYED
                    if (isJlnsAdmin && isNotDeployed) {
                        repo.adminTransferJlTransaction(
                            senderUid = currentUserId,
                            senderName = senderName,
                            recipientUid = recipientUid,
                            recipientName = recipientName,
                            amountJl = amountJl,
                            giftNote = cleanNote,
                            idempotencyKey = idempotencyKey
                        ).onSuccess { res ->
                            _syncedBalanceOverride.value = res.remainingBalance
                            _syncedLimitsOverride.value = JlTransferLimitsState(
                                userId = currentUserId,
                                dayKey = res.dayKey,
                                dailyUsed = res.dailyUsed,
                                weekKey = res.weekKey,
                                weeklyUsed = res.weeklyUsed
                            )
                            val noteSuffix = if (cleanNote.isNotBlank()) " — \"$cleanNote\"" else ""
                            _localReceipts.update {
                                listOf(
                                    JlTransaction(
                                        id = UUID.randomUUID().toString(),
                                        team = "JLSN",
                                        userId = currentUserId,
                                        actorUid = currentUserId,
                                        counterpartyUid = recipientUid,
                                        type = "GIFT_SENT",
                                        delta = -res.amountJl,
                                        reason = "تحويل/إهداء إلى $recipientName$noteSuffix",
                                        note = cleanNote,
                                        referenceId = res.referenceId,
                                        idempotencyKey = "${res.idempotencyKey}_out",
                                        createdAt = Timestamp.now()
                                    )
                                ) + it
                            }
                            _toast.value = "${es.transferSuccessToast} (#${res.referenceId})"
                            onComplete(true)
                        }.onFailure { txErr ->
                            _toast.value = formatEconomyError(txErr, language, frozenMsg = es.economyFrozenBanner)
                            onComplete(false)
                        }
                    } else {
                        _toast.value = formatEconomyError(err, language, frozenMsg = es.economyFrozenBanner)
                        onComplete(false)
                    }
                }
            } finally {
                _isTransferring.value = false
            }
        }
    }

    private fun formatPurchaseError(
        err: Throwable,
        language: AppLanguage,
        insufficientMsg: String,
        frozenMsg: String
    ): String {
        val s = jlnsPlusStringsFor(language)
        if (err is PurchasePlanException) {
            return when (err.type) {
                CloudPurchaseErrorType.NETWORK -> s.errNetwork
                CloudPurchaseErrorType.FUNCTION_NOT_DEPLOYED -> s.errFunctionNotDeployed
                CloudPurchaseErrorType.EMAIL_NOT_VERIFIED -> s.errEmailNotVerified
                CloudPurchaseErrorType.UNAUTHENTICATED,
                CloudPurchaseErrorType.PERMISSION_DENIED -> s.errPermissionDenied
                CloudPurchaseErrorType.INSUFFICIENT_JL -> insufficientMsg
                CloudPurchaseErrorType.FROZEN -> frozenMsg
                CloudPurchaseErrorType.PRICE_MISMATCH -> s.errPriceMismatch
                CloudPurchaseErrorType.DUPLICATE_TX -> s.errDuplicateTx
                CloudPurchaseErrorType.FAILED_PRECONDITION -> s.errFailedPrecondition
                CloudPurchaseErrorType.UNKNOWN -> err.message.ifBlank { s.errNetwork }
            }
        }
        val raw = err.message.orEmpty()
        return when {
            raw.contains("INSUFFICIENT_JL", ignoreCase = true) -> insufficientMsg
            raw.contains("FROZEN", ignoreCase = true) -> frozenMsg
            raw.contains("DUPLICATE_TX", ignoreCase = true) -> s.errDuplicateTx
            raw.contains("PRICE_MISMATCH", ignoreCase = true) -> s.errPriceMismatch
            raw.contains("FAILED_PRECONDITION", ignoreCase = true) -> s.errFailedPrecondition
            raw.contains("PERMISSION_DENIED", ignoreCase = true) -> s.errPermissionDenied
            else -> err.localizedMessage ?: s.errNetwork
        }
    }

    /**
     * Manual JL Plan Purchase (ZERO real money).
     * Non-admin production purchases execute strictly through the `purchasePlanWithJl` Cloud Function
     * (`us-central1`) with `idempotencyKey` and `planId`. Never performs fake client-side deduction.
     */
    fun purchasePlanWithJl(
        tier: PlanTier,
        actorName: String,
        role: JlsnRole,
        successMsg: String,
        frozenMsg: String,
        insufficientMsg: String,
        language: AppLanguage = AppLanguage.AR,
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit
    ) {
        if (_isPurchasing.value) return
        if (systemConfig.value.economyFrozen) {
            _toast.value = frozenMsg
            return
        }
        if (tier == PlanTier.FREE || tier.durationDays <= 0) return

        val curTier = effectiveTier()
        val finalCost = effectivePlanCost(tier, role, curTier)
        val available = effectiveBalance()
        if (available < finalCost) {
            _toast.value = insufficientMsg
            return
        }
        val idempotencyKey = "pl_${currentUserId}_${tier.key}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

        if (isDemoSession) {
            val now = System.currentTimeMillis()
            val curExp = effectiveSubscriptionState().planExpiresAtMs
            val baseStart = maxOf(now, curExp)
            val newExpiry = baseStart + tier.durationDays * 86_400_000L
            val refId = UUID.randomUUID().toString().take(8).uppercase()

            _localBonusBalance.update { (it - finalCost).coerceAtLeast(0L) }
            _localActiveTierOverride.value = tier
            _localExpiresAtMsOverride.value = newExpiry
            _nowMs.value = now
            _localReceipts.update {
                listOf(
                    JlTransaction(
                        id = UUID.randomUUID().toString(),
                        team = "JLSN",
                        userId = currentUserId,
                        actorUid = currentUserId,
                        type = "PLAN_PURCHASE",
                        delta = -finalCost,
                        reason = "Plan ${tier.key} (${tier.durationDays}d) via JL [DEMO]",
                        referenceId = refId,
                        idempotencyKey = idempotencyKey,
                        createdAt = Timestamp.now()
                    )
                ) + it
            }
            onAuditLog("PLAN_PURCHASE_JL", tier.key, "Demo purchase ${tier.key} (${tier.durationDays}d) for $finalCost JL (ref #$refId)")
            _toast.value = "$successMsg (#$refId)"
            return
        }

        viewModelScope.launch {
            _isPurchasing.value = true
            try {
                val cfResult = repo.callPurchasePlanWithJlFunction(
                    projectId = firebaseProjectId,
                    planId = tier.key,
                    idempotencyKey = idempotencyKey,
                    expectedFinalCostJl = finalCost
                )
                cfResult.onSuccess { res ->
                    val now = System.currentTimeMillis()
                    _nowMs.value = now
                    _syncedBalanceOverride.value = res.remainingJl
                    _localActiveTierOverride.value = PlanTier.fromKey(res.tier)
                    _localExpiresAtMsOverride.value = res.expiresAtMs
                    // Pull authoritative wallet & subscription documents immediately after server commit
                    repo.fetchWalletOnce(currentUserId)?.let { freshWallet ->
                        _syncedBalanceOverride.value = freshWallet.balance
                    }
                    repo.fetchSubscriptionOnce(currentUserId)?.let { freshSub ->
                        _localActiveTierOverride.value = PlanTier.fromKey(freshSub.tier)
                        val exp = maxOf(
                            freshSub.planExpiresAt?.toDate()?.time ?: 0L,
                            freshSub.expiresAt?.toDate()?.time ?: 0L
                        )
                        if (exp > 0L) _localExpiresAtMsOverride.value = exp
                    }
                    _localReceipts.update {
                        listOf(
                            JlTransaction(
                                id = UUID.randomUUID().toString(),
                                team = "JLSN",
                                userId = currentUserId,
                                actorUid = currentUserId,
                                type = "PLAN_PURCHASE",
                                delta = -res.chargedJl,
                                reason = "Plan ${res.tier} (${tier.durationDays}d) via JL",
                                referenceId = res.referenceId,
                                idempotencyKey = res.idempotencyKey,
                                createdAt = Timestamp.now()
                            )
                        ) + it
                    }
                    _toast.value = "$successMsg (#${res.referenceId})"
                }.onFailure { err ->
                    Log.w("EconomyViewModel", "purchasePlanWithJl Cloud Function failed", err)
                    val isNotDeployed = err is PurchasePlanException && err.type == CloudPurchaseErrorType.FUNCTION_NOT_DEPLOYED
                    if (isJlnsAdmin && isNotDeployed) {
                        // Admin-only Firestore atomic fallback (permitted strictly by firestore.rules).
                        repo.purchasePlanWithJlTransaction(
                            uid = currentUserId,
                            actorName = actorName,
                            actorRole = role.key,
                            tier = tier,
                            expectedFinalCostJl = finalCost,
                            currentTier = curTier,
                            moderatorDiscountPct = systemConfig.value.moderatorDiscountPct
                        ).onSuccess { receipt ->
                            _nowMs.value = System.currentTimeMillis()
                            repo.fetchWalletOnce(currentUserId)?.let { _syncedBalanceOverride.value = it.balance }
                            _localReceipts.update { listOf(receipt) + it }
                            _toast.value = "$successMsg (#${receipt.referenceId})"
                        }.onFailure { txErr ->
                            _toast.value = formatPurchaseError(txErr, language, insufficientMsg, frozenMsg)
                        }
                    } else {
                        // Non-admin accounts strictly NEVER fall back to client writes or fake deduction.
                        _toast.value = formatPurchaseError(err, language, insufficientMsg, frozenMsg)
                    }
                }
            } finally {
                _isPurchasing.value = false
            }
        }
    }

    fun purchaseCustomItem(itemId: String, cost: Long, successMsg: String, insufficientMsg: String) {
        if (!systemConfig.value.rareTokenEnabled) return
        if (_localOwnedItems.value.contains(itemId)) return
        if (_localRareTokens.value < cost) {
            _toast.value = insufficientMsg
            return
        }
        _localRareTokens.update { it - cost }
        _localOwnedItems.update { it + itemId }
        _toast.value = successMsg
    }

    fun purchaseScopedCustomItem(
        item: ScopedCustomizationItem,
        allowedSections: List<CustomizationSection>,
        successMsg: String,
        insufficientMsg: String,
        roleBlockedMsg: String,
        frozenMsg: String
    ) {
        if (!CustomizationAccessPolicy.canAccessItem(item, allowedSections)) {
            _toast.value = roleBlockedMsg
            return
        }
        if (systemConfig.value.economyFrozen || !systemConfig.value.rareTokenEnabled) {
            _toast.value = frozenMsg
            return
        }
        val remoteOwned = wallet.value?.ownedCustomItems.orEmpty().toSet()
        if (remoteOwned.contains(item.id) || _localOwnedItems.value.contains(item.id)) return

        if (isDemoSession) {
            if (_localRareTokens.value < item.costApexTkn) {
                _toast.value = insufficientMsg
                return
            }
            _localRareTokens.update { it - item.costApexTkn }
            _localOwnedItems.update { it + item.id }
            _toast.value = successMsg
            return
        }

        viewModelScope.launch {
            repo.purchaseCustomItemWithApexTkn(
                uid = currentUserId,
                itemId = item.id,
                sectionKey = item.section.key,
                costApexTkn = item.costApexTkn,
                itemTitle = item.titleEn,
                isVerifiedAdmin = isJlnsAdmin
            ).onSuccess {
                _localOwnedItems.update { it + item.id }
                _toast.value = successMsg
            }.onFailure { err ->
                val msg = when {
                    err.message?.contains("INSUFFICIENT_APEX_TKN") == true -> insufficientMsg
                    err.message?.contains("ROLE_SECTION_FORBIDDEN") == true -> roleBlockedMsg
                    err.message?.contains("ECONOMY_FROZEN") == true || err.message?.contains("WALLET_FROZEN") == true -> frozenMsg
                    err.message?.contains("ALREADY_OWNED") == true -> successMsg
                    else -> err.localizedMessage ?: insufficientMsg
                }
                _toast.value = msg
            }
        }
    }

    fun spinLootDraw(disabledMsg: String, noTicketMsg: String) {
        val cfg = systemConfig.value
        if (!cfg.lootEnabled) {
            _toast.value = disabledMsg
            return
        }
        if (_localDrawTickets.value <= 0L) {
            _toast.value = noTicketMsg
            return
        }
        _localDrawTickets.update { it - 1L }
        val total = (cfg.lootJlBonusWeight + cfg.lootFrameWeight + cfg.lootProTrialWeight).coerceAtLeast(1L)
        val roll = Random.nextLong(total)
        val result = when {
            roll < cfg.lootJlBonusWeight -> {
                _localBonusBalance.update { it + 25L }
                LootDrawResult(UUID.randomUUID().toString(), "JL_BONUS", "+25 JL Bonus", 25L)
            }
            roll < cfg.lootJlBonusWeight + cfg.lootFrameWeight -> {
                LootDrawResult(UUID.randomUUID().toString(), "TEMP_FRAME", "Gold Track Frame (3d)")
            }
            else -> {
                LootDrawResult(UUID.randomUUID().toString(), "PRO_TRIAL", "PRO-JL Trial (24h)")
            }
        }
        _lastDrawResult.value = result
        _toast.value = result.label
    }

    fun adminAdjustJl(targetUid: String, delta: Long, reason: String, okMsg: String) {
        if (!isJlnsAdmin || reason.trim().length < 3) return
        if (isDemoSession) {
            _localBonusBalance.update { (it + delta).coerceAtLeast(0L) }
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            val base = if (targetUid == currentUserId) wallet.value?.balance ?: 0L else 0L
            repo.adminAdjustBalance(currentUserId, targetUid, delta, reason, base)
                .onSuccess { _toast.value = okMsg }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun adminGrantPlan(targetUid: String, tier: PlanTier, days: Int, okMsg: String) {
        if (!isJlnsAdmin) return
        if (isDemoSession) {
            _localActiveTierOverride.value = tier
            _localExpiresAtMsOverride.value = if (tier == PlanTier.FREE) null else System.currentTimeMillis() + days * 86_400_000L
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.adminGrantPlan(targetUid, tier, days)
                .onSuccess { _toast.value = okMsg }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun adminSaveSystemConfig(config: SystemConfig, okMsg: String) {
        if (!isJlnsAdmin) return
        if (isDemoSession) {
            _emergencyBannerDismissed.value = false
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.updateSystemConfig(config)
                .onSuccess {
                    _emergencyBannerDismissed.value = false
                    _toast.value = okMsg
                }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun adminSuspendMember(targetUid: String, status: AccountStatus, durationHours: Long?, reason: String, okMsg: String) {
        if (!isJlnsAdmin || isDemoSession) {
            if (isDemoSession) _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.adminSuspendUser(targetUid, status, durationHours, reason)
                .onSuccess { _toast.value = okMsg }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun adminAdjustApexTokens(
        targetUid: String,
        action: String,
        amount: Long,
        reason: String,
        okMsg: String,
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin || reason.trim().length < 3) return
        if (isDemoSession) {
            val next = when (action) {
                "GRANT" -> (_localRareTokens.value + amount.coerceAtLeast(0L)).coerceAtMost(100_000L)
                "DEDUCT" -> (_localRareTokens.value - amount.coerceAtLeast(0L)).coerceAtLeast(0L)
                "SET" -> amount.coerceIn(0L, 100_000L)
                "REVOKE_ALL" -> 0L
                else -> _localRareTokens.value
            }
            _localRareTokens.value = next
            onAuditLog("APEX_TKN_$action", targetUid, "Demo Apex $action amt=$amount -> $next | $reason")
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.adminAdjustApexTokensTransaction(currentUserId, targetUid, action, amount, reason)
                .onSuccess { next ->
                    onAuditLog("APEX_TKN_$action", targetUid, "Apex $action amt=$amount -> $next | $reason")
                    _toast.value = okMsg
                }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun adminSetApexFreeze(
        targetUid: String,
        frozen: Boolean,
        reason: String,
        okMsg: String,
        onLocalApplied: (Boolean) -> Unit = {},
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin || reason.trim().length < 3) return
        if (isDemoSession) {
            onLocalApplied(frozen)
            onAuditLog(if (frozen) "APEX_TKN_FREEZE" else "APEX_TKN_UNFREEZE", targetUid, reason)
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.adminSetApexFreezeTransaction(currentUserId, targetUid, frozen, reason)
                .onSuccess {
                    onLocalApplied(frozen)
                    onAuditLog(if (frozen) "APEX_TKN_FREEZE" else "APEX_TKN_UNFREEZE", targetUid, reason)
                    _toast.value = okMsg
                }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun adminSetApexDuration(
        targetUid: String,
        durationDays: Int,
        reason: String,
        okMsg: String,
        onLocalApplied: (Long) -> Unit = {},
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin || reason.trim().length < 3 || durationDays !in EconomyRepository.ALLOWED_APEX_DURATION_DAYS) return
        val expiresMs = System.currentTimeMillis() + durationDays * 86_400_000L
        if (isDemoSession) {
            onLocalApplied(expiresMs)
            onAuditLog("APEX_PACK_DURATION", targetUid, "${durationDays}d | $reason")
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.adminSetApexDurationTransaction(currentUserId, targetUid, durationDays, reason)
                .onSuccess { serverExpiry ->
                    onLocalApplied(serverExpiry)
                    onAuditLog("APEX_PACK_DURATION", targetUid, "${durationDays}d | $reason")
                    _toast.value = okMsg
                }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun publishReel(authorName: String, role: JlsnRole, caption: String, discipline: String, preset: String, duration: Int, okMsg: String) {
        if (isDemoSession) {
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.publishReel(currentUserId, authorName, role.key, caption, discipline, preset, duration)
                .onSuccess { _toast.value = okMsg }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun clearReelUploadError() {
        _reelUploadError.value = null
    }

    fun uploadAndPublishReel(
        authorName: String,
        role: JlsnRole,
        caption: String,
        discipline: String,
        selected: com.example.ui.components.SelectedReelVideo,
        isExtendedAllowed: Boolean,
        okMsg: String,
        onDone: () -> Unit = {}
    ) {
        if (isDemoSession) {
            _toast.value = okMsg
            onDone()
            return
        }
        _reelUploading.value = true
        _reelUploadProgress.value = 0f
        _reelUploadError.value = null
        viewModelScope.launch {
            repo.uploadAndPublishReel(
                authorUid = currentUserId,
                authorName = authorName,
                authorRole = role.key,
                caption = caption,
                discipline = discipline,
                videoUri = selected.uri,
                mimeType = selected.mimeType,
                sizeBytes = selected.sizeBytes,
                durationSec = selected.durationSec,
                bitrateKbps = selected.bitrateKbps,
                thumbnailJpeg = selected.thumbnailJpeg,
                isExtendedAllowed = isExtendedAllowed,
                onProgress = { _reelUploadProgress.value = it }
            ).onSuccess {
                _reelUploading.value = false
                _reelUploadProgress.value = 0f
                _toast.value = okMsg
                onDone()
            }.onFailure { err ->
                _reelUploading.value = false
                _reelUploadError.value = err.localizedMessage ?: "Upload failed"
            }
        }
    }

    fun deleteReel(reel: ReelItem, okMsg: String, deniedMsg: String) {
        if (isDemoSession) {
            _locallyDeletedReelIds.update { it + reel.id }
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.deleteReel(reel, currentUserId)
                .onSuccess {
                    _locallyDeletedReelIds.update { it + reel.id }
                    _toast.value = okMsg
                }
                .onFailure { err ->
                    _toast.value = if (err.message == "FORBIDDEN_DELETE_REEL") deniedMsg
                    else (err.localizedMessage ?: deniedMsg)
                }
        }
    }

    fun incrementReelShareCount(reelId: String) {
        if (!isDemoSession) {
            viewModelScope.launch { repo.incrementReelShareCount(reelId) }
        }
    }

    fun toggleReelLike(reelId: String) {
        val already = _localLikedReelIds.value.contains(reelId)
        _localLikedReelIds.update { if (already) it - reelId else it + reelId }
        if (!isDemoSession) {
            viewModelScope.launch { repo.toggleReelLike(reelId, !already) }
        }
    }

    fun tagReelQuality(reelId: String, tag: String, okMsg: String) {
        if (isDemoSession) {
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.tagReelQuality(reelId, tag).onSuccess { _toast.value = okMsg }
        }
    }

    fun loadMoreReels() {
        _reelsLimit.update { it + ReelUploadPolicy.PAGE_SIZE }
    }

    fun sendCoachInbox(targetUid: String, fromName: String, title: String, body: String, okMsg: String) {
        if (isDemoSession) {
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.sendCoachInboxMessage(targetUid, currentUserId, fromName, title, body)
                .onSuccess { _toast.value = okMsg }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun createChatGroup(creatorName: String, name: String, desc: String, okMsg: String) {
        if (isDemoSession) {
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.createChatGroup(currentUserId, creatorName, name, desc)
                .onSuccess { _toast.value = okMsg }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun setDisplayModePausedRemote(paused: Boolean) {
        if (!isDemoSession) {
            viewModelScope.launch { repo.updateDisplayModePaused(currentUserId, paused) }
        }
    }

    // --- dhaiv AI Assistant (strictly jlns-admin, advisory only, ZERO auto-execution) ---
    fun runDhaivTriage(
        reports: List<ModerationReport>,
        lang: AppLanguage,
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin) return
        executeDhaiv(
            actionType = "DHAIV_TRIAGE",
            targetLabel = "${reports.count { it.status == "OPEN" }} open reports",
            onAuditLog = onAuditLog
        ) {
            dhaivRepo.triageReports(reports, lang)
        }
    }

    fun runDhaivVerifyCheck(
        reqs: List<VerificationRequest>,
        lang: AppLanguage,
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin) return
        executeDhaiv(
            actionType = "DHAIV_VERIFY_CHECK",
            targetLabel = "${reqs.count { it.status == "PENDING" || it.status == "REVIEW" }} pending reqs",
            onAuditLog = onAuditLog
        ) {
            dhaivRepo.inspectVerifications(reqs, lang)
        }
    }

    fun runDhaivDailyBrief(
        membersCount: Int,
        openReports: Int,
        pendingVerify: Int,
        lang: AppLanguage,
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin) return
        executeDhaiv(
            actionType = "DHAIV_DAILY_BRIEF",
            targetLabel = "Daily brief ($membersCount members)",
            onAuditLog = onAuditLog
        ) {
            dhaivRepo.dailyAdminBrief(
                membersCount = membersCount,
                openReports = openReports,
                pendingVerifications = pendingVerify,
                economyFrozen = systemConfig.value.economyFrozen,
                language = lang
            )
        }
    }

    private fun executeDhaiv(
        actionType: String,
        targetLabel: String,
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit,
        block: suspend () -> DhaivAnalysisResult
    ) {
        _dhaivLoading.value = true
        _dhaivError.value = null
        viewModelScope.launch {
            try {
                val res = block()
                _dhaivResult.value = res
                val conciseSummary = "${res.modelUsed} | ${res.recommendedSuspension} | ${res.summary.replace(Regex("[\\r\\n]+"), " ")}"
                    .take(260)
                onAuditLog(actionType, targetLabel, conciseSummary)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e("EconomyViewModel", "dhaiv call failed ($actionType)", t)
                _dhaivError.value = t.localizedMessage?.take(200) ?: t.javaClass.simpleName
                onAuditLog("${actionType}_ERROR", targetLabel, (t.javaClass.simpleName).take(120))
            } finally {
                _dhaivLoading.value = false
            }
        }
    }

    // --- JLNS ++ Manual JL Purchase & Exclusive jlns-admin Management ---
    fun purchaseJlnsPlusPlan(
        plan: JlnsPlusPlan,
        actorName: String,
        role: JlsnRole,
        localPrefExpiryMs: Long,
        localPrefFrozen: Boolean,
        successMsg: String,
        insufficientMsg: String,
        frozenMsg: String,
        language: AppLanguage = AppLanguage.AR,
        onLocalApplied: (expiresMs: Long, frozen: Boolean) -> Unit = { _, _ -> },
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (_isPurchasing.value) return
        if (systemConfig.value.economyFrozen || effectiveJlnsPlusFrozen(localPrefFrozen)) {
            _toast.value = frozenMsg
            return
        }
        val price = effectiveJlnsPlusPrice(plan)
        if (effectiveBalance() < price) {
            _toast.value = insufficientMsg
            return
        }
        val idempotencyKey = "jp_${currentUserId}_${plan.id}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

        if (isDemoSession) {
            val now = System.currentTimeMillis()
            val baseStart = maxOf(now, effectiveJlnsPlusExpiresMs(localPrefExpiryMs))
            val newExpiry = baseStart + plan.days * 86_400_000L
            val refId = UUID.randomUUID().toString().take(8).uppercase()
            _localBonusBalance.update { (it - price).coerceAtLeast(0L) }
            _localJlnsPlusExpiryOverride.value = newExpiry
            _localJlnsPlusFrozenOverride.value = false
            _nowMs.value = now
            onLocalApplied(newExpiry, false)
            _localReceipts.update {
                listOf(
                    JlTransaction(
                        id = UUID.randomUUID().toString(),
                        team = "JLSN",
                        userId = currentUserId,
                        actorUid = currentUserId,
                        type = "JLNS_PLUS_PURCHASE",
                        delta = -price,
                        reason = "JLNS ++ (${plan.days}d) via JL [DEMO]",
                        referenceId = refId,
                        idempotencyKey = idempotencyKey,
                        createdAt = Timestamp.now()
                    )
                ) + it
            }
            onAuditLog("JLNS_PLUS_PURCHASE", plan.id, "Demo JLNS ++ ${plan.days}d for $price JL (#$refId)")
            _toast.value = "$successMsg (#$refId)"
            return
        }

        viewModelScope.launch {
            _isPurchasing.value = true
            try {
                val cfResult = repo.callPurchasePlanWithJlFunction(
                    projectId = firebaseProjectId,
                    planId = plan.id,
                    idempotencyKey = idempotencyKey,
                    expectedFinalCostJl = price
                )
                cfResult.onSuccess { res ->
                    val now = System.currentTimeMillis()
                    _nowMs.value = now
                    _syncedBalanceOverride.value = res.remainingJl
                    _localJlnsPlusExpiryOverride.value = res.expiresAtMs
                    _localJlnsPlusFrozenOverride.value = false
                    repo.fetchWalletOnce(currentUserId)?.let { freshWallet ->
                        _syncedBalanceOverride.value = freshWallet.balance
                    }
                    repo.fetchSubscriptionOnce(currentUserId)?.let { freshSub ->
                        val jpExp = freshSub.jlnsPlusExpiresAt?.toDate()?.time ?: 0L
                        if (jpExp > 0L) _localJlnsPlusExpiryOverride.value = jpExp
                        _localJlnsPlusFrozenOverride.value = freshSub.jlnsPlusFrozen
                    }
                    onLocalApplied(res.expiresAtMs, false)
                    _localReceipts.update {
                        listOf(
                            JlTransaction(
                                id = UUID.randomUUID().toString(),
                                team = "JLSN",
                                userId = currentUserId,
                                actorUid = currentUserId,
                                type = "JLNS_PLUS_PURCHASE",
                                delta = -res.chargedJl,
                                reason = "JLNS ++ (${plan.days}d) via JL",
                                referenceId = res.referenceId,
                                idempotencyKey = res.idempotencyKey,
                                createdAt = Timestamp.now()
                            )
                        ) + it
                    }
                    _toast.value = "$successMsg (#${res.referenceId})"
                }.onFailure { err ->
                    Log.w("EconomyViewModel", "purchaseJlnsPlusPlan Cloud Function failed", err)
                    val isNotDeployed = err is PurchasePlanException && err.type == CloudPurchaseErrorType.FUNCTION_NOT_DEPLOYED
                    if (isJlnsAdmin && isNotDeployed) {
                        repo.purchaseJlnsPlusWithJlTransaction(
                            uid = currentUserId,
                            actorName = actorName,
                            actorRole = role.key,
                            plan = plan,
                            idempotencyKey = idempotencyKey,
                            expectedPriceJl = price
                        ).onSuccess { (receipt, newExpiryMs) ->
                            _nowMs.value = System.currentTimeMillis()
                            repo.fetchWalletOnce(currentUserId)?.let { _syncedBalanceOverride.value = it.balance }
                            _localJlnsPlusExpiryOverride.value = newExpiryMs
                            _localJlnsPlusFrozenOverride.value = false
                            _localReceipts.update { listOf(receipt) + it }
                            onLocalApplied(newExpiryMs, false)
                            _toast.value = "$successMsg (#${receipt.referenceId})"
                        }.onFailure { txErr ->
                            _toast.value = formatPurchaseError(txErr, language, insufficientMsg, frozenMsg)
                        }
                    } else {
                        _toast.value = formatPurchaseError(err, language, insufficientMsg, frozenMsg)
                    }
                }
            } finally {
                _isPurchasing.value = false
            }
        }
    }

    fun adminManageJlnsPlus(
        adminName: String,
        targetUid: String,
        action: String,
        durationDays: Long,
        reason: String,
        okMsg: String,
        onLocalApplied: (expiresMs: Long, frozen: Boolean) -> Unit = { _, _ -> },
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin || reason.trim().length < 3 || targetUid.isBlank()) return
        val idempotencyKey = "adm_jp_${targetUid}_${action}_${System.currentTimeMillis() / 10_000L}"
        if (isDemoSession) {
            val now = System.currentTimeMillis()
            val curExp = _localJlnsPlusExpiryOverride.value ?: 0L
            val curFrz = _localJlnsPlusFrozenOverride.value ?: false
            val (nextExp, nextFrz) = when (action) {
                "GRANT_EXTEND" -> (maxOf(now, curExp) + durationDays.coerceIn(1L, 3650L) * 86_400_000L) to false
                "FREEZE" -> curExp to true
                "UNFREEZE" -> curExp to false
                "REVOKE" -> now to false
                else -> curExp to curFrz
            }
            if (targetUid == currentUserId) {
                _localJlnsPlusExpiryOverride.value = nextExp
                _localJlnsPlusFrozenOverride.value = nextFrz
                _nowMs.value = now
                if (action == "REVOKE") {
                    _localActiveTierOverride.value = PlanTier.FREE
                    _localExpiresAtMsOverride.value = now
                }
                onLocalApplied(nextExp, nextFrz)
            }
            onAuditLog("JLNS_PLUS_$action", targetUid, "Demo $action (${durationDays}d, idem=$idempotencyKey) | $reason")
            _toast.value = okMsg
            return
        }
        viewModelScope.launch {
            repo.adminManageJlnsPlusTransaction(
                adminUid = currentUserId,
                adminName = adminName,
                targetUid = targetUid,
                action = action,
                durationDays = durationDays,
                reason = reason,
                idempotencyKey = idempotencyKey
            ).onSuccess { (nextExp, nextFrz) ->
                if (targetUid == currentUserId) {
                    _localJlnsPlusExpiryOverride.value = nextExp
                    _localJlnsPlusFrozenOverride.value = nextFrz
                    _nowMs.value = System.currentTimeMillis()
                    if (action == "REVOKE") {
                        _localActiveTierOverride.value = PlanTier.FREE
                        _localExpiresAtMsOverride.value = nextExp
                    }
                    onLocalApplied(nextExp, nextFrz)
                }
                _toast.value = okMsg
            }.onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun adminSaveJlnsPlusPrices(
        price7d: Long,
        price30d: Long,
        price90d: Long,
        okMsg: String,
        onAuditLog: (actionType: String, targetLabel: String, details: String) -> Unit = { _, _, _ -> }
    ) {
        if (!isJlnsAdmin) return
        val p7 = price7d.coerceAtLeast(1L)
        val p30 = price30d.coerceAtLeast(1L)
        val p90 = price90d.coerceAtLeast(1L)
        if (isDemoSession) {
            _localJlnsPlusPricesOverride.value = Triple(p7, p30, p90)
            onAuditLog("JLNS_PLUS_PRICES_UPDATED", "system_config/jlsn", "7d=$p7, 30d=$p30, 90d=$p90")
            _toast.value = okMsg
            return
        }
        val updated = systemConfig.value.copy(
            jlnsPlusPrice7d = p7,
            jlnsPlusPrice30d = p30,
            jlnsPlusPrice90d = p90
        )
        viewModelScope.launch {
            repo.updateSystemConfig(updated)
                .onSuccess {
                    _localJlnsPlusPricesOverride.value = Triple(p7, p30, p90)
                    onAuditLog("JLNS_PLUS_PRICES_UPDATED", "system_config/jlsn", "7d=$p7, 30d=$p30, 90d=$p90")
                    _toast.value = okMsg
                }
                .onFailure { _toast.value = it.localizedMessage }
        }
    }

    fun showToast(msg: String) { _toast.value = msg }
}
