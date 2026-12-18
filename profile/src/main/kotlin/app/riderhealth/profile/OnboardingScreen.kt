package app.riderhealth.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Female
import androidx.compose.material.icons.rounded.Male
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.BigOutlinedButton
import app.riderhealth.core.ui.ChoiceCard
import app.riderhealth.engine.Sex
import app.riderhealth.engine.WorkType
import kotlin.math.roundToInt

internal enum class Step { LANGUAGE, NAME, AGE, SEX, HEIGHT, WEIGHT, WORK, FOOD, ALLERGIES, CONTACTS, HEALTH, THANKS }

/** Number of steps shown in the progress bar (every step except language and thank you). */
private const val QUESTIONS = 10

/** First-time setup, as in the v2 mock-ups: one question per screen, using the rider's name. */
@Composable
fun OnboardingScreen(vm: ProfileViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) = QuestionFlow(vm, null, onDone, modifier)

/** One question from the profile, opened to change it. Save keeps the change. */
@Composable
internal fun EditQuestionScreen(vm: ProfileViewModel, step: Step, onClose: () -> Unit, modifier: Modifier = Modifier) = QuestionFlow(vm, step, onClose, modifier)

@Composable
private fun QuestionFlow(vm: ProfileViewModel, single: Step?, onFinish: () -> Unit, modifier: Modifier) {
    var stepIndex by rememberSaveable { mutableIntStateOf(single?.ordinal ?: 0) }
    val step = Step.entries[stepIndex]
    // When true, the age, height or weight screen shows a box to type the number in.
    var typing by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(vm.loaded) { if (vm.loaded) vm.fillDefaults() }

    fun field(): Triple<String, (String) -> Unit, Boolean>? = when (step) {
        Step.AGE -> Triple(vm.age, { v: String -> vm.age = v }, false)
        Step.HEIGHT -> Triple(vm.height, { v: String -> vm.height = v }, true)
        Step.WEIGHT -> Triple(vm.weight, { v: String -> vm.weight = v }, true)
        else -> null
    }
    fun typedValid(): Boolean = when (step) {
        Step.AGE -> typed.toIntOrNull()?.let { it in 13..100 } ?: false
        Step.HEIGHT -> typed.toDoubleOrNull()?.let { it in 120.0..230.0 } ?: false
        Step.WEIGHT -> typed.toDoubleOrNull()?.let { it in 30.0..250.0 } ?: false
        else -> true
    }
    fun startTyping() { typed = field()?.first ?: ""; typing = true }
    /** Keeps a typed number if it makes sense. Returns false if it does not. */
    fun finishTyping(): Boolean {
        if (!typing) return true
        if (!typedValid()) return false
        field()?.second?.invoke(typed.trimEnd('.'))
        typing = false
        return true
    }
    fun next() { if (finishTyping()) { stepIndex++ } }
    fun back() { typing = false; if (single != null) onFinish() else if (stepIndex > 0) stepIndex-- }
    BackHandler(enabled = single != null || stepIndex > 0) { back() }
    val name = vm.name.trim()

    val canGoOn = when (step) {
        Step.NAME -> name.isNotEmpty()
        Step.SEX -> vm.sex != null
        Step.WORK -> vm.work != null
        else -> !typing || typedValid()
    }
    val c = MaterialTheme.colorScheme

    Column(modifier.fillMaxSize().background(c.background).imePadding().padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 24.dp)) {
        if (single != null || step != Step.LANGUAGE) TopBar(progress = if (single != null) -1 else stepIndex.coerceAtMost(QUESTIONS), onBack = ::back)
        Column(Modifier.weight(1f).fillMaxWidth()) {
            val title = when (step) {
                Step.LANGUAGE, Step.THANKS -> null
                Step.NAME -> stringResource(R.string.name_title)
                Step.AGE -> stringResource(R.string.age_title, name)
                Step.SEX -> stringResource(R.string.sex_title, name)
                Step.HEIGHT -> stringResource(R.string.height_title, name)
                Step.WEIGHT -> stringResource(R.string.weight_title, name)
                Step.WORK -> stringResource(R.string.work_title, name)
                Step.FOOD -> stringResource(R.string.food_title, name)
                Step.ALLERGIES -> stringResource(R.string.allergies_title, name)
                Step.CONTACTS -> stringResource(R.string.contacts_title)
                Step.HEALTH -> stringResource(R.string.health_title, name)
            }
            title?.let {
                Spacer(Modifier.height(if (single != null) 28.dp else 40.dp))
                Text(it, style = MaterialTheme.typography.displaySmall)
            }
            when (step) {
                Step.LANGUAGE -> if (single != null) Scrolling { Text(stringResource(R.string.language_title), style = MaterialTheme.typography.displaySmall); Spacer(Modifier.height(24.dp)); LanguageGrid(vm) } else LanguageStep(vm)
                Step.NAME -> Scrolling { NameBox(vm.name) { vm.name = it } }
                Step.AGE, Step.HEIGHT -> Centred {
                    if (typing) {
                        TypeValueBox(typed, { typed = it }, unit(step), decimals = step == Step.HEIGHT, error = typed.isNotEmpty() && !typedValid(), onDone = { finishTyping() })
                    } else if (step == Step.AGE) {
                        NumberWheel(13..100, vm.age.toIntOrNull() ?: 25, stringResource(R.string.years), stringResource(R.string.age), { vm.age = it.toString() }, ::startTyping)
                    } else {
                        NumberWheel(120..230, vm.height.toDoubleOrNull()?.roundToInt() ?: 170, "cm", stringResource(R.string.height), { vm.height = it.toString() }, ::startTyping)
                    }
                }
                Step.WEIGHT -> Centred {
                    if (typing) {
                        TypeValueBox(typed, { typed = it }, "kg", decimals = true, error = typed.isNotEmpty() && !typedValid(), onDone = { finishTyping() })
                    } else {
                        WeightDisplay(vm.weight, ::startTyping)
                        Spacer(Modifier.height(36.dp))
                        WeightRuler(30..250, vm.weight.toDoubleOrNull()?.roundToInt() ?: 70) { vm.weight = it.toString() }
                    }
                }
                Step.SEX -> Centred {
                    ChoiceCard(stringResource(R.string.male), Icons.Rounded.Male, vm.sex == Sex.MALE, { vm.sex = Sex.MALE })
                    Spacer(Modifier.height(12.dp))
                    ChoiceCard(stringResource(R.string.female), Icons.Rounded.Female, vm.sex == Sex.FEMALE, { vm.sex = Sex.FEMALE })
                }
                Step.WORK -> Centred {
                    ChoiceCard(stringResource(R.string.work_rider), Icons.Rounded.TwoWheeler, vm.work == WorkType.DELIVERY_RIDER, { vm.work = WorkType.DELIVERY_RIDER })
                    Spacer(Modifier.height(12.dp))
                    ChoiceCard(stringResource(R.string.work_outdoor), Icons.Rounded.WbSunny, vm.work == WorkType.OUTDOOR_WORKER, { vm.work = WorkType.OUTDOOR_WORKER })
                }
                Step.FOOD -> Scrolling { DietChoices(vm) }
                Step.ALLERGIES -> Scrolling { AllergyChoices(vm) }
                Step.CONTACTS -> Scrolling { ContactsSection(vm) }
                Step.HEALTH -> Scrolling { HealthSection(vm) }
                Step.THANKS -> ThanksStep(name)
            }
        }
        Spacer(Modifier.height(16.dp))
        when {
            single != null -> BigButton(stringResource(R.string.save), onClick = { if (finishTyping()) vm.save(markOnboardingDone = false, onSaved = onFinish) }, enabled = canGoOn)
            step == Step.LANGUAGE -> BigButton(stringResource(R.string.start), onClick = ::next)
            step == Step.THANKS -> BigButton(stringResource(R.string.start), onClick = { vm.save(markOnboardingDone = true, onSaved = onFinish) })
            else -> BigButton(stringResource(R.string.continue_), onClick = ::next, enabled = canGoOn)
        }
        if (single == null && (step == Step.CONTACTS || step == Step.HEALTH)) {
            Spacer(Modifier.height(10.dp))
            BigOutlinedButton(stringResource(R.string.skip), onClick = { stepIndex++ })
        }
    }
}

