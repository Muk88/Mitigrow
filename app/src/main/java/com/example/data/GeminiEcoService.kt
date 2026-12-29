package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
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

private const val TAG = "GeminiEcoService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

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

enum class BotanicalImageResolution(val label: String, val sdkSize: ImageSize) {
    SIZE_1K("1K", ImageSize.SIZE_1K),
    SIZE_2K("2K", ImageSize.SIZE_2K),
    SIZE_4K("4K", ImageSize.SIZE_4K)
}

data class DailyEcoMission(
    val title: String,
    val category: String,
    val actionStep: String,
    val ecoImpact: String,
    val suggestedPoints: Long
)

class GeminiEcoService {

    private val coachSystemInstruction = content {
        text(
            "You are MitiGrow's warm, practical Eco & Forestry Coach. " +
                "Help users grow planted trees to maturity (going beyond one-off planting), " +
                "diagnose seedling leaf or soil issues, recommend indigenous drought-resilient trees, " +
                "and guide daily waste management, composting, and community clean-ups. " +
                "Keep answers clear, actionable, encouraging, and concise with bullet steps."
        )
    }

    private fun createCoachModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = coachSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryCoachModel by lazy {
        createCoachModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackCoachModel by lazy {
        createCoachModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val missionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short, inspiring eco-mission title (max 60 chars)"),
            "category" to Schema.enumeration(
                values = listOf("TREE_CARE", "WASTE_SORTING", "COMPOSTING", "RECYCLING", "CLEANUP"),
                description = "Category matching MitiGrow eco activities"
            ),
            "actionStep" to Schema.string(description = "Clear 1-2 sentence action the user can do today"),
            "ecoImpact" to Schema.string(description = "Specific environmental benefit in 1 sentence"),
            "suggestedPoints" to Schema.integer(description = "Eco-points reward between 15 and 50")
        )
    )

    private fun createMissionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = missionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryMissionModel by lazy {
        createMissionModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackMissionModel by lazy {
        createMissionModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun createImageModel(resolution: BotanicalImageResolution): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.SQUARE_1x1)
                    .setImageSize(resolution.sdkSize)
                    .build()
            }
        )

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
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamEcoCoachReply(
        history: List<Content>,
        userMessage: String,
        onPartialText: (String) -> Unit
    ): String {
        return runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun analyzeTreePhotoStream(
        bitmap: Bitmap,
        treeContext: String,
        onPartialText: (String) -> Unit
    ): String {
        val multimodalPrompt = content {
            image(bitmap)
            text(
                "Analyze this tree/seedling or eco-habit photo ($treeContext). " +
                    "Give: 1) Quick health/status observation, 2) Top 3 practical care steps " +
                    "(watering, mulching, sunlight, or pest care), and 3) A short encouraging tip."
            )
        }
        return runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateDailyEcoMission(userContext: String): DailyEcoMission {
        val prompt = "Create one fresh, actionable daily eco-habit mission for a MitiGrow user ($userContext). " +
            "Focus on tree growing care, household waste sorting, composting, recycling, or neighborhood clean-up."
        val rawJson = runWithFallback(primaryMissionModel, fallbackMissionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty eco mission response.")
        }
        val json = JSONObject(rawJson)
        return DailyEcoMission(
            title = json.getString("title"),
            category = json.optString("category", "WASTE_SORTING"),
            actionStep = json.getString("actionStep"),
            ecoImpact = json.getString("ecoImpact"),
            suggestedPoints = json.optLong("suggestedPoints", 25L).coerceIn(15L, 50L)
        )
    }

    suspend fun generateBotanicalArtwork(
        promptText: String,
        resolution: BotanicalImageResolution
    ): Bitmap {
        val model = createImageModel(resolution)
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(promptText)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
                ?: throw IllegalStateException("No image was returned by the Gemini image model.")
        }
    }
}
