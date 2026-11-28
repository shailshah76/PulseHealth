package com.shail.pulse.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.Accent
import com.shail.pulse.data.Appearance
import com.shail.pulse.data.DarkStyle
import com.shail.pulse.data.LightStyle
import com.shail.pulse.data.Metric
import com.shail.pulse.data.ThemeMode

/** Every colour Pulse draws with. Swapped as a whole when the appearance changes. */
@Immutable
data class PulsePalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceHi: Color,
    val stroke: Color,
    val textHi: Color,
    val textMid: Color,
    val textLo: Color,
    /** Base for faint tracks, grid lines and hairlines: white on dark, black on light. */
    val ink: Color,
    /** Light surfaces need slightly stronger tracks to read as clearly as on dark. */
    val inkBoost: Float,
    /** Recessed tile inside a card. */
    val well: Color,
    /** Text and icons placed on the brand ([rest]) gradient. */
    val onAccent: Color,
    val move: List<Color>,
    val steps: List<Color>,
    val exercise: List<Color>,
    val heart: List<Color>,
    val sleep: List<Color>,
    val weight: List<Color>,
    val oxygen: List<Color>,
    val distance: List<Color>,
    val rest: List<Color>,
    val hrv: List<Color>,
    val stageAwake: Color,
    val stageRem: Color,
    val stageLight: Color,
    val stageDeep: Color,
    val scoreTop: List<Color>,
    val scoreGood: List<Color>,
    val scoreFair: List<Color>,
    val scorePoor: List<Color>,
)

/** The original look and the default: WHOOP-style near-black canvas with neon accents. */
val DarkPalette = PulsePalette(
    isDark = true,
    bg = Color(0xFF05070C),
    surface = Color(0xFF10141D),
    surfaceHi = Color(0xFF181D29),
    stroke = Color(0x12FFFFFF),
    textHi = Color(0xFFF4F6FB),
    textMid = Color(0xFF9AA3B8),
    textLo = Color(0xFF5E6780),
    ink = Color.White,
    inkBoost = 1f,
    well = Color(0x40000000),
    onAccent = Color(0xFF05070C),
    move = listOf(Color(0xFFFF3D6E), Color(0xFFFF9F45)),
    steps = listOf(Color(0xFF2EE59D), Color(0xFF14C8D4)),
    exercise = listOf(Color(0xFF4FC3F7), Color(0xFF6C63FF)),
    heart = listOf(Color(0xFFFF4D6D), Color(0xFFFF8FA3)),
    sleep = listOf(Color(0xFF7C5CFF), Color(0xFFC084FC)),
    weight = listOf(Color(0xFFFFC857), Color(0xFFFF8A3D)),
    oxygen = listOf(Color(0xFF38BDF8), Color(0xFF22D3EE)),
    distance = listOf(Color(0xFFA3E635), Color(0xFF2EE59D)),
    rest = listOf(Color(0xFF2EE5C0), Color(0xFF4F9DFF)),
    hrv = listOf(Color(0xFF34D3B4), Color(0xFF7DD3FC)),
    stageAwake = Color(0xFFFF8A65),
    stageRem = Color(0xFF4FC3F7),
    stageLight = Color(0xFF8B7CFF),
    stageDeep = Color(0xFF5B3FD9),
    scoreTop = listOf(Color(0xFF2EE59D), Color(0xFF14C8D4)),
    scoreGood = listOf(Color(0xFF9BE15D), Color(0xFF2EE59D)),
    scoreFair = listOf(Color(0xFFFFC857), Color(0xFFFF9F45)),
    scorePoor = listOf(Color(0xFFFF6B6B), Color(0xFFFF3D6E)),
)

