package app.riderhealth.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/** Simulated rides: 50 motion readings and 1 GPS reading a second. */
class CrashTest {
    private class Ride(val d: CrashDetector = CrashDetector()) {
        var t = 0L
        val events = mutableListOf<CrashEvent>()
        /** Riding upright: gravity along y, small road vibration. */
        fun ride(seconds: Int, kmh: Double = 35.0, bumpEvery: Int = 0) = repeat(seconds) { sec ->
            repeat(50) { i ->
                val bump = bumpEvery > 0 && sec % bumpEvery == 0 && i == 10
                motion(if (bump) 2.6 else 1.0 + 0.08 * sin(i * 0.9), 0.3, 0.0, 1.0, 0.0)
            }
            gps(kmh)
        }
        fun motion(a: Double, gyro: Double, gx: Double, gy: Double, gz: Double) {
            t += 20; d.onMotion(MotionSample(t, a, gyro, gx, gy, gz))?.let { events += it }
        }
        fun gps(kmh: Double, acc: Double = 8.0) { d.onGps(GpsSample(t, kmh, acc))?.let { events += it } }
        /** The bike goes down: a jolt and a spin, then lying on its side. */
        fun crash() {
            motion(6.5, 7.0, 0.0, 1.0, 0.0)
            repeat(10) { motion(3.0, 6.0, 0.5, 0.5, 0.0) }
        }
        /** Lying still on its side, GPS at 0 km/h. */
        fun lie(seconds: Int) = repeat(seconds) { repeat(50) { motion(1.0 + 0.01 * sin(it.toDouble()), 0.02, 1.0, 0.0, 0.0) }; gps(0.0) }
        val decided get() = events.filterIsInstance<CrashEvent.Decided>()
    }

    @Test fun crashStartsCountdown() {
        val r = Ride()
        r.ride(40)
        r.crash()
        r.lie(45)
        val d = r.decided.single()
        assertTrue("score ${d.score}", d.countdown)
        assertTrue(CrashTrigger.JOLT in d.triggers && CrashTrigger.TUMBLE in d.triggers)
        assertTrue(r.events.first() is CrashEvent.CheckStarted)
    }

    @Test fun potholesNeverTrigger() {
        val r = Ride()
        r.ride(300, bumpEvery = 3)
        assertTrue(r.events.isEmpty())
    }

    @Test fun droppedPhoneWhileParkedIsIgnored() {
        val r = Ride()
        r.lie(60)                                  // parked for a minute
        r.motion(5.0, 0.5, 0.0, 1.0, 0.0)          // phone dropped: a jolt, no spin
        r.lie(45)
        assertTrue(r.events.isEmpty())
    }

    @Test fun riderPicksUpPhoneAndIsFine() {
        val r = Ride()
        r.ride(40)
        r.crash()
        r.lie(10)
        // Phone picked up and used, held upright.
        repeat(30) { repeat(50) { i -> r.motion(1.0 + 0.5 * sin(i * 0.7), 0.8, 0.0, 1.0, 0.0) }; r.gps(0.0) }
        val d = r.decided.single()
        assertFalse("score ${d.score}", d.countdown)
    }

    @Test fun ridingOnCancelsCheck() {
        val r = Ride()
        r.ride(40)
        r.crash()
        r.lie(5)
        r.ride(10)
        assertTrue(r.events.last() is CrashEvent.RodeOn)
        assertTrue(r.decided.isEmpty())
    }

    @Test fun suddenStopIsATrigger() {
        val r = Ride()
        r.ride(40, kmh = 45.0)
        r.gps(5.0)
        val start = r.events.filterIsInstance<CrashEvent.CheckStarted>().single()
        assertEquals(setOf(CrashTrigger.SUDDEN_STOP), start.triggers)
    }

    /** Band on: one heart-rate reading a second during the ride. */
    private fun Ride.rideWithBand(seconds: Int, kmh: Double, bpm: Int) = repeat(seconds) {
        ride(1, kmh); d.onHeartRate(t, bpm)?.let { events += it }
    }
    private fun Ride.heart(bpm: Int, seconds: Int) = repeat(seconds) {
        repeat(50) { motion(1.0, 0.02, 0.0, 1.0, 0.0) }; gps(0.0); d.onHeartRate(t, bpm)?.let { events += it }
    }

    @Test fun suddenStopAndHeartSpikeIsACrash() {
        val r = Ride()
        r.rideWithBand(40, kmh = 60.0, bpm = 100)
        r.gps(0.0) // 60 → 0 km/h in one second
        r.heart(145, 5)
        val d = r.decided.single()
        assertTrue(d.countdown)
        assertTrue(CrashTrigger.SUDDEN_STOP in d.triggers && CrashTrigger.HEART_SPIKE in d.triggers)
    }

    @Test fun withBandOnPhoneSignsAloneAreNotEnough() {
        // The bike goes down and lies still, but the heart rate stays level: no countdown, only a log entry.
        val r = Ride()
        r.rideWithBand(40, kmh = 35.0, bpm = 100)
        r.crash()
        repeat(45) { r.lie(1); r.d.onHeartRate(r.t, 102)?.let { r.events += it } }
        assertFalse(r.decided.any { it.countdown })
    }

    @Test fun heartSpikeWithoutStopIsNothing() {
        // Running up the stairs: heart rate jumps, no sudden stop.
        val r = Ride()
        r.rideWithBand(40, kmh = 0.0, bpm = 95)
        r.heart(150, 20)
        assertTrue(r.decided.isEmpty())
    }
}
