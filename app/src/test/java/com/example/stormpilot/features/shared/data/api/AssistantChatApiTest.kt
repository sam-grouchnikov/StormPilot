package com.example.stormpilot.features.shared.data.api

import com.example.stormpilot.core.StormAiMode
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantChatApiTest {
    @Test
    fun chatUsesRootPostWithOrderedJsonHistoryAndKeepsLegacyGet() = runBlocking {
        val requests = mutableListOf<ReceivedRequest>()
        val response = """{"reply":"Got it","actions":[]}"""
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/ai/chat") { exchange ->
            val request = ReceivedRequest(
                exchange.requestMethod,
                exchange.requestURI.toString(),
                exchange.requestHeaders.getFirst("Content-Type"),
                exchange.requestBody.bufferedReader().use { it.readText() },
            )
            synchronized(requests) { requests.add(request) }
            val bytes = response.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val api = HttpStormPilotApi("http://127.0.0.1:${server.address.port}/api/v1")
            val first = AssistantChatRequest("Weather in Tulsa?", "35.222600,-97.439500", null, emptyList())
            assertEquals(response, api.submitAssistantChat(first))
            val followUp = first.copy(
                message = "What about tomorrow?",
                mode = StormAiMode.INFO,
                history = listOf(
                    AssistantChatTurn(AssistantChatRole.USER, first.message),
                    AssistantChatTurn(AssistantChatRole.ASSISTANT, "Tulsa is 23°C."),
                ),
            )
            assertEquals(response, api.submitAssistantChat(followUp))
            assertEquals(response, api.submitAssistantRequest("Go to Tulsa", first.location, StormAiMode.ROUTE))

            val (initial, contextual, legacy) = synchronized(requests) { requests.toList() }
            assertEquals("POST", initial.method)
            assertEquals("/ai/chat", initial.uri)
            assertEquals("application/json", initial.contentType)
            assertJsonEquals("""{"message":"Weather in Tulsa?","location":"35.222600,-97.439500","history":[]}""", initial.body)
            assertEquals("POST", contextual.method)
            assertEquals("/ai/chat", contextual.uri)
            assertJsonEquals(
                """{"message":"What about tomorrow?","location":"35.222600,-97.439500","mode":"INFO",
                    "history":[{"role":"user","text":"Weather in Tulsa?"},{"role":"assistant","text":"Tulsa is 23°C."}]}""",
                contextual.body,
            )
            assertEquals("GET", legacy.method)
            assertEquals("/ai/chat?location=35.222600%2C-97.439500&message=Go+to+Tulsa&mode=ROUTE", legacy.uri)
            assertEquals("", legacy.body)
        } finally {
            server.stop(0)
        }
    }

    private fun assertJsonEquals(expected: String, actual: String) {
        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(actual))
    }

    private data class ReceivedRequest(val method: String, val uri: String, val contentType: String?, val body: String)
}
