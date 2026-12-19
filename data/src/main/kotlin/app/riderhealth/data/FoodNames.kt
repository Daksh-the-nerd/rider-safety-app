package app.riderhealth.data

import org.json.JSONObject

/**
 * Food and drink names in Hindi, Urdu and Arabic (assets/food_names.json), plus extra words people say.
 * Used to show dishes in the rider's language and to understand spoken food.
 * Translations are first drafts: to be checked by native speakers.
 */
class FoodNames(
    /** id → language code → name. */
    val foods: Map<String, Map<String, String>>,
    /** id → extra spoken words in any script, space-separated. */
    val sayWords: Map<String, String>,
    /** DrinkKind name → language code → phrases separated by "|". */
    val drinks: Map<String, Map<String, String>>,
) {
    /** The food's name in [lang], or its English name when there is no translation (custom foods). */
    fun name(food: FoodEntity, lang: String): String =
        if (lang == "en") food.name else foods[food.id]?.get(lang)?.takeIf { it.isNotBlank() } ?: food.name

    /** The name of a logged food in [lang]: [fallback] (the name saved with the log) when there is no translation. */
    fun name(foodId: String, fallback: String, lang: String): String =
        if (lang == "en") fallback else foods[foodId]?.get(lang)?.takeIf { it.isNotBlank() } ?: fallback

    companion object {
        val EMPTY = FoodNames(emptyMap(), emptyMap(), emptyMap())

        /** Loaded when the app starts. */
        @Volatile var current: FoodNames = EMPTY
        /** The app's language: en, hi, ur or ar. Set when the app starts and when the language changes. */
        @Volatile var lang: String = "en"

        fun parse(json: String): FoodNames {
            val o = JSONObject(json)
            val f = o.getJSONObject("foods")
            val foods = HashMap<String, Map<String, String>>()
            val say = HashMap<String, String>()
            f.keys().forEach { id ->
                val x = f.getJSONObject(id)
                foods[id] = listOf("hi", "ur", "ar").associateWith { x.optString(it) }
                say[id] = x.optString("say")
            }
            val d = o.getJSONObject("drinks")
            val drinks = HashMap<String, Map<String, String>>()
            d.keys().forEach { k ->
                val x = d.getJSONObject(k)
                drinks[k] = listOf("en", "hi", "ur", "ar").associateWith { x.optString(it) }
            }
            return FoodNames(foods, say, drinks)
        }
    }
}

/** This food's name in the app's language. */
fun FoodEntity.displayName(): String = FoodNames.current.name(this, FoodNames.lang)
/** A logged food's name in the app's language. */
fun displayFoodName(foodId: String, savedName: String): String = FoodNames.current.name(foodId, savedName, FoodNames.lang)
