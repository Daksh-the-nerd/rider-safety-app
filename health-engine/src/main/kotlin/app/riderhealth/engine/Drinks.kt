package app.riderhealth.engine

/**
 * One-tap drinks. Values are per standard serving and APPROXIMATE typical values,
 * to be checked by a dietitian (see docs/nutrition-spec.md).
 */
enum class DrinkKind(
    val servingMl: Int,
    /** Millilitres counted towards the water target. */
    val waterMl: Int,
    val sugarG: Double,
    val caffeineMg: Double,
    val kcal: Double,
) {
    WATER(250, 250, 0.0, 0.0, 0.0),
    TEA_NO_SUGAR(150, 150, 0.0, 40.0, 2.0),
    TEA_WITH_SUGAR(150, 150, 8.0, 40.0, 60.0),   // milk tea with 2 teaspoons of sugar
    COFFEE(240, 240, 0.0, 95.0, 5.0),
    COLA(330, 300, 35.0, 34.0, 140.0),
    JUICE(250, 230, 22.0, 0.0, 110.0),
    ENERGY_DRINK(250, 220, 27.0, 80.0, 115.0),
}

/** One drink as logged. */
data class DrinkEntry(val kind: DrinkKind, val servings: Double, val atMillis: Long) {
    val waterMl: Double get() = kind.waterMl * servings
    val sugarG: Double get() = kind.sugarG * servings
    val caffeineMg: Double get() = kind.caffeineMg * servings
    val kcal: Double get() = kind.kcal * servings
}

/** One food as logged, with its nutrients for the portions eaten. */
data class MealEntry(val foodName: String, val nutrients: Nutrients, val atMillis: Long)

/** Everything eaten and drunk in one day. */
data class DaySummary(val meals: List<MealEntry>, val drinks: List<DrinkEntry>) {
    /** Food plus the calories and sugar in drinks. */
    val nutrients: Nutrients get() = Nutrients.sum(meals.map { it.nutrients }) +
        Nutrients(kcal = drinks.sumOf { it.kcal }, sugarG = drinks.sumOf { it.sugarG })
    val waterMl: Double get() = drinks.sumOf { it.waterMl }
    val caffeineMg: Double get() = drinks.sumOf { it.caffeineMg }
    val hasData: Boolean get() = meals.isNotEmpty() || drinks.isNotEmpty()
    val lastMealMillis: Long? get() = meals.maxOfOrNull { it.atMillis }
}
