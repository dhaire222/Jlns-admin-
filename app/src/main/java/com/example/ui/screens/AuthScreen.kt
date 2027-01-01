package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.AUTH_ERROR_EMAIL_IN_USE
import com.example.data.AUTH_ERROR_INVALID_CREDENTIALS
import com.example.data.AUTH_ERROR_NETWORK
import com.example.data.AUTH_ERROR_PROVIDER_DISABLED
import com.example.data.AUTH_ERROR_TOO_MANY_REQUESTS
import com.example.data.AUTH_ERROR_WEAK_PASSWORD
import com.example.data.AthleteGender
import com.example.data.PendingSignupMeta
import com.example.data.UsernameCheckResult
import com.example.data.UsernameRegistry
import com.example.data.attemptAutoSignIn
import com.example.data.computeSportsAgeGroup
import com.example.data.createAccountWithEmailPassword
import com.example.data.isValidBirthYear
import com.example.data.isValidNormalizedUsername
import com.example.data.normalizeUsername
import com.example.data.onGoogleSignInClicked
import com.example.data.sendNeutralPasswordReset
import com.example.data.signInWithEmailPassword
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.UpdatePackageStrings
import com.example.localization.authEnhancementStringsFor
import com.example.localization.economyStringsFor
import com.example.localization.finalPackageStringsFor
import com.example.localization.updatePackageStringsFor
import com.example.ui.components.BirthDateSelectorRow
import com.example.ui.components.TermsAndFairPlayDialog
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private val AuthDarkBg = Color(0xFF0F1115)
private val AuthCardBg = Color(0xFF181B22)
private val AuthBorder = Color(0xFF262A34)
private val AuthAccentOrange = Color(0xFFFF6B2C)

private val EmailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val PhoneRegex = Regex("^\\+?[0-9\\s-]{7,18}$")

private enum class AuthErrorCategory {
    INPUT,
    PROVIDER_DISABLED,
    SYSTEM
}

private fun isPhoneLike(input: String): Boolean {
    val trimmed = input.trim()
    if (trimmed.isEmpty() || trimmed.contains('@')) return false
    return trimmed.all { it.isDigit() || it == '+' || it == '-' || it.isWhitespace() }
}

private fun emailFormatIssue(input: String, updStrings: UpdatePackageStrings): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty() || EmailRegex.matches(trimmed)) return null
    val atIndex = trimmed.indexOf('@')
    return when {
        atIndex < 0 -> updStrings.emailMissingDomainError
        atIndex == 0 -> updStrings.authInvalidIdentifier
        else -> {
            val domain = trimmed.substring(atIndex + 1)
            if (domain.isEmpty() || !domain.contains('.') || domain.endsWith('.') || domain.substringAfterLast('.').length < 2) {
                updStrings.emailIncompleteDomainError
            } else {
                updStrings.authInvalidIdentifier
            }
        }
    }
}

private fun identifierFormatIssue(input: String, updStrings: UpdatePackageStrings): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    return if (isPhoneLike(trimmed)) {
        null
    } else {
        emailFormatIssue(trimmed, updStrings)
    }
}

private fun isValidEmailOrPhone(input: String): Boolean {
    val trimmed = input.trim()
    return EmailRegex.matches(trimmed) || PhoneRegex.matches(trimmed)
}

private fun passwordStrengthScore(password: String): Int {
    if (password.isEmpty()) return 0
    var score = 0
    if (password.length >= 6) score++
    if (password.length >= 10) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++
    return when {
        score <= 2 -> 1 // Weak
        score <= 3 -> 2 // Medium
        else -> 3 // Strong
    }
}

