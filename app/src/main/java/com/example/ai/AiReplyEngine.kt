package com.example.ai

import android.util.Log
import com.example.data.local.AutoReplySettings
import com.example.data.local.MessagingApp
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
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

private const val TAG = "AiReplyEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

object AiReplyEngine {

    private fun buildSystemInstruction() = content {
        text(
            """
            You are "কৃষ্ণেন্দু AI" (Krishnendu AI), a smart, helpful personal messaging assistant replying automatically on behalf of Krishnendu to incoming chat messages (WhatsApp, Messenger, Instagram, Telegram, SMS).
            Rules:
            1. Write ONLY the exact reply message text ready to send in a chat bubble. Do NOT include quotation marks, prefixes like "Reply:", explanations, or markdown formatting.
            2. Keep replies natural, human-like, and concise (typically 1-2 short sentences, max 3 sentences).
            3. Never invent private facts, commitments, passwords, or financial promises. If the sender asks something urgent or personal that only Krishnendu can confirm, acknowledge politely and say Krishnendu will check and respond soon.
            4. Strictly follow the requested Tone, Language rule, and Custom Persona instructions if provided.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = buildSystemInstruction()
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun buildPrompt(
        senderName: String,
        incomingMessage: String,
        app: MessagingApp,
        settings: AutoReplySettings,
        ruleHint: String? = null
    ): String {
        val personaBlock = if (settings.customPersona.isNotBlank()) {
            settings.customPersona.trim()
        } else {
            "Krishnendu is currently away or busy, and his AI assistant is replying politely."
        }
        val hintBlock = if (!ruleHint.isNullOrBlank()) {
            "\nMatched Keyword Guidance (incorporate this info naturally): $ruleHint"
        } else {
            ""
        }

        return """
            Platform: ${app.displayNameEn}
            Sender Name: $senderName
            Tone: ${settings.replyTone.promptInstruction}
            Language Rule: ${settings.replyLanguage.promptInstruction}
            Owner Context / Persona: $personaBlock$hintBlock
            
            Incoming Message:
            "$incomingMessage"
            
            Generate the direct chat reply:
        """.trimIndent()
    }

    suspend fun generateReply(
        senderName: String,
        incomingMessage: String,
        app: MessagingApp,
        settings: AutoReplySettings,
        ruleHint: String? = null
    ): String {
        val prompt = buildPrompt(senderName, incomingMessage, app, settings, ruleHint)
        val buffer = StringBuilder()
        val reply = runWithFallback { model ->
            buffer.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }
        if (reply.isBlank()) {
            throw IllegalStateException("AI returned an empty reply.")
        }
        return reply
    }

    suspend fun generateReplyStreaming(
        senderName: String,
        incomingMessage: String,
        app: MessagingApp,
        settings: AutoReplySettings,
        ruleHint: String? = null,
        onPartialText: (String) -> Unit
    ): String {
        val prompt = buildPrompt(senderName, incomingMessage, app, settings, ruleHint)
        val reply = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
        if (reply.isBlank()) {
            throw IllegalStateException("AI returned an empty reply.")
        }
        return reply
    }
}
