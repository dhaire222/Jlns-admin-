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
 * Read-only profile AI analyzer backed by Firebase AI Logic (`Firebase.ai` + App Check).
 *
 * SECURITY & PRIVACY GUARANTEES:
 *  - Strictly read-only: NEVER executes edits, JL grants/deducts, streak restores, or role changes.
 *  - Role-scoped context: athlete sees own permitted data only; coach sees team attendance/PBs;
 *    moderator sees moderation summaries; jlns-admin sees full analytics.
 *  - PII Redaction: raw email addresses, phone numbers, active sessions, passwords, and API keys
 *    are NEVER included and are additionally scrubbed by regex before leaving the device.
 */
class ProfileAiRepository {

    private val systemInstructionContent = content {
        text(
            """
            You are the JLSN Track read-only Profile Insights assistant (same advisory standard as dhaiv).
            STRICT RULES:
            1. READ-ONLY: Never claim to modify any profile, grant or deduct JL, restore a streak, change a plan, or update roles.
            2. PRIVACY: Never reveal, invent, or request full email addresses, phone numbers, active session tokens, passwords, national IDs, or API keys.
            3. SCOPE: Answer strictly using the permitted JSON-like context provided in the prompt. If a field is marked [REDACTED_BY_ROLE], clearly say the current role cannot view that private detail.
            4. STYLE: Keep answers concise (3-5 short bullet lines max), helpful, and in the requested language (Arabic, French, or English).
            """.trimIndent()
        )
    }

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemInstructionContent
        )
    }

    suspend fun analyzeProfile(
        viewerRole: JlsnRole,
        isViewingOwnProfile: Boolean,
        targetProfile: AthleteProfile,
        attendanceSummary: String?,
        planTierLabel: String?,
        jlBalance: Long?,
        streakStatusLabel: String?,
        question: String,
        language: AppLanguage
    ): String {
        val safeQuestion = scrubPii(question.trim().take(240))
        if (safeQuestion.isBlank()) {
            throw IllegalArgumentException("Question is empty")
        }

        val scopedContext = buildScopedProfileContext(
            viewerRole = viewerRole,
            isViewingOwnProfile = isViewingOwnProfile,
            target = targetProfile,
            attendanceSummary = attendanceSummary,
            planTierLabel = planTierLabel,
            jlBalance = jlBalance,
            streakStatusLabel = streakStatusLabel
        )

        val prompt = """
            Language: ${languageLabel(language)}.
            User Question: "$safeQuestion"
            Permitted Context (strictly scoped to viewer role):
            $scopedContext
        """.trimIndent()

        currentCoroutineContext().ensureActive()
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStream(primaryModel, prompt)
            }
        } catch (t: Throwable) {
            if (t is CancellationException && t !is TimeoutCancellationException) {
                throw t
            }
            if (!isTransientFailure(t)) {
                Log.e(TAG, "Profile AI primary failed (non-transient)", t)
                throw t
            }
            Log.w(TAG, "Profile AI falling back to $FALLBACK_MODEL", t)
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackModel, prompt)
            }
        }
    }

    private suspend fun collectStream(model: GenerativeModel, prompt: String): String {
        val sb = StringBuilder()
        model.generateContentStream(content { text(prompt) }).collect { chunk ->
            currentCoroutineContext().ensureActive()
            chunk.text?.let { sb.append(it) }
        }
        val out = sb.toString().trim()
        if (out.isEmpty()) throw IllegalStateException("Empty AI response")
        return scrubPii(out)
    }

    private fun buildScopedProfileContext(
        viewerRole: JlsnRole,
        isViewingOwnProfile: Boolean,
        target: AthleteProfile,
        attendanceSummary: String?,
        planTierLabel: String?,
        jlBalance: Long?,
        streakStatusLabel: String?
    ): String {
        val canSeeAttendance = isViewingOwnProfile || viewerRole == JlsnRole.COACH || viewerRole == JlsnRole.ADMIN
        val canSeePlanAndJl = isViewingOwnProfile || viewerRole == JlsnRole.ADMIN
        val canSeeModeration = viewerRole == JlsnRole.MODERATOR || viewerRole == JlsnRole.ADMIN

        return buildString {
            appendLine("- viewerRole: ${viewerRole.name}")
            appendLine("- viewingOwnProfile: $isViewingOwnProfile")
            appendLine("- displayName: ${scrubPii(target.displayName.take(40))}")
            appendLine("- specialty: ${target.specialty.take(30)}")
            appendLine("- postsCount: ${target.postsCount}")
            appendLine("- identityConfirmed: ${target.identityConfirmed}")
            appendLine("- best100m: ${target.best100m ?: "N/A"}")
            appendLine("- best200m: ${target.best200m ?: "N/A"}")
            appendLine("- best400m: ${target.best400m ?: "N/A"}")
            appendLine("- bestLongJump: ${target.bestLongJump ?: "N/A"}")
            appendLine("- attendance: ${if (canSeeAttendance) scrubPii(attendanceSummary ?: "No recent record") else "[REDACTED_BY_ROLE]"}")
            appendLine("- currentPlan: ${if (canSeePlanAndJl) scrubPii(planTierLabel ?: "FREE") else "[REDACTED_BY_ROLE]"}")
            appendLine("- jlBalance: ${if (canSeePlanAndJl && jlBalance != null) jlBalance.toString() else "[REDACTED_BY_ROLE]"}")
            appendLine("- streakStatus: ${if (canSeePlanAndJl) scrubPii(streakStatusLabel ?: "Standard") else "[REDACTED_BY_ROLE]"}")
            appendLine("- accountStatus: ${if (canSeeModeration || isViewingOwnProfile) target.accountStatus else "ACTIVE"}")
            appendLine("- warningsCount: ${if (canSeeModeration) target.warningsCount.toString() else "[REDACTED_BY_ROLE]"}")
            appendLine("- email/phone/sessions/keys: [NEVER_INCLUDED]")
        }
    }

    private fun isTransientFailure(t: Throwable): Boolean {
        if (t is TimeoutCancellationException || t is RequestTimeoutException) return true
        if (t.javaClass.simpleName.contains("QuotaExceeded", ignoreCase = true)) return true
        if (t is ServerException) {
            val msg = t.message.orEmpty()
            return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
                msg.contains("overloaded", ignoreCase = true) ||
                msg.contains("UNAVAILABLE", ignoreCase = true)
        }
        return false
    }

    private fun languageLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.AR -> "Arabic"
        AppLanguage.FR -> "French"
        AppLanguage.EN -> "English"
    }

    companion object {
        private const val TAG = "ProfileAI"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val EMAIL_REGEX = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
        private val PHONE_REGEX = Regex("(?:\\+?\\d[\\d\\s\\-()]{6,}\\d)")
        private val SECRET_REGEX = Regex("(AIza[0-9A-Za-z\\-_]{20,}|sk-[0-9A-Za-z]{16,})")

        /** Strips any accidental email, phone number, or key string before/after AI inference. */
        fun scrubPii(input: String): String = input
            .replace(EMAIL_REGEX, "[REDACTED_EMAIL]")
            .replace(PHONE_REGEX, "[REDACTED_PHONE]")
            .replace(SECRET_REGEX, "[REDACTED_KEY]")
    }
}
