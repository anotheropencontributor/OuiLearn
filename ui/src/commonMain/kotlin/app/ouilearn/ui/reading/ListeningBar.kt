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

package app.ouilearn.ui.reading

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.ouilearn.core.reading.HeardPlace
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.listen_place
import app.ouilearn.ui.res.reading_paragraph_of
import app.ouilearn.ui.theme.LocalAnimations
import kotlin.math.abs
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * How far the voice is in the text, with a gap between two paragraphs. A tap, a drag, or an arrow key goes to
 * the sentence there. The bar is in the middle of its room, or [low] in it, with words above. [aimed] is where
 * a finger that is still down would go, and [onAim] tells it.
 */
@Composable
internal fun ListeningBar(ui: ListeningUi, listening: Listening, aimed: HeardPlace?, onAim: (HeardPlace?) -> Unit, modifier: Modifier = Modifier, low: Boolean = false) {
    val text = listening.text
    val animate = LocalAnimations.current
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val shown = remember(listening) { Animatable(text.along(listening.place())) }
    LaunchedEffect(ui, text, animate, aimed) {
        // Let go, the handle goes on from where the finger left it.
        if (aimed != null) return@LaunchedEffect shown.snapTo(text.along(aimed))
        // Once the voice is closed, the bar stays as it is while its panel goes.
        while (listening.state.value != null) {
            // Without animations it goes from one sentence to the next. A paragraph heard by itself pauses at its end.
            val to = text.along(listening.place().let { if (animate || !ui.playing) it else text.sentence(it) })
            if (animate && abs(to - shown.value) > LEAP) shown.animateTo(to, spring) else shown.snapTo(to)
            if (!ui.playing) break
            delay(LOOK_AGAIN_MS)
        }
    }

    val aim by rememberUpdatedState(onAim)
    val name = stringResource(Res.string.listen_place)
    val at = stringResource(Res.string.reading_paragraph_of, (aimed?.paragraph ?: ui.at) + 1, text.paragraphs.size)
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val borders = text.borders
    Canvas(
        modifier
            .semantics {
                contentDescription = name
                stateDescription = at
                progressBarRangeInfo = ProgressBarRangeInfo(text.along(ui.place), 0f..1f)
                setProgress { asked ->
                    // A screen reader asks for a little further than the value above, which can be in the same
                    // sentence, or behind a voice that has read on since.
                    val here = text.sentence(listening.place())
                    val there = text.at(asked)
                    val to = if (asked > text.along(ui.place)) {
                        there.takeIf { text.along(it) > text.along(here) } ?: text.next(here)
                    } else {
                        there.takeIf { text.along(it) < text.along(here) } ?: text.previous(listening.place())
                    }
                    to?.let(listening::moveTo)
                    to != null
                }
            }
            .onKeyEvent { event ->
                val step = when (event.key) {
                    Key.DirectionLeft -> text::previous
                    Key.DirectionRight -> text::next
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) step(listening.place())?.let(listening::moveTo)
                true
            }
            .focusable(interactionSource = source)
            .pointerInput(text) {
                fun under(x: Float) = text.at((x - BAR_ENDS.toPx()) / (size.width - 2 * BAR_ENDS.toPx()))
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var to = under(down.position.x)
                    aim(to)
                    try {
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        val lifted = if (drag == null) {
                            currentEvent.changes.firstOrNull { it.id == down.id }?.let { !it.pressed && !it.isConsumed } == true
                        } else {
                            to = under(drag.position.x)
                            aim(to)
                            horizontalDrag(drag.id) {
                                to = under(it.position.x)
                                aim(to)
                                it.consume()
                            }
                        }
                        if (lifted) listening.moveTo(to)
                    } finally {
                        // Also when the bar goes from under the finger, as it does for a call on a phone on its side.
                        aim(null)
                    }
                }
            },
    ) {
        val thumb = BAR_ENDS.toPx()
        val width = size.width - 2 * thumb
        val height = TRACK.toPx()
        val middle = if (low) size.height - thumb - 3.dp.toPx() else size.height / 2
        val top = middle - height / 2
        val x = thumb + (aimed?.let(text::along) ?: shown.value).coerceIn(0f, 1f) * width
        // In a long text the gaps would leave more holes than bar.
        val gap = if (width / text.paragraphs.size > NARROWEST.toPx()) GAP.toPx() else 0f
        val ends = listOf(0f) + (if (gap > 0f) borders else emptyList()) + 1f
        fun track(color: Color) = ends.zipWithNext { from, to ->
            val start = thumb + from * width + if (from > 0f) gap / 2 else 0f
            val end = thumb + to * width - if (to < 1f) gap / 2 else 0f
            drawRoundRect(color, Offset(start, top), Size((end - start).coerceAtLeast(1f), height), CornerRadius(height / 2))
        }
        track(colors.outlineVariant)
        clipRect(right = x) { track(colors.primary) }
        drawCircle(colors.primary, if (aimed != null) thumb else thumb * 0.8f, Offset(x, middle))
        if (focused) drawCircle(colors.primary, thumb + 3.dp.toPx(), Offset(x, middle), style = Stroke(2.dp.toPx()))
    }
}

/** Half the width of the round handle, which reaches past the line by as much at both ends. */
internal val BAR_ENDS = 9.dp
private val TRACK = 6.dp
private val GAP = 3.dp
private val NARROWEST = 10.dp

/** A move by more than this part of the text is a jump, which slides. Anything less follows the voice. */
private const val LEAP = 0.03f
internal const val LOOK_AGAIN_MS = 100L
