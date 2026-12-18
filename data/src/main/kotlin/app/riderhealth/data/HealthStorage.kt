package app.riderhealth.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import app.riderhealth.engine.DayHealth
import app.riderhealth.engine.DayHealthCalc
import app.riderhealth.engine.EffortLevel
import app.riderhealth.engine.HealthSettings
import app.riderhealth.engine.MinuteReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** One minute of band data (the average of that minute's readings). */
@Entity(tableName = "band_minute", indices = [Index("dateKey"), Index("timeMs")])
data class BandMinuteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timeMs: Long,
    val dateKey: String,
    val heartRate: Int?,
    val hrvMs: Double?,
    val skinTempC: Double?,
    val worn: Boolean,
    /** An EffortLevel name. */
    val level: String,
    /** Made by the pretend band; removed when the pretend band is switched off. */
    val pretend: Boolean = false,
)

/** A rest break. endMs is null while the break is still going. */
@Entity(tableName = "rest_break", indices = [Index("dateKey")])
data class BreakEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startMs: Long,
    val endMs: Long?,
    val dateKey: String,
    val pretend: Boolean = false,
)

/** The weekly "Any pain?" answer. areas is a comma-separated list, empty for no pain. */
@Entity(tableName = "pain_check")
data class PainCheckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMs: Long,
    val areas: String,
)

@Dao
interface HealthDao {
    @Insert suspend fun insertMinute(m: BandMinuteEntity)
    @Insert suspend fun insertMinutes(m: List<BandMinuteEntity>)

    @Query("SELECT * FROM band_minute WHERE dateKey = :dateKey ORDER BY timeMs")
    fun observeMinutes(dateKey: String): Flow<List<BandMinuteEntity>>

    @Query("SELECT * FROM band_minute WHERE dateKey BETWEEN :from AND :to ORDER BY timeMs")
    fun observeMinutesBetween(from: String, to: String): Flow<List<BandMinuteEntity>>

    @Query("SELECT * FROM band_minute WHERE dateKey BETWEEN :from AND :to ORDER BY timeMs")
    suspend fun minutesBetween(from: String, to: String): List<BandMinuteEntity>

    @Insert suspend fun insertBreak(b: BreakEntity): Long
    @Insert suspend fun insertBreaks(b: List<BreakEntity>)
    @Update suspend fun updateBreak(b: BreakEntity)

    @Query("SELECT * FROM rest_break WHERE dateKey BETWEEN :from AND :to ORDER BY startMs")
    fun observeBreaksBetween(from: String, to: String): Flow<List<BreakEntity>>

    @Query("SELECT * FROM rest_break WHERE endMs IS NULL ORDER BY startMs DESC LIMIT 1")
    suspend fun openBreak(): BreakEntity?

    @Query("DELETE FROM band_minute WHERE pretend = 1") suspend fun clearPretendMinutes()
    @Query("DELETE FROM rest_break WHERE pretend = 1") suspend fun clearPretendBreaks()
    @Query("SELECT COUNT(*) FROM band_minute WHERE pretend = 1 AND dateKey < :today") suspend fun pretendHistoryCount(today: String): Int

    @Insert suspend fun insertPain(p: PainCheckEntity)
    @Query("SELECT * FROM pain_check ORDER BY atMs DESC LIMIT 1") fun observeLastPain(): Flow<PainCheckEntity?>
}

fun BandMinuteEntity.toReading() = MinuteReading(timeMs, heartRate, hrvMs, worn, runCatching { EffortLevel.valueOf(level) }.getOrDefault(EffortLevel.NO_BAND))

class HealthRepository(private val db: AppDatabase) {
    val dao = db.healthDao()

    fun minutesOn(dateKey: String) = dao.observeMinutes(dateKey)

    /** Band data added up per day, for every day in a range (calendar, trends, score). */
    fun daysBetween(from: String, to: String, s: HealthSettings = HealthSettings.PLACEHOLDER): Flow<Map<String, DayHealth>> =
        combine(dao.observeMinutesBetween(from, to), dao.observeBreaksBetween(from, to)) { minutes, breaks ->
            val breaksByDay = breaks.filter { it.endMs != null }.groupBy { it.dateKey }
            minutes.groupBy { it.dateKey }.mapValues { (day, ms) ->
                DayHealthCalc.from(ms.map { it.toReading() }, breaksByDay[day].orEmpty().map { (it.endMs!! - it.startMs) / 60_000.0 }, s)
            }
        }

    fun breaksBetween(from: String, to: String) = dao.observeBreaksBetween(from, to)

    suspend fun startBreak(nowMs: Long, pretend: Boolean): Long =
        dao.openBreak()?.id ?: dao.insertBreak(BreakEntity(startMs = nowMs, endMs = null, dateKey = DateKeys.of(nowMs), pretend = pretend))

    suspend fun endBreak(nowMs: Long) { dao.openBreak()?.let { dao.updateBreak(it.copy(endMs = nowMs)) } }

    val lastPainCheck: Flow<PainCheckEntity?> = dao.observeLastPain()
    suspend fun savePain(areas: Set<String>, nowMs: Long) = dao.insertPain(PainCheckEntity(atMs = nowMs, areas = areas.sorted().joinToString(",")))

    suspend fun clearPretend() { dao.clearPretendMinutes(); dao.clearPretendBreaks() }
}

/** Shortcut used by screens: one day's band totals. */
fun HealthRepository.dayOn(dateKey: String): Flow<DayHealth?> = daysBetween(dateKey, dateKey).map { it[dateKey] }
