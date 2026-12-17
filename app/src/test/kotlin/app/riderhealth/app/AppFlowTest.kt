package app.riderhealth.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Opens the real app (on the computer, no phone needed) and taps through:
 * first-time setup, then logging a food and a drink, then the calendar and profile.
 */
@RunWith(RobolectricTestRunner::class)
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    companion object {
        init {
            // WorkManager must be ready before the app starts.
            val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
            WorkManagerTestInitHelper.initializeTestWorkManager(ctx, Configuration.Builder().build())
        }
    }

    private fun waitFor(text: String) = rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun setupThenLogFoodAndDrink() {
        // Step 1: language
        waitFor("Choose your language")
        rule.onNodeWithText("Next").performClick()
        // Step 2: about you
        rule.onNodeWithText("Age (years)").performTextInput("30")
        rule.onNodeWithText("Male").performClick()
        rule.onNodeWithText("Height (cm)").performTextInput("175")
        rule.onNodeWithText("Weight (kg)").performTextInput("70")
        rule.onNodeWithText("Next").performClick()
        // Step 3: work
        rule.onNodeWithText("Delivery rider (motorbike)").performClick()
        rule.onNodeWithText("Next").performClick()
        // Step 4: food
        rule.onNodeWithText("Halal").performClick()
        rule.onNodeWithText("Next").performClick()
        // Step 5 and 6: skip contacts and health
        rule.onNodeWithText("Skip").performClick()
        rule.onNodeWithText("Skip").performClick()
        // Step 7: targets shown. 70 kg, 175 cm, 30, male, rider → about 2506 to 2770 kcal.
        waitFor("Calories: about 2506 to 2770 kcal")
        rule.onNodeWithText("Start using the app").performClick()

        // Today screen
        waitFor("Nothing logged yet today")
        rule.onNodeWithText("Log food").performClick()

        // Search and log biryani
        waitFor("Search foods")
        rule.onNode(hasSetTextAction()).performTextInput("biryani")
        waitFor("Chicken biryani")
        rule.onNodeWithText("Chicken biryani").performClick()
        waitFor("How much did you have?")
        rule.onNodeWithText("Add").performClick()
        waitFor("kcal left for today")
        rule.onNodeWithText("OK").performClick()

        // Log a drink
        rule.onNodeWithText("Drinks").performClick()
        waitFor("Log a drink")
        rule.onAllNodesWithText("Water", substring = true).onFirst().performClick()
        waitFor("Today's drinks")

        // Back to Today: the meal is listed and a score shows
        rule.onNodeWithText("Today").performClick()
        waitFor("Chicken biryani")
        waitFor("Score so far")

        // Calendar and profile open without problems
        rule.onNodeWithText("Calendar").performClick()
        waitFor("80 and up")
        rule.onNodeWithText("Profile").performClick()
        waitFor("Your profile")
        rule.onNode(hasText("BMI", substring = true)).assertIsDisplayed()
    }
}
