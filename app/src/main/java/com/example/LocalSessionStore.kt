package com.example

import android.content.Context
import android.content.SharedPreferences

class LocalSessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("jlns_local_session", Context.MODE_PRIVATE)

    fun saveUserProfile(
        uid: String,
        email: String,
        language: String,
        lastSyncEpochMs: Long
    ) {
        prefs.edit()
            .putString("uid", uid)
            .putString("email", email)
            .putString("language", language)
            .putLong("last_sync_ms", lastSyncEpochMs)
            .apply()
    }

    fun getUid(): String = prefs.getString("uid", "").orEmpty()
    fun getEmail(): String = prefs.getString("email", "").orEmpty()
    fun getLanguage(): String = prefs.getString("language", "ar").orEmpty()
    fun getLastSyncMs(): Long = prefs.getLong("last_sync_ms", 0L)

    fun clear() {
        prefs.edit().clear().apply()
    }
}
