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

package app.ouilearn.ui.share

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.OpenBook
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.dynamicColorScheme
import app.ouilearn.ui.theme.paletteScheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin

/** What a [SharePicture] says, already in the interface language. */
@Immutable
data class ShareContent(
    val title: String,
    val date: String,
    val words: List<String> = emptyList(),
    val number: String? = null,
    val numberLabel: String = "",
    val lines: List<ShareLine> = emptyList(),
    val keep: KeptWord? = null,
    /** The [date] inside a sentence, without its capital where it has one only for starting a line. */
    val dateInText: String = date,
    /** What the [words] are, where they aren't those the [number] counts. */
    val wordsLabel: String? = null,
)

/** A line under the number, such as a lesson, with the [icon] of what it counts. */
@Immutable
data class ShareLine(val text: String, val icon: ShareIcon)

enum class ShareIcon { Lesson, Text, Words }

/** The word on the yellow note. */
@Immutable
data class KeptWord(val label: String, val french: String, val meaning: String)

/** Where a card with a word stands on the picture, for the button over it. */
@Immutable
data class CardSpot(val center: Offset, val size: Size, val angle: Float)

/** The colours of the picture, from the learner's colour set. They are the same in light and dark. */
@Immutable
class ShareColors(primary: Color) {
    val top = lerp(primary, Color.Black, 0.08f)
    val bottom = lerp(primary, Color.Black, 0.42f)
    val line = lerp(primary, Color.White, 0.58f)

    constructor(light: ColorScheme) : this(light.primary)
}

/** The size of the picture, in pixels. Everything below is placed in these. */
internal val PICTURE = Size(1080f, 1350f)

/**
 * The picture of a learner's progress. The preview draws it scaled down, and [render] draws the same
 * into the image that is shared, so what is seen is what is sent.
 */
