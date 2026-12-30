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

package app.ouilearn.ui.search

import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.core.text.VerbTense
import app.ouilearn.ui.TAB_SETTINGS
import app.ouilearn.ui.TAB_TODAY
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.settings.SettingsFolder
import java.io.File
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class PlaceLookTest {
    private val source = listOf(File("src/commonMain"), File("ui/src/commonMain")).first { it.isDirectory }

    private val navHost = File(source, "kotlin/app/ouilearn/ui/OuiLearnNavHost.kt").readText()

    /** A route with no page crashes when it is opened, which nothing else notices before a learner does. */
    private fun opensAPage(place: Any): Boolean = when (place) {
        is LearnSection -> true
        is Int -> place in TAB_TODAY..TAB_SETTINGS
        is SettingsFolder -> true
        else -> "<${place::class.simpleName}>" in navHost
    }

    @Test
    fun everythingTheSearchFindsOpensAPage() {
        for (place in SearchPlace.entries) assertTrue(opensAPage(place.look.opens), "$place")
        assertEquals(SearchPlace.entries.size, SearchPlace.entries.map { it.look.opens }.distinct().size)
        assertEquals(SearchPlace.entries.size, SearchPlace.entries.map { it.look.title }.distinct().size)
    }

    @Test
    fun everyFolderOfSettingsIsFound() {
        assertEquals(SettingsFolder.entries.toSet(), SearchPlace.entries.map { it.look.opens }.filterIsInstance<SettingsFolder>().toSet())
    }

    @Test
    fun everyKindOfRoutineStepOpensAPage() {
        for (kind in RoutineKind.entries) assertTrue(opensAPage(kind.activity.place), "$kind")
    }

    @Test
    fun aTrainerLooksTheSameInTheSearchAndInARoutine() {
        val steps = RoutineKind.entries.map { it.activity }.associateBy { it.place }
        for (place in SearchPlace.entries.filter { it.trainer }) {
            val step = steps[place.look.opens] ?: continue
            assertEquals(step.title, place.look.title, "$place")
            assertEquals(step.icon?.name, place.look.icon.name, "$place")
        }
    }

    @Test
    fun conjugationsLineSaysHowManyTensesThereAre() {
        val more = (VerbTense.entries.size - 2).toString()
        for (folder in listOf("values", "values-fr")) {
            val line = File(source, "composeResources/$folder/strings.xml").readLines().single { "\"practice_conjugation_line\"" in it }
            assertContains(line, " $more ", message = folder)
        }
    }
}
