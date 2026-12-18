package com.example.data.repository

import android.os.BatteryManager
import com.example.data.db.BatteryHealthReportEntity
import com.example.data.db.ChargingSessionEntity
import com.example.data.db.DailyChargingSummary
import com.example.data.db.KnownPcEntity
import com.example.data.db.TelemetryPointEntity
import com.example.data.db.TypeCDao
import com.example.data.db.VoiceEventLogEntity
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsPreferences
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TypeCRepository(
    private val dao: TypeCDao,
    val settingsPrefs: SettingsPreferences
) {
    val settingsFlow: Flow<AppSettings> = settingsPrefs.settingsFlow
    val allSessions: Flow<List<ChargingSessionEntity>> = dao.observeAllSessions()
    val dailySummaries: Flow<List<DailyChargingSummary>> = dao.observeDailySummaries()
    val healthReports: Flow<List<BatteryHealthReportEntity>> = dao.observeHealthReports()
    val knownPcs: Flow<List<KnownPcEntity>> = dao.observeKnownPcs()
    val voiceLogs: Flow<List<VoiceEventLogEntity>> = dao.observeVoiceLogs()

    fun observeTelemetrySince(sinceMillis: Long): Flow<List<TelemetryPointEntity>> =
        dao.observeTelemetrySince(sinceMillis)

    suspend fun startChargingSession(
        batteryPercent: Int,
        tempC: Float,
        chargerType: String
    ): Long {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val session = ChargingSessionEntity(
            dateKey = formatDateKey(now),
            monthKey = formatMonthKey(now),
            startTimeMillis = now,
            endTimeMillis = null,
            durationMillis = 0L,
            startBatteryPercent = batteryPercent,
            endBatteryPercent = batteryPercent,
            maxTempC = tempC,
            chargerType = chargerType,
            startHourOfDay = cal.get(Calendar.HOUR_OF_DAY)
        )
        return dao.insertSession(session)
    }

    suspend fun updateActiveSession(
        sessionId: Long,
        batteryPercent: Int,
        tempC: Float,
        hadVoltageWarning: Boolean,
        hadOverheatWarning: Boolean
    ) {
        val existing = dao.getSessionById(sessionId) ?: return
        val now = System.currentTimeMillis()
        dao.updateSession(
            existing.copy(
                endBatteryPercent = batteryPercent,
                durationMillis = (now - existing.startTimeMillis).coerceAtLeast(0L),
                maxTempC = maxOf(existing.maxTempC, tempC),
                hadVoltageWarning = existing.hadVoltageWarning || hadVoltageWarning,
                hadOverheatWarning = existing.hadOverheatWarning || hadOverheatWarning
            )
        )
    }

    suspend fun endChargingSession(
        sessionId: Long,
        batteryPercent: Int,
        tempC: Float,
        hadVoltageWarning: Boolean,
        hadOverheatWarning: Boolean,
        batteryHealthCode: Int
    ) {
        val existing = dao.getSessionById(sessionId) ?: return
        val now = System.currentTimeMillis()
        dao.updateSession(
            existing.copy(
                endTimeMillis = now,
                durationMillis = (now - existing.startTimeMillis).coerceAtLeast(0L),
                endBatteryPercent = batteryPercent,
                maxTempC = maxOf(existing.maxTempC, tempC),
                hadVoltageWarning = existing.hadVoltageWarning || hadVoltageWarning,
                hadOverheatWarning = existing.hadOverheatWarning || hadOverheatWarning
            )
        )
        recomputeMonthlyHealthReport(existing.monthKey, batteryHealthCode)
    }

    // 17. Battery Health Report: Health % ka andaza dikhao, monthly save karo
    suspend fun recomputeMonthlyHealthReport(
        monthKey: String = formatMonthKey(System.currentTimeMillis()),
        batteryHealthCode: Int = BatteryManager.BATTERY_HEALTH_GOOD
    ) {
        val sessions = dao.getSessionsForMonth(monthKey)
        val totalSessions = sessions.size
        val overheatCount = sessions.count { it.hadOverheatWarning || it.maxTempC > 42f }
        val voltageWarnings = sessions.count { it.hadVoltageWarning }
        val avgMaxTemp = if (sessions.isEmpty()) 32f else sessions.map { it.maxTempC }.average().toFloat()

        val baseScore = when (batteryHealthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> 96
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> 82
            BatteryManager.BATTERY_HEALTH_DEAD -> 40
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> 78
            else -> 88
        }
        val penalty = (overheatCount * 2) + (voltageWarnings * 3) +
            if (avgMaxTemp > 40f) ((avgMaxTemp - 40f) * 2).toInt() else 0
        val estimated = (baseScore - penalty).coerceIn(45, 100)

        dao.upsertHealthReport(
            BatteryHealthReportEntity(
                monthKey = monthKey,
                estimatedHealthPercent = estimated,
                totalSessions = totalSessions,
                totalOverheatEvents = overheatCount,
                totalVoltageWarnings = voltageWarnings,
                avgMaxTempC = avgMaxTemp,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    // 15. Charging Aadat Seekhna: find usual charging hour (mode of recent start hours)
    suspend fun getUsualChargingHour(): Int? {
        val hours = dao.getRecentStartHours()
        if (hours.size < 3) return null
        return hours.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }

    suspend fun hasChargedTodayAround(targetHour: Int): Boolean {
        val today = formatDateKey(System.currentTimeMillis())
        val todaySessions = dao.getSessionsForDate(today)
        return todaySessions.any { kotlin.math.abs(it.startHourOfDay - targetHour) <= 2 }
    }

    suspend fun recordTelemetry(
        batteryPercent: Int,
        tempC: Float,
        voltageMv: Int,
        currentMa: Int,
        isCharging: Boolean
    ) {
        val now = System.currentTimeMillis()
        dao.insertTelemetryPoint(
            TelemetryPointEntity(
                timestamp = now,
                batteryPercent = batteryPercent,
                temperatureC = tempC,
                voltageMv = voltageMv,
                currentMa = currentMa,
                isCharging = isCharging
            )
        )
        // Prune points older than 14 days
        dao.pruneOldTelemetry(now - 14L * 24L * 60L * 60L * 1000L)
    }

    suspend fun getKnownPc(fingerprint: String): KnownPcEntity? = dao.getKnownPc(fingerprint)

    suspend fun saveKnownPc(fingerprint: String, name: String) {
        val existing = dao.getKnownPc(fingerprint)
        dao.upsertKnownPc(
            KnownPcEntity(
                pcFingerprint = fingerprint,
                pcName = name.trim(),
                lastConnectedMillis = System.currentTimeMillis(),
                connectCount = (existing?.connectCount ?: 0) + 1
            )
        )
    }

    suspend fun markPcConnected(existing: KnownPcEntity) {
        dao.upsertKnownPc(
            existing.copy(
                lastConnectedMillis = System.currentTimeMillis(),
                connectCount = existing.connectCount + 1
            )
        )
    }

    suspend fun deleteKnownPc(fingerprint: String) = dao.deleteKnownPc(fingerprint)

    suspend fun logVoiceEvent(featureTag: String, spokenText: String, muted: Boolean) {
        dao.insertVoiceLog(
            VoiceEventLogEntity(
                timestamp = System.currentTimeMillis(),
                featureTag = featureTag,
                spokenText = spokenText,
                wasMutedByQuietOrLocation = muted
            )
        )
    }

    suspend fun clearVoiceLogs() = dao.clearVoiceLogs()

    companion object {
        fun formatDateKey(millis: Long): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

        fun formatMonthKey(millis: Long): String =
            SimpleDateFormat("yyyy-MM", Locale.US).format(Date(millis))
    }
}
