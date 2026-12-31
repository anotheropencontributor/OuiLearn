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
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.auto_backup_folder
import app.ouilearn.ui.res.file_open_title
import java.awt.FileDialog
import java.awt.Frame
import java.awt.KeyboardFocusManager
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import org.jetbrains.compose.resources.stringResource

// Files and folders are plain paths on the desktop. Files are picked in the system's own dialog
// (GTK on Linux, the native one on Windows and macOS); folders too on macOS, and elsewhere in Java's
// folder chooser, since the system dialog behind AWT can't pick a folder there.

@Composable
actual fun rememberCreateDocument(mimeType: String, onResult: (file: String?) -> Unit): Launcher<String> {
    val result by rememberUpdatedState(onResult)
    val title by rememberUpdatedState(stringResource(Res.string.action_save))
    return remember { Launcher { name -> result(pickFile(FileDialog.SAVE, title, name)); true } }
}

@Composable
actual fun rememberOpenDocument(onResult: (file: String?) -> Unit): Launcher<List<String>> {
    val result by rememberUpdatedState(onResult)
    val ask = LocalOpenDialog.current
    val title by rememberUpdatedState(stringResource(Res.string.file_open_title))
    return remember(ask) { Launcher { _ -> result(ask(title)); true } }
}

@Composable
actual fun rememberBackupFolderPicker(previous: () -> String, onPicked: (folder: String, lost: Boolean) -> Unit, onFailed: () -> Unit): Launcher<Unit> {
    val start by rememberUpdatedState(previous)
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onFailed)
    val title by rememberUpdatedState(stringResource(Res.string.auto_backup_folder))
    return remember {
        Launcher { _ ->
            val folder = pickFolder(title, start().takeIf { it.isNotEmpty() }?.let(::File))
            when {
                folder == null -> Unit
                folder.isDirectory && folder.canWrite() -> picked(folder.absolutePath, false)
                else -> failed()
            }
            true
        }
    }
}

@Composable
actual fun folderLabel(folder: String): String {
    val home = System.getProperty("user.home").orEmpty()
    val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")
    return if (!windows && home.isNotEmpty() && (folder == home || folder.startsWith("$home/"))) "~" + folder.removePrefix(home) else folder
}

private val mac = System.getProperty("os.name").orEmpty().startsWith("Mac")
private val linux = System.getProperty("os.name").orEmpty().startsWith("Linux")

/** Asks for a file to open, in the system's dialog under the title it is given. A test answers for it. */
val LocalOpenDialog = staticCompositionLocalOf<(title: String) -> String?> { { pickFile(FileDialog.LOAD, it, null) } }

/** The app's window, which a dialog belongs to. On Linux, a dialog without one could end up behind the app. */
private fun window(): Frame? =
    KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow as? Frame ?: Frame.getFrames().firstOrNull { it.isShowing }

/** The path picked in the system's file dialog, or null when it was closed without one. */
private fun pickFile(mode: Int, title: String, suggested: String?): String? {
    val owner = window()
    val dialog = FileDialog(owner, title, mode)
    // Java moves the dialog to the corner of a Linux screen unless its place is below zero. Then it opens over the app.
    if (linux) dialog.setLocation(-1, -1)
    if (suggested != null) dialog.file = suggested
    dialog.isVisible = true
    // GTK's dialog is still closing when Linux offers the keyboard back, so Java turns it down, and what
    // is typed next, such as a backup's password, would go nowhere until a click.
    if (linux) SwingUtilities.invokeLater { owner?.requestFocus() }
    val name = dialog.file ?: return null
    val picked = File(dialog.directory.orEmpty(), name)
    return (if (!mac && suggested != null) withEnding(picked, suggested) else picked).absolutePath
}

/**
 * [picked] with the ending of the [suggested] name when it was typed without one, which GNOME's, KDE's, and
 * Windows' own apps add too. A file that has that name already keeps it: the dialog asked only about the name typed.
 */
internal fun withEnding(picked: File, suggested: String): File {
    val ending = suggested.substringAfterLast('.', "")
    if (ending.isEmpty() || '.' in picked.name) return picked
    return picked.resolveSibling("${picked.name}.$ending").takeIf { !it.exists() && !picked.exists() } ?: picked
}

private fun pickFolder(title: String, start: File?): File? {
    if (mac) {
        // Only on macOS does the AWT dialog pick folders, when asked through this property.
        System.setProperty("apple.awt.fileDialogForDirectories", "true")
        try {
            val dialog = FileDialog(window(), title, FileDialog.LOAD)
            if (start != null) dialog.directory = start.absolutePath
            dialog.isVisible = true
            val name = dialog.file ?: return null
            return File(dialog.directory.orEmpty(), name)
        } finally {
            System.setProperty("apple.awt.fileDialogForDirectories", "false")
        }
    }
    val chooser = JFileChooser(start?.takeIf { it.isDirectory })
    chooser.dialogTitle = title
    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    chooser.isAcceptAllFileFilterUsed = false
    return if (chooser.showOpenDialog(window()) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}
