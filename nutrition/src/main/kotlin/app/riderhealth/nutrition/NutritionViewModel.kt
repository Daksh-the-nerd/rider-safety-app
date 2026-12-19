package app.riderhealth.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.riderhealth.data.DateKeys
import app.riderhealth.data.FoodEntity
import app.riderhealth.data.SpokenFoodParser
import app.riderhealth.data.SpokenItem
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

/** A short, happy pop-up after logging something. */
sealed class Celebration {
    /** The water goal was reached with this drink. */
    data class WaterDone(val litres: Double) : Celebration()
    /** A meal was logged. [note] is a tip (for example low on protein) or null for "Good meal". */
    data class Meal(val note: Feedback?, val proteinG: Double) : Celebration()
    /** A drink with a sugar or caffeine note. */
    data class Note(val note: Feedback) : Celebration()
}

/** Everyday foods shown under "Popular" before anything is searched. */
val PopularFoodIds = listOf(
    "chicken_biryani", "chicken_shawarma", "dal", "roti", "paratha", "chicken_curry", "chicken_mandi",
    "egg_curry", "omelette", "falafel_wrap", "rice_plate", "chicken_tikka", "banana",
)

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

    /** Foods that fit this rider's preferences, most popular first. */
    val popular: StateFlow<List<FoodEntity>> = combine(foodRepo.allFoods, preferences) { all, prefs ->
        val byId = all.associateBy { it.id }
        PopularFoodIds.mapNotNull { byId[it] }.filter { FoodRules.fit(it, prefs).isGood }
    }.stateIn(viewModelScope, started, emptyList())

    /** The rider's two usual foods: favourites, then most recent, then popular ones. */
    val usual: StateFlow<List<FoodEntity>> = combine(favourites, recents, popular) { f, r, p ->
        (f + r + p).distinctBy { it.id }.take(2)
    }.stateIn(viewModelScope, started, emptyList())

    val allFoods: StateFlow<List<FoodEntity>> = foodRepo.allFoods.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private var parser: Pair<Int, SpokenFoodParser>? = null

    /** Foods and drinks in what the rider said, in any of the four languages. */
    fun understand(text: String): List<SpokenItem> {
        val foods = allFoods.value
        val p = parser?.takeIf { it.first == foods.size }?.second ?: SpokenFoodParser(foods, foodRepo.names).also { parser = foods.size to it }
        return p.parse(text)
    }

    /** Logs everything the rider confirmed after speaking or taking a photo. */
    fun logAll(items: List<SpokenItem>) = viewModelScope.launch {
        for (it in items) {
            if (it.portions <= 0) continue
            it.food?.let { f -> logFood(f, it.portions).join() }
            it.drink?.let { d -> repeat(maxOf(1, Math.round(it.portions).toInt())) { logDrink(DrinkKind.valueOf(d)).join() } }
        }
    }

    /** The pop-up to show after logging, or null. */
    val celebration = MutableStateFlow<Celebration?>(null)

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
        celebrateMeal(food.proteinG * portions)
    }

    fun logDrink(kind: DrinkKind) = viewModelScope.launch {
        val before = logRepo.daySummaryNow(DateKeys.today()).waterMl
        logRepo.logDrink(kind)
        val profile = profileRepo.get() ?: return@launch
        val t = runCatching { TargetCalculator.calculate(profile.toBodyProfile()) }.getOrNull() ?: return@launch
        val day = logRepo.daySummaryNow(DateKeys.today())
        val goal = t.waterMl.low
        val notes = FeedbackEngine.afterLogging(t, day, profile.preferences(), LocalTime.now().hour)
            .filter { it is Feedback.HighSugar || it is Feedback.HighCaffeine }
        celebration.value = when {
            before < goal && day.waterMl >= goal -> Celebration.WaterDone(day.waterMl / 1000)
            notes.isNotEmpty() && kind != DrinkKind.WATER -> Celebration.Note(notes.first())
            else -> null
        }
    }

    private suspend fun celebrateMeal(proteinG: Double) {
        val profile = profileRepo.get() ?: return
        val t = runCatching { TargetCalculator.calculate(profile.toBodyProfile()) }.getOrNull() ?: return
        val day = logRepo.daySummaryNow(DateKeys.today())
        val all = FeedbackEngine.afterLogging(t, day, profile.preferences(), LocalTime.now().hour)
        // A tip worth acting on takes the place of "Good meal".
        val tip = all.firstOrNull { it !is Feedback.KcalLeft && it !is Feedback.OnTarget }
        celebration.value = Celebration.Meal(tip, proteinG)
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
            celebrateMeal(protein * portions)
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
