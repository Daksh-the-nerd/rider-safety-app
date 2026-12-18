pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") // Polar BLE SDK (stage 2)
    }
}

rootProject.name = "RiderHealth"

// Each feature is its own module so it can change without touching the others.
include(":app")              // Starts the app and moves between screens
include(":core")             // Shared design: colours, type, big buttons
include(":health-engine")    // Pure calculations: targets, totals, feedback, score (no Android code)
include(":data")             // Storage on the phone (Room database) and the food list
include(":profile")          // Setup screens and profile editing
include(":nutrition")        // Food and drink logging, meal feedback
include(":today")            // Today screen, daily score and calendar
include(":health")           // Band, effort, heat and break alerts, trends
include(":ridermode")        // Rider mode: shifts, crash detection, SOS, alerts, shade and water map
