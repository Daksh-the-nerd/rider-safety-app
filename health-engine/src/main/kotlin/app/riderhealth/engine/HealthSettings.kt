package app.riderhealth.engine

/**
 * Every number behind the band and health features, in one place.
 * These are starting values only: each one is listed in the "Rider Health: things to confirm" doc
 * with who must confirm it (doctor, dietitian, pilot data, or a product choice).
 */
data class HealthSettings(
    // Heat alert
    /** Heat index (°C) that counts as hot. Start of the NWS "Extreme caution" band. */
    val hotHeatIndexC: Double = 32.0,
    /** Heat index (°C) that counts as very hot. Start of the NWS "Danger" band. */
    val veryHotHeatIndexC: Double = 41.0,
    /** Extra °C added for riding in full sun. 0 until confirmed. */
    val sunExtraC: Double = 0.0,
    /** Heart rate counts as high for heat at (this − age), e.g. 180 − 30 = 150 bpm. */
    val heatHeartRateBase: Int = 180,
    /** Skin temperature rise (°C) above the rider's own level at the start of the shift. */
    val skinRiseC: Double = 1.0,
    /** Minutes at the start of wearing used to learn the rider's own skin temperature. */
    val skinBaselineMinutes: Int = 30,
    /** All heat conditions must hold this long (seconds) before the alert. */
    val heatHoldSeconds: Int = 5 * 60,
    /** If heat conditions are still there this long after the first alert, a stronger one. */
    val heatStrongAfterSeconds: Int = 15 * 60,
    /** Rest time shown on the heat alert, in minutes. */
    val heatRestMinutes: Int = 15,
    /** Least time between two heat alerts (seconds). */
    val heatQuietSeconds: Int = 15 * 60,

    // Over-exhaustion alert
    /** Share of maximum heart rate that counts as very hard. */
    val exhaustionShareOfMax: Double = 0.85,
    /** How long (seconds) heart rate must stay that high. */
    val exhaustionHoldSeconds: Int = 10 * 60,
    /** Break length shown, in minutes. */
    val breakMinutes: Int = 10,
    /** "Not now" waits this long (seconds) before asking again. */
    val notNowSeconds: Int = 20 * 60,

    // Effort ring, as a share of heart-rate reserve
    val greenBelowReserve: Double = 0.50,
    val redAboveReserve: Double = 0.70,
    /** How much the limits drop when it is hot / very hot. */
    val hotLowersBy: Double = 0.05,
    val veryHotLowersBy: Double = 0.10,
    /** Resting heart rate used before the band has learned it. */
    val defaultRestingHr: Int = 70,

    // Tiredness hint
    /** Morning recovery (HRV) this far below the rider's 7-day average suggests tiredness. */
    val tiredHrvDrop: Double = 0.20,
    /** Days of earlier data needed before the hint can show. */
    val tiredMinDays: Int = 5,
    /** Minutes at the start of a day used for the morning recovery reading. */
    val morningMinutes: Int = 30,

    // Breaks
    /** One break expected for every this many minutes of wearing. */
    val breakEveryMinutes: Int = 120,
    /** A break counts if it lasts at least this long. */
    val minBreakMinutes: Int = 10,

    // Band
    /** "Band not connected" notice after this long without data (seconds). */
    val disconnectNoticeSeconds: Int = 120,

    /**
     * Test builds only: makes every waiting time this many times shorter, so a pretend scenario
     * shows its alert in seconds instead of minutes. 1.0 for real use.
     */
    val timeScale: Double = 1.0,
) {
    /** A waiting time in milliseconds, shortened in demo mode. */
    fun ms(seconds: Int): Long = (seconds * 1000L / timeScale).toLong()

    companion object {
        val PLACEHOLDER = HealthSettings()
        /** For the pretend band: waiting times 10 × shorter. */
        val DEMO = HealthSettings(timeScale = 10.0)
    }
}
