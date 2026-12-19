package app.riderhealth.ridermode

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.riderhealth.data.EmergencyContactEntity
import app.riderhealth.data.ProfileRepository
import app.riderhealth.data.SafetyEventEntity
import app.riderhealth.data.SafetyRepository
import app.riderhealth.data.ShiftEntity
import app.riderhealth.engine.BandSample
import app.riderhealth.engine.CrashDetector
import app.riderhealth.engine.CrashEvent
import app.riderhealth.engine.CrashSettings
import app.riderhealth.engine.GpsSample
import app.riderhealth.engine.MotionSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The shift that is going on now. */
data class OnShift(val startMs: Long, val km: Double, val speedKmh: Double?, val lat: Double?, val lon: Double?)

/** What the safety screens show. */
sealed class SafetyUi {
    /** "Are you OK?" with seconds left. */
    data class Countdown(val secondsLeft: Int) : SafetyUi()
    /**
     * After help was alerted. [sentTo] names who got the text; [testOnly] is true while alerts go only to the test number;
     * [waiting] is true while there is no signal and the text keeps retrying.
     */
    data class Alerted(val atMs: Long, val sentTo: String?, val testOnly: Boolean, val waiting: Boolean, val contacts: List<EmergencyContactEntity>) : SafetyUi()
}

/** What a finished shift adds up to, for "Shift done". */
data class ShiftDone(val minutes: Int, val km: Double, val startMs: Long, val endMs: Long)

/**
 * Rider mode (docs/crash-detection-spec.md). Runs crash detection from the phone's motion sensors and GPS during a shift,
 * the "Are you OK?" countdown, the text alert to emergency contacts, and SOS. One shared instance for the whole app.
 *
 * Prototype rule: alerts go only to a test number until crash detection has been tested (spec section 6).
 */
