package com.example.stormpilot.features.shared.data.api

import com.example.stormpilot.core.StormAiMode
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

data class AssistantChatRequest(
    val message: String,
    val location: String,
    val mode: StormAiMode?,
    val history: List<AssistantChatTurn>,
) {
    internal fun toJson() = buildJsonObject {
        put("message", message)
        put("location", location)
        mode?.let { put("mode", it.name) }
        putJsonArray("history") {
            history.forEach { turn ->
                addJsonObject {
                    put("role", turn.role.wireName)
                    put("text", turn.text)
                }
            }
        }
    }
}

data class AssistantChatTurn(val role: AssistantChatRole, val text: String)

enum class AssistantChatRole(internal val wireName: String) {
    USER("user"),
    ASSISTANT("assistant"),
}
