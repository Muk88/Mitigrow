package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BotanicalImageResolution
import com.example.data.DailyEcoMission
import com.example.data.GeminiEcoService
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val AI_TAG = "EcoAiViewModel"

data class CoachChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String
)

sealed interface MissionUiState {
    data object Idle : MissionUiState
    data object Loading : MissionUiState
    data class Success(val mission: DailyEcoMission) : MissionUiState
    data class Error(val message: String) : MissionUiState
}

sealed interface PhotoDiagnosisUiState {
    data object Idle : PhotoDiagnosisUiState
    data object Loading : PhotoDiagnosisUiState
    data class Streaming(val text: String) : PhotoDiagnosisUiState
    data class Success(val text: String) : PhotoDiagnosisUiState
    data class Error(val message: String) : PhotoDiagnosisUiState
}

sealed interface BotanicalArtUiState {
    data object Idle : BotanicalArtUiState
    data object Loading : BotanicalArtUiState
    data class Success(val bitmap: Bitmap, val promptUsed: String, val resolution: BotanicalImageResolution) : BotanicalArtUiState
    data class Error(val message: String) : BotanicalArtUiState
}

class EcoAiViewModel(
    private val service: GeminiEcoService = GeminiEcoService()
) : ViewModel() {

    private var nextMessageId = 1L
    private val chatHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow(
        listOf(
            CoachChatMessage(
                id = 0L,
                fromUser = false,
                text = "Karibu! Ask me anything about your trees or eco-habits."
            )
        )
    )
    val messages: StateFlow<List<CoachChatMessage>> = _messages.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _coachLoading = MutableStateFlow(false)
    val coachLoading: StateFlow<Boolean> = _coachLoading.asStateFlow()

    private val _coachError = MutableStateFlow<String?>(null)
    val coachError: StateFlow<String?> = _coachError.asStateFlow()

    private val _missionState = MutableStateFlow<MissionUiState>(MissionUiState.Idle)
    val missionState: StateFlow<MissionUiState> = _missionState.asStateFlow()

    private val _photoDiagnosisState = MutableStateFlow<PhotoDiagnosisUiState>(PhotoDiagnosisUiState.Idle)
    val photoDiagnosisState: StateFlow<PhotoDiagnosisUiState> = _photoDiagnosisState.asStateFlow()

    private val _selectedResolution = MutableStateFlow(BotanicalImageResolution.SIZE_1K)
    val selectedResolution: StateFlow<BotanicalImageResolution> = _selectedResolution.asStateFlow()

    private val _artState = MutableStateFlow<BotanicalArtUiState>(BotanicalArtUiState.Idle)
    val artState: StateFlow<BotanicalArtUiState> = _artState.asStateFlow()

    fun setImageResolution(resolution: BotanicalImageResolution) {
        _selectedResolution.value = resolution
    }

    fun sendCoachMessage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank() || _coachLoading.value) return

        val userMsg = CoachChatMessage(id = nextMessageId++, fromUser = true, text = trimmed)
        _messages.value = _messages.value + userMsg
        _coachError.value = null
        _coachLoading.value = true
        _streamingReply.value = null

        viewModelScope.launch {
            try {
                val reply = service.streamEcoCoachReply(
                    history = chatHistory.toList(),
                    userMessage = trimmed,
                    onPartialText = { partial ->
                        _streamingReply.value = partial
                    }
                )
                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    _messages.value = _messages.value + CoachChatMessage(
                        id = nextMessageId++,
                        fromUser = false,
                        text = reply
                    )
                } else {
                    _coachError.value = "Gemini returned an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "Eco Coach timed out", e)
                _coachError.value = "The Eco Coach timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Eco Coach failed", e)
                _coachError.value = e.localizedMessage ?: "Eco Coach request failed."
            } finally {
                _streamingReply.value = null
                _coachLoading.value = false
            }
        }
    }

    fun analyzeTreePhoto(bitmap: Bitmap, treeContext: String) {
        viewModelScope.launch {
            _photoDiagnosisState.value = PhotoDiagnosisUiState.Loading
            try {
                val result = service.analyzeTreePhotoStream(
                    bitmap = bitmap,
                    treeContext = treeContext,
                    onPartialText = { partial ->
                        _photoDiagnosisState.value = PhotoDiagnosisUiState.Streaming(partial)
                    }
                )
                if (result.isNotBlank()) {
                    _photoDiagnosisState.value = PhotoDiagnosisUiState.Success(result)
                } else {
                    _photoDiagnosisState.value = PhotoDiagnosisUiState.Error("No diagnosis returned.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "Tree photo diagnosis timed out", e)
                _photoDiagnosisState.value = PhotoDiagnosisUiState.Error("Photo analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Tree photo diagnosis failed", e)
                _photoDiagnosisState.value = PhotoDiagnosisUiState.Error(
                    e.localizedMessage ?: "Failed to analyze photo."
                )
            }
        }
    }

    fun clearPhotoDiagnosis() {
        _photoDiagnosisState.value = PhotoDiagnosisUiState.Idle
    }

    fun generateDailyMission(userContext: String) {
        viewModelScope.launch {
            _missionState.value = MissionUiState.Loading
            try {
                val mission = service.generateDailyEcoMission(userContext)
                _missionState.value = MissionUiState.Success(mission)
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "Daily eco mission timed out", e)
                _missionState.value = MissionUiState.Error("Mission generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Daily eco mission failed", e)
                _missionState.value = MissionUiState.Error(
                    e.localizedMessage ?: "Could not generate a daily eco mission."
                )
            }
        }
    }

    fun generateBotanicalArt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        val resolution = _selectedResolution.value

        viewModelScope.launch {
            _artState.value = BotanicalArtUiState.Loading
            try {
                val enrichedPrompt = "$trimmed, lush editorial botanical illustration, warm golden sunlight, rich emerald foliage, museum-grade nature art, no watermark"
                val bitmap = service.generateBotanicalArtwork(enrichedPrompt, resolution)
                _artState.value = BotanicalArtUiState.Success(
                    bitmap = bitmap,
                    promptUsed = trimmed,
                    resolution = resolution
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "Botanical image generation timed out", e)
                _artState.value = BotanicalArtUiState.Error("Image generation timed out after 60 seconds. Please try again.")
            } catch (e: QuotaExceededException) {
                Log.e(AI_TAG, "Botanical image generation quota exceeded", e)
                _artState.value = BotanicalArtUiState.Error("Image generation quota exceeded. Please try again later.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Botanical image generation failed", e)
                _artState.value = BotanicalArtUiState.Error(
                    e.localizedMessage ?: "Image generation failed."
                )
            }
        }
    }
}
