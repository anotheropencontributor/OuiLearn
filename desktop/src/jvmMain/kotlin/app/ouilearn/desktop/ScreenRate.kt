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

import java.io.File

/**
 * Lets Skiko find the rate of a Linux screen. It asks for the library that knows by the name libXrandr.so,
 * which only developers' packages have, and without an answer it draws 60 times a second on any screen.
 * The packages bring a small library of that name, which leads to the system's own (build.gradle.kts).
 */
internal object ScreenRate {
    fun load(folder: String? = System.getProperty("compose.application.resources.dir")) {
        val library = File(folder ?: return, "libXrandr.so")
        if (!library.exists()) return
        try {
            System.load(library.absolutePath)
        } catch (_: UnsatisfiedLinkError) {
            // Without the system's library, a page still moves at 60.
        }
    }
}
