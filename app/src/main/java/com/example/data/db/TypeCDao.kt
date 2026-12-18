package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class DailyChargingSummary(
    val dateKey: String,
    val sessionCount: Int,
    val totalDurationMillis: Long,
    val maxTempC: Float
)

@Dao
interface TypeCDao {
    // 13. Charging History queries
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChargingSessionEntity): Long

    @Update
    suspend fun updateSession(session: ChargingSessionEntity)

    @Query("SELECT * FROM charging_sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): ChargingSessionEntity?

    @Query("SELECT * FROM charging_sessions ORDER BY startTimeMillis DESC LIMIT 100")
    fun observeAllSessions(): Flow<List<ChargingSessionEntity>>

    @Query("SELECT * FROM charging_sessions WHERE dateKey = :dateKey ORDER BY startTimeMillis DESC")
    suspend fun getSessionsForDate(dateKey: String): List<ChargingSessionEntity>

    @Query(
        """
        SELECT dateKey, COUNT(*) AS sessionCount, SUM(durationMillis) AS totalDurationMillis, MAX(maxTempC) AS maxTempC
        FROM charging_sessions
        GROUP BY dateKey
        ORDER BY dateKey DESC
        LIMIT 30
        """
    )
    fun observeDailySummaries(): Flow<List<DailyChargingSummary>>

    @Query("SELECT * FROM charging_sessions WHERE monthKey = :monthKey")
    suspend fun getSessionsForMonth(monthKey: String): List<ChargingSessionEntity>

    @Query("SELECT startHourOfDay FROM charging_sessions ORDER BY startTimeMillis DESC LIMIT 60")
    suspend fun getRecentStartHours(): List<Int>

    // 19. Charging Graph telemetry points
    @Insert
    suspend fun insertTelemetryPoint(point: TelemetryPointEntity)

    @Query("SELECT * FROM telemetry_points WHERE timestamp >= :sinceMillis ORDER BY timestamp ASC")
    fun observeTelemetrySince(sinceMillis: Long): Flow<List<TelemetryPointEntity>>

    @Query("DELETE FROM telemetry_points WHERE timestamp < :olderThanMillis")
    suspend fun pruneOldTelemetry(olderThanMillis: Long)

    // 17. Battery Health Reports
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealthReport(report: BatteryHealthReportEntity)

    @Query("SELECT * FROM battery_health_reports ORDER BY monthKey DESC")
    fun observeHealthReports(): Flow<List<BatteryHealthReportEntity>>

    // 25. Known PCs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnownPc(pc: KnownPcEntity)

    @Query("SELECT * FROM known_pcs WHERE pcFingerprint = :fingerprint LIMIT 1")
    suspend fun getKnownPc(fingerprint: String): KnownPcEntity?

    @Query("SELECT * FROM known_pcs ORDER BY lastConnectedMillis DESC")
    fun observeKnownPcs(): Flow<List<KnownPcEntity>>

    @Query("DELETE FROM known_pcs WHERE pcFingerprint = :fingerprint")
    suspend fun deleteKnownPc(fingerprint: String)

    // Voice event logs
    @Insert
    suspend fun insertVoiceLog(log: VoiceEventLogEntity)

    @Query("SELECT * FROM voice_event_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeVoiceLogs(): Flow<List<VoiceEventLogEntity>>

    @Query("DELETE FROM voice_event_logs")
    suspend fun clearVoiceLogs()
}
