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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_more
import app.ouilearn.ui.res.conj_change_setup
import app.ouilearn.ui.res.gender_infinite_status
import app.ouilearn.ui.res.round_place
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** Something in a page's ⋮ menu. [symbol] is its icon where iOS draws the menu. */
class MenuItem(val label: String, val symbol: String, val onClick: () -> Unit)

/** The way back from a round to what it asks. */
@Composable
fun setupItem(onSetup: () -> Unit) = MenuItem(stringResource(Res.string.conj_change_setup), "slider.horizontal.3", onSetup)

/** Where a round is: at question [position] of [size], or with [right] of [answered] right in one without an end. */
sealed interface RoundPlace {
    data class Question(val position: Int, val size: Int) : RoundPlace
    data class Score(val right: Int, val answered: Int) : RoundPlace
}

/**
 * The top bar of a page that asks questions and of its end: a cross to leave it, where the round is
 * ([place]), and the rest of what the page offers in a ⋮ menu. With no [place], or with the corner
 * panel of a wide page saying it ([RoundOverview]), the bar has the page's [name].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoundBar(name: String, onClose: () -> Unit, place: RoundPlace? = null, menu: List<MenuItem> = emptyList()) {
    // With very large text the score is two numbers alone, and “0 of 0” says nothing.
    val unanswered = place is RoundPlace.Score && place.answered == 0
    val shown = place.takeUnless { unanswered || cornerOverview() }
    val title = when (shown) {
        null -> name
        is RoundPlace.Question -> stringResource(Res.string.round_place, shown.position, shown.size)
        is RoundPlace.Score -> stringResource(Res.string.gender_infinite_status, shown.right, shown.answered)
    }
    ScreenBar(title, { MoreButton(menu) }, onClose) { actions ->
        TopAppBar(
            title = {
                when (shown) {
                    null -> BarTitle(name)
                    is RoundPlace.Question -> Progress(shown, title)
                    is RoundPlace.Score -> {
                        // The bar has no room for a second line, so large text has the two numbers alone.
                        val short = if (largeText()) stringResource(Res.string.round_place, shown.right, shown.answered) else title
                        PlaceText(short, Modifier.semantics { contentDescription = title })
                    }
                }
            },
            actions = actions,
            navigationIcon = {
                val close = stringResource(Res.string.action_close)
                Tip(close) { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = close) } }
            },
        )
    }
}

@Composable
private fun Progress(place: RoundPlace.Question, text: String) {
    val spoken = stringResource(Res.string.round_question_of, place.position, place.size)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        LinearProgressIndicator(
            progress = springProgress((place.position - 1f) / place.size.coerceAtLeast(1)),
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
        PlaceText(text, Modifier.semantics { contentDescription = spoken })
    }
}

@Composable
private fun PlaceText(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(end = Spacing.xs))
}

/** A bar's ⋮ button with [items] in its menu; nothing without any. */
@Composable
fun MoreButton(items: List<MenuItem>) {
    if (items.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val more = stringResource(Res.string.action_more)
    BarButton(more, "ellipsis.circle", onClick = {}, menu = items.map { NativeBarButton(it.label, it.symbol, enabled = true, on = false, it.onClick) }) {
        Box {
            Tip(more) { IconButton(onClick = { open = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = more) } }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.label) },
                        onClick = {
                            // A second tap can come before the menu has gone, and would do it again.
                            if (open) {
                                open = false
                                item.onClick()
                            }
                        },
                    )
                }
            }
        }
    }
}
