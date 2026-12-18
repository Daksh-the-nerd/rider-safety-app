package app.riderhealth.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class EngagementTest {
    private val today = LocalDate.of(2026, 12, 18)
    private fun days(vararg back: Int) = back.map { today.minusDays(it.toLong()) }.toSet()

    @Test fun streakCountsFromTodayOrYesterday() {
        assertEquals(3, Streak.current(days(0, 1, 2, 4), today))
        // Nothing logged yet today: yesterday's run still counts.
        assertEquals(2, Streak.current(days(1, 2, 4), today))
        assertEquals(0, Streak.current(days(2, 3), today))
        assertEquals(3, Streak.longest(days(0, 1, 2, 4, 5)))
    }

    @Test fun badges() {
        val logged = (0 until 8).map { today.minusDays(it.toLong()) }.toSet()
        val got = BadgeRules.earned(BadgeInputs(logged, 5, 4, 10, 30, 3, mapOf(YearMonth.of(2026, 12) to 8)))
        assertEquals(setOf(Badge.FIRST_WEEK, Badge.STREAK_7, Badge.WATER_HERO, Badge.BREAKS_10, Badge.COOL_HEAD), got)
        assertTrue(BadgeRules.earned(BadgeInputs(emptySet(), 0, 0, 0, 0, 0, emptyMap())).isEmpty())
    }

    @Test fun goalsIgnoreBreaksWithoutBand() {
        val t = TargetCalculator.calculate(BodyProfile(30, Sex.MALE, 175.0, 70.0, WorkType.DELIVERY_RIDER))
        val empty = DaySummary(emptyList(), emptyList())
        val g = GoalProgress.of(t, empty, null)
        assertEquals(null, g.breaks)
        assertFalse(g.allDone)
        assertTrue(GoalProgress(1.1, 1.0, null).allDone)
        assertFalse(GoalProgress(1.1, 1.0, 0.5).allDone)
    }
}
