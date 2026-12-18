package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.TypeCVoiceApp
import com.example.data.db.BatteryHealthReportEntity
import com.example.data.db.ChargingSessionEntity
import com.example.data.db.DailyChargingSummary
import com.example.data.db.KnownPcEntity
import com.example.data.db.TelemetryPointEntity
import com.example.data.db.VoiceEventLogEntity
import com.example.data.prefs.AppSettings
import com.example.service.DeviceModeController
import com.example.service.LiveMonitorState
import com.example.service.LocationAwarenessHelper
import com.example.service.MonitorStateStore
import com.example.service.TypeCMonitorService
import com.example.service.VoiceCommandManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GraphRange(val label: String, val durationMillis: Long) {
    ONE_HOUR("1H", 60L * 60L * 1000L),
    TWENTY_FOUR_HOURS("24H", 24L * 60L * 60L * 1000L),
    SEVEN_DAYS("7D", 7L * 24L * 60L * 60L * 1000L)
}

class TypeCViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TypeCVoiceApp
    private val repository = app.repository
    private val voiceCommandManager = VoiceCommandManager(application)
    private val locationHelper = LocationAwarenessHelper(application)
    private val modeController = DeviceModeController(application, repository.settingsPrefs)

    val liveState: StateFlow<LiveMonitorState> = MonitorStateStore.state

    val settings: StateFlow<AppSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val sessions: StateFlow<List<ChargingSessionEntity>> = repository.allSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val dailySummaries: StateFlow<List<DailyChargingSummary>> = repository.dailySummaries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val healthReports: StateFlow<List<BatteryHealthReportEntity>> = repository.healthReports.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val knownPcs: StateFlow<List<KnownPcEntity>> = repository.knownPcs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val voiceLogs: StateFlow<List<VoiceEventLogEntity>> = repository.voiceLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedGraphRange = MutableStateFlow(GraphRange.TWENTY_FOUR_HOURS)
    val selectedGraphRange: StateFlow<GraphRange> = _selectedGraphRange.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val telemetryPoints: StateFlow<List<TelemetryPointEntity>> = _selectedGraphRange
        .flatMapLatest { range ->
            val since = System.currentTimeMillis() - range.durationMillis
            repository.observeTelemetrySince(since)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _statusFeedback = MutableStateFlow<String?>(null)
    val statusFeedback: StateFlow<String?> = _statusFeedback.asStateFlow()

    init {
        viewModelScope.launch {
            repository.recomputeMonthlyHealthReport(
                batteryHealthCode = liveState.value.batteryHealthCode
            )
        }
    }

    fun clearStatusFeedback() {
        _statusFeedback.value = null
    }

    // 14. Voice Command: User bole "battery kitni hai" to jawab do battery %, charger laga hai ya nahi
    fun startVoiceCommand() {
        voiceCommandManager.startListening(
            onListeningState = { listening ->
                MonitorStateStore.update { it.copy(isListeningVoiceCommand = listening) }
            },
            onTranscript = { transcript ->
                val state = liveState.value
                val reply = if (voiceCommandManager.matchesBatteryQuery(transcript)) {
                    val chargeText = if (state.isCharging) "aur charger laga hua hai" else "charger nahi laga hai"
                    "Battery ${state.batteryPercent} percent hai, $chargeText"
                } else {
                    "Aapne kaha: $transcript. Battery ${state.batteryPercent} percent hai."
                }
                MonitorStateStore.update {
                    it.copy(
                        voiceCommandTranscript = transcript,
                        voiceCommandResponse = reply
                    )
                }
                speakViaService("#14 Voice Command", reply)
            },
            onError = { err ->
                MonitorStateStore.update { it.copy(voiceCommandResponse = err) }
                _statusFeedback.value = err
            }
        )
    }

    // 22. Left-Right Test
    fun runLeftRightTest() {
        val intent = Intent(app, TypeCMonitorService::class.java).apply {
            action = TypeCMonitorService.ACTION_RUN_LEFT_RIGHT_TEST
        }
        app.startService(intent)
    }

    // 24. Cable Speed Test
    fun runCableSpeedTest() {
        val intent = Intent(app, TypeCMonitorService::class.java).apply {
            action = TypeCMonitorService.ACTION_RUN_CABLE_SPEED_TEST
        }
        app.startService(intent)
    }

    // 25. PC Ka Naam Yaad Rakhna
    fun saveKnownPcName(fingerprint: String, pcName: String) {
        if (pcName.isBlank()) return
        viewModelScope.launch {
            repository.saveKnownPc(fingerprint, pcName.trim())
            MonitorStateStore.update {
                it.copy(
                    pcConnectedName = pcName.trim(),
                    pendingNewPcFingerprint = null
                )
            }
            speakViaService("#25 PC Saved", "${pcName.trim()} naam save ho gaya hai")
        }
    }

    fun dismissPendingPcPrompt() {
        MonitorStateStore.update { it.copy(pendingNewPcFingerprint = null) }
    }

    fun deleteKnownPc(fingerprint: String) {
        viewModelScope.launch {
            repository.deleteKnownPc(fingerprint)
        }
    }

    fun setGraphRange(range: GraphRange) {
        _selectedGraphRange.value = range
    }

    fun setVoiceMasterEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsPrefs.setVoiceMasterEnabled(enabled) }
    }

    // 5. Raat Ko Voice Band
    fun updateQuietHours(enabled: Boolean, startH: Int, startM: Int, endH: Int, endM: Int) {
        viewModelScope.launch {
            repository.settingsPrefs.updateQuietHours(enabled, startH, startM, endH, endM)
        }
    }

    // 16. 80/85/90% Alarm
    fun updateBatteryAlarm(enabled: Boolean, limitPercent: Int) {
        viewModelScope.launch {
            repository.settingsPrefs.updateBatteryAlarm(enabled, limitPercent)
        }
    }

    // 26. Charger Lagte Hi Mode Change
    fun updateChargeModeAutomation(autoDnd: Boolean, autoWifi: Boolean) {
        viewModelScope.launch {
            repository.settingsPrefs.updateChargeModeAutomation(autoDnd, autoWifi)
        }
    }

    fun hasDndPermission(): Boolean = modeController.hasDndPermission()

    // 27. Jagah Ke Hisab Se Voice
    fun toggleLocationAwareness(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsPrefs.updateLocationAwareness(enabled)
        }
    }

    fun saveCurrentLocationAsHome() {
        if (!locationHelper.hasLocationPermission()) {
            _statusFeedback.value = "Location permission pehle allow karein"
            return
        }
        val loc = locationHelper.getBestLastKnownLocation()
        if (loc == null) {
            _statusFeedback.value = "GPS location abhi nahi mili, GPS ON karke dobara try karein"
            return
        }
        viewModelScope.launch {
            repository.settingsPrefs.saveHomeCoordinates(loc.latitude, loc.longitude)
            _statusFeedback.value = "Ghar (Home) ki location save ho gayi!"
        }
    }

    fun updateHearingSafetyMinutes(minutes: Int) {
        viewModelScope.launch { repository.settingsPrefs.updateHearingSafetyMinutes(minutes) }
    }

    fun updateHabitReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsPrefs.updateHabitReminderEnabled(enabled) }
    }

    fun refreshMonthlyHealthReport() {
        viewModelScope.launch {
            repository.recomputeMonthlyHealthReport(
                batteryHealthCode = liveState.value.batteryHealthCode
            )
            _statusFeedback.value = "Battery health report updated"
        }
    }

    fun clearVoiceLogs() {
        viewModelScope.launch { repository.clearVoiceLogs() }
    }

    private fun speakViaService(tag: String, text: String) {
        val intent = Intent(app, TypeCMonitorService::class.java).apply {
            action = TypeCMonitorService.ACTION_SPEAK_TEXT
            putExtra(TypeCMonitorService.EXTRA_TAG, tag)
            putExtra(TypeCMonitorService.EXTRA_TEXT, text)
        }
        app.startService(intent)
    }

    override fun onCleared() {
        voiceCommandManager.destroy()
        super.onCleared()
    }
}
