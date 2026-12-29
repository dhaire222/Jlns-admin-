package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

/**
 * Configures Firebase App Check before any Firebase AI Logic or Firestore call.
 *
 * Call this as the FIRST statement in MainActivity.onCreate() after super.onCreate(savedInstanceState).
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    val app = FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()
    val appCheck = FirebaseAppCheck.getInstance(app)

    if (BuildConfig.DEBUG) {
        val debugToken = intent?.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
        if (!debugToken.isNullOrBlank()) {
            val prefsName = "com.google.firebase.appcheck.debug.store.${app.persistenceKey}"
            val saved = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                .edit()
                .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", debugToken.trim())
                .commit() // MUST be synchronous commit(), never apply()
            if (!saved) {
                Log.w("AppCheckInit", "Failed to persist App Check debug secret synchronously.")
            }
        }
        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        Log.d("AppCheckInit", "Installed DebugAppCheckProviderFactory.")
    } else {
        val resId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
        val siteKey = if (resId != 0) context.getString(resId).trim() else ""
        if (siteKey.isNotEmpty()) {
            appCheck.installAppCheckProviderFactory(RecaptchaAppCheckProviderFactory.getInstance(siteKey))
            Log.d("AppCheckInit", "Installed RecaptchaAppCheckProviderFactory.")
        } else {
            Log.e("AppCheckInit", "Missing recaptcha_site_key resource in release build.")
        }
    }
}
