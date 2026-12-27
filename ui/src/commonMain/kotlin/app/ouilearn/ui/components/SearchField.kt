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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_add_card
import app.ouilearn.ui.res.settings_search_clear
import org.jetbrains.compose.resources.stringResource

/** Room for a pasted sentence. A pasted book would hold the page up. */
private const val LONGEST_SEARCH = 1_000

/** A search field over the deck, in either language, with a cross to empty it. [name] is what a screen reader calls it. */
@Composable
fun SearchField(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier = Modifier, name: String? = null) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = query,
        onValueChange = { onQuery(it.take(LONGEST_SEARCH)) },
        modifier = if (name == null) modifier else modifier.semantics { contentDescription = name },
        singleLine = true,
        // Its own text size, in a top bar too, which would give it a title's.
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.medium,
        // French words typed on an English keyboard mustn't be corrected into English ones.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        // Without the cross its room goes to the hint.
        trailingIcon = if (query.isEmpty()) null else ({
            Tip(stringResource(Res.string.settings_search_clear)) {
                IconButton(onClick = { onQuery("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.settings_search_clear))
                }
            }
        }),
        placeholder = { SearchHint(hint) },
    )
}

/**
 * What looks like a [SearchField] and opens the search page, where the typing is done. [oneLine]
 * keeps a short [hint] whole where other buttons share the line, a little smaller if it has to be.
 */
@Composable
fun SearchDoor(hint: String, onClick: () -> Unit, modifier: Modifier = Modifier, oneLine: Boolean = false) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth().semantics { role = Role.Button },
    ) {
        Row(
            Modifier.heightIn(min = OutlinedTextFieldDefaults.MinHeight).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val colors = MaterialTheme.colorScheme
            Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.onSurfaceVariant)
            if (oneLine) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) { SearchHint(hint) }
            } else {
                Text(hint, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** The **+** of Browse's pages, in their top bar. */
@Composable
fun AddCardButton(onClick: () -> Unit) {
    val label = stringResource(Res.string.action_add_card)
    BarButton(label, "plus", onClick) {
        Tip(label) { IconButton(onClick) { Icon(Icons.Outlined.Add, contentDescription = label) } }
    }
}
