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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.window.Dialog
import app.ouilearn.ui.platform.DialogScrim
import app.ouilearn.ui.platform.clearWindowDialog
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** How wide a window over the page is. Larger text widens it, and a narrow page narrows it. */
enum class WindowSize(internal val width: Dp) {
    /** A word and its meaning. */
    Word(400.dp),

    /** A short explanation, or a list to pick from. */
    Compact(480.dp),

    /** Filters, and an explanation with its settings or a table. */
    Regular(600.dp),

    /** A long page to read or to choose from. */
    Roomy(760.dp),

    /** A page with two columns. */
    Wide(960.dp),

    /** A page with three, one of which is written in. */
    Full(1280.dp),
}

/**
 * Whether what opens over the page is a window: on a computer, and on a tablet or an unfolded phone,
 * where a sheet at the foot of the screen is far from what was pressed. On a phone held half open the
 * window would lie across the fold, so the sheet stays on the lower half.
 */
@Composable
internal fun opensInWindow(): Boolean = pointsWithMouse() || (tabletScreen() && LocalFold.current == null)

/** Where in the app's window a [word] was pressed, the [sentence] it is in, and the [text] around that. */
data class PressedPlace(val word: Rect, val sentence: Rect, val text: Rect)

/** A text on a page whose words open. */
internal interface WordsOnPage {
    val at: LayoutCoordinates?

    /** What a click [there] in the app's window opens, if it is on a word. */
    fun wordAt(there: Offset): (() -> Unit)?
}

/** The word pressed last in a text and its place, for what opens [beside][AppSheet] it. */
internal class PressedWord {
    private var surface: String? = null
    private var at: PressedPlace? = null
    private var layer: LayoutCoordinates? = null
    private val texts = mutableListOf<WordsOnPage>()
    private val covers = mutableListOf<() -> LayoutCoordinates?>()

    /** How many words have been pressed: the same one can be pressed again elsewhere in a text. */
    var count by mutableIntStateOf(0)
        private set

    fun set(surface: String, at: PressedPlace?, text: LayoutCoordinates? = null) {
        this.surface = surface
        this.at = at
        layer = text?.takeIf { it.isAttached }?.findRootCoordinates()
        count++
    }

    /** Whether the last word pressed is one of [words], and its place hasn't been taken. */
    fun isOneOf(vararg words: String?) = at != null && surface in words

    fun add(text: WordsOnPage) = texts.add(text)
    fun remove(text: WordsOnPage) = texts.remove(text)
    fun addCover(cover: () -> LayoutCoordinates?) = covers.add(cover)
    fun removeCover(cover: () -> LayoutCoordinates?) = covers.remove(cover)

    /**
     * What a click [there] opens beside the open word: another word in sight, on the page or in the window
     * that the first one is in. One under a page number's bar isn't in sight.
     */
    fun wordAt(there: Offset): (() -> Unit)? {
        fun LayoutCoordinates.shows() = isAttached && boundsInWindow().contains(there)
        if (covers.any { it()?.shows() == true }) return null
        return texts.firstNotNullOfOrNull { text ->
            text.at?.takeIf { it.shows() && it.findRootCoordinates() === layer }?.let { text.wordAt(there) }
        }
    }

    /** The place of the last word, once, if it is one of [words]: the same word can open next from a list or a link. */
    fun take(vararg words: String?): PressedPlace? {
        val place = at.takeIf { surface in words }
        surface = null
        at = null
        return place
    }
}

internal val LocalPressedWord = staticCompositionLocalOf { PressedWord() }

/** For a bar that floats over a text: a click on it is never one on the word beneath. */
@Composable
internal fun Modifier.coversWords(): Modifier {
    val pressed = LocalPressedWord.current
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(pressed) {
        val cover = { place[0] }
        pressed.addCover(cover)
        onDispose { pressed.removeCover(cover) }
    }
    return onPlaced { place[0] = it }
}

/** Where a window stands, and how near the edges it may come. */
private val EDGE = 24.dp
private val NARROW_EDGE = 12.dp

/** The gap between a word and the window beside it. */
private val BESIDE_WORD = 8.dp

/** What the content of most sheets leaves free at its sides. */
internal val SHEET_MARGIN = 24.dp

/** A window on a high page is no higher than this part of it, so that the page shows around a long list too. */
private const val MOST_OF_PAGE = 0.86f

/** On a page lower than this a window takes all the height there is. */
private val LOW_PAGE = 640.dp

private const val FADE_IN = 120
private const val FADE_OUT = 90

