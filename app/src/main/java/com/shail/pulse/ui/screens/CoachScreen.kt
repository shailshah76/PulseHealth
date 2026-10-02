package com.shail.pulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.coach.Brief
import com.shail.pulse.coach.ChatMessage
import com.shail.pulse.coach.ModelStatus
import com.shail.pulse.data.History
import com.shail.pulse.data.Metric
import com.shail.pulse.data.Scores
import com.shail.pulse.ui.components.GlassCard
import com.shail.pulse.ui.components.IconBadge
import com.shail.pulse.ui.components.ThinProgress
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse
import java.time.LocalDate

private val Suggestions = listOf(
    "How hard should I train today?",
    "Why is my recovery where it is?",
    "How can I sleep better tonight?",
    "How can I lower my Health Age?",
    "Plan my training week",
    "What's my HRV telling me?",
    "Is my resting heart rate normal for me?",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachScreen(
    h: History,
    status: ModelStatus,
    brief: Brief,
    messages: List<ChatMessage>,
    busy: Boolean,
    bottomInset: Dp,
    pendingQuestion: String?,
    onConsumePending: () -> Unit,
    onAsk: (String) -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
) {
    val list = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(pendingQuestion) {
        if (pendingQuestion != null) {
            onAsk(pendingQuestion)
            onConsumePending()
        }
    }
    // Follow the conversation as replies stream in.
    val tail = messages.lastOrNull()
    LaunchedEffect(messages.size, tail?.text?.length) {
        if (messages.isNotEmpty()) list.animateScrollToItem(list.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
    }

    val imeOpen = WindowInsets.isImeVisible
    Box(Modifier.fillMaxSize().background(Pulse.Bg)) {
        AmbientGlow(Pulse.Rest[0])
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 130.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(Modifier.statusBarsPadding()) }
            item { CoachHeader(status, canClear = messages.isNotEmpty(), onClear) }
            if (status is ModelStatus.Downloading || status is ModelStatus.Unavailable) item { ModelCard(status, onRetry) }
            item { BriefCard(h, brief) }
            if (messages.isEmpty()) {
                item { Text("TRY ASKING", style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) }
                items(Suggestions.take(4)) { q -> SuggestionRow(q, enabled = !busy) { onAsk(q) } }
            }
            items(messages, key = { it.id }) { m -> Bubble(m) }
        }
        StatusBarScrim()

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .then(if (imeOpen) Modifier.imePadding() else Modifier.padding(bottom = bottomInset))
                .background(Brush.verticalGradient(listOf(Color.Transparent, Pulse.Bg, Pulse.Bg)))
                .padding(top = 18.dp, bottom = 8.dp)
        ) {
            AnimatedVisibility(messages.isNotEmpty() && !busy, enter = fadeIn(), exit = fadeOut()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    items(Suggestions.filter { s -> messages.none { it.fromUser && it.text == s } }) { q ->
                        Pill(q, Pulse.Rest[0], onClick = { onAsk(q) })
                    }
                }
            }
            InputBar(
                value = input,
                onValue = { input = it },
                busy = busy,
                onSend = {
                    onAsk(input)
                    input = ""
                },
                onStop = onStop,
            )
        }
    }
}

@Composable
private fun CoachHeader(status: ModelStatus, canClear: Boolean, onClear: () -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("COACH", style = MaterialTheme.typography.labelMedium, color = Pulse.TextLo, modifier = Modifier.weight(1f))
            if (canClear) CircleIconButton(Icons.Rounded.DeleteSweep, size = 34.dp, onClick = onClear)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pulse Coach", style = MaterialTheme.typography.headlineLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            CoachBadge(status)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when (status) {
                is ModelStatus.Unavailable -> "Coaching from your recovery, sleep and strain. Runs on this phone; nothing is uploaded."
                else -> "Gemini Nano reads your recovery, sleep and strain right on this phone. Nothing is uploaded."
            },
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.2.sp),
            color = Pulse.TextMid,
        )
    }
}

