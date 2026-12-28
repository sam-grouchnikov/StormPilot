package com.example.stormpilot.features.shared.viewmodels

import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stormpilot.core.StormAiAction
import com.example.stormpilot.core.StormAiMode
import com.example.stormpilot.core.StormAiRepository
import com.example.stormpilot.features.ai.ui.chat.ChatMessage
import com.example.stormpilot.features.shared.data.api.AssistantChatRequest
import com.example.stormpilot.features.shared.data.api.AssistantChatRole
import com.example.stormpilot.features.shared.data.api.AssistantChatTurn
import com.example.stormpilot.features.shared.data.location.LocationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Manages the StormAI chat state and sends prompts through the Spring Boot assistant backend.
 */
@HiltViewModel
class GenAIViewModel @Inject constructor(
    private val locationRepository: LocationRepository,
    private val stormAiRepository: StormAiRepository,
) : ViewModel() {

    val chatMessages = mutableStateListOf<ChatMessage>()
    var chatMode by mutableStateOf(StormAiMode.INFO)
        private set
    private val completedTurns = ArrayDeque<AssistantChatTurn>()
    private var activeRequestId by mutableStateOf<Long?>(null)
    private var activeRequest: Job? = null
    val isSending: Boolean get() = activeRequestId != null

    fun selectChatMode(mode: StormAiMode) {
        if (chatMessages.isEmpty()) chatMode = mode
    }

    private suspend fun resolveAssistantLocationParam(): String {
        val location = locationRepository.location.value ?: try {
            locationRepository.fetchCurrentLocation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

        checkNotNull(location) { "Your current location is unavailable. Enable location access and try again." }
        return String.format(Locale.US, "%.6f,%.6f", location.latitude, location.longitude)
    }

    private fun updateAssistantMessage(loadingMessageId: Long, text: String) {
        val index = chatMessages.indexOfFirst { it.id == loadingMessageId }
        if (index >= 0) {
            chatMessages[index] = chatMessages[index].copy(text = text, isLoading = false)
        }
    }

    fun sendMessage(
        prompt: String,
        onActions: (List<StormAiAction>) -> Unit = {},
        mode: StormAiMode? = null,
        photos: List<Uri> = emptyList(),
        hasRouteAttachment: Boolean = false,
    ): Boolean {
        val message = prompt.trim()
        if (isSending || (message.isEmpty() && (photos.isEmpty() || hasRouteAttachment))) return false
        val requestMode = if (hasRouteAttachment) StormAiMode.ROUTE else mode ?: chatMode
        val showRouteAttachment = hasRouteAttachment ||
            (chatMessages.isEmpty() && message.isNotEmpty() && requestMode == StormAiMode.ROUTE)
        chatMessages.add(
            ChatMessage(text = message, isUser = true, photos = photos, hasRouteAttachment = showRouteAttachment),
        )
        if (message.isEmpty()) return true

        val loadingMessage = ChatMessage(
            text = null,
            isUser = false,
            isLoading = true
        )

        chatMessages.add(loadingMessage)
        val requestId = loadingMessage.id
        val history = completedTurns.toList()
        activeRequestId = requestId
        activeRequest = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val response = stormAiRepository.submitChat(
                    AssistantChatRequest(message, resolveAssistantLocationParam(), requestMode, history),
                )
                if (activeRequestId != requestId) return@launch
                updateAssistantMessage(requestId, response.reply)
                if (response.actions.isNotEmpty()) onActions(response.actions)
                if (activeRequestId == requestId) rememberExchange(message, response.reply)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (activeRequestId == requestId) {
                    Log.e("GenAIViewModel", "StormAI request failed", error)
                    updateAssistantMessage(requestId, "Error: ${error.readableMessage()}")
                }
            } finally {
                if (activeRequestId == requestId) {
                    activeRequestId = null
                    activeRequest = null
                }
            }
        }
        activeRequest?.start()
        return true
    }

    fun clearChat(): List<Uri> {
        activeRequestId = null
        activeRequest?.cancel()
        activeRequest = null
        completedTurns.clear()
        chatMode = StormAiMode.INFO
        val photos = chatMessages.flatMap { it.photos }
        chatMessages.clear()
        return photos
    }

    private fun rememberExchange(message: String, reply: String) {
        if (completedTurns.size == MAX_HISTORY_TURNS) {
            completedTurns.removeFirst()
            completedTurns.removeFirst()
        }
        completedTurns.addLast(AssistantChatTurn(AssistantChatRole.USER, message.historyText()))
        completedTurns.addLast(AssistantChatTurn(AssistantChatRole.ASSISTANT, reply.historyText()))
    }

    private fun String.historyText(): String {
        val text = trim()
        val count = text.codePointCount(0, text.length)
        return text.substring(0, text.offsetByCodePoints(0, minOf(count, MAX_HISTORY_CODE_POINTS)))
    }

    private fun Throwable.readableMessage(): String {
        val rootCause = generateSequence(this) { it.cause }
            .lastOrNull { it.message != null }

        return rootCause?.message
            ?: localizedMessage
            ?: "StormAI request failed."
    }

    private companion object {
        const val MAX_HISTORY_TURNS = 12
        const val MAX_HISTORY_CODE_POINTS = 2_000
    }
}
