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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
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
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PageWindowBar
import app.ouilearn.ui.components.SHEET_MARGIN
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.arrowsStartHere
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.inWords
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.onboarding.SetupColumn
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
        val inWindow = LocalPageWindow.current != null
        var roomInWindow by remember { mutableStateOf(true) }
        val room = if (inWindow) roomInWindow else window.height >= ROOM_FOR_STAIRS
        var there by rememberSaveable { mutableStateOf(false) }
        val leaves = there || moved && !room
        LaunchedEffect(leaves) {
            if (!leaves) return@LaunchedEffect
            if (there) delay(LANDED_MS)
            onClose()
        }
        // Text alone on the page needs a wider margin than panels do. A wide window has its own.
        val margin = if (LocalWideLayout.current) 0.dp else Spacing.s
        val told: @Composable ColumnScope.() -> Unit = {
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
        val fold = LocalFold.current
        val foot: @Composable () -> Unit = {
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
                if (inWindow) {
                    SideBySideOrStacked(spacing = Spacing.m) {
                        moveUp(Modifier)
                        stay(Modifier)
                    }
                } else if (!room && fold == null && window.width >= SIDE_BY_SIDE) {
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
        }
        if (inWindow) {
            StairsWindow(Modifier.padding(padding), onRoom = { roomInWindow = it }, told, foot) {
                LevelStairs(page, moved, played, height = null, onPlayed = { played = true }, onThere = { there = true })
            }
        } else {
            Box(Modifier.padding(padding).navigationBarsPadding().padding(horizontal = margin)) {
                if (room) {
                    SetupColumns(
                        about = { LevelStairs(page, moved, played, stairs, onPlayed = { played = true }, onThere = { there = true }) },
                        foot = { foot() },
                    ) { told() }
                } else if (fold != null) {
                    SetupColumns(about = { told() }, foot = { foot() }) {}
                } else {
                    // Two columns would leave the stairs' side empty.
                    SetupColumn(foot = { foot() }) { told() }
                }
            }
        }
    }
}

/**
 * The page in a window, which is only as high as it has to be. What it [told] comes first: the [stairs] over it
 * are as high as the rest of the window lets them be, and aren't there at all where that is too low.
 */
@Composable
private fun StairsWindow(modifier: Modifier, onRoom: (Boolean) -> Unit, told: @Composable ColumnScope.() -> Unit, foot: @Composable () -> Unit, stairs: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    val sides = Modifier.padding(horizontal = SHEET_MARGIN)
    Layout(
        listOf(
            { Box(sides) { stairs() } },
            {
                // The scrollbar is at the window's edge, beside the text and not on it.
                ScrollCueBox(scroll, MaterialTheme.colorScheme.background, endsBare = true) {
                    Column(Modifier.fillMaxWidth().verticalScroll(scroll).then(sides), content = told)
                }
            },
            { Box(sides, propagateMinConstraints = true) { foot() } },
        ),
        modifier.padding(bottom = SHEET_MARGIN),
    ) { (stairsOnes, textOnes, footOnes), constraints ->
        val gap = Spacing.xl.roundToPx()
        val wide = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
        val under = footOnes.single().measure(wide)
        val left = constraints.maxHeight - under.height - gap
        val text = textOnes.single().measure(wide.copy(maxHeight = left.coerceAtLeast(0)))
        val over = (left - text.height - gap).coerceAtMost(HIGHEST_IN_WINDOW.roundToPx())
        val fits = over >= LOWEST_IN_WINDOW.roundToPx()
        val top = if (fits) stairsOnes.single().measure(Constraints.fixed(constraints.maxWidth, over)) else null
        val start = if (top == null) 0 else over + gap
        layout(constraints.maxWidth, start + text.height + gap + under.height) {
            onRoom(fits)
            top?.place(0, 0)
            text.place(0, start)
            under.place(0, start + text.height + gap)
        }
    }
}

/** The part of the window the stairs take. */
private const val STAIRS = 0.34f
private val LOWEST_STAIRS = 130.dp
private val ROOM_FOR_STAIRS = 480.dp

/** The stairs in a window, with the names of the levels under them. */
private val LOWEST_IN_WINDOW = 165.dp
private val HIGHEST_IN_WINDOW = 280.dp

/** From this width, a window without room for the stairs has its two buttons on one line. */
private val SIDE_BY_SIDE = 600.dp

/** How long the learner stands on the next step before the page goes. */
private const val LANDED_MS = 350L
