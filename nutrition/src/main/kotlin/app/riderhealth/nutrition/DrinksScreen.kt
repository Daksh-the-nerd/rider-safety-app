package app.riderhealth.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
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
import app.riderhealth.core.ui.SectionTitle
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

/** Short name and size of each drink, on two lines for the big buttons. */
internal fun DrinkKind.colour(): Color = when (this) {
    DrinkKind.WATER -> Color(0xFF1767A6)
    DrinkKind.TEA_WITH_SUGAR -> Color(0xFF8A5A2B)
    DrinkKind.TEA_NO_SUGAR -> Color(0xFF2E7D6B)
    DrinkKind.COFFEE -> Color(0xFF5B4636)
    DrinkKind.COLA -> Color(0xFFB3261E)
    DrinkKind.JUICE -> Color(0xFFE8772E)
    DrinkKind.ENERGY_DRINK -> Color(0xFF6B4BA8)
}

private fun DrinkKind.icon(): ImageVector = when (this) {
    DrinkKind.WATER -> Icons.Outlined.WaterDrop
    DrinkKind.TEA_WITH_SUGAR, DrinkKind.TEA_NO_SUGAR, DrinkKind.COFFEE -> Icons.Outlined.Coffee
    else -> Icons.Outlined.LocalDrink
}

/** One tap per drink. The glasses fill up towards the water goal. */
@Composable
fun DrinksScreen(vm: NutritionViewModel, modifier: Modifier = Modifier) {
    val drinks by vm.todayDrinks.collectAsState()
    val summary by vm.todaySummary.collectAsState()
    val waterTarget by vm.waterTarget.collectAsState()
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(stringResource(R.string.drinks_title), style = MaterialTheme.typography.displaySmall)
        waterTarget?.let { target ->
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(stringResource(R.string.n2_water), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), modifier = Modifier.weight(1f))
                    Text("%.1f".format(summary.waterMl / 1000), style = MaterialTheme.typography.headlineSmall)
                    Text(" " + stringResource(R.string.n2_of_litres, target / 1000), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                }
                val glasses = ceil(target / 250.0).toInt().coerceIn(4, 12)
                val full = (summary.waterMl / 250.0).toInt()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(glasses) { i ->
                        Box(
                            Modifier.width(26.dp).height(36.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 9.dp, bottomEnd = 9.dp))
                                .background(if (i < full) DrinkKind.WATER.colour() else Color.Transparent)
                                .border(2.5.dp, DrinkKind.WATER.colour(), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 9.dp, bottomEnd = 9.dp)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        val kinds = listOf(DrinkKind.WATER, DrinkKind.TEA_WITH_SUGAR, DrinkKind.TEA_NO_SUGAR, DrinkKind.COFFEE, DrinkKind.COLA, DrinkKind.JUICE)
        kinds.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { k -> DrinkTile(k, Modifier.weight(1f).height(104.dp)) { vm.logDrink(k) } }
            }
            Spacer(Modifier.height(10.dp))
        }
        DrinkTile(DrinkKind.ENERGY_DRINK, Modifier.fillMaxWidth().height(84.dp)) { vm.logDrink(DrinkKind.ENERGY_DRINK) }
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
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DrinkTile(kind: DrinkKind, modifier: Modifier, onClick: () -> Unit) {
    val (name, size) = drinkLabel(kind).split('\n').let { it[0] to it.getOrElse(1) { "" } }
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(kind.colour()).clickable(onClick = onClick).semantics { contentDescription = name },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(kind.icon(), null, tint = Color.White, modifier = Modifier.size(30.dp))
        Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
        Text(size, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    }
}
