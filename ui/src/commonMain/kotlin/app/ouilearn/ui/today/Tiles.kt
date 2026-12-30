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
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.today.TodayTile
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.ui.ConjugationRoute
import app.ouilearn.ui.ReadingRoute
import app.ouilearn.ui.components.TILE_END_GAP
import app.ouilearn.ui.components.TILE_END_ICON
import app.ouilearn.ui.components.TILE_GAP
import app.ouilearn.ui.components.Tile
import app.ouilearn.ui.components.TileInColumn
import app.ouilearn.ui.components.TileInRow
import app.ouilearn.ui.components.TileWithIconAtEnd
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.inWords
import app.ouilearn.ui.components.isMenuPress
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.nameBesideIcon
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.tenseHint
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.components.tenseLabelWithHint
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.notes.shortName
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_card_level
import app.ouilearn.ui.res.culture_joke
import app.ouilearn.ui.res.today_add
import app.ouilearn.ui.res.today_count_of
import app.ouilearn.ui.res.today_move_earlier
import app.ouilearn.ui.res.today_move_later
import app.ouilearn.ui.res.today_short_text
import app.ouilearn.ui.res.today_take_off
import app.ouilearn.ui.res.today_tile_easier
import app.ouilearn.ui.res.today_tile_expressions
import app.ouilearn.ui.res.today_tile_gender
import app.ouilearn.ui.res.today_tile_listening
import app.ouilearn.ui.res.today_tile_notes
import app.ouilearn.ui.res.today_tile_small_words
import app.ouilearn.ui.res.today_tile_say
import app.ouilearn.ui.res.today_tile_situations
import app.ouilearn.ui.res.today_tile_tenses
import app.ouilearn.ui.res.today_tile_topics
import app.ouilearn.ui.res.triage_done_title
import app.ouilearn.ui.res.triage_none_title
import app.ouilearn.ui.search.look
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The [tenses] a tap on the Conjugation tile asks about. [fromLesson] means they come from the lesson
 * done last, so the tap starts a round of them at once; otherwise it opens the page that sets one up.
 * [level] is set while they are the ones for that level.
 */
data class TileTenses(val tenses: Set<VerbTense>, val fromLesson: Boolean, val level: Level? = null) {
    companion object {
        /** The learner's own tenses if they ticked any, then those of the last lesson that taught some, then the ones for their level. */
        fun of(level: Level, choices: ConjugationChoices, lessons: List<Lesson>, finished: Map<String, Long>, right: Int): TileTenses {
            val taught = lessons.filter { it.id in finished && it.practice.verbTenses.isNotEmpty() }
                .asReversed().maxByOrNull { finished.getValue(it.id) }
            if (taught != null && !choices.tensesPicked) return TileTenses(taught.practice.verbTenses.toSet(), fromLesson = true)
            val beginning = ConjugationChoices.beginsVerbs(lessons, finished.keys, right)
            return TileTenses(choices.tensesFor(level, beginning), fromLesson = false, level = level.takeIf { !choices.tensesPicked })
        }
    }
}

/** The page behind a tile, named and drawn as in Learn and in the search. */
internal val TodayTile.place: SearchPlace
    get() = when (this) {
        TodayTile.Gender -> SearchPlace.Gender
        TodayTile.SmallWords -> SearchPlace.SmallWords
        TodayTile.Conjugation -> SearchPlace.Conjugation
        TodayTile.Expressions -> SearchPlace.Expressions
        TodayTile.Constructions -> SearchPlace.Constructions
        TodayTile.LinkingWords -> SearchPlace.LinkingWords
        TodayTile.Mistakes -> SearchPlace.Mistakes
        TodayTile.EasierWords -> SearchPlace.EasierWords
        TodayTile.Topics -> SearchPlace.Topics
        TodayTile.Notes -> SearchPlace.Notes
        TodayTile.ShortText -> SearchPlace.Reading
        TodayTile.Listening -> SearchPlace.Listening
        TodayTile.SituationDrill -> SearchPlace.SituationDrill
        TodayTile.Culture -> SearchPlace.Culture
    }

