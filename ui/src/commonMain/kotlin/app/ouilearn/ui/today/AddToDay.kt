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

package app.ouilearn.ui.today

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import app.ouilearn.data.DataServices
import app.ouilearn.data.ownRoutine
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.notes_add_tile
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.today_add_routine
import app.ouilearn.ui.res.today_add_to
import app.ouilearn.ui.res.today_added
import app.ouilearn.ui.res.today_added_routine
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Offers a practice on its own page for Today, as [tile], and for the routine, as a step of [kind]. Each
 * button is there until the learner has what it adds, and both can be undone.
 */
@Composable
fun AddToDay(tile: TodayTile, kind: RoutineKind, modifier: Modifier = Modifier) {
    val data = appContainer()
    val notes = LocalOpenNotes.current
    val wide = LocalWideLayout.current
    val settings by data.settingsState.collectAsStateWithLifecycle()
    val s = settings ?: return
    val toToday = tile !in TodayTiles.own(s.todayTiles)
    val own = s.ownRoutine
    val toRoutine = !s.routine.enabled || s.routinesInUse.none { it.items.any { item -> item.kind == kind } } && own.items.size < Routine.MAX_ITEMS
    if (!toToday && !toRoutine) return
    // What a button has over and under its words for a finger is taken off, so that a card ends as near them as it starts.
    val room = with(LocalDensity.current) { (48.dp - MaterialTheme.typography.labelLarge.lineHeight.toDp()).coerceAtLeast(0.dp) / 2 } + UNDER_LETTERS
    SpreadRow(modifier.fillMaxWidth().padding(top = ADD_TOP).bleed(ADD_INSET, vertical = room), spread = !wide, over = room) {
        // Each button says the whole of it to a screen reader.
        Text(
            stringResource(Res.string.today_add_to),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = ADD_INSET, vertical = Spacing.s).clearAndSetSemantics {},
        )
        if (toToday) AddButton(stringResource(Res.string.nav_today), stringResource(Res.string.notes_add_tile)) {
            data.scope.launch {
                val before = data.addTile(tile, wide)
                notes?.sayTiles(data, Res.string.today_added, before, data.settings.current().todayTiles)
            }
        }
        if (toRoutine) AddButton(stringResource(Res.string.routine_screen_title), stringResource(Res.string.today_add_routine)) {
            data.scope.launch {
                val before = data.routines.add(Routine(days = own.days, items = listOf(RoutineItem(kind, kind.suggested))))
                val back = data.routines.wayBack(before)
                notes?.say(Res.string.today_added_routine, back.fits) { back() }
            }
        }
    }
}

/**
 * The words and the buttons in one line with the same space between them, to both sides of the card with
 * [spread]. Where large text leaves no room for that, the buttons share a line under the words, or have one
 * each, and what they have [over] their own words for a finger is taken off.
 */
@Composable
private fun SpreadRow(modifier: Modifier, spread: Boolean, over: Dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        // By their own widths: a card as high as the one beside it asks for its height first, when each would take the whole line.
        val placeables = measurables.map { it.measure(Constraints(maxWidth = minOf(it.maxIntrinsicWidth(Constraints.Infinity), width))) }
        fun fit(line: List<Placeable>) = line.sumOf { it.width } <= width
        val buttons = placeables.drop(1)
        val lines = if (fit(placeables)) listOf(placeables) else listOf(placeables.take(1)) + if (fit(buttons)) listOf(buttons) else buttons.map(::listOf)
        val heights = lines.map { line -> line.maxOf { it.height } }
        val nearer = when (lines.size) {
            1 -> 0
            2 -> over.roundToPx()
            // As far from the words to the first button as from there to the second.
            else -> ((heights[0] - heights[1]) / 2).coerceIn(0, over.roundToPx())
        }
        layout(width, heights.sum() - nearer) {
            var y = 0
            lines.forEachIndexed { index, line ->
                val free = width - line.sumOf { it.width }
                val gap = if (line.size < 2) 0 else if (spread) free / (line.size - 1) else minOf(free / (line.size - 1), Spacing.s.roundToPx())
                var x = 0
                line.forEach {
                    it.placeRelative(x, y + (heights[index] - it.height) / 2)
                    x += it.width + gap
                }
                y += heights[index] - if (index == 0) nearer else 0
            }
        }
    }
}

@Composable
private fun AddButton(label: String, said: String, onClick: () -> Unit) {
    val focus = LocalFocusManager.current
    val keys = LocalPageKeys.current
    // The button goes once it is pressed. The keyboard would start at the top of the page again without this.
    val press = {
        if (keys?.byKeys == true) focus.moveFocus(FocusDirection.Next)
        onClick()
    }
    TextButton(onClick = press, modifier = Modifier.heightIn(min = 48.dp), shapes = pressShapes(), contentPadding = PaddingValues(horizontal = ADD_INSET)) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text(label, Modifier.clearAndSetSemantics { contentDescription = said })
    }
}

/** Little enough for both buttons to stand beside « Ajouter à » on a small phone. */
private val ADD_INSET = 10.dp

/**
 * Puts [tile] after the tiles that Today shows, which become the learner's own. A [wide] window shows more
 * of them until then. Returns the names that were saved before.
 */
/** Says [text] about the tiles on Today, with [of] for the name in it. **Undo** puts all of them back as [before], so it goes once they are no longer as in [after]. */
internal fun OpenNotes.sayTiles(data: DataServices, text: StringResource, before: List<String>, after: List<String>, of: StringResource? = null) =
    say(text, data.settings.settings.map { it.todayTiles == after }, of) { data.settings.update { it.copy(todayTiles = before) } }

internal suspend fun DataServices.addTile(tile: TodayTile, wide: Boolean): List<String> {
    val early = firstDays().first() != null
    var before = emptyList<String>()
    settings.update {
        before = it.todayTiles
        val shown = TodayTiles.own(before).ifEmpty {
            if (early) TodayTiles.forFirstDays(if (wide) TodayTiles.ON_A_PHONE + 1 else TodayTiles.ON_A_PHONE, if (wide) TodayTile.ShortText else TodayTile.Expressions)
            else TodayTiles.forLevel(it.startLevel, if (wide) TodayTiles.ON_A_WIDE_WINDOW else TodayTiles.ON_A_PHONE, notes = true)
        }
        it.copy(todayTiles = TodayTiles.saved(shown - tile + tile, before))
    }
    return before
}

/** What a line of text has under its letters. */
private val UNDER_LETTERS = 2.dp

/** From what is above the row to its words, on top of the space between a card's lines. */
private val ADD_TOP = 10.dp
