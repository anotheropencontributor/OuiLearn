/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.tutorial

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.ouilearn.R
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs

private class Page(val title: Int, val body: Int, val tabIndex: Int)

/** In the order a new learner meets things: today's plan, a session, then each tab in turn. */
private val pages = listOf(
    Page(R.string.tour_today_title, R.string.tour_today_body, tabIndex = 0),
    Page(R.string.tour_srs_title, R.string.tour_srs_body, tabIndex = 0),
    Page(R.string.tour_grading_title, R.string.tour_grading_body, tabIndex = 0),
    Page(R.string.tour_states_title, R.string.tour_states_body, tabIndex = 2),
    Page(R.string.tour_more_title, R.string.tour_more_body, tabIndex = 1),
    Page(R.string.tour_settings_title, R.string.tour_settings_body, tabIndex = 4),
)

/** A short tour shown once after setup, and again from Settings. Every page can be skipped. */
@Composable
fun TutorialDialog(onDone: () -> Unit, onShowTab: (Int) -> Unit = {}) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val animate = LocalAnimations.current
    val ms = animMs(300)
    androidx.compose.runtime.LaunchedEffect(page) {
        onShowTab(pages[page].tabIndex)
    }
    fun finish() {
        onShowTab(0)
        onDone()
    }
    Dialog(onDismissRequest = ::finish, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.activity.compose.BackHandler(enabled = page > 0) { page-- }
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
        ) {
            // Swiping turns the pages too, like the Next and Back buttons.
            Column(
                Modifier
                    .sideSwipe(accepts = { (if (it == Swipe.Next) page + 1 else page - 1) in pages.indices }) {
                        page += if (it == Swipe.Next) 1 else -1
                    }
                    .padding(24.dp),
            ) {
                Text(
                    stringResource(R.string.tour_counter, page + 1, pages.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.heightIn(min = 8.dp))
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        if (animate) sideStep(targetState > initialState, ms) else EnterTransition.None togetherWith ExitTransition.None
                    },
                    label = "tour",
                ) { p ->
                    val scroll = rememberScrollState()
                    app.ouilearn.ui.components.ScrollCueBox(
                        state = scroll,
                        fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 420.dp),
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(scroll)
                                .padding(end = 8.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(stringResource(pages[p].title), style = MaterialTheme.typography.headlineSmall)
                            Text(stringResource(pages[p].body), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Spacer(Modifier.heightIn(min = 16.dp))
                Dots(page)
                Spacer(Modifier.heightIn(min = 16.dp))
                // The left button gives way first, so Next never breaks mid-word in French or at large text sizes.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val secondary = Modifier.weight(1f, fill = false).padding(end = 4.dp)
                    if (page < pages.lastIndex) {
                        TextButton(onClick = ::finish, modifier = secondary) { Text(stringResource(R.string.tour_skip)) }
                    } else if (page > 0) {
                        TextButton(onClick = { page-- }, modifier = secondary) { Text(stringResource(R.string.action_back)) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (page > 0 && page < pages.lastIndex) {
                            TextButton(onClick = { page-- }) { Text(stringResource(R.string.action_back)) }
                            Spacer(Modifier.width(4.dp))
                        }
                        Button(
                            onClick = { if (page < pages.lastIndex) page++ else finish() },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(if (page < pages.lastIndex) R.string.action_next else R.string.tour_done))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dots(page: Int) {
    val description = stringResource(R.string.tour_counter, page + 1, pages.size)
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
    ) {
        pages.indices.forEach { i ->
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (i == page) 8.dp else 6.dp)
                    .background(
                        if (i == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}
