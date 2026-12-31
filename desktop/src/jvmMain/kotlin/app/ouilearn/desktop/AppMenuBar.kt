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

package app.ouilearn.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.awtRole
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.KeyCombo
import app.ouilearn.ui.components.keyLabel
import app.ouilearn.ui.theme.TabsTextSize
import java.awt.Toolkit
import javax.accessibility.AccessibleRole
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** One menu of the bar. Alt and [letter] open it. The entries that are null are lines between the others. */
class BarMenu(val name: String, val letter: Char?, val entries: List<MenuEntry?>)

/**
 * What a menu offers. [keys] do the same from anywhere, and so do the [otherKeys], which the menu doesn't show.
 * [checked] is null for what can't be on or off.
 */
class MenuEntry(
    val name: String,
    val keys: KeyCombo? = null,
    val enabled: Boolean = true,
    val checked: Boolean? = null,
    val otherKeys: List<KeyCombo> = emptyList(),
    val onClick: () -> Unit,
)

/** The height of the bar at the pages' own size. */
internal val MENU_BAR_HEIGHT = 30.dp

/** The longest press of Alt alone that marks the bar. The system can keep the other key to itself, as with Alt F4, and that takes longer. */
private val ALT_ALONE = 700.milliseconds

/** The longest a system waits before a held key repeats, and a little more. */
private val LONGEST_REPEAT = 1200.milliseconds

/**
 * The menu bar on Linux and Windows, drawn by the app above its pages ([UnderMenuBar]). Java's own opens each
 * menu as a window of its own, which shows white before it is drawn.
 *
 * The bar never has the keyboard focus. It sees the keys before the page does, and takes them while a menu is
 * open, so the page has the same place or the same field when the menu is gone.
 */
@Stable
class MenuBarState {
    var menus by mutableStateOf<List<BarMenu>>(emptyList())

    /** The marked menu, or -1. It is [open] too unless Alt alone has just marked it. */
    var menu by mutableIntStateOf(-1)
        private set
    var open by mutableStateOf(false)
        private set

    /** The marked entry of the open menu, or -1. */
    var entry by mutableIntStateOf(-1)
        private set

    /** The menu under the pointer while none is open, or -1. */
    var under by mutableIntStateOf(-1)
        private set

    /** Whether Alt is down, and the letters are underlined. */
    var alt by mutableStateOf(false)
        private set
    private var altAlone: TimeSource.Monotonic.ValueTimeMark? = null

    /** The key that was used here last, until it is released. What it writes, and its repeats, aren't for the page either. */
    private var used: Key? = null
    private var usedAt = TimeSource.Monotonic.markNow()

    private var root: LayoutCoordinates? = null
    private val names = mutableMapOf<Int, Rect>()
    private val rows = mutableMapOf<Int, Rect>()
    private var panel: Rect? = null

    /** Whether the button of the mouse went down on the bar or in the menu, so that letting go of it over an entry picks it. */
    private var pressed = false
    private var at = Offset.Unspecified

    private val entries get() = menus.getOrNull(menu)?.entries.orEmpty()

    fun close() {
        menu = -1
        open = false
        entry = -1
    }

    /** Opens the menu at [index], with its first entry marked [byKeys]. */
    fun show(index: Int, byKeys: Boolean = false) {
        if (index !in menus.indices) return
        if (index != menu || !open) {
            rows.clear()
            panel = null
        }
        menu = index
        open = true
        entry = -1
        if (byKeys) step(1)
    }

    fun pick(index: Int) {
        val picked = entries.getOrNull(index)?.takeIf { it.enabled } ?: return
        close()
        picked.onClick()
    }

    /** The window is no longer in front. Alt may be let go elsewhere. */
    fun leave() {
        alt = false
        altAlone = null
        under = -1
        used = null
        close()
    }

    private fun step(by: Int) {
        val all = entries
        if (all.none { it?.enabled == true }) return
        var next = if (entry < 0 && by < 0) 0 else entry
        do next = (next + by + all.size) % all.size while (all[next]?.enabled != true)
        entry = next
    }

