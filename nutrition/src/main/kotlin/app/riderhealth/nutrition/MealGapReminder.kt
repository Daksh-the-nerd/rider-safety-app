package app.riderhealth.nutrition

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.riderhealth.data.AppDatabase
import app.riderhealth.data.DateKeys
import app.riderhealth.data.LogRepository
import app.riderhealth.engine.MealGap
import app.riderhealth.engine.NutritionSettings
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Checks once an hour whether a gentle "time to eat" reminder is due (docs/nutrition-spec.md, section 6). */
class MealGapWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val db = AppDatabase.get(applicationContext)
        val profile = db.profileDao().get() ?: return Result.success()
        if (!profile.onboardingDone) return Result.success()

        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val settings = NutritionSettings.PLACEHOLDER
        val dayStart = LocalDate.now(zone).atTime(settings.awakeFromHour, 0).atZone(zone).toInstant().toEpochMilli()
        val lastMeal = LogRepository(db).daySummaryNow(DateKeys.today()).lastMealMillis
        val store = applicationContext.getSharedPreferences("meal_gap", Context.MODE_PRIVATE)
        val lastReminder = store.getLong("last", 0L).takeIf { it > 0 }

        if (MealGap.shouldRemind(now, LocalTime.now(zone).hour, lastMeal, dayStart, lastReminder, settings)) {
            if (MealGapReminder.notify(applicationContext)) store.edit().putLong("last", now).apply()
        }
        return Result.success()
    }
}

object MealGapReminder {
    private const val CHANNEL = "meal_gap"
    private const val WORK = "meal_gap_check"

    /** Starts the hourly check. Safe to call every time the app opens. */
    fun schedule(context: Context) {
        createChannel(context)
        val request = PeriodicWorkRequestBuilder<MealGapWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.meal_gap_channel), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Shows the reminder. Returns false if notifications are not allowed. */
    fun notify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pending = open?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.meal_gap_title))
            .setContentText(context.getString(R.string.meal_gap_text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.meal_gap_text)))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1001, n)
        return true
    }
}
