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

package app.ouilearn.ui.lessons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.Haptics
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalQuestionScroll
import app.ouilearn.ui.components.MenuAction
import app.ouilearn.ui.components.RightClickMenu
import app.ouilearn.ui.components.TileMotion
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.isFromKeyboard
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.lesson_build_hyphen
import app.ouilearn.ui.res.lesson_build_tap
import app.ouilearn.ui.res.today_count_of
import app.ouilearn.ui.res.today_move_earlier
import app.ouilearn.ui.res.today_move_later
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.math.abs
import org.jetbrains.compose.resources.stringResource

/** Between two tiles, across and down. */
private val GAP = 6.dp

/** Around the tiles of the sentence, in their panel. */
private val PANEL_ROOM = 10.dp

/** How far a mouse goes with its button down before it drags. A finger has the system's own distance. */
private val MOUSE_SLOP = 8.dp

/** How far past the middle between two places a held tile goes before it leaves the one it has, so that a still finger never swaps two tiles again and again. */
private val STAYS = 3.dp

/** How much more it counts to be in another line than further along. Past the end of a line, a tile still belongs to it. */
private const val LINES_FIRST = 8f

/** How much of a held tile still shows in the place it would take. */
private const val GHOST = 0.35f

/** How dark the shadow under a held tile is. */
private const val SHADOW = 0.3f

/** Where tiles of [sizes] stand in lines of at most [across], from the left, with [gap] between them. */
internal fun inLines(sizes: List<IntSize>, across: Int, gap: Int): List<IntOffset> {
    var x = 0
    var y = 0
    var tallest = 0
    return sizes.map { size ->
        if (x > 0 && x + size.width > across) {
            x = 0
            y += tallest + gap
            tallest = 0
        }
        IntOffset(x, y).also {
            x += size.width + gap
            tallest = maxOf(tallest, size.height)
        }
    }
}

/**
 * The place among [others] that a tile of [size] takes when its top left corner is held at [corner]: the
 * nearest one in the line it is held over. A long word may have no room before the last word of a line and
 * go to the next one, where it would stand after that word as well. So a tile held over a word is before it
 * too. It keeps the place it has, [now], until it has gone [stays] further than halfway to another.
 */
internal fun placeFor(corner: Offset, size: IntSize, others: List<IntSize>, across: Int, gap: Int, now: Int?, stays: Float): Int {
    val alone = inLines(others, across, gap)
    val away = (0..others.size).map { at ->
        val eased = if (at == now) stays * 2 else 0f
        fun away(from: IntOffset) = Offset(
            (abs(from.x - corner.x) - eased).coerceAtLeast(0f),
            (abs(from.y - corner.y) - eased).coerceAtLeast(0f) * LINES_FIRST,
        ).getDistance()
        val stands = inLines(others.take(at) + size, across, gap).last()
        val over = alone.getOrNull(at) ?: alone.lastOrNull()?.let { IntOffset(it.x + others.last().width + gap, it.y) } ?: stands
        listOf(away(stands), away(over)).sorted()
    }
    val nearest = away.indices.minWith(compareBy({ away[it][0] }, { away[it][1] }))
    return if (now != null && now in away.indices && away[now][0] <= away[nearest][0]) now else nearest
}

/** Where the tiles of the sentence, or those left to pick, were laid out. */
@Stable
internal class TilePlaces {
    /** The corner of the first tile on the part of the page that takes the drags. */
    var corner by mutableStateOf(Offset.Zero)
    var places by mutableStateOf(emptyMap<Int, IntOffset>())
    var sizes by mutableStateOf(emptyMap<Int, IntSize>())
    var across by mutableIntStateOf(0)

    fun of(tile: Int): Offset? = places[tile]?.let { corner + Offset(it.x.toFloat(), it.y.toFloat()) }

    fun at(point: Offset): Int? = places.keys.firstOrNull { tile ->
        val inTile = point - (of(tile) ?: return@firstOrNull false)
        val size = sizes.getValue(tile)
        inTile.x >= 0 && inTile.y >= 0 && inTile.x < size.width && inTile.y < size.height
    }
}

