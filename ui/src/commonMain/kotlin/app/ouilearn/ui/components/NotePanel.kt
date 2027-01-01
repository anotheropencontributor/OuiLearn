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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.note_label
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAccents
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** The place of a [NotePanel] about as high as [height] at the usual text size, while what it says is still being read. */
@Composable
fun NotePanelToCome(height: Dp, modifier: Modifier = Modifier) =
    Surface(modifier.fillMaxWidth().height(height * readingScale()), MaterialTheme.shapes.large, LocalAccents.current.note, border = panelOutline()) {
        ComingBar(Modifier.padding(Spacing.l).wrapContentHeight(Alignment.Top))
    }

/**
 * French worth keeping: a missed sentence, a verb from the learner's cards, a note of their own.
 * Yellow is for these alone, never for a button or a warning. The [french] is in the card font, and
 * is announced as a note. Under it goes [content], such as the reason, then the [source], then what
 * stands [under] them, such as a table. [onListen] reads the French aloud. [pin] is the button that
 * keeps it, for a page where it can be kept.
 */
@Composable
fun NotePanel(
    french: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    source: String? = null,
    onListen: (() -> Unit)? = null,
    pin: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    under: (@Composable ColumnScope.() -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val note = stringResource(Res.string.note_label)
    val more = content != null || source != null || under != null
    val buttons = onListen != null || pin != null
    // The buttons are taller than one line of French, which would otherwise stand further from what it means than two do.
    val beside = Modifier.reaching(ONE_LINE.takeIf { more })
    val body: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.Center) {
            Row(Modifier.padding(start = Spacing.l, end = if (buttons) Spacing.xs else Spacing.l), verticalAlignment = Alignment.Top) {
                Column(
                    Modifier.weight(1f).padding(top = Spacing.m, bottom = if (more) 0.dp else Spacing.m).semantics(mergeDescendants = true) { stateDescription = note },
                ) {
                    ProvideTextStyle(ExampleStyle.copy(fontFamily = LocalCardFont.current)) { french() }
                }
                onListen?.let { listen ->
                    val label = stringResource(Res.string.action_listen)
                    Tip(label) {
                        IconButton(onClick = listen, modifier = beside) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = label, tint = MaterialTheme.colorScheme.primary) }
                    }
                }
                if (pin != null) Box(beside) { pin() }
            }
            if (more) {
                // Under the buttons and not beside them, where a phone would leave it a narrow column.
                Column(Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.xs, bottom = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        content?.invoke(this)
                        source?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        under?.let { Column { it() } }
                    }
                }
            }
        }
    }
    val shape = MaterialTheme.shapes.large
    val color = LocalAccents.current.note
    val ink = MaterialTheme.colorScheme.onSurface
    val whole = modifier.fillMaxWidth().heightIn(min = 48.dp)
    if (onClick == null) {
        Surface(whole, shape, color, ink, border = panelOutline(), content = body)
    } else {
        Surface(onClick, whole, shape = shape, color = color, contentColor = ink, border = panelOutline(), content = body)
    }
}

/** Reports no more than [height] and is drawn over what comes under it. */
private fun Modifier.reaching(height: Dp?): Modifier = if (height == null) this else layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    layout(placeable.width, minOf(placeable.height, height.roundToPx())) { placeable.place(0, 0) }
}

/** The room over a line of French and the line itself. */
private val ONE_LINE = 36.dp
