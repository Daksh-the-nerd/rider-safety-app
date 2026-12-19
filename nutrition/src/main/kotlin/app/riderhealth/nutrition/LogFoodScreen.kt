package app.riderhealth.nutrition

import app.riderhealth.data.displayName
import app.riderhealth.data.displayFoodName
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.BigOutlinedButton
import app.riderhealth.core.ui.SheetOverlay
import app.riderhealth.data.FoodEntity
import kotlin.math.roundToInt

private val FoodColours = listOf(Color(0xFFE8772E), Color(0xFF0E7C5A), Color(0xFF1767A6), Color(0xFF8A5A2B))

/** Food tab: search, the rider's usual foods, popular foods. Tap a food to choose how much. */
@Composable
fun LogFoodScreen(vm: NutritionViewModel, name: String, modifier: Modifier = Modifier) {
    val query by vm.query.collectAsState()
    val results by vm.results.collectAsState()
    val usual by vm.usual.collectAsState()
    val popular by vm.popular.collectAsState()
    var picked by remember { mutableStateOf<FoodEntity?>(null) }
    var addingOwn by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf("") }
    val c = MaterialTheme.colorScheme

    when (mode) {
        "voice" -> { VoiceLogScreen(vm, name, onClose = { mode = "" }, modifier = modifier); return }
        "photo" -> { PhotoLogScreen(vm, name, onSearch = { mode = "" }, onClose = { mode = "" }, modifier = modifier); return }
    }

    if (addingOwn) {
        NewFoodScreen(onBack = { addingOwn = false }, onSave = { n, portion, kcal, protein ->
            vm.addCustomFood(n, portion, kcal, protein, 0.0, 0.0, 1.0)
            addingOwn = false
        }, modifier = modifier)
        return
    }

    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(stringResource(R.string.n2_log_food), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigTile(stringResource(R.string.n4_say_it), Icons.Outlined.Mic, c.primary, Modifier.weight(1f)) { mode = "voice" }
            BigTile(stringResource(R.string.n4_take_photo), Icons.Outlined.PhotoCamera, Color(0xFFE8772E), Modifier.weight(1f)) { mode = "photo" }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(c.surface)
                .border(2.dp, if (query.isNotEmpty()) c.primary else c.outlineVariant, RoundedCornerShape(28.dp)).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.onSurfaceVariant)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(stringResource(R.string.n2_search), style = MaterialTheme.typography.bodyLarge, color = c.outline)
                BasicTextField(
                    query, { vm.query.value = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search food" },
                )
            }
        }
        if (query.isBlank()) {
            if (usual.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(stringResource(R.string.n2_usual, name), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    usual.forEachIndexed { i, f -> FoodTile(f, FoodColours[i % FoodColours.size], Modifier.weight(1f)) { picked = f } }
                    if (usual.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.n2_popular), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp))
            popular.forEach { FoodRow(it) { picked = it } }
        } else {
            Spacer(Modifier.height(8.dp))
            results.take(40).forEach { FoodRow(it) { picked = it } }
        }
        Spacer(Modifier.height(16.dp))
        BigOutlinedButton(stringResource(R.string.n2_new_food), onClick = { addingOwn = true })
        Spacer(Modifier.height(16.dp))
    }

    picked?.let { f ->
        SheetOverlay(onDismiss = { picked = null }) {
            PortionSheet(f, onFavourite = { vm.toggleFavourite(f); picked = f.copy(isFavourite = !f.isFavourite) }) { portions ->
                vm.logFood(f, portions)
                picked = null
            }
        }
    }
    }
}

@Composable
private fun BigTile(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, colour: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(104.dp).clip(RoundedCornerShape(26.dp)).background(colour).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(34.dp))
        Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
    }
}

@Composable
private fun FoodTile(f: FoodEntity, colour: Color, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(c.surface).border(2.dp, c.outlineVariant, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(colour), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Restaurant, null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Text(f.displayName(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.heightIn(min = 48.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${f.kcal.roundToInt()} kcal", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            Box(Modifier.size(34.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun FoodRow(f: FoodEntity, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(f.displayName(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
            Text("${f.portion} · ${f.kcal.roundToInt()} kcal", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, null, tint = c.primary)
        }
    }
    androidx.compose.material3.HorizontalDivider(color = c.outlineVariant)
}

/** "How much?" with big portion buttons, what it adds, and Add. */
@Composable
private fun PortionSheet(f: FoodEntity, onFavourite: () -> Unit, onAdd: (Double) -> Unit) {
    var portions by remember(f.id) { mutableDoubleStateOf(1.0) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(FoodColours[0]), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Restaurant, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Text(f.displayName(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            IconButton(onFavourite) {
                Icon(if (f.isFavourite) Icons.Rounded.Star else Icons.Rounded.StarOutline, stringResource(R.string.n2_favourite), tint = c.primary)
            }
        }
        Text(stringResource(R.string.n2_how_much), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.5 to "½", 1.0 to "1", 1.5 to "1½", 2.0 to "2").forEach { (v, label) ->
                val on = portions == v
                Column(
                    Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.primaryContainer else c.surface)
                        .border(2.dp, if (on) c.primary else c.outlineVariant, RoundedCornerShape(20.dp)).clickable { portions = v },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        Text(f.portion, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("${(f.kcal * portions).roundToInt()} kcal", Color(0xFFFDEBDD))
            Pill(stringResource(R.string.n2_g_protein, (f.proteinG * portions).roundToInt()), c.primaryContainer)
        }
        BigButton(stringResource(R.string.n2_add), onClick = { onAdd(portions) })
    }
}

@Composable
private fun Pill(text: String, bg: Color) {
    Box(Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(bg).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold))
    }
}

/** Add a food that is not in the list. */
@Composable
private fun NewFoodScreen(onBack: () -> Unit, onSave: (String, String, Double, Double) -> Unit, modifier: Modifier) {
    var name by rememberSaveable { mutableStateOf("") }
    var portion by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.surface).clickable(onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.n2_new_food), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(20.dp))
        Field(stringResource(R.string.n2_name), name, { name = it })
        Field(stringResource(R.string.n2_portion), portion, { portion = it })
        Field(stringResource(R.string.n2_calories), kcal, { v -> if (v.all { it.isDigit() || it == '.' }) kcal = v }, KeyboardType.Decimal)
        Field(stringResource(R.string.n2_protein), protein, { v -> if (v.all { it.isDigit() || it == '.' }) protein = v }, KeyboardType.Decimal)
        Spacer(Modifier.height(16.dp))
        BigButton(
            stringResource(R.string.n2_save),
            onClick = { onSave(name.trim(), portion.trim().ifEmpty { "1 portion" }, kcal.toDoubleOrNull() ?: 0.0, protein.toDoubleOrNull() ?: 0.0) },
            enabled = name.isNotBlank() && kcal.toDoubleOrNull() != null,
        )
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, type: KeyboardType = KeyboardType.Text) {
    Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold))
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value, onChange, singleLine = true, shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(keyboardType = type), modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(14.dp))
}
