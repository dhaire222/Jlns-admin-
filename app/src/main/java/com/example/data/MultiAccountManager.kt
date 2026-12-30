package com.example.data

import android.content.Context
import android.content.SharedPreferences
import coil.Coil
import com.example.LocalSessionStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight, password-free metadata entry for locally known accounts on this device.
 * SECURITY: NEVER stores raw passwords, password hashes, ID tokens, or OAuth refresh tokens.
 * Switching accounts always re-authenticates via Firebase Auth / Credential Manager, and
 * every role, plan tier, and JL balance is re-verified from Firestore/server for the active UID.
 */
data class SavedAccountEntry(
    val uid: String,
    val email: String,
    val displayName: String,
    val handle: String,
    val avatarPreset: String = "flame",
    val provider: String = "password", // "google" | "password"
    val lastActiveMs: Long = 0L
)

object MultiAccountCodec {
    private const val MAX_ACCOUNTS = 8

    fun encode(entries: List<SavedAccountEntry>): String {
        val arr = JSONArray()
        entries.take(MAX_ACCOUNTS).forEach { e ->
            if (e.uid.isBlank()) return@forEach
            val obj = JSONObject().apply {
                put("uid", e.uid)
                put("email", e.email.take(120))
                put("displayName", e.displayName.take(60))
                put("handle", e.handle.take(36))
                put("avatarPreset", e.avatarPreset.take(24).ifBlank { "flame" })
                put("provider", if (e.provider == "google") "google" else "password")
                put("lastActiveMs", e.lastActiveMs)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decode(raw: String): List<SavedAccountEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uid = obj.optString("uid").trim()
                    if (uid.isBlank()) continue
                    add(
                        SavedAccountEntry(
                            uid = uid,
                            email = obj.optString("email").trim(),
                            displayName = obj.optString("displayName").trim(),
                            handle = obj.optString("handle").trim(),
                            avatarPreset = obj.optString("avatarPreset").ifBlank { "flame" },
                            provider = if (obj.optString("provider") == "google") "google" else "password",
                            lastActiveMs = obj.optLong("lastActiveMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.lastActiveMs }
        }.getOrDefault(emptyList())
    }
}

class MultiAccountStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("jlns_saved_accounts_v1", Context.MODE_PRIVATE)

    fun listAccounts(): List<SavedAccountEntry> {
        val raw = prefs.getString(KEY_ACCOUNTS_JSON, "").orEmpty()
        return MultiAccountCodec.decode(raw)
    }

    fun recordAccount(entry: SavedAccountEntry): List<SavedAccountEntry> {
        if (entry.uid.isBlank()) return listAccounts()
        val updated = (listOf(entry) + listAccounts().filterNot { it.uid == entry.uid })
            .sortedByDescending { it.lastActiveMs }
            .take(8)
        prefs.edit().putString(KEY_ACCOUNTS_JSON, MultiAccountCodec.encode(updated)).apply()
        return updated
    }

    fun removeAccount(uid: String): List<SavedAccountEntry> {
        val updated = listAccounts().filterNot { it.uid == uid }
        prefs.edit().putString(KEY_ACCOUNTS_JSON, MultiAccountCodec.encode(updated)).apply()
        return updated
    }

    companion object {
        private const val KEY_ACCOUNTS_JSON = "accounts_metadata_json"

        /**
         * Clears ephemeral per-account caches before switching or signing out:
         * - LocalSessionStore (last synced UID/email snapshot)
         * - Coil in-memory bitmap cache (prevents showing prior user's cached avatars/media)
         * Does NOT wipe device-level Sticky State preferences (language, theme, data saver).
         */
        fun clearActiveSessionCaches(context: Context) {
            runCatching { LocalSessionStore(context.applicationContext).clear() }
            runCatching { Coil.imageLoader(context.applicationContext).memoryCache?.clear() }
        }
    }
}
