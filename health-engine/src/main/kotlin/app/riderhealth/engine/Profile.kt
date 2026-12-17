package app.riderhealth.engine

/** Biological sex, used only by the calorie formula. */
enum class Sex { MALE, FEMALE }

/** What kind of work the person does. Delivery riders also get Rider mode (stage 3). */
enum class WorkType { DELIVERY_RIDER, OUTDOOR_WORKER, INDOOR_WORK, OTHER }

/** Eating patterns the food list and suggestions respect. */
enum class Diet { NO_RESTRICTION, HALAL, VEGETARIAN, VEGAN, JAIN, NO_BEEF, NO_PORK }

/** Common allergens flagged in the food list. */
enum class Allergen { GLUTEN, DAIRY, EGG, PEANUT, TREE_NUT, SESAME, SOY, FISH, SHELLFISH }

/** The body details the targets are worked out from. */
data class BodyProfile(
    val ageYears: Int,
    val sex: Sex,
    val heightCm: Double,
    val weightKg: Double,
    val workType: WorkType,
) {
    init {
        require(ageYears in 13..100) { "Age must be between 13 and 100" }
        require(heightCm in 120.0..230.0) { "Height must be between 120 and 230 cm" }
        require(weightKg in 30.0..250.0) { "Weight must be between 30 and 250 kg" }
    }

    /** Body mass index: weight (kg) divided by height (m) squared. */
    val bmi: Double get() = weightKg / ((heightCm / 100.0) * (heightCm / 100.0))
}

/** Food preferences and allergies. */
data class FoodPreferences(
    val diets: Set<Diet> = emptySet(),
    val allergens: Set<Allergen> = emptySet(),
)
