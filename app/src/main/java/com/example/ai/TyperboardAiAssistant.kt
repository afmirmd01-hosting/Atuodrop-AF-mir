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

private const val TAG = "TyperboardAi"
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

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(
        val singleText: String = "",
        val shortcuts: List<String> = emptyList()
    ) : AiUiState

    data class Error(val message: String) : AiUiState
}

class TyperboardAiAssistant {

    private val systemPrompt = content {
        text(
            "You write concise, punchy, chat-ready lines and short keyboard shortcuts for WhatsApp, Yalla Ludo, Messenger, and TikTok users in natural Hinglish/Urdu/English. Keep outputs clean, direct, and under 120 characters per line unless asked otherwise."
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val shortcutPackSchema = Schema.obj(
        properties = mapOf(
            "shortcuts" to Schema.array(
                items = Schema.string(description = "A short, punchy chat shortcut under 60 characters"),
                description = "List of 5 short chat-ready lines"
            )
        )
    )

    private fun createShortcutPackModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = shortcutPackSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryPackModel by lazy {
        createShortcutPackModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackPackModel by lazy {
        createShortcutPackModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamSingleLine(
        prompt: String,
        onLoading: () -> Unit,
        onChunk: (String) -> Unit
    ): Result<String> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pehle koi topic ya message likhein"))
        }
        return try {
            val fullText = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                onLoading()
                val buffer = StringBuilder()
                model.generateContentStream(
                    "Write one crisp, ready-to-send chat message/reply for: $cleanPrompt. Output only the line without quotes."
                ).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onChunk(buffer.toString())
                    }
                }
                buffer.toString().trim()
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Gemini ne khali response diya."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini stream timed out after fallback", e)
            Result.failure(Exception("Response time out ho gaya. Dobara try karein."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini stream failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateShortcutPack(topic: String): Result<List<String>> {
        val cleanTopic = topic.trim().ifBlank { "Yalla aur WhatsApp fast chat" }
        return try {
            val jsonString = runWithFallback(primaryPackModel, fallbackPackModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(
                    "Generate exactly 5 short, catchy keyboard shortcuts (each under 55 chars) for: $cleanTopic"
                ).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini ne khali JSON diya."))
            }
            val json = JSONObject(jsonString)
            val arr = json.getJSONArray("shortcuts")
            val parsed = (0 until arr.length())
                .mapNotNull { idx -> arr.optString(idx).trim().takeIf { it.isNotEmpty() } }
                .distinct()
                .take(5)
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("Koi shortcut generate nahi hua."))
            } else {
                Result.success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini shortcut pack timed out after fallback", e)
            Result.failure(Exception("Shortcut pack generate karte waqt timeout ho gaya."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini shortcut pack failed", e)
            Result.failure(e)
        }
    }
}
