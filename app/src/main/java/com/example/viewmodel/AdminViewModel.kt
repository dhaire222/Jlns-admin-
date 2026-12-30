package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.AdminDemoData
import com.example.data.AdminPreviewState
import com.example.data.AdminRepository
import com.example.data.AthleteProfile
import com.example.data.AuditLogEntry
import com.example.data.CoachAnnouncement
import com.example.data.JlsnRole
import com.example.data.JoinRequest
import com.example.data.ModerationReport
import com.example.data.ProfileVerificationStatus
import com.example.data.VerificationRequest
import com.example.data.VipAdminAction
import com.example.data.VipGrantType
import com.example.data.VipStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val adminRepo: AdminRepository,
    private val currentUserId: String,
    private val isRootCoachEmail: Boolean
) : ViewModel() {

    private val _isVerifiedCoachDoc = MutableStateFlow(false)
    private val _demoMode = MutableStateFlow(false)
    private val _announcementIds = MutableStateFlow<List<String>>(emptyList())
    private val _locallyReadIds = MutableStateFlow<Set<String>>(emptySet())
    private val _adminToast = MutableStateFlow<String?>(null)
    val adminToast: StateFlow<String?> = _adminToast.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _demoState = MutableStateFlow<AdminPreviewState?>(null)
    val demoState: StateFlow<AdminPreviewState?> = _demoState.asStateFlow()

    val rolesMap: StateFlow<Map<String, JlsnRole>> = adminRepo.observeRoles()
        .safeCatch(emptyMap(), "roles")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val currentUserRole: StateFlow<JlsnRole> = combine(
        rolesMap,
        _isVerifiedCoachDoc
    ) { roles, isCoachDoc ->
        when {
            // SECURITY: Exclusive Super Admin (email + UID + email_verified == true)
            isRootCoachEmail -> JlsnRole.ADMIN
            roles[currentUserId] != null && roles[currentUserId] != JlsnRole.ADMIN ->
                roles[currentUserId] ?: JlsnRole.MEMBER
            isCoachDoc -> JlsnRole.COACH
            else -> JlsnRole.MEMBER
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        if (isRootCoachEmail) JlsnRole.ADMIN else JlsnRole.MEMBER
    )

    val verificationRequests: StateFlow<List<VerificationRequest>> = currentUserRole
        .flatMapLatest { role ->
            if (role == JlsnRole.ADMIN && isRootCoachEmail) {
                adminRepo.observeVerificationRequests().safeCatch(emptyList(), "verification_requests")
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reports: StateFlow<List<ModerationReport>> = currentUserRole
        .flatMapLatest { role ->
            if (role == JlsnRole.ADMIN || role == JlsnRole.MODERATOR) {
                adminRepo.observeReports().safeCatch(emptyList(), "reports")
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntry>> = currentUserRole
        .flatMapLatest { role ->
            if (role == JlsnRole.ADMIN || role == JlsnRole.MODERATOR) {
                adminRepo.observeAuditLogs().safeCatch(emptyList(), "audit_logs")
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val readAnnouncementIds: StateFlow<Set<String>> = combine(
        _announcementIds.flatMapLatest { ids ->
            adminRepo.observeReadAnnouncementIds(currentUserId, ids)
                .safeCatch(emptySet(), "announcement_reads")
        },
        _locallyReadIds
    ) { remote, local -> remote + local }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    fun syncCoachState(isVerifiedCoach: Boolean) {
        _isVerifiedCoachDoc.value = isVerifiedCoach
    }

    fun syncAnnouncements(ids: List<String>) {
        if (_announcementIds.value != ids) {
            _announcementIds.value = ids
        }
    }

    fun syncDemoMode(enabled: Boolean, currentUser: AthleteProfile) {
        if (!com.example.BuildConfig.DEBUG) {
            _demoMode.value = false
            _demoState.value = null
            return
        }
        _demoMode.value = enabled
        if (enabled && _demoState.value == null) {
            _demoState.value = AdminDemoData.createInitialState(currentUser)
        }
    }

    fun ensureDemoState(currentUser: AthleteProfile) {
        if (!com.example.BuildConfig.DEBUG) return
        if (_demoState.value == null) {
            _demoState.value = AdminDemoData.createInitialState(currentUser)
        }
    }

    fun clearToast() {
        _adminToast.value = null
    }

    fun postToast(msg: String) {
        _adminToast.value = msg
    }

    private fun isDemoActive(): Boolean = com.example.BuildConfig.DEBUG &&
        (_demoMode.value || _demoState.value != null && currentUserRole.value == JlsnRole.MEMBER)

    private fun appendDemoLog(
        actor: AthleteProfile,
        actionType: String,
        targetLabel: String,
        details: String
    ) {
        _demoState.update { state ->
            if (state == null) return@update null
            val entry = AuditLogEntry(
                id = "demo_log_${System.currentTimeMillis()}",
                actorUid = actor.userId,
                actorName = actor.displayName.ifBlank { "JLSN Admin" },
                actorRole = "ADMIN",
                actionType = actionType,
                targetLabel = targetLabel,
                details = details,
                createdAt = Timestamp.now()
            )
            state.copy(auditLogs = listOf(entry) + state.auditLogs)
        }
    }

    fun assignRole(
        actor: AthleteProfile,
        targetUid: String,
        targetName: String,
        newRole: JlsnRole,
        successMsg: String
    ) {
        if (_demoMode.value) {
            _demoState.update { state ->
                state?.copy(
                    roles = state.roles + (targetUid to newRole),
                    members = state.members.map {
                        if (it.userId == targetUid || it.id == targetUid) it.copy(role = newRole.key) else it
                    }
                )
            }
            appendDemoLog(actor, "ROLE_CHANGED", targetName, "Role → ${newRole.key}")
            _adminToast.value = successMsg
            return
        }
        if (newRole == JlsnRole.TEAM_MANAGER && !isRootCoachEmail) {
            _adminToast.value = "Exclusive jlns-admin privilege required"
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.assignRole(actor, currentUserRole.value, targetUid, targetName, newRole)
            _isBusy.value = false
            res.onSuccess { _adminToast.value = successMsg }
                .onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun updateUserRoleWithReason(
        actor: AthleteProfile,
        targetUid: String,
        targetName: String,
        newRole: JlsnRole,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        if (_demoMode.value) {
            _demoState.update { state ->
                state?.copy(
                    roles = state.roles + (targetUid to newRole),
                    members = state.members.map {
                        if (it.userId == targetUid || it.id == targetUid) it.copy(role = newRole.key) else it
                    }
                )
            }
            appendDemoLog(actor, "ROLE_CHANGED", targetName, "Role → ${newRole.key} | $reason")
            _adminToast.value = successMsg
            onDone()
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.adminUpdateUserRoleTransaction(actor, targetUid, targetName, newRole, reason)
            _isBusy.value = false
            res.onSuccess {
                _adminToast.value = successMsg
                onDone()
            }.onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun toggleBlueBadgeWithReason(
        actor: AthleteProfile,
        targetUid: String,
        targetName: String,
        enabled: Boolean,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        if (_demoMode.value) {
            _demoState.update { state ->
                state?.copy(
                    members = state.members.map {
                        if (it.userId == targetUid || it.id == targetUid) {
                            it.copy(blueBadge = enabled, isVerified = enabled, verifiedBadge = enabled)
                        } else it
                    }
                )
            }
            appendDemoLog(actor, "BLUE_BADGE_UPDATED", targetName, "blueBadge → $enabled | $reason")
            _adminToast.value = successMsg
            onDone()
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.adminToggleBlueBadgeTransaction(actor, targetUid, targetName, enabled, reason)
            _isBusy.value = false
            res.onSuccess {
                _adminToast.value = successMsg
                onDone()
            }.onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun updateFeatureOverridesWithReason(
        actor: AthleteProfile,
        targetUid: String,
        targetName: String,
        overrides: Map<String, Boolean>,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        if (_demoMode.value) {
            _demoState.update { state ->
                state?.copy(
                    members = state.members.map {
                        if (it.userId == targetUid || it.id == targetUid) {
                            it.copy(featureOverrides = overrides)
                        } else it
                    }
                )
            }
            appendDemoLog(actor, "FEATURE_OVERRIDES_UPDATED", targetName, "${overrides.keys} | $reason")
            _adminToast.value = successMsg
            onDone()
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.adminUpdateFeatureOverridesTransaction(actor, targetUid, targetName, overrides, reason)
            _isBusy.value = false
            res.onSuccess {
                _adminToast.value = successMsg
                onDone()
            }.onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun manageVipWithReason(
        actor: AthleteProfile,
        targetUid: String,
        targetName: String,
        action: VipAdminAction,
        durationDays: Int,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        if (_demoMode.value) {
            val nowMs = System.currentTimeMillis()
            val dayMs = 86_400_000L
            _demoState.update { state ->
                state?.copy(
                    members = state.members.map { m ->
                        if (m.userId == targetUid || m.id == targetUid) {
                            when (action) {
                                VipAdminAction.GRANT_TEMP -> m.copy(
                                    vipStatus = VipStatus.ACTIVE.key,
                                    vipGrantType = VipGrantType.TEMPORARY.key,
                                    vipExpiresAt = Timestamp(Date(nowMs + durationDays.coerceIn(1, 3650) * dayMs)),
                                    vipReason = reason
                                )
                                VipAdminAction.EXTEND -> {
                                    val base = maxOf(m.vipExpiresAt?.toDate()?.time ?: 0L, nowMs)
                                    m.copy(
                                        vipStatus = VipStatus.ACTIVE.key,
                                        vipGrantType = VipGrantType.TEMPORARY.key,
                                        vipExpiresAt = Timestamp(Date(base + durationDays.coerceIn(1, 3650) * dayMs)),
                                        vipReason = reason
                                    )
                                }
                                VipAdminAction.MAKE_PERMANENT -> m.copy(
                                    vipStatus = VipStatus.ACTIVE.key,
                                    vipGrantType = VipGrantType.PERMANENT.key,
                                    vipExpiresAt = null,
                                    vipReason = reason
                                )
                                VipAdminAction.FREEZE -> m.copy(vipStatus = VipStatus.FROZEN.key, vipReason = reason)
                                VipAdminAction.UNFREEZE -> m.copy(vipStatus = VipStatus.ACTIVE.key, vipReason = reason)
                                VipAdminAction.REVOKE -> m.copy(
                                    vipStatus = VipStatus.REVOKED.key,
                                    vipGrantType = null,
                                    vipExpiresAt = null,
                                    vipReason = reason
                                )
                            }
                        } else m
                    }
                )
            }
            appendDemoLog(actor, "VIP_UPDATED", targetName, "${action.name} | $reason")
            _adminToast.value = successMsg
            onDone()
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.adminManageVipTransaction(actor, targetUid, targetName, action, durationDays, reason)
            _isBusy.value = false
            res.onSuccess {
                _adminToast.value = successMsg
                onDone()
            }.onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun reviewVerification(
        actor: AthleteProfile,
        request: VerificationRequest,
        status: String,
        reason: String,
        successMsg: String
    ) {
        val mappedStatus = when (status.uppercase()) {
            "APPROVED", "VERIFIED" -> ProfileVerificationStatus.VERIFIED.key
            "REJECTED" -> ProfileVerificationStatus.REJECTED.key
            else -> ProfileVerificationStatus.PENDING.key
        }
        if (_demoMode.value) {
            val reqUid = request.userId.ifBlank { request.uid }.ifBlank { request.id }
            _demoState.update { state ->
                if (state == null) return@update null
                val updatedReqs = state.verificationRequests.map {
                    if (it.id == request.id || it.userId == reqUid) {
                        it.copy(
                            status = mappedStatus,
                            reviewReason = reason.trim().ifBlank { null },
                            reviewedByUid = actor.userId,
                            updatedAt = Timestamp.now()
                        )
                    } else it
                }
                // Separate from blueBadge / isVerified / verifiedBadge!
                val updatedMembers = state.members.map {
                    if (it.userId == reqUid || it.id == reqUid) {
                        it.copy(profileVerificationStatus = mappedStatus)
                    } else it
                }
                state.copy(verificationRequests = updatedReqs, members = updatedMembers)
            }
            val act = when (mappedStatus) {
                ProfileVerificationStatus.VERIFIED.key -> "PROFILE_VERIFICATION_VERIFIED"
                ProfileVerificationStatus.REJECTED.key -> "PROFILE_VERIFICATION_REJECTED"
                else -> "VERIFICATION_REVIEW"
            }
            appendDemoLog(actor, act, request.displayName, reason.ifBlank { mappedStatus })
            _adminToast.value = successMsg
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.reviewVerificationRequest(actor, currentUserRole.value, request, status, reason)
            _isBusy.value = false
            res.onSuccess { _adminToast.value = successMsg }
                .onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun reviewJoinRequest(
        actor: AthleteProfile,
        request: JoinRequest,
        status: String,
        reason: String,
        successMsg: String
    ) {
        if (_demoMode.value) {
            val reqUid = request.userId.ifBlank { request.id }
            _demoState.update { state ->
                if (state == null) return@update null
                val updated = state.joinRequests.map {
                    if (it.id == request.id || it.userId == reqUid) {
                        it.copy(
                            status = status,
                            reviewReason = reason.trim().ifBlank { null },
                            reviewedByUid = actor.userId,
                            updatedAt = Timestamp.now()
                        )
                    } else it
                }
                state.copy(joinRequests = updated)
            }
            val act = when (status) {
                "APPROVED" -> "JOIN_APPROVED"
                "REJECTED" -> "JOIN_REJECTED"
                else -> "JOIN_REVIEW"
            }
            appendDemoLog(actor, act, request.displayName, reason.ifBlank { status })
            _adminToast.value = successMsg
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.reviewJoinRequestWithReason(actor, currentUserRole.value, request, status, reason)
            _isBusy.value = false
            res.onSuccess { _adminToast.value = successMsg }
                .onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun submitReport(
        reporter: AthleteProfile,
        targetType: String,
        targetId: String,
        parentPostId: String?,
        targetAuthorUid: String,
        targetAuthorName: String,
        targetPreview: String,
        reason: String,
        successMsg: String
    ) {
        if (_demoMode.value && currentUserRole.value == JlsnRole.MEMBER) {
            _demoState.update { state ->
                if (state == null) return@update null
                val newRep = ModerationReport(
                    id = "rep_demo_${System.currentTimeMillis()}",
                    targetType = targetType,
                    targetId = targetId,
                    parentPostId = parentPostId,
                    targetAuthorUid = targetAuthorUid,
                    targetAuthorName = targetAuthorName,
                    targetPreview = targetPreview.take(300),
                    reporterUid = reporter.userId,
                    reporterName = reporter.displayName,
                    reason = reason,
                    status = "OPEN",
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
                state.copy(reports = listOf(newRep) + state.reports)
            }
            _adminToast.value = successMsg
            return
        }
        viewModelScope.launch {
            adminRepo.submitReport(
                reporter = reporter,
                targetType = targetType,
                targetId = targetId,
                parentPostId = parentPostId,
                targetAuthorUid = targetAuthorUid,
                targetAuthorName = targetAuthorName,
                targetPreview = targetPreview,
                reason = reason
            )
                .onSuccess { _adminToast.value = successMsg }
                .onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun handleReport(
        actor: AthleteProfile,
        report: ModerationReport,
        action: String,
        note: String,
        targetCurrentWarnings: Long,
        successMsg: String
    ) {
        if (_demoMode.value) {
            val newStatus = when (action) {
                "DISMISS" -> "DISMISSED"
                "HIDE" -> "HIDDEN"
                "DELETE" -> "DELETED"
                "WARN" -> "WARNED"
                else -> "OPEN"
            }
            _demoState.update { state ->
                if (state == null) return@update null
                val updatedReports = state.reports.map {
                    if (it.id == report.id) {
                        it.copy(
                            status = newStatus,
                            moderatorNote = note.trim().ifBlank { null },
                            handledByUid = actor.userId,
                            updatedAt = Timestamp.now()
                        )
                    } else it
                }
                val updatedMembers = if (action == "WARN") {
                    state.members.map {
                        if (it.userId == report.targetAuthorUid || it.id == report.targetAuthorUid) {
                            it.copy(warningsCount = it.warningsCount + 1L)
                        } else it
                    }
                } else state.members
                state.copy(reports = updatedReports, members = updatedMembers)
            }
            val auditAct = when (action) {
                "DISMISS" -> "REPORT_DISMISSED"
                "HIDE" -> "CONTENT_HIDDEN"
                "DELETE" -> "CONTENT_DELETED"
                "WARN" -> "MEMBER_WARNED"
                else -> "REPORT_UPDATED"
            }
            appendDemoLog(actor, auditAct, "${report.targetType} • ${report.targetAuthorName}", note.ifBlank { report.reason })
            _adminToast.value = successMsg
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.handleModerationReport(
                actor = actor,
                actorRole = currentUserRole.value,
                report = report,
                action = action,
                note = note,
                targetCurrentWarnings = targetCurrentWarnings
            )
            _isBusy.value = false
            res.onSuccess { _adminToast.value = successMsg }
                .onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun updateMemberStatus(
        actor: AthleteProfile,
        targetUid: String,
        targetName: String,
        status: AccountStatus,
        reason: String,
        successMsg: String
    ) {
        if (_demoMode.value) {
            _demoState.update { state ->
                if (state == null) return@update null
                state.copy(
                    members = state.members.map {
                        if (it.userId == targetUid || it.id == targetUid) {
                            it.copy(accountStatus = status.key)
                        } else it
                    }
                )
            }
            val act = when (status) {
                AccountStatus.ACTIVE -> "ACCOUNT_ACTIVATED"
                AccountStatus.SUSPENDED -> "ACCOUNT_SUSPENDED"
                AccountStatus.REMOVED -> "ACCOUNT_REMOVED"
            }
            appendDemoLog(actor, act, targetName, reason.ifBlank { status.key })
            _adminToast.value = successMsg
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.updateAccountStatus(actor, currentUserRole.value, targetUid, targetName, status, reason)
            _isBusy.value = false
            res.onSuccess { _adminToast.value = successMsg }
                .onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun publishOfficialAnnouncement(
        actor: AthleteProfile,
        title: String,
        body: String,
        priority: String,
        pinned: Boolean,
        successMsg: String
    ) {
        if (_demoMode.value) {
            _demoState.update { state ->
                if (state == null) return@update null
                val ann = CoachAnnouncement(
                    id = "ann_demo_${System.currentTimeMillis()}",
                    authorUid = actor.userId,
                    authorName = actor.displayName.ifBlank { "JLSN Admin" },
                    title = title.trim(),
                    body = body.trim(),
                    priority = priority,
                    pinned = pinned,
                    isOfficial = true,
                    readCount = 1L,
                    createdAt = Timestamp.now()
                )
                state.copy(announcements = listOf(ann) + state.announcements)
            }
            appendDemoLog(actor, "ANNOUNCEMENT_PUBLISHED", title.trim(), if (pinned) "Pinned official bulletin" else "Official bulletin")
            _adminToast.value = successMsg
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val res = adminRepo.publishOfficialAnnouncement(actor, currentUserRole.value, title, body, priority, pinned)
            _isBusy.value = false
            res.onSuccess { _adminToast.value = successMsg }
                .onFailure { _adminToast.value = it.localizedMessage ?: "Error" }
        }
    }

    fun markAnnouncementRead(announcementId: String) {
        if (_locallyReadIds.value.contains(announcementId)) return
        _locallyReadIds.update { it + announcementId }
        if (announcementId.startsWith("ann_demo_")) {
            _demoState.update { state ->
                state?.copy(
                    announcements = state.announcements.map {
                        if (it.id == announcementId) it.copy(readCount = it.readCount + 1L) else it
                    }
                )
            }
            return
        }
        viewModelScope.launch {
            adminRepo.markAnnouncementRead(announcementId)
        }
    }

    fun recordCsvExport(actor: AthleteProfile, count: Int) {
        if (_demoMode.value) {
            appendDemoLog(actor, "CSV_EXPORTED", "$count members", "Exported roster CSV")
            return
        }
        if (currentUserRole.value == JlsnRole.ADMIN || currentUserRole.value == JlsnRole.MODERATOR) {
            viewModelScope.launch {
                adminRepo.appendAuditLog(
                    actor = actor,
                    actorRole = currentUserRole.value,
                    actionType = "CSV_EXPORTED",
                    targetLabel = "$count members",
                    details = "Exported JLSN roster CSV"
                )
            }
        }
    }

    /**
     * Records concise audit entries for `dhaiv` AI advisories or manual JL plan purchases.
     * Enforces field lengths matching firestore.rules (`details` <= 300 chars, no secrets/PII).
     */
    fun recordCustomAudit(
        actor: AthleteProfile,
        actionType: String,
        targetLabel: String,
        details: String
    ) {
        val safeAction = actionType.trim().take(50).ifBlank { "ADMIN_ACTION" }
        val safeTarget = targetLabel.trim().take(120).ifBlank { "JLSN" }
        val safeDetails = details.trim().take(280)
        if (_demoMode.value) {
            appendDemoLog(actor, safeAction, safeTarget, safeDetails)
            return
        }
        if (currentUserRole.value == JlsnRole.ADMIN || currentUserRole.value == JlsnRole.MODERATOR) {
            viewModelScope.launch {
                adminRepo.appendAuditLog(
                    actor = actor,
                    actorRole = currentUserRole.value,
                    actionType = safeAction,
                    targetLabel = safeTarget,
                    details = safeDetails
                )
            }
        }
    }

    private fun <T> Flow<T>.safeCatch(fallback: T, tag: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w("AdminViewModel", "Error observing $tag", firestoreError ?: error)
        emit(fallback)
    }

    companion object {
        fun buildMembersCsv(
            members: List<AthleteProfile>,
            roles: Map<String, JlsnRole>
        ): String {
            fun esc(v: String): String = "\"${v.replace("\"", "\"\"")}\""
            val sb = StringBuilder()
            sb.appendLine("UID,DisplayName,Handle,Role,Specialty,AccountStatus,Verified,Warnings,Posts")
            members.forEach { m ->
                val uid = m.userId.ifBlank { m.id }
                val role = roles[uid]?.key ?: JlsnRole.MEMBER.key
                sb.appendLine(
                    listOf(
                        esc(uid),
                        esc(m.displayName),
                        esc(m.handle),
                        esc(role),
                        esc(m.specialty),
                        esc(m.accountStatus),
                        esc(if (m.verifiedBadge) "YES" else "NO"),
                        m.warningsCount.toString(),
                        m.postsCount.toString()
                    ).joinToString(",")
                )
            }
            return sb.toString()
        }

        fun formatAuditDate(timestamp: Timestamp?): String {
            val date = timestamp?.toDate() ?: Date()
            return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(date)
        }
    }
}
