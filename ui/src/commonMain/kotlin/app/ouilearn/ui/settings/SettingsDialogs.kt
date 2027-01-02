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

package app.ouilearn.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.data.BackupLook
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.LocalNativeAlerts
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.answerField
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keepsTyped
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.backup_choose_file
import app.ouilearn.ui.res.backup_confirm_body
import app.ouilearn.ui.res.backup_confirm_title
import app.ouilearn.ui.res.backup_encrypt
import app.ouilearn.ui.res.backup_encrypt_help
import app.ouilearn.ui.res.backup_export
import app.ouilearn.ui.res.backup_password
import app.ouilearn.ui.res.backup_password_mismatch
import app.ouilearn.ui.res.backup_password_repeat
import app.ouilearn.ui.res.backup_password_short
import app.ouilearn.ui.res.backup_password_title
import app.ouilearn.ui.res.backup_replace
import app.ouilearn.ui.res.backup_wrong_password
import app.ouilearn.ui.res.reset_backup_first
import app.ouilearn.ui.res.reset_confirm
import app.ouilearn.ui.res.reset_confirm_body
import app.ouilearn.ui.res.reset_confirm_title
import app.ouilearn.ui.res.reset_copies
import app.ouilearn.ui.res.reset_understand
import app.ouilearn.ui.res.restore_copy_words
import app.ouilearn.ui.res.restore_in_backup
import app.ouilearn.ui.res.restore_on_device
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ExportDialog(onDismiss: () -> Unit, onConfirm: (CharArray?) -> Unit) {
    // Kept when the device is turned, or the backup would be saved without a password after all.
    var encrypt by rememberSaveable { mutableStateOf(false) }
    // Plain remember, not rememberSaveable, so a password never goes into the saved state.
    val password = remember { TextFieldState() }
    val repeat = remember { TextFieldState() }
    val tooShort = encrypt && password.text.length < 8
    val mismatch = encrypt && !password.text.contentEquals(repeat.text)
    fun confirm() {
        if (!tooShort && !mismatch) onConfirm(if (encrypt) password.chars() else null)
    }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        properties = keepsTyped(password.text.isNotEmpty() || repeat.text.isNotEmpty()),
        title = { Text(stringResource(Res.string.backup_export)) },
        text = {
            val cueScroll = androidx.compose.foundation.rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(cueScroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwitchRow(stringResource(Res.string.backup_encrypt), encrypt, { encrypt = it }, stringResource(Res.string.backup_encrypt_help), padding = PaddingValues(vertical = Spacing.s))
                    if (encrypt) {
                        OutlinedSecureTextField(
                            password,
                            modifier = Modifier.fillMaxWidth().answerField(encrypt, open = true),
                            label = { Text(stringResource(Res.string.backup_password)) },
                            supportingText = { if (tooShort) Text(stringResource(Res.string.backup_password_short)) },
                        )
                        OutlinedSecureTextField(
                            repeat,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(Res.string.backup_password_repeat)) },
                            isError = mismatch && repeat.text.isNotEmpty(),
                            supportingText = {
                                if (mismatch && repeat.text.isNotEmpty()) Text(stringResource(Res.string.backup_password_mismatch))
                            },
                            keyboardOptions = PasswordKeys,
                            onKeyboardAction = { confirm() },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !tooShort && !mismatch, onClick = { confirm() }) {
                Text(stringResource(Res.string.backup_choose_file))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

/** Erasing everything needs a deliberate tick, and offers a backup first. With [copies], it says that those made before a restore go too. */
@Composable
internal fun ResetDialog(copies: Boolean, onDismiss: () -> Unit, onBackUpFirst: () -> Unit, onConfirm: () -> Unit) {
    var understood by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(Res.string.reset_confirm_title)) },
        text = {
            val cueScroll = androidx.compose.foundation.rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(cueScroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(Res.string.reset_confirm_body))
                    if (copies) Text(stringResource(Res.string.reset_copies))
                    OutlinedButton(onClick = onBackUpFirst, shapes = pressShapes(), modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.reset_backup_first), textAlign = TextAlign.Center)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .bleed(Spacing.s)
                            .heightIn(min = 48.dp)
                            .toggleable(understood, role = Role.Checkbox) { understood = it }
                            .padding(horizontal = Spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = understood, onCheckedChange = null)
                        Text(stringResource(Res.string.reset_understand), Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = understood,
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(Res.string.reset_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

@Composable
fun PasswordDialog(wrong: Boolean, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    val password = remember { TextFieldState() }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        properties = keepsTyped(password.text.isNotEmpty()),
        title = { Text(stringResource(Res.string.backup_password_title)) },
        text = {
            OutlinedSecureTextField(
                password,
                modifier = Modifier.fillMaxWidth().answerField(wrong, open = true),
                label = { Text(stringResource(Res.string.backup_password)) },
                isError = wrong,
                supportingText = { if (wrong) Text(stringResource(Res.string.backup_wrong_password)) },
                keyboardOptions = PasswordKeys,
                onKeyboardAction = { if (password.text.isNotEmpty()) onConfirm(password.chars()) },
            )
        },
        confirmButton = {
            TextButton(enabled = password.text.isNotEmpty(), onClick = { onConfirm(password.chars()) }) {
                Text(stringResource(Res.string.action_continue))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

/** Without an action of its own, Enter on a computer does nothing in a password field. */
private val PasswordKeys = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)

/** The typed password as characters, without making a String of it. */
private fun TextFieldState.chars(): CharArray = CharArray(text.length) { text[it] }

/**
 * Asks before a backup takes the place of the progress here, with what [look] found in both, and offers to
 * back that up first where [onBackUpFirst] can. The file to restore is then picked again.
 */
@Composable
internal fun ConfirmRestore(look: BackupLook, onConfirm: () -> Unit, onCancel: () -> Unit, onBackUpFirst: (() -> Unit)? = null) {
    val title = stringResource(Res.string.backup_confirm_title)
    val body = stringResource(Res.string.backup_confirm_body)
    val replace = stringResource(Res.string.backup_replace)
    val cancel = stringResource(Res.string.action_cancel)
    val both = listOf(
        stringResource(Res.string.restore_in_backup) to listOfNotNull(wordsStarted(look.words), look.madeAt?.let { dateTimeLabel(it) }).joinToString("\n"),
        stringResource(Res.string.restore_on_device) to wordsStarted(look.wordsHere),
    )
    if (onBackUpFirst == null && LocalNativeAlerts.current != null) {
        val text = both.joinToString("\n\n", postfix = "\n\n") { (where, what) -> "$where\n$what" } + body
        return ConfirmDialog(title, text, replace, cancel, onConfirm, onCancel, destructive = true)
    }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            val cueScroll = rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(cueScroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for ((where, what) in both) {
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(where, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(what)
                        }
                    }
                    Text(body)
                    if (onBackUpFirst != null) OutlinedButton(onClick = onBackUpFirst, shapes = pressShapes(), modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.reset_backup_first), textAlign = TextAlign.Center)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(replace) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(cancel) } },
    )
}

@Composable
private fun wordsStarted(words: Int) = pluralStringResource(Res.plurals.restore_copy_words, words, grouped(words))