/** Its name on the tile and wherever the tile is spoken of: the page's own title, shortened where a tile has no room for it. */
internal val TodayTile.title: StringResource
    get() = when (this) {
        TodayTile.Expressions -> Res.string.today_tile_expressions
        TodayTile.ShortText -> Res.string.today_short_text
        TodayTile.SituationDrill -> Res.string.today_tile_say
        else -> place.look.title
    }

/** A tile as it stands on the page, with what a tap will ask under its name. */
@Composable
internal fun TodayTile.shown(ui: TilesUi, onOpen: (Any) -> Unit): Tile {
    val look = place.look
    val route = when {
        this == TodayTile.Conjugation && ui.tenses.fromLesson -> ConjugationRoute(Practice.tenseKey(ui.tenses.tenses))
        this == TodayTile.ShortText && ui.text != null -> ReadingRoute(ui.text.id)
        else -> look.opens
    }
    return Tile(look.icon, stringResource(title), line(ui)) { onOpen(route) }
}

@Composable
private fun TodayTile.line(ui: TilesUi): String? = when (this) {
    TodayTile.Gender -> stringResource(Res.string.today_tile_gender)
    TodayTile.SmallWords -> stringResource(Res.string.today_tile_small_words)
    TodayTile.Conjugation -> {
        val tenses = ui.tenses.tenses
        val level = ui.tenses.level
        if (level != null && tenses.size > 1) stringResource(Res.string.conj_card_level, level.name)
        // « Présent » alone says little to a beginner. A longer hint wouldn't fit.
        else if (tenses.size == 1 && (tenseHint(tenses.first())?.length ?: SHORT_HINT) < SHORT_HINT) tenseLabelWithHint(tenses.first())
        else if (tenses.size <= NAMED_TENSES) tenses.map { tenseLabel(it) }.joinToString(", ")
        else tenseCount(ui)
    }
    TodayTile.Expressions -> levels(ui, PhraseKind.Expressions)
    TodayTile.Constructions -> levels(ui, PhraseKind.Constructions)
    TodayTile.LinkingWords -> levels(ui, PhraseKind.LinkingWords)
    TodayTile.Mistakes -> ui.level.name
    TodayTile.EasierWords ->
        if (ui.untriaged > 0) minOf(ui.untriaged, FEW_WORDS).let { pluralStringResource(Res.plurals.today_tile_easier, it, it) }
        else stringResource(if (ui.level == Level.A1) Res.string.triage_none_title else Res.string.triage_done_title)
    TodayTile.Topics -> {
        val french = frenchUi()
        ui.topics.joinToString(", ") { it.title(french) }.ifEmpty { stringResource(Res.string.today_tile_topics) }
    }
    TodayTile.Notes -> ui.note?.shortName() ?: stringResource(Res.string.today_tile_notes)
    TodayTile.ShortText -> ui.text?.let { fr(it.title) }
    TodayTile.Listening -> stringResource(Res.string.today_tile_listening)
    TodayTile.SituationDrill -> stringResource(Res.string.today_tile_situations)
    TodayTile.Culture -> ui.culture?.let { fr(it.title) } ?: stringResource(Res.string.culture_joke)
}

private const val NAMED_TENSES = 2

/** A tense's English hint with fewer letters than this stands beside its name on the tile: "Présent · present". */
private const val SHORT_HINT = 13

/** There can be thousands of easier words to check, so the tile asks for a few at a time. */
private const val FEW_WORDS = 10

@Composable
private fun tenseCount(ui: TilesUi): String = ui.tenses.tenses.size.let { pluralStringResource(Res.plurals.today_tile_tenses, it, it) }

@Composable
private fun levels(ui: TilesUi, kind: PhraseKind): String {
    val levels = ui.phraseLevels.getValue(kind).sorted()
    val run = levels.size > 2 && levels.last().ordinal - levels.first().ordinal == levels.size - 1
    return if (run) "${levels.first().name}–${levels.last().name}" else inWords(levels.map { it.name })
}

