package app.riderhealth.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.AppColors
import app.riderhealth.core.ui.Dot
import app.riderhealth.engine.DailyScore
import app.riderhealth.engine.DayColour
import app.riderhealth.engine.DaySummary
import app.riderhealth.engine.DrinkKind
import app.riderhealth.engine.ScorePart
import app.riderhealth.nutrition.drinkLabel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

fun DayColour.color(): Color = when (this) {
    DayColour.GREEN -> AppColors.Good
    DayColour.YELLOW -> AppColors.Okay
    DayColour.RED -> AppColors.Low
    DayColour.GREY -> AppColors.NoData
}

/** A month of days, each coloured by its score, like a fitness app's history. */
@Composable
fun CalendarScreen(vm: TodayViewModel, modifier: Modifier = Modifier) {
    val month by vm.month.collectAsState()
    val scores by vm.monthScores.collectAsState()
    var openDay by remember { mutableStateOf<LocalDate?>(null) }
    val locale = Locale.getDefault()

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.calendar), style = MaterialTheme.typography.headlineLarge)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton({ vm.month.value = month.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.prev_month)) }
            Text(
                month.month.getDisplayName(TextStyle.FULL, locale) + " " + month.year,
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
            )
            IconButton({ vm.month.value = month.plusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month)) }
        }
        Row(Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { d ->
                Text(d.getDisplayName(TextStyle.SHORT, locale), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        val first = month.atDay(1)
        val lead = first.dayOfWeek.value - 1 // Monday first
        val cells = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp)) {
                        if (date != null) {
                            val result = scores[date]
                            val colour = result?.colour ?: DayColour.GREY
                            Box(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(colour.color().copy(alpha = if (result == null) 0.35f else 1f))
                                    .clickable { openDay = date },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                    result?.score?.let { Text(it.toString(), style = MaterialTheme.typography.titleMedium, color = Color.White) }
                                }
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        listOf(
            DayColour.GREEN to R.string.legend_green, DayColour.YELLOW to R.string.legend_yellow,
            DayColour.RED to R.string.legend_red, DayColour.GREY to R.string.legend_grey,
        ).forEach { (c, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                Dot(c.color()); Spacer(Modifier.width(8.dp)); Text(stringResource(label))
            }
        }
    }
    openDay?.let { DayDetailDialog(vm, it) { openDay = null } }
}

@Composable
private fun DayDetailDialog(vm: TodayViewModel, date: LocalDate, onClose: () -> Unit) {
    val summary by remember(date) { vm.summaryFor(date) }.collectAsState(DaySummary(emptyList(), emptyList()))
    val meals by remember(date) { vm.mealsFor(date) }.collectAsState(emptyList())
    val drinks by remember(date) { vm.drinksFor(date) }.collectAsState(emptyList())
    val targets by vm.targets.collectAsState()
    val result = targets?.let { DailyScore.calculate(it, summary) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(date.toString()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (result?.score == null) {
                    Text(stringResource(R.string.day_no_score))
                } else {
                    Text(stringResource(R.string.day_score, result.score!!), style = MaterialTheme.typography.titleLarge)
                    result.parts.forEach { part ->
                        val label = when (part.name) {
                            ScorePart.Part.FOOD -> R.string.part_food
                            ScorePart.Part.DRINKS -> R.string.part_drinks
                            ScorePart.Part.EFFORT -> R.string.part_effort
                            ScorePart.Part.BREAKS -> R.string.part_breaks
                        }
                        Row(Modifier.fillMaxWidth()) {
                            Text(stringResource(label), Modifier.weight(1f))
                            Text(part.earned?.let { stringResource(R.string.part_points, it.roundToInt(), part.max) } ?: stringResource(R.string.not_measured))
                        }
                    }
                    Text(stringResource(R.string.not_measured_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (meals.isNotEmpty()) {
                    Text(stringResource(R.string.food_heading), style = MaterialTheme.typography.titleMedium)
                    meals.forEach { MealRow(it) }
                }
                if (drinks.isNotEmpty()) {
                    Text(stringResource(R.string.drinks), style = MaterialTheme.typography.titleMedium)
                    drinks.forEach { Text(drinkLabel(DrinkKind.valueOf(it.kind)).replace('\n', ' ')) }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
    )
}
