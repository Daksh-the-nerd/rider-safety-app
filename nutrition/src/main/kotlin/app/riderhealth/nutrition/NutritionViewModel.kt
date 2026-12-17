package app.riderhealth.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.riderhealth.data.DateKeys
import app.riderhealth.data.FoodEntity
import app.riderhealth.data.FoodRepository
import app.riderhealth.data.FoodRules
import app.riderhealth.data.LogRepository
import app.riderhealth.data.MealSlot
import app.riderhealth.data.ProfileRepository
import app.riderhealth.data.preferences
import app.riderhealth.data.toBodyProfile
import app.riderhealth.engine.DailyTargets
import app.riderhealth.engine.DrinkKind
import app.riderhealth.engine.Feedback
import app.riderhealth.engine.FeedbackEngine
import app.riderhealth.engine.FoodPreferences
import app.riderhealth.engine.TargetCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Today's date, rechecked every minute so the app rolls over at midnight. */
fun todayKeyFlow() = flow {
    while (true) {
        emit(DateKeys.today())
        delay(60_000)
    }
}.distinctUntilChanged()

@OptIn(ExperimentalCoroutinesApi::class)
class NutritionViewModel(
    private val profileRepo: ProfileRepository,
    private val foodRepo: FoodRepository,
    private val logRepo: LogRepository,
) : ViewModel() {
    private val started = SharingStarted.WhileSubscribed(5_000)

    val preferences: StateFlow<FoodPreferences> =
        profileRepo.profile.map { it?.preferences() ?: FoodPreferences() }.stateIn(viewModelScope, started, FoodPreferences())

    private val targets: StateFlow<DailyTargets?> =
        profileRepo.profile.map { p -> p?.let { runCatching { TargetCalculator.calculate(it.toBodyProfile()) }.getOrNull() } }
            .stateIn(viewModelScope, started, null)

    val query = MutableStateFlow("")

    val results: StateFlow<List<FoodEntity>> =
        combine(foodRepo.allFoods, query, preferences) { foods, q, prefs -> FoodRules.search(foods, q, prefs) }
            .stateIn(viewModelScope, started, emptyList())

    val favourites: StateFlow<List<FoodEntity>> =
        foodRepo.allFoods.map { all -> all.filter { it.isFavourite } }.stateIn(viewModelScope, started, emptyList())

    val recents: StateFlow<List<FoodEntity>> =
        combine(logRepo.recentFoodIds(), foodRepo.allFoods) { ids, all ->
            val byId = all.associateBy { it.id }
            ids.mapNotNull { byId[it] }
        }.stateIn(viewModelScope, started, emptyList())

    val todayDrinks = todayKeyFlow().flatMapLatest { logRepo.drinksOn(it) }.stateIn(viewModelScope, started, emptyList())
    val todaySummary = todayKeyFlow().flatMapLatest { logRepo.daySummary(it) }
        .stateIn(viewModelScope, started, app.riderhealth.engine.DaySummary(emptyList(), emptyList()))
    val waterTarget: StateFlow<Double?> = targets.map { it?.waterMl?.low }.stateIn(viewModelScope, started, null)

    /** How many foods were eaten at each meal time yesterday (for the repeat buttons). */
    val yesterdayCounts = MutableStateFlow<Map<MealSlot, Int>>(emptyMap())

    /** Feedback to show after logging, or null when nothing to show. */
    val feedback = MutableStateFlow<List<Feedback>?>(null)

    /** A short confirmation such as "Added 3 foods from yesterday". */
    val toast = MutableStateFlow<Int?>(null)

    init {
        viewModelScope.launch { foodRepo.ensureSeeded() }
        refreshYesterday()
    }

    private fun refreshYesterday() = viewModelScope.launch {
        yesterdayCounts.value = MealSlot.entries.associateWith { logRepo.yesterdaySlotCount(it) }
    }

    fun logFood(food: FoodEntity, portions: Double) = viewModelScope.launch {
        logRepo.logFood(food, portions)
        showFeedback()
    }

    fun logDrink(kind: DrinkKind) = viewModelScope.launch {
        logRepo.logDrink(kind)
        showFeedback(onlyNotes = true)
    }

    fun deleteDrink(id: Long) = viewModelScope.launch { logRepo.deleteDrink(id) }

    fun repeatYesterday(slot: MealSlot) = viewModelScope.launch {
        val n = logRepo.repeatYesterday(slot)
        toast.value = n
        if (n > 0) showFeedback()
    }

    fun toggleFavourite(food: FoodEntity) = viewModelScope.launch { foodRepo.setFavourite(food.id, !food.isFavourite) }

    fun addCustomFood(name: String, portion: String, kcal: Double, protein: Double, carbs: Double, fat: Double, portions: Double) =
        viewModelScope.launch {
            val food = foodRepo.addCustom(name, portion, kcal, protein, carbs, fat)
            logRepo.logFood(food, portions)
            showFeedback()
        }

    /**
     * Works out what to say after something is logged.
     * For drinks, only the sugar and caffeine notes are shown, to keep it short.
     */
    private suspend fun showFeedback(onlyNotes: Boolean = false) {
        // Read the profile directly, so feedback works even before any screen has loaded the targets.
        val profile = profileRepo.get() ?: return
        val t = runCatching { TargetCalculator.calculate(profile.toBodyProfile()) }.getOrNull() ?: return
        val day = logRepo.daySummaryNow(DateKeys.today())
        val all = FeedbackEngine.afterLogging(t, day, profile.preferences(), LocalTime.now().hour)
        val shown = if (onlyNotes) all.filter { it is Feedback.HighSugar || it is Feedback.HighCaffeine } else all
        feedback.value = shown.ifEmpty { null }
    }
}
