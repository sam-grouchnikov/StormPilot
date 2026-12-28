package com.example.stormpilot.core

import androidx.lifecycle.ViewModel
import com.example.stormpilot.features.shared.data.api.AssistantChatRequest
import com.example.stormpilot.features.shared.data.api.StormPilotApi
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

enum class StormAiMode { INFO, ROUTE }

class StormAiRepository @Inject constructor(
    private val stormPilotApi: StormPilotApi,
) {
    suspend fun submitRequest(
        input: String,
        location: String,
        mode: StormAiMode? = null,
    ): Result<StormAiResponse> =
        runCatching {
            parseStormAiResponse(stormPilotApi.submitAssistantRequest(input, location, mode))
        }

    suspend fun submitChat(request: AssistantChatRequest): StormAiResponse =
        parseStormAiResponse(stormPilotApi.submitAssistantChat(request))
}

@HiltViewModel
class StormAiViewModel @Inject constructor(
    private val repository: StormAiRepository,
) : ViewModel() {
    suspend fun submitRequest(input: String, location: String): Result<StormAiResponse> =
        repository.submitRequest(input, location)
}
