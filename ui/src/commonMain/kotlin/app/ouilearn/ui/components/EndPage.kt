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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.review_show_more
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** The first part in the middle of the room it has, the last at the bottom. */
private object AboveFoot : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val room = totalSize - sizes.last()
        outPositions[0] = ((room - sizes.first()) / 2).coerceAtLeast(0)
        outPositions[outPositions.lastIndex] = room
    }
}

/**
 * The end of a round or a session: how it went and what to look at again in [content], and what to
 * do next in [foot], at the bottom of the page within reach of a thumb. The page scrolls as one when
 * the two don't fit together.
 */
@Composable
fun EndPage(foot: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val page = maxHeight
        ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = page).padding(20.dp), verticalArrangement = AboveFoot) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content,
                )
                Column(
                    Modifier.fillMaxWidth().padding(top = Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = foot,
                )
            }
        }
    }
}

/**
 * One thing to look at again: the French, what it means or why it is right, and the way to its own
 * page if it has one. [end] is what else the row offers.
 */
class ReviewItem(
    val french: AnnotatedString,
    val detail: String?,
    val onOpen: (() -> Unit)? = null,
    val end: (@Composable RowScope.() -> Unit)? = null,
)

/** How many rows a [ReviewList] shows until asked for the rest, so the buttons under it stay in reach. */
private const val REVIEW_SHOWN = 3

/** What a round or a session leaves to look at again, or what was new in it, under its [title]. */
@Composable
fun ReviewList(title: String, items: List<ReviewItem>, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    var all by rememberSaveable { mutableStateOf(false) }
    // One row more is shorter than the button that would show it.
    val shown = if (all || items.size <= REVIEW_SHOWN + 1) items else items.take(REVIEW_SHOWN)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Panel(Modifier.fillMaxWidth()) {
            shown.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
                ReviewRow(item)
            }
            if (shown.size < items.size) {
                HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
                TextButton(onClick = { all = true }, modifier = Modifier.padding(horizontal = Spacing.xs).heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.review_show_more, items.size - shown.size))
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(item: ReviewItem) {
    val presses = remember { MutableInteractionSource() }
    val open = item.onOpen
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (open != null) Modifier.clickable(presses, ripple(), role = Role.Button, onClick = open) else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.l, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.french, style = ExampleStyle.copy(fontFamily = LocalCardFont.current, color = LocalContentColor.current))
            item.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        item.end?.let {
            Spacer(Modifier.width(Spacing.s))
            it()
        }
        if (open != null) {
            Spacer(Modifier.width(Spacing.s))
            CompositionLocalProvider(LocalRowPresses provides presses) { Chevron() }
        }
    }
}

/** [gap] in [text] filled with [answer], which is in bold; [show] writes French the learner's way. */
@Composable
fun filledIn(text: String, gap: String, answer: String, show: @Composable (String) -> String = { fr(it) }): AnnotatedString {
    val whole = show(text.replace(gap, answer))
    val bold = show(answer)
    // Spacing can add a character or two before the gap, never take the answer's own away.
    val at = if (gap in text) whole.indexOf(bold, (text.indexOf(gap) - 2).coerceAtLeast(0)) else -1
    return buildAnnotatedString {
        append(whole)
        if (at >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), at, at + bold.length)
    }
}
