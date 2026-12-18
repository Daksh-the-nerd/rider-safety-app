package app.riderhealth.app

import android.app.Application
import app.riderhealth.data.AppDatabase
import app.riderhealth.data.FoodRepository
import app.riderhealth.data.HealthRepository
import app.riderhealth.data.LogRepository
import app.riderhealth.health.HealthMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import app.riderhealth.data.ProfileRepository
import app.riderhealth.nutrition.MealGapReminder

/** Creates the shared pieces once. Each screen gets only the repositories it needs. */
open class RiderHealthApp : Application() {
    val db by lazy { AppDatabase.get(this) }
    val profileRepo by lazy { ProfileRepository(db) }
    val foodRepo by lazy { FoodRepository(this, db) }
    val logRepo by lazy { LogRepository(db) }
    val healthRepo by lazy { HealthRepository(db) }
    /** Reads the band and raises health alerts while the app is open. */
    val monitor by lazy { HealthMonitor(this, profileRepo, healthRepo, CoroutineScope(SupervisorJob() + Dispatchers.Main)) }

    override fun onCreate() {
        super.onCreate()
        MealGapReminder.schedule(this)
    }
}
