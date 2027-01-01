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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.LocalSidebarPadding
import app.ouilearn.ui.Navigator
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * The window a page stands in over the one it was opened from, on a computer. Its [PageScaffold] and its
 * top bar read this: the bar has the ✕ of a window, and the page is as high as what is on it.
 */
internal class PageWindow(private val fade: WindowFade, val size: WindowSize, val onClose: () -> Unit) {
    /** What the page says about itself, while it does. */
    var step by mutableStateOf<WindowStep?>(null)

    /** What the bar of the page says, for a screen reader to name the window by. */
    var title by mutableStateOf<String?>(null)

    /** Fades out, and then leaves by [then]. */
    fun close(then: () -> Unit = step?.leave ?: onClose) = fade.close(then)

    /** Whether the page that opens next stands in this one's place. */
    internal var replaced = false

    internal companion object {
        /** The windows that are open. One that takes the place of another finds it still here. */
        val open = mutableListOf<PageWindow>()
    }
}

/** What the page in [window] asks of the navigation: it leaves as the window does, also by a button of its own. */
internal class WindowNavigator(private val page: Navigator, private val window: PageWindow) : Navigator by page {
    override fun close(): Boolean {
        window.close { page.close() }
        return true
    }

    override fun replace(route: Any) {
        window.replaced = true
        page.replace(route)
    }
}

/** One step of a page in a window: [typed] keeps it open when the click lands outside, [inner] has a step before it to go back to, and [leave] closes the page from there. */
internal data class WindowStep(val typed: Boolean, val inner: Boolean, val size: WindowSize?, val leave: (() -> Unit)?)

internal val LocalPageWindow = staticCompositionLocalOf<PageWindow?> { null }

/** Tells the window around this page, if there is one, what to do while this is shown. */
@Composable
internal fun InWindow(typed: Boolean = false, inner: Boolean = false, size: WindowSize? = null, leave: (() -> Unit)? = null) {
    val window = LocalPageWindow.current ?: return
    val out by rememberUpdatedState(leave)
    val step = remember(typed, inner, size, leave == null) { WindowStep(typed, inner, size, if (leave == null) null else ({ out?.invoke() })) }
    if (LocalStepLeaves.current) return
    SideEffect { window.step = step }
    DisposableEffect(step) { onDispose { if (window.step === step) window.step = null } }
}

/** Draws [page] in a window. It stands in a dialog that takes the whole app window. [onClose] leaves the page. */
@Composable
internal fun PageInWindow(size: WindowSize, onClose: () -> Unit, page: @Composable (PageWindow) -> Unit) {
    val leave by rememberUpdatedState(onClose)
    val fade = rememberWindowFade(waits = true, dimmed = remember { PageWindow.open.any { it.replaced } })
    val window = remember(fade) { PageWindow(fade, size) { leave() } }
    DisposableEffect(window) {
        PageWindow.open += window
        onDispose { PageWindow.open -= window }
    }
    val keys = LocalKeyHandlers.current
    val pageKeys = LocalPageKeys.current
    // Esc. A page that has a step to go back from hears it first.
    BackHandler { window.close() }
    WindowFrame(
        fade,
        title = window.title,
        window.step?.size ?: size,
        MaterialTheme.colorScheme.background,
        onClose = { window.close() },
        held = window.step?.typed == true,
        // The app's root passes keys on to the page in front, but hears none while a dialog is open. An Enter
        // that is still held down from the page before is no answer here either.
        keys = Modifier
            .onPreviewKeyEvent { event -> pageKeys?.noteHeld(event); false }
            .onKeyEvent { pageKeys?.repeats == true || keys?.handle(it) == true },
    ) {
        CompositionLocalProvider(
            LocalPageWindow provides window,
            LocalWideLayout provides false,
            LocalSidebar provides false,
            LocalSidebarPadding provides PaddingValues(),
            LocalPagePlace provides null,
        ) { page(window) }
    }
}

/** All the room a page has, and in a window no more than its content needs. */
@Composable
internal fun Modifier.fillPage(): Modifier = if (LocalPageWindow.current == null) fillMaxSize() else fillMaxWidth()

/** For a part of a page over its buttons, whether it takes all the height that is left. */
internal val fillsPage: Boolean @Composable get() = LocalPageWindow.current == null

/** The room under a page's buttons: as much as at the sides of a window. */
internal val pageFootRoom: Dp @Composable get() = if (LocalPageWindow.current == null) Spacing.m else SHEET_MARGIN

/** What a page leaves free at its sides, short of a window's margin. */
private val PAGE_MARGIN = Spacing.l

/** The top bar of a page in [window]. [onBack] is what the page's own bar would do: go a step back, or leave. */
@Composable
internal fun PageWindowBar(window: PageWindow, title: String, onBack: () -> Unit) {
    val leaves = LocalStepLeaves.current
    val inner = heldWhile(leaves, window.step?.inner == true)
    val named = title.isNotEmpty()
    SideEffect { if (!leaves) window.title = title.takeIf { named } }
    WindowBar(
        heading = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (inner) {
                    val back = stringResource(Res.string.action_back)
                    // The arrow, and not its button's edge, stands in line with the page.
                    Tip(back) { IconButton(onClick = onBack, Modifier.offset(x = -Spacing.m)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = back) } }
                }
                if (named) Text(title, if (inner) Modifier.offset(x = -Spacing.m).semantics { heading() } else Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
        },
        margin = SHEET_MARGIN,
        onClose = { if (inner) window.close() else window.close(onBack) },
    )
}

/** A [PageScaffold] in a window, as high as what is on it. */
@Composable
internal fun WindowScaffold(topBar: @Composable () -> Unit, bottomBar: (@Composable () -> Unit)?, snackbarHost: @Composable () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    val side = Modifier.padding(horizontal = SHEET_MARGIN - PAGE_MARGIN)
    Column(Modifier.fillMaxWidth()) {
        topBar()
        Box(Modifier.weight(1f, fill = false).then(side)) {
            content(PaddingValues(0.dp))
            Box(Modifier.align(Alignment.BottomCenter)) { snackbarHost() }
        }
        if (bottomBar != null) Box(side) { bottomBar() }
    }
}
