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
    val counterVisible: Boolean = false,
    /** Okuma ekranı: false kaydırmalı liste, true zikirleri tek tek gösterir. */
    val stepMode: Boolean = false
)

/** Tek tek okumada kalınan zikir ve o zikrin kaç kez okunduğu. */
data class StepPosition(val index: Int = 0, val count: Int = 0)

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
            .putBoolean("stepMode", s.stepMode)
            .apply()
    }

    /** Kalınan yer yalnızca aynı gün içinde geçerlidir. */
    fun step(sectionId: Long, day: String): StepPosition {
        val parts = prefs.getString("step_$sectionId", null)?.split('|') ?: return StepPosition()
        if (parts.size != 3 || parts[0] != day) return StepPosition()
        return StepPosition(parts[1].toIntOrNull() ?: 0, parts[2].toIntOrNull() ?: 0)
    }

    fun saveStep(sectionId: Long, day: String, position: StepPosition) {
        prefs.edit().putString("step_$sectionId", "$day|${position.index}|${position.count}").apply()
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
            counterVisible = prefs.getBoolean("counterVisible", d.counterVisible),
            stepMode = prefs.getBoolean("stepMode", d.stepMode)
        )
    }
}
