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

package app.ouilearn.data

import app.ouilearn.core.deck.EntryType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsRepositoryTest {
    private val settings = SettingsRepository(testSettingsStore())

    // The settings store is one per process, so other tests may have left focused topics in it.
    @Test
    fun aValueOutOfRangeIsNeverStored() = runBlocking {
        settings.update { it.copy(dayStartHour = 30, newPerDay = -3, desiredRetention = 2f, topics = emptySet(), firstTopics = setOf("food")) }

        val stored = settings.current()
        assertEquals(23, stored.dayStartHour)
        assertEquals(0, stored.newPerDay)
        assertEquals(0.99f, stored.desiredRetention)
        assertEquals(emptySet<String>(), stored.firstTopics)
        settings.reset()
    }

    @Test
    fun theFoldedStudyOverviewIsKeptAndGoesThroughABackup() = runBlocking {
        assertEquals(false, settings.current().studyOverviewFolded)
        settings.update { it.copy(studyOverviewFolded = true) }
        assertEquals(true, settings.current().studyOverviewFolded)

        val exported = settings.export()
        assertEquals("true", exported["study_overview_folded"])
        settings.reset()
        assertEquals(false, settings.current().studyOverviewFolded)
        settings.import(exported)
        assertEquals(true, settings.current().studyOverviewFolded)
        settings.reset()
    }

    @Test
    fun whetherTheTabsFollowTheTextSizeIsKeptAndGoesThroughABackup() = runBlocking {
        assertEquals(true, settings.current().tabsFollowTextSize)
        settings.update { it.copy(tabsFollowTextSize = false) }
        assertEquals(false, settings.current().tabsFollowTextSize)

        val exported = settings.export()
        assertEquals("false", exported["tabs_follow_text_size"])
        settings.reset()
        assertEquals(true, settings.current().tabsFollowTextSize)
        settings.import(exported)
        assertEquals(false, settings.current().tabsFollowTextSize)
        settings.reset()
    }

    @Test
    fun theTabsSideIsKeptAndGoesThroughABackup() = runBlocking {
        assertEquals(RailSide.Left, settings.current().railSide)
        settings.update { it.copy(railSide = RailSide.Right) }
        assertEquals(RailSide.Right, settings.current().railSide)

        val exported = settings.export()
        assertEquals("Right", exported["rail_side"])
        settings.reset()
        assertEquals(RailSide.Left, settings.current().railSide)
        settings.import(exported)
        assertEquals(RailSide.Right, settings.current().railSide)

        // A side this version doesn't know falls back to the left.
        settings.import(exported + ("rail_side" to "Top"))
        assertEquals(RailSide.Left, settings.current().railSide)
        settings.reset()
    }

    @Test
    fun idiomsAndExpressionsAreOneChoice() = runBlocking {
        // Up to 1.0.0-rc.15 idioms were a card type of their own: either one on keeps both on.
        settings.import(settings.export() + ("types" to "Word,Idiom"))
        assertEquals(setOf(EntryType.Word, EntryType.Expression, EntryType.Idiom), settings.current().types)
        settings.import(settings.export() + ("types" to "Word,Connector"))
        assertEquals(setOf(EntryType.Word, EntryType.Connector), settings.current().types)
        settings.reset()
    }
}