/** What the learner is doing with the tiles: whether they move, which the navigation around Today ends too, and the one held. */
@Stable
internal class TileBoardState(moving: MutableState<Boolean> = mutableStateOf(false)) {
    /** The tiles can be moved, taken off, and added. */
    var moving by moving

    /** The order while a tile is held, before it is saved; null otherwise. */
    var order by mutableStateOf<List<TodayTile>?>(null)
        internal set
    internal var held by mutableStateOf<TodayTile?>(null)

    /** Where the top left corner of the held tile is, on the board. */
    internal var at by mutableStateOf(Offset.Zero)
    internal var grid by mutableStateOf(Grid())

    /** Where the finger is, and where on the tile it holds it: how far along, as a part of its width, and how far down. */
    private var finger = Offset.Zero
    private var grip = Offset.Zero

    internal fun lift(index: Int, finger: Offset) {
        val corner = grid.place(index)
        this.finger = finger
        grip = Offset((finger.x - corner.x) / grid.width(index), finger.y - corner.y)
        settle(index)
    }

    internal fun drag(index: Int, by: Offset) {
        finger += by
        settle(index)
    }

    /** Puts the held tile under the finger, which stays on it when the place [index] is wider or narrower than its last. */
    internal fun settle(index: Int) {
        at = finger - Offset(grip.x * grid.width(index), grip.y)
    }

    /**
     * The place the held tile is over. It goes by a tile as wide as those of the first row, whatever width
     * the held one has just now: a place found from that would change as soon as the tile took it, and the
     * tile would jump back and forth.
     */
    internal fun over(): Int = grid.nearest(finger - Offset(grip.x * grid.width(0), grip.y))

    /** No tile is held any more. */
    internal fun letGo() {
        held = null
        order = null
    }
}

/**
 * The [count] cells of the board, [columns] in a row that is [across] wide. The last row is shared by the
 * cells that are left. Each of the first gaps of a row can be a pixel wider, so its last tile ends where
 * the panels do.
 */
internal data class Grid(val count: Int = 0, val columns: Int = 1, val across: Int = 0, val height: Int = 0, val gap: Int = 0) {
    private fun inRowOf(index: Int) = minOf(columns, count - index / columns * columns)

    fun width(index: Int) = inRowOf(index).let { (across - gap * (it - 1)) / it }

    fun place(index: Int): IntOffset {
        val column = index % columns
        val spare = inRowOf(index).let { (across - gap * (it - 1)) % it }
        return IntOffset(column * (width(index) + gap) + minOf(column, spare), (index / columns) * (height + gap))
    }

    /** The cell under [point], or null between cells. */
    fun cellAt(point: Offset): Int? = (0 until count).firstOrNull { i ->
        val corner = place(i)
        point.x >= corner.x && point.x < corner.x + width(i) && point.y >= corner.y && point.y < corner.y + height
    }

    /** The cell nearest to a tile as wide as the first cell whose top left corner is at [corner]. In a wider cell it can be anywhere along it. */
    fun nearest(corner: Offset): Int = (0 until count).minBy { i ->
        val start = place(i)
        val end = start.x + width(i) - width(0)
        val x = corner.x.coerceIn(start.x.toFloat(), maxOf(start.x, end).toFloat())
        (Offset(x, start.y.toFloat()) - corner).getDistanceSquared()
    }
}

/**
 * The practice tiles, [columns] in a row, or one fewer when that would leave a tile alone in the last of
 * them. When a name would need a second line in [width] there are two, and with large text they are one
 * under the other. What is left at the end shares its row. In columns each is at least [tileHeight] high,
 * and with [halves] there are two instead of more as soon as the board is high enough for them, since
 * tiles as tall as that would be mostly empty. With [iconAtEnd] the text is larger and has the icon beside
 * it instead of above it, as long as every name fits there.
 *
 * Holding a tile lifts it, and from then on every tile can be dragged, taken off with its minus, or
 * moved from its menu until the learner is done. A mouse can also drag a tile by its handle at once,
 * and right-click it for the menu. A screen reader has the same moves as actions of each tile.
 */
