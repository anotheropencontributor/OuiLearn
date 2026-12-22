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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DataFolderTest {
    private fun folder(os: String, env: Map<String, String> = emptyMap(), extra: Map<String, String> = emptyMap()): File =
        DataFolder.resolve(
            property = { (mapOf("os.name" to os, "user.home" to "/home/marie") + extra)[it] },
            env = { env[it] },
        )

    @Test
    fun linuxUsesTheXdgDataFolder() {
        assertEquals(File("/home/marie/.local/share/ouilearn"), folder("Linux"))
        assertEquals(File("/data/ouilearn"), folder("Linux", env = mapOf("XDG_DATA_HOME" to "/data")))
    }

    @Test
    fun windowsUsesRoamingAppData() {
        assertEquals(File("C:/Users/marie/AppData/Roaming", "OuiLearn"), folder("Windows 11", env = mapOf("APPDATA" to "C:/Users/marie/AppData/Roaming")))
    }

    @Test
    fun theStoreCopyKeepsItsOwnFolder() {
        val store = mapOf("ouilearn.package" to "msix")
        val appData = mapOf("APPDATA" to "C:/Users/marie/AppData/Roaming")
        assertEquals(File("C:/Users/marie/AppData/Roaming", "OuiLearn-Store"), folder("Windows 11", env = appData, extra = store))
        assertTrue(DataFolder.isStoreCopy { (mapOf("os.name" to "Windows 10") + store)[it] })
        assertFalse(DataFolder.isStoreCopy { mapOf("os.name" to "Windows 10")[it] })
        // Only Windows has a Store copy, so the property changes nothing elsewhere.
        assertEquals(File("/home/marie/.local/share/ouilearn"), folder("Linux", extra = store))
    }

    @Test
    fun macUsesApplicationSupport() {
        assertEquals(File("/home/marie/Library/Application Support/OuiLearn"), folder("Mac OS X"))
    }

    @Test
    fun thePropertyWins() {
        assertEquals(File("/tmp/test"), folder("Linux", extra = mapOf("ouilearn.data" to "/tmp/test")))
    }

    private val appData = mapOf("APPDATA" to "C:/Users/marie/AppData/Roaming")

    /** Every way to a data folder: each system, a Flatpak, the portable copy, and the Store's. */
    private fun folders(version: String?): List<File> {
        val named = version?.let { mapOf("ouilearn.version" to it) }.orEmpty()
        return listOf(
            folder("Linux", extra = named),
            folder("Linux", env = mapOf("XDG_DATA_HOME" to "/home/marie/.var/app/io.github.anotheropencontributor.ouilearn/data"), extra = named),
            folder("Mac OS X", extra = named),
            folder("Windows 11", env = appData, extra = named),
            folder("Windows 11", extra = named),
            folder("Windows 11", env = appData, extra = named + ("ouilearn.data" to "D:/OuiLearn/app/../data")),
            folder("Windows 11", env = appData, extra = named + ("ouilearn.package" to "msix")),
        )
    }

    /**
     * A beta takes the installed program's place and changes the saved data in ways the version
     * before can't read. The Store gets no beta, so its folder is the same in every version.
     */
    @Test
    fun aBetaNeverOpensTheFolderOfTheNormalApp() {
        val beta = listOf(
            File("/home/marie/.local/share/ouilearn-beta"),
            File("/home/marie/.var/app/io.github.anotheropencontributor.ouilearn/data/ouilearn-beta"),
            File("/home/marie/Library/Application Support/OuiLearn-beta"),
            File("C:/Users/marie/AppData/Roaming/OuiLearn-beta"),
            File("/home/marie/AppData/Roaming/OuiLearn-beta"),
            File("D:/OuiLearn/app/../data-beta"),
            File("C:/Users/marie/AppData/Roaming/OuiLearn-Store"),
        )
        assertEquals(beta, folders("2.0.0-beta.1"))
        assertEquals(beta, folders("2.0.0-beta.12"))
        assertEquals(emptySet(), folders("2.0.0-beta.1").dropLast(1).toSet() intersect folders("1.2.0").toSet())
    }

    @Test
    fun aVersionThatIsNoBetaKeepsTheFolderItAlwaysHad() {
        val always = listOf(
            File("/home/marie/.local/share/ouilearn"),
            File("/home/marie/.var/app/io.github.anotheropencontributor.ouilearn/data/ouilearn"),
            File("/home/marie/Library/Application Support/OuiLearn"),
            File("C:/Users/marie/AppData/Roaming/OuiLearn"),
            File("/home/marie/AppData/Roaming/OuiLearn"),
            File("D:/OuiLearn/app/../data"),
            File("C:/Users/marie/AppData/Roaming/OuiLearn-Store"),
        )
        listOf("1.2.0", "2.0.0", "2.0.0-rc.1", "dev", null).forEach { assertEquals(always, folders(it), "$it") }
    }
}
