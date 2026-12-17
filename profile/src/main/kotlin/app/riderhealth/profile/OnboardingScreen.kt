package app.riderhealth.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.BigOutlinedButton

private const val STEPS = 7

/** First-time setup: one question per screen, big buttons. */
@Composable
fun OnboardingScreen(vm: ProfileViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize().padding(20.dp)) {
        LinearProgressIndicator(progress = { (step + 1f) / STEPS }, modifier = Modifier.padding(bottom = 8.dp))
        Text(stringResource(R.string.step_of, step + 1, STEPS), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val (title, body) = when (step) {
                0 -> R.string.language_title to R.string.welcome_body
                1 -> R.string.about_title to R.string.about_body
                2 -> R.string.work_title to null
                3 -> R.string.food_title to null
                4 -> R.string.contacts_title to R.string.contacts_body
                5 -> R.string.health_title to R.string.health_body
                else -> R.string.done_title to R.string.done_body
            }
            Text(stringResource(title), style = MaterialTheme.typography.headlineLarge)
            body?.let { Spacer(Modifier.height(8.dp)); Text(stringResource(it), style = MaterialTheme.typography.bodyLarge) }
            Spacer(Modifier.height(16.dp))
            when (step) {
                0 -> LanguageSection(vm)
                1 -> AboutSection(vm)
                2 -> WorkSection(vm)
                3 -> FoodPrefsSection(vm)
                4 -> ContactsSection(vm)
                5 -> HealthSection(vm)
                else -> TargetsSummary(vm)
            }
        }
        Spacer(Modifier.height(12.dp))
        val canGoOn = when (step) {
            1 -> vm.aboutValid
            2 -> vm.work != null
            else -> true
        }
        if (step < STEPS - 1) {
            BigButton(stringResource(R.string.next), onClick = { step++ }, enabled = canGoOn)
        } else {
            BigButton(stringResource(R.string.start_using), onClick = { vm.save(markOnboardingDone = true, onSaved = onDone) })
        }
        if (step > 0) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigOutlinedButton(stringResource(R.string.back), onClick = { step-- }, modifier = Modifier.weight(1f))
                if (step == 4 || step == 5) BigOutlinedButton(stringResource(R.string.skip), onClick = { step++ }, modifier = Modifier.weight(1f))
            }
        }
    }
}
