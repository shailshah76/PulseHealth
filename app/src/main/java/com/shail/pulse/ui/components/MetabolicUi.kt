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
