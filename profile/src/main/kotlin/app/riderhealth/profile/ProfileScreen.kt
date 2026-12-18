package app.riderhealth.profile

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Height
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.NoFood
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.riderhealth.engine.Allergen
import app.riderhealth.engine.Diet
import app.riderhealth.engine.WorkType

/** The profile: the rider's answers in one list. Tap a line to change it, one question at a time. */
@Composable
fun ProfileScreen(vm: ProfileViewModel, weightUpdatedAt: Long, streakDays: Int, badges: Int, modifier: Modifier = Modifier, onSafetyLog: (() -> Unit)? = null) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    editing?.let { e ->
        EditQuestionScreen(vm, Step.valueOf(e), onClose = { editing = null }, modifier = modifier)
        return
    }
    val c = MaterialTheme.colorScheme
    val name = vm.name.trim()
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { editing = Step.NAME.name },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase().ifEmpty { "?" }, style = MaterialTheme.typography.headlineLarge, color = c.onPrimary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(Icons.Outlined.LocalFireDepartment, if (streakDays == 1) stringResource(R.string.streak_one) else stringResource(R.string.streak_days, streakDays), Color(0xFFFDEBDD), Color(0xFF9A4410), Color(0xFFE8772E))
                    Chip(Icons.Outlined.StarOutline, badges.toString(), c.primaryContainer, c.primary, c.primary)
                }
            }
        }
        val monthMs = 30L * 24 * 3600 * 1000
        if (weightUpdatedAt > 0 && System.currentTimeMillis() - weightUpdatedAt > monthMs) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.primaryContainer)
                    .border(1.dp, c.primary, RoundedCornerShape(24.dp)).clickable { editing = Step.WEIGHT.name }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.Outlined.MonitorWeight, null, tint = c.primary)
                Text(stringResource(R.string.weight_check), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
            }
        }
        Spacer(Modifier.height(16.dp))
        val contacts = vm.contacts.count { it.first.isNotBlank() && it.second.isNotBlank() }
        val diets = vm.diets.filter { it != Diet.NO_RESTRICTION }.map { dietLabel(it) }
        val allergies = vm.allergens.map { allergenLabel(it) }
        val health = vm.healthItems().map { stringResource(it.label) }
        val rows = listOf(
            Triple(Icons.Outlined.Person, stringResource(R.string.age), vm.age) to Step.AGE,
            Triple(Icons.Outlined.Height, stringResource(R.string.height), "${vm.height} cm") to Step.HEIGHT,
            Triple(Icons.Outlined.MonitorWeight, stringResource(R.string.weight), "${vm.weight} kg") to Step.WEIGHT,
            Triple(Icons.Outlined.TwoWheeler, stringResource(R.string.profile_work), stringResource(if (vm.work == WorkType.DELIVERY_RIDER) R.string.work_rider else R.string.work_outdoor)) to Step.WORK,
            Triple(Icons.Outlined.Restaurant, stringResource(R.string.profile_food), diets.joinToString(", ").ifEmpty { "—" }) to Step.FOOD,
            Triple(Icons.Outlined.NoFood, stringResource(R.string.allergies), allergies.joinToString(", ").ifEmpty { stringResource(R.string.none) }) to Step.ALLERGIES,
            Triple(Icons.Outlined.Phone, stringResource(R.string.profile_contacts), contacts.toString()) to Step.CONTACTS,
            Triple(Icons.Outlined.FavoriteBorder, stringResource(R.string.profile_health), health.joinToString(", ").ifEmpty { stringResource(R.string.none) }) to Step.HEALTH,
            Triple(Icons.Outlined.Language, stringResource(R.string.profile_language), languageName(vm.language)) to Step.LANGUAGE,
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
                .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp),
        ) {
            rows.forEachIndexed { i, (r, step) ->
                if (i > 0) HorizontalDivider(color = c.outlineVariant)
                ProfileRow(r.first, r.second, r.third) { editing = step.name }
            }
            if (onSafetyLog != null) {
                HorizontalDivider(color = c.outlineVariant)
                ProfileRow(Icons.Outlined.Shield, stringResource(R.string.profile_safety_log), "", onSafetyLog)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(c.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.primary, modifier = Modifier.size(22.dp))
        }
        Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.onSurfaceVariant)
    }
}

@Composable
private fun Chip(icon: ImageVector, text: String, bg: Color, fg: Color, iconTint: Color) {
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(bg).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = fg)
    }
}

@Composable
private fun dietLabel(d: Diet) = stringResource(
    when (d) {
        Diet.HALAL -> R.string.diet_halal
        Diet.VEGETARIAN -> R.string.diet_vegetarian
        Diet.VEGAN -> R.string.diet_vegan
        Diet.JAIN -> R.string.diet_jain
        Diet.NO_BEEF -> R.string.diet_no_beef
        Diet.NO_PORK, Diet.NO_RESTRICTION -> R.string.diet_no_pork
    },
)

@Composable
private fun allergenLabel(a: Allergen) = stringResource(
    when (a) {
        Allergen.GLUTEN -> R.string.allergen_gluten
        Allergen.DAIRY -> R.string.allergen_dairy
        Allergen.EGG -> R.string.allergen_egg
        Allergen.PEANUT -> R.string.allergen_peanut
        Allergen.TREE_NUT -> R.string.allergen_tree_nut
        Allergen.SESAME -> R.string.allergen_sesame
        Allergen.SOY -> R.string.allergen_soy
        Allergen.FISH -> R.string.allergen_fish
        Allergen.SHELLFISH -> R.string.allergen_shellfish
    },
)

private fun languageName(code: String) = when (code) {
    "hi" -> "हिन्दी"
    "ur" -> "اردو"
    "ar" -> "العربية"
    else -> "English"
}
