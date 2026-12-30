package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AthleteGender
import com.example.data.USERNAME_ERROR_TAKEN
import com.example.data.UsernameCheckResult
import com.example.data.UsernameRegistry
import com.example.data.computeSportsAgeGroup
import com.example.data.isValidBirthYear
import com.example.data.isValidNormalizedUsername
import com.example.data.normalizeUsername
import com.example.localization.AuthEnhancementStrings
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AuthSheetBg = Color(0xFF181B22)
private val AuthSheetBorder = Color(0xFF262A34)
private val AuthAccentOrange = Color(0xFFFF6B2C)

/**
 * Mandatory username completion modal displayed when a Google-authenticated user
 * does not yet own a reserved normalized username document in `usernames/{norm}`.
 * Reserves the handle atomically via Firestore Transaction (`UsernameRegistry.reserveUsernameAtomic`).
 */
@Composable
fun CompleteUsernameDialog(
    firestoreDb: FirebaseFirestore,
    uid: String,
    initialSuggestion: String,
    initialGender: AthleteGender?,
    initialBirthDate: String? = null,
    initialBirthYear: Int?,
    language: com.example.localization.AppLanguage = com.example.localization.AppLanguage.AR,
    authStrings: AuthEnhancementStrings,
    onCompleted: (reservedUsername: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var rawUsername by remember { mutableStateOf(normalizeUsername(initialSuggestion)) }
    var checkState by remember { mutableStateOf(UsernameCheckResult.IDLE) }
    var selectedGender by remember { mutableStateOf(initialGender) }
    var selectedBirthDate by remember { mutableStateOf(initialBirthDate) }
    var selectedBirthYear by remember { mutableStateOf(initialBirthYear) }
    var isSaving by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val normalized = remember(rawUsername) { normalizeUsername(rawUsername) }

    LaunchedEffect(normalized) {
        submitError = null
        if (normalized.isEmpty()) {
            checkState = UsernameCheckResult.IDLE
            return@LaunchedEffect
        }
        if (!isValidNormalizedUsername(normalized)) {
            checkState = UsernameCheckResult.INVALID
            return@LaunchedEffect
        }
        checkState = UsernameCheckResult.CHECKING
        delay(400L)
        checkState = UsernameRegistry.checkAvailability(
            db = firestoreDb,
            rawUsername = normalized,
            excludeUid = uid
        )
    }

    val canSave = !isSaving &&
        isValidNormalizedUsername(normalized) &&
        checkState != UsernameCheckResult.CHECKING &&
        checkState != UsernameCheckResult.TAKEN &&
        (selectedBirthYear == null || isValidBirthYear(selectedBirthYear))

    AlertDialog(
        onDismissRequest = { /* Mandatory unique handle reservation before proceeding */ },
        containerColor = AuthSheetBg,
        title = {
            Text(
                text = authStrings.completeUsernameTitle,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = authStrings.completeUsernameSubtitle,
                    color = Color.White.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodySmall
                )

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AuthAccentOrange,
                    unfocusedBorderColor = AuthSheetBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = AuthAccentOrange,
                    unfocusedLabelColor = Color.White.copy(alpha = 0.68f),
                    cursorColor = AuthAccentOrange,
                    focusedContainerColor = Color(0xFF0F1115),
                    unfocusedContainerColor = Color(0xFF0F1115)
                )

                OutlinedTextField(
                    value = rawUsername,
                    onValueChange = { input ->
                        rawUsername = normalizeUsername(input).take(24)
                        submitError = null
                    },
                    label = { Text("@username") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AlternateEmail,
                            contentDescription = null,
                            tint = AuthAccentOrange
                        )
                    },
                    trailingIcon = {
                        when (checkState) {
                            UsernameCheckResult.CHECKING -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AuthAccentOrange
                            )
                            UsernameCheckResult.AVAILABLE -> Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = LaneTeal
                            )
                            UsernameCheckResult.TAKEN, UsernameCheckResult.INVALID -> Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = HeartRed
                            )
                            else -> Unit
                        }
                    },
                    isError = checkState == UsernameCheckResult.TAKEN || checkState == UsernameCheckResult.INVALID,
                    supportingText = {
                        val (text, color) = when (checkState) {
                            UsernameCheckResult.IDLE -> authStrings.usernameNormalizedHint to Color.White.copy(alpha = 0.6f)
                            UsernameCheckResult.CHECKING -> authStrings.usernameChecking to AuthAccentOrange
                            UsernameCheckResult.AVAILABLE -> String.format(authStrings.usernameAvailableLive, normalized) to LaneTeal
                            UsernameCheckResult.TAKEN -> authStrings.usernameTakenError to HeartRed
                            UsernameCheckResult.INVALID -> authStrings.usernameNormalizedHint to HeartRed
                            UsernameCheckResult.ERROR -> authStrings.usernameCheckError to Color.White.copy(alpha = 0.68f)
                        }
                        Text(text = text, color = color, style = MaterialTheme.typography.labelSmall)
                    },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("complete_username_input")
                )

                if (initialGender == null) {
                    Text(
                        text = authStrings.genderSectionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(AthleteGender.MALE, authStrings.genderMale, Icons.Filled.Male),
                            Triple(AthleteGender.FEMALE, authStrings.genderFemale, Icons.Filled.Female)
                        ).forEach { (option, label, icon) ->
                            val selected = selectedGender == option
                            Surface(
                                onClick = { selectedGender = option },
                                color = if (selected) AuthAccentOrange.copy(alpha = 0.18f) else Color(0xFF0F1115),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) AuthAccentOrange else AuthSheetBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("complete_gender_${option.key.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (selected) AuthAccentOrange else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (initialBirthDate.isNullOrBlank() && initialBirthYear == null) {
                    BirthDateSelectorRow(
                        selectedBirthDateIso = selectedBirthDate,
                        fallbackBirthYear = selectedBirthYear,
                        language = language,
                        onBirthDateChanged = { iso, year, _ ->
                            selectedBirthDate = iso
                            selectedBirthYear = year
                        },
                        testTagPrefix = "complete_birth_date"
                    )
                }

                if (!submitError.isNullOrBlank()) {
                    Text(
                        text = submitError.orEmpty(),
                        color = HeartRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    submitError = null
                    val patch = mutableMapOf<String, Any>()
                    selectedGender?.let { patch["gender"] = it.key }
                    val birthIso = selectedBirthDate?.takeIf { com.example.data.parseBirthDateIso(it) != null }
                    if (birthIso != null) {
                        patch["birthDate"] = birthIso
                    }
                    if (isValidBirthYear(selectedBirthYear) && selectedBirthYear != null) {
                        patch["birthYear"] = selectedBirthYear!!
                        com.example.data.computeSportsAgeGroupFromDate(birthIso, selectedBirthYear)?.let {
                            patch["ageGroup"] = it
                        }
                    }
                    scope.launch {
                        val res = UsernameRegistry.reserveUsernameAtomic(
                            db = firestoreDb,
                            uid = uid,
                            newRawUsername = normalized,
                            profilePatch = patch,
                            useSetMergeForUser = true
                        )
                        isSaving = false
                        res.onSuccess { reserved ->
                            onCompleted(reserved)
                        }.onFailure { err ->
                            if (err.message == USERNAME_ERROR_TAKEN) {
                                checkState = UsernameCheckResult.TAKEN
                                submitError = authStrings.usernameTakenError
                            } else {
                                submitError = authStrings.completeUsernameError
                            }
                        }
                    }
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuthAccentOrange,
                    contentColor = Color.White,
                    disabledContainerColor = AuthSheetBorder,
                    disabledContentColor = Color.White.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("complete_username_submit_btn")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(authStrings.completeUsernameSaving)
                } else {
                    Text(authStrings.completeUsernameSaveBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}

/**
 * Coordinates post-authentication atomic username reservation + Gender/BirthYear persistence
 * outside MainActivity so JlsnAuthenticatedShell stays compact.
 */
@Composable
fun SignupMetadataCoordinator(
    firestoreDb: FirebaseFirestore,
    currentUserId: String,
    currentHandle: String,
    currentEmail: String,
    currentGenderKey: String?,
    currentBirthDate: String? = null,
    currentBirthYear: Int?,
    language: com.example.localization.AppLanguage = com.example.localization.AppLanguage.AR,
    isProfileLoaded: Boolean,
    pendingMeta: com.example.data.PendingSignupMeta?,
    authStrings: AuthEnhancementStrings,
    onConsumeMeta: () -> Unit
) {
    var showCompleteDialog by remember(currentUserId) { mutableStateOf(false) }
    var suggestedHandle by remember(currentUserId) { mutableStateOf("") }
    var fallbackGender by remember(currentUserId) { mutableStateOf<AthleteGender?>(null) }
    var fallbackBirthDate by remember(currentUserId) { mutableStateOf<String?>(null) }
    var fallbackBirthYear by remember(currentUserId) { mutableStateOf<Int?>(null) }

    LaunchedEffect(pendingMeta, isProfileLoaded, currentUserId) {
        val meta = pendingMeta ?: return@LaunchedEffect
        if (!isProfileLoaded) return@LaunchedEffect

        val profilePatch = mutableMapOf<String, Any>()
        meta.gender?.let { profilePatch["gender"] = it.key }
        val validBirthIso = meta.birthDate?.takeIf { com.example.data.parseBirthDateIso(it) != null }
        if (validBirthIso != null) {
            profilePatch["birthDate"] = validBirthIso
        }
        val effectiveYear = com.example.data.parseBirthDateIso(validBirthIso)?.first ?: meta.birthYear
        if (isValidBirthYear(effectiveYear) && effectiveYear != null) {
            profilePatch["birthYear"] = effectiveYear
            com.example.data.computeSportsAgeGroupFromDate(validBirthIso, effectiveYear)?.let {
                profilePatch["ageGroup"] = it
            }
        }

        val candidate = normalizeUsername(meta.rawUsername)
        if (isValidNormalizedUsername(candidate)) {
            val res = UsernameRegistry.reserveUsernameAtomic(
                db = firestoreDb,
                uid = currentUserId,
                newRawUsername = candidate,
                profilePatch = profilePatch,
                useSetMergeForUser = true
            )
            onConsumeMeta()
            if (res.isFailure) {
                suggestedHandle = ""
                fallbackGender = meta.gender ?: AthleteGender.fromKey(currentGenderKey)
                fallbackBirthDate = validBirthIso ?: currentBirthDate
                fallbackBirthYear = effectiveYear ?: currentBirthYear
                showCompleteDialog = true
            }
        } else if (meta.isGoogleFlow) {
            val alreadyReserved = UsernameRegistry.hasReservedUsername(
                db = firestoreDb,
                uid = currentUserId,
                currentHandle = currentHandle
            )
            onConsumeMeta()
            if (!alreadyReserved) {
                val baseSuggestion = currentHandle.ifBlank {
                    currentEmail.substringBefore('@')
                }
                suggestedHandle = normalizeUsername(baseSuggestion).take(24)
                fallbackGender = meta.gender ?: AthleteGender.fromKey(currentGenderKey)
                fallbackBirthDate = validBirthIso ?: currentBirthDate
                fallbackBirthYear = effectiveYear ?: currentBirthYear
                showCompleteDialog = true
            }
        } else {
            onConsumeMeta()
        }
    }

    if (showCompleteDialog) {
        CompleteUsernameDialog(
            firestoreDb = firestoreDb,
            uid = currentUserId,
            initialSuggestion = suggestedHandle,
            initialGender = fallbackGender,
            initialBirthDate = fallbackBirthDate,
            initialBirthYear = fallbackBirthYear,
            language = language,
            authStrings = authStrings,
            onCompleted = { showCompleteDialog = false }
        )
    }
}

