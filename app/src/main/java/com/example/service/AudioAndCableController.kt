package com.example.service

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.view.KeyEvent

data class EarphoneInspectResult(
    val isConnected: Boolean,
    val hasMicrophone: Boolean,
    val deviceLabel: String
)

data class CableSpeedResult(
    val isFastDataCable: Boolean,
    val summary: String,
    val voiceMessage: String
)

class AudioAndCableController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

    // 6. Mic Hai Ya Nahi: Bolo "Mic wala earphone connect kiya hai" ya "Earphone me mic nahi hai"
    // IMPORTANT: Do NOT auto-play music on earphone connect.
    fun inspectWiredOrUsbEarphone(): EarphoneInspectResult {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)

        val wiredOut = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }

        if (wiredOut == null) {
            return EarphoneInspectResult(false, false, "Disconnected")
        }

        val hasInputMic = inputs.any {
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        } || wiredOut.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            wiredOut.type == AudioDeviceInfo.TYPE_WIRED_HEADSET

        val label = when (wiredOut.type) {
            AudioDeviceInfo.TYPE_USB_HEADSET -> "Type-C Headset (Mic)"
            AudioDeviceInfo.TYPE_USB_DEVICE -> if (hasInputMic) "USB Audio + Mic" else "USB Audio DAC"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset (Mic)"
            else -> "Wired Headphones (No Mic)"
        }

        return EarphoneInspectResult(
            isConnected = true,
            hasMicrophone = hasInputMic,
            deviceLabel = label
        )
    }

    // 8. Earphone Nikalne Par Pause: Media pause karo, speaker par tez awaaz mat aane do
    fun pauseMediaAndProtectSpeaker() {
        try {
            val downEvent = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
            val upEvent = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
            audioManager.dispatchMediaKeyEvent(downEvent)
            audioManager.dispatchMediaKeyEvent(upEvent)

            // Also grab transient audio focus briefly so any media player not honoring MEDIA_PAUSE pauses
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .build()
                audioManager.requestAudioFocus(focusRequest)
                audioManager.abandonAudioFocusRequest(focusRequest)
            }

            // If music stream is still active at high volume, lower it safely to protect from sudden speaker blast
            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            if (audioManager.isMusicActive && currentVol > (maxVol * 0.4f).toInt()) {
                audioManager.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    (maxVol * 0.25f).toInt().coerceAtLeast(1),
                    0
                )
            }
        } catch (_: SecurityException) {
        }
    }

    // 23. Hearing Safety: check current music volume percentage (0..100)
    fun getMediaVolumePercent(): Int {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return ((current * 100f) / max).toInt().coerceIn(0, 100)
    }

    fun isHighVolumeRisk(): Boolean = getMediaVolumePercent() >= 80

    // 10. Pen Drive / OTG Detect: check if any attached UsbDevice is Mass Storage
    fun detectOtgMassStorage(device: UsbDevice? = null): UsbDevice? {
        val devices = if (device != null) listOf(device) else usbManager?.deviceList?.values?.toList().orEmpty()
        return devices.firstOrNull { d ->
            d.deviceClass == UsbConstants.USB_CLASS_MASS_STORAGE ||
                (0 until d.interfaceCount).any { idx ->
                    d.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                }
        }
    }

    // 24. Cable Speed Test: Bolo "Ye fast data cable hai" ya "Ye slow cable hai, sirf charging ke kaam ki hai"
    fun evaluateCableSpeed(isDataCapableUsb: Boolean, currentMa: Int, isFastCharger: Boolean): CableSpeedResult {
        val measuredMa = if (currentMa != 0) currentMa else {
            val raw = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
            kotlin.math.abs(raw / 1000)
        }

        val isFastData = isDataCapableUsb && (measuredMa >= 900 || isFastCharger)
        val fastChargeCable = isFastCharger || measuredMa >= 1500

        return if (isDataCapableUsb && (isFastData || !fastChargeCable)) {
            CableSpeedResult(
                isFastDataCable = true,
                summary = "High-Speed USB Data + Charge (${measuredMa} mA)",
                voiceMessage = "Ye fast data cable hai"
            )
        } else if (fastChargeCable && isDataCapableUsb) {
            CableSpeedResult(
                isFastDataCable = true,
                summary = "Fast Charge + Data Cable (${measuredMa} mA)",
                voiceMessage = "Ye fast data cable hai"
            )
        } else {
            CableSpeedResult(
                isFastDataCable = false,
                summary = if (isDataCapableUsb) "Standard/Slow USB (${measuredMa} mA)" else "Charge-Only / Slow Cable (${measuredMa} mA)",
                voiceMessage = "Ye slow cable hai, sirf charging ke kaam ki hai"
            )
        }
    }
}
