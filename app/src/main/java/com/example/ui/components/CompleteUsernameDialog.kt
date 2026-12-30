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
import kotlinx.coroutines.tasks.await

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
 * Persists Sign-Up metadata (username, birthDate, birthYear, ageGroup, gender, email)
 * directly to `users/{currentUid}` immediately after auth — WITHOUT popping a mandatory
 * setup/reset screen when logging in or opening the Profile tab.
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
    onConsumeMeta: () -> Unit,
    onError: (String) -> Unit = {}
) {
    LaunchedEffect(pendingMeta, currentUserId) {
        val meta = pendingMeta ?: return@LaunchedEffect
        val authUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        if (authUser == null || authUser.uid != currentUserId) {
            onConsumeMeta()
            return@LaunchedEffect
        }

        val docRef = firestoreDb.collection("users").document(authUser.uid)
        val candidateHandle = normalizeUsername(meta.rawUsername)
        val validBirthIso = meta.birthDate?.takeIf { com.example.data.parseBirthDateIso(it) != null }
        val effectiveYear = com.example.data.parseBirthDateIso(validBirthIso)?.first ?: meta.birthYear

        val updatePatch = mutableMapOf<String, Any>()
        if (isValidNormalizedUsername(candidateHandle)) {
            updatePatch["handle"] = candidateHandle
            if (currentHandle.isBlank()) {
                updatePatch["displayName"] = authUser.displayName?.trim()
                    ?.takeIf { it.isNotBlank() && !it.contains("@") }
                    ?.take(60)
                    ?: candidateHandle
            }
        }
        meta.gender?.let { updatePatch["gender"] = it.key }
        if (validBirthIso != null) {
            updatePatch["birthDate"] = validBirthIso
        }
        if (isValidBirthYear(effectiveYear) && effectiveYear != null) {
            updatePatch["birthYear"] = effectiveYear
            com.example.data.computeSportsAgeGroupFromDate(validBirthIso, effectiveYear)?.let {
                updatePatch["ageGroup"] = it
            }
        }

        if (updatePatch.isNotEmpty()) {
            updatePatch["updatedAt"] = com.google.firebase.firestore.FieldValue.serverTimestamp()
            try {
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(updatePatch).await()
                } else {
                    val safeHandle = candidateHandle.takeIf { isValidNormalizedUsername(it) }
                        ?: normalizeUsername(authUser.email?.substringBefore('@').orEmpty())
                            .takeIf { isValidNormalizedUsername(it) }
                        ?: "user_${authUser.uid.filter { it.isLetterOrDigit() }.take(8).lowercase()}"
                    val createDoc = updatePatch.toMutableMap().apply {
                        put("team", "JLSN")
                        put("userId", authUser.uid)
                        put("handle", safeHandle)
                        putIfAbsent(
                            "displayName",
                            authUser.displayName?.trim()?.takeIf { it.isNotBlank() && !it.contains("@") }?.take(60)
                                ?: safeHandle
                        )
                        put("bio", "")
                        put("specialty", "")
                        put("avatarPreset", "flame")
                        put("role", "member")
                        put("blueBadge", false)
                        put("isVerified", false)
                        put("verifiedBadge", false)
                        put("profileVerificationStatus", "unverified")
                        put("featureOverrides", emptyMap<String, Boolean>())
                        put("vipStatus", "none")
                        put("postsCount", 0L)
                        put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp())
                    }
                    authUser.email?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }?.let {
                        createDoc["email"] = it
                    }
                    docRef.set(createDoc).await()
                }

                // Best-effort secondary index reservation in /usernames/{handle} without blocking login
                if (isValidNormalizedUsername(candidateHandle)) {
                    runCatching {
                        UsernameRegistry.reserveUsernameAtomic(
                            db = firestoreDb,
                            uid = authUser.uid,
                            newRawUsername = candidateHandle,
                            profilePatch = emptyMap(),
                            useSetMergeForUser = true
                        )
                    }
                }
            } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                    (updatePatch.containsKey("birthDate") || updatePatch.containsKey("birthYear") || updatePatch.containsKey("ageGroup"))
                ) {
                    val coreOnly = updatePatch.toMutableMap().apply {
                        remove("birthDate")
                        remove("birthYear")
                        remove("ageGroup")
                    }
                    runCatching {
                        if (coreOnly.size > 1) {
                            docRef.update(coreOnly).await()
                        }
                    }
                    onError("PERMISSION_DENIED at ${docRef.path} (birthDate/birthYear/ageGroup not yet allowed in firestore.rules)")
                } else {
                    onError("Firestore ${e.code.name} at ${docRef.path}: ${e.localizedMessage ?: e.message}")
                }
            } catch (e: Exception) {
                onError("Failed saving ${docRef.path}: ${e.localizedMessage ?: e::class.java.simpleName}")
            }
        }
        onConsumeMeta()
    }
}

