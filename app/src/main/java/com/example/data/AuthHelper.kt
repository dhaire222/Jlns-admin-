package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    if (clientId.isBlank() || clientId == "YOUR_WEB_CLIENT_ID") {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    if (clientId.isBlank() || clientId == "YOUR_WEB_CLIENT_ID") {
        onAuthError("Google Sign-In configuration missing: invalid default_web_client_id")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

const val AUTH_ERROR_PROVIDER_DISABLED = "ERROR_OPERATION_NOT_ALLOWED"
const val AUTH_ERROR_INVALID_CREDENTIALS = "ERROR_INVALID_CREDENTIAL"
const val AUTH_ERROR_TOO_MANY_REQUESTS = "ERROR_TOO_MANY_REQUESTS"
const val AUTH_ERROR_EMAIL_IN_USE = "ERROR_EMAIL_ALREADY_IN_USE"
const val AUTH_ERROR_WEAK_PASSWORD = "ERROR_WEAK_PASSWORD"
const val AUTH_ERROR_NETWORK = "ERROR_NETWORK_REQUEST_FAILED"

private fun mapFirebaseAuthError(e: Exception): String {
    if (e is FirebaseNetworkException) return AUTH_ERROR_NETWORK
    val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val msg = e.message.orEmpty()
    return when {
        code == "ERROR_OPERATION_NOT_ALLOWED" ||
            msg.contains("operation is not allowed", ignoreCase = true) ||
            msg.contains("provider is disabled", ignoreCase = true) -> AUTH_ERROR_PROVIDER_DISABLED
        code == "ERROR_TOO_MANY_REQUESTS" ||
            msg.contains("too many requests", ignoreCase = true) ||
            msg.contains("unusual activity", ignoreCase = true) -> AUTH_ERROR_TOO_MANY_REQUESTS
        code == "ERROR_INVALID_CREDENTIAL" ||
            code == "ERROR_WRONG_PASSWORD" ||
            code == "ERROR_USER_NOT_FOUND" ||
            code == "ERROR_INVALID_EMAIL" -> AUTH_ERROR_INVALID_CREDENTIALS
        code == "ERROR_EMAIL_ALREADY_IN_USE" -> AUTH_ERROR_EMAIL_IN_USE
        code == "ERROR_WEAK_PASSWORD" -> AUTH_ERROR_WEAK_PASSWORD
        code == "ERROR_NETWORK_REQUEST_FAILED" -> AUTH_ERROR_NETWORK
        else -> ""
    }
}

/**
 * Email/Password sign-in via Firebase Auth.
 * Actual role is NEVER picked on the client; it is read strictly from server (`roles/{uid}`).
 */
fun signInWithEmailPassword(
    email: String,
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(email.trim(), password).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email sign-in failed: ${(e as? FirebaseAuthException)?.errorCode ?: e.javaClass.simpleName}")
            onError(mapFirebaseAuthError(e))
        }
    }
}

/**
 * Creates a new Firebase Auth account and sends email verification.
 * New accounts ALWAYS receive default role `MEMBER` (Athlete) and 0 JL server-side.
 */
fun createAccountWithEmailPassword(
    email: String,
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    scope.launch {
        try {
            val result = Firebase.auth.createUserWithEmailAndPassword(email.trim(), password).await()
            runCatching { result.user?.sendEmailVerification()?.await() }
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Account creation failed: ${(e as? FirebaseAuthException)?.errorCode ?: e.javaClass.simpleName}")
            onError(mapFirebaseAuthError(e))
        }
    }
}

/**
 * Sends a Firebase Auth password reset link with security-neutral completion
 * (never discloses whether an account exists for the supplied email).
 */
fun sendNeutralPasswordReset(
    email: String,
    scope: CoroutineScope,
    onCompleteNeutral: () -> Unit
) {
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(email.trim()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Password reset neutral path: ${(e as? FirebaseAuthException)?.errorCode ?: e.javaClass.simpleName}")
        } finally {
            onCompleteNeutral()
        }
    }
}

