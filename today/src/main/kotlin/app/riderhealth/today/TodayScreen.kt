package app.riderhealth.today

import app.riderhealth.data.displayName
import app.riderhealth.data.displayFoodName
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
import app.riderhealth.data.FoodEntity
import app.riderhealth.data.FoodLogEntity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.riderhealth.engine.EffortNow
import app.riderhealth.health.EffortStrip
import app.riderhealth.health.GoalRing
import app.riderhealth.health.StreakChip
import app.riderhealth.health.TiredCard
import kotlin.math.roundToInt

/** The home screen: streak, today's three goals, one-tap logging, usual foods, effort, and today's food. */
@Composable
fun TodayScreen(
    vm: TodayViewModel,
    effort: EffortNow,
    usual: List<FoodEntity>,
    onWater: () -> Unit,
    onChai: () -> Unit,
    onMeal: () -> Unit,
    onUsual: (FoodEntity) -> Unit,
    modifier: Modifier = Modifier,
    top: @Composable () -> Unit = {},
) {
    val name by vm.name.collectAsState()
    val goals by vm.goals.collectAsState()
    val streak by vm.streak.collectAsState()
    val meals by vm.meals.collectAsState()
    val tired by vm.tired.collectAsState()
    var editing by remember { mutableStateOf<FoodLogEntity?>(null) }
    val c = MaterialTheme.colorScheme

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (name.isBlank()) stringResource(R.string.hello) else stringResource(R.string.hello_name, name),
                style = MaterialTheme.typography.displaySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            if (streak > 0) StreakChip(streak)
        }
        Spacer(Modifier.height(16.dp))
        top()
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
                .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(vertical = 18.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            GoalRing(stringResource(R.string.t2_food), goals?.food, AppColors.Orange)
            GoalRing(stringResource(R.string.water), goals?.water, AppColors.Water)
            GoalRing(stringResource(R.string.t2_breaks), goals?.breaks, c.primary)
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.t2_add_today), style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile(stringResource(R.string.t2_add_water), Icons.Outlined.WaterDrop, AppColors.Water, Modifier.weight(1f), onWater)
            QuickTile(stringResource(R.string.t2_add_chai), Icons.Outlined.Coffee, Color(0xFF8A5A2B), Modifier.weight(1f), onChai)
            QuickTile(stringResource(R.string.t2_add_meal), Icons.Outlined.Restaurant, c.primary, Modifier.weight(1f), onMeal)
        }
        if (usual.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.t2_usual, name), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp))
            Spacer(Modifier.height(10.dp))
            usual.forEach { f ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).height(52.dp).clip(RoundedCornerShape(26.dp)).background(c.surface)
                        .border(2.dp, c.outlineVariant, RoundedCornerShape(26.dp)).clickable { onUsual(f) }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(f.displayName(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${f.kcal.roundToInt()} kcal", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    Box(Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(c.primary).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.t2_add), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = c.onPrimary)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        EffortStrip(effort)
        if (tired) { Spacer(Modifier.height(12.dp)); TiredCard(name) }
        SectionTitle(stringResource(R.string.t2_eaten))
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
            title = { Text(displayFoodName(e.foodId, e.foodName)) },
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
            Text(displayFoodName(m.foodId, m.foodName), style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun QuickTile(label: String, icon: ImageVector, colour: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(96.dp).clip(RoundedCornerShape(24.dp)).background(colour).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
        Text(
            label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}
