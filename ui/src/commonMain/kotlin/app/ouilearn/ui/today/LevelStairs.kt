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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.data.FinishedPage
import app.ouilearn.ui.components.EmphasizedDecelerateEasing
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animMs

/**
 * The six levels as a staircase, each step filled as far as its words are known. The steps just finished
 * fill up and get their tick, unless that has [played], and the learner stands on the step of their level.
 * Once they have [moved], they hop to the next one and [onThere] is called. The last level has a flag instead.
 * Without a [height] of their own they take the room they are given.
 */
@Composable
internal fun LevelStairs(page: FinishedPage, moved: Boolean, played: Boolean, height: Dp?, onPlayed: () -> Unit, onThere: () -> Unit, modifier: Modifier = Modifier) {
    val animate = LocalAnimations.current
    val still = !animate || played
    val fill = remember { Animatable(if (still) 1f else 0f) }
    val tick = remember { Animatable(if (still) 1f else 0f) }
    val hop = remember { Animatable(0f) }
    val fillFor = animMs(FILL_MS)
    val hopFor = animMs(HOP_MS)
    val pop = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        // The page has come in by then, so that the two don't move at once.
        if (fill.value < 1f) fill.animateTo(1f, tween(fillFor, delayMillis = fillFor / 2, easing = EmphasizedDecelerateEasing))
        if (tick.value < 1f) tick.animateTo(1f, pop)
        onPlayed()
    }
    LaunchedEffect(moved) {
        if (!moved) return@LaunchedEffect
        if (animate) hop.animateTo(1f, tween(hopFor, easing = FastOutSlowInEasing))
        onThere()
    }
    val colors = MaterialTheme.colorScheme
    val levels = Level.entries
    val stands = page.next?.takeIf { moved && !animate } ?: page.at
    // The title beside it says all of this.
    Column(modifier.fillMaxWidth().clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Canvas(Modifier.fillMaxWidth().then(if (height == null) Modifier.weight(1f) else Modifier.height(height))) {
            val gap = GAP.toPx()
            val wide = (size.width - gap * (levels.size - 1)) / levels.size
            val stairs = size.height - ABOVE.toPx()
            fun step(i: Int): Rect {
                val high = stairs * (LOWEST + (1f - LOWEST) * i / (levels.size - 1))
                return Rect(Offset(i * (wide + gap), size.height - high), Size(wide, high))
            }
            for ((i, level) in levels.withIndex()) {
                val step = step(i)
                val now = level in page.levels
                val share = page.shares[level] ?: 0f
                val filled = if (now) fill.value else share
                val shape = Path().apply { addRoundRect(RoundRect(step, CornerRadius(CORNER.toPx()))) }
                clipPath(shape) {
                    drawRect(colors.surfaceContainerHighest, step.topLeft, step.size)
                    drawRect(colors.primary, Offset(step.left, step.bottom - step.height * filled), Size(step.width, step.height * filled))
                }
                if (level == page.next) drawPath(shape, colors.primary, style = Stroke(OUTLINE.toPx()))
                if (share >= 1f) drawTick(Offset(step.center.x, step.top + minOf(TICK_DOWN.toPx(), step.height / 2)), colors.onPrimary, if (now) tick.value else 1f)
            }
            val from = step(stands.ordinal)
            if (stands == levels.last() && stands in page.levels) {
                drawFlag(from.topCenter, colors.primary, tick.value)
            } else {
                val to = page.next?.let { step(it.ordinal) } ?: from
                val t = hop.value
                val radius = BALL.toPx()
                val up = 4 * t * (1 - t) * HOP_HEIGHT.toPx()
                val at = Offset(from.center.x + (to.center.x - from.center.x) * t, from.top + (to.top - from.top) * t - up - radius - ON_THE_STEP.toPx())
                drawCircle(colors.primary, radius, at)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            levels.forEach { level ->
                val own = level in page.levels
                Text(
                    level.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (own) FontWeight.Bold else null,
                    color = if (own) colors.onBackground else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun DrawScope.drawTick(centre: Offset, color: Color, size: Float) {
    if (size <= 0f) return
    val r = 6.dp.toPx() * size
    val path = Path().apply {
        moveTo(centre.x - r, centre.y)
        lineTo(centre.x - r * 0.25f, centre.y + r * 0.75f)
        lineTo(centre.x + r, centre.y - r * 0.7f)
    }
    drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A flag on its pole, which grows out of [foot]. */
private fun DrawScope.drawFlag(foot: Offset, color: Color, grown: Float) {
    if (grown <= 0f) return
    val pole = 38.dp.toPx() * grown
    val top = foot.y - pole
    drawLine(color, foot, Offset(foot.x, top), 3.dp.toPx(), StrokeCap.Round)
    val flag = Path().apply {
        moveTo(foot.x, top)
        lineTo(foot.x + 22.dp.toPx() * grown, top + 8.dp.toPx() * grown)
        lineTo(foot.x, top + 16.dp.toPx() * grown)
        close()
    }
    drawPath(flag, color)
    drawPath(flag, color, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
}

private const val FILL_MS = 800
private const val HOP_MS = 450
private val GAP = 6.dp
private val CORNER = 10.dp

/** Room over the last step for the flag, or for the hop onto it. */
private val ABOVE = 48.dp
private val HOP_HEIGHT = 18.dp

/** How high the first step is, as a part of the last. */
private const val LOWEST = 0.24f
private val BALL = 9.dp
private val ON_THE_STEP = 3.dp
private val OUTLINE = 2.dp
private val TICK_DOWN = 20.dp
