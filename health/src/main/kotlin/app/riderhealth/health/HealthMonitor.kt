package app.riderhealth.health

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.riderhealth.data.BandMinuteEntity
import app.riderhealth.data.DateKeys
import app.riderhealth.data.HealthRepository
import app.riderhealth.data.ProfileRepository
import app.riderhealth.engine.AlertEngine
import app.riderhealth.engine.AlertKind
import app.riderhealth.engine.BandSample
import app.riderhealth.engine.DayHealthCalc
import app.riderhealth.engine.Effort
import app.riderhealth.engine.EffortNow
import app.riderhealth.engine.HealthSettings
import app.riderhealth.engine.HeatIndex
import app.riderhealth.engine.HeartRate
import app.riderhealth.engine.BodyEstimates
import app.riderhealth.engine.EffortLevel
import app.riderhealth.engine.Sex
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.math.roundToInt

enum class BandSource { NONE, PRETEND }

/** What the band has added up today. */
data class BandToday(val wornMinutes: Int, val kcalBurned: Int, val highestHr: Int?, val sweatLitres: Double)

/** A break the rider is on now. */
data class OnBreak(val startMs: Long, val lengthMinutes: Int)

/**
 * Runs the band while the app is open: reads it, works out effort, stores one row a minute,
 * and raises heat and break alerts. One shared instance for the whole app.
 *
 * The real Polar Loop is added when the bands arrive; until then only the pretend band can be used.
 */
