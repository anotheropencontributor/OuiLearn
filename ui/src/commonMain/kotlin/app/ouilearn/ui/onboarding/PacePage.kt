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

package app.ouilearn.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.spokenInterval
import app.ouilearn.ui.platform.timeOfDay
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.pace_intense
import app.ouilearn.ui.res.pace_intense_summary
import app.ouilearn.ui.res.pace_light
import app.ouilearn.ui.res.pace_light_summary
import app.ouilearn.ui.res.pace_steady
import app.ouilearn.ui.res.pace_steady_summary
import app.ouilearn.ui.res.reminder_permission_denied
import app.ouilearn.ui.res.setup_done
import app.ouilearn.ui.res.setup_done_later
import app.ouilearn.ui.res.setup_done_soon
import app.ouilearn.ui.res.setup_go
import app.ouilearn.ui.res.setup_pace
import app.ouilearn.ui.res.setup_pace_line
import app.ouilearn.ui.res.setup_remind
import app.ouilearn.ui.res.setup_remind_at
import app.ouilearn.ui.res.setup_remind_open
import app.ouilearn.ui.theme.Spacing
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import org.jetbrains.compose.resources.stringResource

/** The last page: when the [word] comes back, how much to do a day, and a reminder. There is no word for someone whose progress was here already. */
@Composable
internal fun PacePage(
    word: String,
    back: Duration,
    pace: Pace,
    remind: Boolean,
    refused: Boolean,
    onPace: (Pace) -> Unit,
    onRemind: (Boolean) -> Unit,
    onContinue: () -> Unit,
) {
    SetupColumns(
        about = {
            if (word.isEmpty()) {
                SetupHeading(stringResource(Res.string.setup_pace))
            } else {
                SetupHeading(stringResource(Res.string.setup_done))
                // The word starts the sentence.
                val name = word.replaceFirstChar { it.uppercase() }
                SetupLine(
                    if (back < 1.hours) stringResource(Res.string.setup_done_soon, name)
                    else stringResource(Res.string.setup_done_later, name, spokenInterval(back)),
                )
            }
        },
        foot = { MainButton(stringResource(Res.string.setup_go), enabled = true, onContinue) },
    ) {
        if (word.isNotEmpty()) SetupLabel(stringResource(Res.string.setup_pace))
        SetupOptions(Pace.entries, pace, enabled = true, onPace) {
            when (it) {
                Pace.Light -> stringResource(Res.string.pace_light) to stringResource(Res.string.pace_light_summary)
                Pace.Steady -> stringResource(Res.string.pace_steady) to stringResource(Res.string.pace_steady_summary)
                Pace.Intense -> stringResource(Res.string.pace_intense) to stringResource(Res.string.pace_intense_summary)
            }
        }
        Text(stringResource(Res.string.setup_pace_line), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.s))
        SetupGap()
        val at = timeOfDay(Settings().reminderMinutes)
        Row(
            Modifier.fillMaxWidth().bleed(Spacing.s).heightIn(min = 56.dp).toggleable(remind, role = Role.Switch, onValueChange = onRemind).padding(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.setup_remind), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(if (appContainer().remindersNeedApp) Res.string.setup_remind_open else Res.string.setup_remind_at, at),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = remind, onCheckedChange = null)
        }
        if (refused) SetupNews(stringResource(Res.string.reminder_permission_denied), wrong = true)
    }
}
