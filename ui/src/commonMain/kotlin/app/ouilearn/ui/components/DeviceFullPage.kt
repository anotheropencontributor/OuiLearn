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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.ouilearn.data.FIRST_SPACE_NEEDED_MB
import app.ouilearn.data.SPACE_NEEDED_MB
import app.ouilearn.data.Settings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.full_advice
import app.ouilearn.ui.res.full_advice_computer
import app.ouilearn.ui.res.full_body
import app.ouilearn.ui.res.full_body_first
import app.ouilearn.ui.res.full_still
import app.ouilearn.ui.res.full_storage_settings
import app.ouilearn.ui.res.full_title
import app.ouilearn.ui.res.full_title_computer
import app.ouilearn.ui.res.full_trying
import app.ouilearn.ui.res.full_warning
import app.ouilearn.ui.res.unsaved_retry
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.stringResource

/** How long a try shows at least, so one that fails at once doesn't look like a dead button. */
private const val TRYING_MILLIS = 900L

/**
 * Stands in for the whole app while the device is too full to open the learner's data: what
 * happened, what to do, and a button that tries again. [retry] opens the data and says whether it
 * could, and the caller then shows the app. The page also tries by itself each time the learner
 * comes back to it, from deleting something say.
 *
 * [computer] chooses the words, and so does [first], for a learner who has no progress yet. [warnOfUninstalling] is for a device where uninstalling deletes the
 * progress. [openStorageSettings] is null where the system has no such page.
 */
@Composable
fun DeviceFullPage(
    settings: Settings,
    computer: Boolean,
    warnOfUninstalling: Boolean,
    retry: suspend () -> Boolean,
    first: Boolean = false,
    openStorageSettings: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val turn = remember { Mutex() }
    var trying by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun tryAgain() {
        if (trying) return
        trying = true
        scope.launch {
            try {
                val shown = launch { delay(TRYING_MILLIS) }
                val opened = turn.withLock { retry() }
                if (!opened) {
                    shown.join()
                    failed = true
                }
            } finally {
                trying = false
            }
        }
    }

    // The page has only just shown when this first runs, right after the start failed.
    var returning by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (returning && !trying && !turn.isLocked) scope.launch { val _ = turn.withLock { retry() } }
        returning = true
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = settings.wideLayout && maxWidth >= WIDE_SCREEN_DP.dp
        CompositionLocalProvider(LocalWideLayout provides wide, LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
                Box(if (wide) Modifier.widthIn(max = FocusWidth) else Modifier) {
                    EndPage(
                        foot = {
                            Attempt(trying, failed)
                            RetryButton(trying, ::tryAgain)
                            openStorageSettings?.let { open ->
                                FilledTonalButton(
                                    onClick = open,
                                    shapes = pressShapes(),
                                    border = panelOutline(),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) { Text(stringResource(Res.string.full_storage_settings), textAlign = TextAlign.Center) }
                            }
                        },
                        centred = true,
                    ) {
                        Column(Modifier.padding(top = Spacing.xl)) {
                            Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(40.dp))
                            Text(
                                stringResource(if (computer) Res.string.full_title_computer else Res.string.full_title),
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
                                modifier = Modifier.padding(top = Spacing.l).semantics { heading() },
                            )
                        }
                        Text(
                            if (first) stringResource(Res.string.full_body_first, FIRST_SPACE_NEEDED_MB) else stringResource(Res.string.full_body, SPACE_NEEDED_MB),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(stringResource(if (computer) Res.string.full_advice_computer else Res.string.full_advice), style = MaterialTheme.typography.bodyLarge)
                        if (warnOfUninstalling && !first) Text(stringResource(Res.string.full_warning), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

/**
 * What came of the last try, in a place that is kept free for it, so the page doesn't move. Its words
 * change with each try, which is what has a screen reader say them again after the second one.
 */
@Composable
private fun Attempt(trying: Boolean, failed: Boolean) {
    val words = when {
        trying -> stringResource(Res.string.full_trying)
        failed -> stringResource(Res.string.full_still)
        else -> ""
    }
    Text(
        words,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().then(
            if (words.isEmpty()) Modifier.clearAndSetSemantics {} else Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ),
    )
}

/** The page's one filled button. It stays enabled during a try, so the keyboard and a screen reader keep their place on it. */
@Composable
private fun RetryButton(trying: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trying && LocalAnimations.current) {
                CircularProgressIndicator(
                    Modifier.padding(end = Spacing.s).size(18.dp).clearAndSetSemantics {},
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                )
            }
            Text(stringResource(Res.string.unsaved_retry), textAlign = TextAlign.Center)
        }
    }
}
