package com.example

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Configures Firebase App Check safely without blocking offline/airplane-mode startup.
 */
fun configureAppCheck(context: Context) {
    try {
        val app = FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()
        val appCheck = FirebaseAppCheck.getInstance(app)

        if (BuildConfig.DEBUG) {
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            Log.d("AppCheckInit", "Installed DebugAppCheckProviderFactory.")
        } else {
            val factory = resolvePlayIntegrityFactory()
            if (factory != null) {
                appCheck.installAppCheckProviderFactory(factory)
                Log.d("AppCheckInit", "Installed PlayIntegrityAppCheckProviderFactory.")
            } else {
                Log.w("AppCheckInit", "PlayIntegrityAppCheckProviderFactory not on classpath.")
            }
        }
    } catch (t: Throwable) {
        Log.w("AppCheckInit", "App Check skipped safely: ${t.message}")
    }
}

private fun resolvePlayIntegrityFactory(): AppCheckProviderFactory? {
    return try {
        val clazz = Class.forName(
            "com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory"
        )
        val instance = clazz.getMethod("getInstance").invoke(null)
        instance as? AppCheckProviderFactory
    } catch (_: Throwable) {
        null
    }
}
