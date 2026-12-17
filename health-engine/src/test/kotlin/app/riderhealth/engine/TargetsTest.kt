package app.riderhealth.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetsTest {
    private val man = BodyProfile(30, Sex.MALE, 175.0, 70.0, WorkType.DELIVERY_RIDER)
    private val woman = BodyProfile(25, Sex.FEMALE, 160.0, 55.0, WorkType.INDOOR_WORK)

    @Test fun mifflinMan() {
        // 10×70 + 6.25×175 − 5×30 + 5 = 700 + 1093.75 − 150 + 5
        assertEquals(1648.75, Mifflin.restingKcal(man), 0.001)
    }

    @Test fun mifflinWoman() {
        // 10×55 + 6.25×160 − 5×25 − 161 = 550 + 1000 − 125 − 161
        assertEquals(1264.0, Mifflin.restingKcal(woman), 0.001)
    }

    @Test fun riderEstimateUsesActivityLevel() {
        // Rider PAL 1.6 → burned = resting × 0.6
        assertEquals(1648.75 * 0.6, ActivityEstimate.burnedKcal(man), 0.001)
    }

    @Test fun calorieRangeIsTotalPlusMinusFivePercent() {
        val t = TargetCalculator.calculate(man)
        val total = 1648.75 * 1.6
        assertEquals(total * 0.95, t.calories.low, 0.001)
        assertEquals(total * 1.05, t.calories.high, 0.001)
    }

    @Test fun bandBurnedReplacesEstimate() {
        val t = TargetCalculator.calculate(man, burnedKcal = 1000.0)
        assertEquals(2648.75, t.calories.middle, 0.001)
    }

    @Test fun proteinWaterCarbsFat() {
        val t = TargetCalculator.calculate(man, sweatLossMl = 500.0)
        assertEquals(70.0, t.proteinG.low, 0.001)
        assertEquals(98.0, t.proteinG.high, 0.001)
        assertEquals(70 * 30.0 + 500, t.waterMl.low, 0.001)
        assertEquals(70 * 35.0 + 500, t.waterMl.high, 0.001)
        val total = 1648.75 * 1.6
        assertEquals(total * 0.45 / 4, t.carbsG.low, 0.001)
        assertEquals(total * 0.35 / 9, t.fatG.high, 0.001)
    }

    @Test fun bmi() {
        assertEquals(22.86, man.bmi, 0.01)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsImpossibleWeight() {
        BodyProfile(30, Sex.MALE, 175.0, 10.0, WorkType.OTHER)
    }

    @Test fun rangeContains() {
        assertTrue(1500.0 in Range(1000.0, 2000.0))
    }
}
