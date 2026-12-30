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

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleThemeConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.ouilearn.data.CardFont
import app.ouilearn.data.Palette
import app.ouilearn.data.Settings
import app.ouilearn.data.ThemeMode
import app.ouilearn.ui.platform.letDialogsMove
import kotlin.math.roundToInt

private val ClassicLight = lightColorScheme(
    primary = Color(0xFF34569A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF001A43),
    secondary = Color(0xFF575E71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBE2F9),
    onSecondaryContainer = Color(0xFF141B2C),
    tertiary = Color(0xFF9C4239),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDAD5),
    onTertiaryContainer = Color(0xFF410001),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1A1B21),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF1A1B21),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44464F),
    outline = Color(0xFF757780),
    outlineVariant = Color(0xFFC5C6D0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F3FA),
    surfaceContainer = Color(0xFFEEEDF4),
    surfaceContainerHigh = Color(0xFFE8E7EF),
    surfaceContainerHighest = Color(0xFFE3E2E9),
    inverseSurface = Color(0xFF2F3036),
    inverseOnSurface = Color(0xFFF1F0F7),
    inversePrimary = Color(0xFFAFC6FF),
)

private val ClassicDark = darkColorScheme(
    primary = Color(0xFFAFC6FF),
    onPrimary = Color(0xFF032D6A),
    primaryContainer = Color(0xFF1A3E81),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFBFC6DC),
    onSecondary = Color(0xFF293042),
    secondaryContainer = Color(0xFF3F4759),
    onSecondaryContainer = Color(0xFFDBE2F9),
    tertiary = Color(0xFFFFB4A9),
    onTertiary = Color(0xFF5F1510),
    tertiaryContainer = Color(0xFF7E2B24),
    onTertiaryContainer = Color(0xFFFFDAD5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE3E2E9),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE3E2E9),
    surfaceVariant = Color(0xFF44464F),
    onSurfaceVariant = Color(0xFFC5C6D0),
    outline = Color(0xFF8F9099),
    outlineVariant = Color(0xFF44464F),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF1A1B21),
    surfaceContainer = Color(0xFF1E1F25),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
    inverseSurface = Color(0xFFE3E2E9),
    inverseOnSurface = Color(0xFF2F3036),
    inversePrimary = Color(0xFF34569A),
)

/** The colours of [palette], in dark or light mode. */
fun paletteScheme(palette: Palette, dark: Boolean): ColorScheme =
    if (palette == Palette.Classic) {
        if (dark) ClassicDark else ClassicLight
    } else {
        GeneratedSchemes.getValue(palette).let { if (dark) it.second else it.first }
    }

/** Whether [settings] ask for dark colours, given whether the phone itself is in dark mode. */
fun isDark(settings: Settings, systemDark: Boolean): Boolean = when (settings.theme) {
    ThemeMode.System -> systemDark
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/**
 * The colours the app draws with for [settings]. [dynamic] is the colour scheme taken from the
 * wallpaper, where the system offers one.
 */
fun colorScheme(settings: Settings, dark: Boolean, dynamic: ColorScheme?): ColorScheme {
    var scheme = if (settings.dynamicColor && dynamic != null) dynamic else paletteScheme(settings.palette, dark)
    if (dark && settings.pureBlack) scheme = scheme.black()
    if (settings.highContrast) scheme = scheme.contrasted()
    return scheme
}

/** The colours taken from the wallpaper, or null where the system has none. */
@Composable
expect fun dynamicColorScheme(dark: Boolean): ColorScheme?

/** Whether the system plays animations (they can be switched off in its accessibility settings). */
@Composable
expect fun systemAnimations(): Boolean

/**
 * This density with text [scale] times as large. From Android 14, large text grows less than small
 * text when the phone's own text size is raised, along a curve picked by [Density.fontScale]. Text goes
 * through the phone's curve first, so a heading grows here as much as the words under it.
 */
internal fun Density.withTextScale(scale: Float): Density = if (scale == 1f) this else TextScaledDensity(this, scale)

private data class TextScaledDensity(private val device: Density, private val scale: Float) : Density by device {
    override val fontScale get() = device.fontScale * scale

    override fun TextUnit.toDp(): Dp = with(device) { toDp() * scale }

    override fun TextUnit.toPx(): Float = with(device) { toPx() * scale }

    override fun TextUnit.roundToPx(): Int = toPx().roundToInt()

    override fun Dp.toSp(): TextUnit = with(device) { (this@toSp / scale).toSp() }

    override fun Float.toSp(): TextUnit = with(device) { (this@toSp / scale).toSp() }

    override fun Int.toSp(): TextUnit = toFloat().toSp()
}

@Composable
fun OuiLearnTheme(settings: Settings, systemDark: Boolean = isSystemInDarkTheme(), zoom: PageZoom? = null, content: @Composable () -> Unit) {
    val dark = isDark(settings, systemDark)
    val scheme = colorScheme(settings, dark, dynamicColorScheme(dark))

    val density = LocalDensity.current
    val animations = settings.animations && systemAnimations()
    letDialogsMove(animations)
    // The size can come from a computer's backup, where it goes further.
    val textScale = zoom?.text ?: settings.uiTextScale.coerceAtMost(LARGEST_TEXT)
    CompositionLocalProvider(
        LocalPageZoom provides zoom,
        LocalAnimations provides animations,
        LocalAnimationSpeed provides settings.animationSpeed.factor,
        LocalSwipeGestures provides settings.swipeGestures,
        LocalDensity provides remember(density, textScale, zoom) {
            (if (zoom == null || zoom.zoom == 1f) density else Density(density.density * zoom.zoom, density.fontScale)).withTextScale(textScale)
        },
        LocalAppTextScale provides textScale,
        LocalHighContrast provides settings.highContrast,
        LocalAccents provides remember(scheme) { accentsFor(scheme) },
        LocalCardFont provides if (settings.cardFont == CardFont.Serif) literataFamily() else interFamily(),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            motionScheme = ouiLearnMotionScheme(animations, settings.animationSpeed.factor),
            typography = ouiLearnTypography(),
            shapes = OuiLearnShapes,
        ) {
            // The keyboard's focus gets a ring, since Material's usual tint is hard to see. Rows have rounded corners.
            // Its second line, inside the first, shows it on a button of the ring's own colour.
            CompositionLocalProvider(
                LocalRippleThemeConfiguration provides FOCUS_RING,
                LocalRippleConfiguration provides remember(scheme) {
                    RippleConfiguration(focus = RippleConfiguration.Focus.InsetRing(scheme.primary, scheme.onPrimary))
                },
                LocalIndication provides ripple(focusRingShape = OuiLearnShapes.medium),
                content = content,
            )
        }
    }
}

