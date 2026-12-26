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
 * Reads whether the computer is set to show animations: **Animation effects** in the accessibility
 * settings of Windows, **Reduce motion** on a Mac, and GNOME's own switch for animations. Java can't tell.
 */
object SystemMotion {
    /** The computer's setting, or [last] when it couldn't be asked this time. Animations are on where nothing says otherwise. */
    fun read(
        last: Boolean,
        os: String = System.getProperty("os.name").orEmpty(),
        desktop: String = System.getenv("XDG_CURRENT_DESKTOP").orEmpty(),
        flatpak: Boolean = File("/.flatpak-info").exists(),
        run: (List<String>) -> String? = SystemQuestion::output,
        portal: (namespace: String, key: String) -> String? = SystemQuestion::portal,
    ): Boolean = try {
        when {
            os.startsWith("Windows") -> windows(run(listOf(windowsProgram("reg.exe"), "query", "HKCU\\Control Panel\\Desktop", "/v", "UserPreferencesMask")))
            os.startsWith("Mac") -> run(listOf("defaults", "read", "com.apple.universalaccess", "reduceMotion"))?.trim() != "1"
            !desktop.split(':').any { it.equals("GNOME", ignoreCase = true) } -> true
            flatpak -> portal("org.gnome.desktop.interface", "enable-animations")?.trim() != "false"
            else -> run(listOf("gsettings", "get", "org.gnome.desktop.interface", "enable-animations"))?.trim() != "false"
        }
    } catch (_: Exception) {
        last
    }

    /**
     * `UserPreferencesMask    REG_BINARY    9E1E078012000000`: a row of switches, where the second bit of the
     * fifth byte is the one for animations inside windows (SPI_GETCLIENTAREAANIMATION).
     */
    internal fun windows(reply: String?): Boolean {
        val mask = reply?.lineSequence()?.firstOrNull { "UserPreferencesMask" in it }?.substringAfter("REG_BINARY", "")?.trim().orEmpty()
        val switches = mask.drop(FIFTH_BYTE).take(2).toIntOrNull(radix = 16) ?: return true
        return switches and 0x02 != 0
    }

    private const val FIFTH_BYTE = 8
}
