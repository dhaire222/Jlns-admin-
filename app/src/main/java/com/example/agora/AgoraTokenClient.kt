package com.example.agora

import android.util.Log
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

data class WorkerHealthStatus(
    val reachable: Boolean,
    val ok: Boolean,
    val detail: String
)

object AgoraTokenClient {
    private const val TAG = "AgoraTokenClient"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val HEALTH_TIMEOUT_MS = 4_000
    private const val DEFAULT_EXPIRES_IN_SECONDS = 3600
    private const val MIN_EXPIRES_IN_SECONDS = 60
    private const val TRANSIENT_RETRY_DELAY_MS = 600L

    private fun safeLogWarn(message: String) {
        runCatching { Log.w(TAG, message) }
    }

    suspend fun checkWorkerHealth(): WorkerHealthStatus = withContext(Dispatchers.IO) {
        val healthUrl = AgoraCallConfig.workerHealthUrl()
        if (healthUrl.isNullOrBlank()) {
            val diag = AgoraCallConfig.configDiagnosticSummary()
            safeLogWarn("Worker health skipped: $diag")
            return@withContext WorkerHealthStatus(reachable = false, ok = false, detail = diag)
        }
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(healthUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = HEALTH_TIMEOUT_MS
                readTimeout = HEALTH_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code == 404 || code == 405) {
                val detail = "health_endpoint_missing (HTTP $code)"
                safeLogWarn("Worker health info: $detail")
                return@withContext WorkerHealthStatus(reachable = true, ok = false, detail = detail)
            }

            val parsedJson = runCatching { JSONObject(body) }.getOrNull()
            val trimmedBody = body.trim()
            val ok = when {
                code !in 200..299 -> false
                parsedJson != null -> parsedJson.optBoolean("ok", true)
                trimmedBody.isEmpty() || trimmedBody.equals("ok", ignoreCase = true) -> true
                else -> false
            }
            val status = when {
                ok -> "worker=UP (HTTP $code)"
                code in 200..299 && parsedJson == null -> "worker=NON_JSON (HTTP $code)"
                else -> "worker=DOWN (HTTP $code)"
            }
            if (!ok) safeLogWarn("Worker health check failed: $status")
            WorkerHealthStatus(reachable = code in 200..499, ok = ok, detail = status)
        } catch (e: IOException) {
            val detail = "worker=UNREACHABLE (${e::class.java.simpleName})"
            safeLogWarn("Worker health check failed: $detail")
            WorkerHealthStatus(reachable = false, ok = false, detail = detail)
        } catch (e: Exception) {
            val detail = "worker=ERROR (${e::class.java.simpleName})"
            safeLogWarn("Worker health check failed: $detail")
            WorkerHealthStatus(reachable = false, ok = false, detail = detail)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchRtcToken(
        channelName: String,
        agoraUid: Int,
        role: String = "publisher"
    ): TokenFetchResult = withContext(Dispatchers.IO) {
        val appIdIssue = AgoraCallConfig.appIdConfigIssue()
        val serverIssue = AgoraCallConfig.tokenServerConfigIssue()
        if (appIdIssue != null || serverIssue != null) {
            val diag = AgoraCallConfig.configDiagnosticSummary()
            safeLogWarn("Agora config invalid: $diag")
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.SERVER_NOT_CONFIGURED,
                diag
            )
        }

        val cleanChannel = channelName.trim()
        if (cleanChannel.length !in 3..64) {
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.INVALID_RESPONSE,
                "INVALID_CHANNEL_NAME (${cleanChannel.length})"
            )
        }

        val safeRole = if (role.equals("subscriber", ignoreCase = true)) "subscriber" else "publisher"
        val currentUser = FirebaseAuth.getInstance().currentUser
            ?: return@withContext TokenFetchResult.Failure(
                TokenFetchError.NOT_AUTHENTICATED,
                "FirebaseAuth.currentUser == null"
            )

