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

package app.ouilearn.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutesTest {
    private fun named(file: String, pattern: String): List<String> =
        Regex(pattern).findAll(File("src/commonMain/kotlin/app/ouilearn/ui/$file").readText()).map { it.groupValues[1] }.toList()

    /** A route without a page still compiles, and the app closes when it is opened. */
    @Test
    fun everyRouteHasItsPageOnce() {
        val routes = named("Routes.kt", """(?m)^(?:@Serializable )?(?:data class|object) (\w+Route)\b""")
        val pages = named("OuiLearnNavHost.kt", """(?m)^ +(?:screen|composable|task)<(\w+Route)>""")
        assertTrue("Only ${routes.size} routes read", routes.size > 50)
        assertEquals(routes.sorted(), pages.sorted())
    }

    /** "What would you say?" can be opened for one situation, and is a trainer like the others either way. */
    @Test
    fun theScreenStaysOnInTheTrainers() {
        for (route in listOf(PractiseRoute(), PractiseRoute("thank"), TriageRoute)) assertTrue("$route", staysOn(route))
        assertFalse(staysOn(TodayRoute))
    }
}
