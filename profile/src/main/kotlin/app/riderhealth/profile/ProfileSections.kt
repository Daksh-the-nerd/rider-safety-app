package app.riderhealth.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.MultiChoice
import app.riderhealth.core.ui.SectionTitle
import app.riderhealth.core.ui.SingleChoice
import app.riderhealth.engine.Allergen
import app.riderhealth.engine.Diet
import app.riderhealth.engine.Sex
import app.riderhealth.engine.WorkType
import kotlin.math.roundToInt

// Each part of the profile is its own block, used both by the first-time setup and the profile screen.

@Composable
fun LanguageSection(vm: ProfileViewModel) {
    SingleChoice(
        options = listOf("en" to "English", "hi" to "हिन्दी", "ur" to "اردو", "ar" to "العربية"),
        selected = vm.language,
        onSelect = { vm.language = it },
    )
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.language_note), style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun AboutSection(vm: ProfileViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(vm.name, { vm.name = it }, label = { Text(stringResource(R.string.name_optional)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        NumberField(vm.age, { vm.age = it }, stringResource(R.string.age), vm.age.isNotEmpty() && vm.ageError, stringResource(R.string.error_age), decimals = false)
        Text(stringResource(R.string.sex), style = MaterialTheme.typography.titleMedium)
        SingleChoice(listOf(Sex.MALE to stringResource(R.string.male), Sex.FEMALE to stringResource(R.string.female)), vm.sex) { vm.sex = it }
        NumberField(vm.height, { vm.height = it }, stringResource(R.string.height), vm.height.isNotEmpty() && vm.heightError, stringResource(R.string.error_height))
        NumberField(vm.weight, { vm.weight = it }, stringResource(R.string.weight), vm.weight.isNotEmpty() && vm.weightError, stringResource(R.string.error_weight))
    }
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String, isError: Boolean, error: String, decimals: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = { new -> if (new.length <= 6 && new.all { it.isDigit() || (decimals && it == '.') }) onChange(new) },
        label = { Text(label) },
        isError = isError,
        supportingText = { if (isError) Text(error) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun WorkSection(vm: ProfileViewModel) {
    SingleChoice(
        options = listOf(
            WorkType.DELIVERY_RIDER to stringResource(R.string.work_rider),
            WorkType.OUTDOOR_WORKER to stringResource(R.string.work_outdoor),
            WorkType.INDOOR_WORK to stringResource(R.string.work_indoor),
            WorkType.OTHER to stringResource(R.string.work_other),
        ),
        selected = vm.work,
        onSelect = { vm.work = it },
    )
    if (vm.work == WorkType.DELIVERY_RIDER) {
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.work_rider_note), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun FoodPrefsSection(vm: ProfileViewModel) {
    Text(stringResource(R.string.diets), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    MultiChoice(
        options = listOf(
            Diet.HALAL to stringResource(R.string.diet_halal),
            Diet.VEGETARIAN to stringResource(R.string.diet_vegetarian),
            Diet.VEGAN to stringResource(R.string.diet_vegan),
            Diet.JAIN to stringResource(R.string.diet_jain),
            Diet.NO_BEEF to stringResource(R.string.diet_no_beef),
            Diet.NO_PORK to stringResource(R.string.diet_no_pork),
        ),
        selected = vm.diets,
        onToggle = { d -> vm.diets = if (d in vm.diets) vm.diets - d else vm.diets + d },
    )
    SectionTitle(stringResource(R.string.allergies))
    MultiChoice(
        options = listOf(
            Allergen.GLUTEN to stringResource(R.string.allergen_gluten),
            Allergen.DAIRY to stringResource(R.string.allergen_dairy),
            Allergen.EGG to stringResource(R.string.allergen_egg),
            Allergen.PEANUT to stringResource(R.string.allergen_peanut),
            Allergen.TREE_NUT to stringResource(R.string.allergen_tree_nut),
            Allergen.SESAME to stringResource(R.string.allergen_sesame),
            Allergen.SOY to stringResource(R.string.allergen_soy),
            Allergen.FISH to stringResource(R.string.allergen_fish),
            Allergen.SHELLFISH to stringResource(R.string.allergen_shellfish),
        ),
        selected = vm.allergens,
        onToggle = { a -> vm.allergens = if (a in vm.allergens) vm.allergens - a else vm.allergens + a },
    )
}

@Composable
fun ContactsSection(vm: ProfileViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.contacts.forEachIndexed { i, (name, phone) ->
            Text(stringResource(R.string.contact_n, i + 1), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(name, { vm.setContact(i, name = it) }, label = { Text(stringResource(R.string.contact_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                phone,
                { new -> if (new.all { it.isDigit() || it in "+ -" }) vm.setContact(i, phone = new) },
                label = { Text(stringResource(R.string.contact_phone)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun HealthSection(vm: ProfileViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(vm.conditions, { vm.conditions = it }, label = { Text(stringResource(R.string.conditions)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(vm.medicines, { vm.medicines = it }, label = { Text(stringResource(R.string.medicines)) }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(vm.pastHeatIllness, { vm.pastHeatIllness = it })
            Text(stringResource(R.string.past_heat), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun TargetsSummary(vm: ProfileViewModel) {
    val t = vm.targets() ?: return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.target_calories, t.calories.low.roundToInt(), t.calories.high.roundToInt()), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.target_protein, t.proteinG.low.roundToInt(), t.proteinG.high.roundToInt()), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.target_water, t.waterMl.low / 1000, t.waterMl.high / 1000), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.targets_placeholder_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
