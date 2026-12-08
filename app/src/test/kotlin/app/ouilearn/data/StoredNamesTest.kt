/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The database, settings and backups store these names, so learners' data depends on them: a
 * renamed constant would make saved progress unreadable. To change one, keep reading the old name
 * and convert it in a migration (docs/DATA.md). The shared names are pinned in core's StoredNamesTest.
 */
class StoredNamesTest {
    @Test
    fun directions() {
        assertEquals(listOf("Recognition", "Production"), Direction.entries.map { it.name })
        assertEquals(listOf("fr_en", "en_fr"), Direction.entries.map { it.key })
    }

    @Test
    fun flags() = assertEquals(listOf("None", "Shaky", "Mastered", "Ignored"), Flag.entries.map { it.name })

    @Test
    fun sortingChoices() = assertEquals(listOf("Learn", "Unsure", "Familiar", "Ignore"), Sort.entries.map { it.name })

    @Test
    fun settingChoices() {
        assertEquals(listOf("Both", "FrenchToEnglish", "EnglishToFrench"), StudyDirections.entries.map { it.name })
        assertEquals(listOf("Flip", "Type"), AnswerMode.entries.map { it.name })
        assertEquals(listOf("Never", "WhenShown", "AfterReveal"), Autoplay.entries.map { it.name })
        assertEquals(listOf("FollowRegion", "France", "Quebec"), VoiceAccent.entries.map { it.name })
        assertEquals(listOf("System", "Light", "Dark"), ThemeMode.entries.map { it.name })
        assertEquals(listOf("ByLevel", "Random"), NewCardOrder.entries.map { it.name })
        assertEquals(listOf("Serif", "Sans"), CardFont.entries.map { it.name })
        assertEquals(listOf("Quick", "Normal", "Relaxed"), AnimationSpeed.entries.map { it.name })
        assertEquals(
            listOf("Classic", "Lavender", "Maple", "Riviera", "Pistachio", "Raspberry", "CafeAuLait", "Sunflower", "Tricolore"),
            Palette.entries.map { it.name },
        )
    }
}
