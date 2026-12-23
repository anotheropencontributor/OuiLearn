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

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A menu of choices, one of them [selected], such as a list's order or a text's pages: a rounded panel
 * that opens under its button, with the choice in use filled and ticked. Each choice can have a line of
 * [help].
 */
@Composable
fun <T> ChoiceMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    help: @Composable (T) -> String? = { null },
) {
    // Reading's list of pages can be taller than the window: the panel then keeps a margin from its
    // edges, as Material's plain menu does, and scrolls.
    val tallest = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } - 96.dp
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismissRequest) {
        // Material's expressive popup has no arrow keys on the desktop and iPad, unlike its plain menu.
        val focus = LocalFocusManager.current
        val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
        val chosen = remember { FocusRequester() }
        val chosenInView = remember { BringIntoViewRequester() }
        // A long list opens on the choice in use, and the keys start from it, or from the first with none in use.
        val start = options.indexOf(selected).coerceAtLeast(0)
        LaunchedEffect(Unit) {
            withFrameNanos {}
            chosenInView.bringIntoView()
            if (keyboard) {
                val _ = runCatching { chosen.requestFocus() }
            }
        }
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(0, 1),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .heightIn(max = tallest.coerceAtLeast(120.dp))
                // scroll-cue: as in Material's own menu, the row cut at the panel's edge shows there is more.
                .verticalScroll(rememberScrollState())
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionDown -> focus.moveFocus(FocusDirection.Next)
                        Key.DirectionUp -> focus.moveFocus(FocusDirection.Previous)
                        else -> false
                    }
                },
        ) {
            options.forEachIndexed { i, option ->
                val line = help(option)
                SelectableDropdownMenuItem(
                    selected = option == selected,
                    onClick = {
                        onSelect(option)
                        onDismissRequest()
                    },
                    text = { Text(label(option), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    shapes = MenuDefaults.itemShape(i, options.size),
                    selectedLeadingIcon = { Icon(Icons.Outlined.Check, contentDescription = null) },
                    supportingText = line?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
                    // Secondary, as on a chosen filter chip: the tertiary red marks feminine and slang.
                    colors = MenuDefaults.selectableItemColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    // The role is a radio button; this says which one is on.
                    modifier = Modifier
                        .then(if (i == start) Modifier.focusRequester(chosen).bringIntoViewRequester(chosenInView) else Modifier)
                        .semantics { this.selected = option == selected },
                )
            }
        }
    }
}
