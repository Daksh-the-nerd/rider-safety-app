package app.riderhealth.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthTest {
    private val s = HealthSettings.PLACEHOLDER
    private val min = 60_000L

    @Test fun maxHeartRateTanaka() = assertEquals(187.0, HeartRate.max(30), 0.001)

    @Test fun heatIndexMatchesNwsTable() {
        // NWS chart: 96 °F at 65% humidity feels like 121 °F (49.4 °C).
        assertEquals(49.4, HeatIndex.celsius((96 - 32) * 5 / 9.0, 65.0), 0.7)
        // Mild day: close to the air temperature.
        assertEquals(24.0, HeatIndex.celsius(24.0, 40.0), 1.0)
    }

    @Test fun effortLevels() {
        assertEquals(EffortLevel.EASY, Effort.level(0.30, 25.0))
        assertEquals(EffortLevel.HARD, Effort.level(0.60, 25.0))
        assertEquals(EffortLevel.TOO_HARD, Effort.level(0.75, 25.0))
        // 0.47 is easy on a mild day but hard at heat index 35 °C (limit drops by 5 points).
        assertEquals(EffortLevel.EASY, Effort.level(0.47, 25.0))
        assertEquals(EffortLevel.HARD, Effort.level(0.47, 35.0))
        assertEquals(EffortLevel.NO_BAND, Effort.now(BandSample(0, null, null, null, false), 30, 70, 30.0).level)
    }

    /** Shift of [minutes] minutes, one reading a minute, built by [f]. */
    private fun run(e: AlertEngine, minutes: Int, hi: Double?, f: (Int) -> BandSample): List<Pair<Int, AlertKind>> =
        (0 until minutes).mapNotNull { m -> e.onSample(f(m), hi)?.let { m to it } }

    @Test fun heatAlertNeedsAllThree() {
        // 30 min to learn skin 34 °C, then hot: HR 155 (limit 150), skin 35.2 (+1.2).
        val e = AlertEngine(30)
        val alerts = run(e, 60, 36.0) { m ->
            if (m <= 30) BandSample(m * min, 100, 50.0, 34.0, true) else BandSample(m * min, 155, 30.0, 35.2, true)
        }
        // Conditions start at minute 31, so the alert comes 5 minutes later.
        assertEquals(listOf(36 to AlertKind.HEAT, 51 to AlertKind.HEAT_STRONG), alerts)
    }

    @Test fun noHeatAlertWithoutSkinRiseOrHeat() {
        val noSkin = run(AlertEngine(30), 60, 36.0) { m -> BandSample(m * min, if (m <= 30) 100 else 155, null, 34.0, true) }
        assertTrue(noSkin.none { it.second == AlertKind.HEAT })
        val mild = run(AlertEngine(30), 60, 28.0) { m -> BandSample(m * min, if (m <= 30) 100 else 155, null, if (m <= 30) 34.0 else 35.5, true) }
        assertTrue(mild.isEmpty())
    }

    @Test fun exhaustionAfterTenMinutesAndNotNowWaits() {
        // Limit at 30 = 0.85 × 187 = 159 bpm.
        val e = AlertEngine(30)
        val first = run(e, 12, null) { m -> BandSample(m * min, 165, 20.0, 34.0, true) }
        assertEquals(listOf(10 to AlertKind.EXHAUSTION), first)
        e.notNow(12 * min)
        val more = (12 until 40).mapNotNull { m -> e.onSample(BandSample(m * min, 165, 20.0, 34.0, true), null)?.let { m to it } }
        // Quiet for 20 minutes after "Not now"; still too hard at minute 32, so it asks again.
        assertEquals(32 to AlertKind.EXHAUSTION, more.first())
    }

    @Test fun bandOffResetsAndNeverAlerts() {
        val e = AlertEngine(30)
        val alerts = run(e, 30, 45.0) { m -> BandSample(m * min, if (m % 3 == 0) null else 170, null, 36.0, m % 3 != 0) }
        assertTrue(alerts.isEmpty())
    }

    @Test fun demoModeIsTenTimesFaster() {
        val e = AlertEngine(30, HealthSettings.DEMO)
        val alerts = (0 until 70).mapNotNull { sec -> e.onSample(BandSample(sec * 1000L, 165, 20.0, 34.0, true), null)?.let { sec to it } }
        assertEquals(60 to AlertKind.EXHAUSTION, alerts.first())
    }

    @Test fun dayHealthAndBreaks() {
        val minutes = (0 until 300).map { m ->
            val level = when { m < 200 -> EffortLevel.EASY; m < 270 -> EffortLevel.HARD; else -> EffortLevel.TOO_HARD }
            MinuteReading(m * min, if (m in 50..60) 60 else 90, if (m < 30) 50.0 else 40.0, true, level)
        }
        val d = DayHealthCalc.from(minutes, listOf(12.0, 5.0))
        assertEquals(300, d.wornMinutes)
        assertEquals(60, d.restingHr)
        assertEquals(50.0, d.morningHrv!!, 0.01)
        assertEquals(0.9, d.safeShare!!, 0.001)
        assertEquals(2, d.breaksExpected)
        assertEquals(1, d.breaksTaken)
        assertEquals(0.5, d.breaksShare!!, 0.001)
    }

    @Test fun tirednessNeedsFiveDaysAndA20PercentDrop() {
        assertFalse(DayHealthCalc.tired(30.0, listOf(50.0, 50.0, 50.0)))
        assertTrue(DayHealthCalc.tired(38.0, List(6) { 50.0 }))
        assertFalse(DayHealthCalc.tired(42.0, List(6) { 50.0 }))
        assertNull(DayHealth(0, null, null, null, emptyMap(), 0, 0).breaksShare)
    }
}
