package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.R
import com.example.data.AUTH_ERROR_EMAIL_IN_USE
import com.example.data.AUTH_ERROR_INVALID_CREDENTIALS
import com.example.data.AUTH_ERROR_NETWORK
import com.example.data.AUTH_ERROR_PROVIDER_DISABLED
import com.example.data.AUTH_ERROR_TOO_MANY_REQUESTS
import com.example.data.AUTH_ERROR_WEAK_PASSWORD
import com.example.data.JlsnRole
import com.example.data.attemptAutoSignIn
import com.example.data.createAccountWithEmailPassword
import com.example.data.onGoogleSignInClicked
import com.example.data.sendNeutralPasswordReset
import com.example.data.signInWithEmailPassword
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.UpdatePackageStrings
import com.example.localization.economyStringsFor
import com.example.localization.finalPackageStringsFor
import com.example.localization.updatePackageStringsFor
import com.example.ui.components.LanguageSelectorPills
import com.example.ui.components.TermsAndFairPlayDialog
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.LaneTeal
import com.example.ui.theme.StadiumGold
import com.example.ui.theme.StadiumGoldBright
import com.example.ui.theme.StoryGradientEnd
import com.example.ui.theme.StoryGradientStart
import kotlinx.coroutines.delay

private val EmailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val PhoneRegex = Regex("^\\+?[0-9\\s-]{7,18}$")
private val UsernameRegex = Regex("^[A-Za-z0-9_]{3,24}$")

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
    onAuthSuccess: (requestJoinAsAthlete: Boolean) -> Unit,
    onReferralCodeSubmitted: (String) -> Unit = {},
    onEnterDemoMode: ((JlsnRole) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val ecoStrings = remember(selectedLanguage) { economyStringsFor(selectedLanguage) }
    val finalStrings = remember(selectedLanguage) { finalPackageStringsFor(selectedLanguage) }
    val updStrings = remember(selectedLanguage) { updatePackageStringsFor(selectedLanguage) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var errorCategory by remember { mutableStateOf<AuthErrorCategory?>(null) }
    var infoText by remember { mutableStateOf<String?>(null) }
    var highlightGoogleSignIn by remember { mutableStateOf(false) }

    // Mode: 0 = Sign In, 1 = Sign Up
    var authMode by remember { mutableIntStateOf(0) }

    // Sign-In fields ONLY (no role picker on Sign-In; role read strictly from server)
    var signInIdentifier by remember { mutableStateOf("") }
    var signInPassword by remember { mutableStateOf("") }
    var signInPasswordVisible by remember { mutableStateOf(false) }

    // Sign-Up fields
    var signUpWithPhone by remember { mutableStateOf(false) }
    var signUpEmail by remember { mutableStateOf("") }
    var signUpPhone by remember { mutableStateOf("") }
    var signUpUsername by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var signUpConfirmPassword by remember { mutableStateOf("") }
    var signUpPasswordVisible by remember { mutableStateOf(false) }
    var signUpOtpCode by remember { mutableStateOf("") }
    var signUpOtpSent by remember { mutableStateOf(false) }
    var signUpResendCooldown by remember { mutableIntStateOf(0) }

    // Mandatory Terms & Fair Play agreement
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

    LaunchedEffect(Unit) {
        // Wait for the initial frame to render and sync before starting Credential Manager IPC
        withFrameNanos { }
        delay(500L)
        val credentialManager = runCatching { CredentialManager.create(context) }.getOrNull()
        if (credentialManager != null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { onAuthSuccess(false) },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_stadium_hero_1798292691634)
    } else null

    val heroRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_stadium_hero_1798292691634)
            .size(1080, 1920)
            .crossfade(false)
            .allowRgb565(true)
            .build()
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = StadiumGoldBright,
        unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = StadiumGoldBright,
        unfocusedLabelColor = Color.White.copy(alpha = 0.72f),
        cursorColor = StadiumGoldBright,
        focusedLeadingIconColor = StadiumGoldBright,
        unfocusedLeadingIconColor = Color.White.copy(alpha = 0.65f),
        focusedTrailingIconColor = StadiumGoldBright,
        unfocusedTrailingIconColor = Color.White.copy(alpha = 0.65f),
        focusedContainerColor = Color(0xFF121620).copy(alpha = 0.78f),
        unfocusedContainerColor = Color(0xFF121620).copy(alpha = 0.65f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
    ) {
        AsyncImage(
            model = heroRequest,
            contentDescription = strings.teamBadge,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xFF0A0D14).copy(alpha = 0.72f),
                        0.38f to Color(0xFF0A0D14).copy(alpha = 0.62f),
                        0.70f to Color(0xFF0A0D14).copy(alpha = 0.92f),
                        1.0f to Color(0xFF0A0D14).copy(alpha = 0.99f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                LanguageSelectorPills(
                    selected = selectedLanguage,
                    onSelect = onSelectLanguage,
                    darkBackdrop = true
                )
            }

            Spacer(Modifier.height(14.dp))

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
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(StoryGradientStart, StoryGradientEnd))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DirectionsRun,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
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
                    color = Color(0xFF0E121A).copy(alpha = 0.92f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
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
                                                            onAuthSuccess(false)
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
                                            onAuthSuccess(false)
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

                            val usernameValid = signUpUsername.isNotEmpty() && UsernameRegex.matches(signUpUsername.trim())
                            OutlinedTextField(
                                value = signUpUsername,
                                onValueChange = {
                                    signUpUsername = it
                                    errorText = null
                                },
                                label = { Text(updStrings.usernameLabel) },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                trailingIcon = if (usernameValid) {
                                    { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LaneTeal) }
                                } else null,
                                isError = signUpUsername.isNotEmpty() && !usernameValid,
                                supportingText = {
                                    if (signUpUsername.isNotEmpty()) {
                                        Text(
                                            text = if (usernameValid) updStrings.usernameAvailableHint else updStrings.usernameInvalidError,
                                            color = if (usernameValid) LaneTeal else MaterialTheme.colorScheme.error
                                        )
                                    }
                                },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("signup_username_input")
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
                                    1 -> Color(0xFFFF5A5A)
                                    2 -> StadiumGoldBright
                                    else -> LaneTeal
                                }
                                val strengthLabel = when (score) {
                                    1 -> updStrings.passwordStrengthWeak
                                    2 -> updStrings.passwordStrengthMedium
                                    else -> updStrings.passwordStrengthStrong
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { score / 3f },
                                        color = strengthColor,
                                        trackColor = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Text(
                                        text = strengthLabel,
                                        style = MaterialTheme.typography.labelSmall,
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
                                    { Text(updStrings.passwordMismatchError, color = MaterialTheme.colorScheme.error) }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("signup_confirm_password_input")
                            )

                            // Mandatory Terms & Fair Play Checkbox
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Checkbox(
                                    checked = termsAgreed,
                                    onCheckedChange = {
                                        termsAgreed = it
                                        if (it) errorText = null
                                    },
                                    modifier = Modifier.testTag("auth_terms_checkbox")
                                )
                                TextButton(
                                    onClick = { showTermsDialog = true },
                                    modifier = Modifier.weight(1f).testTag("auth_terms_review_btn")
                                ) {
                                    Text(
                                        text = finalStrings.termsAgreeCheckbox,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StadiumGoldBright,
                                        textAlign = TextAlign.Start
                                    )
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

                            Button(
                                onClick = {
                                    if (!termsAgreed) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = finalStrings.termsMustAcceptError
                                        return@Button
                                    }
                                    if (!UsernameRegex.matches(signUpUsername.trim())) {
                                        errorCategory = AuthErrorCategory.INPUT
                                        errorText = updStrings.usernameInvalidError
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
                                    // Security: New accounts are strictly provisioned with MEMBER (Athlete) role and 0 JL server-side.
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
                                            onAuthSuccess(requestJoinAsAthlete)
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

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                        // Google Sign-In button (uses real Credential Manager flow)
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
                                            onAuthSuccess(false)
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
                                androidx.compose.foundation.BorderStroke(1.5.dp, StadiumGoldBright)
                            } else {
                                androidx.compose.material3.ButtonDefaults.outlinedButtonBorder(enabled = !isLoading)
                            },
                            colors = if (highlightGoogleSignIn) {
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = StadiumGold.copy(alpha = 0.22f)
                                )
                            } else {
                                ButtonDefaults.outlinedButtonColors()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = StadiumGoldBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.signInWithGoogle,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Debug / Preview-only Demo Mode bypass (COMPLETELY hidden & disabled in Release builds)
                if (BuildConfig.DEBUG && onEnterDemoMode != null) {
                    Spacer(Modifier.height(14.dp))
                    var selectedDemoRole by remember { mutableStateOf(JlsnRole.MEMBER) }
                    Surface(
                        color = Color(0xFF141821).copy(alpha = 0.92f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StadiumGold.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                            .testTag("debug_demo_mode_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = ecoStrings.demoModeTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = StadiumGoldBright
                            )
                            Text(
                                text = ecoStrings.demoModeWarning,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center
                            )
                            val roleOptions = listOf(
                                JlsnRole.MEMBER to ecoStrings.demoRoleAthlete,
                                JlsnRole.COACH to ecoStrings.demoRoleCoach,
                                JlsnRole.MODERATOR to ecoStrings.demoRoleModerator,
                                JlsnRole.ADMIN to ecoStrings.demoRoleAdmin
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(roleOptions, key = { it.first.key }) { (role, label) ->
                                    FilterChip(
                                        selected = selectedDemoRole == role,
                                        onClick = { selectedDemoRole = role },
                                        label = { Text(label, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = StadiumGold.copy(alpha = 0.25f),
                                            selectedLabelColor = StadiumGoldBright,
                                            labelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("demo_role_chip_${role.key.lowercase()}")
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { onEnterDemoMode(selectedDemoRole) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("demo_mode_enter_button")
                            ) {
                                Text(
                                    text = ecoStrings.demoModeEnterBtn,
                                    color = StadiumGoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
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
            onDismiss = { showTermsDialog = false }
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

