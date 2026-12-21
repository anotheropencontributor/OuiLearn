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

package app.ouilearn.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.inter_italic
import app.ouilearn.ui.res.inter_medium
import app.ouilearn.ui.res.inter_regular
import app.ouilearn.ui.res.inter_semibold
import app.ouilearn.ui.res.literata_italic
import app.ouilearn.ui.res.literata_medium
import app.ouilearn.ui.res.literata_regular
import app.ouilearn.ui.res.literata_semibold
import org.jetbrains.compose.resources.Font

/** Literata, bundled with the app: French text, headings and large numbers. */
@Composable
fun literataFamily(): FontFamily = FontFamily(
    Font(Res.font.literata_regular, FontWeight.Normal),
    Font(Res.font.literata_italic, FontWeight.Normal, FontStyle.Italic),
    Font(Res.font.literata_medium, FontWeight.Medium),
    Font(Res.font.literata_semibold, FontWeight.SemiBold),
)

/** Inter, bundled with the app: the rest of the interface. */
@Composable
fun interFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_italic, FontWeight.Normal, FontStyle.Italic),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_semibold, FontWeight.SemiBold),
)

/**
 * The five text styles. Display and Title are set in Literata, the others in Inter, and the
 * Material type roles below all map onto one of them. These carry no font of their own, so screens
 * use the roles in MaterialTheme.typography: a style from here falls back to the system's font.
 */
object TypeScale {
    /** Large numbers, the greeting and headwords. */
    val Display = TextStyle(fontWeight = FontWeight.Medium, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.5).sp)

    /** Page and section titles. */
    val Title = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = 0.sp)

    /** Row titles, buttons and anything that needs weight. */
    val Strong = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.sp)

    /** Running text. */
    val Body = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.sp)

    /** Supporting text, labels, captions and tabs. */
    val Small = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp)
}

/** The Material type roles, set in the bundled fonts. */
@Composable
fun ouiLearnTypography(): Typography = typographyFor(serif = literataFamily(), sans = interFamily())

/** The Material type roles, each set to one of the five styles in [TypeScale]. */
fun typographyFor(serif: FontFamily, sans: FontFamily): Typography {
    val display = TypeScale.Display.copy(fontFamily = serif)
    val title = TypeScale.Title.copy(fontFamily = serif)
    val strong = TypeScale.Strong.copy(fontFamily = sans)
    val body = TypeScale.Body.copy(fontFamily = sans)
    val small = TypeScale.Small.copy(fontFamily = sans)
    return Typography(
        displayLarge = display,
        displayMedium = display,
        displaySmall = display,
        headlineLarge = display,
        headlineMedium = display,
        headlineSmall = title,
        titleLarge = title,
        titleMedium = strong,
        titleSmall = strong,
        bodyLarge = body,
        bodyMedium = body,
        bodySmall = small,
        labelLarge = strong,
        labelMedium = small,
        labelSmall = small,
    )
}

/** A headword on a card or a word page. Callers set the font to [LocalCardFont]. */
val HeadwordStyle = TypeScale.Display

/** A lesson sentence studied as a card: smaller than a headword, so it wraps over a few lines. */
val SentenceStyle = TextStyle(fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 34.sp)

/** French in running text: examples, lesson lines and conjugations. Callers set the font to [LocalCardFont]. */
val ExampleStyle = TextStyle(fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 24.sp)

/** Font for French text on cards, examples and lists: Literata by default, Inter if the learner prefers. */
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
