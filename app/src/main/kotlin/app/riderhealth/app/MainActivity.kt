package app.riderhealth.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import app.riderhealth.core.AppLanguage
import app.riderhealth.data.FoodNames
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import app.riderhealth.core.ui.AppTheme
import app.riderhealth.nutrition.DrinksScreen
import app.riderhealth.nutrition.LogFoodScreen
import app.riderhealth.nutrition.NutritionViewModel
import app.riderhealth.profile.OnboardingScreen
import app.riderhealth.profile.ProfileScreen
import app.riderhealth.profile.ProfileViewModel
import app.riderhealth.today.CalendarScreen
import app.riderhealth.today.AllDoneScreen
import app.riderhealth.today.BadgesGrid
import app.riderhealth.today.WeekScreen
import app.riderhealth.nutrition.CelebrationSheet
import app.riderhealth.engine.Badge
import app.riderhealth.engine.DrinkKind
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.dp
import app.riderhealth.data.HealthRepository
import app.riderhealth.engine.AlertKind
import app.riderhealth.health.AlertScreen
import app.riderhealth.health.BandScreen
import app.riderhealth.health.BreakScreen
import app.riderhealth.health.HealthColors
import app.riderhealth.health.Segmented
import app.riderhealth.health.TrendsScreen
import app.riderhealth.today.TodayScreen
import app.riderhealth.today.TodayViewModel
import app.riderhealth.ridermode.AlertedScreen
import app.riderhealth.ridermode.CountdownScreen
import app.riderhealth.ridermode.MapScreen
import app.riderhealth.ridermode.OnShiftScreen
import app.riderhealth.ridermode.SafetyLogScreen
import app.riderhealth.ridermode.SafetyUi
import app.riderhealth.ridermode.ShiftDoneScreen
import app.riderhealth.ridermode.SosRed
import app.riderhealth.ridermode.StartShiftCard
import app.riderhealth.engine.EffortLevel
import android.content.pm.ApplicationInfo
import app.riderhealth.health.R as HealthR

private enum class Tab(val label: Int, val icon: ImageVector) {
    TODAY(R.string.tab_today, Icons.Filled.Home),
    FOOD(R.string.tab_food, Icons.Filled.Restaurant),
    DRINKS(R.string.tab_drinks, Icons.Filled.LocalDrink),
    PROGRESS(R.string.tab_progress, Icons.Filled.BarChart),
    BAND(R.string.tab_band, Icons.Filled.Watch),
    PROFILE(R.string.tab_profile, Icons.Filled.Person),
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as RiderHealthApp
        setContent { AppTheme { AppRoot(app) } }
    }
}

