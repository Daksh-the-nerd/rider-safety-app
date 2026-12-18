package app.riderhealth.health

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.BigOutlinedButton
import app.riderhealth.core.ui.MultiChoice
import app.riderhealth.core.ui.SingleChoice
import app.riderhealth.engine.AlertKind
import kotlinx.coroutines.delay

/** The Band tab: connect, or see the band and the pretend band switch. */
@Composable
fun BandScreen(monitor: HealthMonitor, modifier: Modifier = Modifier) {
    val source by monitor.source.collectAsState()
    val latest by monitor.latest.collectAsState()
    val battery by monitor.battery.collectAsState()
    val scenario by monitor.scenario.collectAsState()
    val notice by monitor.notice.collectAsState()
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(stringResource(R.string.hl_band_title), style = MaterialTheme.typography.displaySmall)
        if (source == BandSource.NONE) {
            Box(Modifier.fillMaxWidth().heightIn(min = 360.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(180.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Watch, null, tint = c.primary, modifier = Modifier.size(96.dp))
                }
            }
            notice?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, color = c.error, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp))
            }
            BigButton(stringResource(R.string.hl_connect_band), onClick = monitor::connectRealBand)
            Spacer(Modifier.height(10.dp))
            BigOutlinedButton(stringResource(R.string.hl_use_pretend), onClick = { monitor.usePretendBand(true) })
        } else {
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Watch, null, tint = c.primary, modifier = Modifier.size(30.dp))
                    }
                    Column {
                        Text(stringResource(R.string.hl_pretend_band_name), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.hl_connected), style = MaterialTheme.typography.titleSmall, color = HealthColors.Green)
                    }
                }
                val worn = latest?.worn == true
                StatusRow(Icons.Rounded.Check, stringResource(R.string.hl_on_wrist), stringResource(if (worn) R.string.hl_yes else R.string.hl_no), if (worn) HealthColors.Green else c.error)
                StatusRow(Icons.Outlined.BatteryStd, stringResource(R.string.hl_battery), battery?.let { "$it%" } ?: "—")
                StatusRow(Icons.Outlined.FavoriteBorder, stringResource(R.string.hl_heart_rate), latest?.heartRate?.let { "$it bpm" } ?: "—")
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.hl_pretend_band), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Switch(checked = true, onCheckedChange = { monitor.usePretendBand(it) })
            }
            Spacer(Modifier.height(14.dp))
            SingleChoice(
                options = listOf(
                    Scenario.NORMAL to stringResource(R.string.hl_sc_normal),
                    Scenario.HOT to stringResource(R.string.hl_sc_hot),
                    Scenario.EXHAUSTED to stringResource(R.string.hl_sc_exhausted),
                    Scenario.BAND_OFF to stringResource(R.string.hl_sc_off),
                ),
                selected = scenario,
                onSelect = { monitor.scenario.value = it },
            )
            Spacer(Modifier.height(32.dp))
            BigOutlinedButton(stringResource(R.string.hl_disconnect), onClick = { monitor.usePretendBand(false) })
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StatusRow(icon: ImageVector, label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.ExtraBold), color = valueColor)
    }
}

/** Full-screen heat or over-exhaustion alert. */
@Composable
fun AlertScreen(kind: AlertKind, breakMinutes: Int, restMinutes: Int, onStopped: () -> Unit, onStartBreak: () -> Unit, onNotNow: () -> Unit) {
    val heat = kind != AlertKind.EXHAUSTION
    val bg = if (heat) HealthColors.HeatRed else HealthColors.Amber
    val fg = if (heat) Color.White else MaterialTheme.colorScheme.onSurface
    Column(Modifier.fillMaxSize().background(bg).padding(horizontal = 28.dp, vertical = 24.dp).semantics { contentDescription = "Alert" }) {
        Spacer(Modifier.height(40.dp))
        Box(Modifier.size(96.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Icon(if (heat) Icons.Outlined.Thermostat else Icons.Outlined.FavoriteBorder, null, tint = if (heat) bg else Color(0xFF8A5A00), modifier = Modifier.size(52.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(if (heat) R.string.hl_heat_title else R.string.hl_break_title),
            color = fg, fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold, fontFamily = app.riderhealth.core.ui.Nunito,
        )
        if (heat) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
                BigLine(Icons.Outlined.BeachAccess, stringResource(R.string.hl_find_shade), fg)
                BigLine(Icons.Outlined.WaterDrop, stringResource(R.string.hl_drink_water), fg)
                BigLine(Icons.Outlined.Schedule, stringResource(R.string.hl_rest_minutes, restMinutes), fg)
            }
            AlertButton(stringResource(R.string.hl_i_have_stopped), Color.White, bg, onStopped)
        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$breakMinutes", fontSize = 96.sp, lineHeight = 96.sp, fontWeight = FontWeight.ExtraBold, fontFamily = app.riderhealth.core.ui.Nunito, color = fg)
                    Text(" min", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, fontFamily = app.riderhealth.core.ui.Nunito, color = fg, modifier = Modifier.padding(bottom = 12.dp))
                }
            }
            AlertButton(stringResource(R.string.hl_start_break), MaterialTheme.colorScheme.onSurface, Color.White, onStartBreak)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onNotNow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(2.dp, fg),
            ) { Text(stringResource(R.string.hl_not_now), style = MaterialTheme.typography.labelLarge, color = fg) }
        }
    }
}