/** The tile of a sentence that is being dragged. Tiles are named by their position in the shuffled list. */
@Stable
internal class WordDrag {
    /** The tile under the finger. */
    var held by mutableStateOf<Int?>(null)
        private set

    /** The tile on its way from the finger to its place. */
    var landing by mutableStateOf<Int?>(null)

    /** The sentence as it would be if the tile were let go now. It is the learner's only then. */
    var order by mutableStateOf<List<Int>?>(null)
        private set

    /** Whether the tiles spring to their places. After a tap they are there at once. */
    var springs by mutableStateOf(false)

    val sentence = TilePlaces()
    val bank = TilePlaces()

    /** The foot of the sentence's panel. A tile that is let go below it isn't in the sentence. */
    var foot by mutableStateOf(0f)

    /** How high the panel was when the tile was lifted. It gets no lower meanwhile, or the page would jump under the finger. */
    var panel by mutableIntStateOf(0)
    var kept by mutableIntStateOf(0)
        private set

    /** How large the held tile is as a part of the sentence. */
    var size by mutableStateOf(IntSize.Zero)

    private var finger by mutableStateOf(Offset.Zero)

    /** Where on the tile the finger holds it, as parts of its width and height. */
    private var grip = Offset.Zero

    /** Where the top left corner of the held tile is. */
    val at: Offset get() = finger - Offset(grip.x * size.width, grip.y * size.height)

    fun lift(tile: Int, finger: Offset, chosen: List<Int>) {
        val from = if (tile in chosen) sentence else bank
        val on = from.sizes[tile] ?: return
        val inTile = finger - (from.of(tile) ?: return)
        grip = Offset(inTile.x / on.width, inTile.y / on.height)
        size = on
        this.finger = finger
        kept = panel
        landing = null
        order = chosen
        springs = true
        held = tile
    }

    /** True when the tile has another place than before. */
    fun drag(to: Offset, gap: Int, stays: Float): Boolean {
        val tile = held ?: return false
        val before = order ?: return false
        finger = to
        val others = before - tile
        val next = if (at.y + size.height / 2f > foot) others else {
            val sizes = others.map { sentence.sizes[it] ?: bank.sizes[it] ?: size }
            val now = before.indexOf(tile).takeIf { it >= 0 }
            val place = placeFor(at - sentence.corner, size, sizes, sentence.across, gap, now, stays)
            others.take(place) + tile + others.drop(place)
        }
        if (next == before) return false
        order = next
        return true
    }

    /** Ends the drag and returns the sentence it leaves. */
    fun drop(): List<Int>? = order.also {
        landing = held
        letGo()
    }

    fun letGo() {
        held = null
        order = null
    }

    /** Where [landing] goes. */
    fun goal(chosen: List<Int>): Offset? = landing?.let { if (it in chosen) sentence.of(it) else bank.of(it) }
}

/**
 * A sentence to put together: the panel with the tiles [chosen] so far and its [ending], and under it the
 * [tiles] left to pick. A tap puts a tile at the end of the sentence or takes it out. A tile can be dragged
 * too, to another place in the sentence, into it, or out of it.
 *
 * A mouse drags a tile at once. A finger does so sideways, and up and down where the page has nothing
 * to scroll. Elsewhere up and down scroll the page, and a tile held for a moment can be dragged anywhere.
 * No swipe leaves a round, and the one to the next question starts on a tile too once it is [open] no more.
 * With the keyboard, Shift and an arrow move a tile, and so do the menu of a right-click and a screen
 * reader's actions.
 *
 * [onTap] gets the sentence and the tile the keyboard goes on to, or null when there is none left to pick.
 * [onMove] gets the sentence and the tile that was moved by a key or an action, and [onDrop] the sentence
 * after a drag. [nextStop] marks the tile that takes the focus.
 */
