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

package app.ouilearn.ui.reading

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.reading.ReadingPage
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keyLabel
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.LocalShowShortcuts
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.reading_contents
import app.ouilearn.ui.res.reading_page_next
import app.ouilearn.ui.res.reading_page_next_named
import app.ouilearn.ui.res.reading_page_numbered
import app.ouilearn.ui.res.reading_page_of
import app.ouilearn.ui.res.reading_page_previous
import org.jetbrains.compose.resources.stringResource

/** The page controls' height, and the gap that keeps them off the bottom edge. */
internal val PAGE_BAR_HEIGHT = 56.dp
internal val PILL_GAP_BELOW = 16.dp

/** Room a page leaves at its foot so its last lines can scroll clear of the page controls. */
internal val PAGE_BAR_ROOM = PAGE_BAR_HEIGHT + PILL_GAP_BELOW

/**
 * The page controls of a long text: a pill floating over the foot of the page, with the page
 * before, the page number, which opens the list of pages, and the next page. Like the tabs it can
 * slide away while the learner scrolls down, and comes back on a short scroll up.
 */
@Composable
internal fun PageBar(pages: List<ReadingPage>, page: Int, onPage: (Int) -> Unit, modifier: Modifier = Modifier) {
    val settings by appContainer().settingsState.collectAsStateWithLifecycle()
    val highContrast = settings?.highContrast == true
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 3.dp,
        border = if (highContrast) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier.semantics { isTraversalGroup = true },
    ) {
        Row(
            Modifier.padding(4.dp).heightIn(min = PAGE_BAR_HEIGHT - 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val previous = stringResource(Res.string.reading_page_previous)
            Tip(withKeys(previous, ShortcutAction.PreviousPage)) {
                IconButton(onClick = { onPage(page - 1) }, enabled = page > 0) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = previous)
                }
            }
            Contents(pages, page, onPage)
            val next = stringResource(Res.string.reading_page_next)
            Tip(withKeys(next, ShortcutAction.NextPage)) {
                FilledTonalIconButton(onClick = { onPage(page + 1) }, enabled = page < pages.lastIndex) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = next)
                }
            }
        }
    }
}

/** A button's tooltip, with its key beside it while a keyboard is attached. */
@Composable
private fun withKeys(label: String, action: ShortcutAction): String {
    if (!LocalShowShortcuts.current) return label
    val keys = AppShortcuts[action].keys.map { keyLabel(it) }
    return if (keys.isEmpty()) label else "$label (${keys.joinToString(", ")})"
}

/** The page number; it opens the list of pages, each with its part's title when it has one. */
@Composable
private fun Contents(pages: List<ReadingPage>, page: Int, onPage: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val where = stringResource(Res.string.reading_page_of, page + 1, pages.size)
    val contents = stringResource(Res.string.reading_contents)
    Box {
        TextButton(
            onClick = { open = true },
            shapes = pressShapes(),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 72.dp)
                // TalkBack says the new page as it turns, and that the button lists the pages.
                .semantics {
                    contentDescription = "$where, $contents"
                    liveRegion = LiveRegionMode.Polite
                },
        ) {
            Text("${page + 1} / ${pages.size}", style = MaterialTheme.typography.titleMedium)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            pages.forEach { p ->
                val name = p.title?.let { fr(it) } ?: stringResource(Res.string.reading_page_numbered, p.index + 1)
                DropdownMenuItem(
                    text = {
                        Text(
                            if (p.title != null) "${p.index + 1}. $name" else name,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        if (p.index == page) Icon(Icons.Outlined.Check, contentDescription = null) else Box(Modifier.size(24.dp))
                    },
                    onClick = {
                        open = false
                        onPage(p.index)
                    },
                    // The tick is only seen; a screen reader says which page is the open one.
                    modifier = Modifier.widthIn(max = 320.dp).semantics { selected = p.index == page },
                )
            }
        }
    }
}

/** At the foot of a page, the way on: a wide button naming the next page. */
@Composable
internal fun NextPageButton(next: ReadingPage, onClick: () -> Unit) {
    val label = next.title?.let { stringResource(Res.string.reading_page_next_named, fr(it)) }
        ?: stringResource(Res.string.reading_page_numbered, next.index + 1)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Button(
            onClick = onClick,
            shapes = pressShapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.padding(start = 8.dp).size(20.dp))
        }
    }
}
