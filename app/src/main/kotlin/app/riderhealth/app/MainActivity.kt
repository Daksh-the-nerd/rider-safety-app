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
import app.riderhealth.today.TodayScreen
import app.riderhealth.today.TodayViewModel

private enum class Tab(val label: Int, val icon: ImageVector) {
    TODAY(R.string.tab_today, Icons.Filled.Home),
    FOOD(R.string.tab_food, Icons.Filled.Restaurant),
    DRINKS(R.string.tab_drinks, Icons.Filled.LocalDrink),
    CALENDAR(R.string.tab_calendar, Icons.Filled.CalendarMonth),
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
    val todayVm: TodayViewModel = viewModel { TodayViewModel(app.profileRepo, app.logRepo) }
    val profileVm: ProfileViewModel = viewModel(key = "profile") { ProfileViewModel(app.profileRepo) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
    ) { pad ->
        val m = Modifier.padding(pad)
        when (tab) {
            Tab.TODAY -> TodayScreen(todayVm, onLogFood = { tab = Tab.FOOD }, onLogDrink = { tab = Tab.DRINKS }, modifier = m)
            Tab.FOOD -> LogFoodScreen(nutritionVm, modifier = m)
            Tab.DRINKS -> DrinksScreen(nutritionVm, modifier = m)
            Tab.CALENDAR -> CalendarScreen(todayVm, modifier = m)
            Tab.PROFILE -> ProfileScreen(profileVm, weightUpdatedAt, modifier = m)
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