@Immutable
class SharePicture internal constructor(
    content: ShareContent,
    private val colors: ShareColors,
    private val fonts: ShareFonts,
    private val icons: ShareIcons,
    private val measurer: TextMeasurer,
) {
    private val title = oneLine(content.title, fonts.title, 82f, CREAM, room = 850f)
    private val date = oneLine(content.date, fonts.sans(FontWeight.Medium), 40f, GOLD, room = 760f)
    private val places = PLACES.getValue(content.words.size.coerceIn(0, 5))
    private val words = content.words.take(5).map { oneLine(it, fonts.word, 58f, INK, room = CARD_ROOM) }
    /** A long title takes two rows where few lines share the room under the curve. */
    private val lineRows = if (content.lines.size > if (content.keep == null) 2 else 1) 1 else 2
    private val lines = content.lines.map { line ->
        line to measurer.measure(line.text, fonts.sans(FontWeight.Medium).copy(fontSize = 42.sp, lineHeight = 52.sp, color = CREAM), TextOverflow.Ellipsis, maxLines = lineRows, constraints = Constraints(maxWidth = LINE_ROOM))
    }
    private val number = content.number?.let { oneLine(it, fonts.title, 138f, CREAM, room = 700f) }
    private val label = content.number?.let { oneLine(content.numberLabel, fonts.title.copy(fontWeight = FontWeight.Medium), 58f, CREAM, room = 790f - number!!.size.width) }
    private val keepLabel = content.keep?.let { oneLine(it.label, fonts.sans(FontWeight.Medium), 32f, NOTE_LABEL, room = NOTE_ROOM) }
    private val keepWord = content.keep?.let { keep ->
        val text = buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = fonts.word.fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 54.sp)) { append(keep.french) }
            withStyle(SpanStyle(fontFamily = fonts.sans.fontFamily, fontSize = 40.sp)) { append("  " + keep.meaning) }
        }
        measurer.measure(text, TextStyle(color = INK), TextOverflow.Ellipsis, maxLines = 1, softWrap = false, constraints = Constraints(maxWidth = NOTE_ROOM.toInt()))
    }

    private val brandTop = PICTURE.height - 122f
    private val keepSize = keepWord?.let { Size(maxOf(it.size.width, keepLabel!!.size.width) + 2 * NOTE_PADDING, 176f) }

    // From the bottom up: the name, the note, the lessons and texts, then the number over them.
    private val keepTop = brandTop - (keepSize?.let { it.height + 32f } ?: 0f)
    private val linesTop = keepTop - lines.fold(0f) { height, (_, text) -> height + text.size.height + LINE_GAP } - if (keepSize == null) 10f else 0f

    /** With little under them, the line and the cards come down, so the middle isn't empty. */
    private val drop = ((if (number != null) linesTop - NUMBER_HEIGHT else linesTop) - LOWEST_CARD - ROOM_UNDER_CARDS).coerceIn(0f, FURTHEST_DROP)

    /** The cards, in the order of the words. */
    val cards: List<CardSpot> = words.mapIndexed { i, word ->
        val place = places[i]
        val size = Size(word.size.width + 2 * CARD_PADDING, CARD_HEIGHT)
        val half = size.width / 2 + EDGE
        CardSpot(Offset(place.x.coerceIn(half, PICTURE.width - half), place.y + drop), size, place.angle)
    }

    /** The yellow note, when there is one. */
    val note: CardSpot? = keepSize?.let { CardSpot(Offset(LEFT + it.width / 2, keepTop + it.height / 2), it, 0f) }

    private fun oneLine(text: String, style: TextStyle, size: Float, color: Color, room: Float): TextLayoutResult {
        fun at(size: Float) = measurer.measure(text, style.copy(fontSize = size.sp, color = color), softWrap = false, maxLines = 1)
        val full = at(size)
        return if (full.size.width <= room) full else at(size * room / full.size.width)
    }

    /** Draws the picture over the whole of what is drawn into, which has its proportions. */
    fun DrawScope.draw() {
        val scale = size.width / PICTURE.width
        withTransform({ scale(scale, scale, Offset.Zero) }) { picture() }
    }

    private fun DrawScope.picture() {
        drawRect(Brush.linearGradient(listOf(colors.top, colors.bottom), Offset(700f, 0f), Offset(420f, PICTURE.height)), size = PICTURE)
        translate(top = drop) { curve() }
        for ((x, y, r) in STARS) star(Offset(x, y), r)
        sprig()
        drawText(title, topLeft = Offset(LEFT, 142f - title.firstBaseline))
        drawText(date, topLeft = Offset(LEFT + 2f, 208f - date.firstBaseline))
        cards.forEachIndexed { i, spot -> card(spot, words[i], CARD_COLORS[places[i].color]) }
        number?.let { figure ->
            val baseline = linesTop - 34f
            drawText(figure, topLeft = Offset(LEFT - 4f, baseline - figure.firstBaseline))
            label?.let { drawText(it, topLeft = Offset(LEFT + figure.size.width + 26f, baseline - it.firstBaseline)) }
        }
        var y = linesTop
        for ((line, text) in lines) {
            val painter = icons.of(line.icon)
            translate(LEFT, y) { with(painter) { draw(Size(52f, 52f), colorFilter = ColorFilter.tint(GOLD)) } }
            drawText(text, topLeft = Offset(LEFT + 82f, y))
            y += text.size.height + LINE_GAP
        }
        note?.let { spot ->
            val corner = Offset(spot.center.x - spot.size.width / 2, spot.center.y - spot.size.height / 2)
            drawRoundRect(NOTE, corner, spot.size, CornerRadius(34f))
            drawText(keepLabel!!, topLeft = corner + Offset(NOTE_PADDING, 28f))
            drawText(keepWord!!, topLeft = corner + Offset(NOTE_PADDING, 142f - keepWord.firstBaseline))
        }
        brand()
    }

    /** The icon's line of reviews, growing steeper up to the ring of the next one. */
    private fun DrawScope.curve() {
        val line = Path().apply {
            moveTo(0f, 783f)
            cubicTo(430f, 768f, 850f, 600f, 990f, 221f)
        }
        drawPath(line, colors.line, style = Stroke(17f, cap = StrokeCap.Round))
        for ((x, y, r) in DOTS) drawCircle(colors.line, r, Offset(x, y))
        drawCircle(lerp(colors.top, colors.bottom, 0.15f), 34f, RING)
        drawCircle(CREAM, 34f, RING, style = Stroke(17f))
    }

    private fun DrawScope.star(at: Offset, r: Float) {
        val k = r * 0.2f
        val path = Path().apply {
            moveTo(at.x, at.y - r)
            lineTo(at.x + k, at.y - k); lineTo(at.x + r, at.y); lineTo(at.x + k, at.y + k); lineTo(at.x, at.y + r)
            lineTo(at.x - k, at.y + k); lineTo(at.x - r, at.y); lineTo(at.x - k, at.y - k)
            close()
        }
        drawPath(path, GOLD)
    }

    /** The sprig of the store pictures, in the corner the words leave free. */
    private fun DrawScope.sprig() {
        val p = listOf(Offset(852f, 1306f), Offset(900f, 1240f), Offset(985f, 1195f), Offset(1068f, 1188f))
        fun at(t: Float): Offset {
            val u = 1 - t
            return p[0] * (u * u * u) + p[1] * (3 * u * u * t) + p[2] * (3 * u * t * t) + p[3] * (t * t * t)
        }
        val pen = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(Path().apply { moveTo(p[0].x, p[0].y); cubicTo(p[1].x, p[1].y, p[2].x, p[2].y, p[3].x, p[3].y) }, GOLD, style = pen)
        for (i in 1..5) {
            val base = at(i / 6f)
            val ahead = at(i / 6f + 0.02f) - base
            val heading = atan2(ahead.y, ahead.x) * 180f / PI.toFloat()
            rotate(heading + if (i % 2 == 0) 48f else -48f, base) {
                val length = 44f - 2f * i
                val leaf = Path().apply {
                    moveTo(base.x, base.y)
                    for (s in 1..12) lineTo(base.x + length * s / 12, base.y - sin(PI.toFloat() * s / 12) * length * 0.22f)
                    for (s in 11 downTo 0) lineTo(base.x + length * s / 12, base.y + sin(PI.toFloat() * s / 12) * length * 0.22f)
                    close()
                    moveTo(base.x, base.y)
                    lineTo(base.x + length * 0.7f, base.y)
                }
                drawPath(leaf, GOLD, style = pen)
            }
        }
    }

    private fun DrawScope.card(spot: CardSpot, word: TextLayoutResult, color: Color) {
        val corner = Offset(spot.center.x - spot.size.width / 2, spot.center.y - spot.size.height / 2)
        rotate(spot.angle, spot.center) {
            // A soft shadow in steps, as a blur isn't drawn alike on every platform.
            for (i in SHADOW downTo 1) {
                val grow = i * 3f
                drawRoundRect(Color.Black.copy(alpha = 0.028f), corner + Offset(-grow, 12f - grow), Size(spot.size.width + 2 * grow, spot.size.height + 2 * grow), CornerRadius(30f + grow))
            }
            drawRoundRect(color, corner, spot.size, CornerRadius(30f))
            drawText(word, topLeft = Offset(spot.center.x - word.size.width / 2f, spot.center.y - word.size.height / 2f))
        }
    }

    /** The app's icon and name. */
    private fun DrawScope.brand() {
        val box = 60f
        translate(LEFT - 2f, brandTop) {
            drawRoundRect(ICON_FIELD, size = Size(box, box), cornerRadius = CornerRadius(17f))
            // The icon is drawn in units of its own, about its middle at 54.
            withTransform({ translate(box / 2, box / 2); scale(0.78f, 0.78f, Offset.Zero); translate(-54f, -53f) }) {
                val bubble = Path().apply {
                    moveTo(39f, 29f); lineTo(69f, 29f)
                    quadraticTo(81f, 29f, 81f, 41f); lineTo(81f, 58f)
                    quadraticTo(81f, 70f, 69f, 70f); lineTo(50f, 70f); lineTo(40f, 80.5f); lineTo(40f, 70f)
                    quadraticTo(27f, 70f, 27f, 58f); lineTo(27f, 41f)
                    quadraticTo(27f, 29f, 39f, 29f); close()
                }
                drawPath(bubble, Color.White)
                drawPath(Path().apply { moveTo(37f, 59f); cubicTo(46f, 55.6f, 57f, 50.2f, 70f, 40f) }, ICON_LINE, style = Stroke(4.4f, cap = StrokeCap.Round))
                drawCircle(ICON_LINE, 4.2f, Offset(37f, 59f))
                drawCircle(ICON_LINE, 4.6f, Offset(53f, 52f))
                drawCircle(ICON_LINE, 6f, Offset(70f, 40f))
            }
        }
        val name = oneLine(BRAND, fonts.title, 42f, CREAM, room = 400f)
        drawText(name, topLeft = Offset(LEFT + 82f, brandTop + box / 2 - name.size.height / 2f))
    }

    /** The picture as an image, [PICTURE] wide and high. */
    fun render(): ImageBitmap {
        val image = ImageBitmap(PICTURE.width.toInt(), PICTURE.height.toInt())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), PICTURE) { draw() }
        return image
    }

    private data class Place(val x: Float, val y: Float, val angle: Float, val color: Int)

    private companion object {
        const val BRAND = "OuiLearn"
        const val LEFT = 82f
        const val EDGE = 24f
        const val CARD_HEIGHT = 144f
        const val CARD_PADDING = 52f
        const val CARD_ROOM = 340f
        const val LINE_ROOM = 730
        const val LINE_GAP = 28f
        const val NOTE_PADDING = 42f
        const val NOTE_ROOM = 660f
        const val SHADOW = 8
        const val NUMBER_HEIGHT = 150f
        const val LOWEST_CARD = 760f
        const val ROOM_UNDER_CARDS = 90f
        const val FURTHEST_DROP = 110f

        val CREAM = Color(0xFFFBF1DC)
        val GOLD = Color(0xFFF0DC9C)
        val INK = Color(0xFF1B1B1F)
        val NOTE = Color(0xFFFBF1D8)
        val NOTE_LABEL = Color(0xFF5F5637)
        val ICON_FIELD = Color(0xFF24272B)
        val ICON_LINE = Color(0xFF1F8A4C)

        /** The light colours of six of the app's colour sets. */
        val CARD_COLORS = listOf(Color.White, Color(0xFFC3EFA4), Color(0xFFA8E8F5), Color(0xFFE8DDFF), Color(0xFFFFDEA2), Color(0xFFFFDBCD))

        val RING = Offset(990f, 221f)
        val STARS = listOf(Triple(1018f, 92f, 19f), Triple(1012f, 650f, 19f), Triple(900f, 786f, 13f))
        val DOTS = listOf(Triple(102f, 777f, 11f), Triple(277f, 746f, 13f), Triple(510f, 668f, 16f), Triple(770f, 519f, 19f))

        /** Where the cards stand for each number of them, along the line from the left. */
        val PLACES = mapOf(
            0 to emptyList(),
            1 to listOf(Place(430f, 540f, -4f, 0)),
            2 to listOf(Place(270f, 620f, -4f, 0), Place(690f, 460f, 4f, 1)),
            3 to listOf(Place(230f, 634f, -4f, 0), Place(590f, 566f, 4f, 5), Place(420f, 412f, -4f, 1)),
            4 to listOf(Place(230f, 634f, -3f, 0), Place(590f, 566f, 4f, 5), Place(310f, 412f, -5f, 1), Place(750f, 412f, 5f, 2)),
            5 to listOf(Place(233f, 668f, -5f, 0), Place(618f, 584f, 3f, 1), Place(273f, 428f, -4f, 2), Place(817f, 446f, -6f, 3), Place(660f, 315f, 4f, 4)),
        )
    }
}

