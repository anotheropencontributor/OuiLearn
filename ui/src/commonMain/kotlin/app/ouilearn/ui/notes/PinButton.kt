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

package app.ouilearn.ui.notes

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import app.ouilearn.data.NotePage
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.note_let_go
import app.ouilearn.ui.res.note_pin
import app.ouilearn.ui.res.note_unpin
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The pin on a yellow panel, which keeps its [french] in My notes with what [explains] it. A second press takes it out again. */
@Composable
fun PinButton(french: String, explains: String, page: NotePage) {
    val data = appContainer()
    val open = LocalOpenNotes.current ?: return
    val kept by produceState(false, french, page) { data.deck.notes.isKept(french, page).collect { value = it } }
    val label = stringResource(if (kept) Res.string.note_unpin else Res.string.note_pin)
    Tip(label) {
        IconToggleButton(
            checked = kept,
            onCheckedChange = { keep ->
                data.scope.launch {
                    if (keep) {
                        data.deck.notes.keep(french, explains, page)
                        open.offerTile()
                    } else {
                        open.sayDeleted(data.deck.notes.letGo(french, page), Res.string.note_let_go)
                    }
                }
            },
        ) {
            Icon(
                if (kept) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                contentDescription = label,
                tint = if (kept) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
