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

package app.ouilearn.ui.about

import kotlin.test.Test
import kotlin.test.assertEquals

class ReleaseNotesTest {
    @Test
    fun aReleaseLeadsToItsOwnNotesAndATestBuildToTheList() {
        val all = "https://github.com/anotheropencontributor/OuiLearn/releases"
        assertEquals("$all/tag/v2.1.0", releaseNotes("2.1.0"))
        assertEquals("$all/tag/v3.0.0-beta.2", releaseNotes("3.0.0-beta.2"))
        assertEquals(all, releaseNotes("2.1.0-debug"))
        assertEquals(all, releaseNotes("test"))
    }
}
