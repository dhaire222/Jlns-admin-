package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val EXTRA_DEBUG_TOKEN = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

@Volatile
var lastFirebaseInitError: String? = null
    private set

private fun hasValidFirebaseOptions(app: FirebaseApp): Boolean {
    return try {
        val opts = app.options
        val apiKey = opts.apiKey
        val appId = opts.applicationId
        val projectId = opts.projectId.orEmpty()
        apiKey.isNotBlank() &&
            appId.isNotBlank() &&
            projectId.isNotBlank() &&
            !apiKey.startsWith("YOUR_", ignoreCase = true) &&
            !appId.startsWith("YOUR_", ignoreCase = true) &&
            !projectId.startsWith("YOUR_", ignoreCase = true)
    } catch (_: Throwable) {
        false
    }
}

/**
 * Ensures the default FirebaseApp is initialized and has valid configuration
 * before any Firebase SDK call. Never throws on missing/mismatched google-services.json.
 */
fun ensureFirebaseInitialized(context: Context): Boolean {
    val appContext = try {
        context.applicationContext ?: context
    } catch (_: Throwable) {
        context
    }
    return try {
        val existing = FirebaseApp.getApps(appContext).firstOrNull {
            it.name == FirebaseApp.DEFAULT_APP_NAME
        }
        val app = existing ?: FirebaseApp.initializeApp(appContext)
        if (app == null) {
            lastFirebaseInitError = "Missing or invalid google-services.json configuration."
            Log.e(TAG, lastFirebaseInitError!!)
            return false
        }
        if (!hasValidFirebaseOptions(app)) {
            lastFirebaseInitError = "Firebase configuration is incomplete or contains placeholder values."
            Log.e(TAG, lastFirebaseInitError!!)
            return false
        }
        lastFirebaseInitError = null
        true
    } catch (t: Throwable) {
        lastFirebaseInitError = t.localizedMessage?.take(160) ?: t::class.java.simpleName
        Log.e(TAG, "Firebase initialization failed safely: ${t.message}", t)
        false
    }
}

/**
 * Installs Firebase App Check safely using Debug provider in DEBUG builds
 * and reCAPTCHA provider in RELEASE builds (matching app/build.gradle.kts).
 */
fun configureAppCheck(context: Context, intent: Intent? = null) {
    try {
        if (!ensureFirebaseInitialized(context)) return
        val appContext = context.applicationContext ?: context
        val app = FirebaseApp.getInstance()
        val appCheck = FirebaseAppCheck.getInstance(app)

        if (BuildConfig.DEBUG) {
            val debugToken = try {
                intent?.getStringExtra(EXTRA_DEBUG_TOKEN)?.trim().orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (debugToken.isNotEmpty()) {
                appContext
                    .getSharedPreferences("$DEBUG_STORE_PREFIX${app.persistenceKey}", Context.MODE_PRIVATE)
                    .edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
            }
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            Log.d(TAG, "Installed DebugAppCheckProviderFactory.")
        } else {
            val siteKey = try {
                appContext.getString(R.string.recaptcha_site_key).trim()
            } catch (_: Throwable) {
                ""
            }
            if (siteKey.isNotBlank()) {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "Installed RecaptchaAppCheckProviderFactory.")
            } else {
                Log.w(TAG, "recaptcha_site_key is empty; skipping App Check installation.")
            }
        }
    } catch (t: Throwable) {
        Log.w(TAG, "App Check skipped safely: ${t.message}", t)
    }
}
