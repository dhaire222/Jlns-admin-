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
        "127.0.0.1",
        "0.0.0.0",
        "::1"
    )

    /**
     * Returns a concise, secret-free diagnostic code if `AGORA_APP_ID` is invalid, or `null` when valid.
     */
    fun appIdConfigIssue(): String? {
        val raw = appId
        return when {
            raw.isBlank() -> "APP_ID_EMPTY"
            raw.contains("YOUR", ignoreCase = true) || raw.contains("PLACEHOLDER", ignoreCase = true) -> "APP_ID_PLACEHOLDER"
            raw.length < 16 -> "APP_ID_TOO_SHORT"
            !raw.all { it.isLetterOrDigit() } -> "APP_ID_INVALID_CHARS"
            else -> null
        }
    }

    /**
     * Returns a concise, secret-free diagnostic code if `TOKEN_SERVER_URL` is invalid, or `null` when valid.
     */
    fun tokenServerConfigIssue(): String? {
        val raw = tokenServerUrl
        if (raw.isBlank()) return "URL_EMPTY"
        if (!raw.startsWith("https://", ignoreCase = true)) return "URL_NOT_HTTPS"
        val lower = raw.lowercase()
        if (PLACEHOLDER_MARKERS.any { lower.contains(it) }) return "URL_PLACEHOLDER_OR_LOCAL"
        return try {
            val uri = URI(raw)
            val host = uri.host.orEmpty().lowercase()
            val path = uri.path.orEmpty().trimEnd('/')
            when {
                !uri.scheme.equals("https", ignoreCase = true) -> "URL_NOT_HTTPS"
                host.isBlank() || !host.contains('.') -> "URL_MISSING_HOST"
                host.endsWith(".local") -> "URL_PLACEHOLDER_OR_LOCAL"
                !path.endsWith("/token", ignoreCase = true) -> "URL_MISSING_TOKEN_PATH"
                else -> null
            }
        } catch (_: Exception) {
            "URL_INVALID_SYNTAX"
        }
    }

    /**
     * Safe one-line diagnostic summary for Logcat and error cards.
     * Never exposes tokens, certificates, headers, query parameters, or secrets.
     */
    fun configDiagnosticSummary(): String {
        val appIdStatus = appIdConfigIssue() ?: "OK"
        val serverIssue = tokenServerConfigIssue()
        val serverStatus = serverIssue ?: "OK"
        val safeHost = runCatching { URI(tokenServerUrl).host.orEmpty() }
            .getOrDefault("")
            .takeIf { it.isNotBlank() }
            ?: "<none>"
        return "appId=$appIdStatus | tokenServer=$serverStatus | host=$safeHost"
    }

    /**
     * Derives the Cloudflare Worker `GET /health` URL from `TOKEN_SERVER_URL` when valid.
     */
    fun workerHealthUrl(): String? {
        if (!isTokenServerConfigured()) return null
        return runCatching {
            val uri = URI(tokenServerUrl)
            val host = uri.host.orEmpty()
            val portPart = if (uri.port > 0 && uri.port != 443) ":${uri.port}" else ""
            if (host.isBlank()) null else "https://$host$portPart/health"
        }.getOrNull()
    }

    fun isAppIdConfigured(): Boolean = appIdConfigIssue() == null

    fun isTokenServerConfigured(): Boolean = tokenServerConfigIssue() == null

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
