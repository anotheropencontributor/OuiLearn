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

package app.ouilearn.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val base = Typography()

/** Serif for headlines, to match the French headwords; the system sans for everything you read quickly. */
val Typography = base.copy(
    displaySmall = base.displaySmall.copy(fontFamily = FontFamily.Serif),
    headlineLarge = base.headlineLarge.copy(fontFamily = FontFamily.Serif),
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Medium),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(letterSpacing = 0.sp),
)

val HeadwordStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Medium,
    fontSize = 34.sp,
    lineHeight = 40.sp,
)

val ExampleStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontSize = 17.sp,
    lineHeight = 24.sp,
)

/** Font for French text on cards, examples and lists. Serif by default, sans-serif if the learner prefers. */
val LocalCardFont = staticCompositionLocalOf<FontFamily> { FontFamily.Serif }

/** False when the learner turned animations off, or the system's animator scale is zero. */
val LocalAnimations = staticCompositionLocalOf { true }

/** Multiplies animation lengths: below 1 is quicker, above 1 is calmer. */
val LocalAnimationSpeed = staticCompositionLocalOf { 1f }

/** False when the learner turned swipe gestures off in Settings. */
val LocalSwipeGestures = staticCompositionLocalOf { true }

/** An animation length in milliseconds, adjusted to the learner's animation speed. */
@Composable
fun animMs(base: Int): Int = (base * LocalAnimationSpeed.current).toInt().coerceAtLeast(1)

/**
 * A spring adjusted to the learner's animation speed. A spring has no fixed length: it settles in a
 * time proportional to one over the square root of its stiffness, so dividing the stiffness by the
 * square of the speed factor stretches it by the same factor as [animMs].
 */
@Composable
fun <T> animSpring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    stiffness: Float = Spring.StiffnessMedium,
    visibilityThreshold: T? = null,
): SpringSpec<T> {
    val factor = LocalAnimationSpeed.current.coerceAtLeast(0.1f)
    return spring(dampingRatio, stiffness / (factor * factor), visibilityThreshold)
}
