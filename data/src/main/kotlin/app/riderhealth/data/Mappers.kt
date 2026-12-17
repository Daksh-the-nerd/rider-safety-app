package app.riderhealth.data

import app.riderhealth.engine.Allergen
import app.riderhealth.engine.BodyProfile
import app.riderhealth.engine.Diet
import app.riderhealth.engine.DrinkEntry
import app.riderhealth.engine.DrinkKind
import app.riderhealth.engine.FoodPreferences
import app.riderhealth.engine.MealEntry
import app.riderhealth.engine.Nutrients
import app.riderhealth.engine.Sex
import app.riderhealth.engine.WorkType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun ProfileEntity.toBodyProfile(): BodyProfile =
    BodyProfile(ageYears, Sex.valueOf(sex), heightCm, weightKg, WorkType.valueOf(workType))

fun ProfileEntity.dietSet(): Set<Diet> = csvEnums(diets) { Diet.valueOf(it) }
fun ProfileEntity.allergenSet(): Set<Allergen> = csvEnums(allergens) { Allergen.valueOf(it) }
fun ProfileEntity.preferences(): FoodPreferences = FoodPreferences(dietSet(), allergenSet())

fun <T> csvEnums(csv: String, parse: (String) -> T): Set<T> =
    csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        .mapNotNull { runCatching { parse(it) }.getOrNull() }.toSet()

fun Set<Enum<*>>.toCsv(): String = joinToString(",") { it.name }

/** Nutrients for one portion of a food. */
val FoodEntity.nutrients: Nutrients
    get() = Nutrients(kcal, proteinG, carbsG, fatG, sugarG, saltG)

val FoodLogEntity.nutrients: Nutrients
    get() = Nutrients(kcal, proteinG, carbsG, fatG, sugarG, saltG)

fun FoodLogEntity.toMealEntry() = MealEntry(foodName, nutrients, loggedAt)

fun DrinkLogEntity.toDrinkEntry() = DrinkEntry(DrinkKind.valueOf(kind), servings, loggedAt)

/** Local dates are stored as yyyy-MM-dd text. */
object DateKeys {
    fun of(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toString()

    fun of(date: LocalDate): String = date.toString()

    fun today(zone: ZoneId = ZoneId.systemDefault()): String = LocalDate.now(zone).toString()
}
