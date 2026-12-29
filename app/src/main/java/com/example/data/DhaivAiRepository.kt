package com.example.data

import android.util.Log
import com.example.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

/**
 * Result produced by the `dhaiv` assistant inside `jlns-admin`.
 * Advisory only: NEVER executes moderation, suspension, JL grants/deducts,
 * plan changes, or economy freeze automatically.
 */
data class DhaivAnalysisResult(
    val summary: String,
    val recommendedSuspension: String,
    val replyDraft: String,
    val modelUsed: String = "",
    val actionTag: String = "DHAIV_ANALYSIS"
)

/**
 * Single AI boundary interface for `dhaiv`.
 *
 * SECURITY:
 *  - Access in UI is strictly restricted to exclusive `jlns-admin` (daiaareziouk86@gmail.com).
 *  - Never embed API keys or invoke direct Gemini REST endpoints.
 *  - All calls go through Firebase AI Logic (`Firebase.ai`) protected by App Check.
 *  - Results are strictly advisory; final execution stays exclusively with `jlns-admin`.
 */
interface DhaivAiRepository {
    suspend fun triageReports(
        reports: List<ModerationReport>,
        language: AppLanguage
    ): DhaivAnalysisResult

    suspend fun inspectVerifications(
        requests: List<VerificationRequest>,
        language: AppLanguage
    ): DhaivAnalysisResult

    suspend fun dailyAdminBrief(
        membersCount: Int,
        openReports: Int,
        pendingVerifications: Int,
        economyFrozen: Boolean,
        language: AppLanguage
    ): DhaivAnalysisResult
}

class FirebaseAiLogicDhaivRepository : DhaivAiRepository {

    private val responseSchema: Schema = Schema.obj(
        mapOf(
            "summary" to Schema.string("Concise factual summary for jlns-admin."),
            "recommendedSuspension" to Schema.string("Advisory duration suggestion (e.g. warning, 24h, 3d, 7d, or none)."),
            "replyDraft" to Schema.string("Polite advisory message draft for the member/coach.")
        )
    )

    private val systemInstructionContent = content {
        text(
            """
            You are dhaiv, the internal advisory AI assistant exclusively inside the jlns-admin console of JLSN Track (an athletics club social app).
            STRICT RULES:
            1. Advisory ONLY: NEVER claim to have executed any action automatically (no auto-suspension, no JL grant/deduct, no plan edit, no economy freeze). Always state that final execution requires jlns-admin confirmation.
            2. Privacy & Security: Never ask for, reveal, or repeat API keys, passwords, emails, national ID photos, tokens, or sensitive personal data.
            3. Output JSON strictly matching the schema fields: summary, recommendedSuspension, replyDraft.
            4. Keep responses concise, structured, neutral, and in the requested language (Arabic, French, or English).
            """.trimIndent()
        )
    }

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@FirebaseAiLogicDhaivRepository.responseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW // NEVER use MINIMAL with gemini-4-hydrogen
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@FirebaseAiLogicDhaivRepository.responseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    override suspend fun triageReports(
        reports: List<ModerationReport>,
        language: AppLanguage
    ): DhaivAnalysisResult {
        val open = reports.filter { it.status == "OPEN" }
        val sanitizedList = (if (open.isNotEmpty()) open else reports).take(12).joinToString("\n") { r ->
            val preview = r.targetPreview.replace(Regex("[\\r\\n]+"), " ").take(120)
            "- [${r.status}] type=${r.targetType}, reason=${r.reason.take(80)}, excerpt=\"$preview\""
        }.ifBlank { "No reports currently in queue." }

        val prompt = """
            Language: ${languageLabel(language)}.
            Task: Triage and summarize the JLSN Track moderation queue (${open.size} open / ${reports.size} total).
            Note: Member identities are omitted for privacy.
            Reports:
            $sanitizedList
            Provide:
            - summary: prioritized triage summary (urgent items first). Remind that jlns-admin must confirm manually.
            - recommendedSuspension: suggested warning or temporary suspension duration only.
            - replyDraft: professional draft message to the author.
        """.trimIndent()

        return generateWithFailover(prompt = prompt, actionTag = "DHAIV_TRIAGE", language = language)
    }

