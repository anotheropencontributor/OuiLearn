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

import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    @Test
    fun aDamagedBackupCannotBreakTheApp() {
        val odd = Settings(
            newPerDay = -3,
            dailyGoal = 0,
            phraseEvery = 0,
            desiredRetention = Float.NaN,
            uiTextScale = 10f,
            dayStartHour = 30,
            reminderMinutes = 24 * 60,
            topics = setOf("food"),
            firstTopics = setOf("food", "no-longer-focused"),
        ).sanitized()
        assertEquals(0, odd.newPerDay)
        assertEquals(1, odd.dailyGoal)
        assertEquals(2, odd.phraseEvery)
        assertEquals(0.9f, odd.desiredRetention)
        assertEquals(1.75f, odd.uiTextScale)
        assertEquals(23, odd.dayStartHour)
        assertEquals(24 * 60 - 1, odd.reminderMinutes)
        assertEquals(setOf("food"), odd.firstTopics)
    }

    @Test
    fun renamedTopicsAndDecksFollowTheirNewIds() {
        val changes = IdChanges(
            decks = IdTable(renamed = mapOf("old-deck" to "new-deck")),
            topics = IdTable(renamed = mapOf("old-topic" to "new-topic")),
        )
        val chosen = Settings(decks = setOf("core", "old-deck"), topics = setOf("old-topic", "food"), deckVersions = mapOf("core" to 6, "old-deck" to 3))
        val updated = chosen.withCurrentIds(changes)
        assertEquals(setOf("core", "new-deck"), updated.decks)
        assertEquals(setOf("new-topic", "food"), updated.topics)
        assertEquals(mapOf("core" to 6), updated.deckVersions)
        assertEquals(Settings(), Settings().withCurrentIds(changes))
    }

    @Test
    fun ordinarySettingsAreLeftAlone() {
        val chosen = Settings(newPerDay = 30, dailyGoal = 80, desiredRetention = 0.85f, dayStartHour = 6, reminderMinutes = 8 * 60)
        assertEquals(chosen, chosen.sanitized())
    }
}
