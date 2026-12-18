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
}
