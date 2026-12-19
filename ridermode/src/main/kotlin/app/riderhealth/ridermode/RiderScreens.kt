package app.riderhealth.ridermode

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.BigOutlinedButton
import app.riderhealth.core.ui.Nunito
import app.riderhealth.data.SafetyEventEntity
import app.riderhealth.data.ShiftEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

val SosRed = Color(0xFFB3261E)
private val SosTint = Color(0xFFFBE3E1)
private val Blue = Color(0xFF1767A6)
private val Orange = Color(0xFFE8772E)
private val Dark = Color(0xFF13201B)
private val ChaiBrown = Color(0xFF8A5A2B)

/** The dark "Start shift" button at the top of Today. */
@Composable
fun StartShiftCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(24.dp)).background(Dark).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.TwoWheeler, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Text(stringResource(R.string.rm_start_shift), style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(30.dp))
    }
}

/** Rider mode while on shift: time, distance, speed, heat, the SOS button, the map and End shift. */
@Composable
fun OnShiftScreen(
    name: String, shift: OnShift, showTestTools: Boolean,
    onSos: () -> Unit, onMap: () -> Unit, onEnd: () -> Unit, onPretendCrash: () -> Unit,
    onWater: () -> Unit, onChai: () -> Unit, onMeal: () -> Unit, modifier: Modifier = Modifier,
) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1_000) } }
    var holding by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (holding) stringResource(R.string.rm_keep_holding) else stringResource(R.string.rm_on_shift, name),
                style = MaterialTheme.typography.displaySmall, maxLines = 1, modifier = Modifier.weight(1f),
            )
            if (!holding) Row(
                Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(c.primaryContainer).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Shield, null, tint = c.primary, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.rm_safe), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = c.primary)
            }
        }
        Spacer(Modifier.height(14.dp))
        val mins = ((now - shift.startMs) / 60_000).toInt()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat(Icons.Outlined.Schedule, c.primary, "%d:%02d".format(mins / 60, mins % 60), "h", stringResource(R.string.rm_on_shift_time), Modifier.weight(1f))
            Stat(Icons.Outlined.Route, Blue, if (shift.km < 10) "%.1f".format(shift.km) else shift.km.roundToInt().toString(), "km", stringResource(R.string.rm_ridden), Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.rm_add_food_water), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AddTile(stringResource(R.string.rm_add_water), Icons.Outlined.WaterDrop, Blue, Modifier.weight(1f), onWater)
            AddTile(stringResource(R.string.rm_add_chai), Icons.Outlined.Coffee, ChaiBrown, Modifier.weight(1f), onChai)
            AddTile(stringResource(R.string.rm_add_meal), Icons.Outlined.Restaurant, c.primary, Modifier.weight(1f), onMeal)
        }
        Spacer(Modifier.height(18.dp))
        SosButton(onHolding = { holding = it }, onSos = onSos, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onMap, modifier = Modifier.weight(1f).heightIn(min = 60.dp), shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(2.dp, c.outlineVariant), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
            ) {
                Icon(Icons.Outlined.Map, null, tint = c.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.rm_shade_water), style = MaterialTheme.typography.labelLarge, color = c.onSurface, maxLines = 1, softWrap = false)
            }
            Button(
                onClick = onEnd, modifier = Modifier.weight(1f).heightIn(min = 60.dp), shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Dark, contentColor = Color.White),
            ) { Text(stringResource(R.string.rm_end_shift), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
        }
        if (showTestTools) {
            Spacer(Modifier.height(10.dp))
            BigOutlinedButton(stringResource(R.string.rm_pretend_crash), onClick = onPretendCrash)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AddTile(label: String, icon: ImageVector, colour: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(88.dp).clip(RoundedCornerShape(24.dp)).background(colour).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 1)
    }
}

