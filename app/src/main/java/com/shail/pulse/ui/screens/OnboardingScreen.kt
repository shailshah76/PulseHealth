package com.shail.pulse.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shail.pulse.data.ImportRange
import com.shail.pulse.ui.components.ActivityRings
import com.shail.pulse.ui.components.EnterAnimated
import com.shail.pulse.ui.components.IconBadge
import com.shail.pulse.ui.components.ImportPicker
import com.shail.pulse.ui.theme.Pulse

enum class OnboardingMode { CONNECT, INSTALL, UNSUPPORTED }

@Composable
fun OnboardingScreen(
    mode: OnboardingMode,
    onPrimary: () -> Unit,
    onSample: () -> Unit,
    importRange: ImportRange? = null,
    onImportRange: (ImportRange) -> Unit = {},
) {
    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        Backdrop()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            EnterAnimated(0) { BreathingRings(if (mode == OnboardingMode.CONNECT) 150.dp else 190.dp) }
            Spacer(Modifier.height(if (mode == OnboardingMode.CONNECT) 20.dp else 36.dp))
            EnterAnimated(1) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Pulse", style = MaterialTheme.typography.displayLarge, color = Pulse.TextHi)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when (mode) {
                            OnboardingMode.CONNECT -> "Your health, beautifully visualized.\nConnect Health Connect to get started."
                            OnboardingMode.INSTALL -> "Pulse reads your data from Health Connect.\nInstall or update it to continue."
                            OnboardingMode.UNSUPPORTED -> "Health Connect isn't available on this device.\nYou can still explore with sample data."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Pulse.TextMid,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(if (mode == OnboardingMode.CONNECT) 20.dp else 32.dp))
            EnterAnimated(2) {
                // Tighter on the connect screen, which also carries the import range picker.
                Column(verticalArrangement = Arrangement.spacedBy(if (mode == OnboardingMode.CONNECT) 8.dp else 12.dp)) {
                    Feature(Icons.Rounded.Insights, "Activity rings", "Move, steps and exercise at a glance", Pulse.Move)
                    Feature(Icons.Rounded.MonitorHeart, "Heart trends", "Today's heart rate curve and resting HR", Pulse.Heart)
                    Feature(Icons.Rounded.Bedtime, "Sleep stages", "See how deep, light and REM sleep unfold", Pulse.Sleep)
                }
            }
            Spacer(Modifier.weight(1f))
            EnterAnimated(3) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (mode == OnboardingMode.CONNECT && importRange != null) {
                        Text(
                            "IMPORT HISTORY FROM",
                            style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp),
                        )
                        ImportPicker(importRange, onImportRange)
                        Spacer(Modifier.height(14.dp))
                    }
                    if (mode != OnboardingMode.UNSUPPORTED) {
                        GradientButton(
                            if (mode == OnboardingMode.CONNECT) "Connect Health Connect" else "Get Health Connect",
                            onPrimary,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        "Explore with sample data",
                        style = MaterialTheme.typography.labelLarge,
                        color = Pulse.TextMid,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onSample)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Lock, null, tint = Pulse.TextLo, modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Read-only · your data never leaves this phone",
                            style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Backdrop() {
    val t = rememberInfiniteTransition(label = "bg")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    Canvas(Modifier.fillMaxSize()) {
        fun blob(c: Color, x: Float, y: Float, r: Float) = drawCircle(
            Brush.radialGradient(listOf(c.copy(alpha = 0.30f), Color.Transparent), center = Offset(x, y), radius = r),
            radius = r, center = Offset(x, y),
        )
        blob(Pulse.Sleep[0], size.width * (0.1f + 0.2f * drift), size.height * 0.18f, size.width * 0.9f)
        blob(Pulse.Move[0], size.width * (0.95f - 0.15f * drift), size.height * 0.42f, size.width * 0.7f)
        blob(Pulse.Steps[1], size.width * 0.3f, size.height * (0.85f - 0.05f * drift), size.width * 0.8f)
    }
}

@Composable
private fun BreathingRings(size: Dp = 190.dp) {
    val t = rememberInfiniteTransition(label = "breath")
    val scale by t.animateFloat(0.96f, 1.03f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "scale")
    ActivityRings(
        progress = listOf(0.82f, 0.68f, 0.9f),
        gradients = listOf(Pulse.Move, Pulse.Steps, Pulse.Exercise),
        modifier = Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale },
        stroke = 20.dp, gap = 6.dp,
    )
}

@Composable
private fun Feature(icon: ImageVector, title: String, subtitle: String, colors: List<Color>) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Pulse.Surface.copy(alpha = 0.7f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, colors, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid)
        }
    }
}

@Composable
private fun GradientButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(Pulse.Move))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White)
    }
}

@Composable
fun LoadingScreen(failed: Boolean = false, onRetry: () -> Unit = {}) {
    Box(Modifier.fillMaxSize().background(Pulse.Bg), contentAlignment = Alignment.Center) {
        Backdrop()
        Column(Modifier.padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BreathingRings()
            Spacer(Modifier.height(28.dp))
            if (failed) {
                Text("Couldn't read Health Connect", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pulse will keep trying in the background.",
                    style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                GradientButton("Try again", onRetry)
            } else {
                Text("Reading your health history…", style = MaterialTheme.typography.titleMedium, color = Pulse.TextHi)
                Spacer(Modifier.height(6.dp))
                Text("This takes a moment the first time", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo)
            }
        }
    }
}