class HealthMonitor(
    private val context: Context,
    private val profileRepo: ProfileRepository,
    private val healthRepo: HealthRepository,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val prefs = context.getSharedPreferences("band", Context.MODE_PRIVATE)

    private val _source = MutableStateFlow(BandSource.NONE)
    val source: StateFlow<BandSource> = _source.asStateFlow()
    val scenario = MutableStateFlow(Scenario.NORMAL)

    private val _latest = MutableStateFlow<BandSample?>(null)
    val latest: StateFlow<BandSample?> = _latest.asStateFlow()
    private val _effort = MutableStateFlow(EffortNow(app.riderhealth.engine.EffortLevel.NO_BAND, 0.0, null, null))
    val effort: StateFlow<EffortNow> = _effort.asStateFlow()
    private val _alert = MutableStateFlow<AlertKind?>(null)
    val alert: StateFlow<AlertKind?> = _alert.asStateFlow()
    private val _onBreak = MutableStateFlow<OnBreak?>(null)
    val onBreak: StateFlow<OnBreak?> = _onBreak.asStateFlow()
    private val _battery = MutableStateFlow<Int?>(null)
    val battery: StateFlow<Int?> = _battery.asStateFlow()
    /** Steps counted today (from wrist movement). */
    private val _steps = MutableStateFlow(0)
    val steps: StateFlow<Int> = _steps.asStateFlow()
    /** Bluetooth signal strength in dBm (closer to 0 is stronger). */
    private val _signal = MutableStateFlow<Int?>(null)
    val signal: StateFlow<Int?> = _signal.asStateFlow()

    /** Time worn and calories burned today, from the stored minutes. */
    val today: StateFlow<BandToday> = combine(healthRepo.minutesOn(DateKeys.today()), profileRepo.profile) { ms, p ->
        val worn = ms.filter { it.worn && it.heartRate != null }
        val kcal = if (p == null) 0.0 else worn.sumOf {
            HeartRate.kcalPerMinute(it.heartRate!!, p.ageYears, p.weightKg, runCatching { Sex.valueOf(p.sex) }.getOrDefault(Sex.MALE))
        }
        val hi = heatIndexNow
        val sweat = worn.sumOf { BodyEstimates.sweatLitresPerHour(runCatching { EffortLevel.valueOf(it.level) }.getOrDefault(EffortLevel.EASY), hi) / 60 }
        BandToday(worn.size, kcal.roundToInt(), worn.maxOfOrNull { it.heartRate!! }, sweat)
    }.stateIn(scope, SharingStarted.Eagerly, BandToday(0, 0, null, 0.0))

    /** Resting heart rate and normal morning recovery, from the last 7 days. */
    private val _normal = MutableStateFlow<Pair<Int?, Double?>>(null to null)
    val normal: StateFlow<Pair<Int?, Double?>> = _normal.asStateFlow()

    /** The rider's own skin temperature at the start of wearing, once learned. */
    val skinBaseline: Double? get() = engine?.skinBaselineC

    /** Times "I have stopped" was tapped on a heat alert (for the Cool head badge). */
    val heatStops = MutableStateFlow(prefs.getInt(KEY_HEAT_STOPS, 0))

    /** A short message for the Band screen, for example when no band was found. */
    val notice = MutableStateFlow<String?>(null)

    /** The rider's age, for maximum heart rate. */
    var ageYears: Int = 30
        private set

    private var job: Job? = null
    private var engine: AlertEngine? = null
    private val minuteBuffer = mutableListOf<BandSample>()

    /** Waiting times are 10 × shorter with the pretend band, so alerts show in seconds. */
    val settings: HealthSettings get() = if (_source.value == BandSource.PRETEND) DEMO_SETTINGS else HealthSettings.PLACEHOLDER

    init {
        if (prefs.getBoolean(KEY_PRETEND, false)) start(BandSource.PRETEND)
    }

    /** The real band is not connected yet: this only reports that. */
    fun connectRealBand() { notice.value = "Band not found" }

    fun usePretendBand(on: Boolean) {
        prefs.edit().putBoolean(KEY_PRETEND, on).apply()
        if (on) {
            start(BandSource.PRETEND)
        } else {
            stop()
            scope.launch(Dispatchers.IO) { healthRepo.clearPretend() }
        }
    }

    private fun start(src: BandSource) {
        stop()
        notice.value = null
        _source.value = src
        _battery.value = 76
        _steps.value = if (src == BandSource.PRETEND) 2140 else 0
        job = scope.launch {
            val profile = profileRepo.profile.first { it != null }!!
            val age = profile.ageYears
            ageYears = age
            withContext(Dispatchers.IO) { fillPretendHistory(age) }
            engine = AlertEngine(age, settings)
            PretendBand(scenario, clock).samples().collect { sample -> onSample(sample, age) }
        }
    }

    private fun stop() {
        job?.cancel(); job = null
        engine = null
        minuteBuffer.clear()
        _source.value = BandSource.NONE
        _latest.value = null
        _battery.value = null
        _signal.value = null
        _steps.value = 0
        _alert.value = null
        _effort.value = EffortNow(app.riderhealth.engine.EffortLevel.NO_BAND, 0.0, null, null)
    }

    private suspend fun fillPretendHistory(age: Int) {
        if (healthRepo.dao.pretendHistoryCount(DateKeys.today()) > 0) return
        val (minutes, breaks) = PretendBand.history(age, clock(), settings)
        healthRepo.dao.insertMinutes(minutes)
        healthRepo.dao.insertBreaks(breaks)
    }

    private val heatIndexNow: Double?
        get() = if (_source.value == BandSource.PRETEND) scenario.value.heatIndexC else weatherHeatIndex

    @Volatile private var weatherHeatIndex: Double? = null

    /** "Feels like" temperature right now: the pretend weather with the pretend band, else Open-Meteo. */
    val feelsLikeC: Double? get() = heatIndexNow

    private var stepCarry = 0.0
    private suspend fun onSample(x: BandSample, age: Int) {
        _latest.value = x
        // Pretend band: steps from a cadence that fits the scenario, and a signal that wobbles a little.
        if (_source.value == BandSource.PRETEND) {
            val perMinute = when (scenario.value) { Scenario.NORMAL -> 40.0; Scenario.HOT -> 30.0; Scenario.EXHAUSTED -> 60.0; Scenario.BAND_OFF -> 0.0 }
            stepCarry += perMinute / 60
            if (stepCarry >= 1) { _steps.value += stepCarry.toInt(); stepCarry -= stepCarry.toInt() }
            _signal.value = -58 - ((x.timeMs / 1000) % 7).toInt()
        }
        val hi = heatIndexNow
        val resting = restingHr()
        _effort.value = Effort.now(x, age, resting, hi, settings)
        if (_onBreak.value == null && _alert.value == null) {
            engine?.onSample(x, hi)?.let { raise(it) }
        } else {
            engine?.onSample(x, hi)
        }
        minuteBuffer += x
        if (x.timeMs - minuteBuffer.first().timeMs >= 60_000) storeMinute(age, resting, hi)
    }

    private var restingCache: Pair<String, Int>? = null
    private suspend fun restingHr(): Int {
        val today = DateKeys.today()
        restingCache?.takeIf { it.first == today }?.let { return it.second }
        val from = LocalDate.now().minusDays(7).toString()
        val days = healthRepo.daysBetween(from, LocalDate.now().minusDays(1).toString()).first().values.toList()
        _normal.value = days.mapNotNull { it.restingHr }.minOrNull() to days.mapNotNull { it.morningHrv }.takeIf { it.isNotEmpty() }?.average()
        return DayHealthCalc.restingHr(days, settings).also { restingCache = today to it }
    }

    private suspend fun storeMinute(age: Int, resting: Int, hi: Double?) {
        val worn = minuteBuffer.filter { it.worn && it.heartRate != null }
        val first = minuteBuffer.first()
        val hr = worn.mapNotNull { it.heartRate }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val row = BandMinuteEntity(
            timeMs = first.timeMs,
            dateKey = DateKeys.of(first.timeMs),
            heartRate = hr,
            hrvMs = worn.mapNotNull { it.hrvMs }.takeIf { it.isNotEmpty() }?.average(),
            skinTempC = worn.mapNotNull { it.skinTempC }.takeIf { it.isNotEmpty() }?.average(),
            worn = worn.size * 2 > minuteBuffer.size,
            level = Effort.now(worn.lastOrNull(), age, resting, hi, settings).level.name,
            pretend = _source.value == BandSource.PRETEND,
        )
        minuteBuffer.clear()
        withContext(Dispatchers.IO) { healthRepo.dao.insertMinute(row) }
    }

    /** For tests: show an alert straight away. */
    fun raiseForTest(kind: AlertKind) = raise(kind)

    private fun raise(kind: AlertKind) {
        _alert.value = kind
        notify(kind)
    }

    /** "I have stopped" on the heat alert: starts a rest break. */
    fun stoppedForHeat() {
        heatStops.value += 1
        prefs.edit().putInt(KEY_HEAT_STOPS, heatStops.value).apply()
        startBreak(settings.heatRestMinutes)
    }

    /** "Start break" on the over-exhaustion alert. */
    fun startBreak(minutes: Int = settings.breakMinutes) {
        val now = clock()
        _alert.value = null
        _onBreak.value = OnBreak(now, minutes)
        engine?.breakStarted(now, minutes)
        scope.launch(Dispatchers.IO) { healthRepo.startBreak(now, _source.value == BandSource.PRETEND) }
    }

    fun endBreak() {
        _onBreak.value = null
        val now = clock()
        scope.launch(Dispatchers.IO) { healthRepo.endBreak(now) }
    }

    /** "Not now" on the over-exhaustion alert. */
    fun notNow() {
        _alert.value = null
        engine?.notNow(clock())
    }

    /** Heat index from Open-Meteo for Dubai, for the real band. Not used by the pretend band. */
    suspend fun refreshWeather(lat: Double = 25.2, lon: Double = 55.27) = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m")
            val text = (url.openConnection() as HttpURLConnection).run {
                connectTimeout = 10_000; readTimeout = 10_000
                inputStream.bufferedReader().use { it.readText() }
            }
            val t = Regex("\"temperature_2m\":\\s*([-0-9.]+)").findAll(text).last().groupValues[1].toDouble()
            val rh = Regex("\"relative_humidity_2m\":\\s*([-0-9.]+)").findAll(text).last().groupValues[1].toDouble()
            weatherHeatIndex = HeatIndex.celsius(t, rh)
        }
    }

    private fun notify(kind: AlertKind) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 33
        ) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Health alerts", NotificationManager.IMPORTANCE_HIGH))
        val (title, text) = when (kind) {
            AlertKind.HEAT, AlertKind.HEAT_STRONG -> "Too hot. Stop now." to "Find shade. Drink water."
            AlertKind.EXHAUSTION -> "Take a break" to "${settings.breakMinutes} minutes"
        }
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pi = launch?.let { android.app.PendingIntent.getActivity(context, 0, it, android.app.PendingIntent.FLAG_IMMUTABLE) }
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title).setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .apply { pi?.let { setContentIntent(it) } }
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFY_ID, n) }
    }

    companion object {
        private const val KEY_PRETEND = "pretend"
        private const val KEY_HEAT_STOPS = "heat_stops"
        private const val CHANNEL = "health_alerts"
        private const val NOTIFY_ID = 4201
        /** Pretend band: everything 10 × faster, and the starting skin temperature learned in 30 seconds. */
        val DEMO_SETTINGS = HealthSettings.DEMO.copy(skinBaselineMinutes = 5)
    }
}
