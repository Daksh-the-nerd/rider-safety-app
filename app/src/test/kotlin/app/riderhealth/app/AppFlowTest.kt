package app.riderhealth.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextReplacement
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
import app.riderhealth.engine.AlertKind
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
        // 1 Language
        waitFor("Choose your language")
        snap("o01-language")
        tap("Start")
        // 2 Age: tap the number to type it
        waitFor("Your age")
        snap("o02-age")
        rule.onNodeWithContentDescription("Your age").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("30")
        snap("o02b-age-typing")
        tap("Continue")
        // 3 Sex
        waitFor("Your sex")
        tap("Male")
        snap("o03-sex")
        tap("Continue")
        // 4 Height, typed
        waitFor("Your height")
        snap("o04-height")
        rule.onNodeWithContentDescription("Your height").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("175")
        tap("Continue")
        // 5 Weight: the starting 70 kg is kept
        waitFor("Your weight")
        snap("o05-weight")
        tap("Continue")
        // 6 Work
        waitFor("Your work")
        tap("Delivery rider")
        snap("o06-work")
        tap("Continue")
        // 7 Food and 8 allergies
        waitFor("Your food")
        tap("Halal")
        snap("o07-food")
        tap("Continue")
        waitFor("Allergies")
        snap("o08-allergies")
        tap("Continue")
        // 9 Contacts and 10 health: skipped
        waitFor("Emergency contacts")
        snap("o09-contacts")
        tap("Skip")
        waitFor("Your health")
        snap("o10-health")
        tap("Skip")
        // 11 Thank you
        waitFor("Thank you!")
        snap("o11-thanks")
        tap("Start")

        // Today screen
        waitFor("Nothing logged yet")
        snap("today-empty")
        tap("Log food")

        // Search and log a chicken biryani
        waitFor("Search foods")
        rule.onNode(hasSetTextAction()).performTextInput("biryani")
        waitFor("Chicken biryani")
        tap("Chicken biryani")
        waitFor("How much did you have?")
        tap("Add")
        waitFor("kcal left")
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

        // Progress: calendar, then trends
        tap("Progress")
        waitFor("Calendar")
        snap("calendar")
        // Profile
        tap("Profile")
        waitFor("Your profile")
        rule.onNode(hasText("BMI: 22.9")).performScrollTo().assertIsDisplayed()
        // 30-year-old man, 70 kg, 175 cm, rider: 1648.75 × 1.6 = 2638 → 2506 to 2770 kcal.
        rule.onNode(hasText("Calories: about 2506 to 2770 kcal")).performScrollTo().assertIsDisplayed()
        snap("profile")

        // Stage 2. Band tab, not connected
        tap("Band")
        waitFor("Connect band")
        snap("s2-band-off")
        tap("Use pretend band")
        waitFor("Polar Loop")
        waitFor("bpm")
        snap("s2-band-on")
        // Today: effort ring, and the tiredness card from the pretend history
        tap("Today")
        waitFor("You may be tired today")
        waitFor("Easy")
        snap("s2-today")
        // Progress with two weeks of pretend history
        tap("Progress")
        waitFor("Calendar")
        waitFor("of 25")
        snap("s2-calendar")
        tap("Trends")
        waitFor("Resting heart rate")
        waitFor("bpm")
        snap("s2-trends")
        tap("Today")
        // Heat alert, then the break it starts
        val app = rule.activity.application as RiderHealthApp
        rule.runOnUiThread { app.monitor.raiseForTest(AlertKind.HEAT) }
        waitFor("I have stopped")
        snap("s2-heat")
        tap("I have stopped")
        waitFor("On a break")
        snap("s2-break")
        tap("End break")
        // Over-exhaustion alert
        rule.runOnUiThread { app.monitor.raiseForTest(AlertKind.EXHAUSTION) }
        waitFor("Start break")
        snap("s2-exhaustion")
        tap("Not now")
        // Weekly pain check-in from the Today card
        waitFor("Any pain this week?")
        rule.onNodeWithText("Any pain this week?").performScrollTo().performClick()
        waitFor("No pain")
        tap("Back"); tap("Knees")
        snap("s2-pain")
        tap("Continue")
        waitFor("Stretches")
        snap("s2-stretches")
        tap("Done")
        waitFor("Hello")
    }
}
