package app.riderhealth.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riderhealth.engine.EffortLevel
import app.riderhealth.engine.EffortNow
import kotlin.math.roundToInt

/** Colours for effort, shared by the ring, the alerts and the trends. */
object HealthColors {
    val Green = Color(0xFF2E9D5B)
    val Yellow = Color(0xFFE0A21B)
    val Red = Color(0xFFD9534F)
    val Grey = Color(0xFFC3CDC8)
    val Track = Color(0xFFD6DEDA)
    val HeatRed = Color(0xFFB3261E)
    val Amber = Color(0xFFF2B33D)
    val Blue = Color(0xFF1767A6)
    val BlueTint = Color(0xFFEAF0FA)
    val BlueBorder = Color(0xFFCFDAEC)
    val Orange = Color(0xFFE8772E)
}

fun EffortLevel.color(): Color = when (this) {
    EffortLevel.EASY -> HealthColors.Green
    EffortLevel.HARD -> HealthColors.Yellow
    EffortLevel.TOO_HARD -> HealthColors.Red
    EffortLevel.NO_BAND -> HealthColors.Grey
}

@Composable
fun EffortLevel.label(): String = stringResource(
    when (this) {
        EffortLevel.EASY -> R.string.hl_effort_easy
        EffortLevel.HARD -> R.string.hl_effort_hard
        EffortLevel.TOO_HARD -> R.string.hl_effort_too_hard
        EffortLevel.NO_BAND -> R.string.hl_effort_no_band
    },
)

/** A round progress ring with something in the middle. */
@Composable
fun Ring(fraction: Float, color: Color, size: Dp, stroke: Dp = 16.dp, track: Color = HealthColors.Track, content: @Composable () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val d = this.size.minDimension - w
            val tl = Offset(w / 2, w / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(w))
            if (fraction > 0f) drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, tl, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** The effort card at the top of Today: ring, heart rate, heat, breaks. */
@Composable
fun EffortCard(effort: EffortNow, breaksToday: Int, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val level = effort.level
    val fraction = if (level == EffortLevel.NO_BAND) 0f else effort.reserveShare.toFloat().coerceAtLeast(0.05f)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
            .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(18.dp)
            .semantics { contentDescription = "Effort" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Ring(fraction, level.color(), 132.dp) {
            Text(level.label(), style = MaterialTheme.typography.titleLarge.copy(fontSize = if (level == EffortLevel.TOO_HARD || level == EffortLevel.NO_BAND) 19.sp else 26.sp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoLine(Icons.Outlined.FavoriteBorder, HealthColors.Red, effort.heartRate?.let { "$it bpm" } ?: "—")
            InfoLine(Icons.Outlined.Thermostat, HealthColors.Orange, effort.heatIndexC?.let { "${it.roundToInt()}°C" } ?: "—")
            InfoLine(Icons.Outlined.Schedule, c.primary, stringResource(if (breaksToday == 1) R.string.hl_one_break else R.string.hl_n_breaks, breaksToday))
        }
    }
}

@Composable
private fun InfoLine(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
    }
}

/** "You may be tired today", shown in the morning when recovery is low. */
@Composable
fun TiredCard(modifier: Modifier = Modifier) = NoteCard(Icons.Outlined.Bedtime, stringResource(R.string.hl_tired), HealthColors.BlueTint, HealthColors.BlueBorder, HealthColors.Blue, modifier)

/** The weekly pain check-in, when it is due. */
@Composable
fun PainDueCard(onClick: () -> Unit, modifier: Modifier = Modifier) =
    NoteCard(Icons.Outlined.SelfImprovement, stringResource(R.string.hl_pain_title), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary, modifier.clickable(onClick = onClick))

@Composable
private fun NoteCard(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, bg: Color, border: Color, tint: Color, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(bg).border(1.dp, border, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 19.sp))
    }
}

/** Two or three options side by side in a grey track, like the Calendar | Trends switch. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.surfaceVariant).padding(4.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (on) c.surface else Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = if (on) c.onSurface else c.onSurfaceVariant) }
        }
    }
}
