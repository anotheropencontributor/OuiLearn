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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JFileChooser

// Files and folders are plain paths on the desktop. Files are picked in the system's own dialog
// (GTK on Linux, the native one on Windows and macOS); folders too on macOS, and elsewhere in Java's
// folder chooser, since the system dialog behind AWT can't pick a folder there.

@Composable
actual fun rememberCreateDocument(mimeType: String, onResult: (file: String?) -> Unit): Launcher<String> {
    val result by rememberUpdatedState(onResult)
    return remember { Launcher { name -> result(pickFile(FileDialog.SAVE, name)); true } }
}

@Composable
actual fun rememberOpenDocument(onResult: (file: String?) -> Unit): Launcher<List<String>> {
    val result by rememberUpdatedState(onResult)
    val ask = LocalOpenDialog.current
    return remember(ask) { Launcher { _ -> result(ask()); true } }
}

@Composable
actual fun rememberBackupFolderPicker(previous: () -> String, onPicked: (folder: String) -> Unit, onFailed: () -> Unit): Launcher<Unit> {
    val start by rememberUpdatedState(previous)
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onFailed)
    return remember {
        Launcher { _ ->
            val folder = pickFolder(start().takeIf { it.isNotEmpty() }?.let(::File))
            when {
                folder == null -> Unit
                folder.isDirectory && folder.canWrite() -> picked(folder.absolutePath)
                else -> failed()
            }
            true
        }
    }
}

actual fun folderLabel(folder: String): String {
    val home = System.getProperty("user.home").orEmpty()
    val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")
    return if (!windows && home.isNotEmpty() && (folder == home || folder.startsWith("$home/"))) "~" + folder.removePrefix(home) else folder
}

private val mac = System.getProperty("os.name").orEmpty().startsWith("Mac")

/** Asks for a file to open, in the system's dialog. A test answers for it. */
val LocalOpenDialog = staticCompositionLocalOf<() -> String?> { { pickFile(FileDialog.LOAD, null) } }

/** The path picked in the system's file dialog, or null when it was closed without one. */
private fun pickFile(mode: Int, suggested: String?): String? {
    val dialog = FileDialog(null as Frame?, "", mode)
    if (suggested != null) dialog.file = suggested
    dialog.isVisible = true
    val name = dialog.file ?: return null
    return File(dialog.directory.orEmpty(), name).absolutePath
}

private fun pickFolder(start: File?): File? {
    if (mac) {
        // Only on macOS does the AWT dialog pick folders, when asked through this property.
        System.setProperty("apple.awt.fileDialogForDirectories", "true")
        try {
            val dialog = FileDialog(null as Frame?, "", FileDialog.LOAD)
            if (start != null) dialog.directory = start.absolutePath
            dialog.isVisible = true
            val name = dialog.file ?: return null
            return File(dialog.directory.orEmpty(), name)
        } finally {
            System.setProperty("apple.awt.fileDialogForDirectories", "false")
        }
    }
    val chooser = JFileChooser(start?.takeIf { it.isDirectory })
    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    chooser.isAcceptAllFileFilterUsed = false
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}
