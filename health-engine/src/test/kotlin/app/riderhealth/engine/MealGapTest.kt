package app.riderhealth.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealGapTest {
    private val h = 3_600_000L
    private val start = 0L

    @Test fun remindsAfterSixHoursAwake() =
        assertTrue(MealGap.shouldRemind(start + 7 * h, 15, start + 1 * h, start, null))

    @Test fun notBeforeSixHours() =
        assertFalse(MealGap.shouldRemind(start + 5 * h, 13, start + 1 * h, start, null))

    @Test fun notAtNight() =
        assertFalse(MealGap.shouldRemind(start + 10 * h, 23, start, start, null))

    @Test fun notTwiceWithinTwoHours() =
        assertFalse(MealGap.shouldRemind(start + 8 * h, 16, start, start, start + 7 * h))

    @Test fun againAfterTwoHours() =
        assertTrue(MealGap.shouldRemind(start + 9 * h + 1, 17, start, start, start + 7 * h))
}
