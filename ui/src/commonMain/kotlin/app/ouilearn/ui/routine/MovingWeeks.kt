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

package app.ouilearn.ui.routine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.moving
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.TileMotion
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_week_add_after
import app.ouilearn.ui.res.routine_week_duplicate
import app.ouilearn.ui.res.routine_week_earlier
import app.ouilearn.ui.res.routine_week_later
import app.ouilearn.ui.res.routine_week_remove
import app.ouilearn.ui.theme.LocalAnimations
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/** What can be done with a week while the weeks can be moved. */
internal class WeekChanges(
    /** Moves a week by as many places as the second number says. False when it couldn't be saved. */
    val move: suspend (number: Int, by: Int) -> Boolean,
    val add: (after: Int, copy: Boolean) -> Unit,
    val remove: (Int) -> Unit,
)

/** The order of the weeks while one of them is dragged, and until the move is saved. */
@Stable
internal class WeekOrder {
    /** The routine as it was before the move, the week that moves, and how many places on it is. */
    private data class Move(val from: Course, val number: Int, val by: Int)

    private var move by mutableStateOf<Move?>(null)
    var held by mutableStateOf<Int?>(null)
        private set

    /** Where the finger is from the top of the list, and where on the row it holds that. */
    private var finger by mutableFloatStateOf(0f)
    private var grip = 0f

    /** Where each row is and how high, by its key, and whether that was read since the last move. */
    private val rows = HashMap<Int, IntRange>()
    private var isPlaced = true

    /** A key for each week, which goes along when its number changes, so that a row moves and doesn't turn into another. */
    private var keys = HashMap<Int, Int>()
    private var next = 0

    val isMoving: Boolean get() = move != null

    /** [saved] with the week that is being moved in its new place. */
    fun shown(saved: Course): Course = move?.let { it.from.moving(it.number, it.by)?.course } ?: saved

    /** Where the week that the routine has as [number] is now. */
    fun numberOf(number: Int): Int = move?.let { it.from.moving(it.number, it.by)?.numbers?.get(number) } ?: number

    fun keyOf(number: Int): Int {
        val before = move
        val was = if (before == null) number else before.from.moving(before.number, before.by)?.numbers?.entries?.firstOrNull { it.value == number }?.key ?: number
        return keys.getOrPut(was) { next++ }
    }

    fun placed(key: Int, top: Int, height: Int) {
        rows[key] = top until top + height
        if (key == held) isPlaced = true
    }

    /** The number of the week whose row is at [y]. */
    fun at(y: Float, course: Course): Int? = course.weeks.map { it.number }.firstOrNull { rows[keyOf(it)]?.contains(y.toInt()) == true }

    fun lift(number: Int, y: Float, course: Course) {
        val key = keyOf(number)
        move = Move(course, number, 0)
        finger = y
        grip = y - (rows[key]?.first ?: 0)
        held = key
    }

    /** Where the top of the held row is. */
    fun top(): Int = (finger - grip).toInt()

    /** The finger is at [y]. True when the week took another place. */
    fun drag(y: Float): Boolean {
        finger = y
        return settle()
    }

    /** The list scrolled by [by] under a finger that keeps still. */
    fun scrolled(by: Float): Boolean = drag(finger + by)

    fun settle(): Boolean {
        val now = move ?: return false
        val row = held?.let(rows::get) ?: return false
        if (!isPlaced) return false
        val middle = top() + (row.last - row.first) / 2f
        for (by in listOf(1, -1)) {
            val there = now.from.moving(now.number, now.by + by) ?: continue
            // The row whose place it would take is the one there now.
            val other = there.numbers.getValue(now.number).let { rows[keyOf(it)] } ?: continue
            val passed = (other.first + other.last) / 2f
            if (if (by > 0) middle > passed else middle < passed) {
                move = now.copy(by = now.by + by)
                isPlaced = false
                return true
            }
        }
        return false
    }

    /** The finger let go. Gives the week that moved and by how much. The order stays as it is shown until [saved]. */
    fun drop(): Pair<Int, Int>? {
        held = null
        isPlaced = true
        val done = move?.takeIf { it.by != 0 }
        if (done == null) move = null
        return done?.let { it.number to it.by }
    }

    /** Shows the week [number] of [course] [by] places on, before that is saved. False when it can't go there. */
    fun step(number: Int, by: Int, course: Course): Boolean {
        if (course.moving(number, by) == null) return false
        move = Move(course, number, by)
        return true
    }

    /** The routine has the new order now, or keeps the old one when the move [failed]. */
    fun saved(failed: Boolean) {
        val done = move ?: return
        val numbers = done.from.moving(done.number, done.by)?.numbers
        if (failed || numbers == null) {
            move = null
            return
        }
        val before = keys
        keys = HashMap()
        before.forEach { (number, key) -> keys[numbers[number] ?: return@forEach] = key }
        move = null
    }
}

/**
 * The weeks of [course] while they can be moved: each has a handle to drag it by, and a menu with the
 * same moves for whoever doesn't drag. A mouse can take a row anywhere. Near the edge of the page the list
 * [scroll]s along.
 */
