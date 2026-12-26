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
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotifierTest {
    @Test
    fun linuxSendsTheTextAsGVariantStrings() {
        val command = Notifier.command("Linux", "C’est l’heure", "It's \\ time")!!
        assertEquals("gdbus", command.first())
        assertTrue("'C’est l’heure'" in command)
        assertTrue("'It\\'s \\\\ time'" in command)
    }

    @Test
    fun macPassesTheTextAsArgumentsNotScript() {
        val command = Notifier.command("Mac OS X", "Title \"quoted\"", "Body")!!
        assertEquals(listOf("Title \"quoted\"", "Body"), command.takeLast(2))
    }

    /** The .deb and the .rpm have their icon and menu entry where they are installed, the Flatpak under the app's ID. */
    @Test
    fun aLinuxPackageNamesItsOwnIcon() {
        val root = Files.createTempDirectory("ouilearn").toFile()
        val launcher = File(root, "bin/OuiLearn").path
        assertEquals(Notifier.APP_ID to Notifier.APP_ID, Notifier.linuxNames(null))
        assertEquals(Notifier.APP_ID to Notifier.APP_ID, Notifier.linuxNames(launcher))
        val icon = File(root, "lib/OuiLearn.png").apply { parentFile.mkdirs(); writeText("") }
        File(root, "lib/ouilearn-OuiLearn.desktop").writeText("")
        assertEquals(icon.path to "ouilearn-OuiLearn", Notifier.linuxNames(launcher))
    }

    @Test
    fun windowsUsesATrayBalloon() {
        assertNull(Notifier.command("Windows 11", "a", "b"))
    }
}
