package com.shail.pulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Hiking
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shail.pulse.data.Metric
import com.shail.pulse.data.WorkoutKind
import com.shail.pulse.ui.theme.Pulse

/** AHA blood pressure categories. */
fun bpCategory(sys: Double, dia: Double): Pair<String, Color> = when {
    sys > 180 || dia > 120 -> "Crisis · get care now" to Pulse.score(20)[0]
    sys >= 140 || dia >= 90 -> "High · stage 2" to Pulse.score(30)[0]
    sys >= 130 || dia >= 80 -> "High · stage 1" to Pulse.score(45)[0]
    sys >= 120 -> "Elevated" to Pulse.score(60)[0]
    else -> "Normal" to Pulse.score(90)[0]
}

fun metricIcon(m: Metric): ImageVector = when (m) {
    Metric.REST_SCORE -> Icons.Rounded.Spa
    Metric.STRAIN -> Icons.Rounded.Bolt
    Metric.HEALTH_AGE -> Icons.Rounded.HourglassBottom
    Metric.VO2_MAX -> Icons.Rounded.Air
    Metric.SLEEP_SCORE -> Icons.Rounded.NightsStay
    Metric.SLEEP -> Icons.Rounded.Bedtime
    Metric.STEPS -> Icons.AutoMirrored.Rounded.DirectionsWalk
    Metric.ACTIVE_KCAL -> Icons.Rounded.LocalFireDepartment
    Metric.EXERCISE -> Icons.Rounded.Timer
    Metric.DISTANCE -> Icons.Rounded.Route
    Metric.RESTING_HR -> Icons.Rounded.Favorite
    Metric.HRV -> Icons.Rounded.Waves
    Metric.AVG_HR -> Icons.Rounded.MonitorHeart
    Metric.WEIGHT -> Icons.Rounded.MonitorWeight
    Metric.TOTAL_KCAL -> Icons.Rounded.Whatshot
    Metric.BMR -> Icons.Rounded.BatteryChargingFull
    Metric.BP_SYSTOLIC, Metric.BP_DIASTOLIC -> Icons.Rounded.Speed
    Metric.SPO2 -> Icons.Rounded.WaterDrop
    Metric.RESP_RATE -> Icons.Rounded.Air
    Metric.SKIN_TEMP -> Icons.Rounded.Thermostat
    Metric.BODY_FAT -> Icons.Rounded.PieChart
    Metric.LEAN_MASS -> Icons.Rounded.FitnessCenter
    Metric.GLUCOSE, Metric.FASTING_GLUCOSE -> Icons.Rounded.Bloodtype
    Metric.GLUCOSE_TIR -> Icons.Rounded.TrackChanges
}

fun workoutIcon(k: WorkoutKind): ImageVector = when (k) {
    WorkoutKind.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
    WorkoutKind.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
    WorkoutKind.RIDE -> Icons.Rounded.DirectionsBike
    WorkoutKind.SWIM -> Icons.Rounded.Pool
    WorkoutKind.STRENGTH -> Icons.Rounded.FitnessCenter
    WorkoutKind.YOGA -> Icons.Rounded.SelfImprovement
    WorkoutKind.HIKE -> Icons.Rounded.Hiking
    WorkoutKind.HIIT -> Icons.Rounded.LocalFireDepartment
    WorkoutKind.OTHER -> Icons.Rounded.Bolt
}

fun workoutColors(k: WorkoutKind) = when (k) {
    WorkoutKind.RUN, WorkoutKind.HIIT -> Pulse.Move
    WorkoutKind.WALK, WorkoutKind.HIKE -> Pulse.Steps
    WorkoutKind.RIDE, WorkoutKind.SWIM -> Pulse.Exercise
    WorkoutKind.STRENGTH -> Pulse.Weight
    WorkoutKind.YOGA -> Pulse.Sleep
    WorkoutKind.OTHER -> Pulse.Oxygen
}

@Composable
fun AmbientGlow(color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(420.dp)
            .background(
                Brush.radialGradient(
                    listOf(color.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(0f, 0f),
                    radius = 900f,
                )
            )
    )
}

@Composable
fun StatusBarScrim() {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Pulse.Bg, Pulse.Bg.copy(alpha = 0.85f), Color.Transparent)))
            .statusBarsPadding()
            .padding(bottom = 18.dp)
    )
}

@Composable
fun CircleIconButton(icon: ImageVector, enabled: Boolean = true, size: Dp = 40.dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.3f)
            .clip(CircleShape)
            .background(Pulse.SurfaceHi)
            .border(1.dp, Pulse.Stroke, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Pulse.TextHi, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun Pill(text: String, color: Color, onClick: (() -> Unit)? = null) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Pulse.TextLo,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
fun EmptyHint(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Pulse.TextLo)
}
