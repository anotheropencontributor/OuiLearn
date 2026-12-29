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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinuxSystemTest {
    private val kde = mapOf("XDG_CURRENT_DESKTOP" to "KDE", "XDG_SESSION_TYPE" to "wayland")

    private fun system(files: Map<String, String>, env: Map<String, String> = kde) = linuxSystem("6.17.1", env::get, files::get)

    @Test
    fun theDistributionIsNamedWithItsDesktop() {
        val fedora = "NAME=\"Fedora Linux\"\nPRETTY_NAME=\"Fedora Linux 43 (KDE Plasma)\"\nID=fedora\n"
        assertEquals("Fedora Linux 43 (KDE Plasma), KDE, wayland", system(mapOf("/etc/os-release" to fedora)))
        assertEquals("Arch Linux", system(mapOf("/usr/lib/os-release" to "PRETTY_NAME='Arch Linux'"), env = emptyMap()))
    }

    @Test
    fun aFlatpakNamesTheComputersSystemAndNotItsRuntime() {
        val runtime = mapOf("/.flatpak-info" to "[Application]", "/etc/os-release" to "PRETTY_NAME=\"Freedesktop SDK 25.08\"")
        assertEquals("Debian 13, KDE, wayland", system(runtime + ("/run/host/os-release" to "PRETTY_NAME=\"Debian 13\"")))
        assertEquals("Linux 6.17.1, KDE, wayland", system(runtime))
    }

    @Test
    fun aSystemWithoutANameHasItsKernel() = assertEquals("Linux 6.17.1", system(mapOf("/etc/os-release" to "PRETTY_NAME=\"\""), env = emptyMap()))

    @Test
    fun onlyAPackageThatIsKnownIsNamed() {
        assertEquals(InstalledFrom.Portable, packageNamed("portable"))
        assertEquals(InstalledFrom.PortableVoice, packageNamed("portable-voice"))
        assertEquals(InstalledFrom.MicrosoftStore, packageNamed("msix"))
        assertNull(packageNamed("snap"))
        assertNull(packageNamed(null))
    }
}
