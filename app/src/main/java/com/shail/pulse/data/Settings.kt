package com.shail.pulse.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("pulse", Context.MODE_PRIVATE)

    private val _goals = MutableStateFlow(read())
    val goals: StateFlow<Goals> = _goals.asStateFlow()

    private val _appearance = MutableStateFlow(
        Appearance(
            mode = runCatching { ThemeMode.valueOf(prefs.getString("theme", null)!!) }.getOrDefault(ThemeMode.DARK),
            dynamicColor = prefs.getBoolean("dynamic_color", false),
        )
    )
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    fun updateAppearance(a: Appearance) {
        prefs.edit().putString("theme", a.mode.name).putBoolean("dynamic_color", a.dynamicColor).apply()
        _appearance.value = a
    }

    private val _profile = MutableStateFlow(
        Profile(
            birthYear = prefs.getInt("birth_year", 0).takeIf { it > 0 },
            sex = prefs.getString("sex", null)?.let { runCatching { Sex.valueOf(it) }.getOrNull() },
            heightCm = prefs.getInt("height_cm", 0).takeIf { it > 0 },
            a1c = prefs.getFloat("a1c", 0f).takeIf { it > 0 }?.toDouble(),
            ldl = prefs.getInt("ldl", 0).takeIf { it > 0 },
        )
    )
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    fun updateProfile(transform: (Profile) -> Profile) {
        val p = transform(_profile.value)
        prefs.edit()
            .putInt("birth_year", p.birthYear ?: 0)
            .putString("sex", p.sex?.name)
            .putInt("height_cm", p.heightCm ?: 0)
            .putFloat("a1c", p.a1c?.toFloat() ?: 0f)
            .putInt("ldl", p.ldl ?: 0)
            .apply()
        _profile.value = p
    }

    var sampleMode: Boolean
        get() = prefs.getBoolean("sample", false)
        set(v) = prefs.edit().putBoolean("sample", v).apply()

    fun update(transform: (Goals) -> Goals) {
        val g = transform(_goals.value)
        prefs.edit()
            .putInt("steps", g.steps)
            .putInt("kcal", g.activeKcal)
            .putInt("exercise", g.exerciseMin)
            .putFloat("sleep", g.sleepHours.toFloat())
            .apply()
        _goals.value = g
    }

    private fun read() = Goals(
        steps = prefs.getInt("steps", 10_000),
        activeKcal = prefs.getInt("kcal", 500),
        exerciseMin = prefs.getInt("exercise", 30),
        sleepHours = prefs.getFloat("sleep", 8f).toDouble(),
    )
}

enum class ThemeMode(val label: String) { DARK("Dark"), LIGHT("Light"), SYSTEM("System") }

/** Dark with Pulse colours is the default; Material You swaps in wallpaper-based colours on Android 12+. */
data class Appearance(val mode: ThemeMode = ThemeMode.DARK, val dynamicColor: Boolean = false)
