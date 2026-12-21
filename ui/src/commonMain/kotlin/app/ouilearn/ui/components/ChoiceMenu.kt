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

import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A menu of choices, one of them [selected], such as a list's order: a rounded panel that opens
 * under its chip, with the choice in use filled and ticked. Each choice can have a line of [help].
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
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismissRequest) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1), modifier = Modifier.widthIn(max = 320.dp)) {
            options.forEachIndexed { i, option ->
                val line = help(option)
                SelectableDropdownMenuItem(
                    selected = option == selected,
                    onClick = {
                        onSelect(option)
                        onDismissRequest()
                    },
                    text = { Text(label(option)) },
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
                    modifier = Modifier.semantics { this.selected = option == selected },
                )
            }
        }
    }
}
