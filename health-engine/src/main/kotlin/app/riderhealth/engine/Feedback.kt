package app.riderhealth.engine

/**
 * Feedback is returned as codes with numbers, not sentences,
 * so the app can show it in any language.
 *
 * Wording rules (docs/nutrition-spec.md, section 5): friendly, no shaming,
 * and never a suggestion to eat very little.
 */
sealed interface Feedback {
    /** Still below the calorie range: about [kcalLeft] to go. */
    data class KcalLeft(val kcalLeft: Int) : Feedback
    /** Inside the calorie range. */
    data object OnTarget : Feedback
    /** Above the calorie range. Neutral wording only. */
    data object AboveRange : Feedback
    /** Protein is behind for this time of day. [suggestions] fit the person's preferences. */
    data class LowProtein(val suggestions: List<ProteinFood>) : Feedback
    /** Sugar today is above the gentle-note level. */
    data class HighSugar(val sugarG: Int) : Feedback
    /** Caffeine today is above the gentle-note level. */
    data class HighCaffeine(val caffeineMg: Int) : Feedback
}

/** Simple, affordable protein foods the app can suggest. */
enum class ProteinFood { DAL, CHICKPEAS, EGGS, CHICKEN, FISH, YOGHURT, PANEER, LABNEH, MILK, PEANUTS, LENTIL_SOUP, BEANS }

object ProteinSuggestions {
    /** Up to [max] suggestions that fit the diets and avoid the allergens. */
    fun forPreferences(prefs: FoodPreferences, max: Int = 4): List<ProteinFood> =
        ProteinFood.entries.filter { fits(it, prefs) }.take(max)

    fun fits(food: ProteinFood, prefs: FoodPreferences): Boolean {
        val d = prefs.diets
        val isMeat = food == ProteinFood.CHICKEN
        val isFish = food == ProteinFood.FISH
        val isEgg = food == ProteinFood.EGGS
        val isDairy = food in setOf(ProteinFood.YOGHURT, ProteinFood.PANEER, ProteinFood.LABNEH, ProteinFood.MILK)
        if ((Diet.VEGETARIAN in d || Diet.JAIN in d || Diet.VEGAN in d) && (isMeat || isFish || isEgg)) return false
        if (Diet.VEGAN in d && isDairy) return false
        val a = prefs.allergens
        if (Allergen.EGG in a && isEgg) return false
        if (Allergen.DAIRY in a && isDairy) return false
        if (Allergen.FISH in a && isFish) return false
        if (Allergen.PEANUT in a && food == ProteinFood.PEANUTS) return false
        return true
    }
}

object FeedbackEngine {
    /**
     * Feedback after a meal or drink is logged.
     * @param hourOfDay local hour now (0–23), used to judge whether protein is behind.
     */
    fun afterLogging(
        targets: DailyTargets,
        day: DaySummary,
        prefs: FoodPreferences,
        hourOfDay: Int,
        settings: NutritionSettings = NutritionSettings.PLACEHOLDER,
    ): List<Feedback> {
        val out = mutableListOf<Feedback>()
        val n = day.nutrients
        out += when {
            n.kcal < targets.calories.low -> Feedback.KcalLeft(roundTo50(targets.calories.middle - n.kcal))
            n.kcal <= targets.calories.high -> Feedback.OnTarget
            else -> Feedback.AboveRange
        }
        val expectedShare = expectedShareByHour(hourOfDay)
        if (expectedShare > 0 && n.proteinG < targets.proteinG.low * expectedShare * 0.6) {
            out += Feedback.LowProtein(ProteinSuggestions.forPreferences(prefs))
        }
        if (n.sugarG > settings.sugarNoteAboveG) out += Feedback.HighSugar(n.sugarG.toInt())
        if (day.caffeineMg > settings.caffeineNoteAboveMg) out += Feedback.HighCaffeine(day.caffeineMg.toInt())
        return out
    }

    /** Roughly how much of the day's food is usually eaten by this hour. Before noon we don't judge. */
    internal fun expectedShareByHour(hour: Int): Double = when {
        hour < 12 -> 0.0
        hour < 16 -> 0.4
        hour < 20 -> 0.65
        else -> 0.85
    }

    private fun roundTo50(v: Double): Int = (Math.round(v / 50.0) * 50).toInt().coerceAtLeast(50)
}
