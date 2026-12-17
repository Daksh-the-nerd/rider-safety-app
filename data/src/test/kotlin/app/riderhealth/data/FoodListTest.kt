package app.riderhealth.data

import app.riderhealth.engine.Allergen
import app.riderhealth.engine.Diet
import app.riderhealth.engine.FoodPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FoodListTest {
    private val foods = FoodListParser.parse(File("src/main/assets/foods.json").readText())
    private fun food(id: String) = foods.first { it.id == id }

    @Test fun everyFoodIsComplete() {
        assertTrue(foods.size >= 100)
        foods.forEach {
            assertTrue(it.id, it.name.isNotBlank() && it.portion.isNotBlank() && it.source.isNotBlank())
            assertTrue(it.id, it.kcal > 0 && it.proteinG >= 0 && it.carbsG >= 0 && it.fatG >= 0)
            assertTrue(it.id, it.meat in setOf("none", "chicken", "beef", "lamb", "fish", "egg", "pork"))
            FoodRules.allergensOf(it) // must parse
        }
        assertEquals(foods.size, foods.map { it.id }.toSet().size)
    }

    @Test fun allergenNamesAreValid() {
        foods.forEach { f ->
            val names = f.allergens.split(',').filter { it.isNotBlank() }
            assertEquals(f.id, names.size, FoodRules.allergensOf(f).size)
        }
    }

    @Test fun searchFindsAliases() {
        val r = FoodRules.search(foods, "chawal", FoodPreferences())
        assertTrue(r.any { it.id == "rice_cup" })
        assertTrue(FoodRules.search(foods, "shawarma", FoodPreferences()).first().name.contains("shawarma", ignoreCase = true))
    }

    @Test fun dietRules() {
        val veg = setOf(Diet.VEGETARIAN)
        assertFalse(FoodRules.fitsDiets(food("chicken_biryani"), veg))
        assertFalse(FoodRules.fitsDiets(food("boiled_egg"), veg))
        assertTrue(FoodRules.fitsDiets(food("dal"), veg))
        assertFalse(FoodRules.fitsDiets(food("dal"), setOf(Diet.JAIN)))       // onion and garlic
        assertTrue(FoodRules.fitsDiets(food("idli"), setOf(Diet.JAIN)))
        assertFalse(FoodRules.fitsDiets(food("dahi"), setOf(Diet.VEGAN)))
        assertFalse(FoodRules.fitsDiets(food("nihari"), setOf(Diet.NO_BEEF)))
        assertTrue(FoodRules.fitsDiets(food("chicken_curry"), setOf(Diet.HALAL)))
    }

    @Test fun matchingFoodsComeFirst() {
        val prefs = FoodPreferences(diets = setOf(Diet.VEGETARIAN), allergens = setOf(Allergen.GLUTEN))
        val r = FoodRules.search(foods, "biryani", prefs)
        assertEquals("veg_biryani", r.first().id)
        val fit = FoodRules.fit(food("roti"), prefs)
        assertTrue(Allergen.GLUTEN in fit.allergensFound)
    }
}
