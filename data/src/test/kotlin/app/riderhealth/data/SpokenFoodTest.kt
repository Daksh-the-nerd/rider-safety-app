package app.riderhealth.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class SpokenFoodTest {
    private val foods = FoodListParser.parse(File("src/main/assets/foods.json").readText())
    private val names = FoodNames.parse(File("src/main/assets/food_names.json").readText())
    private val parser = SpokenFoodParser(foods, names)

    private fun said(text: String) = parser.parse(text).map { (it.food?.id ?: it.drink!!) to it.portions }

    @Test fun english() = assertEquals(listOf("roti" to 2.0, "dal" to 1.0, "TEA_WITH_SUGAR" to 1.0), said("2 roti, dal and chai"))
    @Test fun longestNameWins() = assertEquals(listOf("chicken_biryani" to 1.0, "WATER" to 2.0), said("one chicken biryani and two water"))
    @Test fun hinglish() = assertEquals(listOf("roti" to 3.0, "chicken_curry" to 1.0), said("teen roti aur chicken curry"))
    @Test fun hindi() = assertEquals(listOf("roti" to 2.0, "dal" to 1.0, "TEA_WITH_SUGAR" to 1.0), said("दो रोटी, दाल और चाय"))
    @Test fun urdu() = assertEquals(listOf("chicken_biryani" to 1.0, "COLA" to 1.0), said("ایک چکن بریانی اور پیپسی"))
    @Test fun arabic() = assertEquals(listOf("chicken_shawarma" to 2.0, "JUICE" to 1.0), said("اثنين شاورما وعصير"))
    @Test fun arabicDigitsAndHalf() = assertEquals(listOf("khubz" to 3.0, "hummus" to 0.5), said("٣ خبز عربي و نص حمص"))
    @Test fun teaWithoutSugarIsNotChai() = assertEquals(listOf("TEA_NO_SUGAR" to 1.0), said("tea without sugar"))
    @Test fun sameFoodTwiceAddsUp() = assertEquals(listOf("roti" to 3.0), said("2 roti and 1 roti"))
    @Test fun nothingKnown() = assertEquals(emptyList<Pair<String, Double>>(), said("hello how are you"))
    @Test fun plural() = assertEquals(listOf("samosa" to 2.0), said("two samosas"))
}
