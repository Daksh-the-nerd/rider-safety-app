package app.riderhealth.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The real app, with a test version of the background-reminder system. */
class TestApp : RiderHealthApp() {
    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this, Configuration.Builder().build())
        super.onCreate()
    }
}

/**
 * Opens the real app on the computer (no phone needed), on a phone-sized screen, and taps through:
 * first-time setup, logging a food and a drink, the Today screen, the calendar and the profile.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    /** Taps something inside a scrolling page, scrolling to it first, as a person would. */
    private fun tapInPage(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun typeInPage(label: String, value: String) = rule.onNodeWithText(label).performScrollTo().performTextInput(value)
    private fun tap(text: String) = rule.onNodeWithText(text).performClick()

    /** Saves a picture of the screen to app/build/screens, for checking the look by eye. */
    private fun snap(name: String) {
        rule.waitForIdle()
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            val v = rule.activity.window.decorView
            val bmp = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun setupThenLogFoodAndDrink() {
        // Step 1: language
        waitFor("Choose your language")
        snap("1-language")
        tap("Next")
        // Step 2: about you
        typeInPage("Age (years)", "30")
        tapInPage("Male")
        typeInPage("Height (cm)", "175")
        typeInPage("Weight (kg)", "70")
        tap("Next")
        // Step 3: work
        tapInPage("Delivery rider (motorbike)")
        tap("Next")
        // Step 4: food
        tapInPage("Halal")
        tap("Next")
        // Steps 5 and 6: skip contacts and health details
        tap("Skip")
        tap("Skip")
        // Step 7: targets. 30-year-old man, 70 kg, 175 cm, rider: 1648.75 × 1.6 = 2638 → 2506 to 2770 kcal.
        waitFor("Calories: about 2506 to 2770 kcal")
        snap("7-targets")
        tap("Start using the app")

        // Today screen
        waitFor("Nothing logged yet today")
        snap("today-empty")
        tap("Log food")

        // Search and log a chicken biryani
        waitFor("Search foods")
        rule.onNode(hasSetTextAction()).performTextInput("biryani")
        waitFor("Chicken biryani")
        tap("Chicken biryani")
        waitFor("How much did you have?")
        tap("Add")
        waitFor("kcal left for today")
        snap("food-feedback")
        tap("OK")

        // Log a glass of water
        tap("Drinks")
        waitFor("Log a drink")
        rule.onNodeWithText("250 ml", substring = true).performClick()
        waitFor("Today's drinks")
        snap("drinks")

        // Back to Today: the meal is listed and a score shows
        tap("Today")
        waitFor("Chicken biryani")
        waitFor("Score so far")
        snap("today")

        // Calendar and profile open
        tap("Calendar")
        waitFor("80 and up")
        snap("calendar")
        tap("Profile")
        waitFor("Your profile")
        snap("profile")
        rule.onNode(hasText("BMI: 22.9")).performScrollTo().assertIsDisplayed()
    }
}
