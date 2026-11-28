package com.shail.pulse.data

import android.content.Context
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("pulse", Context.MODE_PRIVATE)

    private val _goals = MutableStateFlow(read())
    val goals: StateFlow<Goals> = _goals.asStateFlow()

    private inline fun <reified E : Enum<E>> enumPref(key: String, default: E): E =
        runCatching { enumValueOf<E>(prefs.getString(key, null)!!) }.getOrDefault(default)

    private val _appearance = MutableStateFlow(
        Appearance(
            mode = enumPref("theme", ThemeMode.DARK),
            dynamicColor = prefs.getBoolean("dynamic_color", false),
            darkStyle = enumPref("dark_style", DarkStyle.MIDNIGHT),
            lightStyle = enumPref("light_style", LightStyle.CLOUD),
            accent = enumPref("accent", Accent.TEAL),
        )
    )
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    fun updateAppearance(a: Appearance) {
        prefs.edit()
            .putString("theme", a.mode.name)
            .putBoolean("dynamic_color", a.dynamicColor)
            .putString("dark_style", a.darkStyle.name)
            .putString("light_style", a.lightStyle.name)
            .putString("accent", a.accent.name)
            .apply()
        _appearance.value = a
    }

    private val _profile = MutableStateFlow(
        Profile(
            birthYear = prefs.getInt("birth_year", 0).takeIf { it > 0 },
            sex = prefs.getString("sex", null)?.let { runCatching { Sex.valueOf(it) }.getOrNull() },
            heightCm = prefs.getInt("height_cm", 0).takeIf { it > 0 },
            a1c = prefs.getFloat("a1c", 0f).takeIf { it > 0 }?.toDouble(),
            ldl = prefs.getInt("ldl", 0).takeIf { it > 0 },
            fastingGlucose = prefs.getInt("fasting_glucose", 0).takeIf { it > 0 },
            fastingInsulin = prefs.getFloat("fasting_insulin", 0f).takeIf { it > 0 }?.toDouble(),
            triglycerides = prefs.getInt("triglycerides", 0).takeIf { it > 0 },
            hdl = prefs.getInt("hdl", 0).takeIf { it > 0 },
            labDate = migratedLabDate(),
        )
    )

    /** Labs saved before v1.1 had no date. Date them the day of the upgrade, once, so the date stays put. */
    private fun migratedLabDate(): LocalDate? {
        prefs.getLong("lab_date", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let { return LocalDate.ofEpochDay(it) }
        if (prefs.getFloat("a1c", 0f) <= 0 && prefs.getInt("ldl", 0) <= 0) return null
        return LocalDate.now().also { prefs.edit().putLong("lab_date", it.toEpochDay()).apply() }
    }

    private val _mmol = MutableStateFlow(prefs.getBoolean("lab_mmol", false))
    /** Show and enter glucose and cholesterol in mmol/L instead of mg/dL. */
    val labsInMmol: StateFlow<Boolean> = _mmol.asStateFlow()

    fun setLabsInMmol(v: Boolean) {
        prefs.edit().putBoolean("lab_mmol", v).apply()
        _mmol.value = v
    }
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    fun updateProfile(transform: (Profile) -> Profile) {
        val p = transform(_profile.value)
        prefs.edit()
            .putInt("birth_year", p.birthYear ?: 0)
            .putString("sex", p.sex?.name)
            .putInt("height_cm", p.heightCm ?: 0)
            .putFloat("a1c", p.a1c?.toFloat() ?: 0f)
            .putInt("ldl", p.ldl ?: 0)
            .putInt("fasting_glucose", p.fastingGlucose ?: 0)
            .putFloat("fasting_insulin", p.fastingInsulin?.toFloat() ?: 0f)
            .putInt("triglycerides", p.triglycerides ?: 0)
            .putInt("hdl", p.hdl ?: 0)
            .apply {
                if (p.labDate != null) putLong("lab_date", p.labDate.toEpochDay()) else remove("lab_date")
            }
            .apply()
        _profile.value = p
    }

    private val _import = MutableStateFlow(
        ImportRange(
            preset = runCatching { ImportPreset.valueOf(prefs.getString("import_preset", null)!!) }.getOrDefault(ImportPreset.YEAR),
            customFrom = prefs.getLong("import_from", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay),
        )
    )
    /** How far back Pulse imports from Health Connect. */
    val import: StateFlow<ImportRange> = _import.asStateFlow()

    fun updateImport(r: ImportRange) {
        prefs.edit().putString("import_preset", r.preset.name)
            .apply { if (r.customFrom != null) putLong("import_from", r.customFrom.toEpochDay()) else remove("import_from") }
            .apply()
        _import.value = r
    }

    private val _newTypesSeen = MutableStateFlow(prefs.getBoolean("new_types_v11_seen", false))
    /** Whether the one-time "new data types in 1.1" banner was dismissed or acted on. */
    val newTypesSeen: StateFlow<Boolean> = _newTypesSeen.asStateFlow()

    fun markNewTypesSeen() {
        prefs.edit().putBoolean("new_types_v11_seen", true).apply()
        _newTypesSeen.value = true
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

/** Dark backgrounds to choose from. Midnight is the original look. */
enum class DarkStyle(val label: String) { MIDNIGHT("Midnight"), OLED("Black"), SLATE("Slate") }

/** Light backgrounds to choose from. */
enum class LightStyle(val label: String) { CLOUD("Cloud"), SAND("Sand") }

/** The brand colour used for Recovery, highlights and buttons. Metric colours never change. */
enum class Accent(val label: String) { TEAL("Teal"), BLUE("Blue"), VIOLET("Violet"), ORANGE("Orange"), LIME("Lime") }

/**
 * Dark Midnight with the teal accent is the default. Material You, when on, takes its neutrals and
 * accent from the wallpaper on Android 12+ and overrides the style and accent picked here.
 */
data class Appearance(
    val mode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val darkStyle: DarkStyle = DarkStyle.MIDNIGHT,
    val lightStyle: LightStyle = LightStyle.CLOUD,
    val accent: Accent = Accent.TEAL,
)

enum class ImportPreset(val label: String, val days: Long?) {
    DAYS_30("30 days", 30), DAYS_60("60 days", 60), YEAR("1 year", 365), CUSTOM("Custom", null),
}

/** The first day to import. A custom date wins when the preset is [ImportPreset.CUSTOM]. */
data class ImportRange(val preset: ImportPreset = ImportPreset.YEAR, val customFrom: LocalDate? = null) {
    fun start(today: LocalDate): LocalDate = when {
        preset == ImportPreset.CUSTOM && customFrom != null -> minOf(customFrom, today)
        else -> today.minusDays((preset.days ?: 365) - 1)
    }
}
