package app.riderhealth.engine

import kotlin.math.acos
import kotlin.math.sqrt

/**
 * Every number behind crash detection (docs/crash-detection-spec.md, section 4), in one place.
 * Cautious starting values, to be set from drop tests, tip-over tests and normal riding data.
 * All of them are listed in the "Rider Health: things to confirm" doc.
 */
data class CrashSettings(
    /** A jolt this big (in g, total acceleration) can start a check. Potholes at the handlebar are usually 2 to 3 g. */
    val joltG: Double = 4.0,
    /** Spinning this fast (radians a second, about 290° a second) can start a check. */
    val tumbleRadS: Double = 5.0,
    /** A sudden stop: this much speed (km/h) lost ... */
    val stopDropKmh: Double = 30.0,
    /** ... within this time (ms). */
    val stopWithinMs: Long = 1_500,
    /** Jolts and stops only count if the rider went at least this fast (km/h) ... */
    val movingKmh: Double = 10.0,
    /** ... in this time before (ms). */
    val movingWithinMs: Long = 30_000,
    /** GPS speed is only trusted when its accuracy is this good (metres) or better. */
    val goodGpsM: Double = 20.0,
    /** Stage 2 (confirm) lasts this long after the trigger (ms). */
    val confirmMs: Long = 10_000,
    /** Stage 3 (check the rider) ends this long after the trigger (ms). */
    val checkEndMs: Long = 40_000,
    /** Speed this low counts as stopped (km/h). */
    val stoppedKmh: Double = 5.0,
    /** Riding again at this speed (km/h) cancels the check. */
    val ridingAgainKmh: Double = 15.0,
    /** The phone tilted this far from how it sat while riding counts as tipped over (degrees). */
    val tippedDeg: Double = 60.0,
    /** Back within this angle counts as upright again (degrees). */
    val uprightDeg: Double = 30.0,
    /** Movement (spread of acceleration, in g) below this counts as lying still. */
    val stillG: Double = 0.15,
    /** Movement above this while stopped means someone is handling the phone (g). */
    val handledG: Double = 0.30,
    // Points
    val joltPoints: Int = 3,
    val tumblePoints: Int = 3,
    val stopPoints: Int = 2,
    val stoppedPoints: Int = 2,
    val tippedPoints: Int = 2,
    val stillPoints: Int = 2,
    val stillLaterPoints: Int = 2,
    val handledPoints: Int = -5,
    val uprightPoints: Int = -2,
    // The must-have pair: a very sudden stop AND a heart-rate spike.
    /** Heart rate this much above the rider's level just before (bpm) counts as a spike. */
    val hrSpikeBpm: Int = 30,
    /** The spike must come within this time after the stop (ms) ... */
    val hrSpikeAfterMs: Long = 20_000,
    /** ... or at most this long before it (ms). */
    val hrSpikeBeforeMs: Long = 5_000,
    /** The rider's level is the average heart rate over this time before the stop (ms). */
    val hrBaselineMs: Long = 30_000,
    /** The band counts as worn if a heart rate arrived within this time (ms). */
    val bandActiveWithinMs: Long = 10_000,
    val hrSpikePoints: Int = 4,
    /**
     * Without the band (no heart rate), the phone signs alone must reach this score.
     * With the band, the countdown needs the sudden stop and the heart-rate spike together.
     */
    val threshold: Int = 9,
    /** Seconds in the countdown before help is alerted. */
    val countdownSeconds: Int = 30,
)

/** One reading from the phone's motion sensors. Gravity is the phone's gravity direction (any units). */
data class MotionSample(val timeMs: Long, val accelG: Double, val gyroRadS: Double, val gx: Double, val gy: Double, val gz: Double)

/** One GPS reading. */
data class GpsSample(val timeMs: Long, val speedKmh: Double, val accuracyM: Double)

enum class CrashTrigger { JOLT, TUMBLE, SUDDEN_STOP, HEART_SPIKE }

sealed class CrashEvent {
    /** Something sudden happened; a check has started. */
    data class CheckStarted(val atMs: Long, val triggers: Set<CrashTrigger>) : CrashEvent()
    /** The check finished. [countdown] is true when the score was high enough. */
    data class Decided(val atMs: Long, val triggers: Set<CrashTrigger>, val score: Int, val countdown: Boolean) : CrashEvent()
    /** The rider rode on, so the check stopped early. */
    data class RodeOn(val atMs: Long, val triggers: Set<CrashTrigger>) : CrashEvent()
}

