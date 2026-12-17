package app.riderhealth.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.riderhealth.core.ui.BigButton
import app.riderhealth.core.ui.InfoCard
import app.riderhealth.core.ui.SectionTitle

/** The profile, all on one page, editable at any time. */
@Composable
fun ProfileScreen(vm: ProfileViewModel, weightUpdatedAt: Long, modifier: Modifier = Modifier) {
    var savedNote by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(stringResource(R.string.profile_title), style = MaterialTheme.typography.headlineLarge)
        val monthMs = 30L * 24 * 3600 * 1000
        if (weightUpdatedAt > 0 && System.currentTimeMillis() - weightUpdatedAt > monthMs) {
            Spacer(Modifier.height(12.dp))
            InfoCard { Text(stringResource(R.string.weight_reminder), style = MaterialTheme.typography.bodyLarge) }
        }
        SectionTitle(stringResource(R.string.about_title)); AboutSection(vm)
        vm.bodyProfile()?.let {
            Text(stringResource(R.string.bmi, it.bmi), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.bmi_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionTitle(stringResource(R.string.done_body)); TargetsSummary(vm)
        SectionTitle(stringResource(R.string.work_title)); WorkSection(vm)
        SectionTitle(stringResource(R.string.food_title)); FoodPrefsSection(vm)
        SectionTitle(stringResource(R.string.contacts_title)); ContactsSection(vm)
        SectionTitle(stringResource(R.string.health_title)); HealthSection(vm)
        SectionTitle(stringResource(R.string.language_title)); LanguageSection(vm)
        Spacer(Modifier.height(20.dp))
        BigButton(
            if (savedNote) stringResource(R.string.saved) else stringResource(R.string.save),
            onClick = { vm.save(markOnboardingDone = false) { savedNote = true } },
            enabled = vm.bodyProfile() != null,
        )
        Spacer(Modifier.height(24.dp))
    }
}