/** How many frames a window may stay out of sight while the page in it reads what it shows. */
private const val MOST_WAITED = 18

/** How far a window has faded in, and its way out. One with a page in it [waits] until the page has something to show, as it has no height before that. */
@Stable
internal class WindowFade(private val scope: CoroutineScope, private val animate: Boolean, private val fadeIn: Int, private val fadeOut: Int, waits: Boolean, dimmed: Boolean) {
    private val shown = Animatable(if (animate) 0f else 1f)
    private var gone = false
    private var built by mutableStateOf(!waits)
    private var dimmed by mutableStateOf(dimmed)
    var closing = false
        private set
    val alpha: Float get() = if (built) shown.value else 0f

    /** How far the page under the window is dimmed. In the place of another window, it is from the start. */
    val dim: Float get() = if (dimmed) 1f else alpha

    suspend fun open() {
        if (!built) {
            var waited = 0
            while (PagesReading.any && waited++ < MOST_WAITED) withFrameNanos {}
            built = true
        }
        if (!closing) shown.animateTo(1f, tween(fadeIn))
        dimmed = false
    }

    /** Fades out before [then], once however often it is asked. What [then] itself closes by goes straight on. */
    fun close(then: () -> Unit) {
        if (gone) return then()
        if (closing) return
        closing = true
        if (!animate) {
            gone = true
            return then()
        }
        scope.launch {
            shown.animateTo(0f, tween(fadeOut))
            gone = true
            then()
        }
    }
}

@Composable
internal fun rememberWindowFade(waits: Boolean = false, dimmed: Boolean = false): WindowFade {
    val scope = rememberCoroutineScope()
    val animate = LocalAnimations.current
    val fadeIn = animMs(FADE_IN)
    val fadeOut = animMs(FADE_OUT)
    return remember { WindowFade(scope, animate, fadeIn, fadeOut, waits, dimmed) }
}

/** The window of an [AppSheet]. It fades in and out where it stands. */
@Composable
internal fun AppWindow(
    onDismissRequest: () -> Unit,
    title: String,
    heading: @Composable () -> Unit,
    size: WindowSize,
    beside: PressedPlace?,
    onOutside: (Offset) -> Boolean,
    selectable: Boolean,
    typed: Boolean,
    margin: Dp,
    containerColor: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    val fade = rememberWindowFade()
    val close = { fade.close { dismiss() } }
    Dialog(onDismissRequest = close, properties = clearWindowDialog()) {
        WindowFrame(fade, title, size, containerColor, close, held = typed, beside = beside, onOutside = onOutside) {
            val choose = { change: () -> Unit -> if (!fade.closing) { change(); close() } }
            CompositionLocalProvider(LocalSheetHeading provides null, LocalCloseSheet provides choose) {
                // Another word starts at its top, with nothing selected.
                key(beside) {
                    DisableSelection {
                        Column {
                            WindowBar(heading, margin, close)
                            // Its own selection, apart from the page's.
                            if (selectable) {
                                SelectableText(parts = true) { Column(Modifier.fillMaxWidth()) { content() } }
                            } else {
                                Column(Modifier.fillMaxWidth()) { content() }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What a dialog that takes the whole app window draws: the page under it dimmed, and a window with [content]. While it is [held], a click outside does nothing, and one that [onOutside] uses doesn't close it. */
@Composable
internal fun WindowFrame(
    fade: WindowFade,
    title: String?,
    size: WindowSize,
    containerColor: Color,
    onClose: () -> Unit,
    held: Boolean,
    beside: PressedPlace? = null,
    onOutside: (Offset) -> Boolean = { false },
    keys: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    DialogScrim(0f)
    LaunchedEffect(fade) { fade.open() }
    val stays by rememberUpdatedState(held)
    val close by rememberUpdatedState(onClose)
    val outside by rememberUpdatedState(onOutside)
    val page = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // The word stays in sight beside its meaning, so the page isn't dimmed then.
    val dim = if (beside == null) 0.32f else 0f
    val scrim = MaterialTheme.colorScheme.scrim
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.dim }
            .background(scrim.copy(alpha = dim))
            .onPlaced { page[0] = it }
            .pointerInput(Unit) { detectTapGestures { at -> if (!stays && page[0]?.let { outside(it.localToWindow(at)) } != true) close() } },
    )
    WindowPlace(size, beside) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = containerColor,
            shadowElevation = 8.dp,
            // In the dark theme the shadow doesn't show, and the page beneath is nearly the window's colour.
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .graphicsLayer { alpha = fade.alpha }
                .semantics {
                    if (title != null) paneTitle = title
                    isTraversalGroup = true
                    dismiss { close(); true }
                }
                .then(keys)
                // On its way out it takes no more presses.
                .onPreviewKeyEvent { fade.closing }
                .pointerInput(fade) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (fade.closing) event.changes.forEach { it.consume() }
                        }
                    }
                }
                .arrowsMove(),
        ) {
            CompositionLocalProvider(LocalFold provides null, LocalInWindow provides true, content = content)
        }
    }
}

/** The heading, and the button that closes the window at the end of its first line. */
@Composable
internal fun WindowBar(heading: @Composable () -> Unit, margin: Dp, onClose: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = margin, end = 12.dp, top = 12.dp, bottom = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    Box(Modifier.weight(1f).align(Alignment.CenterVertically)) { heading() }
    val label = stringResource(Res.string.action_close)
    Tip(label) { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = label) } }
}

