package app.riderhealth.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.border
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
import app.riderhealth.core.ui.InfoCard
import app.riderhealth.core.ui.ProgressRow
import app.riderhealth.core.ui.Dot
import app.riderhealth.engine.DailyScore
import app.riderhealth.engine.DailyScoreResult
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
fun CalendarScreen(
    vm: TodayViewModel,
    modifier: Modifier = Modifier,
    top: @Composable ColumnScope.() -> Unit = { Text(stringResource(R.string.calendar), style = MaterialTheme.typography.headlineLarge) },
) {
    val month by vm.month.collectAsState()
    val scores by vm.monthScores.collectAsState()
    var openDay by remember { mutableStateOf(LocalDate.now()) }
    val locale = Locale.getDefault()

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        top()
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
                                Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(colour.color())
                                    .then(if (date == openDay) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                                    .clickable { openDay = date },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium, color = AppColors.Text)
                                    result?.score?.let { Text(it.toString(), style = MaterialTheme.typography.titleMedium, color = AppColors.Text) }
                                }
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(14.dp))
        DayCard(vm, openDay, scores[openDay])
    }
}


/** The chosen day: its score split into food, drinks, effort and breaks, then what was eaten and drunk. */
@Composable
private fun DayCard(vm: TodayViewModel, date: LocalDate, result: DailyScoreResult?) {
    val meals by remember(date) { vm.mealsFor(date) }.collectAsState(emptyList())
    val drinks by remember(date) { vm.drinksFor(date) }.collectAsState(emptyList())
    InfoCard {
        val title = date.dayOfMonth.toString() + " " + date.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        Text(if (result?.score != null) "$title · ${result.score}" else title, style = MaterialTheme.typography.titleMedium)
        if (result?.score == null) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.day_no_score), style = MaterialTheme.typography.bodyMedium)
        } else {
            result.parts.forEach { part ->
                val label = when (part.name) {
                    ScorePart.Part.FOOD -> R.string.part_food
                    ScorePart.Part.DRINKS -> R.string.part_drinks
                    ScorePart.Part.EFFORT -> R.string.part_effort
                    ScorePart.Part.BREAKS -> R.string.part_breaks
                }
                ProgressRow(
                    stringResource(label),
                    part.earned?.let { stringResource(R.string.part_points, it.roundToInt(), part.max) } ?: stringResource(R.string.not_measured),
                    ((part.earned ?: 0.0) / part.max).toFloat(),
                    MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (meals.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.food_heading), style = MaterialTheme.typography.titleMedium)
            meals.forEach { MealRow(it) }
        }
        if (drinks.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.drinks), style = MaterialTheme.typography.titleMedium)
            drinks.forEach { Text(drinkLabel(DrinkKind.valueOf(it.kind)).replace('\n', ' ')) }
        }
    }
}