@Composable
private fun Stat(icon: ImageVector, tint: Color, value: String, unit: String, label: String, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.outlineVariant, RoundedCornerShape(22.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            if (value != "—") Text(" $unit", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
    }
}

/** Press and hold for 3 seconds: the ring fills, then the alert goes. Letting go cancels. */
@Composable
fun SosButton(onHolding: (Boolean) -> Unit, onSos: () -> Unit, modifier: Modifier = Modifier) {
    var progress by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    Box(
        modifier.size(200.dp).semantics { contentDescription = "SOS" }.pointerInput(Unit) {
            detectTapGestures(onPress = {
                onHolding(true)
                job = scope.launch {
                    val steps = 30
                    for (i in 1..steps) { delay(100); progress = i / steps.toFloat() }
                    onHolding(false); progress = 0f
                    onSos()
                }
                tryAwaitRelease()
                job?.cancel()
                if (progress < 1f) { progress = 0f; onHolding(false) }
            })
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(200.dp)) {
            drawCircle(SosTint)
            if (progress > 0f) {
                val w = 14.dp.toPx()
                drawArc(SosRed, -90f, 360f * progress, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        Column(
            Modifier.size(150.dp).clip(CircleShape).background(SosRed),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text(stringResource(R.string.rm_sos), color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp)
            Text(
                if (progress > 0f) "${3 - (progress * 3).toInt().coerceAtMost(2)}" else stringResource(R.string.rm_hold),
                color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = if (progress > 0f) 22.sp else 15.sp,
            )
        }
    }
}

/** "Ravi, are you OK?" with the countdown. */
@Composable
fun CountdownScreen(name: String, secondsLeft: Int, total: Int, onOk: () -> Unit, onHelp: () -> Unit) {
    Column(Modifier.fillMaxSize().background(SosRed).padding(horizontal = 28.dp, vertical = 24.dp)) {
        Spacer(Modifier.height(40.dp))
        Text(stringResource(R.string.rm_are_you_ok, name), color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 48.sp)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Ring(secondsLeft / total.toFloat(), Color.White, Color.White.copy(alpha = 0.25f), 220.dp) {
                Text("$secondsLeft", color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 96.sp)
            }
        }
        Button(
            onClick = onOk, modifier = Modifier.fillMaxWidth().height(76.dp), shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = SosRed),
        ) { Text(stringResource(R.string.rm_im_ok), fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp) }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onHelp, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = RoundedCornerShape(50),
            border = androidx.compose.foundation.BorderStroke(2.dp, Color.White),
        ) { Text(stringResource(R.string.rm_get_help), style = MaterialTheme.typography.labelLarge, color = Color.White) }
    }
}

@Composable
private fun Ring(fraction: Float, colour: Color, track: Color, size: Dp, content: @Composable () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = 14.dp.toPx()
            val tl = Offset(w / 2, w / 2)
            val s = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, tl, s, style = Stroke(w))
            drawArc(colour, -90f, 360f * fraction, false, tl, s, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** After help was alerted: who got it, then big call buttons. */
@Composable
fun AlertedScreen(ui: SafetyUi.Alerted, onSafe: () -> Unit) {
    val context = LocalContext.current
    fun dial(n: String) = runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$n")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    val c = MaterialTheme.colorScheme
    if (ui.waiting) {
        Column(Modifier.fillMaxSize().background(c.background).padding(horizontal = 24.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)) {
                Ring(0.33f, Orange, c.outlineVariant, 140.dp) { Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Orange, modifier = Modifier.size(48.dp)) }
                Text(stringResource(R.string.rm_no_signal), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
            }
            CallButton(stringResource(R.string.rm_call_998), stringResource(R.string.rm_ambulance), SosRed) { dial("998") }
        }
        return
    }
    val time = Instant.ofEpochMilli(ui.atMs).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp)) {
        Spacer(Modifier.height(28.dp))
        Box(Modifier.size(96.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.ChatBubbleOutline, null, tint = c.primary, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(24.dp))
        val title = when {
            !ui.testOnly && ui.sentTo != null -> stringResource(R.string.rm_alerted, ui.sentTo)
            ui.testOnly && ui.sentTo != null -> stringResource(R.string.rm_test_sent)
            else -> stringResource(R.string.rm_test_not_sent)
        }
        Text(title, style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(Icons.Outlined.Place, stringResource(R.string.rm_location_shared))
            Chip(Icons.Outlined.Schedule, time)
        }
        Spacer(Modifier.height(40.dp))
        CallButton(stringResource(R.string.rm_call_998), stringResource(R.string.rm_ambulance), SosRed) { dial("998") }
        Spacer(Modifier.height(10.dp))
        CallButton(stringResource(R.string.rm_call_999), stringResource(R.string.rm_police), Blue) { dial("999") }
        ui.contacts.firstOrNull()?.let { ct ->
            Spacer(Modifier.height(10.dp))
            CallButton(stringResource(R.string.rm_call_name, ct.name), stringResource(R.string.rm_emergency_contact), c.primary) { dial(ct.phone) }
        }
        Spacer(Modifier.height(12.dp))
        BigOutlinedButton(stringResource(R.string.rm_safe_now), onClick = onSafe)
    }
}