@Composable
internal fun TileBoard(
    tiles: List<TodayTile>,
    ui: TilesUi,
    state: TileBoardState,
    columns: Int,
    width: Dp,
    tileHeight: Dp,
    haptics: Boolean,
    onOpen: (Any) -> Unit,
    onOrder: (List<TodayTile>) -> Unit,
    onTakeOff: (TodayTile) -> Unit,
    modifier: Modifier = Modifier,
    halves: Boolean = false,
    iconAtEnd: Boolean = false,
) {
    val order = state.order ?: tiles
    val named = order.map { it to it.shown(ui, onOpen) }
    val style = MaterialTheme.typography.titleSmall
    val names = named.map { it.second.name }
    val large = largeText()
    val even = if (columns > PHONE_COLUMNS && names.size > 1 && names.size % columns == 1) columns - 1 else columns
    // As many across as fit. On a narrow phone two do with a little less room at their sides, unless the text is large.
    val (across, side) = listOfNotNull(
        even to if (even > PHONE_COLUMNS) Spacing.m else Spacing.l,
        PHONE_COLUMNS to Spacing.l,
        (PHONE_COLUMNS to Spacing.m).takeIf { !large },
    )
        .filter { (count, side) -> labelsFit(names, (width - TILE_GAP * (count - 1)) / count - side * 2, style, min = style.fontSize) }
        .firstOrNull() ?: (1 to Spacing.l)
    // Only the height the board gets tells whether there are two after all. What the tiles say follows then.
    val halved by remember(state) { derivedStateOf { state.grid.columns == PHONE_COLUMNS } }
    val wider = halves && across > PHONE_COLUMNS && halved
    val inRow = if (wider) PHONE_COLUMNS else across
    val inset = if (wider) Spacing.l else side
    val inColumns = inRow > 1
    // Tenses that don't fit on the tile's one line are counted instead of cut off.
    val small = MaterialTheme.typography.bodySmall
    val whole = (width - TILE_GAP * (inRow - 1)) / inRow
    // In a smaller window the names keep their usual size there, with a little less room at their sides.
    val (nameStyle, endInset) = listOf(nameBesideIcon() to Spacing.l, style to Spacing.l, style to Spacing.m)
        .firstOrNull { (name, side) -> labelsFit(names, whole - side * 2 - TILE_END_GAP - TILE_END_ICON, name, min = name.fontSize) } ?: (style to Spacing.m)
    val besideIcon = whole - endInset * 2 - TILE_END_GAP - TILE_END_ICON
    val atEnd = iconAtEnd && inColumns && !large && labelsFit(names, besideIcon, nameStyle, min = nameStyle.fontSize)
    val inTile = if (atEnd) besideIcon else whole - inset * 2
    val lineStyle = if (atEnd) MaterialTheme.typography.bodyMedium else small
    val cut = inColumns && !labelsFit(named.filter { it.first == TodayTile.Conjugation }.mapNotNull { it.second.line }, inTile, lineStyle, min = lineStyle.fontSize)
    val counted = tenseCount(ui)
    val shown = if (cut) named.map { (tile, look) -> tile to if (tile == TodayTile.Conjugation) look.copy(line = counted) else look } else named
    // Large text may need a second line. Every tile then keeps room for one, so that the names stay level.
    val lines = if (large && !labelsFit(shown.mapNotNull { it.second.line }, inTile, small, min = small.fontSize)) 2 else 1
    val feel = rememberHaptics(haptics)
    val currentTiles by rememberUpdatedState(tiles)
    val save by rememberUpdatedState(onOrder)
    val outline = MaterialTheme.colorScheme.outline
    val corner = Spacing.l

    fun lift(tile: TodayTile, finger: Offset) {
        state.order = currentTiles
        state.lift(currentTiles.indexOf(tile), finger)
        state.held = tile
        feel.confirm()
    }

    fun drag(by: Offset) {
        val held = state.held ?: return
        val now = state.order ?: return
        state.drag(now.indexOf(held), by)
        val to = state.over()
        if (now.indexOf(held) != to) {
            state.order = now.minus(held).toMutableList().apply { add(to, held) }
            state.settle(to)
            feel.tick()
        }
    }

    fun drop() {
        val now = state.order
        state.letGo()
        if (now != null && now != currentTiles) save(now)
    }

    val gestures = Modifier.pointerInput(state) {
        val badge = BADGE_TARGET.toPx() / 2 + BADGE_INSET.toPx()
        val handle = HANDLE_TARGET.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // The right button opens the tile's menu, however long it is held.
            if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
            val index = state.grid.cellAt(down.position) ?: return@awaitEachGesture
            val tile = currentTiles.getOrNull(index) ?: return@awaitEachGesture
            val inTile = down.position - state.grid.place(index).let { Offset(it.x.toFloat(), it.y.toFloat()) }
            if (state.moving && inTile.x < badge && inTile.y < badge) return@awaitEachGesture
            val atHandle = down.type == PointerType.Mouse && inTile.x > state.grid.width(index) - handle && inTile.y < handle
            var last = down.position
            if (state.moving || atHandle) {
                // A tap goes to the tile; it is lifted once the finger has moved.
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    if (!change.pressed) return@awaitEachGesture
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        change.consume()
                        break
                    }
                }
            } else {
                // Let go, scrolled, or pinched before the time is up, it isn't a hold.
                val heldLong = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.singleOrNull()?.takeIf { it.id == down.id && it.pressed }
                    } while (change != null && (change.position - down.position).getDistance() <= viewConfiguration.touchSlop)
                } == null
                if (!heldLong) return@awaitEachGesture
                state.moving = true
            }
            lift(tile, down.position)
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        change?.consume()
                        break
                    }
                    drag(change.position - last)
                    last = change.position
                    // The page neither scrolls nor changes tabs while a tile is held.
                    change.consume()
                }
                drop()
            } finally {
                // The board can leave the page in the middle of a drag, when the window changes its layout.
                state.letGo()
            }
        }
    }

    Layout(
        modifier = modifier
            .then(gestures)
            .drawBehind {
                val held = state.held ?: return@drawBehind
                val index = (state.order ?: return@drawBehind).indexOf(held)
                val place = state.grid.place(index)
                val line = 1.5.dp.toPx()
                drawRoundRect(
                    outline,
                    topLeft = Offset(place.x + line / 2, place.y + line / 2),
                    size = Size(state.grid.width(index) - line, state.grid.height - line),
                    cornerRadius = CornerRadius(corner.toPx()),
                    style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                )
            },
        content = {
            shown.forEachIndexed { i, (tile, look) ->
                key(tile) {
                    BoardTile(
                        tile = look,
                        index = i,
                        count = shown.size,
                        inColumn = inColumns,
                        inset = if (atEnd) endInset else inset,
                        lines = lines,
                        besideIcon = nameStyle.takeIf { atEnd },
                        moving = state.moving,
                        held = { state.at.takeIf { state.held == tile } },
                        moved = { state.moving || state.held != null },
                        onMove = { by -> onOrder(tiles.minus(tile).toMutableList().apply { add(i + by, tile) }) },
                        onTakeOff = { onTakeOff(tile) },
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val gap = TILE_GAP.roundToPx()
        val width = constraints.maxWidth
        fun natural(inRow: Int) = ((width - gap * (inRow - 1)) / inRow).let { cell -> measurables.maxOfOrNull { it.minIntrinsicHeight(cell) } ?: 0 }
        fun rows(inRow: Int) = (measurables.size + inRow - 1) / inRow
        fun spread(inRow: Int) = if (measurables.isEmpty()) 0 else (constraints.minHeight - gap * (rows(inRow) - 1)) / rows(inRow)
        val inRow = if (halves && across > PHONE_COLUMNS && spread(PHONE_COLUMNS) >= natural(PHONE_COLUMNS)) PHONE_COLUMNS else across
        val rows = rows(inRow)
        val height = maxOf(natural(inRow), spread(inRow), if (inColumns) tileHeight.roundToPx() else 0)
        val grid = Grid(measurables.size, inRow, width, height, gap)
        val placeables = measurables.mapIndexed { i, tile -> tile.measure(Constraints.fixed(grid.width(i), height)) }
        layout(width, (height * rows + gap * (rows - 1)).coerceAtLeast(0)) {
            state.grid = grid
            placeables.forEachIndexed { i, tile -> tile.place(grid.place(i)) }
        }
    }
}

/** One tile, with its minus and its menu. It springs to its new place when another tile takes the old one. */
@Composable
private fun BoardTile(
    tile: Tile,
    index: Int,
    count: Int,
    inColumn: Boolean,
    inset: Dp,
    lines: Int,
    besideIcon: TextStyle?,
    moving: Boolean,
    held: () -> Offset?,
    moved: () -> Boolean,
    onMove: (Int) -> Unit,
    onTakeOff: () -> Unit,
) {
    val animate = LocalAnimations.current
    val scope = rememberCoroutineScope()
    val motion = remember { TileMotion() }
    val lifted = held() != null
    val lift by animateFloatAsState(if (lifted) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "lift")
    val lean = remember { Animatable(0f) }
    val beat = animMs(70)
    LaunchedEffect(moving) {
        // A short shake shows the tiles can be moved now. It ends by itself, so nothing keeps moving on the page.
        if (moving && animate) {
            repeat(SHAKES) {
                lean.animateTo(SHAKE, tween(beat))
                lean.animateTo(-SHAKE, tween(beat))
            }
        }
        if (animate) lean.animateTo(0f, tween(beat)) else lean.snapTo(0f)
    }
    var menu by remember { mutableStateOf(false) }
    val earlier = stringResource(Res.string.today_move_earlier, tile.name)
    val later = stringResource(Res.string.today_move_later, tile.name)
    val off = stringResource(Res.string.today_take_off, tile.name)
    val place = stringResource(Res.string.today_count_of, grouped(index + 1), grouped(count))
    val actions = buildList {
        if (index > 0) add(CustomAccessibilityAction(earlier) { onMove(-1); true })
        if (index < count - 1) add(CustomAccessibilityAction(later) { onMove(1); true })
        if (count > 1) add(CustomAccessibilityAction(off) { onTakeOff(); true })
    }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val shape = MaterialTheme.shapes.large
    Box(
        Modifier
            .zIndex(if (lifted || lift > 0.01f) 1f else 0f)
            .onPlaced { motion.target = it.positionInParent().round() }
            .offset { motion.shift(held()?.round(), animate && moved(), scope) { to -> animateTo(to, spring) } }
            .graphicsLayer {
                val grown = 1f + 0.04f * lift
                scaleX = grown
                scaleY = grown
                rotationZ = -2.5f * lift + if (index % 2 == 0) lean.value else -lean.value
                shadowElevation = 10.dp.toPx() * lift.coerceIn(0f, 1f)
                this.shape = shape
            }
            .hoverable(hover)
            .onKeyEvent { event -> event.isMenuPress().also { if (it) menu = true } }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            event.changes.forEach { it.consume() }
                            menu = true
                        }
                    }
                }
            },
    ) {
        val shown = if (moving) tile.copy(onClick = { menu = true }) else tile
        val semantics = Modifier.semantics {
            customActions = actions
            if (moving) stateDescription = place
        }
        when {
            besideIcon != null -> TileWithIconAtEnd(shown, semantics.fillMaxSize(), inset, besideIcon)
            inColumn -> TileInColumn(shown, semantics.fillMaxSize(), inset, lines)
            else -> TileInRow(shown, semantics.fillMaxSize(), chevron = !moving)
        }
        if (hovered && !moving && pointsWithMouse()) {
            Icon(
                Icons.Outlined.DragIndicator,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.m).size(20.dp),
            )
        }
        if (moving && !lifted && count > 1) {
            Minus(off, onTakeOff)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
            if (index > 0) DropdownMenuItem({ Text(earlier) }, { menu = false; onMove(-1) }, leadingIcon = { Icon(Icons.Outlined.ArrowUpward, contentDescription = null) })
            if (index < count - 1) DropdownMenuItem({ Text(later) }, { menu = false; onMove(1) }, leadingIcon = { Icon(Icons.Outlined.ArrowDownward, contentDescription = null) })
            if (count > 1) DropdownMenuItem({ Text(off) }, { menu = false; onTakeOff() }, leadingIcon = { Icon(Icons.Outlined.Remove, contentDescription = null) })
        }
    }
}

