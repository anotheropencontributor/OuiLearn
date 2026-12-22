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

import java.lang.module.ModuleDescriptor.Version
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Assume.assumeNotNull

/**
 * Windows Installer reads three numbers, and refuses an installer with the number of the copy that is
 * installed. So a pre-release can't have the number of the release it leads to, and has one below it.
 */
class InstallerVersionTest {
    @Test
    fun theFinishedVersionCanReplaceItsPreReleases() {
        // Gradle's test task passes both; runtimeTest runs the tests without them.
        val version = System.getProperty("ouilearn.test.version")
        val installer = System.getProperty("ouilearn.test.installerVersion")
        assumeNotNull(version, installer)
        assertTrue(Regex("""\d{1,3}\.\d{1,3}\.\d{1,5}""").matches(installer), installer)
        val release = version.substringBefore('-')
        if (version == release) {
            assertEquals(release, installer)
        } else {
            assertTrue(Version.parse(installer) < Version.parse(release), "$version installs as $installer, not below $release")
            assertTrue(Version.parse(installer) > Version.parse("1.2.0"), "$version installs as $installer, not above 1.2.0")
        }
    }
}
