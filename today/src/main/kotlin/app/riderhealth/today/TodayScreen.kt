package app.riderhealth.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.AppColors
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.BigOutlinedButton
import app.riderhealth.core.ui.InfoCard
import app.riderhealth.core.ui.ProgressRow
import app.riderhealth.core.ui.SectionTitle
import app.riderhealth.core.ui.SingleChoice
import app.riderhealth.data.FoodLogEntity
import app.riderhealth.engine.EffortNow
import app.riderhealth.health.EffortCard
import app.riderhealth.health.PainDueCard
import app.riderhealth.health.TiredCard
import kotlin.math.roundToInt

/** The home screen: today's targets, what has been eaten and drunk, and the score so far. */
@Composable
fun TodayScreen(vm: TodayViewModel, effort: EffortNow, onLogFood: () -> Unit, onLogDrink: () -> Unit, onPainCheck: () -> Unit, modifier: Modifier = Modifier) {
    val profile by vm.profile.collectAsState()
    val targets by vm.targets.collectAsState()
    val summary by vm.summary.collectAsState()
    val meals by vm.meals.collectAsState()
    val score by vm.score.collectAsState()
    var editing by remember { mutableStateOf<FoodLogEntity?>(null) }
    val todayHealth by vm.todayHealth.collectAsState()
    val tired by vm.tired.collectAsState()
    val painDue by vm.painDue.collectAsState()

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        val name = profile?.name.orEmpty()
        Text(if (name.isBlank()) stringResource(R.string.hello) else stringResource(R.string.hello_name, name), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(16.dp))
        EffortCard(effort, todayHealth?.breaksTaken ?: 0)
        if (tired) { Spacer(Modifier.height(12.dp)); TiredCard() }
        if (painDue) { Spacer(Modifier.height(12.dp)); PainDueCard(onPainCheck) }
        Spacer(Modifier.height(12.dp))
        targets?.let { t ->
            val n = summary.nutrients
            InfoCard {
                ProgressRow(
                    stringResource(R.string.calories),
                    stringResource(R.string.kcal_of, n.kcal.roundToInt(), t.calories.low.roundToInt(), t.calories.high.roundToInt()),
                    (n.kcal / t.calories.low).toFloat(), AppColors.Orange,
                )
                ProgressRow(
                    stringResource(R.string.protein),
                    stringResource(R.string.g_of, n.proteinG.roundToInt(), t.proteinG.low.roundToInt(), t.proteinG.high.roundToInt()),
                    (n.proteinG / t.proteinG.low).toFloat(), AppColors.Green,
                )
                ProgressRow(
                    stringResource(R.string.water),
                    stringResource(R.string.litres_of, summary.waterMl / 1000, t.waterMl.low / 1000, t.waterMl.high / 1000),
                    (summary.waterMl / t.waterMl.low).toFloat(), AppColors.Water,
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.sugar_caffeine, n.sugarG.roundToInt(), summary.caffeineMg.roundToInt()), style = MaterialTheme.typography.bodyMedium)
                score?.score?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.score_so_far, it), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(stringResource(R.string.log_food), onLogFood, Modifier.weight(1f))
            BigOutlinedButton(stringResource(R.string.log_drink), onLogDrink, Modifier.weight(1f))
        }
        SectionTitle(stringResource(R.string.meals_today))
        if (meals.isEmpty()) {
            Text(stringResource(R.string.nothing_yet), style = MaterialTheme.typography.bodyLarge)
        } else {
            meals.reversed().forEach { m -> MealRow(m, onEdit = { editing = m }, onDelete = { vm.delete(m) }) }
        }
        Spacer(Modifier.height(24.dp))
    }

    editing?.let { e ->
        var portions by remember(e.id) { mutableDoubleStateOf(e.portions) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(e.foodName) },
            text = {
                SingleChoice(listOf(0.5 to "½", 1.0 to "1", 1.5 to "1½", 2.0 to "2", 3.0 to "3"), portions) { portions = it }
            },
            confirmButton = { TextButton({ vm.changePortions(e, portions); editing = null }) { Text(stringResource(R.string.change_portions)) } },
            dismissButton = { TextButton({ editing = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
internal fun MealRow(m: FoodLogEntity, onEdit: (() -> Unit)? = null, onDelete: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(m.foodName, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.portions_x, formatPortions(m.portions), m.portion, m.kcal.roundToInt()), style = MaterialTheme.typography.bodyMedium)
        }
        onEdit?.let { IconButton(it) { Icon(Icons.Filled.Edit, stringResource(R.string.change_portions)) } }
        onDelete?.let { IconButton(it) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) } }
    }
}

internal fun formatPortions(p: Double): String = when (p) {
    0.5 -> "½"
    1.5 -> "1½"
    else -> if (p % 1.0 == 0.0) p.toInt().toString() else p.toString()
}
