package app.riderhealth.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyScoreTest {
    private val man = BodyProfile(30, Sex.MALE, 175.0, 70.0, WorkType.DELIVERY_RIDER)
    private val t = TargetCalculator.calculate(man)

    @Test fun emptyDayIsGrey() {
        val r = DailyScore.calculate(t, DaySummary(emptyList(), emptyList()))
        assertNull(r.score)
        assertEquals(DayColour.GREY, r.colour)
    }

    @Test fun perfectFoodAndDrinksScore100WhenEffortNotMeasured() {
        val meals = listOf(MealEntry("x", Nutrients(kcal = 2600.0, proteinG = 80.0), 0L))
        val drinks = listOf(DrinkEntry(DrinkKind.WATER, 10.0, 0L)) // 2500 ml ≥ 2100 ml low target
        val r = DailyScore.calculate(t, DaySummary(meals, drinks))
        assertEquals(100, r.score)
        assertEquals(DayColour.GREEN, r.colour)
        assertNull(r.parts.first { it.name == ScorePart.Part.EFFORT }.earned)
    }

    @Test fun halfCaloriesNoWater() {
        // kcal 25 × (1253/2506) = 12.5; protein 10 × 35/70 = 5; water 0; moderation 5 → 22.5 of 50 = 45
        val low = t.calories.low
        val meals = listOf(MealEntry("x", Nutrients(kcal = low / 2, proteinG = 35.0), 0L))
        val r = DailyScore.calculate(t, DaySummary(meals, emptyList()))
        assertEquals(45, r.score)
        assertEquals(DayColour.RED, r.colour)
    }

    @Test fun effortAndBreaksCountWhenMeasured() {
        val meals = listOf(MealEntry("x", Nutrients(kcal = 2600.0, proteinG = 80.0), 0L))
        val drinks = listOf(DrinkEntry(DrinkKind.WATER, 10.0, 0L))
        val r = DailyScore.calculate(t, DaySummary(meals, drinks), effortShareInSafeRange = 0.5, breaksTakenShare = 0.0)
        // 50 + 12.5 + 0 = 62.5 of 100
        assertEquals(63, r.score)
        assertEquals(DayColour.YELLOW, r.colour)
    }
}
