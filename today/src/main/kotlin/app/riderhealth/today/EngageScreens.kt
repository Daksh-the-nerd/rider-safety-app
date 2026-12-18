package app.riderhealth.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riderhealth.core.ui.AppColors
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.Nunito
import app.riderhealth.engine.Badge
import app.riderhealth.engine.WeekSummary
import app.riderhealth.health.StreakChip
import java.time.format.TextStyle
import java.util.Locale

private val Orange = Color(0xFFE8772E)
private val Amber = Color(0xFFE0A21B)

/** Full green screen when every goal of the day is done. */
@Composable
fun AllDoneScreen(name: String, streak: Int, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(c.primary).padding(horizontal = 28.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically)) {
            Box(Modifier.size(150.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Box(Modifier.size(104.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.EmojiEvents, null, tint = c.primary, modifier = Modifier.size(56.dp))
                }
            }
            Text(stringResource(R.string.t2_all_done, name), color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 44.sp, textAlign = TextAlign.Center)
            Box(Modifier.clip(RoundedCornerShape(26.dp)).background(Color.White)) { StreakChip(streak) }
        }
        Button(
            onClick = onClose, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = c.primary),
        ) { Text(stringResource(R.string.t2_keep_going), style = MaterialTheme.typography.labelLarge) }
    }
}

/** Once a week: best day, days logged, water days, breaks and new badges. */
@Composable
fun WeekScreen(name: String, w: WeekSummary, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(c.background).padding(horizontal = 28.dp, vertical = 24.dp)) {
        Spacer(Modifier.height(40.dp))
        Text(stringResource(R.string.t2_week, name), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.primary).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Outlined.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(40.dp))
            Column {
                Text(stringResource(R.string.t2_best_day), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                val day = w.bestDay?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.getDefault()) ?: "—"
                Text(if (w.bestScore != null) "$day · ${w.bestScore}" else day, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(Icons.Outlined.LocalFireDepartment, Orange, w.daysLogged, stringResource(R.string.t2_days_logged), Modifier.weight(1f))
            Stat(Icons.Outlined.WaterDrop, AppColors.Water, w.waterDays, stringResource(R.string.t2_water_days), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(Icons.Outlined.Schedule, c.primary, w.breaks, stringResource(R.string.t2_breaks_lc), Modifier.weight(1f))
            Stat(Icons.Outlined.StarOutline, Amber, w.newBadges, stringResource(R.string.t2_new_badges), Modifier.weight(1f))
        }
        Spacer(Modifier.weight(1f))
        BigButton(stringResource(R.string.t2_keep_going), onClick = onClose)
    }
}

@Composable
private fun Stat(icon: ImageVector, tint: Color, value: Int, label: String, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
        Text("$value", style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
    }
}

/** The badges: earned in colour, the rest locked. */
@Composable
fun BadgesGrid(earned: Set<Badge>, modifier: Modifier = Modifier) {
    val all = listOf(
        Triple(Badge.FIRST_WEEK, R.string.b_first_week, Icons.Outlined.StarOutline to AppColors.Green),
        Triple(Badge.STREAK_7, R.string.b_streak_7, Icons.Outlined.LocalFireDepartment to Orange),
        Triple(Badge.WATER_HERO, R.string.b_water_hero, Icons.Outlined.WaterDrop to AppColors.Water),
        Triple(Badge.BREAKS_10, R.string.b_breaks_10, Icons.Outlined.Schedule to AppColors.Green),
        Triple(Badge.PROTEIN_PRO, R.string.b_protein_pro, Icons.Outlined.Restaurant to Orange),
        Triple(Badge.STREAK_30, R.string.b_streak_30, Icons.Outlined.LocalFireDepartment to Orange),
        Triple(Badge.COOL_HEAD, R.string.b_cool_head, Icons.Outlined.Thermostat to AppColors.Water),
        Triple(Badge.MEALS_100, R.string.b_meals_100, Icons.Outlined.Restaurant to AppColors.Green),
        Triple(Badge.RIDER_OF_MONTH, R.string.b_rider_month, Icons.Outlined.TwoWheeler to Amber),
    )
    Column(modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        all.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (badge, label, look) ->
                    val got = badge in earned
                    Column(Modifier.weight(1f).semantics { contentDescription = badge.name }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(88.dp).clip(CircleShape).background(if (got) look.second else Color(0xFFE6EBE8)), contentAlignment = Alignment.Center) {
                            Icon(if (got) look.first else Icons.Outlined.Lock, null, tint = if (got) Color.White else Color(0xFF8A958F), modifier = Modifier.size(40.dp))
                        }
                        Text(stringResource(label), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.Center,
                            color = if (got) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
