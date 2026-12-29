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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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

/**
 * A bottom sheet: Material's, or the platform's own where it has one ([LocalNativeSheets]), with the
 * same content. [fullHeight] opens it at full height only, for a sheet that reads from the top.
 * A sheet stands elsewhere than the page under it, so it has no [LocalFold]. Text that belongs to the
 * selection of a page crashes on a press when it stands in another window than that page, so a sheet
 * takes no part in that either.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismissRequest: () -> Unit,
    fullHeight: Boolean = false,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    content: @Composable ColumnScope.() -> Unit,
) {
    val native = LocalNativeSheets.current
    if (native == null) {
        val state = if (fullHeight) {
            rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
        } else {
            rememberBottomSheetState(initialValue = SheetValue.Hidden)
        }
        ModalBottomSheet(onDismissRequest = onDismissRequest, modifier = Modifier.arrowsMove(), sheetState = state, containerColor = containerColor) {
            CompositionLocalProvider(LocalFold provides null) { DisableSelection { content() } }
        }
        return
    }
    val dismiss by rememberUpdatedState(onDismissRequest)
    val body = rememberUpdatedState(content)
    val color by rememberUpdatedState(containerColor)
    // The sheet is drawn in a composition of its own, with this one's theme, language and view models.
    val locals by rememberUpdatedState(currentCompositionLocalContext)
    DisposableEffect(native, fullHeight) {
        val sheet = native.present(fullHeight, { dismiss() }) {
            CompositionLocalProvider(locals) {
                CompositionLocalProvider(LocalFold provides null) {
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
