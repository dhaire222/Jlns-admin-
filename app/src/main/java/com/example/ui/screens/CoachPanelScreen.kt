package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.AthleteProfile
import com.example.data.CoachAnnouncement
import com.example.data.CoachPrivateVerification
import com.example.data.CoachVerification
import com.example.data.TrackDiscipline
import com.example.data.TrainingPlan
import com.example.data.UiState
import com.example.data.VerificationRequest
import com.example.localization.CoachLifecycleStrings
import com.example.localization.CoachVerificationLifecycle
import com.example.localization.LocalAppStrings
import com.example.localization.coachLifecycleStringsFor
import com.example.ui.components.AthleteAvatar
import com.example.ui.components.CoachVerifiedBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import com.example.data.JoinRequest

@Composable
fun CoachPanelScreen(
    isVerifiedCoach: Boolean,
    isEligibleCoachEmail: Boolean,
    myCoachDoc: CoachVerification?,
    myPrivateVerification: CoachPrivateVerification?,
    myVerificationRequest: VerificationRequest? = null,
    myAccountStatus: AccountStatus = AccountStatus.ACTIVE,
    announcementsState: UiState<List<CoachAnnouncement>>,
    trainingPlansState: UiState<List<TrainingPlan>>,
    joinRequests: List<JoinRequest>,
    athletes: List<AthleteProfile>,
    coachUids: Set<String>,
    currentUserId: String,
    isBusy: Boolean,
    onVerifyCoach: (title: String, licenseId: String, coachPhotoBase64: String, nationalIdPhotoBase64: String) -> Unit,
    onSaveMissingIdDocs: (coachPhotoBase64: String, nationalIdPhotoBase64: String) -> Unit,
    onDeletePrivateDocs: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit,
    onCreateAnnouncement: (title: String, body: String, priority: String) -> Unit,
    onToggleAnnouncementPin: (String, Boolean) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onCreateTrainingPlan: (title: String, discipline: TrackDiscipline, targetLabel: String, workoutDetails: String) -> Unit,
    onDeleteTrainingPlan: (String) -> Unit,
    onUpdateAthletePb: (targetUid: String, b100: String, b200: String, b400: String, bLj: String) -> Unit,
    onReviewJoinRequest: (requestUid: String, status: String) -> Unit,
    onMessageAthlete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val strings = LocalAppStrings.current
    val lifecycleStrings = remember(strings.language) { coachLifecycleStringsFor(strings.language) }
    val lifecycleState = remember(isVerifiedCoach, myVerificationRequest?.status, myAccountStatus) {
        when {
            myAccountStatus == AccountStatus.SUSPENDED -> CoachVerificationLifecycle.SUSPENDED
            isVerifiedCoach -> CoachVerificationLifecycle.VERIFIED
            myVerificationRequest?.status == "REJECTED" -> CoachVerificationLifecycle.REJECTED
            myVerificationRequest?.status == "PENDING" || myVerificationRequest?.status == "REVIEW" ->
                CoachVerificationLifecycle.PENDING
            else -> CoachVerificationLifecycle.UNVERIFIED
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("coach_panel_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.close
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isVerifiedCoach) strings.coachPanelTitle else strings.verifyAsCoach,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (!isVerifiedCoach) {
                OneTimeCoachVerificationGate(
                    isEligibleCoachEmail = isEligibleCoachEmail,
                    lifecycleState = lifecycleState,
                    rejectionReason = myVerificationRequest?.reviewReason,
                    lifecycleStrings = lifecycleStrings,
                    isBusy = isBusy,
                    onVerifyCoach = onVerifyCoach,
                    onShowMessage = onShowMessage
                )
            } else {
                VerifiedCoachConsole(
                    myCoachDoc = myCoachDoc,
                    myPrivateVerification = myPrivateVerification,
                    lifecycleState = lifecycleState,
                    lifecycleStrings = lifecycleStrings,
                    announcementsState = announcementsState,
                    trainingPlansState = trainingPlansState,
                    joinRequests = joinRequests,
                    athletes = athletes,
                    coachUids = coachUids,
                    currentUserId = currentUserId,
                    isBusy = isBusy,
                    onSaveMissingIdDocs = onSaveMissingIdDocs,
                    onDeletePrivateDocs = onDeletePrivateDocs,
                    onShowMessage = onShowMessage,
                    onCreateAnnouncement = onCreateAnnouncement,
                    onToggleAnnouncementPin = onToggleAnnouncementPin,
                    onDeleteAnnouncement = onDeleteAnnouncement,
                    onCreateTrainingPlan = onCreateTrainingPlan,
                    onDeleteTrainingPlan = onDeleteTrainingPlan,
                    onUpdateAthletePb = onUpdateAthletePb,
                    onReviewJoinRequest = onReviewJoinRequest,
                    onMessageAthlete = onMessageAthlete
                )
            }
        }
    }
}

