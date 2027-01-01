package com.example.agora

import com.example.BuildConfig
import java.net.URI
import java.security.MessageDigest
import kotlin.math.abs

/**
 * Client-side Agora configuration for JLNS Track.
 *
 * Authoritative Token Endpoint:
 * - Cloudflare Worker ONLY: `POST https://jlns-admin.daiaareziouk86.workers.dev/token`
 *   (Do NOT point the Android client at the legacy Express/Render `agora-token-server` `GET /token`.)
 *
 * Security notes:
 * - Only the public Agora App ID and the HTTPS Token Server URL exist in client `BuildConfig`.
 * - Both `AGORA_APP_ID` and `TOKEN_SERVER_URL` are added to `secrets.ignoreList` in
 *   `app/build.gradle.kts` so `.env` / `.env.example` can never silently override them.
 * - `AGORA_APP_CERTIFICATE` MUST NEVER be stored in client code, resources, or `.env.example`.
 * - Every RTC token is minted dynamically server-side per call and never persisted on device.
 */
object AgoraCallConfig {
    val appId: String
        get() = BuildConfig.AGORA_APP_ID.trim()

    val tokenServerUrl: String
        get() = BuildConfig.TOKEN_SERVER_URL.trim().trimEnd('/')

    private val SAFE_CHANNEL_REGEX = Regex("^[a-zA-Z0-9_-]{3,64}$")
    private val PLACEHOLDER_MARKERS = listOf(
        "your-subdomain",
        "your_subdomain",
        "example.com",
        "placeholder",
        "change_me",
        "changeme",
        "localhost",
        "127.0.0.1"
    )

    fun isAppIdConfigured(): Boolean = appId.length >= 16 && !appId.contains("YOUR", ignoreCase = true)

    fun isTokenServerConfigured(): Boolean {
        val raw = tokenServerUrl
        if (raw.isBlank() || !raw.startsWith("https://", ignoreCase = true)) return false
        val lower = raw.lowercase()
        if (PLACEHOLDER_MARKERS.any { lower.contains(it) }) return false
        return try {
            val uri = URI(raw)
            val host = uri.host.orEmpty()
            val path = uri.path.orEmpty().trimEnd('/')
            uri.scheme.equals("https", ignoreCase = true) &&
                host.contains('.') &&
                path.endsWith("/token", ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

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
