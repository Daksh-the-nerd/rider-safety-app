package app.riderhealth.nutrition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.BigOutlinedButton
import app.riderhealth.core.ui.SingleChoice
import app.riderhealth.data.FoodEntity
import app.riderhealth.data.FoodRules
import app.riderhealth.data.MealSlot
import app.riderhealth.data.nutrients
import app.riderhealth.engine.FoodPreferences
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Search the food list, quick add, favourites, and add your own food. Goal: a meal in under 10 seconds. */
@Composable
fun LogFoodScreen(vm: NutritionViewModel, modifier: Modifier = Modifier) {
    val query by vm.query.collectAsState()
    val results by vm.results.collectAsState()
    val favourites by vm.favourites.collectAsState()
    val recents by vm.recents.collectAsState()
    val prefs by vm.preferences.collectAsState()
    val yesterday by vm.yesterdayCounts.collectAsState()
    var picked by remember { mutableStateOf<FoodEntity?>(null) }
    var addingOwn by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.log_food_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { vm.query.value = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.search_food)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(Modifier.weight(1f)) {
            if (query.isBlank()) {
                val slots = MealSlot.entries.filter { (yesterday[it] ?: 0) > 0 }
                if (slots.isNotEmpty()) {
                    header(R.string.repeat_yesterday)
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            slots.forEach { slot ->
                                val label = when (slot) {
                                    MealSlot.BREAKFAST -> R.string.slot_breakfast
                                    MealSlot.LUNCH -> R.string.slot_lunch
                                    MealSlot.DINNER -> R.string.slot_dinner
                                }
                                OutlinedButton({ vm.repeatYesterday(slot) }, Modifier.weight(1f).heightIn(min = 56.dp)) {
                                    Text(stringResource(label, yesterday[slot] ?: 0))
                                }
                            }
                        }
                    }
                }
                foodSection(R.string.favourites, favourites, prefs, { picked = it }, vm::toggleFavourite)
                foodSection(R.string.recent, recents, prefs, { picked = it }, vm::toggleFavourite)
                foodSection(R.string.all_foods, results, prefs, { picked = it }, vm::toggleFavourite)
            } else {
                if (results.isEmpty()) item { Text(stringResource(R.string.no_results), Modifier.padding(vertical = 16.dp)) }
                foodSection(null, results, prefs, { picked = it }, vm::toggleFavourite)
            }
            item {
                Spacer(Modifier.height(8.dp))
                BigOutlinedButton(stringResource(R.string.add_own_food), onClick = { addingOwn = true })
                Text(
                    stringResource(R.string.approx_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }

    picked?.let { food -> PortionDialog(food, onDismiss = { picked = null }) { portions -> vm.logFood(food, portions); picked = null } }
    if (addingOwn) OwnFoodDialog(onDismiss = { addingOwn = false }) { name, portion, kcal, p, c, f ->
        vm.addCustomFood(name, portion, kcal, p, c, f, 1.0); addingOwn = false
    }
    FeedbackDialog(vm)
}

private fun LazyListScope.header(title: Int) = item {
    Text(stringResource(title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
}

private fun LazyListScope.foodSection(
    title: Int?,
    foods: List<FoodEntity>,
    prefs: FoodPreferences,
    onPick: (FoodEntity) -> Unit,
    onStar: (FoodEntity) -> Unit,
) {
    if (foods.isEmpty()) return
    if (title != null) header(title)
    items(foods, key = { (title ?: 0).toString() + it.id }) { FoodRow(it, prefs, onPick, onStar) }
}

@Composable
private fun FoodRow(food: FoodEntity, prefs: FoodPreferences, onPick: (FoodEntity) -> Unit, onStar: (FoodEntity) -> Unit) {
    val fit = FoodRules.fit(food, prefs)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { onPick(food) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(food.name, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.kcal_per_portion, food.portion, food.kcal.roundToInt()), style = MaterialTheme.typography.bodyMedium)
            if (!fit.fitsDiet) Text(stringResource(R.string.not_your_diet), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            if (fit.allergensFound.isNotEmpty()) Text(
                stringResource(R.string.contains, fit.allergensFound.joinToString { it.name.lowercase().replace('_', ' ') }),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
            )
        }
        IconButton(onClick = { onStar(food) }) {
            Icon(
                if (food.isFavourite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(if (food.isFavourite) R.string.favourite_on else R.string.favourite_off),
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
    }
    HorizontalDivider()
}

/** Pick how many portions: big buttons, with a live preview. */
@Composable
fun PortionDialog(food: FoodEntity, onDismiss: () -> Unit, onAdd: (Double) -> Unit) {
    var portions by remember { mutableDoubleStateOf(1.0) }
    val n = food.nutrients * portions
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(food.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.portion_is, food.portion))
                Text(stringResource(R.string.how_much), style = MaterialTheme.typography.titleMedium)
                SingleChoice(
                    options = listOf(
                        0.5 to stringResource(R.string.portion_half),
                        1.0 to stringResource(R.string.portion_one),
                        1.5 to stringResource(R.string.portion_one_half),
                        2.0 to stringResource(R.string.portion_two),
                        3.0 to stringResource(R.string.portion_three),
                    ),
                    selected = portions,
                    onSelect = { portions = it },
                )
                Text(stringResource(R.string.preview, n.kcal.roundToInt(), n.proteinG.roundToInt()), style = MaterialTheme.typography.titleMedium)
            }
        },
        confirmButton = { TextButton({ onAdd(portions) }) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun OwnFoodDialog(onDismiss: () -> Unit, onAdd: (String, String, Double, Double, Double, Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var portion by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    val kcalValue = kcal.toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.own_food_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.own_food_name)) }, singleLine = true)
                OutlinedTextField(portion, { portion = it }, label = { Text(stringResource(R.string.own_food_portion)) }, singleLine = true)
                listOf(
                    Triple(kcal, R.string.own_food_kcal) { v: String -> kcal = v },
                    Triple(protein, R.string.own_food_protein) { v: String -> protein = v },
                    Triple(carbs, R.string.own_food_carbs) { v: String -> carbs = v },
                    Triple(fat, R.string.own_food_fat) { v: String -> fat = v },
                ).forEach { (value, label, set) ->
                    OutlinedTextField(
                        value, { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' }) set(v) },
                        label = { Text(stringResource(label)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(name, portion, kcalValue ?: 0.0, protein.toDoubleOrNull() ?: 0.0, carbs.toDoubleOrNull() ?: 0.0, fat.toDoubleOrNull() ?: 0.0)
                },
                enabled = name.isNotBlank() && kcalValue != null && kcalValue in 1.0..5000.0,
            ) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Short, friendly feedback after logging. */
@Composable
fun FeedbackDialog(vm: NutritionViewModel) {
    val feedback by vm.feedback.collectAsState()
    val toast by vm.toast.collectAsState()
    feedback?.let { list ->
        AlertDialog(
            onDismissRequest = { vm.feedback.value = null },
            title = { Text(stringResource(R.string.added)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { list.forEach { Text(feedbackText(it), style = MaterialTheme.typography.bodyLarge) } } },
            confirmButton = { TextButton({ vm.feedback.value = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
    toast?.let { n ->
        LaunchedEffect(n) { delay(2500); vm.toast.value = null }
        if (feedback == null) AlertDialog(
            onDismissRequest = { vm.toast.value = null },
            text = { Text(stringResource(R.string.repeated, n)) },
            confirmButton = { TextButton({ vm.toast.value = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}
