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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_start
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * Everything a trainer can be told, in a page that scrolls over its **Start practising** button.
 * [problem] says why it can't start.
 */
@Composable
fun SetupPage(ready: Boolean, onStart: () -> Unit, problem: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize()) {
        ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 20.dp, end = 20.dp, bottom = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = content,
            )
        }
        Column(Modifier.pageFoot().padding(horizontal = 20.dp, vertical = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (problem != null) Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            Button(onClick = onStart, shapes = pressShapes(), enabled = ready, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(Res.string.conj_start))
            }
        }
    }
}

@Composable
fun SetupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp).semantics { heading() },
    )
}

/** One of several choices, of which one is [selected]. */
@Composable
fun OptionRow(title: String, summary: String?, selected: Boolean, onSelect: () -> Unit) {
    SetupRow(Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)) {
        RadioButton(selected = selected, onClick = null)
        SetupText(title, summary, Modifier.padding(start = 10.dp))
    }
}

@Composable
fun CheckRow(title: String, summary: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    SetupRow(Modifier.toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        SetupText(title, summary, Modifier.padding(start = 10.dp))
    }
}

/** A switch among these options, in their type, starting at the page's edge like the headings. */
@Composable
fun SwitchOption(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SetupRow(Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange)) {
        SetupText(title, summary, Modifier.padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SetupRow(press: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().bleed(Spacing.s).clip(MaterialTheme.shapes.medium).heightIn(min = 48.dp).then(press).padding(horizontal = Spacing.s, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RowScope.SetupText(title: String, summary: String?, modifier: Modifier) {
    Column(Modifier.weight(1f).then(modifier), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