    override suspend fun inspectVerifications(
        requests: List<VerificationRequest>,
        language: AppLanguage
    ): DhaivAnalysisResult {
        val pending = requests.filter { it.status == "PENDING" || it.status == "REVIEW" }
        val sanitizedList = (if (pending.isNotEmpty()) pending else requests).take(12).joinToString("\n") { req ->
            val hasLicense = if (req.licenseId.isNullOrBlank()) "MISSING_LICENSE" else "HAS_LICENSE"
            "- [${req.status}] role=${req.requestedRole}, $hasLicense, note=\"${req.note.replace(Regex("[\\r\\n]+"), " ").take(100)}\""
        }.ifBlank { "No verification requests in queue." }

        val prompt = """
            Language: ${languageLabel(language)}.
            Task: Check completeness of coach/athlete verification requests (${pending.size} pending / ${requests.size} total).
            Note: Personal IDs/photos/emails are excluded for privacy.
            Requests:
            $sanitizedList
            Provide:
            - summary: completeness findings and what is missing before manual approval.
            - recommendedSuspension: usually "None — completeness review only".
            - replyDraft: polite message requesting missing documents or confirming review.
        """.trimIndent()

        return generateWithFailover(prompt = prompt, actionTag = "DHAIV_VERIFY_CHECK", language = language)
    }

    override suspend fun dailyAdminBrief(
        membersCount: Int,
        openReports: Int,
        pendingVerifications: Int,
        economyFrozen: Boolean,
        language: AppLanguage
    ): DhaivAnalysisResult {
        val prompt = """
            Language: ${languageLabel(language)}.
            Task: Produce a concise daily admin brief for jlns-admin.
            Snapshot:
            - Active members: $membersCount
            - Open moderation reports: $openReports
            - Pending verification requests: $pendingVerifications
            - JL internal economy frozen: $economyFrozen
            Provide:
            - summary: concise operational overview and top 1-2 manual priorities for today.
            - recommendedSuspension: "No automatic action" (note whether moderation needs attention).
            - replyDraft: short daily internal note for jlns-admin team status.
        """.trimIndent()

        return generateWithFailover(prompt = prompt, actionTag = "DHAIV_DAILY_BRIEF", language = language)
    }

    private suspend fun generateWithFailover(
        prompt: String,
        actionTag: String,
        language: AppLanguage
    ): DhaivAnalysisResult {
        currentCoroutineContext().ensureActive()
        val (rawJson, usedModel) = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStreamText(primaryModel, prompt)
            } to PRIMARY_MODEL_NAME
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) {
                throw t
            }
            if (!isTransientAiFailure(t)) {
                Log.e(TAG, "dhaiv primary call failed (non-transient)", t)
                throw t
            }
            Log.w(TAG, "dhaiv primary timed out/transient (${t.javaClass.simpleName}); falling back to $FALLBACK_MODEL_NAME")
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStreamText(fallbackModel, prompt)
            } to FALLBACK_MODEL_NAME
        }

        return parseResult(rawJson = rawJson, modelUsed = usedModel, actionTag = actionTag, language = language)
    }

    private suspend fun collectStreamText(
        model: com.google.firebase.ai.GenerativeModel,
        prompt: String
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(content { text(prompt) }).collect { chunk ->
            currentCoroutineContext().ensureActive()
            chunk.text?.let { sb.append(it) }
        }
        val out = sb.toString().trim()
        if (out.isEmpty()) {
            throw IllegalStateException("Empty response from Firebase AI Logic.")
        }
        return out
    }

    private fun parseResult(
        rawJson: String,
        modelUsed: String,
        actionTag: String,
        language: AppLanguage
    ): DhaivAnalysisResult {
        val cleaned = rawJson
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val obj = JSONObject(cleaned)
            DhaivAnalysisResult(
                summary = obj.optString("summary", cleaned).trim(),
                recommendedSuspension = obj.optString("recommendedSuspension", defaultNoneLabel(language)).trim(),
                replyDraft = obj.optString("replyDraft", "").trim(),
                modelUsed = modelUsed,
                actionTag = actionTag
            )
        } catch (e: Exception) {
            Log.w(TAG, "dhaiv response was non-JSON; presenting raw advisory text", e)
            DhaivAnalysisResult(
                summary = cleaned,
                recommendedSuspension = defaultNoneLabel(language),
                replyDraft = "",
                modelUsed = modelUsed,
                actionTag = actionTag
            )
        }
    }

    private fun isTransientAiFailure(t: Throwable): Boolean {
        if (t is TimeoutCancellationException || t is RequestTimeoutException) return true
        val name = t.javaClass.simpleName
        if (name.contains("QuotaExceeded", ignoreCase = true)) return true
        if (t is ServerException) {
            val msg = t.message.orEmpty()
            return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
                msg.contains("overloaded", ignoreCase = true) ||
                msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
        }
        return false
    }

    private fun languageLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> "Arabic"
        AppLanguage.FR -> "French"
        AppLanguage.EN -> "English"
    }

    private fun defaultNoneLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> "قرار يدوي من jlns-admin"
        AppLanguage.FR -> "Décision manuelle par jlns-admin"
        AppLanguage.EN -> "Manual decision by jlns-admin"
    }

    companion object {
        private const val TAG = "DhaivAI"
        private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
    }
}
