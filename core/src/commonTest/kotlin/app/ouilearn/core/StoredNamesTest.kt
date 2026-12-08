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

package app.ouilearn.core

import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.KSerializer

/**
 * These names are stored: the database and settings keep the Kotlin names, deck files and backups
 * the names in quotes. Learners' data depends on them, so renaming one would make saved progress
 * unreadable. To change one, keep reading the old name and convert it in a migration (docs/DATA.md).
 * The app's own stored names are pinned in its `StoredNamesTest`.
 */
class StoredNamesTest {
    private fun KSerializer<*>.serialNames() = (0 until descriptor.elementsCount).map(descriptor::getElementName)

    @Test
    fun cardStates() = assertEquals(listOf("New", "Learning", "Review", "Relearning"), CardState.entries.map { it.name })

    @Test
    fun ratingsAreGradedOneToFour() = assertEquals(listOf(1, 2, 3, 4), Rating.entries.map { it.grade })

    @Test
    fun levels() {
        assertEquals(listOf("A1", "A2", "B1", "B2", "C1", "C2"), Level.entries.map { it.name })
        assertEquals(listOf("A1", "A2", "B1", "B2", "C1", "C2"), Level.serializer().serialNames())
    }

    @Test
    fun entryTypes() {
        assertEquals(listOf("Word", "Expression", "Construction", "Idiom", "Connector"), EntryType.entries.map { it.name })
        assertEquals(listOf("word", "expression", "construction", "idiom", "connector"), EntryType.serializer().serialNames())
    }

    @Test
    fun regions() {
        assertEquals(listOf("All", "France", "Quebec"), Region.entries.map { it.name })
        assertEquals(listOf("all", "fr", "qc"), Region.serializer().serialNames())
    }

    @Test
    fun genders() {
        assertEquals(listOf("Masculine", "Feminine", "Both", "MasculinePlural", "FemininePlural"), Gender.entries.map { it.name })
        assertEquals(listOf("m", "f", "mf", "mpl", "fpl"), Gender.serializer().serialNames())
    }

    @Test
    fun registers() {
        assertEquals(listOf("Formal", "Neutral", "Informal", "Slang", "Vulgar", "Literary", "Technical"), Register.entries.map { it.name })
        assertEquals(
            listOf("soutenu", "courant", "familier", "populaire", "vulgaire", "littéraire", "technique"),
            Register.serializer().serialNames(),
        )
    }
}
