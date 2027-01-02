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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.unsaved_body
import app.ouilearn.ui.res.unsaved_retry
import app.ouilearn.ui.res.unsaved_saved
import app.ouilearn.ui.res.unsaved_still
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** How long the notice says that everything is saved again before it goes. */
private const val SAVED_MILLIS = 3_000L

/**
 * [content], under a notice while a change the learner made couldn't be saved ([unsaved]). The notice
 * takes room of its own, so it covers neither the page's buttons nor its snackbar, and [retry] tries
 * the save again. Once it succeeds the notice says so for a moment.
 */
@Composable
fun UnsavedNotice(unsaved: Boolean, retry: suspend () -> Boolean, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(unsaved) }
    LaunchedEffect(unsaved) {
        if (!unsaved && shown) delay(SAVED_MILLIS)
        shown = unsaved
    }
    val visible = unsaved || shown
    // How far down the notice reaches as it opens and folds.
    var foot by remember { mutableIntStateOf(0) }
    Column(Modifier.fillPage().then(if (visible || foot > 0) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)) {
        Column(Modifier.onSizeChanged { foot = it.height }) { Unfold(visible) { Notice(unsaved, retry) } }
        // The notice stands under the status bar, or under the bar of a window on a tablet's desktop, so the
        // page must not leave room for what it has taken of it.
        Box(Modifier.weight(1f, fill = fillsPage).then(if (foot > 0) Modifier.consumeWindowInsets(WindowInsets.systemBars.only(WindowInsetsSides.Top).atMost(foot)) else Modifier)) { content() }
    }
}

/** These insets, with no more than [height] at the top. */
private fun WindowInsets.atMost(height: Int): WindowInsets = exclude(exclude(WindowInsets(top = height)))

@Composable
private fun Notice(unsaved: Boolean, retry: suspend () -> Boolean) {
    val scope = rememberCoroutineScope()
    var trying by remember { mutableStateOf(false) }
    var failedAgain by remember { mutableStateOf(false) }
    val message: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            Icon(if (unsaved) Icons.Outlined.ReportProblem else Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(
                stringResource(
                    when {
                        !unsaved -> Res.string.unsaved_saved
                        failedAgain -> Res.string.unsaved_still
                        else -> Res.string.unsaved_body
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = Spacing.m),
            )
        }
    }
    val button: @Composable (Modifier) -> Unit = { modifier ->
        TextButton(
            onClick = {
                trying = true
                scope.launch {
                    try {
                        failedAgain = !retry()
                    } finally {
                        trying = false
                    }
                }
            },
            enabled = !trying,
            modifier = modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(Res.string.unsaved_retry)) }
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = ReadableWidth)
            .fillMaxWidth()
            .padding(horizontal = Spacing.m, vertical = Spacing.s),
    ) {
        if (LocalWideLayout.current) {
            Row(Modifier.padding(start = Spacing.l, end = Spacing.s).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                message(Modifier.weight(1f).padding(vertical = Spacing.m))
                if (unsaved) button(Modifier.padding(start = Spacing.s))
            }
        } else {
            Column {
                message(Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = if (unsaved) 0.dp else Spacing.m))
                if (unsaved) button(Modifier.align(Alignment.End).padding(end = Spacing.s))
            }
        }
    }
}