        var activeToken: String
        val (firstToken, idTokenErr) = fetchIdToken(currentUser, forceRefresh = false)
        if (firstToken.isNullOrBlank()) {
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.NOT_AUTHENTICATED,
                "ID_TOKEN_ERROR: ${idTokenErr ?: "empty"}"
            )
        }
        activeToken = firstToken

        val safeUid = agoraUid.coerceAtLeast(1)
        var lastResult = executeTokenRequest(
            endpointUrl = AgoraCallConfig.tokenServerUrl,
            idToken = activeToken,
            channelName = cleanChannel,
            agoraUid = safeUid,
            role = safeRole
        )

        if (lastResult is TokenFetchResult.Failure && lastResult.reason == TokenFetchError.NOT_AUTHENTICATED) {
            val (refreshedToken, refreshErr) = fetchIdToken(currentUser, forceRefresh = true)
            if (!refreshedToken.isNullOrBlank()) {
                activeToken = refreshedToken
                lastResult = executeTokenRequest(
                    endpointUrl = AgoraCallConfig.tokenServerUrl,
                    idToken = activeToken,
                    channelName = cleanChannel,
                    agoraUid = safeUid,
                    role = safeRole
                )
            } else if (!refreshErr.isNullOrBlank()) {
                return@withContext TokenFetchResult.Failure(
                    TokenFetchError.NOT_AUTHENTICATED,
                    "${lastResult.detail} | refresh=$refreshErr"
                )
            }
        }

        if (lastResult is TokenFetchResult.Failure && isTransientFailure(lastResult)) {
            kotlinx.coroutines.delay(TRANSIENT_RETRY_DELAY_MS)
            lastResult = executeTokenRequest(
                endpointUrl = AgoraCallConfig.tokenServerUrl,
                idToken = activeToken,
                channelName = cleanChannel,
                agoraUid = safeUid,
                role = safeRole
            )
        }

        if (lastResult is TokenFetchResult.Failure) {
            safeLogWarn("Token fetch failed: reason=${lastResult.reason} detail=${lastResult.detail}")
            if (lastResult.reason in setOf(TokenFetchError.NETWORK_ERROR, TokenFetchError.SERVER_ERROR)) {
                val health = checkWorkerHealth()
                val enriched = listOf(lastResult.detail, "diag=${health.detail}")
                    .filter { it.isNotBlank() }
                    .joinToString(" | ")
                lastResult = lastResult.copy(detail = enriched)
            }
        }

        lastResult
    }

    private fun isTransientFailure(failure: TokenFetchResult.Failure): Boolean {
        if (failure.reason == TokenFetchError.NETWORK_ERROR) return true
        return failure.reason == TokenFetchError.SERVER_ERROR &&
            (failure.detail.contains("HTTP 502") ||
                failure.detail.contains("HTTP 503") ||
                failure.detail.contains("HTTP 504") ||
                failure.detail.contains("HTTP 500"))
    }

    private suspend fun fetchIdToken(
        user: com.google.firebase.auth.FirebaseUser,
        forceRefresh: Boolean
    ): Pair<String?, String?> = try {
        val tok = user.getIdToken(forceRefresh).await().token?.trim()?.takeIf { it.isNotBlank() }
        tok to if (tok == null) "EMPTY_ID_TOKEN" else null
    } catch (e: Exception) {
        null to "${e::class.java.simpleName}: ${sanitizeDiagText(e.message.orEmpty(), 80)}"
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
                    extractSafeErrorDetail(responseText, code)
                )
                403 -> TokenFetchResult.Failure(
                    TokenFetchError.ADMIN_BLOCKED,
                    extractSafeErrorDetail(responseText, code)
                )
                400, 404, 405 -> TokenFetchResult.Failure(
                    TokenFetchError.INVALID_RESPONSE,
                    extractSafeErrorDetail(responseText, code)
                )
                in 200..299 -> parseSuccessResponse(responseText, channelName, agoraUid)
                else -> TokenFetchResult.Failure(
                    TokenFetchError.SERVER_ERROR,
                    extractSafeErrorDetail(responseText, code)
                )
            }
        } catch (e: IOException) {
            val reason = sanitizeDiagText(e.message.orEmpty(), 90).ifBlank { e::class.java.simpleName }
            TokenFetchResult.Failure(TokenFetchError.NETWORK_ERROR, "${e::class.java.simpleName}: $reason")
        } catch (e: Exception) {
            val reason = sanitizeDiagText(e.message.orEmpty(), 90).ifBlank { e::class.java.simpleName }
            TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, "${e::class.java.simpleName}: $reason")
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
            return TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, "HTTP 200 • EMPTY_BODY")
        }
        val json = try {
            JSONObject(responseText)
        } catch (_: Exception) {
            return TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, "HTTP 200 • NON_JSON_RESPONSE")
        }
        val token = json.optString("token", "").trim()
        if (token.isBlank()) {
            val serverErr = json.optString("error", "").ifBlank { json.optString("message", "") }.trim().take(80)
            return TokenFetchResult.Failure(
                TokenFetchError.INVALID_RESPONSE,
                if (serverErr.isNotBlank()) "EMPTY_TOKEN ($serverErr)" else "EMPTY_TOKEN"
            )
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

    private fun extractSafeErrorDetail(rawBody: String, statusCode: Int): String {
        val parsed = try {
            val obj = JSONObject(rawBody)
            val err = obj.optString("error", "").trim()
            val msg = obj.optString("message", "").trim()
            when {
                err.isNotBlank() && msg.isNotBlank() && msg != err -> "$err ($msg)"
                err.isNotBlank() -> err
                msg.isNotBlank() -> msg
                else -> ""
            }
        } catch (_: Exception) {
            rawBody.trim().replace(Regex("\\s+"), " ").take(80)
        }
        val sanitized = sanitizeDiagText(parsed, 100)
        return if (sanitized.isNotBlank()) "HTTP $statusCode • $sanitized" else "HTTP $statusCode"
    }

    private fun sanitizeDiagText(raw: String, maxLen: Int): String = raw
        .replace(Regex("Bearer\\s+\\S+", RegexOption.IGNORE_CASE), "Bearer [redacted]")
        .replace(Regex("eyJ[a-zA-Z0-9_-]+\\.[a-zA-Z0-9_-]+\\.[a-zA-Z0-9_-]*"), "[jwt-redacted]")
        .filter { it.isLetterOrDigit() || it in " _-.:/()[]" }
        .trim()
        .take(maxLen)
}
