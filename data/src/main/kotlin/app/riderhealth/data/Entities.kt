package app.riderhealth.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** The person's profile. There is only ever one row (id = 1). */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val language: String = "en",
    val ageYears: Int = 30,
    val sex: String = "MALE",
    val heightCm: Double = 170.0,
    val weightKg: Double = 70.0,
    val workType: String = "DELIVERY_RIDER",
    /** Comma-separated Diet names. */
    val diets: String = "",
    /** Comma-separated Allergen names. */
    val allergens: String = "",
    /** Optional, private health details. */
    val conditions: String = "",
    val medicines: String = "",
    val pastHeatIllness: Boolean = false,
    val onboardingDone: Boolean = false,
    val weightUpdatedAt: Long = 0L,
)

@Entity(tableName = "emergency_contact")
data class EmergencyContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val position: Int,
)

/** One food or dish in the food list. */
@Entity(tableName = "food")
data class FoodEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Other names people search for, comma-separated (for example "chawal" for rice). */
    val aliases: String,
    val category: String,
    /** The everyday portion all the values below are for, for example "1 roti (40 g)". */
    val portion: String,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val sugarG: Double,
    val saltG: Double,
    /** none, chicken, beef, lamb, fish, egg or pork. */
    val meat: String,
    /** Comma-separated lowercase allergen names, for example "gluten,dairy". */
    val allergens: String,
    /** Contains onion, garlic or potato (matters for Jain diets). */
    val rootVeg: Boolean,
    val source: String,
    val approximate: Boolean,
    val isCustom: Boolean = false,
    val isFavourite: Boolean = false,
)

/** One food eaten. Nutrients are copied in, so later changes to the food list don't change history. */
@Entity(tableName = "food_log", indices = [Index("dateKey")])
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodId: String,
    val foodName: String,
    val portion: String,
    val portions: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val sugarG: Double,
    val saltG: Double,
    val loggedAt: Long,
    /** Local date as yyyy-MM-dd. */
    val dateKey: String,
)

/** One drink. */
@Entity(tableName = "drink_log", indices = [Index("dateKey")])
data class DrinkLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** A DrinkKind name. */
    val kind: String,
    val servings: Double,
    val loggedAt: Long,
    val dateKey: String,
)