@Composable
private fun ModelCard(status: ModelStatus, onRetry: () -> Unit) {
    GlassCard(accent = Pulse.Weight, padding = 16.dp) {
        when (status) {
            is ModelStatus.Downloading -> {
                Text("Setting up on-device AI", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Downloading Gemini Nano once (best on Wi-Fi). Basic coaching works in the meantime." +
                        (status.progress?.let { "  ${(it * 100).toInt()}%" } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid,
                )
                Spacer(Modifier.height(12.dp))
                ThinProgress(status.progress, Pulse.Weight)
            }
            is ModelStatus.Unavailable -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Basic coaching mode", style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
                        Spacer(Modifier.height(2.dp))
                        Text(status.reason, style = MaterialTheme.typography.labelMedium, color = Pulse.TextMid)
                    }
                    Spacer(Modifier.width(12.dp))
                    Pill("Retry", Pulse.Weight[0], onClick = onRetry)
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun BriefCard(h: History, brief: Brief) {
    val today = LocalDate.now()
    val recovery = h.rest[today]?.score
    val sleep = h.nights[today]?.score
    val strain = h.value(Metric.STRAIN, today)
    val target = Scores.strainTarget(recovery)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Pulse.Rest[0].copy(alpha = 0.16f), Pulse.Rest[1].copy(alpha = 0.06f), Pulse.Surface)))
            .border(1.dp, Brush.linearGradient(listOf(Pulse.Rest[0].copy(alpha = 0.5f), Pulse.Stroke)), RoundedCornerShape(22.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.AutoAwesome, Pulse.Rest, size = 30.dp)
            Spacer(Modifier.width(10.dp))
            Text("TODAY'S BRIEF", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BriefStat("Recovery", recovery?.let { "$it%" } ?: "--", recovery?.let { Pulse.score(it) } ?: Pulse.Rest, Modifier.weight(1f))
            BriefStat("Sleep", sleep?.let { "$it%" } ?: "--", Pulse.Sleep, Modifier.weight(1f))
            BriefStat("Strain", strain?.let { "%.1f".format(it) } ?: "--", Pulse.Exercise, Modifier.weight(1f),
                sub = "of ${target.start.toInt()}–${target.endInclusive.toInt()}")
        }
        Spacer(Modifier.height(16.dp))
        if (brief.text.isEmpty()) ShimmerLines() else Text(
            brief.text + if (brief.streaming) " ▍" else "",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 23.sp),
            color = Pulse.TextHi,
        )
    }
}

@Composable
private fun BriefStat(label: String, value: String, colors: List<Color>, modifier: Modifier, sub: String? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Pulse.Well)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors[0])
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = Pulse.TextHi, fontFamily = Numeric, fontSize = 22.sp)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = Pulse.TextLo, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
        }
    }
}

@Composable
private fun SuggestionRow(q: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Pulse.Surface)
            .border(1.dp, Pulse.Stroke, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(q, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Pulse.Rest[0], modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    if (m.fromUser) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Text(
                m.text,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                    .background(Brush.horizontalGradient(Pulse.Rest.map { it.copy(alpha = if (Pulse.isDark) 0.55f else 0.92f) }))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            )
        }
    } else {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(Brush.linearGradient(Pulse.Rest)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Pulse.OnAccent, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp))
                    .background(Pulse.Surface)
                    .border(1.dp, Pulse.Stroke, RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (m.text.isEmpty() && m.streaming) TypingDots()
                else Text(
                    m.text + if (m.streaming) " ▍" else "",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = Pulse.TextHi,
                )
            }
        }
    }
}

@Composable
private fun TypingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(
                0.25f, 1f, infiniteRepeatable(tween(500, delayMillis = i * 150), RepeatMode.Reverse), label = "dot$i",
            )
            Box(Modifier.size(7.dp).alpha(a).clip(CircleShape).background(Pulse.Rest[0]))
        }
    }
}

@Composable
private fun InputBar(value: String, onValue: (String) -> Unit, busy: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Pulse.SurfaceHi)
            .border(1.dp, Pulse.ink(0.08f), RoundedCornerShape(28.dp))
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Lock, null, tint = Pulse.TextLo, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
            if (value.isEmpty()) Text("Ask your coach…", style = MaterialTheme.typography.bodyMedium, color = Pulse.TextLo)
            BasicTextField(
                value = value,
                onValueChange = onValue,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Pulse.TextHi),
                cursorBrush = SolidColor(Pulse.Rest[0]),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (value.isNotBlank() && !busy) onSend() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(8.dp))
        val canSend = value.isNotBlank() && !busy
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    if (busy || canSend) Brush.linearGradient(Pulse.Rest)
                    else Brush.linearGradient(listOf(Pulse.Surface, Pulse.Surface))
                )
                .clickable(enabled = busy || canSend) { if (busy) onStop() else onSend() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (busy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                if (busy) "Stop" else "Send",
                tint = if (busy || canSend) Pulse.OnAccent else Pulse.TextLo,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
