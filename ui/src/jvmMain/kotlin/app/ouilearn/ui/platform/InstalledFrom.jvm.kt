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

@Composable
actual fun installedFrom(): InstalledFrom? = packageNamed(System.getProperty("ouilearn.package"))

/** The package that the build of each one names in its launcher (desktop/build.gradle.kts). */
internal fun packageNamed(mark: String?): InstalledFrom? = when (mark) {
    "deb" -> InstalledFrom.Deb
    "rpm" -> InstalledFrom.Rpm
    "flatpak" -> InstalledFrom.Flatpak
    "msi" -> InstalledFrom.Msi
    "portable" -> InstalledFrom.Portable
    "portable-voice" -> InstalledFrom.PortableVoice
    "msix" -> InstalledFrom.MicrosoftStore
    "dmg" -> InstalledFrom.Dmg
    else -> null
}
