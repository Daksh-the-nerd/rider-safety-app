package app.riderhealth.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.riderhealth.data.ProfileEntity
import app.riderhealth.data.ProfileRepository
import app.riderhealth.data.allergenSet
import app.riderhealth.data.dietSet
import app.riderhealth.data.toCsv
import app.riderhealth.engine.Allergen
import app.riderhealth.engine.BodyProfile
import app.riderhealth.engine.DailyTargets
import app.riderhealth.engine.Diet
import app.riderhealth.engine.Sex
import app.riderhealth.engine.TargetCalculator
import app.riderhealth.engine.WorkType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The form behind the setup screens and the profile screen. */
class ProfileViewModel(private val repo: ProfileRepository) : ViewModel() {
    var language by mutableStateOf("en")
    var name by mutableStateOf("")
    var age by mutableStateOf("")
    var sex by mutableStateOf<Sex?>(null)
    var height by mutableStateOf("")
    var weight by mutableStateOf("")
    var work by mutableStateOf<WorkType?>(null)
    var diets by mutableStateOf<Set<Diet>>(emptySet())
    var allergens by mutableStateOf<Set<Allergen>>(emptySet())
    var contacts by mutableStateOf(List(2) { "" to "" })
    var conditions by mutableStateOf("")
    var medicines by mutableStateOf("")
    var pastHeatIllness by mutableStateOf(false)
    var loaded by mutableStateOf(false)
        private set
    private var original: ProfileEntity? = null

    init {
        viewModelScope.launch {
            repo.get()?.let { p ->
                original = p
                language = p.language; name = p.name; age = p.ageYears.toString()
                sex = Sex.valueOf(p.sex); height = trim(p.heightCm); weight = trim(p.weightKg)
                work = WorkType.valueOf(p.workType); diets = p.dietSet(); allergens = p.allergenSet()
                conditions = p.conditions; medicines = p.medicines; pastHeatIllness = p.pastHeatIllness
            }
            val saved = repo.contacts.first()
            contacts = List(2) { i -> saved.getOrNull(i)?.let { it.name to it.phone } ?: ("" to "") }
            loaded = true
        }
    }

    private fun trim(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

    val ageError get() = age.toIntOrNull()?.let { it !in 13..100 } ?: true
    val heightError get() = height.toDoubleOrNull()?.let { it !in 120.0..230.0 } ?: true
    val weightError get() = weight.toDoubleOrNull()?.let { it !in 30.0..250.0 } ?: true
    val aboutValid get() = !ageError && !heightError && !weightError && sex != null

    /** The body profile, or null while the form is incomplete. */
    fun bodyProfile(): BodyProfile? = if (aboutValid && work != null)
        BodyProfile(age.toInt(), sex!!, height.toDouble(), weight.toDouble(), work!!) else null

    fun targets(): DailyTargets? = bodyProfile()?.let { TargetCalculator.calculate(it) }

    fun save(markOnboardingDone: Boolean, onSaved: () -> Unit = {}) {
        val body = bodyProfile() ?: return
        viewModelScope.launch {
            val weightChanged = original?.weightKg != body.weightKg
            repo.save(
                ProfileEntity(
                    name = name.trim(), language = language, ageYears = body.ageYears, sex = body.sex.name,
                    heightCm = body.heightCm, weightKg = body.weightKg, workType = body.workType.name,
                    diets = diets.toCsv(), allergens = allergens.toCsv(),
                    conditions = conditions.trim(), medicines = medicines.trim(), pastHeatIllness = pastHeatIllness,
                    onboardingDone = markOnboardingDone || (original?.onboardingDone ?: false),
                    weightUpdatedAt = if (weightChanged) System.currentTimeMillis() else original?.weightUpdatedAt ?: System.currentTimeMillis(),
                ),
            )
            repo.saveContacts(contacts)
            original = repo.get()
            onSaved()
        }
    }

    /** Sensible starting numbers for the wheels, so nobody starts from zero. */
    fun fillDefaults() {
        if (age.isEmpty()) age = "25"
        if (height.isEmpty()) height = "170"
        if (weight.isEmpty()) weight = "70"
    }

    /** Health conditions are saved as a short list of codes, for example "DIABETES,ASTHMA". */
    fun healthItems(): Set<HealthItem> =
        conditions.split(',').mapNotNull { code -> HealthItem.entries.find { it.name == code.trim() } }.toSet() +
            (if (pastHeatIllness) setOf(HealthItem.FAINTED_IN_HEAT) else emptySet())

    fun toggleHealth(item: HealthItem) {
        val now = healthItems().let { if (item in it) it - item else it + item }
        pastHeatIllness = HealthItem.FAINTED_IN_HEAT in now
        conditions = (now - HealthItem.FAINTED_IN_HEAT).joinToString(",") { it.name }
    }

    fun clearHealth() { conditions = ""; pastHeatIllness = false }

    fun setContact(i: Int, name: String? = null, phone: String? = null) {
        contacts = contacts.mapIndexed { j, c -> if (j == i) (name ?: c.first) to (phone ?: c.second) else c }
    }
}

enum class HealthItem(val label: Int) {
    DIABETES(R.string.cond_diabetes),
    HIGH_BLOOD_PRESSURE(R.string.cond_high_bp),
    HEART_PROBLEM(R.string.cond_heart),
    ASTHMA(R.string.cond_asthma),
    FAINTED_IN_HEAT(R.string.past_heat),
}
