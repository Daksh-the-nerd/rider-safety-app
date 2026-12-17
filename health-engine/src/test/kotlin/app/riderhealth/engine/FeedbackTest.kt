package app.riderhealth.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTest {
    private val man = BodyProfile(30, Sex.MALE, 175.0, 70.0, WorkType.DELIVERY_RIDER)
    private val targets = TargetCalculator.calculate(man) // about 2506–2770 kcal, protein ≥ 70 g
    private fun meal(kcal: Double, protein: Double = 0.0, sugar: Double = 0.0) =
        MealEntry("test", Nutrients(kcal = kcal, proteinG = protein, sugarG = sugar), 0L)

    @Test fun kcalLeftWhenBelowRange() {
        val day = DaySummary(listOf(meal(1000.0, 40.0)), emptyList())
        val fb = FeedbackEngine.afterLogging(targets, day, FoodPreferences(), 10)
        val left = fb.filterIsInstance<Feedback.KcalLeft>().single()
        // middle ≈ 2638 → about 1638 left, rounded to 50
        assertEquals(1650, left.kcalLeft)
    }

    @Test fun onTargetAndAboveRange() {
        assertTrue(Feedback.OnTarget in FeedbackEngine.afterLogging(targets, DaySummary(listOf(meal(2600.0, 80.0)), emptyList()), FoodPreferences(), 21))
        assertTrue(Feedback.AboveRange in FeedbackEngine.afterLogging(targets, DaySummary(listOf(meal(3500.0, 80.0)), emptyList()), FoodPreferences(), 21))
    }

    @Test fun noProteinJudgementBeforeNoon() {
        val fb = FeedbackEngine.afterLogging(targets, DaySummary(listOf(meal(300.0, 2.0)), emptyList()), FoodPreferences(), 9)
        assertTrue(fb.none { it is Feedback.LowProtein })
    }

    @Test fun lowProteinInEveningWithVegetarianSuggestions() {
        val prefs = FoodPreferences(diets = setOf(Diet.VEGETARIAN))
        val fb = FeedbackEngine.afterLogging(targets, DaySummary(listOf(meal(1500.0, 10.0)), emptyList()), prefs, 19)
        val low = fb.filterIsInstance<Feedback.LowProtein>().single()
        assertFalse(ProteinFood.CHICKEN in low.suggestions)
        assertFalse(ProteinFood.EGGS in low.suggestions)
        assertTrue(ProteinFood.DAL in low.suggestions)
    }

    @Test fun veganAndAllergiesExcludeDairy() {
        val vegan = ProteinSuggestions.forPreferences(FoodPreferences(diets = setOf(Diet.VEGAN)), max = 20)
        assertTrue(vegan.none { it in setOf(ProteinFood.YOGHURT, ProteinFood.PANEER, ProteinFood.MILK, ProteinFood.LABNEH) })
        val noDairy = ProteinSuggestions.forPreferences(FoodPreferences(allergens = setOf(Allergen.DAIRY)), max = 20)
        assertFalse(ProteinFood.YOGHURT in noDairy)
        assertTrue(ProteinFood.CHICKEN in noDairy)
    }

    @Test fun sugarAndCaffeineNotes() {
        val drinks = listOf(DrinkEntry(DrinkKind.COLA, 2.0, 0L), DrinkEntry(DrinkKind.COFFEE, 4.0, 0L))
        val fb = FeedbackEngine.afterLogging(targets, DaySummary(emptyList(), drinks), FoodPreferences(), 15)
        assertTrue(fb.any { it is Feedback.HighSugar && it.sugarG == 70 })
        assertTrue(fb.any { it is Feedback.HighCaffeine && it.caffeineMg == 448 })
    }

    @Test fun drinksCountTowardsCaloriesAndWater() {
        val day = DaySummary(emptyList(), listOf(DrinkEntry(DrinkKind.WATER, 4.0, 0L), DrinkEntry(DrinkKind.JUICE, 1.0, 0L)))
        assertEquals(1230.0, day.waterMl, 0.001)
        assertEquals(110.0, day.nutrients.kcal, 0.001)
        assertEquals(22.0, day.nutrients.sugarG, 0.001)
    }
}