@Composable
internal fun WordOrder(
    tiles: List<String>,
    chosen: List<Int>,
    ending: String,
    open: Boolean,
    drag: WordDrag,
    haptics: Haptics,
    nextStop: (Int) -> Modifier,
    onTap: (List<Int>, Int?) -> Unit,
    onMove: (List<Int>, Int) -> Unit,
    onDrop: (List<Int>) -> Unit,
) {
    val sentence = drag.order ?: chosen
    val scroll = LocalQuestionScroll.current
    val nowOpen by rememberUpdatedState(open)
    val nowChosen by rememberUpdatedState(chosen)
    val drop by rememberUpdatedState(onDrop)
    val feel by rememberUpdatedState(haptics)
    val keys = LocalPageKeys.current
    val focus = LocalFocusManager.current
    var area by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun tap(to: List<Int>, next: Int?) {
        drag.springs = false
        drag.landing = null
        onTap(to, next)
    }

    fun Modifier.placesOf(places: TilePlaces) = onPlaced { at -> area?.takeIf { it.isAttached }?.let { places.corner = it.localPositionOf(at) } }

    val gestures = Modifier.pointerInput(drag, scroll, keys, focus) {
        val gap = GAP.roundToPx()
        val stays = STAYS.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // The right button opens the tile's menu.
            if (!nowOpen || currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
            val tile = drag.sentence.at(down.position) ?: drag.bank.at(down.position)?.takeIf { it !in nowChosen } ?: return@awaitEachGesture
            val mouse = down.type == PointerType.Mouse
            val slop = if (mouse) MOUSE_SLOP.toPx() else viewConfiguration.touchSlop
            var moved: PointerInputChange? = null
            try {
                val hold = if (mouse) Long.MAX_VALUE else viewConfiguration.longPressTimeoutMillis
                val waited = withTimeoutOrNull(hold) {
                    moved = movesFrom(down, slop)
                    true
                } == null
                if (waited) {
                    // Let go without moving, it is a slow tap, which the tile takes as any other.
                    drag.lift(tile, down.position, nowChosen)
                    feel.confirm()
                    moved = movesFrom(down, slop)
                }
                var change = moved ?: return@awaitEachGesture
                if (!waited) {
                    val by = change.position - down.position
                    val goes = when {
                        mouse || abs(by.x) >= abs(by.y) -> true
                        else -> scroll == null || !(scroll.canScrollForward || scroll.canScrollBackward)
                    }
                    if (!goes) return@awaitEachGesture
                    drag.lift(tile, down.position, nowChosen)
                }
                // The press gave the tile the focus, and its frame would show in the place it leaves.
                if (keys?.idle != true) focus.clearFocus()
                while (true) {
                    if (drag.drag(change.position, gap, stays)) feel.tick()
                    // The page doesn't scroll, and the tile isn't tapped.
                    currentEvent.changes.forEach { it.consume() }
                    change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    // The system took the finger over, for its own way back or for a call.
                    if (change.isConsumed) break
                    if (!change.pressed) {
                        change.consume()
                        drag.drop()?.let { if (it != nowChosen) drop(it) }
                        break
                    }
                }
            } finally {
                drag.letGo()
            }
        }
    }

    Box(gestures.onPlaced { area = it }.zIndex(if (drag.held != null || drag.landing != null) 1f else 0f)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = if (LocalFold.current != null) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            val least = if (drag.held != null) with(LocalDensity.current) { drag.kept.toDp() } else 0.dp
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                border = panelOutline(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = maxOf(68.dp, least))
                    .onSizeChanged { drag.panel = it.height }
                    .onPlaced { at -> area?.takeIf { it.isAttached }?.let { drag.foot = it.localPositionOf(at).y + at.size.height } },
            ) {
                Box(Modifier.padding(PANEL_ROOM)) {
                    if (sentence.isEmpty()) {
                        Text(
                            stringResource(pointerWording(Res.string.lesson_build_tap)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(6.dp),
                        )
                    }
                    TileLines(sentence, drag.sentence, Modifier.fillMaxWidth().placesOf(drag.sentence)) {
                        sentence.forEachIndexed { at, tile ->
                            key(tile) {
                                PlacedTile(
                                    text = tiles[tile],
                                    at = at,
                                    count = sentence.size,
                                    open = open,
                                    springs = drag.springs,
                                    away = tile == drag.held || tile == drag.landing,
                                    modifier = nextStop(tile),
                                    onMove = { by ->
                                        drag.springs = true
                                        drag.landing = null
                                        onMove(chosen.minus(tile).toMutableList().apply { add(at + by, tile) }, tile)
                                    },
                                    onClick = {
                                        val left = chosen - tile
                                        tap(left, left.getOrNull(at) ?: left.lastOrNull() ?: tile)
                                    },
                                )
                            }
                        }
                        if (sentence.isNotEmpty() && ending.isNotEmpty()) {
                            Text(fr(" $ending").trim(), style = ExampleStyle.copy(fontFamily = LocalCardFont.current), modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            if (open) {
                TileLines(tiles.indices.toList(), drag.bank, Modifier.placesOf(drag.bank)) {
                    tiles.forEachIndexed { i, tile ->
                        // A chosen tile leaves its place empty, so the others stay under the finger.
                        val taken = i in sentence
                        val modifier = when {
                            taken -> Modifier.alpha(0f).clearAndSetSemantics {}
                            i == drag.held || i == drag.landing -> Modifier.alpha(0f)
                            else -> Modifier
                        }
                        // A new tile each time: Compose goes on offering the text of one whose words are gone, and a screen reader that asks for it gets an error.
                        // It is this word's own, or the next one would take over the tile that was let go.
                        key(i, taken) {
                            WordTile(tile, enabled = !taken, modifier = if (taken) modifier else modifier.then(nextStop(i)), number = i) {
                                val left = tiles.indices - chosen.toSet() - i
                                tap(chosen + i, left.firstOrNull { it > i } ?: left.lastOrNull())
                            }
                        }
                    }
                }
            }
        }
        val lifted = drag.held ?: drag.landing
        if (lifted != null) key(lifted) { LiftedTile(tiles[lifted], drag, chosen) }
    }
}

/** Waits until the finger or the mouse has gone further than [slop]. Null when it was let go before, joined by another finger, or taken by something else. */
private suspend fun AwaitPointerEventScope.movesFrom(down: PointerInputChange, slop: Float): PointerInputChange? {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull()?.takeIf { it.id == down.id && it.pressed && !it.isConsumed } ?: return null
        if ((change.position - down.position).getDistance() > slop) return change
    }
}

/** The tiles [named], and what comes after them, in lines from the left. It notes in [places] where each stands. */
@Composable
private fun TileLines(named: List<Int>, places: TilePlaces, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = GAP.roundToPx()
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val sizes = placeables.map { IntSize(it.width, it.height) }
        val stand = inLines(sizes, constraints.maxWidth, gap)
        val width = stand.indices.maxOfOrNull { stand[it].x + sizes[it].width } ?: 0
        val height = stand.indices.maxOfOrNull { stand[it].y + sizes[it].height } ?: 0
        layout(width.coerceIn(constraints.minWidth, constraints.maxWidth), height.coerceAtLeast(constraints.minHeight)) {
            places.across = constraints.maxWidth
            places.sizes = named.withIndex().associate { (i, tile) -> tile to sizes[i] }
            places.places = named.withIndex().associate { (i, tile) -> tile to stand[i] }
            placeables.forEachIndexed { i, tile -> tile.place(stand[i]) }
        }
    }
}

/** A tile in the sentence, which springs to its new place when another is moved past it. */
@Composable
private fun PlacedTile(
    text: String,
    at: Int,
    count: Int,
    open: Boolean,
    springs: Boolean,
    away: Boolean,
    modifier: Modifier,
    onMove: (Int) -> Unit,
    onClick: () -> Unit,
) {
    val animate = LocalAnimations.current
    val scope = rememberCoroutineScope()
    val motion = remember { TileMotion() }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val name = if (text == "-") stringResource(Res.string.lesson_build_hyphen) else fr(text)
    val earlier = stringResource(Res.string.today_move_earlier, name)
    val later = stringResource(Res.string.today_move_later, name)
    val place = stringResource(Res.string.today_count_of, grouped(at + 1), grouped(count))
    val moves = if (!open) emptyList() else listOfNotNull(
        MenuAction(earlier) { onMove(-1) }.takeIf { at > 0 },
        MenuAction(later) { onMove(1) }.takeIf { at < count - 1 },
    )
    Box(
        Modifier
            .onPlaced { motion.target = it.positionInParent().round() }
            .offset { motion.shift(null, animate && springs && !away, scope) { to -> animateTo(to, spring) } }
            .graphicsLayer { alpha = if (away) GHOST else 1f }
            .onKeyEvent { event ->
                val by = event.movesBy() ?: return@onKeyEvent false
                if (open && at + by in 0 until count) onMove(by)
                open
            },
    ) {
        val tile = @Composable {
            WordTile(
                text,
                enabled = open,
                modifier = modifier.semantics {
                    if (open) stateDescription = place
                    if (moves.isNotEmpty()) customActions = moves.map { move -> CustomAccessibilityAction(move.label) { move.onClick(); true } }
                },
                onClick = onClick,
            )
        }
        if (moves.isEmpty()) tile() else RightClickMenu(actions = { moves }, byHolding = false, content = tile)
    }
}

/** How far Shift and an arrow move a tile. */
private fun KeyEvent.movesBy(): Int? = if (!isPlainPress() || !isShiftPressed || !isFromKeyboard()) null else when (key) {
    Key.DirectionLeft -> -1
    Key.DirectionRight -> 1
    else -> null
}

/** The tile under the finger, over everything else, and on its way to its place once it is let go. */
@Composable
private fun LiftedTile(text: String, drag: WordDrag, chosen: List<Int>) {
    val animate = LocalAnimations.current
    val held = drag.held != null
    val lift by animateFloatAsState(if (held) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "lift")
    val left = remember { Animatable(1f) }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(held) {
        if (held) {
            // Caught again before it was home.
            left.snapTo(1f)
            return@LaunchedEffect
        }
        if (animate) left.animateTo(0f, spring)
        drag.landing = null
    }
    val shape = MaterialTheme.shapes.small
    Box(
        Modifier
            .offset {
                val goal = if (held) null else drag.goal(chosen)
                (if (goal == null) drag.at else goal + (drag.at - goal) * left.value).round()
            }
            .graphicsLayer {
                val grown = 1f + 0.04f * lift
                scaleX = grown
                scaleY = grown
                rotationZ = -2.5f * lift
            }
            .clearAndSetSemantics {}
            .onSizeChanged { drag.size = it }
            .minimumInteractiveComponentSize()
            // The system's own shadow has a hole beside a leaning tile at the edge of a wide window.
            .dropShadow(shape) {
                radius = 10.dp.toPx()
                offset = Offset(0f, 4.dp.toPx())
                alpha = SHADOW * lift.coerceIn(0f, 1f)
            }
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(ButtonDefaults.outlinedButtonBorder(), shape)
            .defaultMinSize(ButtonDefaults.MinWidth, ButtonDefaults.MinHeight)
            .padding(TILE_ROOM),
        contentAlignment = Alignment.Center,
    ) { Text(saidInFrench(fr(text)), style = tileStyle(), color = ButtonDefaults.outlinedButtonColors().contentColor) }
}

private val TILE_ROOM = PaddingValues(horizontal = 14.dp, vertical = 8.dp)

/** How many tiles have a number key. */
private const val NUMBERED = 9

@Composable
private fun tileStyle() = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current)

@Composable
private fun WordTile(text: String, enabled: Boolean, modifier: Modifier = Modifier, number: Int? = null, onClick: () -> Unit) {
    val hyphen = if (text == "-") stringResource(Res.string.lesson_build_hyphen) else null
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        // Once it is checked, the sentence is still there to be read.
        colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurface),
        border = ButtonDefaults.outlinedButtonBorder(),
        contentPadding = TILE_ROOM,
        shapes = pressShapes(MaterialTheme.shapes.small),
    ) {
        // A screen reader would pass over the sign.
        val named = if (hyphen == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = hyphen }
        if (number != null && number < NUMBERED) ChoiceKeyHint(number, Modifier.padding(end = 8.dp))
        Text(saidInFrench(fr(text)), named, style = tileStyle())
    }
}
