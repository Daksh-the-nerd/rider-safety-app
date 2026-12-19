package app.riderhealth.data

import app.riderhealth.engine.Allergen
import app.riderhealth.engine.Diet
import app.riderhealth.engine.FoodPreferences

/** Why a food might not suit someone. Shown as a small label, never hidden. */
data class FoodFit(val fitsDiet: Boolean, val allergensFound: Set<Allergen>) {
    val isGood: Boolean get() = fitsDiet && allergensFound.isEmpty()
}

object FoodRules {
    fun allergensOf(food: FoodEntity): Set<Allergen> =
        food.allergens.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            .mapNotNull { runCatching { Allergen.valueOf(it.uppercase()) }.getOrNull() }.toSet()

    /**
     * Whether a food fits the person's diets.
     * Vegetarian here means no meat, fish or egg (common in South Asia); eggs are a separate choice.
     */
    fun fitsDiets(food: FoodEntity, diets: Set<Diet>): Boolean {
        val meat = food.meat
        val isAnimal = meat != "none"
        val isFleshOrEgg = meat in setOf("chicken", "beef", "lamb", "fish", "pork", "egg")
        val hasDairy = "dairy" in food.allergens
        if ((Diet.HALAL in diets || Diet.NO_PORK in diets) && meat == "pork") return false
        if (Diet.NO_BEEF in diets && meat == "beef") return false
        if (Diet.VEGETARIAN in diets && isFleshOrEgg) return false
        if (Diet.VEGAN in diets && (isAnimal || hasDairy)) return false
        if (Diet.JAIN in diets && (isFleshOrEgg || food.rootVeg)) return false
        return true
    }

    fun fit(food: FoodEntity, prefs: FoodPreferences): FoodFit =
        FoodFit(fitsDiets(food, prefs.diets), allergensOf(food) intersect prefs.allergens)

    /** Search by name or other names, best matches first, foods that fit the person first. */
    fun search(foods: List<FoodEntity>, query: String, prefs: FoodPreferences): List<FoodEntity> {
        val q = query.trim().lowercase()
        val matches = if (q.isEmpty()) foods else foods.filter { f ->
            f.name.lowercase().contains(q) || f.aliases.lowercase().split(',').any { it.trim().contains(q) } ||
                FoodNames.current.foods[f.id]?.values?.any { it.contains(query.trim()) } == true
        }
        return matches.sortedWith(
            compareByDescending<FoodEntity> { fit(it, prefs).isGood }
                .thenByDescending { it.name.lowercase().startsWith(q) }
                .thenByDescending { it.isFavourite }
                .thenBy { it.name.lowercase() },
        )
    }
}
