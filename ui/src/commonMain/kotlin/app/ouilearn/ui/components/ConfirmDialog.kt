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

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** An alert the platform shows, until [dismiss] or until one of its buttons is pressed. */
interface NativeAlert {
    fun dismiss()
}

/**
 * Shows confirmations the platform's own way; the iOS app sets one for each page. [onConfirm] and
 * [onCancel] are the two buttons; [destructive] marks the first as one that removes something.
 */
interface NativeAlerts {
    fun present(
        title: String,
        text: String,
        confirm: String,
        cancel: String,
        destructive: Boolean,
        onConfirm: () -> Unit,
        onCancel: () -> Unit,
    ): NativeAlert
}

val LocalNativeAlerts = staticCompositionLocalOf<NativeAlerts?> { null }

/**
 * A question with two answers, such as deleting a card or keeping it: Material's dialog, or the
 * platform's own alert where it has one ([LocalNativeAlerts]). [onCancel] also runs when the dialog
 * is dismissed without an answer.
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    cancel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    destructive: Boolean = false,
) {
    val native = LocalNativeAlerts.current
    if (native == null) {
        AlertDialog(
            modifier = Modifier.arrowsMove(),
            onDismissRequest = onCancel,
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
            dismissButton = { TextButton(onClick = onCancel) { Text(cancel) } },
        )
        return
    }
    val yes by rememberUpdatedState(onConfirm)
    val no by rememberUpdatedState(onCancel)
    DisposableEffect(native, title, text, confirm, cancel, destructive) {
        val alert = native.present(title, text, confirm, cancel, destructive, { yes() }, { no() })
        onDispose { alert.dismiss() }
    }
}
