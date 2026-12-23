package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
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

private const val TAG = "AiSpamAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val FAST_SCREEN_TIMEOUT_MS = 3_200L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SpamAnalysisResult(
    val riskScore: Int,
    val isSpam: Boolean,
    val category: String,
    val summary: String,
    val recommendation: String
)

object AiSpamAnalyzer {

    private val spamAnalysisSchema = Schema.obj(
        properties = mapOf(
            "riskScore" to Schema.integer(
                description = "Spam or scam risk score from 0 (completely safe) to 100 (almost certainly spam/fraud)"
            ),
            "isSpam" to Schema.boolean(
                description = "True if the call or number shows strong spam, telemarketing, robocall, or scam indicators"
            ),
            "category" to Schema.enumeration(
                values = listOf(
                    "Telemarketing",
                    "Scam/Fraud",
                    "Robocall",
                    "Loan/Insurance",
                    "Phishing/OTP",
                    "Unknown/Suspicious",
                    "Likely Safe"
                ),
                description = "Best matching call classification"
            ),
            "summary" to Schema.string(
                description = "Short 1-2 sentence explanation in the requested language"
            ),
            "recommendation" to Schema.string(
                description = "Brief actionable advice in the requested language (e.g., block, silence, or answer cautiously)"
            )
        )
    )

    private fun buildSystemInstruction() = content {
        text(
            """
            You are the spam call risk analyst for "কৃষ্ণেন্দু AI" (Krishnendu AI).
            Your job is to evaluate phone numbers, caller display names, prefixes, call repetition patterns, and optional user-provided call/SMS descriptions for spam, robocall, telemarketing, loan/insurance cold calls, or OTP/phishing fraud risk.
            Be realistic and cautious: never claim to have searched a live private carrier database, and do NOT mark ordinary personal mobile numbers as high-risk spam without genuine indicators (such as known telemarketing prefixes like India's 140 series, spoofed/unusual toll-free formats, repeated rapid dialing, OTP/lottery/urgent-bank scam keywords, or misleading caller IDs).
            """.trimIndent()
        )
    }

    private fun createConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = spamAnalysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createConfig(ThinkingLevel.LOW),
            systemInstruction = buildSystemInstruction()
        )
    }

    private val fastModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createConfig(ThinkingLevel.MINIMAL),
            systemInstruction = buildSystemInstruction()
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary spam analyzer timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary spam analyzer hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fastModel) }
    }

    private fun parseResult(jsonString: String): SpamAnalysisResult {
        val json = JSONObject(jsonString)
        return SpamAnalysisResult(
            riskScore = json.optInt("riskScore", 0).coerceIn(0, 100),
            isSpam = json.optBoolean("isSpam", false),
            category = json.optString("category", "Unknown/Suspicious"),
            summary = json.optString("summary", ""),
            recommendation = json.optString("recommendation", "")
        )
    }

    /**
     * Strictly time-bounded screening path for Android CallScreeningService (must respond < ~5s).
     * Returns null if AI times out or is unavailable so the service safely falls back.
     */
    suspend fun checkIncomingCallFast(
        phoneNumber: String,
        callerDisplayName: String,
        recentCallCountLastHour: Int,
        isBengali: Boolean
    ): SpamAnalysisResult? {
        val languageHint = if (isBengali) "Bengali (বাংলা)" else "English"
        val prompt = """
            Analyze this live incoming call metadata quickly.
            Phone Number: ${phoneNumber.ifBlank { "HIDDEN/EMPTY" }}
            Caller Display Name (if provided by network): ${callerDisplayName.ifBlank { "None" }}
            Repeat calls from this exact number in the last hour: $recentCallCountLastHour
            Respond with summary and recommendation in $languageHint.
        """.trimIndent()

        return try {
            val jsonString = withTimeout(FAST_SCREEN_TIMEOUT_MS) {
                val buffer = StringBuilder()
                fastModel.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) null else parseResult(jsonString)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.w(TAG, "Fast call screening AI timed out after ${FAST_SCREEN_TIMEOUT_MS}ms")
                null
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Fast call screening AI failed", e)
            null
        }
    }

    /**
     * Deep interactive scan path used inside the in-app Call Guard AI Scanner.
     * Transparently surfaces real errors to the ViewModel/UI.
     */
    suspend fun analyzeNumberOrTranscript(
        phoneNumber: String,
        contextDetails: String,
        isBengali: Boolean
    ): SpamAnalysisResult {
        val languageHint = if (isBengali) "Bengali (বাংলা)" else "English"
        val prompt = """
            Perform a thorough spam and scam risk assessment for this phone number and/or call description.
            Phone Number / Pattern: ${phoneNumber.ifBlank { "Not provided" }}
            Caller label, SMS text, or what the caller said: ${contextDetails.ifBlank { "No extra details provided" }}
            Write summary and recommendation clearly in $languageHint.
        """.trimIndent()

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty analysis.")
        }
        return parseResult(jsonString)
    }

    fun normalizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digitsOnly = trimmed.filter { it.isDigit() }
        return if (hasPlus) "+$digitsOnly" else digitsOnly
    }
}
