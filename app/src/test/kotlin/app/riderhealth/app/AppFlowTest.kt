package app.riderhealth.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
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
import app.riderhealth.ridermode.Place
import app.riderhealth.ridermode.PlaceKind
import app.riderhealth.ridermode.Places
import app.riderhealth.ridermode.RtaRestAreas
import app.riderhealth.nutrition.VoiceForTest
import app.riderhealth.nutrition.PhotoForTest
import app.riderhealth.nutrition.PhotoAi
import app.riderhealth.nutrition.PhotoAnswer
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

    private inline fun <reified T : androidx.lifecycle.ViewModel> vm(): T =
        androidx.lifecycle.ViewModelProvider(rule.activity.viewModelStore, object : androidx.lifecycle.ViewModelProvider.Factory {})[T::class.java]

    @Test
    fun setupThenLogFoodAndDrink() {
        // 1 Language
        waitFor("Choose your language")
        snap("o01-language")
        tap("Start")
        // 2 Name
        waitFor("Name")
        rule.onNodeWithContentDescription("Name").performTextInput("Ravi")
        snap("o02-name")
        tap("Continue")
        // 3 Age: tap the number to type it
        waitFor("Ravi's age")
        snap("o03-age")
        rule.onNodeWithContentDescription("Age").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("30")
        tap("Continue")
        // 4 Sex
        waitFor("Ravi's sex")
        tap("Male")
        snap("o04-sex")
        tap("Continue")
        // 5 Height, typed
        waitFor("Ravi's height")
        rule.onNodeWithContentDescription("Height").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("175")
        tap("Continue")
        // 6 Weight: the starting 70 kg is kept
        waitFor("Ravi's weight")
        snap("o06-weight")
        tap("Continue")
        // 7 Work
        waitFor("Ravi's work")
        tap("Delivery rider")
        snap("o07-work")
        tap("Continue")
        // 8 Food and 9 allergies
        waitFor("Ravi's food")
        tap("Halal")
        tap("Continue")
        waitFor("Ravi's allergies")
        tap("Continue")
        // 10 Contacts and 11 health: skipped
        waitFor("Emergency contacts")
        tap("Skip")
        waitFor("Ravi's health")
        snap("o11-health")
        tap("Skip")
        // 12 Thank you
        waitFor("Thank you, Ravi!")
        snap("o12-thanks")
        tap("Start")

        // Today, nothing logged
        waitFor("Hello, Ravi")
        snap("today-empty")
        // Food: search biryani, choose 1 plate, add
        tap("Add meal")
        waitFor("Log food")
        waitFor("Popular")
        snap("food")
        rule.onNode(hasSetTextAction()).performTextInput("biryani")
        waitFor("Chicken biryani")
        tap("Chicken biryani")
        waitFor("How much?")
        snap("food-portion")
        tap("Add")
        waitFor("Nice")
        snap("food-celebration")
        tap("Nice")
        // New food screen
        rule.onNodeWithText("New food").performScrollTo().performClick()
        waitFor("Calories")
        snap("food-new")
        rule.onNodeWithContentDescription("Back").performClick()

        // Drinks: a glass of water
        tap("Drinks")
        waitFor("Log a drink")
        rule.onNodeWithContentDescription("Water").performClick()
        waitFor("Today's drinks")
        snap("drinks")

        // Today: food ring 600 of 2506 kcal = 24%, the meal is listed
        tap("Today")
        waitFor("24%")
        waitFor("Chicken biryani")
        snap("today")
        // Water goal pop-up and the all-done screen
        val nutrition = vm<app.riderhealth.nutrition.NutritionViewModel>()
        val today = vm<app.riderhealth.today.TodayViewModel>()
        rule.runOnUiThread { nutrition.celebration.value = app.riderhealth.nutrition.Celebration.WaterDone(2.1) }
        waitFor("Water done for today!")
        snap("today-water-done")
        tap("Nice")
        rule.runOnUiThread { today.allDoneNow.value = true }
        waitFor("All done today, Ravi!")
        snap("all-done")
        tap("Keep going")

        // Profile, and changing one answer
        tap("Profile")
        waitFor("Ravi")
        waitFor("175 cm")
        snap("profile")
        tap("Weight")
        waitFor("Ravi's weight")
        snap("profile-edit")
        tap("Save")
        waitFor("70 kg")

        // Band tab, not connected, then the pretend band
        tap("Band")
        waitFor("Connect band")
        snap("s2-band-off")
        tap("Use pretend band")
        waitFor("Polar Loop")
        waitFor("Live from the band")
        waitFor("Heart load")
        waitFor("Yes")
        waitFor("Low")
        snap("s2-band-on")
        rule.onNodeWithText("Disconnect").performScrollTo()
        snap("s2-band-on-2")
        // Today: effort line and the tiredness card from the pretend history
        tap("Today")
        waitFor("Ravi, take it easy today")
        waitFor("Easy")
        snap("s2-today")
        // Progress with two weeks of pretend history
        tap("Progress")
        waitFor("Ravi's progress")
        waitFor("of 25")
        snap("s2-calendar")
        tap("Trends")
        waitFor("Resting heart rate")
        waitFor("bpm")
        snap("s2-trends")
        tap("Badges")
        waitFor("First week")
        snap("s2-badges")
        // Weekly summary
        rule.runOnUiThread { today.showWeekForTest() }
        waitFor("Ravi's week")
        waitFor("Best day")
        snap("s2-week")
        tap("Keep going")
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
        waitFor("Hello, Ravi")

        // Stage 3: Rider mode. Start shift goes straight to the shift screen.
        waitFor("Start shift")
        snap("s3-01-today")
        tap("Start shift")
        rule.runOnUiThread { if (app.shifts.shift.value == null) app.shifts.startShift() }
        waitFor("Ravi, on shift")
        snap("s3-02-on-shift")
        // Food and water can be added during a shift
        tap("Add water")
        waitFor("Ravi, on shift")
        Places.forTest = listOf(
            Place("ENOC petrol station", 25.205, 55.271, setOf(PlaceKind.SHADE, PlaceKind.WATER), 350),
        )
        RtaRestAreas.forTest = listOf(
            Place("Business Bay Metro Station", 25.1912, 55.2603, setOf(PlaceKind.REST, PlaceKind.SHADE, PlaceKind.WATER), 0, rta = true, summerOnly = true),
        )
        tap("Find Rest or Water Station")
        waitFor("Go there")
        waitFor("RTA rest area")
        snap("s3-03-map")
        rule.onNodeWithContentDescription("Back").performClick()
        waitFor("Ravi, on shift")
        // A crash check: the countdown, then help
        rule.runOnUiThread { app.shifts.pretendCrash() }
        waitFor("are you OK?")
        snap("s3-04-are-you-ok")
        tap("Get help now")
        waitFor("Call 998")
        snap("s3-05-alerted")
        tapInPage("I'm safe now")
        waitFor("Ravi, on shift")
        // A crash check that the rider cancels
        rule.runOnUiThread { app.shifts.pretendCrash() }
        waitFor("I'm OK")
        tap("I'm OK")
        waitFor("Ravi, on shift")
        tapInPage("End shift")
        waitFor("Shift done, Ravi!")
        snap("s3-06-shift-done")
        tap("Done")
        waitFor("Start shift")
        // The safety log, from the profile
        tap("Profile")
        tapInPage("Safety log")
        waitFor("Ravi's safety log")
        waitFor("Pretend crash")
        snap("s3-07-safety-log")

        // Stage 4: say what was eaten, then a food photo
        rule.onNodeWithContentDescription("Back").performClick()
        tap("Today")
        rule.onAllNodes(hasText("Food") and androidx.compose.ui.test.hasClickAction()).onLast().performClick()
        waitFor("Say it")
        snap("s4-01-food")
        VoiceForTest.heard = "2 roti, dal and chai"
        tap("Say it")
        waitFor("2 roti, dal and chai")
        snap("s4-02-listening")
        tap("Done")
        waitFor("Ravi ate")
        waitFor("Roti / chapati")
        snap("s4-03-ravi-ate")
        tap("Add all")
        waitFor("Say it")
        PhotoForTest.labels = listOf("Rice", "Food")
        PhotoAi.forTest = PhotoAnswer("chicken_biryani", 1.0, true)
        // Pop-ups from adding the spoken food ("Good meal", "All done today") may appear: close them, then take the photo.
        rule.waitUntil(20_000) {
            fun has(t: String) = rule.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
            when {
                has("Ravi, is this Chicken biryani?") -> true
                has("Nice") -> { tap("Nice"); false }
                has("Keep going") -> { tap("Keep going"); false }
                has("Take photo") -> { tap("Take photo"); false }
                else -> false
            }
        }
        waitFor("Ravi, is this Chicken biryani?")
        snap("s4-04-is-this")
        // "No" goes to the suggestions to pick from (closing any late pop-up first)
        rule.waitUntil(20_000) {
            fun has(t: String) = rule.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
            when {
                has("Ravi, what is this?") -> true
                has("Nice") -> { tap("Nice"); false }
                has("Keep going") -> { tap("Keep going"); false }
                has("No") -> { tap("No"); false }
                else -> false
            }
        }
        waitFor("Chicken biryani")
        snap("s4-05-photo-pick")
        rule.onNodeWithText("Add ·", substring = true).performClick()
        rule.waitForIdle()
        // Logging may finish the day's food goal and show a celebration instead.
        rule.waitUntil(10_000) { listOf("Say it", "All done today", "Good meal").any { rule.onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() } }
        VoiceForTest.heard = null
        PhotoForTest.labels = null
        PhotoAi.forTest = null
    }
}
