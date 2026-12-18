package com.example.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

// 14. Voice Command: User bole "battery kitni hai" to jawab do battery %, charger laga hai ya nahi
class VoiceCommandManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        onListeningState: (Boolean) -> Unit,
        onTranscript: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!hasRecordAudioPermission()) {
            onError("Microphone permission chahiye")
            return
        }
        if (!isRecognitionAvailable()) {
            onError("Device par Speech Recognition service uplabdh nahi hai")
            return
        }

        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            onListeningState(true)
                        }

                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {
                            onListeningState(false)
                        }

                        override fun onError(error: Int) {
                            onListeningState(false)
                            val msg = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH -> "Koi awaaz samajh nahi aayi, dobara boliye"
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Awaaz nahi sunai di"
                                SpeechRecognizer.ERROR_AUDIO -> "Audio error"
                                else -> "Voice command error ($error)"
                            }
                            onError(msg)
                        }

                        override fun onResults(results: Bundle?) {
                            onListeningState(false)
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val best = matches?.firstOrNull().orEmpty()
                            if (best.isNotBlank()) {
                                onTranscript(best)
                            } else {
                                onError("Kuch sunai nahi diya")
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {}
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                onListeningState(false)
                onError("Voice command start nahi ho saka: ${e.message}")
            }
        }
    }

    fun matchesBatteryQuery(transcript: String): Boolean {
        val lower = transcript.lowercase()
        val keywords = listOf(
            "battery", "kitni", "kitna", "charge", "charger",
            "percent", "status", "बैटरी", "कितनी", "चार्ज"
        )
        return keywords.any { lower.contains(it) }
    }

    fun destroy() {
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
    }
}