private val FOCUS_RING = RippleThemeConfiguration(
    RippleThemeConfiguration.Focus.InsetRing(outerStrokeInset = 0.dp, outerStrokeWidth = 3.dp, innerStrokeInset = 2.dp, innerStrokeWidth = 3.dp),
)

private fun ColorScheme.black() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF141418),
    surfaceContainer = Color(0xFF1B1B20),
    surfaceContainerHigh = Color(0xFF24242B),
    surfaceContainerHighest = Color(0xFF2E2E37),
    outlineVariant = Color(0xFF3E3E4A),
)

private fun ColorScheme.contrasted() = copy(
    onSurfaceVariant = onSurface,
    onBackground = onSurface,
    outline = onSurface,
    outlineVariant = outline,
)

/**
 * The app's own colours, beside Material's. [note] is the yellow a sentence or a verb worth keeping
 * stands on: never a button's colour or a warning's. [noteKey] is the letter keys on it and the mark on a word. [feminine] is the amber of feminine labels,
 * which red would make look like a miss.
 */
@Immutable
class Accents(val note: Color, val noteKey: Color, val feminine: Color, val onFeminine: Color)

/**
 * The [Accents] beside [scheme]. A warm colour set (Maple, Café au lait, Sunflower, and any such
 * wallpaper) has pages close to the usual yellow, so it gets a stronger one, and a stronger amber.
 */
fun accentsFor(scheme: ColorScheme): Accents {
    val warm = scheme.primary.hue() in WARM_HUES
    return when {
        scheme.surface.luminance() > 0.5f ->
            if (warm) Accents(Color(0xFFF8E4A8), Color(0xFFECD07A), Color(0xFFFFC34A), Color(0xFF2B1C00)) else Accents(Color(0xFFFBF1D8), Color(0xFFF0E0A6), Color(0xFFFFE1A8), Color(0xFF2B1C00))
        warm -> Accents(Color(0xFF3D3417), Color(0xFF5A4C22), Color(0xFF8A6000), Color(0xFFFFF4E0))
        else -> Accents(Color(0xFF2D281B), Color(0xFF4A4126), Color(0xFF5C4300), Color(0xFFFFDF9E))
    }
}

/** From orange to yellow, in degrees round the colour wheel. */
private val WARM_HUES = 12f..70f

/** Where the colour is on the wheel, in degrees; -1 for a grey, which is nowhere on it. */
private fun Color.hue(): Float {
    val most = maxOf(red, green, blue)
    val range = most - minOf(red, green, blue)
    if (range < 0.05f) return -1f
    val sixth = when (most) {
        red -> (green - blue) / range
        green -> (blue - red) / range + 2
        else -> (red - green) / range + 4
    }
    return (sixth * 60 + 360) % 360
}

val LocalAccents = staticCompositionLocalOf { accentsFor(ClassicLight) }

/** Whether **Higher contrast** is on, for colours that are softened otherwise. */
val LocalHighContrast = staticCompositionLocalOf { false }

/** The App text size setting as the theme has put it into the font scale, for [TabsTextSize] to take out again. */
val LocalAppTextScale = staticCompositionLocalOf { 1f }

/**
 * The text size of the tabs down the side of a wide screen. They [follow] the App text size like
 * everything else unless the learner turns that off (**Resize the tabs with the text**): then
 * [content] is shown at the device's own text size, and a zoom or a pinch on a page leaves the
 * tabs as they are, as a browser's bars stay when a page is zoomed.
 */
@Composable
fun TabsTextSize(follow: Boolean, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density / tabsShrink(follow), tabsTextScale(follow)), content = content)
}

/** The font scale [TabsTextSize] gives the tabs: the theme's, or the device's alone when they don't [follow] the App text size. */
@Composable
fun tabsTextScale(follow: Boolean): Float {
    val scale = LocalDensity.current.fontScale
    return if (follow) scale else scale / LocalAppTextScale.current
}

/** How much smaller than the pages a computer draws the tabs, below 1 for larger, and 1 while they [follow] the App size. */
@Composable
fun tabsShrink(follow: Boolean): Float = if (follow) 1f else LocalPageZoom.current?.chosen ?: 1f