    private fun stepMenu(by: Int) {
        val next = (menu + by + menus.size) % menus.size
        if (open) show(next, byKeys = true) else menu = next
    }

    /** Whether the bar takes [event], which then isn't for the page. */
    fun onKey(event: KeyEvent): Boolean {
        val down = event.type == KeyEventType.KeyDown
        if (event.key == Key.AltLeft || event.key == Key.AltRight) return onAlt(event, down)
        if (alt && !event.isAltPressed) alt = false
        if (down) altAlone = null
        val before = used
        if (before != null) {
            val held = event.key == before && usedAt.elapsedNow() < LONGEST_REPEAT
            when {
                event.type == KeyEventType.KeyUp && event.key == before -> {
                    used = null
                    return true
                }
                // What the key writes comes between its press and its release.
                event.type == KeyEventType.Unknown -> return true
                // Held on, Enter that opened a menu doesn't pick from it too.
                down && held && (menu < 0 || event.key in PICKS) -> {
                    usedAt = TimeSource.Monotonic.markNow()
                    return true
                }
                down -> used = null
            }
        }
        if (!down) return open
        if (!onPress(event)) return false
        used = event.key
        usedAt = TimeSource.Monotonic.markNow()
        return true
    }

    private fun onAlt(event: KeyEvent, down: Boolean): Boolean {
        // AltGr is Ctrl and Alt on Windows.
        if (down) {
            if (!alt) altAlone = TimeSource.Monotonic.markNow().takeIf { !event.isCtrlPressed && !event.isShiftPressed && !event.isMetaPressed }
            alt = !event.isCtrlPressed
            return menu >= 0
        }
        val alone = altAlone?.let { it.elapsedNow() < ALT_ALONE } == true
        alt = false
        altAlone = null
        if (!alone) return menu >= 0
        if (menu >= 0) close() else if (menus.isNotEmpty()) menu = 0
        return true
    }

    private fun onPress(event: KeyEvent): Boolean {
        val command = event.isCtrlPressed || event.isMetaPressed
        // Before the page, where a button with the focus takes any Enter for a press.
        if (command && (event.key == Key.Enter || event.key == Key.NumPadEnter)) menus.entryFor(event)?.let {
            close()
            it.onClick()
            return true
        }
        if (!command && (event.isAltPressed || (menu >= 0 && !open))) {
            val asked = menus.indexOfFirst { it.letter != null && event.isLetter(it.letter) }
            if (asked >= 0) {
                show(asked, byKeys = true)
                return true
            }
        }
        if (event.key == Key.F10 && !command && !event.isAltPressed && !event.isShiftPressed) {
            if (open) close() else show(menu.coerceAtLeast(0), byKeys = true)
            return true
        }
        if (menu < 0) return false
        if (event.key in MODIFIERS) return open
        // The app's own shortcuts work as ever, and the menu makes way for them.
        if (command || event.isAltPressed) {
            close()
            return false
        }
        when (event.key) {
            Key.DirectionLeft -> stepMenu(-1)
            Key.DirectionRight -> stepMenu(1)
            Key.DirectionDown -> if (open) step(1) else show(menu, byKeys = true)
            Key.DirectionUp -> if (open) step(-1) else show(menu, byKeys = true)
            Key.MoveHome -> if (open) {
                entry = -1
                step(1)
            }
            Key.MoveEnd -> if (open) {
                entry = 0
                step(-1)
            }
            in PICKS -> if (open) pick(entry) else show(menu, byKeys = true)
            Key.Escape, Key.Tab -> close()
            else -> {
                // Only marked, perhaps by chance, the bar doesn't keep what is typed from the page.
                if (open) return true
                close()
                return false
            }
        }
        return true
    }

