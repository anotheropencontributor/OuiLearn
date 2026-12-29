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

package app.ouilearn.ui.feedback

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import app.ouilearn.ui.platform.InstalledFrom
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedbackTest {
    private var opened = ""
    private val app = appAndSystem("2.1.0", InstalledFrom.Rpm, "Fedora Linux 43, KDE, wayland")
    private val window = displayed(IntSize(1920, 1040), Density(1.5f, 1.3f), "French (Québec)")
    private val feedback = Feedback({ opened = it }, app, { window })

    private fun body() = URLDecoder.decode(opened.substringAfter("&body=").substringBefore("&labels="), "UTF-8")

    @Test
    fun aBugReportSaysWhichPackageAndHowLargeTheWindowIs() {
        feedback.general(featureRequest = false, title = "It stops", details = "On Today.")
        assertTrue(
            body().endsWith(
                "On Today.\n\nOuiLearn 2.1.0 (.rpm) · Fedora Linux 43, KDE, wayland\n" +
                    "Window 1920 × 1040 px, 1280 × 693 dp · Text 130% · Interface in French (Québec)",
            ),
            body(),
        )
    }

    @Test
    fun otherReportsLeaveTheWindowOut() {
        feedback.general(featureRequest = true, title = "An idea")
        assertTrue(body().endsWith(app), body())
        feedback.reportItem("Lesson", "Le passé composé", "a2-passe-compose", "Typo or wrong French", "")
        assertTrue(body().endsWith(app), body())
        assertFalse("Window" in body())
    }

    @Test
    fun aCopyFromNobodyKnowsWhereSaysNothingOfIt() =
        assertEquals("OuiLearn 2.1.0 · Android 16", appAndSystem("2.1.0", null, "Android 16"))
}
