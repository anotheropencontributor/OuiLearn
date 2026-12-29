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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.shortcuts_either
import app.ouilearn.ui.res.shortcuts_title
import org.jetbrains.compose.resources.stringResource

/**
 * Every keyboard shortcut, grouped by where it works, as [AppShortcuts] lists them. Each row reads
 * as one line to a screen reader: what it does, then its keys.
 */
@Composable
fun ShortcutSheet(onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.shortcuts_title)) },
        text = {
            val scroll = rememberScrollState()
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(
                    // With a mouse the scrollbar sits over the right edge, where the keys end.
                    Modifier.verticalScroll(scroll).widthIn(min = 320.dp).padding(end = if (pointsWithMouse()) 16.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppShortcuts.shown(desktop = pointsWithMouse()).forEach { group ->
                        Text(
                            stringResource(group.title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
                        )
                        group.shortcuts.forEach { shortcut -> ShortcutRow(shortcut) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_close)) } },
    )
}

@Composable
private fun ShortcutRow(shortcut: Shortcut) {
    val label = stringResource(shortcut.label)
    val keys = shortcut.keys.map { keyLabel(it) }
    val either = stringResource(Res.string.shortcuts_either)
    val spoken = label + ", " + keys.reduce { a, b -> either.replace("%1\$s", a).replace("%2\$s", b) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            keys.forEach { KeyCap(it) }
        }
    }
}

@Composable
internal fun KeyCap(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}
