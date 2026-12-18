package app.riderhealth.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Colour of a day on the calendar. */
enum class DayColour { GREEN, YELLOW, RED, GREY }

/** One part of the score. [earned] is null when the part is not measured yet. */
data class ScorePart(val name: Part, val max: Int, val earned: Double?) {
    enum class Part { FOOD, DRINKS, EFFORT, BREAKS }
}

data class DailyScoreResult(val score: Int?, val parts: List<ScorePart>, val colour: DayColour)

/**
 * End-of-day score out of 100 (docs/nutrition-spec.md, section 9).
 * Proposed split, to be agreed: food 35, drinks 15, effort 25, breaks 25.
 * Parts not measured yet (effort and breaks need the band and Rider mode) are left out,
 * and the score is scaled to the parts that were measured, so they never count against the person.
 */
object DailyScore {
    const val FOOD_MAX = 35
    const val DRINKS_MAX = 15
    const val EFFORT_MAX = 25
    const val BREAKS_MAX = 25

    fun calculate(
        targets: DailyTargets,
        day: DaySummary,
        effortShareInSafeRange: Double? = null,
        breaksTakenShare: Double? = null,
        settings: NutritionSettings = NutritionSettings.PLACEHOLDER,
    ): DailyScoreResult {
        if (!day.hasData && effortShareInSafeRange == null && breaksTakenShare == null) {
            return DailyScoreResult(null, emptyParts(), DayColour.GREY)
        }
        val n = day.nutrients
        // Food: 25 for calories in range, 10 for protein.
        val kcalPoints = 25.0 * when {
            n.kcal < targets.calories.low -> n.kcal / targets.calories.low
            n.kcal <= targets.calories.high -> 1.0
            // Gentle: lose points slowly above the range, never below half.
            else -> max(0.5, 1.0 - (n.kcal - targets.calories.high) / targets.calories.high)
        }
        val proteinPoints = 10.0 * min(1.0, n.proteinG / targets.proteinG.low)
        // Drinks: 10 for water, 5 for keeping sugar and caffeine moderate.
        val waterPoints = 10.0 * min(1.0, day.waterMl / targets.waterMl.low)
        val sugarOk = n.sugarG <= settings.sugarNoteAboveG
        val caffeineOk = day.caffeineMg <= settings.caffeineNoteAboveMg
        val moderationPoints = 2.5 * (if (sugarOk) 1 else 0) + 2.5 * (if (caffeineOk) 1 else 0)

        val parts = listOf(
            // A day with nothing logged counts food and drinks as not measured, not as zero.
            ScorePart(ScorePart.Part.FOOD, FOOD_MAX, if (day.hasData) kcalPoints + proteinPoints else null),
            ScorePart(ScorePart.Part.DRINKS, DRINKS_MAX, if (day.hasData) waterPoints + moderationPoints else null),
            ScorePart(ScorePart.Part.EFFORT, EFFORT_MAX, effortShareInSafeRange?.let { EFFORT_MAX * it.coerceIn(0.0, 1.0) }),
            ScorePart(ScorePart.Part.BREAKS, BREAKS_MAX, breaksTakenShare?.let { BREAKS_MAX * it.coerceIn(0.0, 1.0) }),
        )
        val measured = parts.filter { it.earned != null }
        val possible = measured.sumOf { it.max }
        val earned = measured.sumOf { it.earned!! }
        val score = ((earned / possible) * 100.0).roundToInt().coerceIn(0, 100)
        return DailyScoreResult(score, parts, colourFor(score))
    }

    fun colourFor(score: Int?): DayColour = when {
        score == null -> DayColour.GREY
        score >= 80 -> DayColour.GREEN
        score >= 60 -> DayColour.YELLOW
        else -> DayColour.RED
    }

    private fun emptyParts() = listOf(
        ScorePart(ScorePart.Part.FOOD, FOOD_MAX, null),
        ScorePart(ScorePart.Part.DRINKS, DRINKS_MAX, null),
        ScorePart(ScorePart.Part.EFFORT, EFFORT_MAX, null),
        ScorePart(ScorePart.Part.BREAKS, BREAKS_MAX, null),
    )
}
