package app.riderhealth.core

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The app's language (en, hi, ur, ar), chosen in setup or Profile. It is applied to every screen by wrapping
 * the activity's context, so Android picks the right translations and lays Urdu and Arabic out right to left.
 */
object AppLanguage {
    private const val PREFS = "app_language"
    val CODES = listOf("en", "hi", "ur", "ar")

    fun get(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("code", null)?.takeIf { it in CODES } ?: "en"

    /** A context that uses the saved language. Call from attachBaseContext. */
    fun wrap(base: Context): Context {
        val locale = Locale(get(base))
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /** Switches language now: saves it and redraws the screen. Returns false if it was already in use. */
    @Suppress("DEPRECATION")
    fun apply(activity: Activity, code: String, onChanged: (String) -> Unit = {}): Boolean {
        if (code !in CODES || code == get(activity)) return false
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("code", code).commit()
        // The app context is used for notices; give it the new language too.
        val app = activity.applicationContext
        val locale = Locale(code)
        Locale.setDefault(locale)
        val config = Configuration(app.resources.configuration).apply { setLocale(locale); setLayoutDirection(locale) }
        app.resources.updateConfiguration(config, app.resources.displayMetrics)
        onChanged(code)
        activity.recreate()
        return true
    }
}
