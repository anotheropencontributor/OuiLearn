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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.data.DataServices
import app.ouilearn.data.FinishedPage
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PageWindowBar
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.arrowsStartHere
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.inWords
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.onboarding.SetupColumns
import app.ouilearn.ui.onboarding.SetupHeading
import app.ouilearn.ui.onboarding.SetupLine
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.level_finished_all
import app.ouilearn.ui.res.level_finished_at
import app.ouilearn.ui.res.level_finished_known
import app.ouilearn.ui.res.level_finished_last
import app.ouilearn.ui.res.level_finished_later
import app.ouilearn.ui.res.level_finished_most
import app.ouilearn.ui.res.level_finished_move
import app.ouilearn.ui.res.level_finished_title
import app.ouilearn.ui.res.offer_level_move
import app.ouilearn.ui.res.offer_level_stay
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

class LevelFinishedViewModel(private val data: DataServices, private val levels: List<Level>) : ViewModel() {
    private val _page = MutableStateFlow<FinishedPage?>(null)
    val page: StateFlow<FinishedPage?> = _page.asStateFlow()

    init {
        viewModelScope.launch { _page.value = data.finishedLevels.page(levels) }
    }

    fun shown() {
        data.scope.launch { data.finishedLevels.told(levels) }
    }

    fun moveUp(to: Level) {
        data.scope.launch { data.study.moveUp(data.settings, to) }
    }

    /** Today then doesn't ask the same thing again. */
    fun stay(next: Level) {
        data.scope.launch { data.study.stay(data.settings, next) }
    }
}

/**
 * Says that the words of [levels] are finished, once, over Today and never in the middle of a session. From the
 * learner's own level it asks whether to move up. Going back leaves that open, and Progress has it from then on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LevelFinishedPage(levels: List<Level>, onClose: () -> Unit) {
    val vm = appViewModel(key = "finished-$levels") { LevelFinishedViewModel(it, levels) }
    val found by vm.page.collectAsStateWithLifecycle()
    ComeInWith(ready = found != null)
    // The arrows choose, and Enter presses what they chose. By itself it only closes a page that asks nothing: it is
    // the key that led here from the end of the cards, and pressed once too often it would answer.
    val asksNothing = found?.let { it.next == null } == true
    KeyHandler(enabled = asksNothing) { event ->
        val enter = event.isPlainPress() && (event.key == Key.Enter || event.key == Key.NumPadEnter)
        if (enter) onClose()
        enter
    }
    // Kept here, so that a window that changes its size, and the page its columns, doesn't play it again.
    var played by rememberSaveable { mutableStateOf(false) }
    var moved by rememberSaveable { mutableStateOf(false) }
    PageScaffold(topBar = { LocalPageWindow.current?.let { PageWindowBar(it, "", onClose) } }) { padding ->
        val page = found ?: return@PageScaffold
        LaunchedEffect(Unit) { vm.shown() }
        val next = page.next
        val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.toSize().toDpSize() }
        // Large text needs the room more, and a low window has none for them.
        val stairs = (window.height * STAIRS / LocalDensity.current.fontScale.coerceAtLeast(1f)).coerceIn(LOWEST_STAIRS, if (LocalWideLayout.current) 340.dp else 260.dp)
        val room = window.height >= ROOM_FOR_STAIRS
        var there by rememberSaveable { mutableStateOf(false) }
        val leaves = there || moved && !room
        LaunchedEffect(leaves) {
            if (!leaves) return@LaunchedEffect
            if (there) delay(LANDED_MS)
            onClose()
        }
        // Text alone on the page needs a wider margin than panels do. A wide window has its own.
        val margin = if (LocalWideLayout.current) 0.dp else Spacing.s
        Box(Modifier.padding(padding).navigationBarsPadding().padding(horizontal = margin)) {
            SetupColumns(
                about = { if (room) LevelStairs(page, moved, played, stairs, onPlayed = { played = true }, onThere = { there = true }) },
                foot = {
                    if (next == null) {
                        Button(onClick = onClose, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).arrowsStartHere()) { Text(stringResource(Res.string.action_continue)) }
                    } else {
                        // Not greyed out once one is pressed: the page is about to go.
                        val moveUp: @Composable (Modifier) -> Unit = {
                            Button(onClick = { if (!moved) { moved = true; vm.moveUp(next) } }, shapes = pressShapes(), modifier = it.heightIn(min = 56.dp).arrowsStartHere()) {
                                Text(stringResource(Res.string.offer_level_move, next.name), textAlign = TextAlign.Center)
                            }
                        }
                        val stay: @Composable (Modifier) -> Unit = {
                            FilledTonalButton(onClick = { if (!moved) { vm.stay(next); onClose() } }, shapes = pressShapes(), border = panelOutline(), modifier = it.heightIn(min = 56.dp)) {
                                Text(stringResource(Res.string.offer_level_stay, page.at.name), textAlign = TextAlign.Center)
                            }
                        }
                        if (!room && window.width >= SIDE_BY_SIDE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                moveUp(Modifier.weight(1f))
                                stay(Modifier.weight(1f))
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                moveUp(Modifier.fillMaxWidth())
                                stay(Modifier.fillMaxWidth())
                            }
                        }
                    }
                },
            ) {
                SetupHeading(pluralStringResource(if (page.known == page.total) Res.plurals.level_finished_title else Res.plurals.level_finished_most, levels.size, inWords(levels.map { it.name })))
                SetupLine(
                    if (page.known == page.total) stringResource(Res.string.level_finished_all, grouped(page.total))
                    else stringResource(Res.string.level_finished_known, grouped(page.known), grouped(page.total)),
                )
                SetupLine(
                    when {
                        next != null -> stringResource(Res.string.level_finished_move, next.name)
                        page.at == Level.entries.last() && page.at in levels -> stringResource(Res.string.level_finished_last, page.at.name)
                        else -> stringResource(Res.string.level_finished_at, page.at.name)
                    },
                )
                if (next != null) SetupLine(stringResource(Res.string.level_finished_later))
            }
        }
    }
}

/** The part of the window the stairs take. */
private const val STAIRS = 0.34f
private val LOWEST_STAIRS = 130.dp
private val ROOM_FOR_STAIRS = 480.dp

/** From this width, a window without room for the stairs has its two buttons on one line. */
private val SIDE_BY_SIDE = 600.dp

/** How long the learner stands on the next step before the page goes. */
private const val LANDED_MS = 350L
