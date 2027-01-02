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

package app.ouilearn.ui.study

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.components.NativeBarButton
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.direction_en_fr
import app.ouilearn.ui.res.direction_fr_en
import app.ouilearn.ui.res.directions_both
import app.ouilearn.ui.res.settings_directions
import app.ouilearn.ui.res.study_direction_later
import app.ouilearn.ui.res.study_direction_note
import app.ouilearn.ui.res.study_direction_off
import app.ouilearn.ui.res.study_direction_tomorrow
import app.ouilearn.ui.res.study_practise_direction
import app.ouilearn.ui.res.study_practise_direction_empty
import app.ouilearn.ui.res.study_practise_direction_note
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What to call a direction in Study's menu and title. */
internal val Direction.label: StringResource get() = if (this == Direction.Production) Res.string.direction_en_fr else Res.string.direction_fr_en

/** One of the day's sessions by direction, null being all those studied. [count] is null until it is known. */
internal class DirectionChoice(val direction: Direction?, val label: StringResource, val chosen: Boolean, val count: Int?) {
    val enabled: Boolean get() = chosen || (count ?: 0) > 0
}

/**
 * The day's cards in both directions or in one, for a learner who studies both. With one direction set there is only
 * that one: the other has no cards of the day, and is there for practice. The session that is open counts what it has [left],
 * which is null while it goes over the words that slipped.
 */
internal fun directionChoices(settings: Settings, open: Direction?, practising: Boolean, left: Int?, counts: DirectionCounts?): List<DirectionChoice> {
    fun choice(direction: Direction?, label: StringResource): DirectionChoice {
        val chosen = !practising && open == direction
        return DirectionChoice(direction, label, chosen, left.takeIf { chosen } ?: counts?.cards?.get(direction))
    }
    return when (settings.directions) {
        StudyDirections.Both -> listOf(
            choice(null, Res.string.directions_both),
            choice(Direction.Recognition, Res.string.direction_fr_en),
            choice(Direction.Production, Res.string.direction_en_fr),
        )
        StudyDirections.FrenchToEnglish -> listOf(choice(null, Res.string.direction_fr_en))
        StudyDirections.EnglishToFrench -> listOf(choice(null, Res.string.direction_en_fr))
    }
}

/** The same menu for a bar that the platform draws, which has no room for the notes: the line itself says when English → French starts. */
@Composable
internal fun directionButtons(choices: List<DirectionChoice>, practice: Direction, practising: Boolean, counts: DirectionCounts?, onDirection: (Direction?, Boolean) -> Unit): List<NativeBarButton> =
    choices.map { c ->
        val waits = counts?.englishWaits == true && c.direction == Direction.Production
        val label = if (waits) stringResource(Res.string.study_direction_tomorrow, stringResource(c.label)) else stringResource(c.label)
        NativeBarButton(label, "", c.enabled, c.chosen, { if (!c.chosen) onDirection(c.direction, false) })
    } +
        NativeBarButton(stringResource(Res.string.study_practise_direction, stringResource(practice.label)), "", !practising && (counts?.practice ?: 0) > 0, practising, { onDirection(practice, true) })

/**
 * The button for the direction of the cards in this session, tinted while it isn't the one of the settings.
 * Its menu has the day's cards in both directions or in one, and below them practice that saves no review.
 */
@Composable
internal fun DirectionButton(
    settings: Settings,
    choices: List<DirectionChoice>,
    practice: Direction,
    practising: Boolean,
    counts: DirectionCounts?,
    enabled: Boolean,
    onOpen: () -> Unit,
    onDirection: (Direction?, Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val name = stringResource(Res.string.settings_directions)
    val changed = practising || choices.none { it.chosen && it.direction == null }
    Box {
        Tip(name) {
            IconButton(onClick = { onOpen(); open = true }, enabled = enabled) {
                Icon(Icons.Outlined.SwapHoriz, contentDescription = name, tint = if (changed && enabled) MaterialTheme.colorScheme.primary else LocalContentColor.current)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.widthIn(max = 300.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.selectableGroup()) {
                choices.forEach { c ->
                    DropdownMenuItem(
                        text = { Text(stringResource(c.label) + c.count?.let { " · " + grouped(it) }.orEmpty()) },
                        leadingIcon = { RadioButton(selected = c.chosen, onClick = null, enabled = c.enabled) },
                        enabled = c.enabled,
                        onClick = {
                            open = false
                            if (!c.chosen) onDirection(c.direction, false)
                        },
                        modifier = Modifier.semantics {
                            role = Role.RadioButton
                            selected = c.chosen
                        },
                    )
                }
            }
            MenuNote(
                if (settings.directions == StudyDirections.Both) stringResource(if (counts?.englishWaits == true) Res.string.study_direction_later else Res.string.study_direction_note)
                else stringResource(Res.string.study_direction_off, stringResource((if (settings.directions == StudyDirections.FrenchToEnglish) Direction.Production else Direction.Recognition).label)),
            )
            HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
            val words = counts?.practice
            DropdownMenuItem(
                text = {
                    Column(Modifier.padding(vertical = Spacing.xs)) {
                        Text(stringResource(Res.string.study_practise_direction, stringResource(practice.label)))
                        if (words != null) {
                            Text(
                                if (words == 0) stringResource(Res.string.study_practise_direction_empty)
                                else pluralStringResource(Res.plurals.study_practise_direction_note, words, words),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (words == 0) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                enabled = !practising && (words ?: 0) > 0,
                onClick = {
                    open = false
                    onDirection(practice, true)
                },
            )
        }
    }
}

@Composable
private fun MenuNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.xs),
    )
}