@Composable
private fun AppRoot(app: RiderHealthApp) {
    // Start loading the food list straight away.
    LaunchedEffect(Unit) { app.foodRepo.ensureSeeded() }
    val profile by app.profileRepo.profile.collectAsState(initial = LOADING)
    val activity = LocalContext.current.findActivity()

    when {
        profile === LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        profile?.onboardingDone != true -> {
            val vm: ProfileViewModel = viewModel(key = "onboarding") { ProfileViewModel(app.profileRepo) }
            // Picking a language in setup switches the app to it straight away.
            LaunchedEffect(vm) { snapshotFlow { vm.language }.collect { code -> activity?.let { AppLanguage.apply(it, code) { c -> FoodNames.lang = c } } } }
            Scaffold { pad -> OnboardingScreen(vm, onDone = {}, modifier = Modifier.padding(pad)) }
        }
        else -> {
            val code = profile!!.language
            LaunchedEffect(code) { activity?.let { AppLanguage.apply(it, code) { c -> FoodNames.lang = c } } }
            MainTabs(app, profile!!.weightUpdatedAt)
        }
    }
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Marker for "profile not loaded yet", so we don't flash the setup screens. */
private val LOADING = app.riderhealth.data.ProfileEntity(id = -1)

@Composable
private fun MainTabs(app: RiderHealthApp, weightUpdatedAt: Long) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    AskForNotifications()
    val nutritionVm: NutritionViewModel = viewModel { NutritionViewModel(app.profileRepo, app.foodRepo, app.logRepo) }
    val todayVm: TodayViewModel = viewModel {
        TodayViewModel(app.profileRepo, app.logRepo, app.healthRepo, app.monitor.heatStops, app.getSharedPreferences("engage", android.content.Context.MODE_PRIVATE))
    }
    val monitor = app.monitor
    val effort by monitor.effort.collectAsState()
    val alert by monitor.alert.collectAsState()
    val onBreak by monitor.onBreak.collectAsState()
    val name by todayVm.name.collectAsState()
    val streak by todayVm.streak.collectAsState()
    val badges by todayVm.badges.collectAsState()
    val usual by nutritionVm.usual.collectAsState()
    val celebration by nutritionVm.celebration.collectAsState()
    val allDone by todayVm.allDoneNow.collectAsState()
    val week by todayVm.week.collectAsState()
    val profileVm: ProfileViewModel = viewModel(key = "profile") { ProfileViewModel(app.profileRepo) }
    val shifts = app.shifts
    val shift by shifts.shift.collectAsState()
    val safetyUi by shifts.ui.collectAsState()
    val shiftDone by shifts.done.collectAsState()
    val summary by todayVm.summary.collectAsState()
    val todayHealth by todayVm.todayHealth.collectAsState()
    var showMap by rememberSaveable { mutableStateOf(false) }
    var showLog by rememberSaveable { mutableStateOf(false) }
    val debug = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    // Start shift asks Android for location, texts and notices, then starts either way.
    val askThenStart = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { shifts.startShift() }
    val startShift = {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.SEND_SMS)
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        runCatching { askThenStart.launch(perms.toTypedArray()) }.onFailure { shifts.startShift() }
        Unit
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(stringResource(t.label), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) },
                    )
                }
            }
        },
    ) { pad ->
        val m = Modifier.padding(pad)
        when (tab) {
            Tab.TODAY -> if (shift != null) {
                OnShiftScreen(
                    name, shift!!, debug,
                    onSos = shifts::sos, onMap = { showMap = true }, onEnd = shifts::endShift, onPretendCrash = shifts::pretendCrash,
                    onWater = { nutritionVm.logDrink(DrinkKind.WATER) },
                    onChai = { nutritionVm.logDrink(DrinkKind.TEA_WITH_SUGAR) },
                    onMeal = { tab = Tab.FOOD },
                    modifier = m,
                )
            } else TodayScreen(
                todayVm, effort, usual,
                onWater = { nutritionVm.logDrink(DrinkKind.WATER) },
                onChai = { nutritionVm.logDrink(DrinkKind.TEA_WITH_SUGAR) },
                onMeal = { tab = Tab.FOOD },
                onUsual = { nutritionVm.logFood(it, 1.0) },
                modifier = m,
                top = { StartShiftCard(startShift); Spacer(Modifier.height(16.dp)) },
            )
            Tab.FOOD -> LogFoodScreen(nutritionVm, name, modifier = m)
            Tab.DRINKS -> DrinksScreen(nutritionVm, modifier = m)
            Tab.PROGRESS -> ProgressScreen(todayVm, app.healthRepo, name, badges, modifier = m)
            Tab.BAND -> BandScreen(monitor, name, modifier = m)
            Tab.PROFILE -> if (showLog) {
                BackHandler { showLog = false }
                val shiftList by app.safetyRepo.shifts.collectAsState(initial = emptyList())
                val events by app.safetyRepo.events.collectAsState(initial = emptyList())
                var number by rememberSaveable { mutableStateOf(shifts.testNumber) }
                SafetyLogScreen(name, shiftList, events, number, { number = it; shifts.testNumber = it }, onBack = { showLog = false }, modifier = m)
            } else ProfileScreen(profileVm, weightUpdatedAt, streak, badges.size, modifier = m, onSafetyLog = { showLog = true })
        }
    }

    celebration?.let { CelebrationSheet(it) { nutritionVm.celebration.value = null } }

    // Full-screen layers on top of the tabs: an alert first, then a break, then the happy screens.
    val s = monitor.settings
    when {
        safetyUi is SafetyUi.Countdown -> FullScreen(SosRed) {
            CountdownScreen(name, (safetyUi as SafetyUi.Countdown).secondsLeft, shifts.settings.countdownSeconds, onOk = shifts::imOk, onHelp = shifts::getHelpNow)
        }
        safetyUi is SafetyUi.Alerted -> FullScreen(MaterialTheme.colorScheme.background) { AlertedScreen(safetyUi as SafetyUi.Alerted, onSafe = shifts::safeNow) }
        shiftDone != null -> FullScreen(MaterialTheme.colorScheme.background) {
            val level = when (effort.level) {
                EffortLevel.EASY -> HealthR.string.hl_effort_easy
                EffortLevel.HARD -> HealthR.string.hl_effort_hard
                EffortLevel.TOO_HARD -> HealthR.string.hl_effort_too_hard
                EffortLevel.NO_BAND -> HealthR.string.hl_effort_no_band
            }
            ShiftDoneScreen(name, shiftDone!!, todayHealth?.breaksTaken ?: 0, summary.waterMl / 1000.0, stringResource(level), onDone = shifts::closeDone)
        }
        showMap && shift != null -> FullScreen(MaterialTheme.colorScheme.background) {
            BackHandler { showMap = false }
            MapScreen(shift!!.lat, shift!!.lon, onBack = { showMap = false }, showMap = !isRobolectric(), testBuild = debug)
        }
        alert != null -> FullScreen(if (alert == AlertKind.EXHAUSTION) HealthColors.Amber else HealthColors.HeatRed) {
            AlertScreen(alert!!, name, s.breakMinutes, s.heatRestMinutes, onStopped = monitor::stoppedForHeat, onStartBreak = { monitor.startBreak() }, onNotNow = monitor::notNow)
        }
        onBreak != null -> FullScreen(MaterialTheme.colorScheme.background) { BreakScreen(onBreak!!, s.timeScale, onEnd = monitor::endBreak) }
        allDone -> FullScreen(MaterialTheme.colorScheme.primary) { AllDoneScreen(name, streak) { todayVm.allDoneNow.value = false } }
        week != null -> FullScreen(MaterialTheme.colorScheme.background) { WeekScreen(name, week!!, onClose = todayVm::closeWeek) }
    }
    }
}

