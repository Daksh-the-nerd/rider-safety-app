package app.riderhealth.health

import app.riderhealth.data.BandMinuteEntity
import app.riderhealth.data.BreakEntity
import app.riderhealth.data.DateKeys
import app.riderhealth.engine.BandSample
import app.riderhealth.engine.Effort
import app.riderhealth.engine.HealthSettings
import app.riderhealth.engine.HeartRate
import app.riderhealth.engine.HeatIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** What the pretend band acts out. */
enum class Scenario(val airTempC: Double, val humidity: Double) {
    NORMAL(30.0, 45.0),
    HOT(42.0, 35.0),
    EXHAUSTED(31.0, 40.0),
    BAND_OFF(30.0, 45.0);

    val heatIndexC: Double get() = HeatIndex.celsius(airTempC, humidity)
}

/**
 * A stand-in for the Polar Loop, for testing without the real band (test builds only).
 * Sends one reading a second. The scenario can change while it runs.
 */
class PretendBand(private val scenario: StateFlow<Scenario>, private val clock: () -> Long = System::currentTimeMillis) {
    fun samples(): Flow<BandSample> = flow {
        var current = scenario.value
        var since = 0
        var skin = 33.8
        var hr = 90.0
        var t = 0
        while (true) {
            if (scenario.value != current) { current = scenario.value; since = 0 }
            val wobble = sin(t / 7.0)
            val (targetHr, hrv) = when (current) {
                Scenario.NORMAL -> 92.0 + 6 * wobble to 48.0
                Scenario.HOT -> 158.0 + 3 * wobble to 26.0
                Scenario.EXHAUSTED -> 172.0 + 3 * wobble to 20.0
                Scenario.BAND_OFF -> 0.0 to 0.0
            }
            // Heart rate moves towards its target over about 10 seconds.
            if (targetHr > 0) hr += (targetHr - hr) * 0.3
            // Skin warms up 0.05 °C a second on a hot afternoon, after the first 30 seconds of wearing.
            skin = when {
                current == Scenario.HOT && t >= 30 -> min(skin + 0.05, 35.8)
                current == Scenario.HOT -> 33.8
                else -> skin + (33.8 - skin) * 0.1
            }
            val worn = current != Scenario.BAND_OFF
            emit(
                BandSample(
                    timeMs = clock(),
                    heartRate = if (worn) hr.roundToInt() else null,
                    hrvMs = if (worn) hrv + 2 * wobble else null,
                    skinTempC = if (worn) skin else null,
                    worn = worn,
                    breathsPerMin = if (!worn) null else when (current) {
                        Scenario.NORMAL -> 16.0; Scenario.HOT -> 22.0; Scenario.EXHAUSTED -> 27.0; Scenario.BAND_OFF -> 0.0
                    } + wobble,
                ),
            )
            t++; since++
            delay(1_000)
        }
    }

    companion object {
        /**
         * Two weeks of made-up shifts (10:00 to 22:00) so the trends and calendar have something to show,
         * plus a short low-recovery morning today so the tiredness card appears.
         */
        fun history(ageYears: Int, nowMs: Long, s: HealthSettings = HealthSettings.PLACEHOLDER, zone: ZoneId = ZoneId.systemDefault()): Pair<List<BandMinuteEntity>, List<BreakEntity>> {
            val rnd = Random(42)
            val minutes = mutableListOf<BandMinuteEntity>()
            val breaks = mutableListOf<BreakEntity>()
            val today = LocalDate.now(zone)
            for (daysAgo in 14 downTo 1) {
                val day = today.minusDays(daysAgo.toLong())
                val key = DateKeys.of(day)
                val start = day.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
                val resting = 60 + rnd.nextInt(6)
                val hrv = 45.0 + rnd.nextDouble() * 12
                val hardness = rnd.nextDouble()
                val hi = 33.0 + rnd.nextDouble() * 8
                val breakStarts = (1..(3 + rnd.nextInt(4))).map { 60 + it * 120 + rnd.nextInt(30) }
                for (m in 0 until 12 * 60) {
                    val onBreak = breakStarts.any { m in it until it + 12 }
                    val hr = when {
                        m < 8 -> resting + rnd.nextInt(3)
                        onBreak -> resting + 10 + rnd.nextInt(6)
                        else -> (95 + 45 * hardness * rnd.nextDouble() + 15 * sin(m / 40.0)).roundToInt()
                    }
                    val share = HeartRate.reserveShare(hr, resting, ageYears)
                    minutes += BandMinuteEntity(
                        timeMs = start + m * 60_000L, dateKey = key, heartRate = hr,
                        hrvMs = if (m < s.morningMinutes) hrv + rnd.nextDouble() * 4 else 30.0 + rnd.nextDouble() * 10,
                        skinTempC = 33.5 + rnd.nextDouble(), worn = true,
                        level = Effort.level(share, hi, s).name, pretend = true,
                    )
                }
                breakStarts.forEachIndexed { i, b ->
                    val len = if (i % 3 == 2) 6 else 12
                    breaks += BreakEntity(startMs = start + b * 60_000L, endMs = start + (b + len) * 60_000L, dateKey = key, pretend = true)
                }
            }
            // Today: 30 minutes of low-recovery readings, starting 2 hours ago.
            val morningStart = nowMs - 2 * 3_600_000L
            for (m in 0 until s.morningMinutes) {
                minutes += BandMinuteEntity(
                    timeMs = morningStart + m * 60_000L, dateKey = DateKeys.of(nowMs), heartRate = 66 + rnd.nextInt(4),
                    hrvMs = 34.0 + rnd.nextDouble() * 3, skinTempC = 33.6, worn = true, level = "EASY", pretend = true,
                )
            }
            return minutes to breaks
        }
    }
}
