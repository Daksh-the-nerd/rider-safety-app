package app.riderhealth.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class, EmergencyContactEntity::class, FoodEntity::class, FoodLogEntity::class, DrinkLogEntity::class,
        BandMinuteEntity::class, BreakEntity::class, PainCheckEntity::class,
        ShiftEntity::class, SafetyEventEntity::class,
    ],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun foodDao(): FoodDao
    abstract fun logDao(): LogDao
    abstract fun healthDao(): HealthDao
    abstract fun safetyDao(): SafetyDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        /** One shared database for the whole app (screens and background reminders). */
        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "riderhealth.db")
                    .build().also { instance = it }
            }
    }
}