    /** Whether the bar takes [event], which happens at [position] in the window. */
    fun onPointer(event: PointerEvent, position: Offset): Boolean {
        val moved = position != at
        // At rest, the pointer is told of a new layout too, with the keys that were down when it last moved.
        if (alt && moved && !event.keyboardModifiers.isAltPressed) alt = false
        at = position
        val name = names.entries.firstOrNull { it.value.contains(position) }?.key ?: -1
        val inPanel = open && panel?.contains(position) == true
        val row = if (inPanel) rows.entries.firstOrNull { it.value.contains(position) }?.key ?: -1 else -1
        when (event.type) {
            PointerEventType.Press -> {
                altAlone = null
                pressed = event.buttons.isPrimaryPressed || event.changes.firstOrNull()?.type == PointerType.Touch
                if (menu >= 0) {
                    // Only marked, perhaps by chance, the bar doesn't keep a click from the page either.
                    if (!open && name < 0) {
                        close()
                        return false
                    }
                    if (!inPanel && (name < 0 || !pressed || (open && name == menu))) close() else if (name >= 0) show(name)
                    return true
                }
                if (name < 0 || !pressed) return false
                show(name)
                return true
            }
            PointerEventType.Release -> {
                val picks = pressed && row >= 0
                pressed = false
                if (menu < 0) return false
                if (picks) pick(row)
                return true
            }
            PointerEventType.Exit -> {
                under = -1
                return open
            }
            PointerEventType.Scroll -> {
                altAlone = null
                return open && !inPanel
            }
            else -> {
                under = if (event.changes.any { it.type == PointerType.Touch }) -1 else name
                // The menu that has just opened under a pointer at rest leaves the entry to the keys.
                if (open && moved) {
                    if (name >= 0 && name != menu) show(name) else if (name < 0) entry = if (entries.getOrNull(row)?.enabled == true) row else -1
                }
                return open
            }
        }
    }

    internal fun placed(root: LayoutCoordinates) {
        this.root = root
    }

    internal fun namePlaced(index: Int, place: LayoutCoordinates) = bounds(place)?.let { names[index] = it }

    internal fun rowPlaced(menu: Int, index: Int, place: LayoutCoordinates) {
        if (menu == this.menu) bounds(place)?.let { rows[index] = it }
    }

    internal fun panelPlaced(menu: Int, place: LayoutCoordinates) {
        if (menu == this.menu) panel = bounds(place)
    }

    internal fun left(index: Int): Float = names[index]?.left ?: 0f

    private fun bounds(place: LayoutCoordinates): Rect? = root?.takeIf { it.isAttached && place.isAttached }?.localBoundingBoxOf(place)

    private companion object {
        val PICKS = setOf(Key.Enter, Key.NumPadEnter, Key.Spacebar)
        val MODIFIERS = setOf(Key.ShiftLeft, Key.ShiftRight, Key.CtrlLeft, Key.CtrlRight, Key.MetaLeft, Key.MetaRight, Key.CapsLock, Key.NumLock)
    }
}

/** Whether the key writes [letter], or is where a keyboard for another alphabet has it. */
private fun KeyEvent.isLetter(letter: Char): Boolean =
    utf16CodePoint.toChar().equals(letter, ignoreCase = true) || key == Key(java.awt.event.KeyEvent.getExtendedKeyCodeForChar(letter.uppercaseChar().code))

/**
 * Whether the window takes [event], which nothing on the pages or in a dialog over them has used. Alt and F10
 * alone go no further even then: Windows would open the menu of the window's icon, unseen, and keep the next
 * keys for it. Java's own menu bar took them too.
 */
internal fun MenuBarState.onUnusedKey(event: KeyEvent): Boolean {
    if (event.key == Key.AltLeft || event.key == Key.AltRight) return true
    if (event.key == Key.F10 && !event.isShiftPressed && !event.isCtrlPressed) return true
    val entry = menus.entryFor(event) ?: return false
    entry.onClick()
    return true
}

