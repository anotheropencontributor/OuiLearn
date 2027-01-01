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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import kotlin.math.sin
import kotlin.random.Random

private class Piece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val drift: Float,
    val spin: Float,
    val size: Dp,
    val color: Color,
)

private const val DURATION_MS = 2600

/** A short burst of falling paper. Draws nothing when animations are off. */
@Composable
fun Confetti(trigger: Any, modifier: Modifier = Modifier) {
    val animate = LocalAnimations.current
    val scheme = MaterialTheme.colorScheme
    val palette = listOf(scheme.primary, scheme.tertiary, scheme.secondary, Color(0xFFF4B400), Color(0xFF0F9D58), Color(0xFFDB4437))
    val pieces = remember(trigger) {
        val random = Random(trigger.hashCode())
        List(90) {
            Piece(
                x = random.nextFloat(),
                delay = random.nextFloat() * 0.25f,
                speed = 0.6f + random.nextFloat() * 0.6f,
                drift = (random.nextFloat() - 0.5f) * 0.15f,
                spin = (random.nextFloat() - 0.5f) * 1080f,
                size = 5.dp + 5.dp * random.nextFloat(),
                color = palette[random.nextInt(palette.size)],
            )
        }
    }
    // Saved, so turning the device carries on from where the burst was instead of starting it again.
    var progress by rememberSaveable(trigger) { mutableFloatStateOf(0f) }
    val duration = animMs(DURATION_MS)
    LaunchedEffect(trigger, animate) {
        // Turned on later, animations don't bring back a burst that is over.
        if (!animate) progress = 1f
        val from = progress
        val start = withFrameNanos { it }
        while (progress < 1f) {
            withFrameNanos { now -> progress = (from + (now - start) / 1_000_000f / duration).coerceAtMost(1f) }
        }
    }
    // Read only while drawing, so the page around it isn't composed again for every frame.
    val over by remember(trigger) { derivedStateOf { progress >= 1f } }
    if (over || !animate) return
    Canvas(modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val t = ((progress - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEach
            val y = -0.05f * size.height + t * p.speed * size.height * 1.2f
            val x = (p.x + p.drift * t + 0.02f * sin(t * 12f + p.x * 6f)) * size.width
            val alpha = if (t > 0.8f) (1f - t) / 0.2f else 1f
            rotate(p.spin * t, Offset(x, y)) {
                val side = p.size.toPx()
                drawRect(p.color.copy(alpha = alpha), Offset(x - side / 2, y - side / 4), Size(side, side / 2))
            }
        }
    }
}
