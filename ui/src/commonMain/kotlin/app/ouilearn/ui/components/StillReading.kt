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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.phrase_loading
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** What a page shows, inside the [padding] of its Scaffold, until it has read what it is about. */
@Composable
fun StillReading(padding: PaddingValues) {
    if (!waitedFor(SLOW_MS)) return
    val loading = stringResource(Res.string.phrase_loading)
    Box(Modifier.padding(padding).fillMaxWidth().padding(Spacing.xl), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = loading })
    }
}

/** The thin bar where something on the page is still to come, as over the word list while it changes. */
@Composable
fun ComingBar(modifier: Modifier = Modifier) {
    if (!waitedFor(BAR_MS)) return
    val loading = stringResource(Res.string.phrase_loading)
    // The usual track has the colour of the panels that a bar can stand on.
    LinearProgressIndicator(modifier.fillMaxWidth().semantics { contentDescription = loading }, trackColor = LocalContentColor.current.copy(alpha = 0.12f))
}

/** Keeps the room of [content] while it is [waiting] to be read, with a [ComingBar] in it. */
@Composable
fun HeldPlace(waiting: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        Box(Modifier.heldBack(waiting)) { content() }
        if (waiting) Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterStart) { ComingBar(Modifier.widthIn(max = 160.dp)) }
    }
}

/** Whether the wait has been long enough for a sign that it goes on. */
@Composable
internal fun waitedLong(): Boolean = waitedFor(SLOW_MS)

@Composable
private fun waitedFor(millis: Long): Boolean {
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(millis)
        waited = true
    }
    return waited
}

/** A shorter wait shows nothing, since a sign would only flicker. */
private const val SLOW_MS = 400L
private const val BAR_MS = 250L
