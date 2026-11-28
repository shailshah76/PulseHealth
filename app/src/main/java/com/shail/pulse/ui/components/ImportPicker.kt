package com.shail.pulse.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.shail.pulse.data.ImportPreset
import com.shail.pulse.data.ImportRange
import com.shail.pulse.ui.theme.Pulse
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** 30 days / 60 days / 1 year / Custom, plus a date row when Custom is picked. */
@Composable
fun ImportPicker(range: ImportRange, onChange: (ImportRange) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    Column {
        SegmentedControl(ImportPreset.entries, range.preset, { it.label }) { p ->
            when {
                p != ImportPreset.CUSTOM -> onChange(range.copy(preset = p))
                range.customFrom != null -> onChange(range.copy(preset = p))
                else -> picking = true
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { picking = true }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = Pulse.TextMid, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "From ${range.start(today).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))}",
                style = MaterialTheme.typography.labelLarge, color = Pulse.TextHi, modifier = Modifier.weight(1f),
            )
            Text("Pick a date", style = MaterialTheme.typography.labelMedium, color = Pulse.Rest[0])
        }
    }
    if (picking) {
        PastDatePickerDialog(
            initial = range.start(today),
            title = "Import data from",
            confirmLabel = "Import from here",
            onDismiss = { picking = false },
            onPick = { d ->
                picking = false
                onChange(ImportRange(ImportPreset.CUSTOM, d))
            },
        )
    }
}

/** A date picker limited to today and earlier, shared by the import range and the lab test date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastDatePickerDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    title: String? = null,
    confirmLabel: String = "Save",
) {
    // The date picker works in UTC midnight millis.
    fun LocalDate.millis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val todayMillis = LocalDate.now().millis()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.millis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
            override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = {
                    state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state, title = title?.let { t -> { Text(t, modifier = Modifier.padding(start = 24.dp, top = 16.dp)) } })
    }
}
