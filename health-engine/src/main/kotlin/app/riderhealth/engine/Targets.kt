package app.riderhealth.engine

/** Today's targets, all as ranges. */
data class DailyTargets(
    val restingKcal: Double,
    val burnedKcal: Double,
    val calories: Range,
    val proteinG: Range,
    val carbsG: Range,
    val fatG: Range,
    val waterMl: Range,
)

object Mifflin {
    /**
     * Resting calories per day (Mifflin–St Jeor formula):
     * 10 × weight(kg) + 6.25 × height(cm) − 5 × age + 5 (men) or − 161 (women).
     */
    fun restingKcal(p: BodyProfile): Double =
        10.0 * p.weightKg + 6.25 * p.heightCm - 5.0 * p.ageYears + if (p.sex == Sex.MALE) 5.0 else -161.0
}

/**
 * Calories burned through work and movement.
 *
 * Until the band is connected (stage 2) this is a simple estimate from the type of work,
 * using a physical activity level (PAL): total need = resting × PAL.
 * PLACEHOLDER values, to be replaced by band data.
 */
object ActivityEstimate {
    fun physicalActivityLevel(work: WorkType): Double = when (work) {
        WorkType.DELIVERY_RIDER -> 1.6
        WorkType.OUTDOOR_WORKER -> 1.8
        WorkType.INDOOR_WORK -> 1.4
        WorkType.OTHER -> 1.5
    }

    fun burnedKcal(p: BodyProfile): Double =
        Mifflin.restingKcal(p) * (physicalActivityLevel(p.workType) - 1.0)
}

object TargetCalculator {
    /**
     * Works out today's targets.
     * @param burnedKcal calories burned today; null uses the estimate from the type of work.
     * @param sweatLossMl extra water lost through sweat (from the band, stage 2); 0 until then.
     */
    fun calculate(
        profile: BodyProfile,
        settings: NutritionSettings = NutritionSettings.PLACEHOLDER,
        burnedKcal: Double? = null,
        sweatLossMl: Double = 0.0,
    ): DailyTargets {
        val resting = Mifflin.restingKcal(profile)
        val burned = burnedKcal ?: ActivityEstimate.burnedKcal(profile)
        val total = resting + burned
        val calories = Range(total * (1 - settings.calorieRangeShare), total * (1 + settings.calorieRangeShare))
        val protein = Range(profile.weightKg * settings.proteinGPerKgLow, profile.weightKg * settings.proteinGPerKgHigh)
        val carbs = Range(total * settings.carbShareLow / 4.0, total * settings.carbShareHigh / 4.0)
        val fat = Range(total * settings.fatShareLow / 9.0, total * settings.fatShareHigh / 9.0)
        val water = Range(
            profile.weightKg * settings.waterMlPerKgLow + sweatLossMl,
            profile.weightKg * settings.waterMlPerKgHigh + sweatLossMl,
        )
        return DailyTargets(resting, burned, calories, protein, carbs, fat, water)
    }
}
