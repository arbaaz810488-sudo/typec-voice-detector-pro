package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

// 13. Charging History: Roz kitni baar charger lagaya, kitni der charging hui, Room DB me save karo
// 15. Charging Aadat Seekhna: startHourOfDay tracks daily charging habit
// 17. Battery Health Report & 18. Duplicate Charger stats
@Entity(tableName = "charging_sessions")
data class ChargingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val monthKey: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long? = null,
    val durationMillis: Long = 0L,
    val startBatteryPercent: Int,
    val endBatteryPercent: Int,
    val maxTempC: Float,
    val chargerType: String,
    val startHourOfDay: Int,
    val hadVoltageWarning: Boolean = false,
    val hadOverheatWarning: Boolean = false
)

// 19. Charging Graph: Time vs Battery % aur Temperature ka graph dikhao
@Entity(tableName = "telemetry_points")
data class TelemetryPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val batteryPercent: Int,
    val temperatureC: Float,
    val voltageMv: Int,
    val currentMa: Int,
    val isCharging: Boolean
)

// 17. Battery Health Report: Health % ka andaza dikhao, monthly save karo
@Entity(tableName = "battery_health_reports")
data class BatteryHealthReportEntity(
    @PrimaryKey val monthKey: String,
    val estimatedHealthPercent: Int,
    val totalSessions: Int,
    val totalOverheatEvents: Int,
    val totalVoltageWarnings: Int,
    val avgMaxTempC: Float,
    val updatedAtMillis: Long
)

// 25. PC Ka Naam Yaad Rakhna: Pehli baar naam save karo, dusri baar bolo "[Naam] connect ho gaya hai"
@Entity(tableName = "known_pcs")
data class KnownPcEntity(
    @PrimaryKey val pcFingerprint: String,
    val pcName: String,
    val lastConnectedMillis: Long,
    val connectCount: Int = 1
)

// Live Hindi Voice & Type-C event log
@Entity(tableName = "voice_event_logs")
data class VoiceEventLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val featureTag: String,
    val spokenText: String,
    val wasMutedByQuietOrLocation: Boolean = false
)
