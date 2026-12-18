package app.riderhealth.engine

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One reading from the band. Null values mean the band did not send that reading. */
data class BandSample(
    val timeMs: Long,
    val heartRate: Int?,
    /** Recovery: RMSSD heart-rate variability in milliseconds. */
    val hrvMs: Double?,
    val skinTempC: Double?,
    val worn: Boolean,
    /** Breaths a minute, worked out from the beat-to-beat heart signal. */
    val breathsPerMin: Double? = null,
)

enum class StressLevel { LOW, MEDIUM, HIGH }

/** Estimates shown on the Band page. Starting values, listed in the "things to confirm" doc. */
object BodyEstimates {
    /** Stress from recovery (HRV) compared with the rider's own normal: 90% or more low, 70 to 90% medium, below 70% high. */
    fun stress(hrvMs: Double?, normalHrvMs: Double?): StressLevel? {
        val hrv = hrvMs ?: return null
        val normal = normalHrvMs ?: 45.0
        val r = hrv / normal
        return when {
            r >= 0.9 -> StressLevel.LOW
            r >= 0.7 -> StressLevel.MEDIUM
            else -> StressLevel.HIGH
        }
    }

    /** Sweat lost per hour (litres) by effort, half as much again when the heat index is 32 °C or more. */
    fun sweatLitresPerHour(level: EffortLevel, heatIndexC: Double?, s: HealthSettings = HealthSettings.PLACEHOLDER): Double {
        val base = when (level) {
            EffortLevel.EASY -> 0.3
            EffortLevel.HARD -> 0.6
            EffortLevel.TOO_HARD -> 1.0
            EffortLevel.NO_BAND -> 0.0
        }
        return base * if (heatIndexC != null && heatIndexC >= s.hotHeatIndexC) 1.5 else 1.0
    }
}

enum class EffortLevel { EASY, HARD, TOO_HARD, NO_BAND }

/** How hard the body is working right now, for the ring on the Today screen. */
data class EffortNow(val level: EffortLevel, val reserveShare: Double, val heartRate: Int?, val heatIndexC: Double?)

object HeartRate {
    /** Estimated maximum heart rate (Tanaka, Monahan and Seals 2001): 208 − 0.7 × age. */
    fun max(ageYears: Int): Double = 208.0 - 0.7 * ageYears

    /**
     * Calories burned per minute from heart rate (Keytel and others, 2005). An estimate, to be confirmed.
     * Never below resting burn of about 1 kcal a minute.
     */
    fun kcalPerMinute(heartRate: Int, ageYears: Int, weightKg: Double, sex: Sex): Double {
        val kj = if (sex == Sex.MALE) -55.0969 + 0.6309 * heartRate + 0.1988 * weightKg + 0.2017 * ageYears
        else -20.4022 + 0.4472 * heartRate - 0.1263 * weightKg + 0.074 * ageYears
        return (kj / 4.184).coerceAtLeast(1.0)
    }

    /** Share of heart-rate reserve in use: 0 at rest, 1 at maximum. */
    fun reserveShare(heartRate: Int, restingHr: Int, ageYears: Int): Double {
        val max = max(ageYears)
        if (max <= restingHr) return 1.0
        return ((heartRate - restingHr) / (max - restingHr)).coerceIn(0.0, 1.0)
    }
}

object Effort {
    fun now(sample: BandSample?, ageYears: Int, restingHr: Int, heatIndexC: Double?, s: HealthSettings = HealthSettings.PLACEHOLDER): EffortNow {
        val hr = sample?.heartRate
        if (sample == null || !sample.worn || hr == null) return EffortNow(EffortLevel.NO_BAND, 0.0, null, heatIndexC)
        val share = HeartRate.reserveShare(hr, restingHr, ageYears)
        return EffortNow(level(share, heatIndexC, s), share, hr, heatIndexC)
    }

    fun level(reserveShare: Double, heatIndexC: Double?, s: HealthSettings = HealthSettings.PLACEHOLDER): EffortLevel {
        val hi = heatIndexC?.plus(s.sunExtraC)
        val lower = when {
            hi == null -> 0.0
            hi >= s.veryHotHeatIndexC -> s.veryHotLowersBy
            hi >= s.hotHeatIndexC -> s.hotLowersBy
            else -> 0.0
        }
        return when {
            reserveShare > s.redAboveReserve - lower -> EffortLevel.TOO_HARD
            reserveShare >= s.greenBelowReserve - lower -> EffortLevel.HARD
            else -> EffortLevel.EASY
        }
    }
}

