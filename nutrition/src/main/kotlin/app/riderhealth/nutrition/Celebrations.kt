package app.riderhealth.nutrition

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.SheetOverlay
import app.riderhealth.engine.Feedback
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The pop-up after logging: a big tick with coloured dots around it, a short line, and Nice. */
@Composable
fun CelebrationSheet(c: Celebration, onClose: () -> Unit) {
    val green = MaterialTheme.colorScheme.primary
    val blue = Color(0xFF1767A6)
    val amber = Color(0xFFE0A21B)
    val (colour, title, line, good) = when (c) {
        is Celebration.WaterDone -> Quad(blue, stringResource(R.string.n2_water_done), stringResource(R.string.n2_litres, c.litres), true)
        is Celebration.Meal -> {
            val tip = c.note
            val warn = tip is Feedback.LowProtein || tip is Feedback.HighSugar || tip is Feedback.HighCaffeine || tip is Feedback.AboveRange
            Quad(if (warn) amber else green, if (tip != null && warn) feedbackText(tip) else stringResource(R.string.n2_good_meal),
                stringResource(R.string.n2_plus_protein, c.proteinG.roundToInt()), !warn)
        }
        is Celebration.Note -> Quad(amber, feedbackText(c.note), "", false)
    }
    SheetOverlay(onDismiss = onClose) {
        Column(
            Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                if (good) {
                    val dots = listOf(Color(0xFFE8772E), blue, green, amber)
                    Canvas(Modifier.size(120.dp)) {
                        repeat(8) { i ->
                            val a = i * Math.PI / 4
                            drawCircle(dots[i % 4], 6.dp.toPx(), Offset((center.x + 56.dp.toPx() * cos(a)).toFloat(), (center.y + 56.dp.toPx() * sin(a)).toFloat()))
                        }
                    }
                }
                Box(Modifier.size(80.dp).clip(CircleShape).background(colour), contentAlignment = Alignment.Center) {
                    Icon(if (good) Icons.Rounded.Check else Icons.Rounded.PriorityHigh, null, tint = Color.White, modifier = Modifier.size(46.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            BigButton(stringResource(R.string.n2_nice), onClick = onClose)
        }
    }
}

private data class Quad(val colour: Color, val title: String, val line: String, val good: Boolean)
