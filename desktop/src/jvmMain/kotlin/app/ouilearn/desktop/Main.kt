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

/** The desktop app: one window on the learner's data folder, the same data the Android app keeps. */
fun main() {
    SystemTimeZone.noteStart()
    // macOS shows this name in the menu bar, and the menu bar at the top of the screen.
    System.setProperty("apple.awt.application.name", "OuiLearn")
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    val folder = DataFolder.resolve()
    val lock = SingleInstance.acquire(folder)
    // The language applies before anything is drawn, so even the first window speaks it.
    val languages = Languages.stored(folder)
    languages.apply()
    if (lock == null) {
        // Opening OuiLearn again brings back the open copy's window, even from the tray.
        if (!SingleInstance.askToShow(folder)) application { AlreadyOpenWindow() }
        return
    }
    val start = DesktopStart(folder, System.getProperty("ouilearn.version") ?: "dev", languages)
    var app by mutableStateOf(start.open())
    application(exitProcessOnExit = false) {
        val opened = app
        if (opened != null) OuiLearnWindow(opened) else FullDiskWindow(start) { app = it }
    }
    app?.apply {
        notifier.close()
        container.close()
    }
    lock.release()
    kotlin.system.exitProcess(0)
}
