package com.example.stormpilot.features.shared.viewmodels

import android.util.Log
import com.example.stormpilot.core.StormAiMode
import com.example.stormpilot.core.StormAiRepository
import com.example.stormpilot.features.shared.data.api.AssistantChatRequest
import com.example.stormpilot.features.shared.data.api.AssistantChatRole
import com.example.stormpilot.features.shared.data.api.StormPilotApi
import com.example.stormpilot.features.shared.data.location.LocationData
import com.example.stormpilot.features.shared.data.location.LocationRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GenAIViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val requests = mutableListOf<AssistantChatRequest>()
    private val api = mockk<StormPilotApi>()
    private val locationRepository = mockk<LocationRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { locationRepository.location } returns MutableStateFlow(LocationData(35.2226, -97.4395))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun followUpUsesOnlyCompletedExchangesAndClearStartsFresh() = runTest(dispatcher) {
        mockkStatic(Log::class)
        try {
            every { Log.e(any(), any(), any()) } returns 0
            coEvery { api.submitAssistantChat(capture(requests)) } coAnswers {
                if (firstArg<AssistantChatRequest>().message == "Failed request") throw IOException("Offline")
                RESPONSE
            }
            val viewModel = viewModel()

            assertTrue(viewModel.sendMessage("  Weather in Tulsa?  ", mode = StormAiMode.INFO))
            assertTrue(viewModel.isSending)
            assertFalse(viewModel.sendMessage("Duplicate send"))
            runCurrent()
            assertFalse(viewModel.isSending)
            assertTrue(requests.single().history.isEmpty())
            assertEquals("Weather in Tulsa?", requests.single().message)
            assertEquals("35.222600,-97.439500", requests.single().location)

            viewModel.sendMessage("Failed request")
            runCurrent()
            assertEquals("Error: Offline", viewModel.chatMessages.last().text)

            viewModel.sendMessage("What about tomorrow?", mode = StormAiMode.INFO)
            runCurrent()
            val followUp = requests.last()
            assertEquals("What about tomorrow?", followUp.message)
            assertEquals(StormAiMode.INFO, followUp.mode)
            assertEquals(listOf(AssistantChatRole.USER, AssistantChatRole.ASSISTANT), followUp.history.map { it.role })
            assertEquals(listOf("Weather in Tulsa?", "Got it"), followUp.history.map { it.text })

            viewModel.clearChat()
            assertTrue(viewModel.chatMessages.isEmpty())
            viewModel.sendMessage("Fresh chat")
            runCurrent()
            assertTrue(requests.last().history.isEmpty())
        } finally {
            unmockkStatic(Log::class)
        }
    }

    @Test
    fun routeAttachmentOverridesOnlyItsOwnMessage() = runTest(dispatcher) {
        coEvery { api.submitAssistantChat(capture(requests)) } returns RESPONSE
        val viewModel = viewModel()

        assertTrue(viewModel.sendMessage("Will it rain today?"))
        runCurrent()
        assertFalse(viewModel.sendMessage("", hasRouteAttachment = true))
        assertTrue(viewModel.sendMessage("Make a route to Tulsa", hasRouteAttachment = true))
        runCurrent()
        assertTrue(viewModel.sendMessage("What about tomorrow?"))
        runCurrent()

        assertEquals(listOf(StormAiMode.INFO, StormAiMode.ROUTE, StormAiMode.INFO), requests.map { it.mode })
        assertEquals(
            listOf(false, true, false),
            viewModel.chatMessages.filter { it.isUser }.map { it.hasRouteAttachment },
        )
    }

    @Test
    fun startingModeIsKeptUntilTheChatIsCleared() = runTest(dispatcher) {
        coEvery { api.submitAssistantChat(capture(requests)) } returns RESPONSE
        val viewModel = viewModel()

        viewModel.selectChatMode(StormAiMode.ROUTE)
        assertTrue(viewModel.sendMessage("Take me to Tulsa"))
        assertTrue(viewModel.chatMessages.first().hasRouteAttachment)
        runCurrent()
        viewModel.selectChatMode(StormAiMode.INFO)
        assertTrue(viewModel.sendMessage("Avoid storms on the way"))
        runCurrent()
        viewModel.clearChat()
        assertTrue(viewModel.sendMessage("Will it rain today?"))
        assertFalse(viewModel.chatMessages.first().hasRouteAttachment)
        runCurrent()

        assertEquals(listOf(StormAiMode.ROUTE, StormAiMode.ROUTE, StormAiMode.INFO), requests.map { it.mode })
    }

    @Test
    fun historyKeepsSixExchangesAndTrimsByUnicodeCodePoint() = runTest(dispatcher) {
        coEvery { api.submitAssistantChat(capture(requests)) } returns RESPONSE
        val viewModel = viewModel()
        repeat(6) { index ->
            viewModel.sendMessage("Exchange ${index + 1}")
            runCurrent()
        }
        val longMessage = "🌪".repeat(2_001)
        viewModel.sendMessage(longMessage)
        runCurrent()
        viewModel.sendMessage("Follow up")
        runCurrent()

        assertEquals(longMessage, requests[6].message)
        val history = requests.last().history
        assertEquals(12, history.size)
        assertEquals("Exchange 2", history.first().text)
        assertEquals("🌪".repeat(2_000), history[10].text)
        assertEquals("Got it", history.last().text)
    }

    @Test
    fun lateResponseAfterClearCannotAffectTheNewRequest() = runTest(dispatcher) {
        val pendingReplies = mutableListOf<(String) -> Unit>()
        coEvery { api.submitAssistantChat(capture(requests)) } coAnswers {
            suspendCoroutine { continuation -> pendingReplies.add { continuation.resume(it) } }
        }
        val viewModel = viewModel()
        var oldActionCalls = 0
        var newActionCalls = 0

        viewModel.sendMessage("Old chat", onActions = { oldActionCalls++ })
        runCurrent()
        viewModel.clearChat()
        assertFalse(viewModel.isSending)
        assertTrue(viewModel.chatMessages.isEmpty())
        assertTrue(viewModel.sendMessage("New chat", onActions = { newActionCalls++ }))
        runCurrent()

        pendingReplies[0](RESPONSE)
        runCurrent()
        assertEquals(0, oldActionCalls)
        assertTrue(viewModel.isSending)
        assertEquals(listOf("New chat", null), viewModel.chatMessages.map { it.text })
        assertTrue(requests.last().history.isEmpty())

        pendingReplies[1](RESPONSE)
        runCurrent()
        assertFalse(viewModel.isSending)
        assertEquals(1, newActionCalls)
        assertEquals(listOf("New chat", "Got it"), viewModel.chatMessages.map { it.text })
    }

    private fun viewModel() = GenAIViewModel(locationRepository, StormAiRepository(api))

    private companion object {
        const val RESPONSE = """{"reply":"Got it","actions":[{"type":"ANSWER_ONLY","reply":"Got it"}]}"""
    }
}