@Composable
private fun AlertButton(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun BigLine(icon: ImageVector, text: String, fg: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(30.dp))
        }
        Text(text, color = fg, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, fontFamily = app.riderhealth.core.ui.Nunito)
    }
}

/** Break timer, counting down. */
@Composable
fun BreakScreen(onBreak: OnBreak, timeScale: Double, onEnd: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(onBreak) { while (true) { now = System.currentTimeMillis(); delay(250) } }
    val totalMs = onBreak.lengthMinutes * 60_000L
    val leftMs = (totalMs - ((now - onBreak.startMs) * timeScale).toLong()).coerceAtLeast(0)
    val secs = (leftMs / 1000).toInt()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 28.dp, vertical = 24.dp)) {
        Spacer(Modifier.height(40.dp))
        Text(stringResource(R.string.hl_on_break), style = MaterialTheme.typography.displaySmall)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Ring(leftMs.toFloat() / totalMs, MaterialTheme.colorScheme.primary, 270.dp) {
                Text("%02d:%02d".format(secs / 60, secs % 60), fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, fontFamily = app.riderhealth.core.ui.Nunito)
            }
        }
        BigButton(stringResource(R.string.hl_end_break), onClick = onEnd)
    }
}

val PainAreas = listOf("BACK", "NECK", "SHOULDERS", "WRISTS", "KNEES")

@Composable
private fun areaLabel(area: String) = stringResource(
    when (area) {
        "BACK" -> R.string.hl_area_back
        "NECK" -> R.string.hl_area_neck
        "SHOULDERS" -> R.string.hl_area_shoulders
        "WRISTS" -> R.string.hl_area_wrists
        else -> R.string.hl_area_knees
    },
)

/** "Any pain this week?" */
@Composable
fun PainCheckScreen(onClose: () -> Unit, onContinue: (Set<String>) -> Unit) {
    var picked by rememberSaveable { mutableStateOf(setOf<String>()) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 28.dp, vertical = 24.dp)) {
        RoundIcon(Icons.Rounded.Close, "Close", onClose)
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.hl_pain_title), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(24.dp))
        val none = "NONE"
        MultiChoice(
            options = listOf(none to stringResource(R.string.hl_no_pain)) + PainAreas.map { it to areaLabel(it) },
            selected = picked.ifEmpty { setOf(none) },
            onToggle = { a -> picked = when { a == none -> emptySet(); a in picked -> picked - a; else -> picked + a } },
        )
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.hl_continue_), onClick = { onContinue(picked) })
    }
}

private val Stretches = mapOf(
    "BACK" to listOf(R.string.hl_st_back, R.string.hl_st_cat_cow),
    "NECK" to listOf(R.string.hl_st_neck_turn, R.string.hl_st_chin_tuck),
    "SHOULDERS" to listOf(R.string.hl_st_shoulder_rolls, R.string.hl_st_arm_across),
    "WRISTS" to listOf(R.string.hl_st_wrist_circles, R.string.hl_st_prayer),
    "KNEES" to listOf(R.string.hl_st_knee_bend, R.string.hl_st_hamstring),
)

/** Stretches for the areas picked. Tap one to start its 30-second timer. */
@Composable
fun StretchesScreen(areas: Set<String>, onBack: () -> Unit, onDone: () -> Unit) {
    val list = areas.sortedBy { PainAreas.indexOf(it) }.flatMap { Stretches[it].orEmpty() }
    var running by remember { mutableStateOf<Int?>(null) }
    var left by remember { mutableStateOf(30) }
    LaunchedEffect(running) { if (running != null) { left = 30; while (left > 0) { delay(1000); left-- }; running = null } }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 28.dp, vertical = 24.dp)) {
        RoundIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Back", onBack)
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.hl_stretches), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(24.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            list.forEach { name ->
                val c = MaterialTheme.colorScheme
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
                        .border(2.dp, if (running == name) c.primary else c.outlineVariant, RoundedCornerShape(24.dp))
                        .clickable { running = name }.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AccessibilityNew, null, tint = c.primary, modifier = Modifier.size(34.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(name), style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp))
                        Text(
                            if (running == name) "0:%02d".format(left) else stringResource(R.string.hl_thirty_seconds),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = c.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.PlayArrow, null, tint = c.primary, modifier = Modifier.size(30.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        BigButton(stringResource(R.string.hl_done), onClick = onDone)
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp)) }
}