@Composable
fun AuthScreen(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onAuthSuccess: (PendingSignupMeta) -> Unit,
    onReferralCodeSubmitted: (String) -> Unit = {},
    skipAutoSignIn: Boolean = false,
    prefillIdentifier: String = "",
    savedAccounts: List<com.example.data.SavedAccountEntry> = emptyList()
) {
    val strings = LocalAppStrings.current
    val ecoStrings = remember(selectedLanguage) { economyStringsFor(selectedLanguage) }
    val finalStrings = remember(selectedLanguage) { finalPackageStringsFor(selectedLanguage) }
    val updStrings = remember(selectedLanguage) { updatePackageStringsFor(selectedLanguage) }
    val authStrings = remember(selectedLanguage) { authEnhancementStringsFor(selectedLanguage) }

    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val scope = rememberCoroutineScope()
    val firestoreDb = remember(isInspection) {
        if (isInspection) null else runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    }

    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var errorCategory by remember { mutableStateOf<AuthErrorCategory?>(null) }
    var infoText by remember { mutableStateOf<String?>(null) }
    var highlightGoogleSignIn by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }

    // Mode: 0 = Sign In, 1 = Sign Up
    var authMode by remember { mutableIntStateOf(0) }

    // Sign-In fields ONLY (no role picker on Sign-In; role read strictly from server)
    var signInIdentifier by remember(prefillIdentifier) { mutableStateOf(prefillIdentifier) }
    var signInPassword by remember { mutableStateOf("") }
    var signInPasswordVisible by remember { mutableStateOf(false) }

    // Sign-Up fields
    var signUpWithPhone by remember { mutableStateOf(false) }
    var signUpEmail by remember { mutableStateOf("") }
    var signUpPhone by remember { mutableStateOf("") }
    var signUpUsername by remember { mutableStateOf("") }
    var usernameCheckState by remember { mutableStateOf(UsernameCheckResult.IDLE) }
    var signUpGender by remember { mutableStateOf<AthleteGender?>(null) }
    var signUpBirthDate by remember { mutableStateOf<String?>(null) }
    var signUpBirthYear by remember { mutableStateOf<Int?>(null) }
    var signUpPassword by remember { mutableStateOf("") }
    var signUpConfirmPassword by remember { mutableStateOf("") }
    var signUpPasswordVisible by remember { mutableStateOf(false) }
    var signUpOtpCode by remember { mutableStateOf("") }
    var signUpOtpSent by remember { mutableStateOf(false) }
    var signUpResendCooldown by remember { mutableIntStateOf(0) }

    val normalizedSignUpUsername = remember(signUpUsername) { normalizeUsername(signUpUsername) }

    // Mandatory Terms & Privacy agreement
    var termsAgreed by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    // Optional athlete join request (new accounts ALWAYS start as 'member')
    var requestJoinAsAthlete by remember { mutableStateOf(false) }
    // Optional Apex TKN referral code (validated server-side via Transaction; never self-rewarded)
    var signUpReferralCode by remember { mutableStateOf("") }
    val rbacStrings = remember(selectedLanguage) { com.example.localization.rbacStringsFor(selectedLanguage) }
    val svStrings = remember(selectedLanguage) { com.example.localization.socialVaultStringsFor(selectedLanguage) }

    // Forgot Password dialog
    var showForgotDialog by remember { mutableStateOf(false) }
    var forgotInput by remember { mutableStateOf("") }
    var forgotSentNeutral by remember { mutableStateOf(false) }
    var forgotCooldown by remember { mutableIntStateOf(0) }

    // Debounced live username uniqueness lookup against `usernames/{normalized}`.
    // UX check only — real uniqueness is enforced atomically via Firestore Transaction on submit.
    LaunchedEffect(normalizedSignUpUsername, authMode, firestoreDb) {
        if (authMode != 1) return@LaunchedEffect
        if (normalizedSignUpUsername.isEmpty()) {
            usernameCheckState = UsernameCheckResult.IDLE
            return@LaunchedEffect
        }
        if (!isValidNormalizedUsername(normalizedSignUpUsername)) {
            usernameCheckState = UsernameCheckResult.INVALID
            return@LaunchedEffect
        }
        val db = firestoreDb
        if (db == null) {
            usernameCheckState = UsernameCheckResult.ERROR
            return@LaunchedEffect
        }
        usernameCheckState = UsernameCheckResult.CHECKING
        delay(400L)
        usernameCheckState = UsernameRegistry.checkAvailability(
            db = db,
            rawUsername = normalizedSignUpUsername
        )
    }

    LaunchedEffect(signUpResendCooldown) {
        if (signUpResendCooldown > 0) {
            delay(1000L)
            signUpResendCooldown--
        }
    }

    LaunchedEffect(forgotCooldown) {
        if (forgotCooldown > 0) {
            delay(1000L)
            forgotCooldown--
        }
    }

    LaunchedEffect(skipAutoSignIn) {
        if (skipAutoSignIn) return@LaunchedEffect
        // Wait for the initial frame to render and sync before starting Credential Manager IPC
        withFrameNanos { }
        delay(500L)
        val credentialManager = runCatching { CredentialManager.create(context) }.getOrNull()
        if (credentialManager != null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { onAuthSuccess(PendingSignupMeta(isGoogleFlow = true)) },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AuthAccentOrange,
        unfocusedBorderColor = AuthBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = AuthAccentOrange,
        unfocusedLabelColor = Color.White.copy(alpha = 0.72f),
        cursorColor = AuthAccentOrange,
        focusedLeadingIconColor = AuthAccentOrange,
        unfocusedLeadingIconColor = Color.White.copy(alpha = 0.65f),
        focusedTrailingIconColor = AuthAccentOrange,
        unfocusedTrailingIconColor = Color.White.copy(alpha = 0.65f),
        focusedContainerColor = AuthDarkBg.copy(alpha = 0.90f),
        unfocusedContainerColor = AuthDarkBg.copy(alpha = 0.78f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFF0F1115),
                    0.45f to Color(0xFF12161E),
                    1.0f to Color(0xFF181B22)
                )
            )
            .drawBehind {
                // Subtle ambient orange glow behind upper brand header
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF6B2C).copy(alpha = 0.11f),
                            Color(0xFFFF6B2C).copy(alpha = 0.03f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.16f),
                        radius = size.maxDimension * 0.42f
                    ),
                    center = Offset(size.width * 0.50f, size.height * 0.16f),
                    radius = size.maxDimension * 0.42f
                )
                // Subtle deep slate-blue ambient counter-glow for depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1F385C).copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.82f),
                        radius = size.maxDimension * 0.48f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.82f),
                    radius = size.maxDimension * 0.48f
                )
                // Quiet dark edge vignette
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF090B0E).copy(alpha = 0.42f)
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.maxDimension * 0.72f
                    )
                )
            }
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact top-corner language dropdown (respects RTL/LTR automatically)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Surface(
                        onClick = { showLanguageMenu = true },
                        color = AuthCardBg.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, Color(0xFF2D3340), RoundedCornerShape(999.dp))
                            .testTag("auth_language_switcher_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = authStrings.languageMenuDesc,
                                tint = AuthAccentOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = selectedLanguage.code.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showLanguageMenu,
                        onDismissRequest = { showLanguageMenu = false },
                        containerColor = AuthCardBg
                    ) {
                        listOf(
                            AppLanguage.AR to "العربية (AR)",
                            AppLanguage.FR to "Français (FR)",
                            AppLanguage.EN to "English (EN)"
                        ).forEach { (lang, label) ->
                            val isSelected = selectedLanguage == lang
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (isSelected) AuthAccentOrange else Color.White,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = AuthAccentOrange,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showLanguageMenu = false
                                    onSelectLanguage(lang)
                                },
                                modifier = Modifier.testTag("auth_lang_option_${lang.code}")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .shadow(
                                elevation = 10.dp,
                                shape = RoundedCornerShape(15.dp),
                                ambientColor = AuthAccentOrange.copy(alpha = 0.25f),
                                spotColor = Color.Black.copy(alpha = 0.6f)
                            )
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0xFF121A26))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_jlsn_icon_fg_1798292690196),
                            contentDescription = strings.appTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = "JLSN TRACK",
                            fontFamily = BarlowCondensedFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            letterSpacing = 1.6.sp,
                            color = Color.White
                        )
                        Text(
                            text = strings.teamBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = StadiumGoldBright
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Main Auth Card (crisp 1dp border, zero blur)
                Surface(
                    color = AuthCardBg.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AuthBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Sign-In / Sign-Up tab selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                0 to updStrings.tabSignIn,
                                1 to updStrings.tabSignUp
                            ).forEach { (idx, label) ->
                                val selected = authMode == idx
                                Surface(
                                    onClick = {
                                        authMode = idx
                                        if (errorCategory != AuthErrorCategory.PROVIDER_DISABLED) {
                                            errorText = null
                                            errorCategory = null
                                        }
                                        infoText = null
                                    },
                                    color = if (selected) StadiumGoldBright.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(
                                            1.dp,
                                            if (selected) StadiumGoldBright.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.10f),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .testTag(if (idx == 0) "auth_tab_signin" else "auth_tab_signup")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) StadiumGoldBright else Color.White,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        if (!errorText.isNullOrBlank()) {
                            val isProviderDisabled = errorCategory == AuthErrorCategory.PROVIDER_DISABLED || highlightGoogleSignIn
                            val isInputError = errorCategory == AuthErrorCategory.INPUT && !isProviderDisabled
                            Surface(
                                color = if (isProviderDisabled) StadiumGold.copy(alpha = 0.16f) else MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isProviderDisabled) Modifier.border(1.dp, StadiumGoldBright.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                        else Modifier
                                    )
                                    .testTag("auth_error_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isProviderDisabled || isInputError) {
                                        Surface(
                                            color = if (isProviderDisabled) StadiumGoldBright.copy(alpha = 0.22f) else MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.testTag(
                                                if (isProviderDisabled) "auth_error_badge_provider_disabled" else "auth_error_badge_input"
                                            )
                                        ) {
                                            Text(
                                                text = if (isProviderDisabled) updStrings.authErrorBadgeProviderDisabled else updStrings.authErrorBadgeInputError,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isProviderDisabled) StadiumGoldBright else MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = errorText!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isProviderDisabled) Color.White else MaterialTheme.colorScheme.onErrorContainer,
                                        textAlign = TextAlign.Center
                                    )
                                    if (isProviderDisabled) {
                                        Button(
                                            onClick = {
                                                isLoading = true
                                                errorText = null
                                                errorCategory = null
                                                highlightGoogleSignIn = false
                                                val credentialManager = runCatching { CredentialManager.create(context) }.getOrNull()
                                                if (credentialManager == null) {
                                                    isLoading = false
                                                    errorCategory = AuthErrorCategory.SYSTEM
                                                    errorText = strings.signInFailed
                                                } else {
                                                    onGoogleSignInClicked(
                                                        context = context,
                                                        credentialManager = credentialManager,
                                                        onAuthSuccess = {
                                                            isLoading = false
                                                            onAuthSuccess(PendingSignupMeta(isGoogleFlow = true))
                                                        },
                                                        onAuthError = { msg ->
                                                            isLoading = false
                                                            errorCategory = AuthErrorCategory.SYSTEM
                                                            errorText = msg.ifBlank { strings.signInFailed }
                                                        },
                                                        scope = scope,
                                                        onAuthCancelled = {
                                                            isLoading = false
                                                            errorCategory = null
                                                            errorText = strings.signInCancelled
                                                        }
                                                    )
                                                }
                                            },
                                            enabled = !isLoading,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StadiumGoldBright,
                                                contentColor = Color(0xFF141821)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("error_inline_google_signin_btn")
                                        ) {
                                            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(strings.signInWithGoogle, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            text = updStrings.authProviderKeepFieldsHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        if (!infoText.isNullOrBlank()) {
                            Surface(
                                color = LaneTeal.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, LaneTeal.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = infoText!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (authMode == 0) {
                            // --- Saved accounts quick-pick (email/Google metadata only; zero passwords stored) ---
                            if (savedAccounts.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_saved_accounts_strip")
                                ) {
                                    items(savedAccounts, key = { it.uid }) { entry ->
                                        Surface(
                                            color = Color(0xFF181B22),
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .border(1.dp, Color(0xFF262A34), RoundedCornerShape(999.dp))
                                                .clickable {
                                                    if (entry.provider == "google") {
                                                        isLoading = true
                                                        errorText = null
                                                        val cm = runCatching { CredentialManager.create(context) }.getOrNull()
                                                        if (cm == null) {
                                                            isLoading = false
                                                            errorText = strings.signInFailed
                                                        } else {
                                                            onGoogleSignInClicked(
                                                                context = context,
                                                                credentialManager = cm,
                                                                onAuthSuccess = {
                                                                    isLoading = false
                                                                    onAuthSuccess(PendingSignupMeta(isGoogleFlow = true))
                                                                },
                                                                onAuthError = { msg ->
                                                                    isLoading = false
                                                                    errorText = msg.ifBlank { strings.signInFailed }
                                                                },
                                                                scope = scope,
                                                                onAuthCancelled = {
                                                                    isLoading = false
                                                                }
                                                            )
                                                        }
                                                    } else if (entry.email.isNotBlank()) {
                                                        signInIdentifier = entry.email
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                com.example.ui.components.AthleteAvatar(
                                                    name = entry.displayName.ifBlank { "J" },
                                                    avatarPreset = entry.avatarPreset,
                                                    size = 22.dp
                                                )
                                                Text(
                                                    text = entry.handle.takeIf { it.isNotBlank() }?.let { "@${it.removePrefix("@")}" }
                                                        ?: entry.displayName.ifBlank { entry.email },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            // --- SIGN IN (email/phone + password with show/hide + Forgot Password ONLY) ---
                            val signInIdError = identifierFormatIssue(signInIdentifier, updStrings)
                            OutlinedTextField(
                                value = signInIdentifier,
                                onValueChange = {
                                    signInIdentifier = it
                                    if (errorCategory == AuthErrorCategory.INPUT) {
                                        errorText = null
                                        errorCategory = null
                                    }
                                },
                                label = { Text(updStrings.emailOrPhoneLabel) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (signInIdentifier.contains("@")) Icons.Filled.Email else Icons.Filled.Person,
                                        contentDescription = null
                                    )
                                },
                                isError = signInIdError != null,
                                supportingText = if (signInIdError != null) {
                                    {
                                        Text(
                                            text = signInIdError,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("signin_identifier_error")
                                        )
                                    }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signin_identifier_input")
                            )

                            OutlinedTextField(
                                value = signInPassword,
                                onValueChange = {
                                    signInPassword = it
                                    if (errorCategory == AuthErrorCategory.INPUT) {
                                        errorText = null
                                        errorCategory = null
                                    }
                                },
                                label = { Text(updStrings.passwordLabel) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { signInPasswordVisible = !signInPasswordVisible },
                                        modifier = Modifier.testTag("signin_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (signInPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (signInPasswordVisible) updStrings.hidePasswordDesc else updStrings.showPasswordDesc
                                        )
                                    }
                                },
                                visualTransformation = if (signInPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signin_password_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        forgotInput = signInIdentifier.trim()
                                        forgotSentNeutral = false
                                        showForgotDialog = true
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("forgot_password_link")
                                ) {
                                    Text(
                                        text = updStrings.forgotPasswordLink,
                                        color = StadiumGoldBright,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val id = signInIdentifier.trim()
                                    if (!isValidEmailOrPhone(id)) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = identifierFormatIssue(id, updStrings) ?: updStrings.authInvalidIdentifier
                                        return@Button
                                    }
                                    if (signInPassword.length < 6) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = updStrings.passwordStrengthWeak
                                        return@Button
                                    }
                                    if (!EmailRegex.matches(id)) {
                                        // Phone auth requires SMS OTP verification on server
                                        forgotInput = id
                                        infoText = ecoStrings.emailLinkStatusHint
                                        return@Button
                                    }
                                    isLoading = true
                                    errorText = null
                                    errorCategory = null
                                    signInWithEmailPassword(
                                        email = id,
                                        password = signInPassword,
                                        scope = scope,
                                        onSuccess = {
                                            isLoading = false
                                            highlightGoogleSignIn = false
                                            errorCategory = null
                                            onAuthSuccess(PendingSignupMeta(isGoogleFlow = false))
                                        },
                                        onError = { code ->
                                            isLoading = false
                                            highlightGoogleSignIn = code == AUTH_ERROR_PROVIDER_DISABLED
                                            errorCategory = when (code) {
                                                AUTH_ERROR_PROVIDER_DISABLED -> AuthErrorCategory.PROVIDER_DISABLED
                                                AUTH_ERROR_INVALID_CREDENTIALS,
                                                AUTH_ERROR_EMAIL_IN_USE,
                                                AUTH_ERROR_WEAK_PASSWORD -> AuthErrorCategory.INPUT
                                                else -> AuthErrorCategory.SYSTEM
                                            }
                                            errorText = when (code) {
                                                AUTH_ERROR_PROVIDER_DISABLED -> updStrings.authEmailProviderDisabledError
                                                AUTH_ERROR_INVALID_CREDENTIALS -> updStrings.authInvalidCredentialsError
                                                AUTH_ERROR_TOO_MANY_REQUESTS -> updStrings.authTooManyRequestsError
                                                AUTH_ERROR_EMAIL_IN_USE -> updStrings.authEmailAlreadyInUseError
                                                AUTH_ERROR_WEAK_PASSWORD -> updStrings.authWeakPasswordError
                                                AUTH_ERROR_NETWORK -> updStrings.authNetworkError
                                                else -> updStrings.authGenericError
                                            }
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("signin_submit_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = updStrings.signInBtn,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = updStrings.authRoleFromServerNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            // --- SIGN UP (Email/Phone toggle + username + password strength + confirm + Terms) ---
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !signUpWithPhone,
                                    onClick = {
                                        signUpWithPhone = false
                                        errorText = null
                                    },
                                    label = { Text(updStrings.useEmailTab) },
                                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = StadiumGold.copy(alpha = 0.25f),
                                        selectedLabelColor = StadiumGoldBright,
                                        labelColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f).testTag("signup_mode_email")
                                )
                                FilterChip(
                                    selected = signUpWithPhone,
                                    onClick = {
                                        signUpWithPhone = true
                                        errorText = null
                                    },
                                    label = { Text(updStrings.usePhoneTab) },
                                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = StadiumGold.copy(alpha = 0.25f),
                                        selectedLabelColor = StadiumGoldBright,
                                        labelColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f).testTag("signup_mode_phone")
                                )
                            }

                            if (!signUpWithPhone) {
                                val signUpEmailError = emailFormatIssue(signUpEmail, updStrings)
                                OutlinedTextField(
                                    value = signUpEmail,
                                    onValueChange = {
                                        signUpEmail = it
                                        if (errorCategory == AuthErrorCategory.INPUT) {
                                            errorText = null
                                            errorCategory = null
                                        }
                                    },
                                    label = { Text(updStrings.emailLabel) },
                                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                                    isError = signUpEmailError != null,
                                    supportingText = if (signUpEmailError != null) {
                                        {
                                            Text(
                                                text = signUpEmailError,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("signup_email_error")
                                            )
                                        }
                                    } else null,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("signup_email_input")
                                )
                            } else {
                                OutlinedTextField(
                                    value = signUpPhone,
                                    onValueChange = {
                                        signUpPhone = it
                                        errorText = null
                                    },
                                    label = { Text(updStrings.phoneLabel) },
                                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth().testTag("signup_phone_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = signUpOtpCode,
                                        onValueChange = { if (it.length <= 6) signUpOtpCode = it.filter(Char::isDigit) },
                                        label = { Text(updStrings.otpCodeLabel) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = fieldColors,
                                        modifier = Modifier.weight(1f).testTag("signup_otp_input")
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            if (!PhoneRegex.matches(signUpPhone.trim())) {
                                                errorText = updStrings.authInvalidIdentifier
                                                return@OutlinedButton
                                            }
                                            signUpOtpSent = true
                                            signUpResendCooldown = 60
                                            infoText = ecoStrings.emailLinkStatusHint
                                        },
                                        enabled = signUpResendCooldown == 0,
                                        modifier = Modifier.height(48.dp).testTag("signup_send_otp_btn")
                                    ) {
                                        Text(
                                            text = if (signUpResendCooldown > 0) {
                                                String.format(updStrings.resendCountdownFormat, signUpResendCooldown)
                                            } else if (signUpOtpSent) {
                                                updStrings.resendNowBtn
                                            } else {
                                                updStrings.sendOtpBtn
                                            },
                                            color = StadiumGoldBright,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = signUpUsername,
                                onValueChange = { raw ->
                                    // Live normalization: remove '@' prefix, strip whitespace, lowercase
                                    signUpUsername = normalizeUsername(raw).take(24)
                                    errorText = null
                                },
                                label = { Text(updStrings.usernameLabel) },
                                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                                trailingIcon = {
                                    when (usernameCheckState) {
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
                                isError = usernameCheckState == UsernameCheckResult.TAKEN ||
                                    usernameCheckState == UsernameCheckResult.INVALID,
                                supportingText = {
                                    val (msg, color) = when (usernameCheckState) {
                                        UsernameCheckResult.IDLE -> authStrings.usernameNormalizedHint to Color.White.copy(alpha = 0.58f)
                                        UsernameCheckResult.CHECKING -> authStrings.usernameChecking to AuthAccentOrange
                                        UsernameCheckResult.AVAILABLE -> String.format(authStrings.usernameAvailableLive, normalizedSignUpUsername) to LaneTeal
                                        UsernameCheckResult.TAKEN -> authStrings.usernameTakenError to HeartRed
                                        UsernameCheckResult.INVALID -> updStrings.usernameInvalidError to HeartRed
                                        UsernameCheckResult.ERROR -> authStrings.usernameCheckError to StadiumGoldBright
                                    }
                                    Text(
                                        text = msg,
                                        color = color,
                                        modifier = Modifier.testTag("signup_username_status")
                                    )
                                },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("signup_username_input")
                            )

                            // Gender selector (populates profile & sports categories)
                            Text(
                                text = authStrings.genderSectionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple(AthleteGender.MALE, authStrings.genderMale, Icons.Filled.Male),
                                    Triple(AthleteGender.FEMALE, authStrings.genderFemale, Icons.Filled.Female)
                                ).forEach { (option, label, icon) ->
                                    val selected = signUpGender == option
                                    Surface(
                                        onClick = { signUpGender = option },
                                        color = if (selected) AuthAccentOrange.copy(alpha = 0.20f) else AuthDarkBg,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .border(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) AuthAccentOrange else AuthBorder,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .testTag("signup_gender_${option.key.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = label,
                                                tint = if (selected) AuthAccentOrange else Color.White.copy(alpha = 0.72f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) Color.White else Color.White.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }

                            // Full Birth Date selector (Day / Month / Year) with automatic sports age-group calculation
                            BirthDateSelectorRow(
                                selectedBirthDateIso = signUpBirthDate,
                                fallbackBirthYear = signUpBirthYear,
                                language = selectedLanguage,
                                onBirthDateChanged = { iso, year, _ ->
                                    signUpBirthDate = iso
                                    signUpBirthYear = year
                                    errorText = null
                                },
                                testTagPrefix = "signup_birth_date"
                            )

                            OutlinedTextField(
                                value = signUpPassword,
                                onValueChange = {
                                    signUpPassword = it
                                    errorText = null
                                },
                                label = { Text(updStrings.passwordLabel) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { signUpPasswordVisible = !signUpPasswordVisible },
                                        modifier = Modifier.testTag("signup_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (signUpPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (signUpPasswordVisible) updStrings.hidePasswordDesc else updStrings.showPasswordDesc
                                        )
                                    }
                                },
                                visualTransformation = if (signUpPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("signup_password_input")
                            )

                            if (signUpPassword.isNotEmpty()) {
                                val score = passwordStrengthScore(signUpPassword)
                                val strengthColor = when (score) {
                                    1 -> HeartRed
                                    2 -> AuthAccentOrange
                                    else -> LaneTeal
                                }
                                val strengthLabel = when (score) {
                                    1 -> updStrings.passwordStrengthWeak
                                    2 -> updStrings.passwordStrengthMedium
                                    else -> updStrings.passwordStrengthStrong
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_password_strength_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { score / 3f },
                                        color = strengthColor,
                                        trackColor = AuthBorder,
                                        modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Text(
                                        text = strengthLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = strengthColor
                                    )
                                }
                            }

                            val passwordMismatch = signUpConfirmPassword.isNotEmpty() && signUpConfirmPassword != signUpPassword
                            OutlinedTextField(
                                value = signUpConfirmPassword,
                                onValueChange = {
                                    signUpConfirmPassword = it
                                    errorText = null
                                },
                                label = { Text(updStrings.confirmPasswordLabel) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                visualTransformation = if (signUpPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                isError = passwordMismatch,
                                supportingText = if (passwordMismatch) {
                                    {
                                        Text(
                                            text = updStrings.passwordMismatchError,
                                            color = HeartRed,
                                            modifier = Modifier.testTag("signup_password_mismatch_error")
                                        )
                                    }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("signup_confirm_password_input")
                            )

                            // Mandatory Terms of Use & Privacy Policy Checkbox + link to modal
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AuthDarkBg.copy(alpha = 0.7f))
                                    .border(
                                        width = 1.dp,
                                        color = if (termsAgreed) LaneTeal.copy(alpha = 0.55f) else AuthBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = termsAgreed,
                                    onCheckedChange = {
                                        termsAgreed = it
                                        if (it) errorText = null
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = AuthAccentOrange,
                                        uncheckedColor = Color.White.copy(alpha = 0.65f),
                                        checkmarkColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("auth_terms_checkbox")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = authStrings.termsAndPrivacyCheckbox,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.clickable { termsAgreed = !termsAgreed }
                                    )
                                    TextButton(
                                        onClick = { showTermsDialog = true },
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                        modifier = Modifier.testTag("auth_terms_review_btn")
                                    ) {
                                        Text(
                                            text = authStrings.termsAndPrivacyLink,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AuthAccentOrange
                                        )
                                    }
                                }
                            }

                            // Optional checkbox: Request to join the team as an athlete (starts as member)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { requestJoinAsAthlete = !requestJoinAsAthlete }
                                    .testTag("signup_join_as_athlete_row")
                            ) {
                                androidx.compose.material3.Checkbox(
                                    checked = requestJoinAsAthlete,
                                    onCheckedChange = { requestJoinAsAthlete = it },
                                    modifier = Modifier.testTag("signup_join_as_athlete_checkbox")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rbacStrings.joinAsAthleteToggle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = rbacStrings.joinAsAthleteHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.68f)
                                    )
                                }
                            }

                            // Optional referral code field (reward released only after server/transaction verification)
                            val refTrimmed = signUpReferralCode.trim().uppercase()
                            val refInvalid = refTrimmed.isNotEmpty() && !com.example.data.isValidReferralCodeFormat(refTrimmed)
                            OutlinedTextField(
                                value = signUpReferralCode,
                                onValueChange = {
                                    signUpReferralCode = it.uppercase().take(20)
                                    errorText = null
                                },
                                label = { Text(svStrings.referralSignupFieldLabel) },
                                placeholder = { Text(svStrings.referralSignupHint) },
                                isError = refInvalid,
                                supportingText = if (refInvalid) {
                                    { Text(svStrings.referralFormatError, color = MaterialTheme.colorScheme.error) }
                                } else null,
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("signup_referral_code_input")
                            )

                            Text(
                                text = updStrings.authDefaultRoleHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )

                            val canSubmitSignUp = !isLoading &&
                                termsAgreed &&
                                usernameCheckState != UsernameCheckResult.CHECKING &&
                                usernameCheckState != UsernameCheckResult.TAKEN &&
                                usernameCheckState != UsernameCheckResult.INVALID

                            Button(
                                onClick = {
                                    if (!termsAgreed) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = finalStrings.termsMustAcceptError
                                        return@Button
                                    }
                                    if (!isValidNormalizedUsername(normalizedSignUpUsername)) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = updStrings.usernameInvalidError
                                        return@Button
                                    }
                                    if (usernameCheckState == UsernameCheckResult.TAKEN) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = authStrings.usernameTakenError
                                        return@Button
                                    }
                                    if (signUpGender == null) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = when (selectedLanguage) {
                                            AppLanguage.AR -> "يرجى اختيار الجنس لإكمال التسجيل"
                                            AppLanguage.FR -> "Veuillez sélectionner votre sexe"
                                            AppLanguage.EN -> "Please select your gender to continue"
                                        }
                                        return@Button
                                    }
                                    if (signUpBirthDate.isNullOrBlank() || (signUpBirthYear != null && !isValidBirthYear(signUpBirthYear))) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = when (selectedLanguage) {
                                            AppLanguage.AR -> "يرجى اختيار تاريخ الميلاد الكامل (اليوم/الشهر/السنة)"
                                            AppLanguage.FR -> "Veuillez choisir votre date de naissance complète"
                                            AppLanguage.EN -> "Please select your full date of birth"
                                        }
                                        return@Button
                                    }
                                    if (signUpPassword.length < 6) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = updStrings.passwordStrengthWeak
                                        return@Button
                                    }
                                    if (signUpConfirmPassword != signUpPassword) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = updStrings.passwordMismatchError
                                        return@Button
                                    }
                                    if (signUpWithPhone) {
                                        if (!PhoneRegex.matches(signUpPhone.trim())) {
                                            errorCategory = AuthErrorCategory.INPUT
                                            errorText = updStrings.authInvalidIdentifier
                                            return@Button
                                        }
                                        if (signUpOtpCode.length < 6) {
                                            errorCategory = AuthErrorCategory.INPUT
                                            errorText = updStrings.otpCodeLabel
                                            return@Button
                                        }
                                        infoText = ecoStrings.emailLinkStatusHint
                                        return@Button
                                    }
                                    if (!EmailRegex.matches(signUpEmail.trim())) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = emailFormatIssue(signUpEmail, updStrings) ?: updStrings.authInvalidIdentifier
                                        return@Button
                                    }
                                    if (signUpReferralCode.trim().isNotEmpty() && !com.example.data.isValidReferralCodeFormat(signUpReferralCode)) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = svStrings.referralFormatError
                                        return@Button
                                    }
                                    // Security: New accounts are strictly provisioned with MEMBER role & 0 JL server-side;
                                    // username is atomically reserved via Firestore Transaction in UsernameRegistry.
                                    isLoading = true
                                    errorText = null
                                    errorCategory = null
                                    createAccountWithEmailPassword(
                                        email = signUpEmail.trim(),
                                        password = signUpPassword,
                                        scope = scope,
                                        onSuccess = {
                                            isLoading = false
                                            highlightGoogleSignIn = false
                                            errorCategory = null
                                            infoText = updStrings.authVerifyLinkSent
                                            if (signUpReferralCode.trim().isNotEmpty()) {
                                                onReferralCodeSubmitted(signUpReferralCode.trim().uppercase())
                                            }
                                            onAuthSuccess(
                                                PendingSignupMeta(
                                                    rawUsername = normalizedSignUpUsername,
                                                    gender = signUpGender,
                                                    birthDate = signUpBirthDate,
                                                    birthYear = signUpBirthYear?.takeIf { isValidBirthYear(it) },
                                                    requestJoinAsAthlete = requestJoinAsAthlete,
                                                    isGoogleFlow = false
                                                )
                                            )
                                        },
                                        onError = { code ->
                                            isLoading = false
                                            highlightGoogleSignIn = code == AUTH_ERROR_PROVIDER_DISABLED
                                            errorCategory = when (code) {
                                                AUTH_ERROR_PROVIDER_DISABLED -> AuthErrorCategory.PROVIDER_DISABLED
                                                AUTH_ERROR_INVALID_CREDENTIALS,
                                                AUTH_ERROR_EMAIL_IN_USE,
                                                AUTH_ERROR_WEAK_PASSWORD -> AuthErrorCategory.INPUT
                                                else -> AuthErrorCategory.SYSTEM
                                            }
                                            errorText = when (code) {
                                                AUTH_ERROR_PROVIDER_DISABLED -> updStrings.authEmailProviderDisabledError
                                                AUTH_ERROR_INVALID_CREDENTIALS -> updStrings.authInvalidCredentialsError
                                                AUTH_ERROR_TOO_MANY_REQUESTS -> updStrings.authTooManyRequestsError
                                                AUTH_ERROR_EMAIL_IN_USE -> updStrings.authEmailAlreadyInUseError
                                                AUTH_ERROR_WEAK_PASSWORD -> updStrings.authWeakPasswordError
                                                AUTH_ERROR_NETWORK -> updStrings.authNetworkError
                                                else -> updStrings.authGenericError
                                            }
                                        }
                                    )
                                },
                                enabled = canSubmitSignUp,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AuthAccentOrange,
                                    contentColor = Color.White,
                                    disabledContainerColor = AuthBorder,
                                    disabledContentColor = Color.White.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("signup_submit_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = updStrings.createAccountBtn,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = AuthBorder)

                        // Google Sign-In / Sign-Up button (uses real Credential Manager flow)
                        OutlinedButton(
                            onClick = {
                                isLoading = true
                                errorText = null
                                errorCategory = null
                                highlightGoogleSignIn = false
                                val credentialManager = runCatching { CredentialManager.create(context) }.getOrNull()
                                if (credentialManager == null) {
                                    isLoading = false
                                    errorCategory = AuthErrorCategory.SYSTEM
                                    errorText = strings.signInFailed
                                } else {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isLoading = false
                                            onAuthSuccess(
                                                PendingSignupMeta(
                                                    rawUsername = if (authMode == 1) normalizedSignUpUsername else "",
                                                    gender = if (authMode == 1) signUpGender else null,
                                                    birthDate = if (authMode == 1) signUpBirthDate else null,
                                                    birthYear = if (authMode == 1) signUpBirthYear?.takeIf { isValidBirthYear(it) } else null,
                                                    requestJoinAsAthlete = authMode == 1 && requestJoinAsAthlete,
                                                    isGoogleFlow = true
                                                )
                                            )
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            errorCategory = AuthErrorCategory.SYSTEM
                                            errorText = msg.ifBlank { strings.signInFailed }
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isLoading = false
                                            errorCategory = null
                                            errorText = strings.signInCancelled
                                        }
                                    )
                                }
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(14.dp),
                            border = if (highlightGoogleSignIn) {
                                androidx.compose.foundation.BorderStroke(1.5.dp, AuthAccentOrange)
                            } else {
                                androidx.compose.foundation.BorderStroke(1.dp, AuthBorder)
                            },
                            colors = if (highlightGoogleSignIn) {
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = AuthAccentOrange.copy(alpha = 0.22f)
                                )
                            } else {
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = AuthDarkBg.copy(alpha = 0.72f)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = AuthAccentOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (authMode == 1) authStrings.signUpWithGoogle else strings.signInWithGoogle,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTermsDialog) {
        TermsAndFairPlayDialog(
            strings = finalStrings,
            requireExplicitAccept = false,
            onAccept = {
                termsAgreed = true
                errorText = null
                showTermsDialog = false
            },
            onDismiss = { showTermsDialog = false },
            language = selectedLanguage
        )
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = Color(0xFF141822),
            title = {
                Text(
                    text = updStrings.forgotPasswordTitle,
                    color = StadiumGoldBright,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val forgotInputError = identifierFormatIssue(forgotInput, updStrings)
                    OutlinedTextField(
                        value = forgotInput,
                        onValueChange = { forgotInput = it },
                        label = { Text(updStrings.emailOrPhoneLabel) },
                        isError = forgotInputError != null,
                        supportingText = if (forgotInputError != null) {
                            {
                                Text(
                                    text = forgotInputError,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("forgot_password_input_error")
                                )
                            }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("forgot_password_input")
                    )
                    if (forgotSentNeutral) {
                        // Security-neutral message: never discloses whether account exists
                        Surface(
                            color = LaneTeal.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, LaneTeal.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = updStrings.forgotPasswordNeutralHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = forgotInput.trim()
                        if (!isValidEmailOrPhone(target)) {
                            return@Button
                        }
                        if (EmailRegex.matches(target)) {
                            sendNeutralPasswordReset(
                                email = target,
                                scope = scope,
                                onCompleteNeutral = {
                                    forgotSentNeutral = true
                                    forgotCooldown = 60
                                }
                            )
                        } else {
                            // Neutral phone OTP path
                            forgotSentNeutral = true
                            forgotCooldown = 60
                        }
                    },
                    enabled = forgotCooldown == 0 && isValidEmailOrPhone(forgotInput),
                    modifier = Modifier.testTag("forgot_password_send_btn")
                ) {
                    Text(
                        text = if (forgotCooldown > 0) {
                            String.format(updStrings.resendCountdownFormat, forgotCooldown)
                        } else if (forgotSentNeutral) {
                            updStrings.resendNowBtn
                        } else {
                            updStrings.forgotPasswordSendBtn
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showForgotDialog = false },
                    modifier = Modifier.testTag("forgot_password_close_btn")
                ) {
                    Text(strings.cancel, color = Color.White)
                }
            }
        )
    }
}