@Composable
private fun Chip(icon: ImageVector, text: String) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.height(38.dp).clip(RoundedCornerShape(19.dp)).background(c.primaryContainer).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = c.primary, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = c.primary)
    }
}

@Composable
private fun CallButton(label: String, sub: String, bg: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Phone, null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Column {
            Text(label, color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            Text(sub, color = Color.White.copy(alpha = 0.85f), fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

/** "Shift done, Ravi!" with time, km, breaks, water and effort. */
@Composable
fun ShiftDoneScreen(name: String, done: ShiftDone, breaks: Int, waterLitres: Double, effort: String, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(c.background).padding(horizontal = 28.dp, vertical = 24.dp)) {
        Spacer(Modifier.height(40.dp))
        Text(stringResource(R.string.rm_shift_done, name), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.primary).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Outlined.Shield, null, tint = Color.White, modifier = Modifier.size(40.dp))
            Column {
                Text(stringResource(R.string.rm_safe_shift), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                Text("${done.minutes / 60} h ${done.minutes % 60} m", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(Icons.Outlined.Route, Blue, if (done.km < 10) "%.1f".format(done.km) else done.km.roundToInt().toString(), "km", stringResource(R.string.rm_ridden), Modifier.weight(1f))
            Stat(Icons.Outlined.Schedule, c.primary, "$breaks", "", stringResource(R.string.rm_breaks), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(Icons.Outlined.WaterDrop, Blue, "%.1f".format(waterLitres), "L", stringResource(R.string.rm_water), Modifier.weight(1f))
            Stat(Icons.Outlined.FavoriteBorder, SosRed, effort, "", stringResource(R.string.rm_effort), Modifier.weight(1f))
        }
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.rm_done), onClick = onDone)
    }
}

/** Every shift, crash check and SOS, newest first. The test number for alerts is set here. */
@Composable
fun SafetyLogScreen(name: String, shifts: List<ShiftEntity>, events: List<SafetyEventEntity>, testNumber: String, onTestNumber: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.surface).clickable(onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.rm_safety_log, name), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))
        val rows = (shifts.map { it.startMs to it } + events.filter { it.outcome != "COUNTDOWN" }.map { it.atMs to it }).sortedByDescending { it.first }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
                .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp),
        ) {
            if (rows.isEmpty()) Text(stringResource(R.string.rm_nothing_yet), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 18.dp))
            rows.take(60).forEachIndexed { i, (_, r) ->
                if (i > 0) HorizontalDivider(color = c.outlineVariant)
                when (r) {
                    is ShiftEntity -> {
                        val mins = (((r.endMs ?: System.currentTimeMillis()) - r.startMs) / 60_000).toInt()
                        LogRow(Icons.Outlined.Shield, c.primary, stringResource(R.string.rm_shift), "${day(r.startMs)} · ${mins / 60} h ${"%02d".format(mins % 60)} m", stringResource(R.string.rm_out_safe))
                    }
                    is SafetyEventEntity -> {
                        val title = when {
                            r.kind == "SOS" -> stringResource(R.string.rm_sos_event)
                            r.kind.startsWith("PRETEND") -> stringResource(R.string.rm_pretend_crash)
                            "JOLT" in r.kind -> stringResource(R.string.rm_big_jolt)
                            "SUDDEN_STOP" in r.kind -> stringResource(R.string.rm_sudden_stop)
                            else -> stringResource(R.string.rm_crash_check)
                        }
                        val (out, col) = when (r.outcome) {
                            "IM_OK" -> stringResource(R.string.rm_out_ok) to Orange
                            "SENT" -> stringResource(R.string.rm_out_sent) to SosRed
                            "WAITING_SIGNAL" -> stringResource(R.string.rm_out_waiting) to SosRed
                            "TEST_NOT_SENT" -> stringResource(R.string.rm_out_test) to Orange
                            "RODE_ON" -> stringResource(R.string.rm_out_rode_on) to c.primary
                            else -> stringResource(R.string.rm_out_logged) to c.onSurfaceVariant
                        }
                        LogRow(Icons.Outlined.ReportProblem, col, title, "${day(r.atMs)} ${time(r.atMs)}", out)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.rm_test_number), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            testNumber, onTestNumber, singleLine = true, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LogRow(icon: ImageVector, colour: Color, title: String, sub: String, outcome: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(colour.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = colour, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(outcome, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = colour)
    }
}

private fun day(ms: Long): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (d) {
        LocalDate.now() -> "Today"
        LocalDate.now().minusDays(1) -> "Yesterday"
        else -> d.format(DateTimeFormatter.ofPattern("d MMM"))
    }
}

private fun time(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
