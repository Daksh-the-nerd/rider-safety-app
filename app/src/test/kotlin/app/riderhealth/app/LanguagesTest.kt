package app.riderhealth.app

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onLast
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.riderhealth.data.ProfileEntity
import app.riderhealth.data.FoodNames
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Opens Today and Log food in Hindi, Urdu and Arabic, and saves pictures to app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguagesTest {
    @get:Rule val rule = createEmptyComposeRule()

    private fun open(lang: String): ActivityScenario<MainActivity> {
        val app = ApplicationProvider.getApplicationContext<TestApp>()
        app.getSharedPreferences("app_language", Context.MODE_PRIVATE).edit().putString("code", lang).commit()
        FoodNames.lang = lang
        runBlocking { app.profileRepo.save(ProfileEntity(name = "Ravi", language = lang, onboardingDone = true, weightUpdatedAt = System.currentTimeMillis())) }
        return ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitFor(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun snap(scenario: ActivityScenario<MainActivity>, name: String) {
        rule.waitForIdle()
        scenario.onActivity { a ->
            val v = a.window.decorView
            val bmp = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            File("build/screens").mkdirs()
            File("build/screens/$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun check(lang: String, hello: String, food: String, sayIt: String, keepGoing: String) {
        val s = open(lang)
        waitFor(hello)
        snap(s, "s4-$lang-today")
        // The weekly summary may open over Today: close it, then open the Food tab.
        rule.waitUntil(15_000) {
            if (rule.onAllNodesWithText(keepGoing).fetchSemanticsNodes().isNotEmpty()) rule.onAllNodesWithText(keepGoing)[0].performClick()
            else if (rule.onAllNodes(hasText(food) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) rule.onAllNodes(hasText(food) and hasClickAction()).onLast().performClick()
            rule.onAllNodesWithText(sayIt).fetchSemanticsNodes().isNotEmpty()
        }
        waitFor(sayIt)
        snap(s, "s4-$lang-food")
        s.close()
    }

    @Test fun urdu() = check("ur", "السلام علیکم، Ravi", "کھانا", "بول کر بتائیں", "ایسے ہی جاری رکھیں")
    @Test fun hindi() = check("hi", "नमस्ते, Ravi", "खाना", "बोलकर बताएँ", "ऐसे ही चलते रहें")
    @Test fun arabic() = check("ar", "مرحباً يا Ravi", "الطعام", "قلها", "استمر")
}