internal class ShareFonts(serif: FontFamily, private val sansFamily: FontFamily, card: FontFamily) {
    val title = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold)
    val word = TextStyle(fontFamily = card, fontWeight = FontWeight.SemiBold)
    val sans = TextStyle(fontFamily = sansFamily)

    fun sans(weight: FontWeight) = TextStyle(fontFamily = sansFamily, fontWeight = weight)
}

internal class ShareIcons(private val cap: Painter, private val book: Painter, private val cards: Painter) {
    fun of(icon: ShareIcon): Painter = when (icon) {
        ShareIcon.Lesson -> cap
        ShareIcon.Text -> book
        ShareIcon.Words -> cards
    }
}

/** The picture's colours for the learner's colour set, or for the wallpaper's where they chose it. */
@Composable
fun shareColors(): ShareColors {
    val settings by appContainer().settingsState.collectAsStateWithLifecycle()
    val wallpaper = dynamicColorScheme(dark = false)
    return remember(settings?.palette, settings?.dynamicColor, wallpaper?.primary) {
        val s = settings ?: Settings()
        ShareColors(if (s.dynamicColor && wallpaper != null) wallpaper else paletteScheme(s.palette, dark = false))
    }
}

/** The picture for [content] in [colors], in the app's fonts. */
@Composable
fun rememberSharePicture(content: ShareContent, colors: ShareColors): SharePicture {
    val type = MaterialTheme.typography
    val card = LocalCardFont.current
    val resolver = LocalFontFamilyResolver.current
    val languages = LocalLocaleList.current
    val icons = ShareIcons(rememberVectorPainter(Icons.Outlined.School), rememberVectorPainter(OpenBook), rememberVectorPainter(Icons.Outlined.Style))
    return remember(content, colors, type, card, resolver, languages) {
        // Its own density, so the text size and the screen of the learner don't change the picture.
        val measurer = TextMeasurer(resolver, languages, Density(1f), LayoutDirection.Ltr, cacheSize = 0)
        val fonts = ShareFonts(type.titleLarge.fontFamily ?: FontFamily.Serif, type.bodyMedium.fontFamily ?: FontFamily.SansSerif, card)
        SharePicture(content, colors, fonts, icons, measurer)
    }
}