/** Same hues, deepened so text and thin strokes keep their contrast on a light canvas. */
val LightPalette = PulsePalette(
    isDark = false,
    bg = Color(0xFFF2F3F7),
    surface = Color(0xFFFFFFFF),
    surfaceHi = Color(0xFFF4F5F8),
    stroke = Color(0x14000000),
    textHi = Color(0xFF0C111D),
    textMid = Color(0xFF4A5468),
    textLo = Color(0xFF8790A3),
    ink = Color.Black,
    inkBoost = 1.15f,
    well = Color(0xB3FFFFFF),
    onAccent = Color.White,
    move = listOf(Color(0xFFE8264F), Color(0xFFF2761B)),
    steps = listOf(Color(0xFF0E9F68), Color(0xFF0A96A8)),
    exercise = listOf(Color(0xFF1C7FD6), Color(0xFF5B4FE0)),
    heart = listOf(Color(0xFFE02F4E), Color(0xFFEE6683)),
    sleep = listOf(Color(0xFF6743EE), Color(0xFFA14FF0)),
    weight = listOf(Color(0xFFD69200), Color(0xFFEA7224)),
    oxygen = listOf(Color(0xFF0B95D3), Color(0xFF07A8C2)),
    distance = listOf(Color(0xFF5E9A0C), Color(0xFF0E9F68)),
    rest = listOf(Color(0xFF0BA88F), Color(0xFF2F74E8)),
    hrv = listOf(Color(0xFF119C82), Color(0xFF2B95D6)),
    stageAwake = Color(0xFFF26B3A),
    stageRem = Color(0xFF1FA6E6),
    stageLight = Color(0xFF7B69F2),
    stageDeep = Color(0xFF4A2FC4),
    scoreTop = listOf(Color(0xFF0E9F68), Color(0xFF0A96A8)),
    scoreGood = listOf(Color(0xFF5DAA2A), Color(0xFF0E9F68)),
    scoreFair = listOf(Color(0xFFD69200), Color(0xFFEA7224)),
    scorePoor = listOf(Color(0xFFE5484D), Color(0xFFE8264F)),
)

/** Pure black for OLED screens: saves battery and makes the neon accents pop. */
val OledPalette = DarkPalette.copy(
    bg = Color(0xFF000000),
    surface = Color(0xFF0B0C10),
    surfaceHi = Color(0xFF15171D),
    stroke = Color(0x14FFFFFF),
    well = Color(0x66000000),
    onAccent = Color(0xFF000000),
)

/** A softer navy-slate dark. */
val SlatePalette = DarkPalette.copy(
    bg = Color(0xFF0E1320),
    surface = Color(0xFF161D2D),
    surfaceHi = Color(0xFF202839),
    stroke = Color(0x17FFFFFF),
    textMid = Color(0xFFA3ADC2),
    textLo = Color(0xFF6A7591),
    onAccent = Color(0xFF0E1320),
)

/** A warm paper-toned light. */
val SandPalette = LightPalette.copy(
    bg = Color(0xFFF4EFE6),
    surface = Color(0xFFFFFCF6),
    surfaceHi = Color(0xFFF2ECE1),
    stroke = Color(0x16000000),
    textHi = Color(0xFF1E1A15),
    textMid = Color(0xFF5B5247),
    textLo = Color(0xFF948A7C),
    well = Color(0xB3FFFCF6),
)

fun palette(dark: Boolean, a: Appearance): PulsePalette {
    val base = if (dark) when (a.darkStyle) {
        DarkStyle.MIDNIGHT -> DarkPalette
        DarkStyle.OLED -> OledPalette
        DarkStyle.SLATE -> SlatePalette
    } else when (a.lightStyle) {
        LightStyle.CLOUD -> LightPalette
        LightStyle.SAND -> SandPalette
    }
    return base.withAccent(a.accent)
}

/** The accent pair for [a], deepened on light backgrounds so text and strokes keep their contrast. */
fun accentColors(a: Accent, dark: Boolean): List<Color> = when (a) {
    Accent.TEAL -> if (dark) DarkPalette.rest else LightPalette.rest
    Accent.BLUE -> if (dark) listOf(Color(0xFF4F9DFF), Color(0xFF38BDF8)) else listOf(Color(0xFF2F74E8), Color(0xFF0B95D3))
    Accent.VIOLET -> if (dark) listOf(Color(0xFF9D8BFF), Color(0xFFC084FC)) else listOf(Color(0xFF6743EE), Color(0xFFA14FF0))
    Accent.ORANGE -> if (dark) listOf(Color(0xFFFF9F45), Color(0xFFFF6B6B)) else listOf(Color(0xFFE2620F), Color(0xFFE5484D))
    Accent.LIME -> if (dark) listOf(Color(0xFFB6F04A), Color(0xFF2EE59D)) else listOf(Color(0xFF4E8A0A), Color(0xFF0E9F68))
}

fun PulsePalette.withAccent(a: Accent) = copy(rest = accentColors(a, isDark))

/**
 * Material You: neutrals and the brand accent come from the wallpaper-based [ColorScheme], while
 * metric colours keep their identity (sleep stays purple, strain stays blue) so charts stay readable.
 */
fun PulsePalette.withDynamic(cs: ColorScheme) = copy(
    bg = cs.surface,
    surface = cs.surfaceContainer,
    surfaceHi = cs.surfaceContainerHighest,
    stroke = cs.outlineVariant.copy(alpha = 0.45f),
    textHi = cs.onSurface,
    textMid = cs.onSurfaceVariant,
    textLo = cs.outline,
    well = cs.surfaceContainerLow.copy(alpha = 0.8f),
    rest = listOf(cs.primary, cs.tertiary),
    onAccent = cs.onPrimary,
)

