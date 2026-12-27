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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.data.Settings
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How long a try shows at least, so one that fails at once doesn't look like a dead button. */
private const val TRYING_MILLIS = 900L

/** The tries made from a [ProblemPage], one at a time, and what came of the last one. */
@Stable
class Attempts internal constructor(private val scope: CoroutineScope) {
    private val turn = Mutex()

    var running by mutableStateOf(false)
        private set

    /** What to say of the last try, or null when none has failed. */
    var answer by mutableStateOf<String?>(null)
        private set

    /** Makes a try for a button that was pressed. [attempt] says whether it worked, and [failed] is what to say if not. */
    fun make(failed: String, attempt: suspend () -> Boolean) = make { if (attempt()) null else failed }

    /** The same for one that can fail in several ways: [attempt] gives what to say of it, or null if it worked. */
    fun make(attempt: suspend () -> String?) {
        if (running) return
        running = true
        scope.launch {
            try {
                val shown = launch { delay(TRYING_MILLIS) }
                val failed = turn.withLock { attempt() }
                if (failed != null) {
                    shown.join()
                    answer = failed
                }
            } finally {
                running = false
            }
        }
    }

    /** Makes a try that nobody asked for, and says nothing of it. */
    fun makeQuietly(attempt: suspend () -> Boolean) {
        if (!running && !turn.isLocked) scope.launch { val _ = turn.withLock { attempt() } }
    }

    /** Says why something couldn't even be tried. */
    fun say(why: String) {
        answer = why
    }
}

@Composable
fun rememberAttempts(): Attempts {
    val scope = rememberCoroutineScope()
    return remember { Attempts(scope) }
}

/**
 * Stands in for the whole app when the learner's data can't be opened: what happened, in [lines], and
 * what to do, in [foot]. It needs neither the data nor readable settings; [settings] can be the defaults.
 * [more] is for what a line can't say, and stands under them.
 */
@Composable
fun ProblemPage(
    settings: Settings,
    icon: ImageVector,
    title: String,
    lines: List<String>,
    more: @Composable ColumnScope.() -> Unit = {},
    foot: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = settings.wideLayout && maxWidth >= WIDE_SCREEN_DP.dp
        CompositionLocalProvider(LocalWideLayout provides wide, LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
                Box(if (wide) Modifier.widthIn(max = FocusWidth) else Modifier) {
                    EndPage(foot = foot, centred = true) {
                        Column(Modifier.padding(top = Spacing.xl)) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp))
                            Text(
                                title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
                                modifier = Modifier.padding(top = Spacing.l).semantics { heading() },
                            )
                        }
                        for (line in lines) Text(line, style = MaterialTheme.typography.bodyLarge)
                        more()
                    }
                }
            }
        }
    }
}

/**
 * What came of the last try, or [trying] during one, in a place that is kept free for it, so the page
 * doesn't move. Its words change with each try, which is what has a screen reader say them again after
 * the second one.
 */
@Composable
fun AttemptLine(attempts: Attempts, trying: String) {
    val words = if (attempts.running) trying else attempts.answer.orEmpty()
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
fun AttemptButton(label: String, trying: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    EndButton(onClick, enabled = enabled) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trying && LocalAnimations.current) {
                CircularProgressIndicator(
                    Modifier.padding(end = Spacing.s).size(18.dp).clearAndSetSemantics {},
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                )
            }
            Text(label, textAlign = TextAlign.Center)
        }
    }
}

/** Another way on from a [ProblemPage], under its filled button. */
@Composable
fun OtherWay(label: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = pressShapes(),
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { Text(label, textAlign = TextAlign.Center) }
}
