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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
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
import app.ouilearn.ui.components.panelOutline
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
    AddRow(modifier.fillMaxWidth(), fill = !wide) {
        // Each button says the whole of it to a screen reader.
        Text(
            stringResource(Res.string.today_add_to),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clearAndSetSemantics {},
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
 * The words with the buttons beside them. With [fill] the buttons take the rest of the line. Where large text leaves no room for that, they share a line under the words, or have one each.
 */
@Composable
private fun AddRow(modifier: Modifier, fill: Boolean, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = Spacing.s.roundToPx()
        val words = measurables.first().measure(Constraints(maxWidth = width))
        val buttons = measurables.drop(1)
        val own = buttons.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val between = gap * (buttons.size - 1)
        val start = words.width + Spacing.m.roundToPx()
        val beside = own.sum() + between <= width - start
        val inOneLine = beside || own.sum() + between <= width
        val room = (if (beside) width - start else width) - between
        // As wide as each other, or by their names where the longer one needs more than half.
        val widths = when {
            !inOneLine -> own.map { width }
            own.max() * own.size > room -> own.map { it + (room - own.sum()) / own.size }
            else -> own.map { if (fill) room / own.size else own.max() }
        }
        val placed = buttons.mapIndexed { i, button -> button.measure(Constraints.fixedWidth(widths[i])) }
        val line = placed.maxOf { it.height }
        val under = words.height + gap
        val height = when {
            beside -> maxOf(words.height, line)
            inOneLine -> under + line
            else -> under + placed.sumOf { it.height } + gap * (placed.size - 1)
        }
        layout(width, height) {
            words.placeRelative(0, if (beside) (height - words.height) / 2 else 0)
            var x = if (beside) start else 0
            var y = if (beside) (height - line) / 2 else under
            placed.forEach {
                it.placeRelative(x, y)
                if (inOneLine) x += it.width + gap else y += it.height + gap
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
    FilledTonalButton(onClick = press, modifier = Modifier.heightIn(min = 48.dp), shapes = pressShapes(), border = panelOutline(), contentPadding = PaddingValues(horizontal = Spacing.m)) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text(label, Modifier.clearAndSetSemantics { contentDescription = said })
    }
}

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