/**
 * Heat index ("feels like" with humidity) from the US National Weather Service formula (Rothfusz regression,
 * with its standard adjustments). Works in °F inside and returns °C.
 */
object HeatIndex {
    fun celsius(airTempC: Double, relativeHumidity: Double): Double {
        val t = airTempC * 9 / 5 + 32
        val rh = relativeHumidity.coerceIn(0.0, 100.0)
        val simple = 0.5 * (t + 61.0 + (t - 68.0) * 1.2 + rh * 0.094)
        val f = if ((simple + t) / 2 < 80.0) {
            simple
        } else {
            var hi = -42.379 + 2.04901523 * t + 10.14333127 * rh - 0.22475541 * t * rh -
                0.00683783 * t * t - 0.05481717 * rh * rh + 0.00122874 * t * t * rh +
                0.00085282 * t * rh * rh - 0.00000199 * t * t * rh * rh
            if (rh < 13 && t in 80.0..112.0) hi -= ((13 - rh) / 4) * sqrt((17 - kotlin.math.abs(t - 95.0)) / 17)
            if (rh > 85 && t in 80.0..87.0) hi += ((rh - 85) / 10) * ((87 - t) / 5)
            hi
        }
        return (f - 32) * 5 / 9
    }
}

/** What one day of band data adds up to. */
data class DayHealth(
    val wornMinutes: Int,
    /** Lowest 5-minute average heart rate. */
    val restingHr: Int?,
    /** Average recovery (HRV) in the first minutes of the day. */
    val morningHrv: Double?,
    /** Share of worn minutes that were not "too hard". Null if the band was not worn. */
    val safeShare: Double?,
    val minutesByLevel: Map<EffortLevel, Int>,
    val breaksTaken: Int,
    val breaksExpected: Int,
) {
    /** Share of expected breaks taken, for the daily score. Null when no break was expected. */
    val breaksShare: Double? get() = if (breaksExpected == 0) null else (breaksTaken.toDouble() / breaksExpected).coerceAtMost(1.0)
}

/** One minute of stored band data. */
data class MinuteReading(val timeMs: Long, val heartRate: Int?, val hrvMs: Double?, val worn: Boolean, val level: EffortLevel)

object DayHealthCalc {
    fun from(minutes: List<MinuteReading>, breakLengthsMinutes: List<Double>, s: HealthSettings = HealthSettings.PLACEHOLDER): DayHealth {
        val worn = minutes.filter { it.worn && it.heartRate != null }.sortedBy { it.timeMs }
        val rest = worn.map { it.heartRate!! }.windowed(5).minOfOrNull { it.average() }?.roundToInt()
        val morning = worn.take(s.morningMinutes).mapNotNull { it.hrvMs }.takeIf { it.isNotEmpty() }?.average()
        val byLevel = worn.groupingBy { it.level }.eachCount()
        val safe = if (worn.isEmpty()) null else 1.0 - (byLevel[EffortLevel.TOO_HARD] ?: 0).toDouble() / worn.size
        return DayHealth(
            wornMinutes = worn.size,
            restingHr = rest,
            morningHrv = morning,
            safeShare = safe,
            minutesByLevel = byLevel,
            breaksTaken = breakLengthsMinutes.count { it >= s.minBreakMinutes },
            breaksExpected = worn.size / s.breakEveryMinutes,
        )
    }

    /** Resting heart rate to use now: the lowest of recent days, or the default. */
    fun restingHr(recentDays: List<DayHealth>, s: HealthSettings = HealthSettings.PLACEHOLDER): Int =
        recentDays.mapNotNull { it.restingHr }.minOrNull() ?: s.defaultRestingHr

    /** True when this morning's recovery is well below the rider's own recent average. */
    fun tired(todayMorningHrv: Double?, earlierMorningHrv: List<Double>, s: HealthSettings = HealthSettings.PLACEHOLDER): Boolean {
        if (todayMorningHrv == null || earlierMorningHrv.size < s.tiredMinDays) return false
        return todayMorningHrv < earlierMorningHrv.takeLast(7).average() * (1 - s.tiredHrvDrop)
    }
}