object Pulse {
    /**
     * The active palette. Backed by snapshot state, so composables and Canvas draw blocks that read
     * any token below update automatically when the appearance changes.
     */
    var palette by mutableStateOf(DarkPalette)
        internal set

    val isDark get() = palette.isDark
    val Bg get() = palette.bg
    val Surface get() = palette.surface
    val SurfaceHi get() = palette.surfaceHi
    val Stroke get() = palette.stroke
    val TextHi get() = palette.textHi
    val TextMid get() = palette.textMid
    val TextLo get() = palette.textLo
    val Well get() = palette.well
    val OnAccent get() = palette.onAccent

    /** A faint neutral for tracks and grid lines at [alpha] (as tuned for the dark theme). */
    fun ink(alpha: Float) = palette.ink.copy(alpha = (alpha * palette.inkBoost).coerceAtMost(1f))

    val Move get() = palette.move
    val Steps get() = palette.steps
    val Exercise get() = palette.exercise
    val Heart get() = palette.heart
    val Sleep get() = palette.sleep
    val Weight get() = palette.weight
    val Oxygen get() = palette.oxygen
    val Distance get() = palette.distance

    val StageAwake get() = palette.stageAwake
    val StageRem get() = palette.stageRem
    val StageLight get() = palette.stageLight
    val StageDeep get() = palette.stageDeep

    val Rest get() = palette.rest
    val Hrv get() = palette.hrv

    fun metric(m: Metric): List<Color> = when (m) {
        Metric.REST_SCORE -> Rest
        Metric.STRAIN -> Exercise
        Metric.HEALTH_AGE -> Rest
        Metric.VO2_MAX -> Steps
        Metric.SLEEP_SCORE, Metric.SLEEP -> Sleep
        Metric.STEPS -> Steps
        Metric.ACTIVE_KCAL -> Move
        Metric.EXERCISE -> Exercise
        Metric.DISTANCE -> Distance
        Metric.RESTING_HR, Metric.AVG_HR -> Heart
        Metric.HRV -> Hrv
        Metric.WEIGHT, Metric.BODY_FAT, Metric.LEAN_MASS -> Weight
        Metric.TOTAL_KCAL, Metric.BMR -> Move
        Metric.BP_SYSTOLIC, Metric.BP_DIASTOLIC -> Heart
        Metric.SPO2, Metric.RESP_RATE -> Oxygen
        Metric.SKIN_TEMP -> Move
        Metric.GLUCOSE, Metric.FASTING_GLUCOSE, Metric.GLUCOSE_TIR -> Distance
    }

    /** Red -> amber -> green as a score rises. */
    fun score(score: Int): List<Color> = when {
        score >= 85 -> palette.scoreTop
        score >= 70 -> palette.scoreGood
        score >= 55 -> palette.scoreFair
        else -> palette.scorePoor
    }
}

private val Display = FontFamily.SansSerif

/** Tall, condensed numerals for dials and big values, the signature of WHOOP's type. */
val Numeric = FontFamily(
    androidx.compose.ui.text.font.Typeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD))
)

private val PulseTypography = Typography(
    displayLarge = TextStyle(fontFamily = Numeric, fontWeight = FontWeight.Bold, fontSize = 44.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.6).sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp),
)

@Composable
fun PulseTheme(appearance: Appearance = Appearance(), content: @Composable () -> Unit) {
    val dark = when (appearance.mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val dynamic = appearance.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val base = palette(dark, appearance)
    val scheme = when {
        dynamic && dark -> dynamicDarkColorScheme(context)
        dynamic -> dynamicLightColorScheme(context)
        else -> null
    }
    val palette = remember(base, scheme) { if (scheme != null) base.withDynamic(scheme) else base }
    // Set before any child reads a token, so this composition already draws with the new palette.
    if (Pulse.palette != palette) Pulse.palette = palette

    val colors = scheme ?: if (dark) {
        darkColorScheme(
            primary = palette.rest[0], background = palette.bg, surface = palette.surface,
            onBackground = palette.textHi, onSurface = palette.textHi, onSurfaceVariant = palette.textMid,
        )
    } else {
        lightColorScheme(
            primary = palette.rest[0], background = palette.bg, surface = palette.surface,
            onBackground = palette.textHi, onSurface = palette.textHi, onSurfaceVariant = palette.textMid,
        )
    }
    MaterialTheme(colorScheme = colors, typography = PulseTypography, content = content)
}
