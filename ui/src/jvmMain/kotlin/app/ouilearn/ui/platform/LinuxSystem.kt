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

import java.io.File

/**
 * The Linux distribution and the desktop, for bug reports: "Fedora Linux 43 (KDE Plasma), KDE, wayland".
 * Java only knows the kernel's version, which stands in where the distribution has no name.
 */
internal fun linuxSystem(
    kernel: String,
    env: (String) -> String? = System::getenv,
    read: (String) -> String? = { path -> runCatching { File(path).readText() }.getOrNull() },
): String {
    // In the Flatpak, the usual file names the runtime, and the computer's own is under /run/host.
    val release = read("/run/host/os-release")
        ?: if (read("/.flatpak-info") == null) read("/etc/os-release") ?: read("/usr/lib/os-release") else null
    val name = release?.lineSequence()?.firstOrNull { it.startsWith("PRETTY_NAME=") }
        ?.substringAfter('=')?.trim()?.trim('"', '\'')?.takeIf { it.isNotBlank() }
    return listOfNotNull(name ?: "Linux $kernel", env("XDG_CURRENT_DESKTOP"), env("XDG_SESSION_TYPE"))
        .filter { it.isNotBlank() }.joinToString(", ")
}
