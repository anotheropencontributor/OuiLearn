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

package app.ouilearn.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.datastore.core.IOException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Readable
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ShortcutHint
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.onboarding.SetupNote
import app.ouilearn.ui.onboarding.scrollsAt
import app.ouilearn.ui.onboarding.setupTitle
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.key_enter
import app.ouilearn.ui.res.moved_again
import app.ouilearn.ui.res.moved_body
import app.ouilearn.ui.res.moved_open
import app.ouilearn.ui.res.moved_open_spoken
import app.ouilearn.ui.res.moved_practice
import app.ouilearn.ui.res.moved_practice_line
import app.ouilearn.ui.res.moved_progress
import app.ouilearn.ui.res.moved_progress_fewer
import app.ouilearn.ui.res.moved_progress_line
import app.ouilearn.ui.res.moved_search
import app.ouilearn.ui.res.moved_search_line
import app.ouilearn.ui.res.moved_situations
import app.ouilearn.ui.res.moved_situations_line
import app.ouilearn.ui.res.moved_title
import app.ouilearn.ui.res.moved_today
import app.ouilearn.ui.res.moved_today_line
import app.ouilearn.ui.res.setup_go
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/** About a large phone's height, so the button isn't far from the list on a tall tablet. */
private val TALLEST = 840.dp

/**
 * Where things went in 2.0.0, for someone who knew the app before. It opens over Today once, the first
 * time they get there themselves; from Settings, with [onBack], it can be read again.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovedPage(
    onBack: (() -> Unit)?,
    onToday: () -> Unit,
    onPractice: () -> Unit,
    onSituations: () -> Unit,
    onSearch: () -> Unit,
    onProgress: () -> Unit,
) {
    val container = appContainer()
    LaunchedEffect(Unit) {
        try {
            container.settings.record { it.copy(movedSeen = true) }
        } catch (_: IOException) {
            // The device is full, say. The page then comes back at the next start.
        }
    }
    // The number on Progress is lower for someone with words still being learned or marked "Not sure".
    val words by produceState<Pair<Int, Int>?>(null) {
        // At the first start after an update, the deck is still changing and progress is being copied to the split cards.
        container.deckReady.first { it }
        value = container.stats.wordsKnown() to container.stats.wordsStarted()
    }

    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    KeyHandler(enabled = lifecycle.isAtLeast(Lifecycle.State.RESUMED)) { event ->
        val enter = event.isPlainPress() && (event.key == Key.Enter || event.key == Key.NumPadEnter)
        if (enter) onToday()
        enter
    }

    PageScaffold(
        topBar = {
            if (onBack != null) {
                ScreenBar("", onBack = onBack) {
                    TopAppBar(
                        title = {},
                        navigationIcon = {
                            val back = stringResource(Res.string.action_back)
                            Tip(back) { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = back) } }
                        },
                    )
                }
            }
        },
    ) { padding ->
        Readable(FocusWidth) {
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(Modifier.heightIn(max = TALLEST).fillMaxSize().navigationBarsPadding()) {
                    val scroll = rememberScrollState()
                    val note = stringResource(Res.string.moved_again)
                    val noteScrolls = scrollsAt(this@BoxWithConstraints.maxHeight, scroll, note)
                    ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxWidth(), endsBare = true) {
                        BoxWithConstraints {
                            val page = maxHeight
                            Column(
                                Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = page).padding(horizontal = Spacing.xl, vertical = Spacing.l),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(stringResource(Res.string.moved_title), style = setupTitle, modifier = Modifier.semantics { heading() })
                                Text(stringResource(Res.string.moved_body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Spacing.s))
                                Spacer(Modifier.height(Spacing.l))
                                Moved(Icons.Outlined.WbSunny, stringResource(Res.string.moved_today), stringResource(Res.string.moved_today_line), onOpen = null)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Moved(Icons.Outlined.FitnessCenter, stringResource(Res.string.moved_practice), stringResource(Res.string.moved_practice_line), onPractice)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Moved(Icons.Outlined.QuestionAnswer, stringResource(Res.string.moved_situations), stringResource(Res.string.moved_situations_line), onSituations)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Moved(Icons.Outlined.Search, stringResource(Res.string.moved_search), stringResource(Res.string.moved_search_line), onSearch)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val fewer = words?.takeIf { (known, started) -> known < started }
                                Moved(
                                    Icons.Outlined.Insights,
                                    stringResource(Res.string.moved_progress),
                                    if (fewer == null) stringResource(Res.string.moved_progress_line)
                                    else stringResource(Res.string.moved_progress_fewer, grouped(fewer.first), grouped(fewer.second)),
                                    onProgress,
                                )
                                if (onBack == null && noteScrolls) SetupNote(note, Modifier.padding(top = Spacing.l))
                            }
                        }
                    }
                    Column(Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.m, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        Button(onClick = onToday, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text(stringResource(Res.string.setup_go), textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                            ShortcutHint(stringResource(Res.string.key_enter), Modifier.padding(start = Spacing.m), color = LocalContentColor.current.copy(alpha = 0.75f))
                        }
                        if (onBack == null && !noteScrolls) SetupNote(note)
                    }
                }
            }
        }
    }
}

@Composable
private fun Moved(icon: ImageVector, name: String, line: String, onOpen: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onOpen != null) {
            val spoken = stringResource(Res.string.moved_open_spoken, name)
            FilledTonalButton(onClick = onOpen, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = spoken }) {
                Text(stringResource(Res.string.moved_open))
            }
        }
    }
}
