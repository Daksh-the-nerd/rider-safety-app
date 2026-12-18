package app.riderhealth.engine

enum class AlertKind { HEAT, HEAT_STRONG, EXHAUSTION }

/**
 * Watches band readings and says when to warn (docs/band-and-health-spec.md, sections 5 and 6).
 *
 * Heat: heat index high AND heart rate high for this rider AND skin temperature risen, all for a while.
 * Skin temperature alone never triggers it. Over-exhaustion: heart rate very high for too long.
 * Readings from a band that is off the wrist are never used, and they reset the timers.
 */
class AlertEngine(private val ageYears: Int, private val s: HealthSettings = HealthSettings.PLACEHOLDER) {
    private var firstWornMs: Long? = null
    private val baselineTemps = mutableListOf<Double>()
    private var heatSinceMs: Long? = null
    private var heatAlertedAtMs: Long? = null
    private var strongSent = false
    private var heatQuietUntilMs = 0L
    private var hardSinceMs: Long? = null
    private var exhaustionQuietUntilMs = 0L

    /** The rider's own skin temperature at the start of the shift, once learned. */
    var skinBaselineC: Double? = null
        private set

    val heatHeartRate: Int get() = s.heatHeartRateBase - ageYears
    val exhaustionHeartRate: Double get() = HeartRate.max(ageYears) * s.exhaustionShareOfMax

    /** Feed one reading. Returns an alert to show now, or null. */
    fun onSample(x: BandSample, heatIndexC: Double?): AlertKind? {
        val hr = x.heartRate
        if (!x.worn || hr == null) {
            heatSinceMs = null; hardSinceMs = null
            return null
        }
        learnBaseline(x)
        return heat(x, hr, heatIndexC) ?: exhaustion(x, hr)
    }

    private fun learnBaseline(x: BandSample) {
        if (skinBaselineC != null) return
        val first = firstWornMs ?: x.timeMs.also { firstWornMs = it }
        x.skinTempC?.let { baselineTemps += it }
        if (x.timeMs - first >= s.ms(s.skinBaselineMinutes * 60) && baselineTemps.isNotEmpty()) {
            skinBaselineC = baselineTemps.average()
        }
    }

    fun isHeatStrain(x: BandSample, heatIndexC: Double?): Boolean {
        val hi = heatIndexC ?: return false
        val base = skinBaselineC ?: return false
        val skin = x.skinTempC ?: return false
        val hr = x.heartRate ?: return false
        return x.worn && hi + s.sunExtraC >= s.hotHeatIndexC && hr >= heatHeartRate && skin - base >= s.skinRiseC
    }

    private fun heat(x: BandSample, hr: Int, heatIndexC: Double?): AlertKind? {
        if (!isHeatStrain(x, heatIndexC)) {
            heatSinceMs = null; heatAlertedAtMs = null; strongSent = false
            return null
        }
        val since = heatSinceMs ?: x.timeMs.also { heatSinceMs = it }
        val alerted = heatAlertedAtMs
        if (alerted == null) {
            if (x.timeMs - since >= s.ms(s.heatHoldSeconds) && x.timeMs >= heatQuietUntilMs) {
                heatAlertedAtMs = x.timeMs
                heatQuietUntilMs = x.timeMs + s.ms(s.heatQuietSeconds)
                return AlertKind.HEAT
            }
        } else if (!strongSent && x.timeMs - alerted >= s.ms(s.heatStrongAfterSeconds)) {
            strongSent = true
            return AlertKind.HEAT_STRONG
        }
        return null
    }

    private fun exhaustion(x: BandSample, hr: Int): AlertKind? {
        if (hr < exhaustionHeartRate) { hardSinceMs = null; return null }
        val since = hardSinceMs ?: x.timeMs.also { hardSinceMs = it }
        if (x.timeMs - since >= s.ms(s.exhaustionHoldSeconds) && x.timeMs >= exhaustionQuietUntilMs) {
            hardSinceMs = null
            exhaustionQuietUntilMs = x.timeMs + s.ms(s.notNowSeconds)
            return AlertKind.EXHAUSTION
        }
        return null
    }

    /** The rider tapped "Not now" on the break alert. */
    fun notNow(nowMs: Long) { exhaustionQuietUntilMs = nowMs + s.ms(s.notNowSeconds); hardSinceMs = null }

    /** A break started: no alerts until it ends. */
    fun breakStarted(nowMs: Long, lengthMinutes: Int) {
        val end = nowMs + s.ms(lengthMinutes * 60)
        exhaustionQuietUntilMs = maxOf(exhaustionQuietUntilMs, end)
        heatQuietUntilMs = maxOf(heatQuietUntilMs, end)
        hardSinceMs = null; heatSinceMs = null; heatAlertedAtMs = null; strongSent = false
    }
}
