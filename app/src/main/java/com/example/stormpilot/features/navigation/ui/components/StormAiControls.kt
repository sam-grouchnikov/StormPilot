package com.example.stormpilot.features.navigation.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.util.Locale

private const val RecordingSilenceTimeoutMillis = 60_000L

private enum class RecordingMode { Tap, Hold }

@Composable
internal fun rememberStormAiVoiceInput(
    micInteractions: InteractionSource,
    onTranscript: (String) -> Unit,
): StormAiVoiceInput {
    val context = LocalContext.current
    val submitTranscript by rememberUpdatedState(onTranscript)
    val voiceInput = remember(context) { StormAiVoiceInput(context) { submitTranscript(it) } }
    var startAfterPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val startListening = startAfterPermission
        startAfterPermission = false
        if (!granted) {
            Toast.makeText(
                context,
                "Allow microphone access to use StormAI voice input.",
                Toast.LENGTH_SHORT,
            ).show()
        } else if (startListening) {
            voiceInput.activate(hold = false)
        }
    }

    voiceInput.requestPermission = { hold ->
        // The permission prompt interrupts the gesture. A hold needs a new press.
        startAfterPermission = !hold
        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(micInteractions, voiceInput) {
        micInteractions.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Release -> voiceInput.releaseHold()
                is PressInteraction.Cancel -> voiceInput.cancelHold()
                else -> Unit
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voiceInput.cancel() }
    DisposableEffect(voiceInput) {
        onDispose { voiceInput.cancel() }
    }

    return voiceInput
}

internal class StormAiVoiceInput(
    private val context: Context,
    private val onTranscript: (String) -> Unit,
) {
    private var recordingMode by mutableStateOf<RecordingMode?>(null)
    val isRecording: Boolean get() = recordingMode != null
    val isTapRecording: Boolean get() = recordingMode == RecordingMode.Tap
    var requestPermission: (hold: Boolean) -> Unit = {}

    private var recognizer: SpeechRecognizer? = null
    private var segmentEnded = false
    private val transcript = mutableListOf<String>()

    fun activate(hold: Boolean) {
        if (!hold && isTapRecording) {
            stop()
            return
        }
        if (recognizer != null) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermission(hold)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            showMessage("Speech recognition unavailable")
            return
        }

        val speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = speechRecognizer
        recordingMode = if (hold) RecordingMode.Hold else RecordingMode.Tap
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                RecordingSilenceTimeoutMillis,
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                RecordingSilenceTimeoutMillis,
            )
        }
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                if (recognizer !== speechRecognizer) return
                segmentEnded = true
            }

            override fun onError(error: Int) {
                if (recognizer !== speechRecognizer) return
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> completeSegment()
                    else -> {
                        cancel()
                        showMessage(speechErrorMessage(error))
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== speechRecognizer) return
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { it.isNotBlank() }
                    ?.trim()
                    ?.let { transcript.add(it) }
                completeSegment()
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            private fun completeSegment() {
                if (isRecording) {
                    // Android can end segments during a pause even in a manually stopped recording.
                    segmentEnded = false
                    speechRecognizer.startListening(intent)
                } else {
                    val message = transcript.joinToString(" ")
                    cancel()
                    if (message.isEmpty()) showMessage("No speech detected") else onTranscript(message)
                }
            }
        })
        speechRecognizer.startListening(intent)
    }

    fun releaseHold() {
        if (recordingMode == RecordingMode.Hold) stop()
    }

    fun cancelHold() {
        if (recordingMode == RecordingMode.Hold) cancel()
    }

    private fun stop() {
        recordingMode = null
        if (!segmentEnded) recognizer?.stopListening()
    }

    fun cancel() {
        val previousRecognizer = recognizer
        recognizer = null
        recordingMode = null
        segmentEnded = false
        transcript.clear()
        previousRecognizer?.destroy()
    }

    private fun showMessage(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

private fun speechErrorMessage(error: Int): String = when (error) {
    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error"
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission unavailable"
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network error"
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer busy"
    else -> "Speech recognition unavailable"
}
