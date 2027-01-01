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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.Spacing

/**
 * A button in a screen's bar as the system draws it: its name, the SF Symbol iOS shows for it (none
 * for a button that shows its name, such as Done), whether it can be pressed, whether it is on (a
 * toggle such as a star), and what it does. A button with a [menu] opens it instead, and an item
 * that is [on] shows a check mark.
 */
class NativeBarButton(
    val label: String,
    val symbol: String,
    val enabled: Boolean,
    val on: Boolean,
    val onClick: () -> Unit,
    val menu: List<NativeBarButton> = emptyList(),
)

/**
 * A screen's bar drawn by the platform instead of Compose: the iOS app sets one around each page,
 * so the title and buttons go into its navigation bar. Elsewhere there is none, and [ScreenBar]
 * draws the Compose bar as before.
 */
interface NativeBar {
    fun title(title: String)

    /**
     * What the screen's own back or close button does, such as stopping a round before leaving.
     * The platform calls it from the close button of a screen shown over the tabs; a screen in a
     * navigation stack goes back with the system's own button and gesture.
     */
    fun back(onBack: (() -> Unit)?)

    /**
     * The screen has a step to take before it may be left, such as asking about unsaved changes or
     * going back to a lesson's text from its practice. While [held], the platform's back button on
     * a page in a stack does what [back] was given instead of leaving the page.
     */
    fun holdBack(held: Boolean)

    fun buttons(buttons: List<NativeBarButton>)

    /** The page's search field in the bar: what is typed, its placeholder, and where typing goes; null for none. */
    fun search(search: BarSearch?)

    /** Puts the cursor in the bar's search field, as soon as the page is on screen. */
    fun focusSearch()

    /** The colour, as ARGB, of a panel that reaches the foot of the screen; null when the screen has none. */
    fun foot(argb: Int?)
}

/**
 * Inside a panel that reaches the foot of the screen: tells a platform frame the panel's colour, so
 * the strip the system keeps under the screen, where the home indicator is, reads as part of the
 * panel. A panel narrower than the page, as on a wide screen, says nothing: the strip is as wide as
 * the page and would stick out on both sides.
 */
@Composable
fun FootOfPage() {
    val bar = LocalNativeBar.current ?: return
    val color = MaterialTheme.colorScheme.surfaceColorAtElevation(LocalAbsoluteTonalElevation.current)
    var acrossThePage by remember { mutableStateOf(false) }
    Spacer(
        Modifier.fillMaxWidth().onGloballyPositioned {
            acrossThePage = it.size.width > 0 && it.size.width >= it.findRootCoordinates().size.width - 1
        },
    )
    DisposableEffect(bar, color, acrossThePage) {
        bar.foot(if (acrossThePage) color.toArgb() else null)
        onDispose { bar.foot(null) }
    }
}

/** A search field the platform draws in a page's bar. */
class BarSearch(val query: String, val prompt: String, val onQuery: (String) -> Unit)

val LocalNativeBar = staticCompositionLocalOf<NativeBar?> { null }

/**
 * A screen's top bar. [bar] draws it in Compose, with [actions] in its actions slot. Where the
 * platform draws the bar ([LocalNativeBar]), [title] goes there instead, and the [BarButton]s in
 * [actions] become its buttons; anything else [actions] composes, such as the sheet an (i) button
 * opens, stays in the screen. [onBack] is what the bar's back or close button does.
 */
@Composable
fun ScreenBar(
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    onBack: (() -> Unit)? = null,
    bar: @Composable (actions: @Composable RowScope.() -> Unit) -> Unit,
) {
    val native = LocalNativeBar.current
    if (native == null) {
        bar { EndMargin(actions) }
        return
    }
    val back by rememberUpdatedState(onBack)
    val hasBack = onBack != null
    val leaves = LocalStepLeaves.current
    SideEffect {
        if (leaves) return@SideEffect
        native.title(title)
        native.back(if (hasBack) ({ back?.invoke() }) else null)
    }
    val collector = remember(native) { BarButtons(native) }
    // Before the next step's bar has its buttons there.
    DisposableEffect(collector, leaves) {
        if (leaves) collector.leave() else collector.stay()
        onDispose {}
    }
    CompositionLocalProvider(LocalBarButtons provides collector) {
        Row(Modifier.size(0.dp), content = actions)
    }
}

/** [actions], or where there are none, enough room for a long title to end as far from the edge as the page under it. */
@Composable
private fun EndMargin(actions: @Composable RowScope.() -> Unit) = Layout({ Row(verticalAlignment = Alignment.CenterVertically, content = actions) }) { measurables, constraints ->
    val row = measurables.first().measure(constraints)
    layout(if (row.width == 0) Spacing.s.roundToPx() else row.width, row.height) { row.placeRelative(0, 0) }
}

/**
 * A button in a [ScreenBar]'s actions: [content] draws it in Compose, unchanged; in a bar the
 * platform draws, it is [label] with [symbol] there instead, opening [menu] if it has one.
 */
@Composable
fun BarButton(
    label: String,
    symbol: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    on: Boolean = false,
    menu: List<NativeBarButton> = emptyList(),
    content: @Composable () -> Unit,
) {
    val buttons = LocalBarButtons.current
    if (buttons == null) {
        content()
        return
    }
    val click by rememberUpdatedState(onClick)
    val slot = remember(buttons) { BarButtons.Slot() }
    DisposableEffect(buttons, slot) {
        buttons.add(slot)
        onDispose { buttons.remove(slot) }
    }
    SideEffect { buttons.update(slot, NativeBarButton(label, symbol, enabled, on, { click() }, menu)) }
}

/** The buttons of one native bar, in the order they first appeared. */
private class BarButtons(private val bar: NativeBar) {
    class Slot {
        var button: NativeBarButton? = null
    }

    private val slots = mutableListOf<Slot>()
    private var left = false

    fun add(slot: Slot) {
        slots += slot
    }

    fun remove(slot: Slot) {
        slots -= slot
        publish()
    }

    fun update(slot: Slot, button: NativeBarButton) {
        slot.button = button
        publish()
    }

    /** The bar is another's now, and may already have its buttons. */
    fun leave() {
        left = true
        bar.buttons(emptyList())
    }

    fun stay() {
        if (!left) return
        left = false
        publish()
    }

    private fun publish() {
        if (!left) bar.buttons(slots.mapNotNull { it.button })
    }
}

private val LocalBarButtons = staticCompositionLocalOf<BarButtons?> { null }

/**
 * Puts a search field in the platform's bar where there is one ([LocalNativeBar]) and returns true;
 * returns false where there is none, and the screen draws its own field.
 */
@Composable
fun SearchInBar(query: String, prompt: String, onQuery: (String) -> Unit): Boolean {
    val native = LocalNativeBar.current ?: return false
    val latest by rememberUpdatedState(onQuery)
    SideEffect { native.search(BarSearch(query, prompt) { latest(it) }) }
    DisposableEffect(native) { onDispose { native.search(null) } }
    return true
}
