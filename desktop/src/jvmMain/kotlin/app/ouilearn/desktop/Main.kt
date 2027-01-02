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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.application
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.ThemeMode
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

/**
 * The desktop app: one window on the learner's data folder, the same data the Android app keeps. Opened by
 * a double-click on a backup, it has the file among its [args], or from macOS once it runs. A login adds [BACKGROUND].
 */
fun main(args: Array<String>) {
    SystemTimeZone.noteStart()
    // Java takes a touchscreen's touches for itself, only to open a keyboard for its own text fields,
    // which OuiLearn has none of. Windows then no longer turns a finger's drag into scrolling.
    System.setProperty("awt.touchKeyboardAutoShowIsEnabled", "false")
    // Without a desktop that sets it, Java draws the letters of its own file panel on Linux with hard edges. Windows has its own way of smoothing them.
    if (System.getProperty("os.name").orEmpty().startsWith("Linux") && System.getProperty("awt.useSystemAAFontSettings") == null) {
        System.setProperty("awt.useSystemAAFontSettings", "on")
    }
    // macOS shows this name in the menu bar, and the menu bar at the top of the screen.
    System.setProperty("apple.awt.application.name", "OuiLearn")
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    ScreenRate.load()
    val folder = DataFolder.resolve()
    // The language applies before anything is drawn, so even the first window speaks it.
    val languages = Languages.stored(folder)
    languages.apply()
    val start = DesktopStart(folder, System.getProperty("ouilearn.version") ?: "dev", languages)
    if (System.getProperty("os.name").orEmpty().startsWith("Mac")) {
        val theme = runBlocking { SettingsRepository(start.settingsStore).currentOrDefaults() }.theme
        System.setProperty(MAC_APPEARANCE, macAppearance(theme))
    }
    // Not any more once a start problem has shown its window: what the learner opens from there must not leave for the tray.
    var quietly = BACKGROUND in args
    val asked = MutableStateFlow(backupAmong(args))
    if (mac) Desktop.getDesktop().setOpenFileHandler { event -> event.files.firstOrNull()?.let { asked.value = it.path } }
    var app by mutableStateOf(start.open())
    // Opening OuiLearn again brings back the open copy's window, even from the tray. A login leaves it as it is.
    if (start.problem == StartProblem.AlreadyOpen && (quietly || SingleInstance.askToShow(folder, asked.value))) return
    application(exitProcessOnExit = false) {
        val opened = app
        when {
            opened != null -> OuiLearnWindow(opened, asked, quietly)
            start.problem == StartProblem.AlreadyOpen -> AlreadyOpenWindow()
            else -> StartProblemWindow(start, asked) {
                quietly = false
                app = it
            }
        }
    }
    app?.apply {
        notifier.close()
        container.close()
    }
    start.release()
    kotlin.system.exitProcess(0)
}

/** The file OuiLearn was started with, or null. The system can add words of its own, which start with a dash. */
internal fun backupAmong(args: Array<String>): String? = args.firstOrNull { it.isNotBlank() && !it.startsWith("-") }?.let { File(it).absolutePath }

/**
 * What Java colours a Mac's title bars and file panels by. It reads this once, before the first window,
 * and keeps them light without it. A theme picked later in Settings reaches them at the next start.
 */
private const val MAC_APPEARANCE = "apple.awt.application.appearance"

internal fun macAppearance(theme: ThemeMode): String = when (theme) {
    ThemeMode.System -> "system"
    ThemeMode.Light -> "NSAppearanceNameAqua"
    ThemeMode.Dark -> "NSAppearanceNameDarkAqua"
}
