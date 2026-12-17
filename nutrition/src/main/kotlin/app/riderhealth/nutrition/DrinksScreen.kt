package app.riderhealth.nutrition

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.AppColors
import app.riderhealth.core.ui.ProgressRow
import app.riderhealth.core.ui.SectionTitle
import app.riderhealth.core.ui.TileButton
import app.riderhealth.engine.DrinkKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun drinkLabel(kind: DrinkKind): String = stringResource(
    when (kind) {
        DrinkKind.WATER -> R.string.drink_water
        DrinkKind.TEA_NO_SUGAR -> R.string.drink_tea_no_sugar
        DrinkKind.TEA_WITH_SUGAR -> R.string.drink_tea_sugar
        DrinkKind.COFFEE -> R.string.drink_coffee
        DrinkKind.COLA -> R.string.drink_cola
        DrinkKind.JUICE -> R.string.drink_juice
        DrinkKind.ENERGY_DRINK -> R.string.drink_energy
    },
)

/** One tap per drink. Water counts towards the water target; sugar and caffeine are added up. */
@Composable
fun DrinksScreen(vm: NutritionViewModel, modifier: Modifier = Modifier) {
    val drinks by vm.todayDrinks.collectAsState()
    val summary by vm.todaySummary.collectAsState()
    val waterTarget by vm.waterTarget.collectAsState()
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.drinks_title), style = MaterialTheme.typography.headlineLarge)
        waterTarget?.let { target ->
            Spacer(Modifier.height(8.dp))
            ProgressRow("", stringResource(R.string.water_progress, summary.waterMl / 1000, target / 1000), (summary.waterMl / target).toFloat(), AppColors.Water)
        }
        Spacer(Modifier.height(12.dp))
        DrinkKind.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { kind ->
                    TileButton(
                        drinkLabel(kind), onClick = { vm.logDrink(kind) }, modifier = Modifier.weight(1f),
                        color = if (kind == DrinkKind.WATER) AppColors.Water else MaterialTheme.colorScheme.primary,
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
        if (drinks.isNotEmpty()) {
            SectionTitle(stringResource(R.string.drinks_today))
            val fmt = DateTimeFormatter.ofPattern("HH:mm")
            drinks.reversed().forEach { d ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Instant.ofEpochMilli(d.loggedAt).atZone(ZoneId.systemDefault()).format(fmt), Modifier.padding(end = 12.dp))
                    Text(drinkLabel(DrinkKind.valueOf(d.kind)).replace('\n', ' '), Modifier.weight(1f), textAlign = TextAlign.Start)
                    IconButton({ vm.deleteDrink(d.id) }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
                }
            }
        }
    }
    FeedbackDialog(vm)
}