/** The round minus on a tile's corner, which takes it off. */
@Composable
private fun Minus(label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.offset(BADGE_INSET - BADGE_TARGET / 2, BADGE_INSET - BADGE_TARGET / 2).size(BADGE_TARGET).semantics { contentDescription = label },
    ) {
        Box(
            Modifier
                .size(26.dp)
                .background(MaterialTheme.colorScheme.surface, CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(18.dp)) }
    }
}

/**
 * The short text's tile where there is room for the text itself: its first [lines] in a panel, which has
 * one place on the page. It can be taken off like the tiles, unless it is the last one ([onTakeOff] is null).
 */
@Composable
internal fun ShortTextTile(text: ReadingText, lines: Int, moving: Boolean, onOpen: (Any) -> Unit, onTakeOff: (() -> Unit)?, modifier: Modifier = Modifier) {
    val off = stringResource(Res.string.today_take_off, stringResource(TodayTile.ShortText.title))
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        ShortTextPanel(
            text,
            onOpen = { if (moving) menu = onTakeOff != null else onOpen(it) },
            modifier = Modifier.fillMaxHeight().semantics {
                customActions = listOfNotNull(onTakeOff?.let { CustomAccessibilityAction(off) { it(); true } })
            },
            lines = lines,
        )
        if (onTakeOff != null) {
            if (moving) Minus(off, onTakeOff)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
                DropdownMenuItem({ Text(off) }, { menu = false; onTakeOff() }, leadingIcon = { Icon(Icons.Outlined.Remove, contentDescription = null) })
            }
        }
    }
}

