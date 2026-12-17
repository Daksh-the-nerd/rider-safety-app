package app.riderhealth.engine

object MealGap {
    private const val HOUR_MS = 3_600_000L

    /**
     * Whether to send a gentle "time to eat" reminder now.
     * @param lastMealMillis time of the last logged meal today, or null if none yet.
     * @param dayStartMillis start of today's awake window, used when nothing is logged yet.
     * @param lastReminderMillis time of the last reminder, or null.
     * @param hourOfDay local hour now.
     */
    fun shouldRemind(
        nowMillis: Long,
        hourOfDay: Int,
        lastMealMillis: Long?,
        dayStartMillis: Long,
        lastReminderMillis: Long?,
        settings: NutritionSettings = NutritionSettings.PLACEHOLDER,
    ): Boolean {
        if (hourOfDay < settings.awakeFromHour || hourOfDay >= settings.awakeUntilHour) return false
        val since = lastMealMillis ?: dayStartMillis
        if (nowMillis - since < (settings.mealGapHours * HOUR_MS).toLong()) return false
        if (lastReminderMillis != null &&
            nowMillis - lastReminderMillis < (settings.mealGapMinRepeatHours * HOUR_MS).toLong()
        ) return false
        return true
    }
}