class ShiftManager(
    private val context: Context,
    private val profileRepo: ProfileRepository,
    private val safety: SafetyRepository,
    private val scope: CoroutineScope,
    /** Live band readings, for the heart-rate spike. */
    private val band: StateFlow<BandSample?>,
    val settings: CrashSettings = CrashSettings(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val prefs = context.getSharedPreferences("rider_mode", Context.MODE_PRIVATE)

    private val _shift = MutableStateFlow<OnShift?>(null)
    val shift: StateFlow<OnShift?> = _shift.asStateFlow()
    private val _ui = MutableStateFlow<SafetyUi?>(null)
    val ui: StateFlow<SafetyUi?> = _ui.asStateFlow()
    private val _done = MutableStateFlow<ShiftDone?>(null)
    val done: StateFlow<ShiftDone?> = _done.asStateFlow()

    /** While true, alerts go only to [testNumber] (prototype). */
    val testMode: Boolean get() = prefs.getBoolean(KEY_TEST_MODE, true)
    var testNumber: String
        get() = prefs.getString(KEY_TEST_NUMBER, "").orEmpty()
        set(v) { prefs.edit().putString(KEY_TEST_NUMBER, v.trim()).apply() }

    private var shiftId: Long? = null
    private val detector = CrashDetector(settings)
    private var countdownJob: Job? = null
    private var retryJob: Job? = null
    private var pendingEventId: Long? = null
    private var lastLocation: Location? = null
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null

    init {
        // Heart rate from the band: with a sudden stop, a spike means a crash.
        scope.launch {
            band.collect { x ->
                val bpm = x?.heartRate
                if (_shift.value != null && _ui.value == null && x != null && x.worn && bpm != null) {
                    detector.onHeartRate(clock(), bpm)?.let(::onCrashEvent)
                }
            }
        }
        // The app was closed or the phone restarted mid-shift: carry on (spec section 10).
        scope.launch {
            val open = withContext(Dispatchers.IO) { safety.dao.openShift() } ?: return@launch
            shiftId = open.id
            _shift.value = OnShift(open.startMs, open.km, null, null, null)
            listen(true)
        }
    }

    // ---------- Shift ----------

    fun startShift() {
        if (_shift.value != null) return
        val now = clock()
        _done.value = null
        _shift.value = OnShift(now, 0.0, null, null, null)
        scope.launch { shiftId = withContext(Dispatchers.IO) { safety.dao.insertShift(ShiftEntity(startMs = now)) } }
        listen(true)
    }

    fun endShift() {
        val s = _shift.value ?: return
        val now = clock()
        listen(false)
        _shift.value = null
        _done.value = ShiftDone(((now - s.startMs) / 60_000).toInt(), s.km, s.startMs, now)
        val id = shiftId
        scope.launch(Dispatchers.IO) { id?.let { safety.dao.updateShift(ShiftEntity(id = it, startMs = s.startMs, endMs = now, km = s.km)) } }
        shiftId = null
    }

    fun closeDone() { _done.value = null }

    // ---------- Sensors ----------

    private var sensorsOn = false
    private val gravity = DoubleArray(3)

    private val motionListener = object : SensorEventListener {
        private var gyro = 0.0
        override fun onSensorChanged(e: SensorEvent) {
            when (e.sensor.type) {
                Sensor.TYPE_GYROSCOPE -> gyro = sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble())
                Sensor.TYPE_GRAVITY -> for (i in 0..2) gravity[i] = e.values[i].toDouble()
                Sensor.TYPE_ACCELEROMETER -> {
                    val a = sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble()) / SensorManager.GRAVITY_EARTH
                    val g = if (gravity.all { it == 0.0 }) e.values.map { it.toDouble() } else gravity.toList()
                    onMotion(MotionSample(clock(), a, gyro, g[0], g[1], g[2]))
                }
            }
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
    }

    private val locationListener = LocationListener { loc -> onLocation(loc) }

    @SuppressLint("MissingPermission")
    private fun listen(on: Boolean) {
        val sm = context.getSystemService(SensorManager::class.java)
        val lm = context.getSystemService(LocationManager::class.java)
        if (on && !sensorsOn) {
            sensorsOn = true
            listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_GRAVITY).forEach { t ->
                sm?.getDefaultSensor(t)?.let { sm.registerListener(motionListener, it, SensorManager.SENSOR_DELAY_GAME) }
            }
            if (hasLocation()) runCatching {
                lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, locationListener, Looper.getMainLooper())
                // Show where the rider is straight away, before the first GPS fix (used for the map only).
                val last = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                    .mapNotNull { runCatching { lm?.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
                if (last != null) _shift.value?.let { if (it.lat == null) _shift.value = it.copy(lat = last.latitude, lon = last.longitude) }
            }
            ShiftService.start(context, hasLocation())
        } else if (!on && sensorsOn) {
            sensorsOn = false
            sm?.unregisterListener(motionListener)
            runCatching { lm?.removeUpdates(locationListener) }
            ShiftService.stop(context)
        }
    }

    private fun hasLocation() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun onLocation(loc: Location) {
        val s = _shift.value ?: return
        val prev = lastLocation
        val add = if (prev != null && loc.accuracy <= settings.goodGpsM) prev.distanceTo(loc) / 1000.0 else 0.0
        lastLocation = loc
        val speed = if (loc.hasSpeed()) loc.speed * 3.6 else null
        _shift.value = s.copy(km = s.km + add, speedKmh = speed, lat = loc.latitude, lon = loc.longitude)
        speed?.let { detector.onGps(GpsSample(clock(), it, loc.accuracy.toDouble()))?.let(::onCrashEvent) }
    }

    private fun onMotion(m: MotionSample) {
        if (_ui.value != null) return
        detector.onMotion(m)?.let(::onCrashEvent)
    }

    private fun onCrashEvent(e: CrashEvent) {
        when (e) {
            is CrashEvent.CheckStarted -> Unit
            is CrashEvent.RodeOn -> log(e.triggers.joinToString(",") { it.name }, 0, "RODE_ON")
            is CrashEvent.Decided -> {
                val kind = e.triggers.joinToString(",") { it.name }
                if (e.countdown) startCountdown(kind, e.score) else log(kind, e.score, "LOGGED")
            }
        }
    }

    // ---------- Countdown, alert, SOS ----------

    /** Test builds only: act out a crash so the countdown can be tried on the emulator. */
    fun pretendCrash() = startCountdown("PRETEND_CRASH", settings.threshold)

    private fun startCountdown(kind: String, score: Int) {
        if (_ui.value != null) return
        scope.launch {
            pendingEventId = withContext(Dispatchers.IO) {
                safety.dao.insertEvent(SafetyEventEntity(atMs = clock(), kind = kind, score = score, outcome = "COUNTDOWN", lat = lastLocation?.latitude, lon = lastLocation?.longitude, speedKmh = _shift.value?.speedKmh))
            }
        }
        alarm(true)
        countdownJob = scope.launch {
            for (left in settings.countdownSeconds downTo 1) {
                _ui.value = SafetyUi.Countdown(left)
                delay(1_000)
            }
            sendAlert(kind)
        }
    }

    /** "I'm OK": nothing is sent. */
    fun imOk() {
        countdownJob?.cancel()
        alarm(false)
        _ui.value = null
        finishEvent("IM_OK")
    }

    /** "Get help now", or the countdown ran out. */
    fun getHelpNow() {
        countdownJob?.cancel()
        sendAlert("HELP_NOW")
    }

    /** SOS after holding the button for 3 seconds: no countdown. */
    fun sos() {
        if (_ui.value is SafetyUi.Alerted) return
        scope.launch {
            pendingEventId = withContext(Dispatchers.IO) {
                safety.dao.insertEvent(SafetyEventEntity(atMs = clock(), kind = "SOS", score = 0, outcome = "SOS", lat = lastLocation?.latitude, lon = lastLocation?.longitude, speedKmh = _shift.value?.speedKmh))
            }
            sendAlert("SOS")
        }
    }

    /** "I'm safe now" on the alerted screen. */
    fun safeNow() {
        retryJob?.cancel()
        alarm(false)
        _ui.value = null
    }

    private fun sendAlert(why: String) {
        alarm(false)
        scope.launch {
            val profile = profileRepo.profile.first()
            val contacts = profileRepo.contacts.first()
            val recipients = if (testMode) listOfNotNull(testNumber.takeIf { it.isNotBlank() }) else contacts.map { it.phone }
            val now = clock()
            val sentTo = if (testMode) testNumber.takeIf { it.isNotBlank() } else contacts.firstOrNull()?.name
            val text = message(profile?.name?.ifBlank { null } ?: "Rider", now)
            var sent = trySend(recipients, text)
            _ui.value = SafetyUi.Alerted(now, sentTo, testMode, waiting = recipients.isNotEmpty() && !sent, contacts = contacts)
            finishEvent(if (testMode && recipients.isEmpty()) "TEST_NOT_SENT" else if (sent) "SENT" else "WAITING_SIGNAL")
            // No signal: try again every 15 seconds until it goes (spec section 6).
            retryJob = scope.launch {
                while (!sent && recipients.isNotEmpty()) {
                    delay(15_000)
                    sent = trySend(recipients, text)
                    if (sent) {
                        (_ui.value as? SafetyUi.Alerted)?.let { _ui.value = it.copy(waiting = false) }
                        finishEvent("SENT")
                    }
                }
                // Then the location again every 2 minutes for 20 minutes.
                repeat(10) {
                    delay(120_000)
                    lastLocation?.let { trySend(recipients, "Rider Safety update: location ${mapLink(it.latitude, it.longitude)}") }
                }
            }
        }
    }

    private fun message(name: String, atMs: Long): String {
        val time = Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
        val loc = lastLocation?.let { mapLink(it.latitude, it.longitude) } ?: "unknown"
        val speed = _shift.value?.speedKmh?.roundToInt()?.let { "$it km/h" } ?: "unknown"
        val battery = context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return "Rider Safety alert: $name may have crashed at $time. Location: $loc. Speed before: $speed. Phone battery: ${battery ?: "?"}%. " +
            "Call them now. If no answer, call 998 (ambulance)."
    }

    private fun mapLink(lat: Double, lon: Double) = "https://maps.google.com/?q=%.5f,%.5f".format(Locale.US, lat, lon)

    /** Sends the text to everyone. False if it could not be sent (no permission, no signal). */
    private fun trySend(to: List<String>, text: String): Boolean {
        if (to.isEmpty()) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return false
        return runCatching {
            @Suppress("DEPRECATION")
            val sms = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
            to.forEach { n -> sms.sendMultipartTextMessage(n, null, sms.divideMessage(text), null, null) }
            true
        }.getOrDefault(false)
    }

    private fun log(kind: String, score: Int, outcome: String) = scope.launch(Dispatchers.IO) {
        safety.dao.insertEvent(SafetyEventEntity(atMs = clock(), kind = kind, score = score, outcome = outcome, lat = lastLocation?.latitude, lon = lastLocation?.longitude, speedKmh = _shift.value?.speedKmh))
    }

    private fun finishEvent(outcome: String) = scope.launch(Dispatchers.IO) {
        val id = pendingEventId ?: return@launch
        safety.dao.event(id)?.let { safety.dao.updateEvent(it.copy(outcome = outcome)) }
    }

    // ---------- Alarm: sound, vibration, voice, wake the screen ----------

    private fun alarm(on: Boolean) {
        val vib = context.getSystemService(Vibrator::class.java)
        if (!on) {
            runCatching { player?.stop(); player?.release() }
            player = null
            vib?.cancel()
            NotificationManagerCompat.from(context).cancel(NOTIFY_CRASH)
            return
        }
        runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                setDataSource(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                isLooping = true
                prepare(); start()
            }
        }
        runCatching { vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 400), 0)) }
        runCatching {
            tts = TextToSpeech(context) { ok -> if (ok == TextToSpeech.SUCCESS) tts?.speak("Are you OK? Tap I'm OK to cancel.", TextToSpeech.QUEUE_FLUSH, null, "crash") }
        }
        fullScreenNotice()
    }

    private fun fullScreenNotice() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_CRASH, "Crash check", NotificationManager.IMPORTANCE_HIGH))
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = launch?.let { PendingIntent.getActivity(context, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
        val n = NotificationCompat.Builder(context, CHANNEL_CRASH)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Are you OK?")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .apply { pi?.let { setContentIntent(it); setFullScreenIntent(it, true) } }
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFY_CRASH, n) }
    }

    companion object {
        private const val KEY_TEST_MODE = "test_mode"
        private const val KEY_TEST_NUMBER = "test_number"
        private const val CHANNEL_CRASH = "crash_check"
        private const val NOTIFY_CRASH = 4301
    }
}