/**
 * Decides when a crash may have happened (docs/crash-detection-spec.md, section 4).
 *
 * The rule: a **very sudden stop** (GPS speed) **and a heart-rate spike** (band) together are a crash, and the countdown
 * starts straight away. A jolt, a tumble, the bike lying down and no movement only add confirmation (points in the log).
 * If the band is not worn, there is no heart rate, so the phone signs alone must reach [CrashSettings.threshold].
 *
 * Feed it motion, GPS and heart-rate readings in time order; it returns an event when something changes.
 */
class CrashDetector(private val s: CrashSettings = CrashSettings()) {
    private val gps = ArrayDeque<GpsSample>()
    private var lastMovingMs = Long.MIN_VALUE / 2
    /** How the phone sits while riding: average gravity direction. */
    private var ridingGravity: DoubleArray? = null

    private var checkStartMs: Long? = null
    private var triggers = mutableSetOf<CrashTrigger>()
    private val window = mutableListOf<MotionSample>()
    private val windowGps = mutableListOf<GpsSample>()
    private val hr = ArrayDeque<Pair<Long, Int>>()
    private var stopAtMs: Long? = null
    private var baselineHr: Double? = null
    private var bandAtStart = false

    val checking: Boolean get() = checkStartMs != null

    fun onGps(g: GpsSample): CrashEvent? {
        if (g.accuracyM <= s.goodGpsM) {
            if (g.speedKmh >= s.movingKmh) lastMovingMs = g.timeMs
            gps.addLast(g)
            while (gps.isNotEmpty() && g.timeMs - gps.first().timeMs > s.movingWithinMs) gps.removeFirst()
        }
        checkStartMs?.let {
            windowGps += g
            if (stopAtMs == null && g.accuracyM <= s.goodGpsM) {
                val before = gps.filter { g.timeMs - it.timeMs in 1..s.stopWithinMs }.maxOfOrNull { it.speedKmh }
                if (before != null && before - g.speedKmh >= s.stopDropKmh) {
                    triggers += CrashTrigger.SUDDEN_STOP
                    markStop(g.timeMs)
                    pairCheck(g.timeMs)?.let { return it }
                }
            }
            if (g.accuracyM <= s.goodGpsM && g.speedKmh >= s.ridingAgainKmh && g.timeMs - it > 3_000) return finishRodeOn(g.timeMs)
            return null
        }
        // Sudden stop: much speed lost in a short time.
        if (g.accuracyM <= s.goodGpsM && wasMoving(g.timeMs)) {
            val before = gps.filter { g.timeMs - it.timeMs in 1..s.stopWithinMs }.maxOfOrNull { it.speedKmh }
            if (before != null && before - g.speedKmh >= s.stopDropKmh) {
                val ev = start(g.timeMs, CrashTrigger.SUDDEN_STOP)
                markStop(g.timeMs)
                return pairCheck(g.timeMs) ?: ev
            }
        }
        return null
    }

    private fun markStop(at: Long) {
        stopAtMs = at
        val before = hr.filter { at - it.first in 0..s.hrBaselineMs }.map { it.second }
        baselineHr = before.takeIf { it.isNotEmpty() }?.average()
    }

    /** A heart-rate reading from the band (only while it is on the wrist). */
    fun onHeartRate(timeMs: Long, bpm: Int): CrashEvent? {
        hr.addLast(timeMs to bpm)
        while (hr.isNotEmpty() && timeMs - hr.first().first > s.hrBaselineMs + s.hrSpikeAfterMs + s.hrSpikeBeforeMs) hr.removeFirst()
        return pairCheck(timeMs)
    }

    private fun bandActive(now: Long) = hr.isNotEmpty() && now - hr.last().first <= s.bandActiveWithinMs

    /** The must-have pair: once the sudden stop and the heart-rate spike have both happened, it is a crash. */
    private fun pairCheck(now: Long): CrashEvent? {
        val stop = stopAtMs ?: return null
        val base = baselineHr ?: return null
        val spike = hr.any { (t, b) -> t - stop in -s.hrSpikeBeforeMs..s.hrSpikeAfterMs && b - base >= s.hrSpikeBpm }
        if (!spike) return null
        triggers += CrashTrigger.HEART_SPIKE
        val sc = score()
        val ev = CrashEvent.Decided(now, triggers.toSet(), sc, countdown = true)
        reset()
        return ev
    }

