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

/**
 * Whether a Linux desktop shows its apps dark, from the desktop portal, which KDE Plasma, GNOME, and most
 * others answer. Compose reads Windows and a Mac all the time, and a Linux desktop only at the start.
 */
object SystemColors {
    /** The desktop's choice, [last] when it couldn't be asked this time, or null where nothing says and Compose's answer stands. */
    fun dark(
        last: Boolean?,
        os: String = System.getProperty("os.name").orEmpty(),
        portal: (namespace: String, key: String) -> String? = SystemQuestion::portal,
    ): Boolean? {
        if (!os.startsWith("Linux")) return null
        return try {
            portal("org.freedesktop.appearance", "color-scheme")?.let { it == PREFERS_DARK }
        } catch (_: Exception) {
            last
        } catch (_: LinkageError) {
            last
        }
    }

    /** The others are 0, no preference, and 2, light. GNOME says 0 for light. */
    private const val PREFERS_DARK = "1"
}
