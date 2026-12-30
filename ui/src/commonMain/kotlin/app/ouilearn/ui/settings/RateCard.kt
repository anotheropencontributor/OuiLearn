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

package app.ouilearn.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.platform.Store
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.settings_rate
import app.ouilearn.ui.res.settings_rate_card_google
import app.ouilearn.ui.res.settings_rate_card_microsoft
import app.ouilearn.ui.res.settings_rate_open_google
import app.ouilearn.ui.res.settings_rate_open_microsoft
import app.ouilearn.ui.routine.PaleButton
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** Says once that the app can be rated in [store]. The way there is the same as from the row in **Help and about**. */
@Composable
internal fun RateCard(store: Store, onRate: () -> Unit, onClose: () -> Unit) {
    val (body, open) = when (store) {
        Store.GooglePlay -> Res.string.settings_rate_card_google to Res.string.settings_rate_open_google
        Store.MicrosoftStore -> Res.string.settings_rate_card_microsoft to Res.string.settings_rate_open_microsoft
    }
    Panel(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = 8.dp).semantics { isTraversalGroup = true }) {
        Box {
            Column(Modifier.fillMaxWidth().padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    // Beside the cross, which stands in the corner.
                    Text(stringResource(Res.string.settings_rate), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(end = 40.dp))
                    Text(
                        stringResource(body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PaleButton(stringResource(open), onClick = onRate)
            }
            val close = stringResource(Res.string.action_close)
            // A screen reader comes to it after what it closes.
            Box(Modifier.align(Alignment.TopEnd).semantics { traversalIndex = 1f }) {
                Tip(close) { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = close) } }
            }
        }
    }
}
