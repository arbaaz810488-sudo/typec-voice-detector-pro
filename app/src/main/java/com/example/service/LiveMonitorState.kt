package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LiveMonitorState(
    val isServiceRunning: Boolean = false,
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val pluggedType: String = "Disconnected",
    val isFastCharging: Boolean = false,
    val temperatureC: Float = 0f,
    val voltageMv: Int = 0,
    val currentMa: Int = 0,
    val estimatedMinutesToFull: Int = 0,
    val batteryHealthLabel: String = "Good",
    val batteryHealthCode: Int = 2,
    val earphoneConnected: Boolean = false,
    val earphoneHasMic: Boolean = false,
    val earphoneLabel: String = "Not Connected",
    val otgConnectedName: String? = null,
    val isDataCableConnected: Boolean = false,
    val pcConnectedFingerprint: String? = null,
    val pcConnectedName: String? = null,
    val pendingNewPcFingerprint: String? = null,
    val isCableLooseWarning: Boolean = false,
    val isOverheatWarning: Boolean = false,
    val isDuplicateChargerWarning: Boolean = false,
    val isQuietHoursActive: Boolean = false,
    val locationVoiceStatus: LocationVoiceStatus = LocationVoiceStatus.DISABLED,
    val highVolumeSeconds: Long = 0L,
    val mediaVolumePercent: Int = 0,
    val cableSpeedSummary: String = "Not tested yet",
    val usualChargingHour: Int? = null,
    val lastVoiceAnnouncement: String = "Monitoring active...",
    val leftRightTestStage: String = "Idle",
    val voiceCommandTranscript: String = "",
    val voiceCommandResponse: String = "",
    val isListeningVoiceCommand: Boolean = false
)

object MonitorStateStore {
    private val _state = MutableStateFlow(LiveMonitorState())
    val state: StateFlow<LiveMonitorState> = _state.asStateFlow()

    fun update(transform: (LiveMonitorState) -> LiveMonitorState) {
        _state.update(transform)
    }
}
