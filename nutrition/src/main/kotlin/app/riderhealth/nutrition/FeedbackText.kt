package app.riderhealth.nutrition

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.riderhealth.engine.Feedback
import app.riderhealth.engine.ProteinFood

/** Turns feedback codes into sentences in the app's language. */
@Composable
fun feedbackText(f: Feedback): String = when (f) {
    is Feedback.KcalLeft -> stringResource(R.string.fb_kcal_left, f.kcalLeft)
    Feedback.OnTarget -> stringResource(R.string.fb_on_target)
    Feedback.AboveRange -> stringResource(R.string.fb_above)
    is Feedback.LowProtein -> {
        val names = f.suggestions.map { proteinName(it) }
        val list = when (names.size) {
            0 -> ""
            1 -> names[0]
            else -> names.dropLast(1).joinToString(", ") + " " + stringResource(R.string.or) + " " + names.last()
        }
        stringResource(R.string.fb_low_protein, list.replaceFirstChar { it.uppercase() })
    }
    is Feedback.HighSugar -> stringResource(R.string.fb_high_sugar, f.sugarG)
    is Feedback.HighCaffeine -> stringResource(R.string.fb_high_caffeine, f.caffeineMg)
}

@Composable
fun proteinName(p: ProteinFood): String = stringResource(
    when (p) {
        ProteinFood.DAL -> R.string.pf_dal
        ProteinFood.CHICKPEAS -> R.string.pf_chickpeas
        ProteinFood.EGGS -> R.string.pf_eggs
        ProteinFood.CHICKEN -> R.string.pf_chicken
        ProteinFood.FISH -> R.string.pf_fish
        ProteinFood.YOGHURT -> R.string.pf_yoghurt
        ProteinFood.PANEER -> R.string.pf_paneer
        ProteinFood.LABNEH -> R.string.pf_labneh
        ProteinFood.MILK -> R.string.pf_milk
        ProteinFood.PEANUTS -> R.string.pf_peanuts
        ProteinFood.LENTIL_SOUP -> R.string.pf_lentil_soup
        ProteinFood.BEANS -> R.string.pf_beans
    },
)
