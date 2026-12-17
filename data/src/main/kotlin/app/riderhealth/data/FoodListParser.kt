package app.riderhealth.data

import org.json.JSONObject

/** Reads the starter food list (assets/foods.json). */
object FoodListParser {
    fun parse(json: String): List<FoodEntity> {
        val arr = JSONObject(json).getJSONArray("foods")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FoodEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                aliases = o.optString("aliases"),
                category = o.getString("category"),
                portion = o.getString("portion"),
                kcal = o.getDouble("kcal"),
                proteinG = o.getDouble("protein"),
                carbsG = o.getDouble("carbs"),
                fatG = o.getDouble("fat"),
                sugarG = o.getDouble("sugar"),
                saltG = o.getDouble("salt"),
                meat = o.getString("meat"),
                allergens = o.optString("allergens"),
                rootVeg = o.getBoolean("rootVeg"),
                source = o.getString("source"),
                approximate = o.getBoolean("approximate"),
            )
        }
    }
}