@Composable
internal fun MovingWeeks(course: Course, today: Long, inUse: Int?, scroll: ScrollState, haptics: Boolean, shown: Int?, changes: WeekChanges, modifier: Modifier = Modifier) {
    val order = remember { WeekOrder() }
    val feel = rememberHaptics(haptics)
    val scope = rememberCoroutineScope()
    val saved by rememberUpdatedState(course)
    var edge by remember { mutableIntStateOf(0) }
    var top by remember { mutableIntStateOf(0) }
    // What was moved is shown at once, and kept until the routine says the same.
    var moved by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(moved) {
        val (number, by) = moved ?: return@LaunchedEffect
        val target = order.shown(saved)
        val done = changes.move(number, by)
        if (done) withTimeoutOrNull(1_000) { snapshotFlow { saved }.first { it == target } }
        order.saved(failed = !done)
        moved = null
    }
    LaunchedEffect(edge) {
        while (edge != 0) {
            withFrameNanos {}
            val by = scroll.dispatchRawDelta(edge * SCROLL_STEP)
            if (by == 0f) break
            if (order.scrolled(by)) feel.tick()
        }
    }
    val gestures = Modifier.pointerInput(order) {
        val handle = HANDLE.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (currentEvent.buttons.isSecondaryPressed || order.isMoving) return@awaitEachGesture
            if (down.type != PointerType.Mouse && down.position.x > handle) return@awaitEachGesture
            val number = order.at(down.position.y, saved) ?: return@awaitEachGesture
            // A press goes to the row, which opens its menu.
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (!change.pressed) return@awaitEachGesture
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    change.consume()
                    break
                }
            }
            order.lift(number, down.position.y, saved)
            feel.confirm()
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        change?.consume()
                        break
                    }
                    if (order.drag(change.position.y)) feel.tick()
                    change.consume()
                    edge = edgeAt(top + change.position.y, scroll, EDGE.toPx())
                }
            } finally {
                edge = 0
                // Also when the page changes its layout in the middle of a drag.
                moved = order.drop()
            }
        }
    }
    val now = order.shown(course)
    val used = inUse?.let(order::numberOf)
    val beside = shown?.let(order::numberOf)
    val current = weekNow(now, today)
    val animate = LocalAnimations.current
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    Column(modifier.onPlaced { top = it.positionInParent().y.toInt() }.bleed(PLACE_INSET).then(gestures)) {
        now.weeks.forEachIndexed { i, week ->
            val id = order.keyOf(week.number)
            key(id) {
                val motion = remember { TileMotion() }
                val lifted = order.held == id
                // On its way to its place it still lies over the other rows, whose text must not show through.
                val up = lifted || motion.aloft
                var menu by remember { mutableStateOf(false) }
                val presses = remember { MutableInteractionSource() }
                fun by(places: Int): (() -> Unit)? = if (now.moving(week.number, places) == null) null else ({
                    if (!order.isMoving && order.step(week.number, places, course)) moved = week.number to places
                })
                val actions = listOfNotNull(
                    by(-1)?.let { Triple(stringResource(Res.string.routine_week_earlier, week.number), Icons.Outlined.ArrowUpward, it) },
                    by(1)?.let { Triple(stringResource(Res.string.routine_week_later, week.number), Icons.Outlined.ArrowDownward, it) },
                    if (now.weeks.size < Course.MAX_WEEKS) Triple(stringResource(Res.string.routine_week_add_after), Icons.Outlined.Add) { changes.add(week.number, false) } else null,
                    if (now.weeks.size < Course.MAX_WEEKS) Triple(stringResource(Res.string.routine_week_duplicate), Icons.Outlined.ContentCopy) { changes.add(week.number, true) } else null,
                    if (now.weeks.size > 1) Triple(stringResource(Res.string.routine_week_remove), Icons.Outlined.Remove) { changes.remove(week.number) } else null,
                )
                Box(
                    Modifier
                        .zIndex(if (up) 1f else 0f)
                        .onPlaced {
                            motion.target = it.positionInParent().round()
                            order.placed(id, motion.target.y, it.size.height)
                            if (lifted) order.settle()
                        }
                        .offset { motion.shift(if (lifted) IntOffset(0, order.top()) else null, animate && order.isMoving, scope) { to -> animateTo(to, spring) } },
                ) {
                    // Taken up it is there at once, over whatever it passes. Back in its place it lies down gently.
                    val settling by animateFloatAsState(if (up) 1f else 0f, if (up) snap() else MaterialTheme.motionScheme.defaultEffectsSpec(), label = "settling")
                    val height = if (up) 1f else settling
                    val high = MaterialTheme.colorScheme.surfaceContainerHigh
                    val ground = lerp(if (week.number == beside) MaterialTheme.colorScheme.secondaryContainer else high.copy(alpha = 0f), high, height)
                    val shape = MaterialTheme.shapes.medium
                    val row = Modifier.shadow(6.dp * height, shape, clip = false).clip(shape).background(ground)
                    if (i > 0 && !up) PlaceDivider()
                    WeekRow(
                        week,
                        weekDetail(week),
                        weekTag(week, current, used),
                        row.clickable(presses, LocalIndication.current, role = Role.Button) { menu = true }
                            .semantics { customActions = actions.map { (label, _, act) -> CustomAccessibilityAction(label) { act(); true } } },
                        shown = week.number == beside,
                        start = { Icon(Icons.Outlined.DragIndicator, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)) },
                    ) {
                        Box {
                            Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
                                actions.forEach { (label, icon, act) ->
                                    DropdownMenuItem({ Text(label) }, { if (menu) { menu = false; act() } }, leadingIcon = { Icon(icon, contentDescription = null) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Which way the page scrolls while a finger is at [y] in all of it: down near the foot of the page, up near its top. */
private fun edgeAt(y: Float, scroll: ScrollState, near: Float): Int {
    val inPage = y - scroll.value
    return if (inPage > scroll.viewportSize - near) 1 else if (inPage < near) -1 else 0
}

/** The part of a row that a finger can drag it by. */
private val HANDLE = 56.dp
private val EDGE = 72.dp
private const val SCROLL_STEP = 14f
