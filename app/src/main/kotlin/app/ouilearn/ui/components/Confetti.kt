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

package app.ouilearn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import app.ouilearn.ui.theme.LocalAnimations
import kotlin.math.sin
import kotlin.random.Random

private class Piece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val drift: Float,
    val spin: Float,
    val size: Float,
    val color: Color,
)

/** A short burst of falling paper. Draws nothing when animations are off. */
@Composable
fun Confetti(trigger: Any, modifier: Modifier = Modifier, durationMs: Int = 2600) {
    if (!LocalAnimations.current) return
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
                size = 6f + random.nextFloat() * 8f,
                color = palette[random.nextInt(palette.size)],
            )
        }
    }
    var progress by remember(trigger) { mutableFloatStateOf(0f) }
    LaunchedEffect(trigger) {
        val start = withFrameNanos { it }
        while (progress < 1f) {
            withFrameNanos { now -> progress = ((now - start) / 1_000_000f / durationMs).coerceAtMost(1f) }
        }
    }
    if (progress >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val t = ((progress - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEach
            val y = -0.05f * size.height + t * p.speed * size.height * 1.2f
            val x = (p.x + p.drift * t + 0.02f * sin(t * 12f + p.x * 6f)) * size.width
            val alpha = if (t > 0.8f) (1f - t) / 0.2f else 1f
            rotate(p.spin * t, Offset(x, y)) {
                drawRect(p.color.copy(alpha = alpha), Offset(x - p.size / 2, y - p.size / 4), Size(p.size, p.size / 2))
            }
        }
    }
}
