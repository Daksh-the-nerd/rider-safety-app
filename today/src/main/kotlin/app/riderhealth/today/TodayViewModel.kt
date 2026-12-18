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
import android.content.SharedPreferences
import app.riderhealth.engine.Badge
import app.riderhealth.engine.BadgeInputs
import app.riderhealth.engine.BadgeRules
import app.riderhealth.engine.DayHealth
import app.riderhealth.engine.GoalProgress
import app.riderhealth.engine.Streak
import app.riderhealth.engine.WeekSummary
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.first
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
private val HISTORY_START: LocalDate = LocalDate.of(2024, 1, 1)
private const val KEY_WEEK = "week_shown"
private const val KEY_BADGES = "badges_at_week"

class TodayViewModel(
    profileRepo: ProfileRepository,
    private val logRepo: LogRepository,
    private val healthRepo: HealthRepository,
    /** Times "I have stopped" was tapped on a heat alert (for the Cool head badge). */
    private val heatStops: StateFlow<Int>,
    private val prefs: SharedPreferences,
) : ViewModel() {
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

    val score: StateFlow<DailyScoreResult?> = combine(targets, summary, todayHealth) { t, s, h ->
        t?.let { DailyScore.calculate(it, s, h?.safeShare, h?.breaksShare) }
    }.stateIn(viewModelScope, started, null)

    val name: StateFlow<String> = profile.map { it?.name?.trim().orEmpty() }.stateIn(viewModelScope, started, "")

    /** Today's three goals: food, water, breaks. */
    val goals: StateFlow<GoalProgress?> = combine(targets, summary, todayHealth) { t, s, h -> t?.let { GoalProgress.of(it, s, h) } }
        .stateIn(viewModelScope, started, null)

    private val history = todayKeyFlow().flatMapLatest { key ->
        val today = LocalDate.parse(key)
        combine(logRepo.summariesBetween(HISTORY_START, today), healthRepo.daysBetween(HISTORY_START.toString(), key)) { logs, health -> logs to health }
    }

    val streak: StateFlow<Int> = history.map { (logs, _) ->
        Streak.current(logs.filterValues { it.hasData }.keys.map(LocalDate::parse).toSet(), LocalDate.now())
    }.stateIn(viewModelScope, started, 0)

    val badges: StateFlow<Set<Badge>> = combine(history, targets, heatStops) { (logs, health), t, stops ->
        if (t == null) return@combine emptySet()
        val days = logs.filterValues { it.hasData }
        val allDone = (days.keys + health.keys).filter { k ->
            GoalProgress.of(t, logs[k] ?: DaySummary(emptyList(), emptyList()), health[k]).allDone
        }.groupingBy { YearMonth.from(LocalDate.parse(it)) }.eachCount()
        BadgeRules.earned(
            BadgeInputs(
                loggedDays = days.keys.map(LocalDate::parse).toSet(),
                waterGoalDays = days.values.count { it.waterMl >= t.waterMl.low },
                proteinGoalDays = days.values.count { it.nutrients.proteinG >= t.proteinG.low },
                breaksTaken = health.values.sumOf { it.breaksTaken },
                meals = days.values.sumOf { it.meals.size },
                heatStops = stops,
                allDoneDaysByMonth = allDone,
            ),
        )
    }.stateIn(viewModelScope, started, emptySet())

    /** True for a moment when every goal of the day has just been reached. */
    val allDoneNow = MutableStateFlow(false)

    /** The weekly summary to show, or null. */
    val week = MutableStateFlow<WeekSummary?>(null)

    init {
        viewModelScope.launch {
            var before: Boolean? = null
            goals.collect { g ->
                val done = g?.allDone ?: return@collect
                if (before == false && done) allDoneNow.value = true
                before = done
            }
        }
        // Once a week, on the first visit from Monday, sum up last week.
        viewModelScope.launch {
            val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            if (prefs.getString(KEY_WEEK, null) == monday.toString()) return@launch
            val w = weekSummary(monday.minusDays(7))
            if (w.daysLogged > 0) week.value = w
        }
    }

    /** Last week's summary from [from] (a Monday) to the Sunday after it. */
    suspend fun weekSummary(from: LocalDate): WeekSummary {
        val to = from.plusDays(6)
        val t = targets.first { it != null }!!
        val logs = logRepo.summariesBetween(from, to).first()
        val health = healthRepo.daysBetween(from.toString(), to.toString()).first()
        val keys = logs.keys + health.keys
        val scores = keys.associateWith { k ->
            val h = health[k]
            DailyScore.calculate(t, logs[k] ?: DaySummary(emptyList(), emptyList()), h?.safeShare, h?.breaksShare).score
        }
        val best = scores.filterValues { it != null }.maxByOrNull { it.value!! }
        val nowBadges = badges.first().size
        return WeekSummary(
            bestDay = best?.key?.let(LocalDate::parse),
            bestScore = best?.value,
            daysLogged = keys.size,
            waterDays = logs.values.count { it.waterMl >= t.waterMl.low },
            breaks = health.values.sumOf { it.breaksTaken },
            newBadges = (nowBadges - prefs.getInt(KEY_BADGES, 0)).coerceAtLeast(0),
        )
    }

    fun closeWeek() {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        prefs.edit().putString(KEY_WEEK, monday.toString()).putInt(KEY_BADGES, badges.value.size).apply()
        week.value = null
    }

    /** For tests: show the weekly summary for the last 7 days now. */
    fun showWeekForTest() = viewModelScope.launch { week.value = weekSummary(LocalDate.now().minusDays(7)) }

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
