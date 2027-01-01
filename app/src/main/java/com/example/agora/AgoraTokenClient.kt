package com.example.agora

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AgoraTokenResponse(
    val token: String,
    val expiresInSeconds: Int,
    val channelName: String,
    val uid: Int
)

sealed class TokenFetchResult {
    data class Success(val data: AgoraTokenResponse) : TokenFetchResult()
    data class Failure(val reason: TokenFetchError, val detail: String = "") : TokenFetchResult()
}

enum class TokenFetchError {
    SERVER_NOT_CONFIGURED,
    NOT_AUTHENTICATED,
    ADMIN_BLOCKED,
    NETWORK_ERROR,
    SERVER_ERROR,
    INVALID_RESPONSE
}

/**
 * Fetches dynamic, short-lived (1-hour) Agora AccessToken2 ("007") RTC tokens from the
 * authoritative Cloudflare Worker (`POST BuildConfig.TOKEN_SERVER_URL`) authenticated via
 * Firebase ID Token (`Authorization: Bearer <idToken>`).
 *
 * - Tokens are NEVER stored persistently on disk or cached across calls.
 * - Retries once automatically with a force-refreshed Firebase ID Token on HTTP 401.
 * - Sanitizes server error responses so internal details or secrets are never surfaced in UI.
 */
object AgoraTokenClient {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val DEFAULT_EXPIRES_IN_SECONDS = 3600
    private const val MIN_EXPIRES_IN_SECONDS = 60

    suspend fun fetchRtcToken(
        channelName: String,
        agoraUid: Int,
        role: String = "publisher"
    ): TokenFetchResult = withContext(Dispatchers.IO) {
        if (!AgoraCallConfig.isTokenServerConfigured()) {
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.SERVER_NOT_CONFIGURED,
                "SERVER_NOT_CONFIGURED"
            )
        }

        val cleanChannel = channelName.trim()
        if (cleanChannel.length !in 3..64) {
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.INVALID_RESPONSE,
                "INVALID_CHANNEL_NAME"
            )
        }

        val safeRole = if (role.equals("subscriber", ignoreCase = true)) "subscriber" else "publisher"
        val currentUser = FirebaseAuth.getInstance().currentUser
            ?: return@withContext TokenFetchResult.Failure(
                TokenFetchError.NOT_AUTHENTICATED,
                "NOT_AUTHENTICATED"
            )

        val firstToken = fetchIdToken(currentUser, forceRefresh = false)
            ?: return@withContext TokenFetchResult.Failure(
                TokenFetchError.NOT_AUTHENTICATED,
                "TOKEN_UNAVAILABLE"
            )

        val firstAttempt = executeTokenRequest(
            endpointUrl = AgoraCallConfig.tokenServerUrl,
            idToken = firstToken,
            channelName = cleanChannel,
            agoraUid = agoraUid.coerceAtLeast(1),
            role = safeRole
        )

        // Retry once with a force-refreshed Firebase ID Token if the cached token expired (HTTP 401).
        if (firstAttempt is TokenFetchResult.Failure && firstAttempt.reason == TokenFetchError.NOT_AUTHENTICATED) {
            val refreshedToken = fetchIdToken(currentUser, forceRefresh = true)
            if (!refreshedToken.isNullOrBlank() && refreshedToken != firstToken) {
                return@withContext executeTokenRequest(
                    endpointUrl = AgoraCallConfig.tokenServerUrl,
                    idToken = refreshedToken,
                    channelName = cleanChannel,
                    agoraUid = agoraUid.coerceAtLeast(1),
                    role = safeRole
                )
            }
        }

        firstAttempt
    }

    private suspend fun fetchIdToken(
        user: com.google.firebase.auth.FirebaseUser,
        forceRefresh: Boolean
    ): String? = try {
        user.getIdToken(forceRefresh).await().token?.trim()?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    private fun executeTokenRequest(
        endpointUrl: String,
        idToken: String,
        channelName: String,
        agoraUid: Int,
        role: String
    ): TokenFetchResult {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = URL(endpointUrl)
            conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $idToken")
            }

            val body = JSONObject().apply {
                put("channelName", channelName)
                put("uid", agoraUid)
                put("role", role)
            }.toString()

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            when (code) {
                401 -> TokenFetchResult.Failure(
                    TokenFetchError.NOT_AUTHENTICATED,
                    extractSafeErrorCode(responseText, "HTTP_401")
                )
                403 -> TokenFetchResult.Failure(
                    TokenFetchError.ADMIN_BLOCKED,
                    extractSafeErrorCode(responseText, "HTTP_403")
                )
                400, 404, 405 -> TokenFetchResult.Failure(
                    TokenFetchError.INVALID_RESPONSE,
                    "HTTP_$code"
                )
                in 200..299 -> parseSuccessResponse(responseText, channelName, agoraUid)
                else -> TokenFetchResult.Failure(
                    TokenFetchError.SERVER_ERROR,
                    "HTTP_$code"
                )
            }
        } catch (_: IOException) {
            TokenFetchResult.Failure(TokenFetchError.NETWORK_ERROR, "NETWORK_ERROR")
        } catch (_: Exception) {
            TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, "INVALID_RESPONSE")
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseSuccessResponse(
        responseText: String,
        expectedChannel: String,
        expectedUid: Int
    ): TokenFetchResult {
        if (responseText.isBlank()) {
            return TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, "EMPTY_BODY")
        }
        val json = try {
            JSONObject(responseText)
        } catch (_: Exception) {
            return TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, "NON_JSON_RESPONSE")
        }
        val token = json.optString("token", "").trim()
        if (token.isBlank()) {
            return TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, "EMPTY_TOKEN")
        }
        val rawExpires = json.optInt("expiresIn", DEFAULT_EXPIRES_IN_SECONDS)
        val safeExpires = if (rawExpires < MIN_EXPIRES_IN_SECONDS) DEFAULT_EXPIRES_IN_SECONDS else rawExpires
        val returnedChannel = json.optString("channelName", expectedChannel).trim().ifBlank { expectedChannel }
        val returnedUid = json.optInt("uid", expectedUid).let { if (it <= 0) expectedUid else it }
        return TokenFetchResult.Success(
            AgoraTokenResponse(
                token = token,
                expiresInSeconds = safeExpires,
                channelName = returnedChannel,
                uid = returnedUid
            )
        )
    }

    private fun extractSafeErrorCode(rawBody: String, fallback: String): String {
        val parsed = try {
            JSONObject(rawBody).optString("error", "").trim()
        } catch (_: Exception) {
            ""
        }
        val clean = parsed.substringBefore(":").trim().filter { it.isLetterOrDigit() || it == '_' }.take(40)
        return clean.ifBlank { fallback }
    }
}
