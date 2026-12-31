package com.example.agora

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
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
 * Fetches short-lived (1-hour) Agora AccessToken2 ("007") tokens from the external HTTPS
 * token server (Cloudflare Worker or equivalent), authenticated with the caller's Firebase ID Token.
 */
object AgoraTokenClient {
    suspend fun fetchRtcToken(
        channelName: String,
        agoraUid: Int,
        role: String = "publisher"
    ): TokenFetchResult = withContext(Dispatchers.IO) {
        if (!AgoraCallConfig.isTokenServerConfigured()) {
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.SERVER_NOT_CONFIGURED,
                "TOKEN_SERVER_URL is not configured yet."
            )
        }

        val currentUser = FirebaseAuth.getInstance().currentUser
            ?: return@withContext TokenFetchResult.Failure(
                TokenFetchError.NOT_AUTHENTICATED,
                "Missing signed-in Firebase user."
            )

        val idToken = try {
            currentUser.getIdToken(false).await().token.orEmpty()
        } catch (e: Exception) {
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.NOT_AUTHENTICATED,
                e.localizedMessage.orEmpty()
            )
        }
        if (idToken.isBlank()) {
            return@withContext TokenFetchResult.Failure(
                TokenFetchError.NOT_AUTHENTICATED,
                "Empty Firebase ID token."
            )
        }

        var conn: HttpURLConnection? = null
        try {
            val endpoint = URL(AgoraCallConfig.tokenServerUrl)
            conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 12_000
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

            if (code == 401) {
                return@withContext TokenFetchResult.Failure(TokenFetchError.NOT_AUTHENTICATED, responseText)
            }
            if (code == 403) {
                return@withContext TokenFetchResult.Failure(TokenFetchError.ADMIN_BLOCKED, responseText)
            }
            if (code !in 200..299) {
                return@withContext TokenFetchResult.Failure(TokenFetchError.SERVER_ERROR, "HTTP $code")
            }

            val json = JSONObject(responseText)
            val token = json.optString("token", "").trim()
            val expiresIn = json.optInt("expiresIn", 3600)
            if (token.isBlank()) {
                return@withContext TokenFetchResult.Failure(
                    TokenFetchError.INVALID_RESPONSE,
                    "Empty token returned."
                )
            }
            TokenFetchResult.Success(
                AgoraTokenResponse(
                    token = token,
                    expiresInSeconds = expiresIn,
                    channelName = channelName,
                    uid = agoraUid
                )
            )
        } catch (e: java.io.IOException) {
            TokenFetchResult.Failure(TokenFetchError.NETWORK_ERROR, e.localizedMessage.orEmpty())
        } catch (e: Exception) {
            TokenFetchResult.Failure(TokenFetchError.INVALID_RESPONSE, e.localizedMessage.orEmpty())
        } finally {
            conn?.disconnect()
        }
    }
}