private fun unit(step: Step) = if (step == Step.HEIGHT) "cm" else "years"

@Composable
private fun TopBar(progress: Int, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.surface).clickable(onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = c.onSurface, modifier = Modifier.size(28.dp)) }
        if (progress >= 0) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(QUESTIONS) { i ->
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (i < progress) c.primary else c.outlineVariant))
            }
        }
    }
}

@Composable
private fun Centred(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) { content() }
}

@Composable
private fun Scrolling(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 28.dp)) { content() }
}

@Composable
private fun LanguageStep(vm: ProfileViewModel) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(56.dp))
        Box(Modifier.align(Alignment.CenterHorizontally).size(120.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Favorite, null, tint = c.onSurface, modifier = Modifier.size(64.dp))
            Icon(Icons.Rounded.Eco, null, tint = c.primary, modifier = Modifier.offset(x = 20.dp, y = (-26).dp).size(30.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.language_title), style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
        LanguageGrid(vm)
    }
}

/** The rider's name, typed into a big box. */
@Composable
private fun NameBox(value: String, onChange: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(24.dp)).background(c.surface)
            .border(3.dp, c.primary, RoundedCornerShape(24.dp)).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = value,
            onValueChange = { if (it.length <= 20) onChange(it) },
            singleLine = true,
            textStyle = MaterialTheme.typography.displayMedium.copy(color = c.onSurface, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(c.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Name" },
        )
    }
}

@Composable
private fun ThanksStep(name: String) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(140.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, tint = c.onPrimary, modifier = Modifier.size(56.dp))
            }
        }
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.thank_you, name), textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp))
    }
}
