package com.example.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.TypeCVoiceApp
import com.example.data.prefs.AppSettings
import com.example.data.repository.TypeCRepository
import com.example.widget.TypeCWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class TypeCMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var repository: TypeCRepository
    private lateinit var locationHelper: LocationAwarenessHelper
    private lateinit var speaker: HindiVoiceSpeaker
    private lateinit var audioAndCable: AudioAndCableController
    private lateinit var modeController: DeviceModeController
    private lateinit var batteryManager: BatteryManager
    private lateinit var audioManager: AudioManager
    private lateinit var keyguardManager: KeyguardManager

    @Volatile
    private var currentSettings = AppSettings()

    private var activeSessionId: Long? = null
    private var wasCharging: Boolean = false
    private var wasEarphoneConnected: Boolean = false
    private var wasDataCableConnected: Boolean = false

    private var triggered80AlarmThisSession = false
    private var triggered100PercentThisSession = false
    private var hadVoltageWarningThisSession = false
    private var hadOverheatWarningThisSession = false

    private var lastOverheatSpeakMillis = 0L
    private var lastHearingWarningMillis = 0L
    private var lastHabitReminderDate = ""
    private var lastTelemetryInsertMillis = 0L
    private var lastNotificationUpdateMillis = 0L

    private val disconnectTimestamps = mutableListOf<Long>()
    private val recentVoltages = mutableListOf<Int>()
    private var highVolumeSeconds = 0L

    private var periodicJob: Job? = null

    private val systemEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryChanged(intent)
                Intent.ACTION_POWER_CONNECTED -> handlePowerConnected()
                Intent.ACTION_POWER_DISCONNECTED -> handlePowerDisconnected()
                AudioManager.ACTION_AUDIO_BECOMING_NOISY -> handleEarphoneRemoved(fromNoisy = true)
                Intent.ACTION_HEADSET_PLUG -> handleHeadsetPlug(intent)
                "android.hardware.usb.action.USB_STATE" -> handleUsbStateChanged(intent)
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> handleUsbDeviceAttached(intent)
                UsbManager.ACTION_USB_DEVICE_DETACHED -> handleUsbDeviceDetached(intent)
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            evaluateAudioDevices(triggerVoice = true)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val wiredRemoved = removedDevices.any {
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE
            }
            if (wiredRemoved) {
                handleEarphoneRemoved(fromNoisy = false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as TypeCVoiceApp
        repository = app.repository
        locationHelper = LocationAwarenessHelper(this)
        speaker = HindiVoiceSpeaker(this, repository, locationHelper, serviceScope)
        audioAndCable = AudioAndCableController(this)
        modeController = DeviceModeController(this, repository.settingsPrefs)
        batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring Type-C port & battery"))

        serviceScope.launch {
            repository.settingsFlow.collect { settings ->
                currentSettings = settings
                updateQuietAndLocationState()
            }
        }

        registerReceivers()
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)

        // Initial inspection
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let {
            handleBatteryChanged(it, initialSync = true)
        }
        evaluateAudioDevices(triggerVoice = false)
        checkInitialOtg()
        refreshUsualChargingHour()
        startPeriodicLoop()

        MonitorStateStore.update { it.copy(isServiceRunning = true) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RUN_LEFT_RIGHT_TEST -> {
                speaker.runLeftRightTest { stage ->
                    MonitorStateStore.update { it.copy(leftRightTestStage = stage) }
                }
            }
            ACTION_RUN_CABLE_SPEED_TEST -> {
                runCableSpeedTestAndSpeak()
            }
            ACTION_SPEAK_TEXT -> {
                val msg = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                val tag = intent.getStringExtra(EXTRA_TAG) ?: "Voice"
                if (msg.isNotBlank()) {
                    speaker.announce(tag, msg, currentSettings, vibrateAlways = false, forceSpeak = true)
                    MonitorStateStore.update { it.copy(lastVoiceAnnouncement = msg) }
                }
            }
            ACTION_SIMULATE_USB_PC -> {
                // Allows manual PC profile check if USB host intent is already connected
                handlePcConnected("pc_usb_host_primary")
            }
        }
        return START_STICKY
    }

    private fun registerReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction("android.hardware.usb.action.USB_STATE")
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(
            this,
            systemEventReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    private fun handleBatteryChanged(intent: Intent, initialSync: Boolean = false) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL && plugged != 0

        val tempRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300)
        val tempC = tempRaw / 10f
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val healthCode = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
        val rawCurrentUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = kotlin.math.abs(rawCurrentUa / 1000)

        val isFast = when {
            plugged == BatteryManager.BATTERY_PLUGGED_AC && (currentMa >= 1200 || currentMa == 0) -> true
            plugged == BatteryManager.BATTERY_PLUGGED_USB && currentMa >= 1500 -> true
            else -> false
        }

        val pluggedLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> if (isFast) "AC Fast" else "AC Standard"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (isCharging) "Charging" else "Disconnected"
        }

        val estMinutes = estimateMinutesToFull(percent, isCharging, isFast)
        val healthLabel = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Weak / Dead"
            else -> "Normal"
        }

        val now = System.currentTimeMillis()

        if (!initialSync && !wasCharging && isCharging) {
            onChargingStarted(percent, tempC, isFast, pluggedLabel, estMinutes)
        } else if (!initialSync && wasCharging && !isCharging) {
            onChargingStopped(percent, tempC, healthCode)
        }

        wasCharging = isCharging

        // 4. Phone Garam Warning: Temperature 42 degree se upar ho to bolo "Phone garam ho raha hai, charger nikaal do"
        val isOverheat = tempC > 42.0f
        if (isOverheat && (now - lastOverheatSpeakMillis > 120_000L)) {
            lastOverheatSpeakMillis = now
            hadOverheatWarningThisSession = true
            speakAndNotify("#4 Phone Garam", "Phone garam ho raha hai, charger nikaal do")
        }

        // 16. 80% Alarm: Settings me 80/85/90% select ho, utna hote hi bolo "Battery [limit] percent ho gayi hai, charger nikaal sakte ho"
        val limit = currentSettings.batteryAlarmLimit
        if (isCharging && currentSettings.batteryAlarmEnabled && !triggered80AlarmThisSession &&
            percent >= limit && percent < 100
        ) {
            triggered80AlarmThisSession = true
            speakAndNotify(
                "#16 ${limit}% Alarm",
                "Battery $limit percent ho gayi hai, charger nikaal sakte ho"
            )
        }

        // BASIC VOICE: Battery 100%: Ek baar bolo "Charging complete ho gayi hai, charger nikaal do", repeat mat karo
        if (isCharging && percent >= 100 && !triggered100PercentThisSession) {
            triggered100PercentThisSession = true
            speakAndNotify(
                "Basic 100% Full",
                "Charging complete ho gayi hai, charger nikaal do"
            )
        }

        // 18. Duplicate Charger Pakadna: Voltage upar-neeche ho to bolo "Ye charger sahi nahi hai, battery kharab ho sakti hai"
        var duplicateWarning = hadVoltageWarningThisSession
        if (isCharging && voltageMv > 0) {
            recentVoltages.add(voltageMv)
            if (recentVoltages.size > 8) recentVoltages.removeAt(0)
            if (recentVoltages.size >= 4) {
                val delta = (recentVoltages.max() - recentVoltages.min())
                if (delta >= 350 || voltageMv < 3500 || voltageMv > 4550) {
                    duplicateWarning = true
                    if (!hadVoltageWarningThisSession) {
                        hadVoltageWarningThisSession = true
                        speakAndNotify(
                            "#18 Duplicate Charger",
                            "Ye charger sahi nahi hai, battery kharab ho sakti hai"
                        )
                    }
                }
            }
        }

        // Update active Room charging session
        activeSessionId?.let { sessionId ->
            serviceScope.launch(Dispatchers.IO) {
                repository.updateActiveSession(
                    sessionId = sessionId,
                    batteryPercent = percent,
                    tempC = tempC,
                    hadVoltageWarning = hadVoltageWarningThisSession,
                    hadOverheatWarning = hadOverheatWarningThisSession
                )
            }
        }

        // 19. Charging Graph: Save telemetry snapshot periodically (20s charging / 60s idle)
        val intervalMs = if (isCharging) 20_000L else 60_000L
        if (now - lastTelemetryInsertMillis >= intervalMs) {
            lastTelemetryInsertMillis = now
            serviceScope.launch(Dispatchers.IO) {
                repository.recordTelemetry(percent, tempC, voltageMv, currentMa, isCharging)
            }
        }

        MonitorStateStore.update {
            it.copy(
                batteryPercent = percent,
                isCharging = isCharging,
                pluggedType = pluggedLabel,
                isFastCharging = isFast,
                temperatureC = tempC,
                voltageMv = voltageMv,
                currentMa = currentMa,
                estimatedMinutesToFull = estMinutes,
                batteryHealthLabel = healthLabel,
                batteryHealthCode = healthCode,
                isOverheatWarning = isOverheat,
                isDuplicateChargerWarning = duplicateWarning,
                mediaVolumePercent = audioAndCable.getMediaVolumePercent()
            )
        }

        // 12. Home Screen Widget update
        TypeCWidgetProvider.updateAllWidgets(this)

        if (now - lastNotificationUpdateMillis > 5_000L) {
            lastNotificationUpdateMillis = now
            val statusStr = if (isCharging) {
                "$percent% • $pluggedLabel • ${String.format(Locale.US, "%.1f°C", tempC)}"
            } else {
                "$percent% • Ready • ${String.format(Locale.US, "%.1f°C", tempC)}"
            }
            updateForegroundNotification(statusStr)
        }
    }

    private fun handlePowerConnected() {
        // Handled cleanly on battery transition, and ensure quick sync
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let {
            handleBatteryChanged(it, initialSync = false)
        }
    }

    private fun handlePowerDisconnected() {
        val current = MonitorStateStore.state.value
        if (wasCharging) {
            wasCharging = false
            onChargingStopped(current.batteryPercent, current.temperatureC, current.batteryHealthCode)
        }
    }

    private fun onChargingStarted(
        percent: Int,
        tempC: Float,
        isFast: Boolean,
        pluggedLabel: String,
        estMinutes: Int
    ) {
        triggered80AlarmThisSession = false
        triggered100PercentThisSession = false
        hadVoltageWarningThisSession = false
        hadOverheatWarningThisSession = false
        recentVoltages.clear()

        // BASIC VOICE: Charger lage: "Aapne charger connect kiya hai"
        speakAndNotify("Basic Charger", "Aapne charger connect kiya hai")

        // 1. Fast Charger ya Slow Charger: Charger lagte hi bolo "Fast charging shuru ho gayi hai" ya "Slow charger laga hai"
        val chargerMsg = if (isFast) {
            "Fast charging shuru ho gayi hai"
        } else {
            "Slow charger laga hai"
        }
        speakAndNotify("#1 Charger Type", chargerMsg)

        // 2. Full Hone Ka Time: Bolo "Battery [percent] hai, full hone me lagbhag [minute] minute lagega"
        if (percent < 100) {
            speakAndNotify(
                "#2 Full Time",
                "Battery $percent hai, full hone me lagbhag $estMinutes minute lagega"
            )
        }

        // 13. Charging History: Room DB me session save karo
        serviceScope.launch(Dispatchers.IO) {
            activeSessionId = repository.startChargingSession(
                batteryPercent = percent,
                tempC = tempC,
                chargerType = pluggedLabel
            )
            refreshUsualChargingHour()
        }

        // 26. Charger Lagte Hi Mode Change: Do Not Disturb ON, WiFi ON
        serviceScope.launch {
            modeController.onChargerConnected(currentSettings)
        }
    }

    private fun onChargingStopped(percent: Int, tempC: Float, healthCode: Int) {
        val now = System.currentTimeMillis()

        // BASIC VOICE: Cable nikle: "Type C cable nikaal diya gaya hai"
        speakAndNotify("Basic Unplug", "Type C cable nikaal diya gaya hai")

        // 3. Cable Kharab Warning: 10 second me 3 baar disconnect ho to bolo "Cable loose hai ya kharab hai, check karo"
        disconnectTimestamps.add(now)
        disconnectTimestamps.removeAll { now - it > 10_000L }
        val isLoose = disconnectTimestamps.size >= 3
        if (isLoose) {
            disconnectTimestamps.clear()
            speakAndNotify("#3 Cable Loose", "Cable loose hai ya kharab hai, check karo")
        }

        MonitorStateStore.update {
            it.copy(
                isCharging = false,
                pluggedType = "Disconnected",
                isCableLooseWarning = isLoose,
                isDuplicateChargerWarning = false
            )
        }

        val sessionId = activeSessionId
        activeSessionId = null
        if (sessionId != null) {
            serviceScope.launch(Dispatchers.IO) {
                repository.endChargingSession(
                    sessionId = sessionId,
                    batteryPercent = percent,
                    tempC = tempC,
                    hadVoltageWarning = hadVoltageWarningThisSession,
                    hadOverheatWarning = hadOverheatWarningThisSession,
                    batteryHealthCode = healthCode
                )
            }
        }

        // 26. Charger Nikalte hi wapas normal mode
        serviceScope.launch {
            modeController.onChargerDisconnected(currentSettings)
        }
    }

    private fun evaluateAudioDevices(triggerVoice: Boolean) {
        val result = audioAndCable.inspectWiredOrUsbEarphone()
        if (result.isConnected && !wasEarphoneConnected) {
            wasEarphoneConnected = true
            highVolumeSeconds = 0L
            // IMPORTANT: Do NOT auto-play music on earphone connect.
            if (triggerVoice) {
                // BASIC VOICE: Earphone lage: "Aapne earphone connect kiya hai"
                speakAndNotify("Basic Earphone", "Aapne earphone connect kiya hai")

                // 6. Mic Hai Ya Nahi: Bolo "Mic wala earphone connect kiya hai" ya "Earphone me mic nahi hai"
                val micMsg = if (result.hasMicrophone) {
                    "Mic wala earphone connect kiya hai"
                } else {
                    "Earphone me mic nahi hai"
                }
                speakAndNotify("#6 Mic Detect", micMsg)
            }
        } else if (!result.isConnected && wasEarphoneConnected) {
            handleEarphoneRemoved(fromNoisy = false)
        }

        MonitorStateStore.update {
            it.copy(
                earphoneConnected = result.isConnected,
                earphoneHasMic = result.hasMicrophone,
                earphoneLabel = result.deviceLabel
            )
        }
        TypeCWidgetProvider.updateAllWidgets(this)
    }

    private fun handleHeadsetPlug(intent: Intent) {
        val state = intent.getIntExtra("state", -1)
        if (state == 1) {
            evaluateAudioDevices(triggerVoice = true)
        } else if (state == 0 && wasEarphoneConnected) {
            handleEarphoneRemoved(fromNoisy = false)
        }
    }

    private fun handleEarphoneRemoved(fromNoisy: Boolean) {
        if (!wasEarphoneConnected && !fromNoisy) return
        val wasConnectedBefore = wasEarphoneConnected
        wasEarphoneConnected = false
        highVolumeSeconds = 0L

        // 8. Earphone Nikalne Par Pause: Media pause karo, speaker par tez awaaz mat aane do
        audioAndCable.pauseMediaAndProtectSpeaker()

        if (wasConnectedBefore) {
            // 21. Earphone Nikalne Par Alert: Screen lock me earphone nikle to vibration + voice alert
            if (keyguardManager.isKeyguardLocked) {
                speaker.vibratePattern(strong = true)
                speakAndNotify(
                    "#21 Lock Screen Alert",
                    "Screen lock me earphone nikaal diya gaya hai, check karo"
                )
            } else {
                speakAndNotify("Basic Unplug", "Type C cable nikaal diya gaya hai")
            }
        }

        MonitorStateStore.update {
            it.copy(
                earphoneConnected = false,
                earphoneHasMic = false,
                earphoneLabel = "Not Connected",
                highVolumeSeconds = 0L
            )
        }
        TypeCWidgetProvider.updateAllWidgets(this)
    }

    private fun handleUsbStateChanged(intent: Intent) {
        val connected = intent.getBooleanExtra("connected", false)
        val hasData = intent.getBooleanExtra("mtp", false) ||
            intent.getBooleanExtra("ptp", false) ||
            intent.getBooleanExtra("adb", false) ||
            intent.getBooleanExtra("configured", false)

        if (connected && hasData && !wasDataCableConnected) {
            wasDataCableConnected = true
            // BASIC VOICE: Data cable lage: "Aapne data cable connect kiya hai"
            speakAndNotify("Basic Data Cable", "Aapne data cable connect kiya hai")

            // 9. PC Unlock Reminder & 25. PC Ka Naam Yaad Rakhna
            handlePcConnected("pc_usb_host_primary")

            // 24. Cable Speed Test on connect
            val live = MonitorStateStore.state.value
            val speed = audioAndCable.evaluateCableSpeed(
                isDataCapableUsb = true,
                currentMa = live.currentMa,
                isFastCharger = live.isFastCharging
            )
            MonitorStateStore.update {
                it.copy(
                    isDataCableConnected = true,
                    cableSpeedSummary = speed.summary
                )
            }
        } else if (!connected && wasDataCableConnected) {
            wasDataCableConnected = false
            MonitorStateStore.update {
                it.copy(
                    isDataCableConnected = false,
                    pcConnectedFingerprint = null,
                    pcConnectedName = null,
                    pendingNewPcFingerprint = null
                )
            }
        }
    }

    // 9. PC Unlock Reminder & 25. PC Ka Naam Yaad Rakhna
    private fun handlePcConnected(fingerprint: String) {
        serviceScope.launch(Dispatchers.IO) {
            val known = repository.getKnownPc(fingerprint)
            if (known != null) {
                repository.markPcConnected(known)
                // 25. Dusri baar bolo "[Naam] connect ho gaya hai"
                speakAndNotify("#25 Known PC", "${known.pcName} connect ho gaya hai")
                MonitorStateStore.update {
                    it.copy(
                        pcConnectedFingerprint = fingerprint,
                        pcConnectedName = known.pcName,
                        pendingNewPcFingerprint = null
                    )
                }
            } else {
                // 9. PC Unlock Reminder: Data cable lage to bolo "PC connect ho gaya hai, file transfer ke liye phone unlock karo"
                speakAndNotify(
                    "#9 PC Unlock",
                    "PC connect ho gaya hai, file transfer ke liye phone unlock karo"
                )
                MonitorStateStore.update {
                    it.copy(
                        pcConnectedFingerprint = fingerprint,
                        pcConnectedName = null,
                        pendingNewPcFingerprint = fingerprint
                    )
                }
            }
        }
    }

    private fun handleUsbDeviceAttached(intent: Intent) {
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }

        // 10. Pen Drive / OTG Detect: Bolo "Pen drive connect ho gayi hai"
        val otg = audioAndCable.detectOtgMassStorage(device)
        if (otg != null) {
            val label = otg.productName?.takeIf { it.isNotBlank() } ?: "USB Pen Drive"
            speakAndNotify("#10 OTG Pen Drive", "Pen drive connect ho gayi hai")
            MonitorStateStore.update { it.copy(otgConnectedName = label) }
            TypeCWidgetProvider.updateAllWidgets(this)
        } else {
            evaluateAudioDevices(triggerVoice = true)
        }
    }

    private fun handleUsbDeviceDetached(intent: Intent) {
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }

        if (MonitorStateStore.state.value.otgConnectedName != null) {
            val remainingOtg = audioAndCable.detectOtgMassStorage(null)
            if (remainingOtg == null || remainingOtg.deviceId == device?.deviceId) {
                MonitorStateStore.update { it.copy(otgConnectedName = null) }
                speakAndNotify("Basic Unplug", "Type C cable nikaal diya gaya hai")
                TypeCWidgetProvider.updateAllWidgets(this)
            }
        }
        evaluateAudioDevices(triggerVoice = false)
    }

    private fun checkInitialOtg() {
        val otg = audioAndCable.detectOtgMassStorage(null)
        if (otg != null) {
            val label = otg.productName?.takeIf { it.isNotBlank() } ?: "USB Pen Drive"
            MonitorStateStore.update { it.copy(otgConnectedName = label) }
        }
    }

    private fun runCableSpeedTestAndSpeak() {
        val live = MonitorStateStore.state.value
        val result = audioAndCable.evaluateCableSpeed(
            isDataCapableUsb = live.isDataCableConnected || live.pluggedType.contains("USB"),
            currentMa = live.currentMa,
            isFastCharger = live.isFastCharging
        )
        MonitorStateStore.update { it.copy(cableSpeedSummary = result.summary) }
        speakAndNotify("#24 Cable Speed", result.voiceMessage, forceSpeak = true)
    }

    private fun startPeriodicLoop() {
        periodicJob?.cancel()
        periodicJob = serviceScope.launch {
            while (isActive) {
                delay(15_000L)
                updateQuietAndLocationState()

                // 23. Hearing Safety: Volume tez karke lambe time suno to bolo "Volume bahut tez hai, kaan kharab ho sakte hain"
                val volPercent = audioAndCable.getMediaVolumePercent()
                val live = MonitorStateStore.state.value
                if (live.earphoneConnected && audioAndCable.isHighVolumeRisk()) {
                    highVolumeSeconds += 15L
                    val thresholdSec = currentSettings.hearingSafetyMinutes * 60L
                    val now = System.currentTimeMillis()
                    if (highVolumeSeconds >= thresholdSec && (now - lastHearingWarningMillis > 180_000L)) {
                        lastHearingWarningMillis = now
                        speakAndNotify(
                            "#23 Hearing Safety",
                            "Volume bahut tez hai, kaan kharab ho sakte hain"
                        )
                    }
                } else {
                    highVolumeSeconds = 0L
                }

                // 15. Charging Aadat Seekhna: Roz ke time par charger na lage aur battery kam ho to bolo "Aaj charger lagana bhool gaye ho"
                if (currentSettings.habitReminderEnabled && !live.isCharging && live.batteryPercent in 1..30) {
                    val todayKey = TypeCRepository.formatDateKey(System.currentTimeMillis())
                    if (lastHabitReminderDate != todayKey) {
                        val usualHour = repository.getUsualChargingHour()
                        val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                        if (usualHour != null && nowHour >= usualHour + 1 && !repository.hasChargedTodayAround(usualHour)) {
                            lastHabitReminderDate = todayKey
                            speakAndNotify("#15 Charging Habit", "Aaj charger lagana bhool gaye ho")
                        }
                    }
                }

                MonitorStateStore.update {
                    it.copy(
                        highVolumeSeconds = highVolumeSeconds,
                        mediaVolumePercent = volPercent
                    )
                }
            }
        }
    }

    private fun refreshUsualChargingHour() {
        serviceScope.launch(Dispatchers.IO) {
            val usual = repository.getUsualChargingHour()
            MonitorStateStore.update { it.copy(usualChargingHour = usual) }
        }
    }

    private fun updateQuietAndLocationState() {
        val quiet = speaker.isQuietHoursNow(currentSettings)
        val locStatus = locationHelper.evaluateVoiceLocationStatus(currentSettings)
        MonitorStateStore.update {
            it.copy(
                isQuietHoursActive = quiet,
                locationVoiceStatus = locStatus
            )
        }
    }

    private fun estimateMinutesToFull(percent: Int, isCharging: Boolean, isFast: Boolean): Int {
        if (!isCharging || percent >= 100) return 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val remainingMs = batteryManager.computeChargeTimeRemaining()
            if (remainingMs > 0L) {
                return (remainingMs / 60_000L).toInt().coerceAtLeast(1)
            }
        }
        val remainingPct = (100 - percent).coerceAtLeast(1)
        val perPercentMin = if (isFast) 1.05 else 2.2
        return (remainingPct * perPercentMin).toInt().coerceAtLeast(1)
    }

    private fun speakAndNotify(tag: String, message: String, forceSpeak: Boolean = false) {
        speaker.announce(tag, message, currentSettings, vibrateAlways = true, forceSpeak = forceSpeak)
        MonitorStateStore.update { it.copy(lastVoiceAnnouncement = message) }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun updateForegroundNotification(contentText: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    override fun onDestroy() {
        periodicJob?.cancel()
        try {
            unregisterReceiver(systemEventReceiver)
        } catch (_: Exception) {
        }
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        speaker.shutdown()
        serviceScope.cancel()
        MonitorStateStore.update { it.copy(isServiceRunning = false) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "typec_monitor_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_RUN_LEFT_RIGHT_TEST = "com.example.action.RUN_LEFT_RIGHT_TEST"
        const val ACTION_RUN_CABLE_SPEED_TEST = "com.example.action.RUN_CABLE_SPEED_TEST"
        const val ACTION_SPEAK_TEXT = "com.example.action.SPEAK_TEXT"
        const val ACTION_SIMULATE_USB_PC = "com.example.action.SIMULATE_USB_PC"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_TAG = "extra_tag"

        fun start(context: Context) {
            val intent = Intent(context, TypeCMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
