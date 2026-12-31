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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusPropertiesModifierNode
import androidx.compose.ui.focus.FocusTargetModifierNode
import androidx.compose.ui.focus.Focusability
import androidx.compose.ui.focus.getFocusedRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.toSize
import kotlin.math.abs

/**
 * Where the keyboard focus was in a page, or in one half of it, so that it can go back there. It is
 * kept as a place and not as a row, because a page that was left is built anew, scrolled to where it was.
 */
class KeptFocus internal constructor(private val place: MutableState<List<Float>?>, private val letGo: () -> Unit) {
    internal var node: KeptFocusNode? = null

    fun keep() {
        place.value = node?.focused()?.let { listOf(it.left, it.top, it.right, it.bottom) }
    }

    fun forget() {
        place.value = null
    }

    /** Where the focus is in here, if it is, by this part's own measure. */
    internal fun focused(): Rect? = node?.focused()

    internal fun focusOn(place: Rect): Boolean = node?.focusAt(place) ?: false

    /** Gives the focus to what comes first in the direction of [way] from a point, whether it is in view or not. */
    internal fun focusFrom(x: Float, y: Float, way: FocusDirection): Boolean = node?.focusFrom(Rect(x, y, x, y), way) ?: false

    internal fun bounds(): Rect? = node?.coordinates()?.let { Rect(Offset.Zero, it.size.toSize()) }

    internal fun rectOf(what: LayoutCoordinates): Rect? = if (what.isAttached) node?.coordinates()?.localBoundingBoxOf(what, clipBounds = false) else null

    /** A point of the window on the page, or null if it is beside it. */
    internal fun pointOf(inWindow: Offset): Offset? = node?.coordinates()?.windowToLocal(inWindow)?.takeIf { bounds()?.contains(it) == true }

    /** Whether [spot] can be seen on the page. */
    internal fun shows(spot: FocusSpot): Boolean {
        val at = spot.node?.takeIf { it.isAttached }?.requireLayoutCoordinates() ?: return false
        return rectOf(at)?.let { bounds()?.overlaps(it) } == true
    }

    /**
     * Gives the focus back to what had it. What the page shows can take a few frames to be there, so
     * this looks up to [tries] times for as long as [wanted]. False when nothing is in that place any more.
     */
    suspend fun giveBack(tries: Int = 60, wanted: () -> Boolean = { true }): Boolean {
        val (left, top, right, bottom) = place.value ?: return false
        val place = Rect(left, top, right, bottom)
        repeat(tries) {
            withFrameNanos {}
            if (!wanted()) return true
            val node = node ?: return@repeat
            if (node.focusAt(place) && node.focused()?.standsAt(place) == true) return true
            // Not on whatever came next to it, which a key pressed meanwhile would press.
            if (node.focused() != null) letGo()
        }
        return false
    }

    /** Pages that come in with a small movement are still a little off. */
    private fun Rect.standsAt(place: Rect): Boolean =
        abs(width - place.width) <= 2f && abs(height - place.height) <= 2f && abs(left - place.left) <= height / 3 && abs(top - place.top) <= height / 3
}

@Composable
fun rememberKeptFocus(): KeptFocus {
    val place = rememberSaveable { mutableStateOf<List<Float>?>(null) }
    val focus = LocalFocusManager.current
    return remember(place, focus) { KeptFocus(place) { focus.clearFocus() } }
}

/**
 * Gives the focus back to [kept] as the page it is in comes back, for as long as the learner presses
 * nothing else. Only after a key: after a touch or a click there is no focus worth having.
 */
@Composable
internal fun FocusComesBack(kept: KeptFocus, keys: PageKeys? = LocalPageKeys.current) {
    LaunchedEffect(kept) {
        if (keys?.byKeys != true) return@LaunchedEffect
        val before = keys.presses
        if (kept.giveBack { keys.presses == before } && keys.presses == before) keys.focusGiven()
        kept.forget()
    }
}

/** For a button that opens a page in the place of this one: keeps the focus for [FocusComesBack], and goes on to [open]. */
@Composable
internal fun leavesFocus(kept: KeptFocus): (open: () -> Unit) -> Unit {
    val keys = LocalPageKeys.current
    return { open ->
        if (keys?.byKeys == true) kept.keep() else kept.forget()
        open()
    }
}

/** Marks what [kept] keeps the focus of. */
fun Modifier.keepsFocus(kept: KeptFocus): Modifier = this then KeptFocusElement(kept)

private data class KeptFocusElement(val kept: KeptFocus) : ModifierNodeElement<KeptFocusNode>() {
    override fun create() = KeptFocusNode(kept)

    override fun update(node: KeptFocusNode) {
        node.kept = kept
        kept.node = node
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "keepsFocus"
    }
}

/** A focus group that can start the search for its next row or button from any place in it. */
internal class KeptFocusNode(var kept: KeptFocus) : DelegatingNode(), FocusPropertiesModifierNode {
    private val group = delegate(FocusTargetModifierNode(Focusability.Never))
    private var from: Rect? = null

    override fun onAttach() {
        kept.node = this
    }

    override fun onDetach() {
        if (kept.node === this) kept.node = null
    }

    override fun applyFocusProperties(focusProperties: FocusProperties) {
        from?.let { focusProperties.focusRect = it }
    }

    fun focused(): Rect? = if (isAttached) group.getFocusedRect() else null

    fun coordinates(): LayoutCoordinates? = if (isAttached) requireLayoutCoordinates() else null

    /** The first one down from the middle of the place's upper edge is what stands there. */
    fun focusAt(place: Rect): Boolean = focusFrom(Rect(place.center.x, place.top, place.center.x, place.bottom), FocusDirection.Down)

    fun focusFrom(place: Rect, way: FocusDirection): Boolean {
        if (!isAttached) return false
        from = place
        try {
            return group.requestFocus(way)
        } finally {
            from = null
        }
    }
}
