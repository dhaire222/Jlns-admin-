package com.example.agora

import com.example.BuildConfig
import java.security.MessageDigest
import kotlin.math.abs

/**
 * Client-side Agora configuration for JLNS Track.
 *
 * Security notes:
 * - Only the public Agora App ID and the HTTPS Token Server URL exist in client BuildConfig.
 * - AGORA_APP_CERTIFICATE MUST NEVER be stored in client code, resources, or .env.example.
 * - All tokens are minted server-side (see /agora-token-worker/worker.ts or functions/src/index.ts).
 */
object AgoraCallConfig {
    val appId: String
        get() = BuildConfig.AGORA_APP_ID.trim()

    val tokenServerUrl: String
        get() = BuildConfig.TOKEN_SERVER_URL.trim()

    private val SAFE_CHANNEL_REGEX = Regex("^[a-zA-Z0-9_-]{3,64}$")

    fun isAppIdConfigured(): Boolean = appId.length >= 16

    fun isTokenServerConfigured(): Boolean =
        tokenServerUrl.startsWith("https://") &&
            !tokenServerUrl.contains("YOUR-SUBDOMAIN", ignoreCase = true)

    /**
     * Converts a Firebase Auth UID into a deterministic positive 31-bit Agora integer UID.
     */
    fun agoraUidFor(firebaseUid: String): Int {
        if (firebaseUid.isBlank()) return 1
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(firebaseUid.trim().toByteArray(Charsets.UTF_8))
        val raw = ((digest[0].toInt() and 0x7F) shl 24) or
            ((digest[1].toInt() and 0xFF) shl 16) or
            ((digest[2].toInt() and 0xFF) shl 8) or
            (digest[3].toInt() and 0xFF)
        return abs(raw).coerceAtLeast(1)
    }

    /**
     * Builds a deterministic, regex-safe Agora channel name (3..64 chars).
     */
    fun buildChannelName(scope: String, rawId: String): String {
        val cleanScope = scope.lowercase().filter { it.isLetterOrDigit() }.take(8).ifBlank { "call" }
        val hash = MessageDigest.getInstance("SHA-256")
            .digest("${cleanScope}:${rawId.trim()}".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        val candidate = "jlsn_${cleanScope}_$hash"
        return if (SAFE_CHANNEL_REGEX.matches(candidate)) candidate else "jlsn_call_${hash.take(20)}"
    }
}
