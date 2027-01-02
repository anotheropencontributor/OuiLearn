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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch

/** A sheet the platform shows, until [dismiss] or until the learner swipes it away. */
interface NativeSheet {
    fun dismiss()
}

/**
 * Shows sheets the platform's own way, with its grabber, heights and dismissal; the iOS app sets one
 * for each page. [fullHeight] sheets open at full height only; the rest also stop halfway.
 */
interface NativeSheets {
    fun present(fullHeight: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit): NativeSheet
}

val LocalNativeSheets = staticCompositionLocalOf<NativeSheets?> { null }

/** Whether this stands in a window over the page. */
internal val LocalInWindow = staticCompositionLocalOf { false }

/** The room under what an [AppSheet] shows: as much as at the sides of a window, and more in a sheet, which ends where the screen does. */
@Composable
internal fun sheetEnd(margin: Dp = SHEET_MARGIN): Dp = if (LocalInWindow.current) margin else Spacing.xxl

/** For a dialog with fields: once something is [typed], a click beside it no longer closes it. Cancel and Esc still do. */
internal fun keepsTyped(typed: Boolean) = DialogProperties(dismissOnClickOutside = !typed)

/** What a sheet is headed by, for [SheetTitle]; null in a window, which has it in its own bar. */
internal val LocalSheetHeading = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** For a choice that closes the [AppSheet] it is made in: makes the change, once, and then closes as the sheet's own ways out do. */
internal val LocalCloseSheet = staticCompositionLocalOf<(change: () -> Unit) -> Unit> { { it() } }

/**
 * The heading of an [AppSheet], where its content starts. In a window it draws nothing: the heading
 * stays in place there, beside the button that closes the window, while the rest scrolls.
 */
@Composable
fun SheetTitle(modifier: Modifier = Modifier) {
    val heading = LocalSheetHeading.current ?: return
    Box(modifier) { heading() }
}

/**
 * Something to read or to choose over the page: a bottom sheet on a phone, a window in the middle of
 * the page on a computer and on a tablet ([opensInWindow]), and the platform's own sheet where it has
 * one ([LocalNativeSheets]). All three have the same content, which starts with a [SheetTitle].
 *
 * [title] names it for a screen reader, and [heading] draws it. [fullHeight] opens a sheet at full
 * height only, for one that reads from the top. A window is as high as its content and as wide as its
 * [size]. It stands [beside] a word that was clicked, if there is one. The text of a [selectable]
 * window can be copied with a mouse. A click outside closes it, unless something is [typed] in it or
 * [onOutside] has a use for the click. [margin] is what the content leaves free at its sides, for the
 * heading of a window to line up with.
 *
 * A sheet stands elsewhere than the page under it, so it has no [LocalFold]. Text that belongs to the
 * selection of a page crashes on a press when it stands in another window than that page, so a sheet
 * takes no part in that either.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismissRequest: () -> Unit,
    title: String,
    heading: @Composable () -> Unit = { HeadingText(title) },
    fullHeight: Boolean = false,
    size: WindowSize = WindowSize.Regular,
    beside: PressedPlace? = null,
    onOutside: (Offset) -> Boolean = { false },
    selectable: Boolean = false,
    typed: Boolean = false,
    margin: Dp = SHEET_MARGIN,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    content: @Composable ColumnScope.() -> Unit,
) {
    val native = LocalNativeSheets.current
    if (native == null) {
        // Settled as it opens. Changed later, by a phone that is folded, it would lose its place and what was typed.
        val inWindow = opensInWindow().let { now -> remember { now } }
        if (inWindow) {
            AppWindow(onDismissRequest, title, heading, size, beside, onOutside, selectable, typed, margin, containerColor, content)
            return
        }
        val state = if (fullHeight) {
            rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
        } else {
            rememberBottomSheetState(initialValue = SheetValue.Hidden)
        }
        val scope = rememberCoroutineScope()
        val away by rememberUpdatedState(onDismissRequest)
        val choose = remember(state, scope) {
            var closing = false
            val close = { change: () -> Unit ->
                if (!closing) {
                    closing = true
                    change()
                    scope.launch { state.hide() }.invokeOnCompletion {
                        closing = false
                        // A finger can catch it on its way down and keep it open.
                        if (!state.isVisible) away()
                    }
                }
            }
            close
        }
        ModalBottomSheet(onDismissRequest = onDismissRequest, modifier = Modifier.arrowsMove(), sheetState = state, containerColor = containerColor) {
            CompositionLocalProvider(LocalFold provides null, LocalSheetHeading provides heading, LocalCloseSheet provides choose) { DisableSelection { content() } }
        }
        return
    }
    val dismiss by rememberUpdatedState(onDismissRequest)
    val body = rememberUpdatedState(content)
    val top = rememberUpdatedState(heading)
    val color by rememberUpdatedState(containerColor)
    // The sheet is drawn in a composition of its own, with this one's theme, language and view models.
    val locals by rememberUpdatedState(currentCompositionLocalContext)
    DisposableEffect(native, fullHeight) {
        val sheet = native.present(fullHeight, { dismiss() }) {
            CompositionLocalProvider(locals) {
                CompositionLocalProvider(LocalFold provides null, LocalSheetHeading provides top.value, LocalCloseSheet provides { change -> change(); dismiss() }) {
                    Surface(color = color, modifier = Modifier.fillMaxSize()) {
                        // Room at the top for the platform's grabber and close button.
                        Column(Modifier.arrowsMove().padding(top = 48.dp)) { DisableSelection { body.value(this) } }
                    }
                }
            }
        }
        onDispose { sheet.dismiss() }
    }
}

@Composable
private fun HeadingText(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
