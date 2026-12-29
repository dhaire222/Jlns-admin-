package com.example.data

import android.util.Log
import com.example.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.RequestTimeoutException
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

/**
 * Advisory-only Firebase AI Logic helper for the shared `dhaiv Voice Room`.
 *
 * SECURITY & PRIVACY GUARANTEES:
 *  - Strictly read-only / advisory: NEVER grants or deducts JL, NEVER restores streaks,
 *    NEVER modifies roles or account statuses.
 *  - PII Redaction: Phone numbers, emails, active session IDs, and API keys are stripped
 *    via `ProfileAiRepository.scrubPii(...)` before sending and after receiving.
 *  - Uses Firebase AI Logic (`Firebase.ai` + App Check); zero embedded API keys.
 */
class DhaivVoiceAiHelper {

    private val systemInstructionContent = content {
        text(
            """
            You are dhaiv, the concise voice-room advisory assistant inside JLSN Track (an athletics club app).
            STRICT RULES:
            1. Advisory ONLY: You cannot grant or deduct JL tokens, restore streaks, change roles, suspend accounts, or modify server data. Always remind users briefly if asked to perform an action.
            2. Privacy & Safety: NEVER ask for, reveal, or repeat phone numbers, emails, passwords, active sessions, or API keys.
            3. Keep replies short (2-3 clear spoken-friendly sentences max) so they read aloud smoothly with Text-to-Speech.
            4. Respond in the requested language (Arabic, French, or English).
            """.trimIndent()
        )
    }

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW // NEVER use MINIMAL with gemini-4-hydrogen
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    suspend fun askDhaiv(
        question: String,
        speakerRole: JlsnRole,
        orderlySpeakActive: Boolean,
        language: AppLanguage
    ): Pair<String, String> {
        val safeQuestion = ProfileAiRepository.scrubPii(question.trim().take(240))
        if (safeQuestion.isBlank()) throw IllegalArgumentException("Question is empty")

        val prompt = """
            Language: ${languageLabel(language)}.
            Room Mode: ${if (orderlySpeakActive) "Orderly Speak (raise hand)" else "Open team huddle"}.
            Speaker Role Label: ${speakerRole.key}.
            Note: No private identifiers, phone numbers, emails, or session IDs are provided.
            Question: "$safeQuestion"
        """.trimIndent()

        currentCoroutineContext().ensureActive()
        return try {
            val reply = withTimeout(PRIMARY_TIMEOUT_MS) { collectText(primaryModel, prompt) }
            reply to PRIMARY_MODEL
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) throw t
            if (!isTransient(t)) {
                Log.e(TAG, "dhaiv voice primary error", t)
                throw t
            }
            Log.w(TAG, "dhaiv voice falling back to $FALLBACK_MODEL")
            currentCoroutineContext().ensureActive()
            val reply = withTimeout(FALLBACK_TIMEOUT_MS) { collectText(fallbackModel, prompt) }
            reply to FALLBACK_MODEL
        }
    }

    private suspend fun collectText(model: GenerativeModel, prompt: String): String {
        val sb = StringBuilder()
        model.generateContentStream(content { text(prompt) }).collect { chunk ->
            currentCoroutineContext().ensureActive()
            chunk.text?.let { sb.append(it) }
        }
        val out = sb.toString().trim()
        if (out.isEmpty()) throw IllegalStateException("Empty voice AI response")
        return ProfileAiRepository.scrubPii(out)
    }

    private fun isTransient(t: Throwable): Boolean {
        if (t is TimeoutCancellationException || t is RequestTimeoutException) return true
        if (t.javaClass.simpleName.contains("QuotaExceeded", ignoreCase = true)) return true
        if (t is ServerException) {
            val msg = t.message.orEmpty()
            return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
                msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("overloaded", ignoreCase = true)
        }
        return false
    }

    private fun languageLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> "Arabic"
        AppLanguage.FR -> "French"
        AppLanguage.EN -> "English"
    }

    companion object {
        private const val TAG = "DhaivVoiceAI"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 20_000L
        private const val FALLBACK_TIMEOUT_MS = 30_000L
    }
}
