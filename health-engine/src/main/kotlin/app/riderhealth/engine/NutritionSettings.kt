package app.riderhealth.engine

/**
 * Every number a dietitian or doctor should decide lives here, in one place.
 *
 * IMPORTANT: these are PLACEHOLDER starting values for testing only.
 * They must be set by a dietitian before real users rely on them
 * (see docs/nutrition-spec.md, sections 2 and 12).
 */
data class NutritionSettings(
    /** Calorie target is shown as total need plus or minus this share (0.05 = 5%). */
    val calorieRangeShare: Double = 0.05,
    /** Protein grams per kilogram of body weight, low and high. */
    val proteinGPerKgLow: Double = 1.0,
    val proteinGPerKgHigh: Double = 1.4,
    /** Share of calories from carbohydrate, low and high. */
    val carbShareLow: Double = 0.45,
    val carbShareHigh: Double = 0.60,
    /** Share of calories from fat, low and high. */
    val fatShareLow: Double = 0.20,
    val fatShareHigh: Double = 0.35,
    /** Everyday water need in millilitres per kilogram, low and high. */
    val waterMlPerKgLow: Double = 30.0,
    val waterMlPerKgHigh: Double = 35.0,
    /** Free sugars per day above which the app notes it gently. */
    val sugarNoteAboveG: Double = 50.0,
    /** Caffeine per day above which the app notes it gently. */
    val caffeineNoteAboveMg: Double = 400.0,
    /** Hours without food (while awake) before a meal-gap reminder. */
    val mealGapHours: Double = 6.0,
    /** Never remind more often than this. */
    val mealGapMinRepeatHours: Double = 2.0,
    /** Reminders only between these hours of the day. */
    val awakeFromHour: Int = 8,
    val awakeUntilHour: Int = 22,
) {
    companion object {
        val PLACEHOLDER = NutritionSettings()
    }
}