/** The entry whose keys [event] presses. The window asks once no page has used them, as Java's menus did. */
internal fun List<BarMenu>.entryFor(event: KeyEvent): MenuEntry? {
    if (event.type != KeyEventType.KeyDown || event.isMetaPressed) return null
    // Many keyboards write / with Shift.
    if (event.isShiftPressed && event.utf16CodePoint != '/'.code) return null
    return firstNotNullOfOrNull { menu ->
        menu.entries.firstOrNull { entry ->
            val keys = entry?.keys ?: return@firstOrNull false
            keys.matches(event) || entry.otherKeys.any { it.matches(event) } || (keys.key == Key.Enter && event.key == Key.NumPadEnter && event.isCtrlPressed == keys.command && event.isAltPressed == keys.alt)
        }
    }?.takeIf { it.enabled }
}

/**
 * The app's [pages] with the menu [bar] above them, or alone where there is none. The pages are told of the
 * window without the bar. [besideTabs] says that the tabs stand at the window's side, whose colour the bar then has.
 */
@Composable
internal fun UnderMenuBar(bar: MenuBarState?, besideTabs: Boolean, tabsFollow: Boolean, pages: @Composable () -> Unit) {
    if (bar == null) {
        pages()
        return
    }
    val window = LocalWindowInfo.current
    LaunchedEffect(window.isWindowFocused) { if (!window.isWindowFocused) bar.leave() }
    val background = MaterialTheme.colorScheme.run { if (besideTabs) surfaceContainerLow else background }
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned(bar::placed)
            .onPreviewKeyEvent(bar::onKey)
            .pointerInput(bar) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (bar.onPointer(event, change.position)) event.changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            var height by remember { mutableIntStateOf(0) }
            TabsTextSize(tabsFollow) {
                height = with(LocalDensity.current) { MENU_BAR_HEIGHT.roundToPx() }
                Bar(bar, Modifier.fillMaxWidth().height(MENU_BAR_HEIGHT).background(background))
            }
            val below = remember(window, height) { WindowWithout(window, height) }
            CompositionLocalProvider(LocalWindowInfo provides below) {
                // A screen reader hears the menu alone while it is open, and the page's place again after it.
                Box(Modifier.weight(1f).fillMaxWidth().then(if (bar.menu >= 0) Modifier.clearAndSetSemantics {} else Modifier)) { pages() }
            }
        }
        if (bar.open) {
            // Over the pages, so that nothing there answers to the pointer.
            Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
                // Each menu starts at its top, wherever the one before was scrolled to.
                TabsTextSize(tabsFollow) { key(bar.menu) { bar.menus.getOrNull(bar.menu)?.let { OpenMenu(bar, bar.menu, it) } } }
            }
        }
    }
}