private fun isRobolectric() = Build.FINGERPRINT == "robolectric"

@Composable
private fun FullScreen(bg: androidx.compose.ui.graphics.Color, content: @Composable () -> Unit) {
    BackHandler { }
    Box(Modifier.fillMaxSize().background(bg).safeDrawingPadding()) { content() }
}

/** Progress tab: the calendar or the trends, switched at the top. */
@Composable
private fun ProgressScreen(todayVm: TodayViewModel, healthRepo: HealthRepository, name: String, badges: Set<Badge>, modifier: Modifier = Modifier) {
    var part by rememberSaveable { mutableIntStateOf(0) }
    val top: @Composable ColumnScope.() -> Unit = {
        Text(stringResource(R.string.progress_title, name), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))
        Segmented(listOf(0 to stringResource(R.string.calendar), 1 to stringResource(R.string.trends), 2 to stringResource(R.string.badges)), part, { part = it })
        Spacer(Modifier.height(12.dp))
    }
    if (part == 0) {
        CalendarScreen(todayVm, modifier, top)
    } else {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
            top()
            if (part == 1) TrendsScreen(healthRepo) else BadgesGrid(badges)
        }
    }
}

/** On Android 13 and newer, ask once for permission to show meal reminders. */
@Composable
private fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < 33) return
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(asked) {
        if (!asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
