package com.virdim.zikir.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppTheme(val label: String) { LIGHT("Açık"), SEPIA("Sepya"), DARK("Koyu (AMOLED)") }

data class Settings(
    val theme: AppTheme = AppTheme.LIGHT,
    val arabicSize: Float = 30f,
    val textSize: Float = 17f,
    val lineSpacing: Float = 1.5f,
    val showArabic: Boolean = true,
    val showTransliteration: Boolean = true,
    val showTranslation: Boolean = true,
    val keepScreenOn: Boolean = false,
    val vibrate: Boolean = true,
    val counterVisible: Boolean = false
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        prefs.edit()
            .putString("theme", s.theme.name)
            .putFloat("arabicSize", s.arabicSize)
            .putFloat("textSize", s.textSize)
            .putFloat("lineSpacing", s.lineSpacing)
            .putBoolean("showArabic", s.showArabic)
            .putBoolean("showTransliteration", s.showTransliteration)
            .putBoolean("showTranslation", s.showTranslation)
            .putBoolean("keepScreenOn", s.keepScreenOn)
            .putBoolean("vibrate", s.vibrate)
            .putBoolean("counterVisible", s.counterVisible)
            .apply()
    }

    private fun read(): Settings {
        val d = Settings()
        return Settings(
            theme = AppTheme.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: d.theme,
            arabicSize = prefs.getFloat("arabicSize", d.arabicSize),
            textSize = prefs.getFloat("textSize", d.textSize),
            lineSpacing = prefs.getFloat("lineSpacing", d.lineSpacing),
            showArabic = prefs.getBoolean("showArabic", d.showArabic),
            showTransliteration = prefs.getBoolean("showTransliteration", d.showTransliteration),
            showTranslation = prefs.getBoolean("showTranslation", d.showTranslation),
            keepScreenOn = prefs.getBoolean("keepScreenOn", d.keepScreenOn),
            vibrate = prefs.getBoolean("vibrate", d.vibrate),
            counterVisible = prefs.getBoolean("counterVisible", d.counterVisible)
        )
    }
}