/** Lays the window out in the middle of the page, or beside a word while the page keeps the size it had. */
@Composable
private fun WindowPlace(size: WindowSize, beside: PressedPlace?, window: @Composable () -> Unit) {
    val whole = LocalWindowInfo.current.containerSize
    val opened = remember(beside) { whole }
    val pressed = beside?.takeIf { whole == opened }
    // It keeps the side it took when a button changes its height.
    val side = remember(beside) { WordSide() }
    val scale = readingScale()
    val insets = WindowInsets.safeDrawing
    val direction = LocalLayoutDirection.current
    Layout(window, Modifier.fillMaxSize()) { measurables, constraints ->
        val edge = (if (constraints.maxWidth < 600.dp.roundToPx()) NARROW_EDGE else EDGE).roundToPx()
        val room = IntRect(
            insets.getLeft(this, direction) + edge,
            insets.getTop(this) + edge,
            constraints.maxWidth - insets.getRight(this, direction) - edge,
            constraints.maxHeight - insets.getBottom(this) - edge,
        )
        val width = (size.width * scale).roundToPx().coerceAtMost(room.width).coerceAtLeast(0)
        val most = if (constraints.maxHeight < LOW_PAGE.roundToPx()) room.height else minOf(room.height, (constraints.maxHeight * MOST_OF_PAGE).toInt())
        val placeable = measurables.single().measure(Constraints(width, width, 0, most.coerceAtLeast(0)))
        val taken = IntSize(placeable.width, placeable.height)
        val at = pressed?.let { side.place(it, taken, room, BESIDE_WORD.roundToPx()) }
            ?: IntOffset(room.left + (room.width - taken.width) / 2, room.top + (room.height - taken.height) / 2)
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(at) }
    }
}

/** Which side of its word a window took. */
internal class WordSide {
    private var taken: Int? = null

    /**
     * The corner of a window of [size] inside [room], where it hides the least of the sentence that was
     * being read, then the least of the text around it. The word itself stays in sight whenever it can.
     */
    fun place(pressed: PressedPlace, size: IntSize, room: IntRect, gap: Int): IntOffset {
        val word = pressed.word.roundToIntRect()
        val sentence = pressed.sentence.roundToIntRect()
        val text = pressed.text.roundToIntRect()
        val x = word.left - gap
        val y = word.top - gap
        val sides = listOf(
            IntOffset(text.right + gap, y),
            IntOffset(text.left - gap - size.width, y),
            IntOffset(x, sentence.bottom + gap),
            IntOffset(x, sentence.top - gap - size.height),
            IntOffset(x, word.bottom + gap),
            IntOffset(x, word.top - gap - size.height),
            IntOffset(word.right + gap, y),
            IntOffset(word.left - gap - size.width, y),
        ).map { corner ->
            val at = IntOffset(
                corner.x.coerceIn(room.left, maxOf(room.left, room.right - size.width)),
                corner.y.coerceIn(room.top, maxOf(room.top, room.bottom - size.height)),
            )
            val window = IntRect(at, size)
            Spot(at, window.hides(word), window.hides(sentence), window.hides(text))
        }
        val kept = taken?.takeIf { sides[it].sentence == 0L }
        val best = kept ?: sides.indices.minWith(compareBy({ sides[it].word }, { sides[it].sentence }, { sides[it].text }))
        taken = best
        return sides[best].at
    }

    /** A place for the window, and how much of each it would lie over. */
    private class Spot(val at: IntOffset, val word: Long, val sentence: Long, val text: Long)

    private fun IntRect.hides(other: IntRect): Long =
        if (overlaps(other)) intersect(other).let { it.width.toLong() * it.height } else 0L
}