private const val PHONE_COLUMNS = 2

private const val SHAKES = 2
private const val SHAKE = 1.2f
private val BADGE_TARGET = 48.dp
private val BADGE_INSET = 6.dp
private val HANDLE_TARGET = 44.dp

/** Where a tile is on its way to its place on the board. */
private class TileMotion {
    var target by mutableStateOf(IntOffset.Zero)
    private var way: Animatable<IntOffset, AnimationVector2D>? by mutableStateOf(null)
    private var held: IntOffset? = null

    /** How far from its place the tile is drawn: under the finger at [at], or between its last place and this one. */
    fun shift(at: IntOffset?, animate: Boolean, scope: CoroutineScope, go: suspend Animatable<IntOffset, AnimationVector2D>.(IntOffset) -> Unit): IntOffset {
        if (at != null) {
            held = at
            return at - target
        }
        held?.let { way = Animatable(it, IntOffset.VectorConverter) }
        val dropped = held != null
        held = null
        val now = way
        if (!animate && !dropped && now?.isRunning != true) {
            way = null
            return IntOffset.Zero
        }
        val moving = now.takeIf { !dropped } ?: way ?: Animatable(target, IntOffset.VectorConverter).also { way = it }
        if (moving.targetValue != target) scope.launch { moving.go(target) }
        return moving.value - target
    }
}

/** The button that adds a tile back, with the practice that isn't on Today. */
@Composable
internal fun AddTile(missing: List<TodayTile>, onAdd: (TodayTile) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, enabled = missing.isNotEmpty(), shapes = pressShapes()) { Text(stringResource(Res.string.today_add)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            missing.forEach { tile ->
                DropdownMenuItem(
                    text = { Text(stringResource(tile.title)) },
                    leadingIcon = { Icon(tile.place.look.icon, contentDescription = null) },
                    trailingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { open = false; onAdd(tile) },
                )
            }
        }
    }
}
