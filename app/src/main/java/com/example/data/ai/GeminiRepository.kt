package com.example.data.ai

import android.util.Log
import com.example.domain.AppLanguage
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

private const val TAG = "GeminiRepository"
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

sealed interface GeminiResult {
    data class Success(val text: String) : GeminiResult
    data class Failure(val userMessageUrdu: String, val userMessageEnglish: String) : GeminiResult
}

class GeminiRepository {

    private fun buildSystemPrompt() = content {
        text(
            "You are Marwat Voice Assistant, a warm, respectful, and very helpful everyday phone assistant made for Khan. " +
                "Respond clearly in short, easy-to-read sentences suitable for reading aloud via Text-to-Speech (2 to 4 concise sentences unless the user asks for details). " +
                "Do not use markdown formatting like asterisks, bolding, hashes, or bullet symbols. " +
                "Match the requested language warmly: if Roman Urdu is requested, write natural, polite Pakistani Roman Urdu (e.g., 'Ji zaroor...', 'Khush amdeed'). " +
                "If English is requested, write clear, simple English."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = buildSystemPrompt(),
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency snappy.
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

    suspend fun askQuestionStream(
        question: String,
        language: AppLanguage,
        onPartialText: (String) -> Unit
    ): GeminiResult {
        val langHint = if (language == AppLanguage.ROMAN_URDU) {
            "Answer in warm, polite Roman Urdu:"
        } else {
            "Answer in clear, simple English:"
        }
        val fullPrompt = "$langHint $question"

        return try {
            val fullText = runWithFallback { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
                accumulated.toString().trim()
            }

            if (fullText.isNotBlank()) {
                GeminiResult.Success(fullText)
            } else {
                GeminiResult.Failure(
                    userMessageUrdu = "Jawab khaali aaya hai. Dobara poochhein.",
                    userMessageEnglish = "Received an empty answer. Please ask again."
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after fallback", e)
            GeminiResult.Failure(
                userMessageUrdu = "Internet ya jawab mein zyada waqt lag raha hai. Dobara koshish karein.",
                userMessageEnglish = "Response timed out. Please try again."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            val detail = e.localizedMessage?.take(120).orEmpty()
            GeminiResult.Failure(
                userMessageUrdu = if (detail.isNotBlank()) {
                    "Abhi online jawab nahi mil saka ($detail). Call, Alarm, Torch aur Apps offline chalenge."
                } else {
                    "Abhi online jawab nahi mil saka. Call, Alarm, Torch aur Apps offline chalenge."
                },
                userMessageEnglish = if (detail.isNotBlank()) {
                    "Online answer unavailable ($detail). Calls, alarms, torch, and apps still work offline."
                } else {
                    "Online answer unavailable right now. Calls, alarms, torch, and apps still work offline."
                }
            )
        }
    }
}
