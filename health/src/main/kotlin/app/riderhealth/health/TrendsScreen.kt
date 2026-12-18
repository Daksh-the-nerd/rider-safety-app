package app.riderhealth.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.SingleChoice
import app.riderhealth.data.HealthRepository
import app.riderhealth.engine.DayHealth
import app.riderhealth.engine.EffortLevel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Resting heart rate, recovery and effort for the last week or month. */
@Composable
fun TrendsScreen(repo: HealthRepository, modifier: Modifier = Modifier) {
    var month by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val days = if (month) 30 else 7
    val dates = (days - 1 downTo 0).map { today.minusDays(it.toLong()) }
    val flow = remember(month, today) { repo.daysBetween(dates.first().toString(), today.toString()) }
    val data by flow.collectAsState(initial = emptyMap())
    val list = dates.map { data[it.toString()] }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SingleChoice(listOf(false to stringResource(R.string.hl_week), true to stringResource(R.string.hl_month)), month) { month = it }
        val rest = list.map { it?.restingHr?.toDouble() }
        ChartCard(stringResource(R.string.hl_resting_hr), rest.lastOrNull { it != null }?.roundToInt()?.toString(), "bpm", dates) {
            LineChart(rest, HealthColors.Red)
        }
        val hrv = list.map { it?.morningHrv }
        ChartCard(stringResource(R.string.hl_recovery), hrv.lastOrNull { it != null }?.roundToInt()?.toString(), "ms", dates) {
            Bars(hrv.map { v -> v?.let { (it / (hrv.filterNotNull().maxOrNull() ?: 1.0)).toFloat() } }, list.map { HealthColors.Blue })
        }
        ChartCard(stringResource(R.string.hl_effort), null, "", dates) {
            Bars(list.map { it?.hardShare()?.toFloat()?.coerceAtLeast(0.15f) }, list.map { it?.effortColour() ?: Color.Transparent })
        }
    }
}

/** Share of worn time that was hard or too hard. */
private fun DayHealth.hardShare(): Double? = if (wornMinutes == 0) null else
    ((minutesByLevel[EffortLevel.HARD] ?: 0) + (minutesByLevel[EffortLevel.TOO_HARD] ?: 0)).toDouble() / wornMinutes

/** A day is red if more than 10% of it was too hard, yellow if more than 30% was hard or worse. */
private fun DayHealth.effortColour(): Color {
    if (wornMinutes == 0) return HealthColors.Grey
    val tooHard = (minutesByLevel[EffortLevel.TOO_HARD] ?: 0).toDouble() / wornMinutes
    return when {
        tooHard > 0.10 -> HealthColors.Red
        (hardShare() ?: 0.0) > 0.30 -> HealthColors.Yellow
        else -> HealthColors.Green
    }
}

@Composable
private fun ChartCard(title: String, value: String?, unit: String, dates: List<LocalDate>, chart: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
            .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.weight(1f))
            if (value != null) {
                Text(value, style = MaterialTheme.typography.titleLarge)
                Text(" $unit", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(60.dp)) { chart() }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            dates.forEachIndexed { i, d ->
                val show = dates.size <= 7 || i % 7 == 0 || i == dates.lastIndex
                Text(
                    if (!show) "" else if (dates.size <= 7) d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()) else d.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelSmall, color = c.outline, maxLines = 1, softWrap = false,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun LineChart(values: List<Double?>, color: Color) {
    val known = values.filterNotNull()
    if (known.isEmpty()) return
    val lo = known.min() - 2
    val hi = known.max() + 2
    Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
        val step = size.width / values.size
        val path = Path()
        var started = false
        values.forEachIndexed { i, v ->
            if (v == null) return@forEachIndexed
            val p = Offset(step * (i + 0.5f), (size.height * (1 - (v - lo) / (hi - lo))).toFloat())
            if (!started) { path.moveTo(p.x, p.y); started = true } else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Bars(values: List<Float?>, colors: List<Color>) {
    Row(Modifier.fillMaxWidth().fillMaxHeight(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(if (values.size > 7) 2.dp else 8.dp)) {
        values.forEachIndexed { i, v ->
            Box(Modifier.weight(1f).fillMaxHeight((v ?: 0f).coerceIn(0f, 1f)).clip(RoundedCornerShape(if (values.size > 7) 2.dp else 6.dp)).background(colors[i]))
        }
    }
}
