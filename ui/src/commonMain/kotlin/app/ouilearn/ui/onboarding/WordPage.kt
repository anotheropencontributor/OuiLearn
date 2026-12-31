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

package app.ouilearn.ui.onboarding

import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.ouilearn.core.srs.Rating
import app.ouilearn.ui.components.EntryMeaning
import app.ouilearn.ui.components.ExampleQuote
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.KeyHint
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.pageFoot
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.waitedLong
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.res.setup_tip_back
import app.ouilearn.ui.res.setup_tip_back_title
import app.ouilearn.ui.res.setup_tip_front
import app.ouilearn.ui.res.setup_tip_front_title
import app.ouilearn.ui.res.study_show_answer
import app.ouilearn.ui.res.today_loading_line
import app.ouilearn.ui.res.today_loading_title
import app.ouilearn.ui.study.RatingBar
import app.ouilearn.ui.study.StudyUiState
import app.ouilearn.ui.study.rememberSettled
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.screenSpring
import org.jetbrains.compose.resources.stringResource

/** How much of the page is above the word while its answer is hidden, as on a study card. */
private const val LEAD = 0.2f

/** The first word, on a card like the ones to come, with a tip for each of its sides. */
@Composable
internal fun WordPage(first: FirstWord?, saving: Boolean, keys: Boolean, onSpeak: (String) -> Unit, onAnswer: (Rating, shownAt: Long) -> Unit) {
    var last by remember { mutableStateOf(first) }
    if (first != null) last = first
    OnceThere(first != null, coming = { Preparing() }) { last?.let { WordCard(it, saving, keys && first != null, onSpeak, onAnswer) } }
}

@Composable
private fun WordCard(first: FirstWord, saving: Boolean, keys: Boolean, onSpeak: (String) -> Unit, onAnswer: (Rating, shownAt: Long) -> Unit) {
    val (entry, card, settings, intervals) = first
    var revealed by rememberSaveable(entry.id) { mutableStateOf(false) }
    val clock = appContainer().answerClock
    val shownAt by rememberSaveable(entry.id) { mutableLongStateOf(clock.now()) }
    val haptics = rememberHaptics(settings.haptics)
    // The buttons only stop answering while the grade is saved. Greyed out for that instant, they flickered.
    fun answer(rating: Rating) {
        if (saving) return
        haptics.answer(rating != Rating.Again)
        onAnswer(rating, shownAt)
    }
    KeyHandler(enabled = keys && !saving) { event ->
        if (!event.isPlainPress()) return@KeyHandler false
        if (!revealed) {
            val show = event.key == Key.Spacebar || event.key == Key.Enter || event.key == Key.NumPadEnter
            if (show) revealed = true
            return@KeyHandler show
        }
        val rating = when (event.key) {
            Key.One, Key.NumPad1 -> Rating.Again
            Key.Two, Key.NumPad2 -> Rating.Hard
            Key.Three, Key.NumPad3 -> Rating.Good
            Key.Four, Key.NumPad4 -> Rating.Easy
            else -> return@KeyHandler false
        }
        answer(rating)
        true
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.setupPage()) {
            val scroll = rememberScrollState()
            ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxWidth()) {
                BoxWithConstraints {
                    val spec = if (LocalAnimations.current) screenSpring(LocalAnimationSpeed.current, Dp.VisibilityThreshold) else snap()
                    val lead by animateDpAsState(if (revealed) Spacing.xl else maxOf(Spacing.xl, maxHeight * LEAD), spec, label = "lead")
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = SETUP_EDGE, vertical = Spacing.s),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.height(lead))
                        Headword(entry, settings, onSpeak, new = true)
                        Unfold(revealed) {
                            Column(Modifier.padding(top = Spacing.xl)) {
                                // The rest of a card's back waits for the cards to come.
                                EntryMeaning(entry, settings, Modifier.fillMaxWidth(), centred = true)
                                entry.examplesFor(settings.region, settings.showOtherRegion).firstOrNull()?.let { ExampleQuote(it, settings, onSpeak, Modifier.padding(top = Spacing.xl)) }
                            }
                        }
                    }
                }
            }
            Column(Modifier.pageFoot().fillMaxWidth().padding(start = SETUP_EDGE, end = SETUP_EDGE, top = Spacing.m, bottom = Spacing.l)) {
                if (revealed) {
                    SetupTip(stringResource(Res.string.setup_tip_back_title), stringResource(Res.string.setup_tip_back), pointsDown = false)
                    Spacer(Modifier.height(Spacing.l))
                    RatingBar(StudyUiState(loading = false, settings = settings, card = card, entry = entry, revealed = true, intervals = intervals), { answer(it) })
                } else {
                    val settled = rememberSettled()
                    SetupTip(stringResource(Res.string.setup_tip_front_title), stringResource(Res.string.setup_tip_front), pointsDown = true)
                    Spacer(Modifier.height(Spacing.xs))
                    Button(onClick = { if (settled()) revealed = true }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(stringResource(Res.string.study_show_answer), textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                        KeyHint(stringResource(Res.string.key_space), Modifier.padding(start = Spacing.m))
                    }
                }
            }
        }
    }
}

/**
 * The cards are still being put in place, which a slow phone takes some seconds for on its first start.
 * Once they are, one card is there so soon that saying so would only flicker.
 */
@Composable
private fun Preparing() {
    val deckReady = appContainer().deckReady
    val installing = remember { !deckReady.value }
    if (!installing && !waitedLong()) return
    Column(
        Modifier.fillMaxSize().padding(SETUP_EDGE),
        verticalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.today_loading_title), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(stringResource(Res.string.today_loading_line), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        LinearProgressIndicator(Modifier.widthIn(max = 240.dp).fillMaxWidth().padding(top = Spacing.s))
    }
}

@Composable
private fun SetupTip(title: String, line: String, pointsDown: Boolean) {
    Surface(
        shape = if (pointsDown) TipShape else MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Column(
            Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = if (pointsDown) Spacing.m + TIP else Spacing.m),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(line, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val TIP = 10.dp

/** A panel with a point under its middle, at the button it is about. */
private object TipShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tip = with(density) { TIP.toPx() }
        val corner = with(density) { 16.dp.toPx() }
        val foot = size.height - tip
        val panel = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, foot, CornerRadius(corner))) }
        val point = Path().apply {
            moveTo(size.width / 2 - tip * 1.2f, foot - 1f)
            lineTo(size.width / 2, size.height)
            lineTo(size.width / 2 + tip * 1.2f, foot - 1f)
            close()
        }
        return Outline.Generic(Path().apply { op(panel, point, PathOperation.Union) })
    }
}
