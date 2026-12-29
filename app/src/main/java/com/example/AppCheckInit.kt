package com.example

import android.content.Context
import android.util.Log
import com.daiaa.jlnsapp.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Configures Firebase App Check safely without blocking offline/airplane-mode startup.
 * Call after UI/startup guard or inside a non-crashing try/catch.
 */
fun configureAppCheck(context: Context) {
    try {
        val app = FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()
        val appCheck = FirebaseAppCheck.getInstance(app)

        if (BuildConfig.DEBUG) {
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            Log.d("AppCheckInit", "Installed DebugAppCheckProviderFactory.")
        } else {
            appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
            Log.d("AppCheckInit", "Installed PlayIntegrityAppCheckProviderFactory.")
        }
    } catch (t: Throwable) {
        Log.w("AppCheckInit", "App Check skipped safely: ${t.message}")
    }
}
