package com.shail.pulse.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shail.pulse.data.MarkerKind
import com.shail.pulse.data.MarkerLevel
import com.shail.pulse.data.MetabolicMarker
import com.shail.pulse.data.MetabolicSummary
import com.shail.pulse.ui.screens.Pill
import com.shail.pulse.ui.theme.Numeric
import com.shail.pulse.ui.theme.Pulse

fun levelColor(l: MarkerLevel): Color = when (l) {
    MarkerLevel.OPTIMAL -> Pulse.score(90)[0]
    MarkerLevel.NORMAL -> Pulse.score(75)[0]
    MarkerLevel.BORDERLINE -> Pulse.score(60)[0]
    MarkerLevel.HIGH -> Pulse.score(40)[0]
}

/** Overview card: insulin sensitivity headline, the main marker and the rest as mini stats. */
@Composable
fun MetabolicCard(s: MetabolicSummary, onClick: () -> Unit) {
    GlassCard(accent = Pulse.Weight, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("METABOLIC HEALTH", style = MaterialTheme.typography.labelMedium, color = Pulse.TextHi, modifier = Modifier.weight(1f))
            Text(s.sourceLabel, style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(s.primary.name.uppercase(), style = MaterialTheme.typography.labelSmall, color = Pulse.TextLo)
                BigValue(s.primary.display, s.primary.unit, size = 40)
                Spacer(Modifier.height(8.dp))
                Pill(s.headline, levelColor(s.level))
            }
        }
        val rest = s.markers.filter { it != s.primary }.take(3)
        if (rest.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Pulse.Stroke)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                rest.forEach { MiniStat(it.name, it.display + if (it.unit == "%") "%" else if (it.unit.isNotEmpty()) " ${it.unit}" else "", levelColor(it.level)) }
            }
        }
        if (s.missing.isNotEmpty() && s.markers.none { it.kind == MarkerKind.HOMA_IR }) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Add ${s.missing.joinToString(", ")} for a fuller picture",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo,
            )
        }
    }
}

/** Every marker with its level and reference range, used under the lab inputs. */
@Composable
fun MarkerList(markers: List<MetabolicMarker>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        markers.forEach { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi)
                    Text(
                        "${m.range} · ${m.source}",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Pulse.TextLo,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        m.display + if (m.unit.isNotEmpty()) " ${m.unit}" else "",
                        color = Pulse.TextHi, fontFamily = Numeric, fontSize = 18.sp,
                    )
                    Text(
                        m.level.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = levelColor(m.level),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
