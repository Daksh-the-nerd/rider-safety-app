package app.riderhealth.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import app.riderhealth.core.ui.Pill
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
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
import app.riderhealth.core.ui.SingleChoice
import app.riderhealth.engine.Allergen
import app.riderhealth.engine.Diet
import app.riderhealth.engine.Sex
import app.riderhealth.engine.WorkType
import kotlin.math.roundToInt

// Each part of the profile is its own block, used both by the first-time setup and the profile screen.

private val Languages = listOf("en" to "English", "hi" to "हिन्दी", "ur" to "اردو", "ar" to "العربية")

@Composable
fun LanguageSection(vm: ProfileViewModel) = SingleChoice(Languages, vm.language) { vm.language = it }

/** The four languages as a 2 × 2 grid of big pills. */
@Composable
fun LanguageGrid(vm: ProfileViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Languages.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (code, label) -> Pill(label, vm.language == code, { vm.language = code }, Modifier.weight(1f)) }
            }
        }
    }
}

/** Age, sex, height and weight as plain fields, for the profile screen. */
@Composable
fun AboutSection(vm: ProfileViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberField(vm.age, { vm.age = it }, stringResource(R.string.age), vm.age.isNotEmpty() && vm.ageError, decimals = false)
        SingleChoice(listOf(Sex.MALE to stringResource(R.string.male), Sex.FEMALE to stringResource(R.string.female)), vm.sex) { vm.sex = it }
        NumberField(vm.height, { vm.height = it }, stringResource(R.string.height), vm.height.isNotEmpty() && vm.heightError)
        NumberField(vm.weight, { vm.weight = it }, stringResource(R.string.weight), vm.weight.isNotEmpty() && vm.weightError)
    }
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String, isError: Boolean, decimals: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = { new -> if (new.length <= 6 && new.all { it.isDigit() || (decimals && it == '.') }) onChange(new) },
        label = { Text(label) },
        isError = isError,
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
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
        ),
        selected = vm.work,
        onSelect = { vm.work = it },
    )
}

@Composable
fun DietChoices(vm: ProfileViewModel) {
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
}

/** Allergies. "None" is ticked when nothing else is. */
@Composable
fun AllergyChoices(vm: ProfileViewModel) {
    val none: Allergen? = null
    MultiChoice(
        options = listOf(
            none to stringResource(R.string.none),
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
        selected = if (vm.allergens.isEmpty()) setOf(none) else vm.allergens,
        onToggle = { a ->
            vm.allergens = when {
                a == null -> emptySet()
                a in vm.allergens -> vm.allergens - a
                else -> vm.allergens + a
            }
        },
    )
}

/** Two emergency contacts, each in its own white card. */
@Composable
fun ContactsSection(vm: ProfileViewModel) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        vm.contacts.forEachIndexed { i, (name, phone) ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface)
                    .border(2.dp, c.outlineVariant, RoundedCornerShape(24.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.contact_n, i + 1), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                OutlinedTextField(
                    name, { vm.setContact(i, name = it) }, placeholder = { Text(stringResource(R.string.contact_name)) },
                    singleLine = true, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    phone,
                    { new -> if (new.all { it.isDigit() || it in "+ -" }) vm.setContact(i, phone = new) },
                    placeholder = { Text(stringResource(R.string.contact_phone)) },
                    singleLine = true, shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Health conditions as tap choices, plus a box for medicines. */
@Composable
fun HealthSection(vm: ProfileViewModel) {
    val none: HealthItem? = null
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        MultiChoice(
            options = listOf(none to stringResource(R.string.none)) + HealthItem.entries.map { it to stringResource(it.label) },
            selected = vm.healthItems().let { if (it.isEmpty()) setOf(none) else it },
            onToggle = { h -> if (h == null) vm.clearHealth() else vm.toggleHealth(h) },
        )
        OutlinedTextField(
            vm.medicines, { vm.medicines = it }, placeholder = { Text(stringResource(R.string.medicines)) },
            shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun TargetsSummary(vm: ProfileViewModel) {
    val t = vm.targets() ?: return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.target_calories, t.calories.low.roundToInt(), t.calories.high.roundToInt()), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.target_protein, t.proteinG.low.roundToInt(), t.proteinG.high.roundToInt()), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.target_water, t.waterMl.low / 1000, t.waterMl.high / 1000), style = MaterialTheme.typography.bodyLarge)
    }
}
