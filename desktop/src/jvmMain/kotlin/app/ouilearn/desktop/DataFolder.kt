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

import app.ouilearn.data.isBeta
import java.io.File

/**
 * Where the desktop app keeps the learner's data, by each system's convention: the XDG data folder
 * on Linux (inside the Flatpak, the app's own), Application Support on macOS and the roaming
 * AppData folder on Windows. The `ouilearn.data` system property points it elsewhere, for tests and
 * the portable Windows copy.
 *
 * A beta adds `-beta` to that folder's name, wherever it is. It takes the installed program's place,
 * so it must not open the progress of the version before, which couldn't read it afterwards.
 *
 * The Microsoft Store copy, whose launcher sets `ouilearn.package` to `msix`, keeps its progress
 * apart from an installed `.msi` copy, in a folder of its own name. Windows redirects a packaged
 * app's new files in AppData to the package's private folder and deletes that folder when the app
 * is uninstalled; a name the `.msi` copy never uses means no file of one copy is read by the other.
 * The Store gets no betas, and its package has the one folder whatever the version.
 */
object DataFolder {
    const val STORE_FOLDER = "OuiLearn-Store"

    /** True in the Microsoft Store copy, whose progress goes when it is uninstalled. */
    fun isStoreCopy(property: (String) -> String? = System::getProperty): Boolean =
        property("ouilearn.package") == "msix" && property("os.name").orEmpty().startsWith("Windows")

    fun resolve(
        property: (String) -> String? = System::getProperty,
        env: (String) -> String? = System::getenv,
    ): File {
        val folder = normal(property, env)
        val beta = isBeta(property("ouilearn.version").orEmpty()) && !isStoreCopy(property)
        return if (beta) File(folder.path + "-beta") else folder
    }

    private fun normal(property: (String) -> String?, env: (String) -> String?): File {
        property("ouilearn.data")?.takeIf { it.isNotBlank() }?.let { return File(it) }
        val os = property("os.name").orEmpty()
        val home = File(property("user.home").orEmpty())
        return when {
            os.startsWith("Windows") ->
                File(
                    env("APPDATA")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, "AppData/Roaming"),
                    if (isStoreCopy(property)) STORE_FOLDER else "OuiLearn",
                )
            os.startsWith("Mac") -> File(home, "Library/Application Support/OuiLearn")
            else -> File(env("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, ".local/share"), "ouilearn")
        }
    }
}
