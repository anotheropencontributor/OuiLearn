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

package app.ouilearn.ui.platform

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

// Files are named by their content URI, as text.

private fun <I> ActivityResultLauncher<I>.launcher(): Launcher<I> = Launcher { input ->
    try {
        launch(input)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

@Composable
actual fun rememberCreateDocument(mimeType: String, onResult: (file: String?) -> Unit): Launcher<String> {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { onResult(it?.toString()) }
    return remember(launcher) { launcher.launcher() }
}

@Composable
actual fun rememberOpenDocument(onResult: (file: String?) -> Unit): Launcher<List<String>> {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { onResult(it?.toString()) }
    return remember(launcher) {
        val open = launcher.launcher()
        Launcher { types -> open.launch(types.toTypedArray()) }
    }
}

@Composable
actual fun rememberBackupFolderPicker(previous: () -> String, onPicked: (folder: String, lost: Boolean) -> Unit, onFailed: () -> Unit): Launcher<Unit> {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val held = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
                // Android keeps a limited number of these grants per app: give back the old folder's.
                val before = previous()
                if (before.isNotEmpty() && before != uri.toString()) {
                    val _ = runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(before), flags) }
                }
                onPicked(uri.toString(), !held)
            } catch (_: SecurityException) {
                onFailed()
            }
        }
    }
    return remember(launcher) {
        val open = launcher.launcher()
        Launcher { open.launch(null) }
    }
}

@Composable
actual fun folderLabel(folder: String): String {
    if (folder.isEmpty()) return ""
    return try {
        DocumentsContract.getTreeDocumentId(Uri.parse(folder)).substringAfter(':').ifEmpty { folder }
    } catch (e: Exception) {
        folder
    }
}
