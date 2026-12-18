package app.riderhealth.engine

import java.time.LocalDate
import java.time.YearMonth

/** Days in a row with something logged. Missing a goal does not break it; a day with nothing logged does. */
object Streak {
    /** Counts back from today, or from yesterday if nothing is logged yet today. */
    fun current(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    fun longest(days: Set<LocalDate>): Int {
        var best = 0
        days.forEach { d ->
            if (d.minusDays(1) !in days) {
                var n = 0
                var x = d
                while (x in days) { n++; x = x.plusDays(1) }
                best = maxOf(best, n)
            }
        }
        return best
    }
}

enum class Badge { FIRST_WEEK, STREAK_7, WATER_HERO, BREAKS_10, PROTEIN_PRO, STREAK_30, COOL_HEAD, MEALS_100, RIDER_OF_MONTH }

/** What the badges are worked out from. */
data class BadgeInputs(
    val loggedDays: Set<LocalDate>,
    val waterGoalDays: Int,
    val proteinGoalDays: Int,
    val breaksTaken: Int,
    val meals: Int,
    /** Times "I have stopped" was tapped on a heat alert. */
    val heatStops: Int,
    /** Days with every goal done, per month. */
    val allDoneDaysByMonth: Map<YearMonth, Int>,
)

/**
 * The badge rules. Starting values, listed in the "Rider Health: things to confirm" doc.
 */
object BadgeRules {
    const val FIRST_WEEK_DAYS = 7
    const val STREAK_SHORT = 7
    const val STREAK_LONG = 30
    const val WATER_HERO_DAYS = 5
    const val PROTEIN_PRO_DAYS = 5
    const val BREAKS = 10
    const val MEALS = 100
    const val COOL_HEAD_STOPS = 3
    const val RIDER_OF_MONTH_DAYS = 20

    fun earned(i: BadgeInputs): Set<Badge> = buildSet {
        val longest = Streak.longest(i.loggedDays)
        if (i.loggedDays.size >= FIRST_WEEK_DAYS) add(Badge.FIRST_WEEK)
        if (longest >= STREAK_SHORT) add(Badge.STREAK_7)
        if (i.waterGoalDays >= WATER_HERO_DAYS) add(Badge.WATER_HERO)
        if (i.breaksTaken >= BREAKS) add(Badge.BREAKS_10)
        if (i.proteinGoalDays >= PROTEIN_PRO_DAYS) add(Badge.PROTEIN_PRO)
        if (longest >= STREAK_LONG) add(Badge.STREAK_30)
        if (i.heatStops >= COOL_HEAD_STOPS) add(Badge.COOL_HEAD)
        if (i.meals >= MEALS) add(Badge.MEALS_100)
        if ((i.allDoneDaysByMonth.values.maxOrNull() ?: 0) >= RIDER_OF_MONTH_DAYS) add(Badge.RIDER_OF_MONTH)
    }
}

/** Today's three goals, each 0 to 1. Breaks is null when the band was not worn today. */
data class GoalProgress(val food: Double, val water: Double, val breaks: Double?) {
    val allDone: Boolean get() = food >= 1.0 && water >= 1.0 && (breaks == null || breaks >= 1.0)

    companion object {
        fun of(targets: DailyTargets, day: DaySummary, health: DayHealth?): GoalProgress = GoalProgress(
            food = day.nutrients.kcal / targets.calories.low,
            water = day.waterMl / targets.waterMl.low,
            breaks = health?.takeIf { it.wornMinutes > 0 }?.let { h -> if (h.breaksExpected == 0) 1.0 else h.breaksTaken.toDouble() / h.breaksExpected },
        )
    }
}

/** The weekly summary: last Monday to Sunday. */
data class WeekSummary(
    val bestDay: LocalDate?,
    val bestScore: Int?,
    val daysLogged: Int,
    val waterDays: Int,
    val breaks: Int,
    val newBadges: Int,
)