@Composable
private fun VerificationLifecycleCard(
    currentState: CoachVerificationLifecycle,
    rejectionReason: String?,
    lifecycleStrings: CoachLifecycleStrings,
    modifier: Modifier = Modifier
) {
    val accent = when (currentState) {
        CoachVerificationLifecycle.UNVERIFIED -> MaterialTheme.colorScheme.onSurfaceVariant
        CoachVerificationLifecycle.PENDING -> StadiumGold
        CoachVerificationLifecycle.REJECTED -> HeartRed
        CoachVerificationLifecycle.VERIFIED -> LaneTeal
        CoachVerificationLifecycle.SUSPENDED -> MaterialTheme.colorScheme.primary
    }
    val statusIcon = when (currentState) {
        CoachVerificationLifecycle.UNVERIFIED -> Icons.Filled.Info
        CoachVerificationLifecycle.PENDING -> Icons.Filled.HourglassTop
        CoachVerificationLifecycle.REJECTED -> Icons.Filled.Cancel
        CoachVerificationLifecycle.VERIFIED -> Icons.Filled.CheckCircle
        CoachVerificationLifecycle.SUSPENDED -> Icons.Filled.PauseCircle
    }

    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .testTag("coach_verification_lifecycle_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(statusIcon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    text = "${lifecycleStrings.lifecycleSectionTitle}: ${lifecycleStrings.label(currentState)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CoachVerificationLifecycle.entries) { step ->
                    val isCurrent = step == currentState
                    val stepColor = when (step) {
                        CoachVerificationLifecycle.UNVERIFIED -> MaterialTheme.colorScheme.onSurfaceVariant
                        CoachVerificationLifecycle.PENDING -> StadiumGold
                        CoachVerificationLifecycle.REJECTED -> HeartRed
                        CoachVerificationLifecycle.VERIFIED -> LaneTeal
                        CoachVerificationLifecycle.SUSPENDED -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        color = if (isCurrent) stepColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(
                            width = if (isCurrent) 1.5.dp else 0.5.dp,
                            color = if (isCurrent) stepColor else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(999.dp)
                        )
                    ) {
                        Text(
                            text = lifecycleStrings.label(step),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) stepColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Text(
                text = lifecycleStrings.description(currentState),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (currentState == CoachVerificationLifecycle.REJECTED && !rejectionReason.isNullOrBlank()) {
                Surface(
                    color = HeartRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${lifecycleStrings.rejectionReasonPrefix} $rejectionReason",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = HeartRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OneTimeCoachVerificationGate(
    isEligibleCoachEmail: Boolean,
    lifecycleState: CoachVerificationLifecycle,
    rejectionReason: String?,
    lifecycleStrings: CoachLifecycleStrings,
    isBusy: Boolean,
    onVerifyCoach: (title: String, licenseId: String, coachPhotoBase64: String, nationalIdPhotoBase64: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var coachTitle by remember { mutableStateOf("") }
    var licenseId by remember { mutableStateOf("") }
    var coachPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var nationalIdPhotoBase64 by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(StadiumGold.copy(alpha = 0.2f))
                .border(2.dp, StadiumGold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = strings.verifyAsCoach,
                tint = StadiumGold,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = strings.verifyAsCoach,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = strings.coachVerifySubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 460.dp)
        )
        Spacer(Modifier.height(14.dp))

        VerificationLifecycleCard(
            currentState = lifecycleState,
            rejectionReason = rejectionReason,
            lifecycleStrings = lifecycleStrings,
            modifier = Modifier.widthIn(max = 460.dp)
        )

        Spacer(Modifier.height(14.dp))

        if (!isEligibleCoachEmail) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Text(
                    text = strings.coachNotAuthorized,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .border(1.dp, StadiumGold.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = StadiumGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.coachOneTimeNote,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedTextField(
                        value = coachTitle,
                        onValueChange = { if (it.length <= 60) coachTitle = it },
                        label = { Text(strings.coachTitleLabel) },
                        placeholder = { Text(strings.coachTitlePlaceholder) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coach_title_input")
                    )
                    OutlinedTextField(
                        value = licenseId,
                        onValueChange = { if (it.length <= 40) licenseId = it },
                        label = { Text(strings.coachLicenseLabel) },
                        placeholder = { Text(strings.coachLicensePlaceholder) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coach_license_input")
                    )

                    CoachIdentityPhotoSlots(
                        coachPhotoBase64 = coachPhotoBase64,
                        nationalIdPhotoBase64 = nationalIdPhotoBase64,
                        onCoachPhotoReady = { coachPhotoBase64 = it },
                        onNationalIdPhotoReady = { nationalIdPhotoBase64 = it },
                        onMessage = onShowMessage,
                        isBusy = isBusy
                    )

                    // TODO(backend-storage): Upload portrait and national ID photos to a private
                    // encrypted Cloud Storage path (e.g., coach_verifications/{uid}/) with
                    // server-side RBAC (owner write-only; admin reviewer read-only via signed URL).
                    // Configure a Cloud Function / Storage TTL rule to delete raw ID images
                    // automatically once the review decision is finalized.
                    Surface(
                        color = LaneTeal.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LaneTeal.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .testTag("coach_doc_retention_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = LaneTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = lifecycleStrings.docRetentionTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = LaneTeal
                                )
                                Text(
                                    text = lifecycleStrings.docRetentionBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    val validationReasons = buildList {
                        when (lifecycleState) {
                            CoachVerificationLifecycle.PENDING -> add(lifecycleStrings.reasonPendingLock)
                            CoachVerificationLifecycle.VERIFIED -> add(lifecycleStrings.reasonAlreadyVerified)
                            CoachVerificationLifecycle.SUSPENDED -> add(lifecycleStrings.reasonSuspendedLock)
                            else -> Unit
                        }
                        if (isBusy) add(lifecycleStrings.reasonBusy)
                        if (coachTitle.trim().length < 2) add(lifecycleStrings.reasonNeedTitle)
                        if (licenseId.trim().isBlank()) add(lifecycleStrings.reasonNeedLicense)
                        if (coachPhotoBase64.isNullOrBlank()) add(lifecycleStrings.reasonNeedPortrait)
                        if (nationalIdPhotoBase64.isNullOrBlank()) add(lifecycleStrings.reasonNeedNationalId)
                    }
                    val canSubmit = validationReasons.isEmpty()

                    Surface(
                        color = if (canSubmit) LaneTeal.copy(alpha = 0.12f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (canSubmit) LaneTeal.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                RoundedCornerShape(12.dp)
                            )
                            .testTag("coach_submit_validation_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (canSubmit) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = lifecycleStrings.readyToSubmit,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LaneTeal
                                    )
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = lifecycleStrings.submitDisabledHeader,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                validationReasons.forEach { reason ->
                                    Text(
                                        text = "• $reason",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val face = coachPhotoBase64 ?: return@Button
                            val idCard = nationalIdPhotoBase64 ?: return@Button
                            onVerifyCoach(coachTitle, licenseId, face, idCard)
                        },
                        enabled = canSubmit,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StadiumGold,
                            contentColor = Color(0xFF1A1405)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("confirm_coach_verify_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF1A1405)
                            )
                        } else {
                            Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.confirmCoachIdentity, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifiedCoachConsole(
    myCoachDoc: CoachVerification?,
    myPrivateVerification: CoachPrivateVerification?,
    lifecycleState: CoachVerificationLifecycle,
    lifecycleStrings: CoachLifecycleStrings,
    announcementsState: UiState<List<CoachAnnouncement>>,
    trainingPlansState: UiState<List<TrainingPlan>>,
    joinRequests: List<JoinRequest>,
    athletes: List<AthleteProfile>,
    coachUids: Set<String>,
    currentUserId: String,
    isBusy: Boolean,
    onSaveMissingIdDocs: (coachPhotoBase64: String, nationalIdPhotoBase64: String) -> Unit,
    onDeletePrivateDocs: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit,
    onCreateAnnouncement: (title: String, body: String, priority: String) -> Unit,
    onToggleAnnouncementPin: (String, Boolean) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onCreateTrainingPlan: (title: String, discipline: TrackDiscipline, targetLabel: String, workoutDetails: String) -> Unit,
    onDeleteTrainingPlan: (String) -> Unit,
    onUpdateAthletePb: (targetUid: String, b100: String, b200: String, b400: String, bLj: String) -> Unit,
    onReviewJoinRequest: (requestUid: String, status: String) -> Unit,
    onMessageAthlete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var activeTab by remember { mutableIntStateOf(0) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }
    var showPlanDialog by remember { mutableStateOf(false) }
    var showPrivateDocsDialog by remember { mutableStateOf(false) }
    var showUploadMissingDialog by remember { mutableStateOf(false) }
    var pbTargetAthlete by remember { mutableStateOf<AthleteProfile?>(null) }

    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val plans = (trainingPlansState as? UiState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        // Gold verified banner
        Surface(
            color = StadiumGold.copy(alpha = 0.16f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = StadiumGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = myCoachDoc?.coachTitle?.takeIf { it.isNotBlank() } ?: strings.coachVerifiedBanner,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        myCoachDoc?.licenseId?.takeIf { it.isNotBlank() }?.let { lic ->
                            Text(
                                text = "${strings.coachLicenseLabel}: $lic",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    CoachVerifiedBadge(label = strings.coachBadge)
                }
                Spacer(Modifier.height(6.dp))
                VerificationLifecycleCard(
                    currentState = lifecycleState,
                    rejectionReason = null,
                    lifecycleStrings = lifecycleStrings
                )
                Spacer(Modifier.height(6.dp))
                if (myPrivateVerification != null) {
                    OutlinedButton(
                        onClick = { showPrivateDocsDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("view_private_docs_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = LaneTeal, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.viewPrivateIdDocs)
                    }
                } else {
                    Button(
                        onClick = { showUploadMissingDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StadiumGold,
                            contentColor = Color(0xFF1A1405)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("upload_missing_docs_button")
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.uploadMissingIdDocsTitle, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (showPrivateDocsDialog && myPrivateVerification != null) {
            PrivateVerificationViewerDialog(
                docs = myPrivateVerification,
                onDeleteDocs = onDeletePrivateDocs,
                onDismiss = { showPrivateDocsDialog = false }
            )
        }

        if (showUploadMissingDialog) {
            var faceBase64 by remember { mutableStateOf<String?>(null) }
            var idBase64 by remember { mutableStateOf<String?>(null) }
            AlertDialog(
                onDismissRequest = { showUploadMissingDialog = false },
                title = { Text(strings.uploadMissingIdDocsTitle, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.uploadMissingIdDocsHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        CoachIdentityPhotoSlots(
                            coachPhotoBase64 = faceBase64,
                            nationalIdPhotoBase64 = idBase64,
                            onCoachPhotoReady = { faceBase64 = it },
                            onNationalIdPhotoReady = { idBase64 = it },
                            onMessage = onShowMessage,
                            isBusy = isBusy
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val face = faceBase64 ?: return@Button
                            val idCard = idBase64 ?: return@Button
                            onSaveMissingIdDocs(face, idCard)
                            showUploadMissingDialog = false
                        },
                        enabled = !isBusy && !faceBase64.isNullOrBlank() && !idBase64.isNullOrBlank()
                    ) {
                        Text(strings.submitIdDocsButton)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showUploadMissingDialog = false }) { Text(strings.cancel) }
                }
            )
        }

        TabRow(selectedTabIndex = activeTab, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                icon = { Icon(Icons.Filled.Campaign, contentDescription = null) },
                text = { Text(strings.announcementsTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                icon = { Icon(Icons.Filled.FitnessCenter, contentDescription = null) },
                text = { Text(strings.trainingPlansTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                icon = { Icon(Icons.Filled.Groups, contentDescription = null) },
                text = { Text(strings.rosterTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = activeTab == 3,
                onClick = { activeTab = 3 },
                icon = { Icon(Icons.Filled.Inbox, contentDescription = null) },
                text = { Text(strings.inboxTabTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 660.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item {
                        Button(
                            onClick = { showAnnouncementDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("new_announcement_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.newAnnouncement)
                        }
                    }
                    if (announcements.isEmpty()) {
                        item {
                            Text(
                                text = strings.noAnnouncementsYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp)
                            )
                        }
                    } else {
                        items(announcements, key = { it.id }) { ann ->
                            val isUrgent = ann.priority == "URGENT"
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isUrgent) HeartRed.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(16.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = if (isUrgent) HeartRed.copy(alpha = 0.16f) else StadiumGold.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = if (isUrgent) strings.priorityUrgent else strings.priorityNormal,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isUrgent) HeartRed else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = formatRelativeTime(ann.createdAt, strings),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(ann.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(ann.body, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Column {
                                        IconButton(onClick = { onToggleAnnouncementPin(ann.id, ann.pinned) }) {
                                            Icon(
                                                imageVector = if (ann.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = if (ann.pinned) strings.unpinAnnouncement else strings.pinAnnouncement,
                                                tint = if (ann.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        Button(
                            onClick = { showPlanDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("new_training_plan_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.newTrainingPlan)
                        }
                    }
                    if (plans.isEmpty()) {
                        item {
                            Text(
                                text = strings.noTrainingPlansYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp)
                            )
                        }
                    } else {
                        items(plans, key = { it.id }) { plan ->
                            val d = TrackDiscipline.fromKey(plan.discipline)
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = strings.disciplineLabel(d),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = plan.targetLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(plan.workoutDetails, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    IconButton(onClick = { onDeleteTrainingPlan(plan.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    items(athletes, key = { it.userId.ifBlank { it.id } }) { athlete ->
                        val uid = athlete.userId.ifBlank { athlete.id }
                        val isMe = uid == currentUserId
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AthleteAvatar(
                                        name = athlete.displayName.ifBlank { "J" },
                                        avatarPreset = athlete.avatarPreset,
                                        avatarBase64 = athlete.avatarBase64,
                                        size = 48.dp,
                                        hasStoryRing = coachUids.contains(uid)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = athlete.displayName.ifBlank { "JLSN Athlete" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (coachUids.contains(uid)) {
                                                Spacer(Modifier.width(6.dp))
                                                CoachVerifiedBadge(label = strings.coachBadge)
                                            }
                                        }
                                        Text(
                                            text = "@${athlete.handle} • ${strings.disciplineLabel(TrackDiscipline.fromKey(athlete.specialty))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { pbTargetAthlete = athlete },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("coach_pb_btn_$uid")
                                    ) {
                                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.updateOfficialPb, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (!isMe) {
                                        Button(
                                            onClick = { onMessageAthlete(uid) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("coach_msg_btn_$uid")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = strings.messageAthlete, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.messageAthlete)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item(key = "inbox_coach_verification_status") {
                        Surface(
                            color = StadiumGold.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StadiumGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StadiumGold)
                                    Text(strings.verificationStatusTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = if (myPrivateVerification != null) strings.docsUploadedLabel else strings.docsMissingLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (myPrivateVerification != null) LaneTeal else MaterialTheme.colorScheme.primary
                                )
                                myCoachDoc?.licenseId?.takeIf { it.isNotBlank() }?.let { lic ->
                                    Text(
                                        text = "${strings.coachLicenseLabel}: $lic",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    if (joinRequests.isEmpty()) {
                        item(key = "inbox_empty") {
                            Text(
                                text = strings.noJoinRequests,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp)
                            )
                        }
                    } else {
                        items(joinRequests, key = { it.userId.ifBlank { it.id } }) { req ->
                            val reqUid = req.userId.ifBlank { req.id }
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = strings.disciplineLabel(TrackDiscipline.fromKey(req.specialty)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Surface(
                                            color = when (req.status) {
                                                "APPROVED" -> LaneTeal.copy(alpha = 0.16f)
                                                "REJECTED" -> HeartRed.copy(alpha = 0.16f)
                                                else -> StadiumGold.copy(alpha = 0.18f)
                                            },
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = when (req.status) {
                                                    "APPROVED" -> strings.statusApproved
                                                    "REJECTED" -> strings.statusRejected
                                                    else -> strings.statusPending
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (req.note.isNotBlank()) {
                                        Text(req.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onReviewJoinRequest(reqUid, "APPROVED") },
                                            enabled = !isBusy && req.status != "APPROVED",
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("approve_req_$reqUid")
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.approve, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { onReviewJoinRequest(reqUid, "REJECTED") },
                                            enabled = !isBusy && req.status != "REJECTED",
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("reject_req_$reqUid")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.reject, maxLines = 1)
                                        }
                                        if (reqUid != currentUserId) {
                                            IconButton(onClick = { onMessageAthlete(reqUid) }) {
                                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = strings.messageAthlete)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAnnouncementDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf("NORMAL") }

        AlertDialog(
            onDismissRequest = { showAnnouncementDialog = false },
            title = { Text(strings.newAnnouncement) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = priority == "NORMAL",
                            onClick = { priority = "NORMAL" },
                            label = { Text(strings.priorityNormal) }
                        )
                        FilterChip(
                            selected = priority == "URGENT",
                            onClick = { priority = "URGENT" },
                            label = { Text(strings.priorityUrgent) }
                        )
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text(strings.announcementTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { if (it.length <= 500) body = it },
                        label = { Text(strings.announcementBodyLabel) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateAnnouncement(title, body, priority)
                        showAnnouncementDialog = false
                    },
                    enabled = !isBusy && title.trim().length >= 2 && body.trim().length >= 2
                ) {
                    Text(strings.publish)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAnnouncementDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showPlanDialog) {
        var title by remember { mutableStateOf("") }
        var targetLabel by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var discipline by remember { mutableStateOf(TrackDiscipline.SPRINT) }

        AlertDialog(
            onDismissRequest = { showPlanDialog = false },
            title = { Text(strings.newTrainingPlan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text(strings.planTitleLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetLabel,
                        onValueChange = { if (it.length <= 60) targetLabel = it },
                        label = { Text(strings.targetGroupLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TrackDiscipline.entries) { d ->
                            FilterChip(
                                selected = discipline == d,
                                onClick = { discipline = d },
                                label = { Text(strings.disciplineLabel(d)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { if (it.length <= 600) details = it },
                        label = { Text(strings.workoutDetailsLabel) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateTrainingPlan(title, discipline, targetLabel, details)
                        showPlanDialog = false
                    },
                    enabled = !isBusy && title.trim().length >= 2 && targetLabel.trim().isNotBlank() && details.trim().length >= 2
                ) {
                    Text(strings.publish)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPlanDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    pbTargetAthlete?.let { target ->
        var b100 by remember(target) { mutableStateOf(target.best100m.orEmpty()) }
        var b200 by remember(target) { mutableStateOf(target.best200m.orEmpty()) }
        var b400 by remember(target) { mutableStateOf(target.best400m.orEmpty()) }
        var bLj by remember(target) { mutableStateOf(target.bestLongJump.orEmpty()) }
        val uid = target.userId.ifBlank { target.id }

        AlertDialog(
            onDismissRequest = { pbTargetAthlete = null },
            title = { Text("${strings.updateOfficialPb} • ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = b100,
                            onValueChange = { if (it.length <= 20) b100 = it },
                            label = { Text(strings.best100mLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = b200,
                            onValueChange = { if (it.length <= 20) b200 = it },
                            label = { Text(strings.best200mLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = b400,
                            onValueChange = { if (it.length <= 20) b400 = it },
                            label = { Text(strings.best400mLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bLj,
                            onValueChange = { if (it.length <= 20) bLj = it },
                            label = { Text(strings.bestLongJumpLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateAthletePb(uid, b100, b200, b400, bLj)
                        pbTargetAthlete = null
                    },
                    enabled = !isBusy
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { pbTargetAthlete = null }) { Text(strings.cancel) }
            }
        )
    }
}
