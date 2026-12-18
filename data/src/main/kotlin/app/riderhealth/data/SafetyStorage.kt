package app.riderhealth.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One Rider mode shift. endMs is null while the shift is going. */
@Entity(tableName = "shift")
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startMs: Long,
    val endMs: Long? = null,
    val km: Double = 0.0,
)

/**
 * Something that happened on a shift: a crash check, an SOS, an alert.
 * kind: JOLT, TUMBLE, SUDDEN_STOP (comma-separated when several), SOS or PRETEND_CRASH.
 * outcome: LOGGED (score too low), RODE_ON, IM_OK, SENT, TEST_NOT_SENT, WAITING_SIGNAL.
 */
@Entity(tableName = "safety_event")
data class SafetyEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMs: Long,
    val kind: String,
    val score: Int,
    val outcome: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val speedKmh: Double? = null,
)

@Dao
interface SafetyDao {
    @Insert suspend fun insertShift(s: ShiftEntity): Long
    @Update suspend fun updateShift(s: ShiftEntity)
    @Query("SELECT * FROM shift WHERE endMs IS NULL ORDER BY startMs DESC LIMIT 1") suspend fun openShift(): ShiftEntity?
    @Query("SELECT * FROM shift ORDER BY startMs DESC LIMIT 50") fun observeShifts(): Flow<List<ShiftEntity>>

    @Insert suspend fun insertEvent(e: SafetyEventEntity): Long
    @Update suspend fun updateEvent(e: SafetyEventEntity)
    @Query("SELECT * FROM safety_event WHERE id = :id") suspend fun event(id: Long): SafetyEventEntity?
    @Query("SELECT * FROM safety_event ORDER BY atMs DESC LIMIT 100") fun observeEvents(): Flow<List<SafetyEventEntity>>
}

class SafetyRepository(db: AppDatabase) {
    val dao = db.safetyDao()
    val shifts = dao.observeShifts()
    val events = dao.observeEvents()
}
