package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.prefs.AppSettings
import com.example.data.repository.TypeCRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.sin

class HindiVoiceSpeaker(
    private val context: Context,
    private val repository: TypeCRepository,
    private val locationHelper: LocationAwarenessHelper,
    private val scope: CoroutineScope
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady: Boolean = false
    private val pendingQueue = mutableListOf<String>()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val hindiLocale = Locale.forLanguageTag("hi-IN")
            val result = tts?.setLanguage(hindiLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w("HindiVoiceSpeaker", "hi-IN TTS not available, falling back to default locale")
                tts?.language = Locale.getDefault()
            }
            tts?.setSpeechRate(0.98f)
            tts?.setPitch(1.02f)
            isReady = true
            synchronized(pendingQueue) {
                pendingQueue.forEach { text ->
                    speakInternal(text, pan = 0f)
                }
                pendingQueue.clear()
            }
        } else {
            Log.e("HindiVoiceSpeaker", "TTS init failed: $status")
        }
    }

    // 5. Raat Ko Voice Band: 11 PM se 7 AM tak voice band, sirf vibration. Time settings me change ho
    fun isQuietHoursNow(settings: AppSettings): Boolean {
        if (!settings.quietHoursEnabled) return false
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = settings.quietStartHour * 60 + settings.quietStartMinute
        val endMinutes = settings.quietEndHour * 60 + settings.quietEndMinute

        return if (startMinutes == endMinutes) {
            false
        } else if (startMinutes < endMinutes) {
            nowMinutes in startMinutes until endMinutes
        } else {
            // Overnight window e.g. 23:00 -> 07:00
            nowMinutes >= startMinutes || nowMinutes < endMinutes
        }
    }

    // 27. Jagah Ke Hisab Se Voice: Ghar par voice ON, bahar voice band sirf vibration
    fun shouldMuteByLocation(settings: AppSettings): Boolean {
        if (!settings.locationAwareVoiceEnabled) return false
        return locationHelper.evaluateVoiceLocationStatus(settings) == LocationVoiceStatus.OUTSIDE_HOME
    }

    fun announce(
        featureTag: String,
        text: String,
        settings: AppSettings,
        vibrateAlways: Boolean = true,
        forceSpeak: Boolean = false
    ) {
        val quietMuted = isQuietHoursNow(settings)
        val locationMuted = shouldMuteByLocation(settings)
        val voiceDisabled = !settings.voiceMasterEnabled
        val muted = !forceSpeak && (quietMuted || locationMuted || voiceDisabled)

        if (vibrateAlways || muted) {
            vibratePattern(strong = muted)
        }

        if (!muted) {
            if (isReady) {
                speakInternal(text, pan = 0f)
            } else {
                synchronized(pendingQueue) {
                    if (pendingQueue.size < 6) pendingQueue.add(text)
                }
            }
        }

        scope.launch(Dispatchers.IO) {
            repository.logVoiceEvent(
                featureTag = featureTag,
                spokenText = text,
                muted = muted
            )
        }
    }

    private fun speakInternal(text: String, pan: Float) {
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_PAN, pan)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        tts?.speak(text, TextToSpeech.QUEUE_ADD, params, "typec_${System.currentTimeMillis()}")
    }

    fun vibratePattern(strong: Boolean = false) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return

        val timings = if (strong) longArrayOf(0, 220, 120, 260) else longArrayOf(0, 140)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amps = if (strong) intArrayOf(0, 230, 0, 255) else intArrayOf(0, 160)
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, -1)
        }
    }

    // 22. Left-Right Test: Pehle left kaan me "Left", phir right me "Right" sunao
    fun runLeftRightTest(onStageChange: (String) -> Unit) {
        scope.launch(Dispatchers.Default) {
            onStageChange("Left")
            playStereoTone(leftGain = 1.0f, rightGain = 0.0f, freqHz = 520.0)
            val leftParams = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_PAN, -1.0f)
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            tts?.speak("Left", TextToSpeech.QUEUE_FLUSH, leftParams, "lr_left")
            delay(1500)

            onStageChange("Right")
            playStereoTone(leftGain = 0.0f, rightGain = 1.0f, freqHz = 660.0)
            val rightParams = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_PAN, 1.0f)
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            tts?.speak("Right", TextToSpeech.QUEUE_FLUSH, rightParams, "lr_right")
            delay(1400)
            onStageChange("Idle")
        }
    }

    private fun playStereoTone(leftGain: Float, rightGain: Float, freqHz: Double) {
        try {
            val sampleRate = 44100
            val durationMs = 280
            val numSamples = sampleRate * durationMs / 1000
            val stereoSamples = ShortArray(numSamples * 2)
            for (i in 0 until numSamples) {
                val angle = 2.0 * Math.PI * i * freqHz / sampleRate
                val env = if (i < 400) i / 400.0 else if (i > numSamples - 600) (numSamples - i) / 600.0 else 1.0
                val sample = (sin(angle) * 14000.0 * env).toInt().toShort()
                stereoSamples[i * 2] = (sample * leftGain).toInt().toShort()
                stereoSamples[i * 2 + 1] = (sample * rightGain).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(stereoSamples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(stereoSamples, 0, stereoSamples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 40L)
            track.stop()
            track.release()
        } catch (e: Exception) {
            Log.w("HindiVoiceSpeaker", "Stereo tone fallback: ${e.message}")
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
