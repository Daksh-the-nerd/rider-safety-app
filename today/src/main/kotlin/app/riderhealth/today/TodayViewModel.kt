package app.riderhealth.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.riderhealth.data.FoodLogEntity
import app.riderhealth.data.HealthRepository
import app.riderhealth.data.LogRepository
import app.riderhealth.data.ProfileEntity
import app.riderhealth.data.ProfileRepository
import app.riderhealth.data.toBodyProfile
import app.riderhealth.engine.DailyScore
import app.riderhealth.engine.DailyScoreResult
import app.riderhealth.engine.DailyTargets
import app.riderhealth.engine.DayHealth
import app.riderhealth.engine.DayHealthCalc
import app.riderhealth.engine.DaySummary
import app.riderhealth.engine.TargetCalculator
import app.riderhealth.nutrition.todayKeyFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(profileRepo: ProfileRepository, private val logRepo: LogRepository, private val healthRepo: HealthRepository) : ViewModel() {
    private val started = SharingStarted.WhileSubscribed(5_000)

    val profile: StateFlow<ProfileEntity?> = profileRepo.profile.stateIn(viewModelScope, started, null)

    /**
     * Targets use today's profile for every day shown. When the band arrives (stage 2),
     * each day will keep its own calories burned.
     */
    val targets: StateFlow<DailyTargets?> = profile.map { p ->
        p?.let { runCatching { TargetCalculator.calculate(it.toBodyProfile()) }.getOrNull() }
    }.stateIn(viewModelScope, started, null)

    val summary: StateFlow<DaySummary> = todayKeyFlow().flatMapLatest { logRepo.daySummary(it) }
        .stateIn(viewModelScope, started, DaySummary(emptyList(), emptyList()))

    val meals: StateFlow<List<FoodLogEntity>> = todayKeyFlow().flatMapLatest { logRepo.foodsOn(it) }
        .stateIn(viewModelScope, started, emptyList())

    /** Band totals for today and the 7 days before (resting heart rate, recovery, breaks). */
    private val recentHealth: StateFlow<Map<String, DayHealth>> = todayKeyFlow().flatMapLatest { key ->
        val today = LocalDate.parse(key)
        healthRepo.daysBetween(today.minusDays(7).toString(), key)
    }.stateIn(viewModelScope, started, emptyMap())

    val todayHealth: StateFlow<DayHealth?> = combine(todayKeyFlow(), recentHealth) { key, m -> m[key] }
        .stateIn(viewModelScope, started, null)

    /** True when this morning's recovery is well below the rider's own recent mornings. */
    val tired: StateFlow<Boolean> = combine(todayKeyFlow(), recentHealth) { key, m ->
        val earlier = m.filterKeys { it < key }.toSortedMap().values.mapNotNull { it.morningHrv }
        DayHealthCalc.tired(m[key]?.morningHrv, earlier)
    }.stateIn(viewModelScope, started, false)

    /** The weekly pain check-in is due when the last one was 7 or more days ago. */
    val painDue: StateFlow<Boolean> = healthRepo.lastPainCheck.map { last ->
        last == null || System.currentTimeMillis() - last.atMs >= 7L * 24 * 3600 * 1000
    }.stateIn(viewModelScope, started, false)

    fun savePain(areas: Set<String>) = viewModelScope.launch { healthRepo.savePain(areas, System.currentTimeMillis()) }

    val score: StateFlow<DailyScoreResult?> = combine(targets, summary, todayHealth) { t, s, h ->
        t?.let { DailyScore.calculate(it, s, h?.safeShare, h?.breaksShare) }
    }.stateIn(viewModelScope, started, null)

    fun delete(entry: FoodLogEntity) = viewModelScope.launch { logRepo.deleteFood(entry.id) }
    fun changePortions(entry: FoodLogEntity, portions: Double) = viewModelScope.launch { logRepo.changePortions(entry, portions) }

    // Calendar
    val month = MutableStateFlow(YearMonth.now())

    /** Score for every day of the shown month that has data. */
    val monthScores: StateFlow<Map<LocalDate, DailyScoreResult>> = month.flatMapLatest { ym ->
        combine(
            logRepo.summariesBetween(ym.atDay(1), ym.atEndOfMonth()),
            healthRepo.daysBetween(ym.atDay(1).toString(), ym.atEndOfMonth().toString()),
            targets,
        ) { byDay, health, t ->
            if (t == null) return@combine emptyMap()
            (byDay.keys + health.keys).associate { key ->
                val h = health[key]
                LocalDate.parse(key) to DailyScore.calculate(t, byDay[key] ?: DaySummary(emptyList(), emptyList()), h?.safeShare, h?.breaksShare)
            }
        }
    }.stateIn(viewModelScope, started, emptyMap())

    fun summaryFor(date: LocalDate) = logRepo.daySummary(date.toString())
    fun mealsFor(date: LocalDate) = logRepo.foodsOn(date.toString())
    fun drinksFor(date: LocalDate) = logRepo.drinksOn(date.toString())
}