    fun onMotion(m: MotionSample): CrashEvent? {
        val start = checkStartMs
        if (start == null) {
            learnRidingGravity(m)
            val t = buildSet {
                if (m.accelG >= s.joltG && wasMoving(m.timeMs)) add(CrashTrigger.JOLT)
                if (m.gyroRadS >= s.tumbleRadS) add(CrashTrigger.TUMBLE)
            }
            if (t.isEmpty()) return null
            val ev = start(m.timeMs, t.first())
            triggers += t
            return (ev as CrashEvent.CheckStarted).copy(triggers = triggers.toSet())
        }
        // More triggers in the first second count too (a jolt and a tumble together).
        if (m.timeMs - start <= 1_000) {
            if (m.accelG >= s.joltG) triggers += CrashTrigger.JOLT
            if (m.gyroRadS >= s.tumbleRadS) triggers += CrashTrigger.TUMBLE
        }
        window += m
        if (m.timeMs - start >= s.checkEndMs) return decide(m.timeMs)
        return null
    }

    private fun wasMoving(now: Long) = now - lastMovingMs <= s.movingWithinMs

    private fun learnRidingGravity(m: MotionSample) {
        if (m.accelG > 1.5 || m.gyroRadS > 1.0) return
        val g = norm(m.gx, m.gy, m.gz) ?: return
        val r = ridingGravity
        ridingGravity = if (r == null) g else DoubleArray(3) { r[it] * 0.98 + g[it] * 0.02 }
    }

    private fun start(at: Long, t: CrashTrigger): CrashEvent {
        checkStartMs = at
        bandAtStart = bandActive(at)
        triggers = mutableSetOf(t)
        window.clear(); windowGps.clear()
        return CrashEvent.CheckStarted(at, triggers.toSet())
    }

    /** The crash score for what has been seen so far (exposed for tests and the tuning screen). */
    fun score(): Int {
        val start = checkStartMs ?: return 0
        var p = 0
        if (CrashTrigger.JOLT in triggers) p += s.joltPoints
        if (CrashTrigger.TUMBLE in triggers) p += s.tumblePoints
        if (CrashTrigger.SUDDEN_STOP in triggers) p += s.stopPoints
        if (CrashTrigger.HEART_SPIKE in triggers) p += s.hrSpikePoints
        // Skip the first second: that is the impact itself.
        val confirm = window.filter { it.timeMs - start in 1_000..s.confirmMs }
        val later = window.filter { it.timeMs - start > s.confirmMs }
        val goodGps = windowGps.filter { it.accuracyM <= s.goodGpsM }
        if (goodGps.isNotEmpty() && goodGps.all { it.speedKmh <= s.stoppedKmh }) p += s.stoppedPoints
        if (confirm.isNotEmpty() && confirm.count { tilt(it) >= s.tippedDeg } >= confirm.size * 0.7) p += s.tippedPoints
        if (confirm.isNotEmpty() && spread(confirm) < s.stillG) p += s.stillPoints
        if (later.isNotEmpty()) {
            val sp = spread(later)
            if (sp < s.stillG) p += s.stillLaterPoints
            if (sp > s.handledG) p += s.handledPoints
            if (later.takeLast(maxOf(1, later.size / 5)).all { tilt(it) < s.uprightDeg }) p += s.uprightPoints
        }
        return p
    }

    private fun decide(at: Long): CrashEvent {
        val sc = score()
        // With the band on, only the stop + spike pair starts the countdown (handled in pairCheck).
        val ev = CrashEvent.Decided(at, triggers.toSet(), sc, !bandAtStart && sc >= s.threshold)
        reset()
        return ev
    }

    private fun finishRodeOn(at: Long): CrashEvent {
        val ev = CrashEvent.RodeOn(at, triggers.toSet())
        reset()
        return ev
    }

    private fun reset() {
        checkStartMs = null
        stopAtMs = null
        baselineHr = null
        bandAtStart = false
        triggers = mutableSetOf()
        window.clear(); windowGps.clear()
    }

    /** Angle (degrees) between how the phone sits now and how it sat while riding. Unknown riding position counts as upright. */
    private fun tilt(m: MotionSample): Double {
        val r = ridingGravity ?: return 0.0
        val g = norm(m.gx, m.gy, m.gz) ?: return 0.0
        val dot = (r[0] * g[0] + r[1] * g[1] + r[2] * g[2]).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(dot))
    }

    private fun spread(xs: List<MotionSample>): Double {
        val mean = xs.sumOf { it.accelG } / xs.size
        return sqrt(xs.sumOf { (it.accelG - mean) * (it.accelG - mean) } / xs.size)
    }

    private fun norm(x: Double, y: Double, z: Double): DoubleArray? {
        val n = sqrt(x * x + y * y + z * z)
        return if (n < 1e-6) null else doubleArrayOf(x / n, y / n, z / n)
    }
}
