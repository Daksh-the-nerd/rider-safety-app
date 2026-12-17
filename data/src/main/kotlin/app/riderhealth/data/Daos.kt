package app.riderhealth.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun save(profile: ProfileEntity)

    @Query("SELECT * FROM emergency_contact ORDER BY position")
    fun observeContacts(): Flow<List<EmergencyContactEntity>>

    @Query("DELETE FROM emergency_contact")
    suspend fun clearContacts()

    @Insert
    suspend fun insertContacts(contacts: List<EmergencyContactEntity>)

    @Transaction
    suspend fun replaceContacts(contacts: List<EmergencyContactEntity>) {
        clearContacts()
        insertContacts(contacts)
    }
}

@Dao
interface FoodDao {
    @Query("SELECT COUNT(*) FROM food WHERE isCustom = 0")
    suspend fun builtInCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(foods: List<FoodEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(food: FoodEntity)

    @Query("SELECT * FROM food ORDER BY name")
    fun observeAll(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun get(id: String): FoodEntity?

    @Query("UPDATE food SET isFavourite = :favourite WHERE id = :id")
    suspend fun setFavourite(id: String, favourite: Boolean)
}

@Dao
interface LogDao {
    @Insert
    suspend fun insertFood(entry: FoodLogEntity): Long

    @Insert
    suspend fun insertDrink(entry: DrinkLogEntity): Long

    @Query("DELETE FROM food_log WHERE id = :id")
    suspend fun deleteFood(id: Long)

    @Query("DELETE FROM drink_log WHERE id = :id")
    suspend fun deleteDrink(id: Long)

    @Query("UPDATE food_log SET portions = :portions, kcal = :kcal, proteinG = :protein, carbsG = :carbs, fatG = :fat, sugarG = :sugar, saltG = :salt WHERE id = :id")
    suspend fun updateFoodPortions(id: Long, portions: Double, kcal: Double, protein: Double, carbs: Double, fat: Double, sugar: Double, salt: Double)

    @Query("SELECT * FROM food_log WHERE dateKey = :dateKey ORDER BY loggedAt")
    fun observeFoods(dateKey: String): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM food_log WHERE dateKey = :dateKey ORDER BY loggedAt")
    suspend fun foodsOn(dateKey: String): List<FoodLogEntity>

    @Query("SELECT * FROM drink_log WHERE dateKey = :dateKey ORDER BY loggedAt")
    fun observeDrinks(dateKey: String): Flow<List<DrinkLogEntity>>

    @Query("SELECT * FROM drink_log WHERE dateKey = :dateKey ORDER BY loggedAt")
    suspend fun drinksOn(dateKey: String): List<DrinkLogEntity>

    @Query("SELECT * FROM food_log WHERE dateKey BETWEEN :fromKey AND :toKey ORDER BY loggedAt")
    fun observeFoodsBetween(fromKey: String, toKey: String): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM drink_log WHERE dateKey BETWEEN :fromKey AND :toKey ORDER BY loggedAt")
    fun observeDrinksBetween(fromKey: String, toKey: String): Flow<List<DrinkLogEntity>>

    /** The most recently eaten different foods, for quick add. */
    @Query("SELECT foodId FROM food_log GROUP BY foodId ORDER BY MAX(loggedAt) DESC LIMIT :limit")
    fun observeRecentFoodIds(limit: Int): Flow<List<String>>
}
