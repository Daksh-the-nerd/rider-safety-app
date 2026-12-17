package app.riderhealth.app

import android.app.Application
import app.riderhealth.data.AppDatabase
import app.riderhealth.data.FoodRepository
import app.riderhealth.data.LogRepository
import app.riderhealth.data.ProfileRepository
import app.riderhealth.nutrition.MealGapReminder

/** Creates the shared pieces once. Each screen gets only the repositories it needs. */
open class RiderHealthApp : Application() {
    val db by lazy { AppDatabase.get(this) }
    val profileRepo by lazy { ProfileRepository(db) }
    val foodRepo by lazy { FoodRepository(this, db) }
    val logRepo by lazy { LogRepository(db) }

    override fun onCreate() {
        super.onCreate()
        MealGapReminder.schedule(this)
    }
}
