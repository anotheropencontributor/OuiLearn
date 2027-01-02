/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.is24HourClock
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.platform.timeOfDay
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.reminder_add
import app.ouilearn.ui.res.reminder_remove
import app.ouilearn.ui.res.reminder_removed
import app.ouilearn.ui.res.reminder_there
import app.ouilearn.ui.res.reminder_times_hint
import app.ouilearn.ui.res.reminder_use_dial
import app.ouilearn.ui.res.reminder_use_keyboard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

const val MAX_REMINDER_TIMES = 5

/** A reminder's time on the device's clock ("7:30 PM" or "19:30"). */
@Composable
fun formatReminderTime(minutes: Int): String = timeOfDay(minutes)

/**
 * Displays one or more daily reminder time chips (tap a chip to change its time, tap × to remove
 * when more than one is set) plus an Add button up to [MAX_REMINDER_TIMES].
 */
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
            stringResource(pointerWording(Res.string.reminder_times_hint)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChipRows {
            times.forEachIndexed { index, minutes ->
                val formatted = formatReminderTime(minutes)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InputChip(
                        selected = false,
                        onClick = { onEdit(index) },
                        modifier = Modifier.chipHeight(over = 4.dp),
                        label = { Text(formatted, Modifier.padding(vertical = 4.dp)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                    if (times.size > 1) {
                        val remove = "${stringResource(Res.string.reminder_remove)} $formatted"
                        Tip(remove) {
                            IconButton(onClick = { onRemove(index) }) {
                                Icon(Icons.Outlined.Close, contentDescription = remove, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            if (times.size < MAX_REMINDER_TIMES) {
                AssistChip(
                    onClick = onAdd,
                    modifier = Modifier.chipHeight(over = 4.dp),
                    label = { Text(stringResource(Res.string.reminder_add), Modifier.padding(vertical = 4.dp)) },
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

/** What a page does with the times of its reminders. It says so in the page's own messages. */
class ReminderChanges internal constructor(
    private val scope: CoroutineScope,
    private val messages: SnackbarHostState,
    private val removed: String,
    private val undo: String,
    private val there: String,
    private val saidFor: SnackbarDuration,
    private val update: ((Settings) -> Settings) -> Unit,
) {
    /** Takes the reminder at [minutes] out, with **Undo**. */
    fun remove(minutes: Int) {
        update { it.withReminderTimes(it.reminderTimes - minutes) }
        scope.launch {
            if (messages.showNow(removed, undo, saidFor) != SnackbarResult.ActionPerformed) return@launch
            update { if (it.reminderTimes.size < MAX_REMINDER_TIMES) it.withReminderTimes(it.reminderTimes + minutes) else it }
        }
    }

    /** Has the reminder at [old] come at [new], or adds one. When [times] has one then, nothing changes, or [old] would be lost. */
    fun save(times: List<Int>, old: Int?, new: Int) {
        if (new == old) return
        if (new in times) scope.launch { messages.showNow(there) }
        else update { it.withReminderTimes(it.reminderTimes - setOfNotNull(old) + new) }
    }
}

@Composable
fun rememberReminderChanges(messages: SnackbarHostState, update: ((Settings) -> Settings) -> Unit): ReminderChanges {
    val scope = rememberCoroutineScope()
    val removed = stringResource(Res.string.reminder_removed)
    val undo = stringResource(Res.string.action_undo)
    val there = stringResource(Res.string.reminder_there)
    val saidFor = if (screenReaderOn()) SnackbarDuration.Indefinite else SnackbarDuration.Long
    return ReminderChanges(scope, messages, removed, undo, there, saidFor, update)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimeDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val is24Hour = is24HourClock()
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = is24Hour,
    )
    var useKeyboard by rememberSaveable { mutableStateOf(false) }
    val selectedFormatted = formatReminderTime(state.hour * 60 + state.minute)

    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        properties = keepsTyped(state.hour * 60 + state.minute != initialMinutes),
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    selectedFormatted,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                val switch = stringResource(if (useKeyboard) Res.string.reminder_use_dial else Res.string.reminder_use_keyboard)
                Tip(switch) {
                    IconButton(onClick = { useKeyboard = !useKeyboard }) {
                        Icon(if (useKeyboard) Icons.Outlined.Schedule else Icons.Outlined.Keyboard, contentDescription = switch)
                    }
                }
            }
        },
        text = {
            val cueScroll = androidx.compose.foundation.rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                androidx.compose.foundation.layout.Box(
                    Modifier.verticalScroll(cueScroll),
                ) {
                    if (useKeyboard) TimeInput(state) else TimePicker(state)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(state.hour * 60 + state.minute) }) {
                Text(stringResource(Res.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
        },
    )
}
