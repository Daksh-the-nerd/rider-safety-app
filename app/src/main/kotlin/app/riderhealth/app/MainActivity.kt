package app.riderhealth.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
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
import app.riderhealth.health.PainCheckScreen
import app.riderhealth.health.Segmented
import app.riderhealth.health.StretchesScreen
import app.riderhealth.health.TrendsScreen
import app.riderhealth.today.TodayScreen
import app.riderhealth.today.TodayViewModel

private enum class Tab(val label: Int, val icon: ImageVector) {
    TODAY(R.string.tab_today, Icons.Filled.Home),
    FOOD(R.string.tab_food, Icons.Filled.Restaurant),
    DRINKS(R.string.tab_drinks, Icons.Filled.LocalDrink),
    PROGRESS(R.string.tab_progress, Icons.Filled.BarChart),
    BAND(R.string.tab_band, Icons.Filled.Watch),
    PROFILE(R.string.tab_profile, Icons.Filled.Person),
}

class MainActivity : ComponentActivity() {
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

    when {
        profile === LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        profile?.onboardingDone != true -> {
            val vm: ProfileViewModel = viewModel(key = "onboarding") { ProfileViewModel(app.profileRepo) }
            Scaffold { pad -> OnboardingScreen(vm, onDone = {}, modifier = Modifier.padding(pad)) }
        }
        else -> MainTabs(app, profile!!.weightUpdatedAt)
    }
}

/** Marker for "profile not loaded yet", so we don't flash the setup screens. */
private val LOADING = app.riderhealth.data.ProfileEntity(id = -1)

@Composable
private fun MainTabs(app: RiderHealthApp, weightUpdatedAt: Long) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    AskForNotifications()
    val nutritionVm: NutritionViewModel = viewModel { NutritionViewModel(app.profileRepo, app.foodRepo, app.logRepo) }
    val todayVm: TodayViewModel = viewModel { TodayViewModel(app.profileRepo, app.logRepo, app.healthRepo) }
    val monitor = app.monitor
    val effort by monitor.effort.collectAsState()
    val alert by monitor.alert.collectAsState()
    val onBreak by monitor.onBreak.collectAsState()
    // Weekly pain check-in: 0 = closed, 1 = "Any pain?", 2 = stretches.
    var painStep by rememberSaveable { mutableIntStateOf(0) }
    var painAreas by rememberSaveable { mutableStateOf("") }
    val profileVm: ProfileViewModel = viewModel(key = "profile") { ProfileViewModel(app.profileRepo) }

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
            Tab.TODAY -> TodayScreen(todayVm, effort, onLogFood = { tab = Tab.FOOD }, onLogDrink = { tab = Tab.DRINKS }, onPainCheck = { painStep = 1 }, modifier = m)
            Tab.FOOD -> LogFoodScreen(nutritionVm, modifier = m)
            Tab.DRINKS -> DrinksScreen(nutritionVm, modifier = m)
            Tab.PROGRESS -> ProgressScreen(todayVm, app.healthRepo, modifier = m)
            Tab.BAND -> BandScreen(monitor, modifier = m)
            Tab.PROFILE -> ProfileScreen(profileVm, weightUpdatedAt, modifier = m)
        }
    }

    // Full-screen layers on top of the tabs: an alert first, then a break, then the pain check-in.
    val s = monitor.settings
    when {
        alert != null -> FullScreen(if (alert == AlertKind.EXHAUSTION) HealthColors.Amber else HealthColors.HeatRed) {
            AlertScreen(alert!!, s.breakMinutes, s.heatRestMinutes, onStopped = monitor::stoppedForHeat, onStartBreak = { monitor.startBreak() }, onNotNow = monitor::notNow)
        }
        onBreak != null -> FullScreen(MaterialTheme.colorScheme.background) { BreakScreen(onBreak!!, s.timeScale, onEnd = monitor::endBreak) }
        painStep == 1 -> FullScreen(MaterialTheme.colorScheme.background) {
            PainCheckScreen(onClose = { painStep = 0 }, onContinue = { areas ->
                todayVm.savePain(areas)
                painAreas = areas.joinToString(",")
                painStep = if (areas.isEmpty()) 0 else 2
            })
        }
        painStep == 2 -> FullScreen(MaterialTheme.colorScheme.background) {
            StretchesScreen(painAreas.split(',').filter { it.isNotBlank() }.toSet(), onBack = { painStep = 1 }, onDone = { painStep = 0 })
        }
    }
    }
}

@Composable
private fun FullScreen(bg: androidx.compose.ui.graphics.Color, content: @Composable () -> Unit) {
    BackHandler { }
    Box(Modifier.fillMaxSize().background(bg).safeDrawingPadding()) { content() }
}

/** Progress tab: the calendar or the trends, switched at the top. */
@Composable
private fun ProgressScreen(todayVm: TodayViewModel, healthRepo: HealthRepository, modifier: Modifier = Modifier) {
    var trends by rememberSaveable { mutableStateOf(false) }
    val top: @Composable ColumnScope.() -> Unit = {
        Text(stringResource(R.string.tab_progress), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))
        Segmented(listOf(false to stringResource(R.string.calendar), true to stringResource(R.string.trends)), trends, { trends = it })
        Spacer(Modifier.height(12.dp))
    }
    if (!trends) {
        CalendarScreen(todayVm, modifier, top)
    } else {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
            top()
            TrendsScreen(healthRepo)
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
