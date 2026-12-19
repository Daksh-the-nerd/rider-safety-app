package app.riderhealth.data

import android.content.Context
import app.riderhealth.engine.DaySummary
import app.riderhealth.engine.DrinkKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ProfileRepository(private val db: AppDatabase) {
    private val dao = db.profileDao()

    val profile: Flow<ProfileEntity?> = dao.observe()
    val contacts: Flow<List<EmergencyContactEntity>> = dao.observeContacts()

    suspend fun get(): ProfileEntity? = dao.get()

    suspend fun save(profile: ProfileEntity) = dao.save(profile)

    suspend fun saveContacts(contacts: List<Pair<String, String>>) =
        dao.replaceContacts(
            contacts.filter { it.first.isNotBlank() && it.second.isNotBlank() }.take(2)
                .mapIndexed { i, (name, phone) -> EmergencyContactEntity(name = name.trim(), phone = phone.trim(), position = i) },
        )
}

class FoodRepository(private val context: Context, private val db: AppDatabase) {
    private val dao = db.foodDao()

    val allFoods: Flow<List<FoodEntity>> = dao.observeAll()

    /** Loads the starter food list into the database the first time the app runs. */
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.builtInCount() == 0) {
            val json = context.assets.open("foods.json").bufferedReader().use { it.readText() }
            dao.insertAll(FoodListParser.parse(json))
        }
    }

    suspend fun get(id: String) = dao.get(id)

    /** Hindi, Urdu and Arabic food names (and words for voice logging), loaded once. */
    val names: FoodNames by lazy {
        runCatching { FoodNames.parse(context.assets.open("food_names.json").bufferedReader().use { it.readText() }) }
            .getOrDefault(FoodNames.EMPTY).also { FoodNames.current = it }
    }

    suspend fun setFavourite(id: String, favourite: Boolean) = dao.setFavourite(id, favourite)

    /** Adds a food the person describes themselves. Values are their own estimate. */
    suspend fun addCustom(name: String, portion: String, kcal: Double, proteinG: Double, carbsG: Double, fatG: Double): FoodEntity {
        val food = FoodEntity(
            id = "custom_" + System.currentTimeMillis(),
            name = name.trim(), aliases = "", category = "My foods", portion = portion.trim().ifEmpty { "1 portion" },
            kcal = kcal, proteinG = proteinG, carbsG = carbsG, fatG = fatG, sugarG = 0.0, saltG = 0.0,
            meat = "none", allergens = "", rootVeg = false, source = "Added by you", approximate = true,
            isCustom = true,
        )
        dao.insert(food)
        return food
    }
}

/** Meal times used for "repeat yesterday's lunch". */
enum class MealSlot(val from: LocalTime, val until: LocalTime) {
    BREAKFAST(LocalTime.of(4, 0), LocalTime.of(11, 0)),
    LUNCH(LocalTime.of(11, 0), LocalTime.of(16, 0)),
    DINNER(LocalTime.of(16, 0), LocalTime.of(23, 59, 59)),
    ;

    companion object {
        fun of(millis: Long, zone: ZoneId = ZoneId.systemDefault()): MealSlot {
            val t = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
            return entries.firstOrNull { !t.isBefore(it.from) && t.isBefore(it.until) } ?: DINNER
        }
    }
}

class LogRepository(private val db: AppDatabase) {
    private val dao = db.logDao()

    fun foodsOn(dateKey: String): Flow<List<FoodLogEntity>> = dao.observeFoods(dateKey)
    fun drinksOn(dateKey: String): Flow<List<DrinkLogEntity>> = dao.observeDrinks(dateKey)

    /** Everything eaten and drunk on one day, ready for the calculations. */
    fun daySummary(dateKey: String): Flow<DaySummary> =
        combine(dao.observeFoods(dateKey), dao.observeDrinks(dateKey)) { foods, drinks ->
            DaySummary(foods.map { it.toMealEntry() }, drinks.map { it.toDrinkEntry() })
        }

    suspend fun daySummaryNow(dateKey: String): DaySummary =
        DaySummary(dao.foodsOn(dateKey).map { it.toMealEntry() }, dao.drinksOn(dateKey).map { it.toDrinkEntry() })

    /** Day summaries for every day in a range (for the calendar). */
    fun summariesBetween(from: LocalDate, to: LocalDate): Flow<Map<String, DaySummary>> =
        combine(
            dao.observeFoodsBetween(from.toString(), to.toString()),
            dao.observeDrinksBetween(from.toString(), to.toString()),
        ) { foods, drinks ->
            val keys = (foods.map { it.dateKey } + drinks.map { it.dateKey }).toSet()
            keys.associateWith { k ->
                DaySummary(
                    foods.filter { it.dateKey == k }.map { it.toMealEntry() },
                    drinks.filter { it.dateKey == k }.map { it.toDrinkEntry() },
                )
            }
        }

    fun recentFoodIds(limit: Int = 8): Flow<List<String>> = dao.observeRecentFoodIds(limit)

    suspend fun logFood(food: FoodEntity, portions: Double, atMillis: Long = System.currentTimeMillis()): Long {
        val n = food.nutrients * portions
        return dao.insertFood(
            FoodLogEntity(
                foodId = food.id, foodName = food.name, portion = food.portion, portions = portions,
                kcal = n.kcal, proteinG = n.proteinG, carbsG = n.carbsG, fatG = n.fatG, sugarG = n.sugarG, saltG = n.saltG,
                loggedAt = atMillis, dateKey = DateKeys.of(atMillis),
            ),
        )
    }

    /** Changes how many portions a logged food was, keeping nutrients in proportion. */
    suspend fun changePortions(entry: FoodLogEntity, portions: Double) {
        val perPortion = entry.nutrients * (1.0 / entry.portions)
        val n = perPortion * portions
        dao.updateFoodPortions(entry.id, portions, n.kcal, n.proteinG, n.carbsG, n.fatG, n.sugarG, n.saltG)
    }

    suspend fun deleteFood(id: Long) = dao.deleteFood(id)

    suspend fun logDrink(kind: DrinkKind, servings: Double = 1.0, atMillis: Long = System.currentTimeMillis()): Long =
        dao.insertDrink(DrinkLogEntity(kind = kind.name, servings = servings, loggedAt = atMillis, dateKey = DateKeys.of(atMillis)))

    suspend fun deleteDrink(id: Long) = dao.deleteDrink(id)

    /** Copies yesterday's meals from one meal time into today. Returns how many were copied. */
    suspend fun repeatYesterday(slot: MealSlot, today: LocalDate = LocalDate.now()): Int {
        val yesterday = dao.foodsOn(today.minusDays(1).toString()).filter { MealSlot.of(it.loggedAt) == slot }
        val now = System.currentTimeMillis()
        yesterday.forEach { e ->
            dao.insertFood(e.copy(id = 0, loggedAt = now, dateKey = DateKeys.of(now)))
        }
        return yesterday.size
    }

    suspend fun yesterdaySlotCount(slot: MealSlot, today: LocalDate = LocalDate.now()): Int =
        dao.foodsOn(today.minusDays(1).toString()).count { MealSlot.of(it.loggedAt) == slot }
}
