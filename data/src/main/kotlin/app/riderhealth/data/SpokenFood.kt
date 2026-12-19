package app.riderhealth.data

/** One thing the rider said they ate or drank. Exactly one of [food] or [drink] is set. */
data class SpokenItem(val food: FoodEntity? = null, val drink: String? = null, val portions: Double)

/**
 * Turns what the rider said ("2 roti, dal aur chai", "دو روٹی اور دال", "شاورما وعصير") into foods and drinks.
 * Works on the words alone, with no internet: each food is known by its English name, other names,
 * Hindi, Urdu and Arabic names and extra spoken words; a number word just before it sets how many.
 */
class SpokenFoodParser(foods: List<FoodEntity>, names: FoodNames) {
    private class Entry(val words: List<String>, val food: FoodEntity?, val drink: String?)

    private val entries: List<Entry>
    private val longest: Int

    init {
        val list = ArrayList<Entry>()
        fun add(phrase: String, food: FoodEntity?, drink: String?) {
            val w = words(phrase)
            if (w.isNotEmpty() && w.none { it.any(Char::isDigit) }) list += Entry(w, food, drink)
        }
        for (food in foods) {
            englishPhrases(food.name).forEach { add(it, food, null) }
            food.aliases.split(',').forEach { add(it, food, null) }
            names.foods[food.id]?.values?.forEach { n -> englishPhrases(n).forEach { add(it, food, null) } }
            names.sayWords[food.id]?.split(' ')?.forEach { add(it, food, null) }
        }
        for ((kind, byLang) in names.drinks) byLang.values.forEach { v -> v.split('|', ',').forEach { add(it, null, kind) } }
        // Longer phrases first, so "chicken biryani" beats "biryani" and "tea without sugar" beats "tea".
        entries = list.sortedByDescending { it.words.size }
        longest = entries.maxOfOrNull { it.words.size } ?: 1
    }

    fun parse(text: String): List<SpokenItem> {
        val t = words(text)
        val found = ArrayList<SpokenItem>()
        var i = 0
        var lastEnd = 0
        while (i < t.size) {
            val hit = (minOf(longest, t.size - i) downTo 1).firstNotNullOfOrNull { n ->
                val slice = t.subList(i, i + n)
                entries.firstOrNull { it.words.size == n && it.words.indices.all { k -> same(it.words[k], slice[k]) } }
            }
            if (hit == null) { i++; continue }
            // A number just before the food, but not one that belonged to the food before it.
            val qty = (1..2).filter { i - it >= lastEnd }.firstNotNullOfOrNull { back -> t.getOrNull(i - back)?.let(::number) } ?: 1.0
            found += SpokenItem(hit.food, hit.drink, qty)
            i += hit.words.size
            lastEnd = i
        }
        // Same food said twice: add the amounts together.
        return found.groupBy { it.food?.id ?: "drink:" + it.drink }.map { (_, l) -> l.first().copy(portions = l.sumOf { it.portions }) }
    }

    private fun same(a: String, b: String) = a == b || (a.length >= 4 && (b == a + "s" || b == a + "es" || a == b + "s"))

    companion object {
        private val NUMBERS = mapOf(
            // English
            "a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0, "half" to 0.5,
            // Hindi / Urdu written in English letters
            "ek" to 1.0, "do" to 2.0, "teen" to 3.0, "char" to 4.0, "chaar" to 4.0, "paanch" to 5.0, "panch" to 5.0, "aadha" to 0.5, "adha" to 0.5, "dedh" to 1.5,
            // Hindi
            "एक" to 1.0, "दो" to 2.0, "तीन" to 3.0, "चार" to 4.0, "पांच" to 5.0, "पाँच" to 5.0, "आधा" to 0.5, "आधी" to 0.5, "डेढ" to 1.5,
            // Urdu
            "ایک" to 1.0, "دو" to 2.0, "تین" to 3.0, "چار" to 4.0, "پانچ" to 5.0, "ادھا" to 0.5, "ادھی" to 0.5, "ڈیڑھ" to 1.5,
            // Arabic (after normalising)
            "واحد" to 1.0, "واحده" to 1.0, "اثنين" to 2.0, "اثنان" to 2.0, "اثنتين" to 2.0, "ثنتين" to 2.0, "ثلاث" to 3.0, "ثلاثه" to 3.0,
            "اربع" to 4.0, "اربعه" to 4.0, "خمس" to 5.0, "خمسه" to 5.0, "نص" to 0.5, "نصف" to 0.5,
        )

        /** A number word or digits (any script), or null. */
        fun number(w: String): Double? {
            NUMBERS[w]?.let { return it }
            val digits = w.map { c ->
                when (c) {
                    in '0'..'9' -> c
                    in '٠'..'٩' -> '0' + (c - '٠')
                    in '۰'..'۹' -> '0' + (c - '۰')
                    in '०'..'९' -> '0' + (c - '०')
                    else -> return null
                }
            }.joinToString("")
            return digits.toDoubleOrNull()?.takeIf { it in 0.5..20.0 }
        }

        /** Lower case, no punctuation, one spelling for letters that are written several ways. */
        fun words(s: String): List<String> {
            val b = StringBuilder()
            for (c in s.lowercase()) {
                b.append(
                    when (c) {
                        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                        'ة' -> 'ه'
                        'ى', 'ی', 'ې' -> 'ي'
                        'ك' -> 'ک'
                        'ہ', 'ۂ', 'ە' -> 'ه'
                        'ۓ' -> 'ے'
                        '\u093C', '\u064B', '\u064C', '\u064D', '\u064E', '\u064F', '\u0650', '\u0651', '\u0652', '\u0670', 'ـ' -> null
                        else -> if (c.isLetterOrDigit() || Character.getType(c) == Character.NON_SPACING_MARK.toInt() ||
                            Character.getType(c) == Character.COMBINING_SPACING_MARK.toInt()) c else ' '
                    } ?: continue,
                )
            }
            // Arabic "and" is joined to the next word: "وعصير" → "عصير".
            return b.toString().split(' ').filter { it.isNotBlank() }.map { if (it.length > 3 && it.startsWith("و") && it[1] in "ابتثجحخدذرزسشصضطظعغفقکلمنهي") it.drop(1) else it }
        }

        /** "Dal (lentil curry)" → dal, lentil curry; "Roti / chapati" → roti, chapati; "Paratha, plain" → paratha. */
        fun englishPhrases(name: String): List<String> {
            val out = ArrayList<String>()
            val inside = Regex("\\(([^)]*)\\)").findAll(name).map { it.groupValues[1] }.filter { p -> p.none(Char::isDigit) }
            val outside = name.replace(Regex("\\([^)]*\\)"), " ")
            val first = outside.split(',', '،').first()
            first.split('/').forEach { out += it.trim() }
            out += inside
            return out.filter { it.isNotBlank() }
        }
    }
}
