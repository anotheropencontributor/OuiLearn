/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.ouilearn.R
import androidx.compose.foundation.verticalScroll
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

const val MAX_REMINDER_TIMES = 5

/**
 * Formats a time of day (minutes from midnight) respecting Android's 24-hour clock setting rather
 * than forcing the locale's 12-hour AM/PM default.
 */
fun formatTimeOfDay(minutes: Int, is24Hour: Boolean, locale: Locale): String {
    val time = LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
    val pattern = DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm")
    return time.format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Composable
fun formatReminderTime(minutes: Int): String {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    return formatTimeOfDay(minutes, DateFormat.is24HourFormat(context), locale)
}

/** Opens Android's per-app notification settings screen so the learner can re-enable notifications. */
fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

/**
 * Displays one or more daily reminder time chips (tap a chip to change its time, tap × to remove
 * when more than one is set) plus an Add button up to [MAX_REMINDER_TIMES].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderTimesRow(
    times: List<Int>,
    onEdit: (index: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.reminder_times_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            times.forEachIndexed { index, minutes ->
                val formatted = formatReminderTime(minutes)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InputChip(
                        selected = false,
                        onClick = { onEdit(index) },
                        label = { Text(formatted) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                    if (times.size > 1) {
                        IconButton(onClick = { onRemove(index) }) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "${stringResource(R.string.reminder_remove)} $formatted",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            if (times.size < MAX_REMINDER_TIMES) {
                AssistChip(
                    onClick = onAdd,
                    label = { Text(stringResource(R.string.reminder_add)) },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimeDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = is24Hour,
    )
    var useKeyboard by rememberSaveable { mutableStateOf(false) }
    val selectedFormatted = formatReminderTime(state.hour * 60 + state.minute)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    selectedFormatted,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { useKeyboard = !useKeyboard }) {
                    Icon(
                        if (useKeyboard) Icons.Outlined.Schedule else Icons.Outlined.Keyboard,
                        contentDescription = stringResource(
                            if (useKeyboard) R.string.reminder_use_dial else R.string.reminder_use_keyboard,
                        ),
                    )
                }
            }
        },
        text = {
            androidx.compose.foundation.layout.Box(
                Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
            ) {
                if (useKeyboard) TimeInput(state) else TimePicker(state)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(state.hour * 60 + state.minute) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