/** The window's size without the top [height] pixels of it. */
private class WindowWithout(private val window: WindowInfo, private val height: Int) : WindowInfo by window {
    override val containerSize get() = window.containerSize.let { IntSize(it.width, (it.height - height).coerceAtLeast(0)) }
    override val containerDpSize get() = window.containerDpSize.let { if (window.containerSize.height == 0) it else it.copy(height = it.height * (containerSize.height / window.containerSize.height.toFloat())) }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Bar(bar: MenuBarState, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val letters = bar.alt || (bar.menu >= 0 && !bar.open) || lettersAlwaysShown
    Row(
        modifier.padding(horizontal = 4.dp).semantics {
            awtRole = AccessibleRole.MENU_BAR
            isTraversalGroup = true
        },
    ) {
        bar.menus.forEachIndexed { i, menu ->
            val marked = i == bar.menu
            Box(
                Modifier
                    .fillMaxHeight()
                    .onGloballyPositioned { bar.namePlaced(i, it) }
                    .semantics(mergeDescendants = true) {
                        awtRole = AccessibleRole.MENU
                        focused = marked && bar.entry < 0
                        onClick { bar.show(i, byKeys = true); true }
                        if (marked && bar.open) collapse { bar.close(); true } else expand { bar.show(i, byKeys = true); true }
                    }
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            marked -> colors.secondaryContainer
                            i == bar.under -> colors.onSurface.copy(alpha = 0.08f)
                            else -> Color.Transparent
                        },
                    )
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    withLetter(menu.name, menu.letter.takeIf { letters }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (marked) colors.onSecondaryContainer else colors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Windows' own setting for the letters of all menus, which are underlined only while Alt is down unless it is on. */
private val lettersAlwaysShown: Boolean by lazy {
    runCatching { Toolkit.getDefaultToolkit().getDesktopProperty("win.menu.keyboardCuesOn") == true }.getOrDefault(false)
}

private fun withLetter(name: String, letter: Char?) = buildAnnotatedString {
    append(name)
    val at = if (letter == null) -1 else name.indexOf(letter)
    if (at >= 0) addStyle(SpanStyle(textDecoration = TextDecoration.Underline), at, at + 1)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun OpenMenu(bar: MenuBarState, index: Int, menu: BarMenu) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .layout { measurable, constraints ->
                val margin = 8.dp.roundToPx()
                val top = MENU_BAR_HEIGHT.roundToPx()
                val placed = measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        minHeight = 0,
                        maxWidth = (constraints.maxWidth - 2 * margin).coerceAtLeast(0),
                        maxHeight = (constraints.maxHeight - top - margin).coerceAtLeast(0),
                    ),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val left = bar.left(index).roundToInt().coerceAtMost(constraints.maxWidth - margin - placed.width).coerceAtLeast(margin)
                    placed.place(left, top)
                }
            }
            .onGloballyPositioned { bar.panelPlaced(index, it) }
            .shadow(6.dp, shape)
            .background(colors.surfaceContainer, shape)
            .border(1.dp, colors.outlineVariant, shape)
            .clip(shape)
            .semantics {
                awtRole = AccessibleRole.POPUP_MENU
                isTraversalGroup = true
                traversalIndex = -1f
            }
            // scroll-cue: only in a window lower than the smallest does a menu scroll, and the row cut at its edge shows there is more.
            .verticalScroll(rememberScrollState())
            .padding(6.dp)
            .width(IntrinsicSize.Max),
    ) {
        menu.entries.forEachIndexed { i, entry ->
            if (entry == null) {
                HorizontalDivider(Modifier.padding(vertical = 6.dp, horizontal = 10.dp), color = colors.outlineVariant)
            } else {
                Entry(bar, index, i, entry)
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Entry(bar: MenuBarState, menu: Int, index: Int, entry: MenuEntry) {
    val colors = MaterialTheme.colorScheme
    val marked = index == bar.entry
    val inView = remember { BringIntoViewRequester() }
    LaunchedEffect(marked) { if (marked) inView.bringIntoView() }
    val text = when {
        !entry.enabled -> colors.onSurface.copy(alpha = 0.5f)
        marked -> colors.onSecondaryContainer
        else -> colors.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(inView)
            .onGloballyPositioned { bar.rowPlaced(menu, index, it) }
            .semantics(mergeDescendants = true) {
                awtRole = if (entry.checked == null) AccessibleRole.MENU_ITEM else AccessibleRole.CHECK_BOX
                entry.checked?.let { toggleableState = ToggleableState(it) }
                focused = marked
                if (!entry.enabled) disabled()
                onClick { bar.pick(index); true }
            }
            .clip(RoundedCornerShape(8.dp))
            .background(if (marked) colors.secondaryContainer else Color.Transparent)
            .heightIn(min = 32.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(entry.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = text)
        // The tick stands on the right, so that the names of every menu begin at the same distance from its edge.
        if (entry.checked != null || entry.keys != null) Spacer(Modifier.width(32.dp))
        if (entry.checked != null) {
            Box(Modifier.size(18.dp)) { if (entry.checked) Icon(Icons.Outlined.Check, contentDescription = null, tint = text) }
            if (entry.keys != null) Spacer(Modifier.width(8.dp))
        }
        entry.keys?.let {
            Text(
                keyLabel(it),
                style = MaterialTheme.typography.labelMedium,
                color = if (marked) colors.onSecondaryContainer else colors.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
