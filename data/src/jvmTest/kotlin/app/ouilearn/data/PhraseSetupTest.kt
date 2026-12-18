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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhraseSetupTest {
    private class MemoryStore : KeyValueStore {
        val values = HashMap<String, Any>()

        override fun string(key: String) = values[key] as String?

        override fun boolean(key: String, default: Boolean) = values[key] as Boolean? ?: default

        @Suppress("UNCHECKED_CAST")
        override fun stringSet(key: String) = values[key] as Set<String>?

        override fun edit(change: KeyValueStore.Editor.() -> Unit) {
            object : KeyValueStore.Editor {
                override fun putString(key: String, value: String?) {
                    if (value == null) values.remove(key) else values[key] = value
                }

                override fun putBoolean(key: String, value: Boolean) {
                    values[key] = value
                }

                override fun putStringSet(key: String, value: Set<String>) {
                    values[key] = value
                }

                override fun remove(key: String) {
                    values.remove(key)
                }

                override fun clear() = values.clear()
            }.change()
        }
    }

    @Test
    fun eachTrainerKeepsItsOwnChoices() {
        val store = MemoryStore()
        val setup = PhraseSetup(store)
        setup.update(PhraseKind.Constructions) {
            it.copy(exercises = setOf(PhraseExercise.Gap), typeGaps = true, levels = setOf(Level.B2), levelsPicked = true, roundSize = 20)
        }

        val again = PhraseSetup(store)
        val constructions = again.choices(PhraseKind.Constructions)
        assertEquals(setOf(PhraseExercise.Gap), constructions.exercises)
        assertTrue(constructions.typeGaps)
        assertEquals(setOf(Level.B2), constructions.levelsFor(Level.A1, Level.entries.toSet()))
        assertEquals(20, constructions.roundSize)
        assertEquals(PhraseChoices.defaults(PhraseKind.Expressions), again.choices(PhraseKind.Expressions))
    }

    @Test
    fun levelsFollowTheLearnersUntilPicked() {
        val choices = PhraseChoices.defaults(PhraseKind.LinkingWords)
        assertEquals(setOf(Level.B1, Level.B2), choices.levelsFor(Level.B2, Level.entries.toSet()))
        assertEquals(setOf(Level.A1), choices.copy(levels = setOf(Level.A1), levelsPicked = true).levelsFor(Level.B2, Level.entries.toSet()))
    }

    @Test
    fun onlyLinkingWordsAreAskedWhatTheyDo() {
        val setup = PhraseSetup(MemoryStore())
        assertTrue(PhraseExercise.Function in setup.choices(PhraseKind.LinkingWords).exercises)
        setup.update(PhraseKind.Expressions) { it.copy(exercises = setOf(PhraseExercise.Function)) }
        val expressions = setup.choices(PhraseKind.Expressions)
        assertFalse(PhraseExercise.Function in expressions.exercises)
        assertTrue(expressions.exercises.isNotEmpty())
    }

    @Test
    fun storedValuesThisVersionDoesntKnowFallBack() {
        val store = MemoryStore()
        store.values["Expressions_exercises"] = setOf("Spelling")
        store.values["Expressions_round"] = "15"
        store.values["Expressions_levels"] = setOf("D1")
        store.values["Expressions_levels_picked"] = true
        val choices = PhraseSetup(store).choices(PhraseKind.Expressions)
        assertEquals(PhraseChoices.defaults(PhraseKind.Expressions).exercises, choices.exercises)
        assertEquals(10, choices.roundSize)
        assertFalse(choices.levelsPicked)
    }

    @Test
    fun resetGoesBackToTheDefaults() {
        val store = MemoryStore()
        val setup = PhraseSetup(store)
        setup.update(PhraseKind.LinkingWords) { it.copy(roundSize = 20) }
        setup.clear()
        assertTrue(store.values.isEmpty())
        assertEquals(PhraseChoices.defaults(PhraseKind.LinkingWords), setup.choices(PhraseKind.LinkingWords))
    }

    @Test
    fun questionDefaultsFollowTheLearnersLevel() {
        val linking = PhraseChoices.defaults(PhraseKind.LinkingWords)
        assertTrue(PhraseExercise.Function in linking.forLevel(PhraseKind.LinkingWords, Level.B1).exercises)
        assertFalse(PhraseExercise.Function in linking.forLevel(PhraseKind.LinkingWords, Level.B2).exercises)
        assertFalse(linking.forLevel(PhraseKind.LinkingWords, Level.B1).typeGaps)
        assertTrue(linking.forLevel(PhraseKind.LinkingWords, Level.B2).typeGaps)
        assertFalse(PhraseExercise.Function in PhraseChoices.defaults(PhraseKind.Expressions).forLevel(PhraseKind.Expressions, Level.A1).exercises)
    }

    @Test
    fun whatTheLearnerTicksStaysWhateverTheirLevel() {
        val setup = PhraseSetup(MemoryStore())
        setup.update(PhraseKind.LinkingWords) { it.copy(exercises = PhraseExercise.entries.toSet(), exercisesPicked = true, typeGaps = false, typeGapsPicked = true) }
        val again = setup.choices(PhraseKind.LinkingWords).forLevel(PhraseKind.LinkingWords, Level.C2)
        assertTrue(PhraseExercise.Function in again.exercises)
        assertFalse(again.typeGaps)
        // Changing the round size alone leaves the questions following the level.
        setup.update(PhraseKind.Constructions) { it.copy(roundSize = 20) }
        assertTrue(setup.choices(PhraseKind.Constructions).forLevel(PhraseKind.Constructions, Level.B2).typeGaps)
    }

    @Test
    fun choicesSavedBeforeTheLevelDefaultsKeepTheirMeaning() {
        val store = MemoryStore()
        // An earlier version saved every choice at once: the old defaults, then a real change.
        store.values["LinkingWords_exercises"] = PhraseExercise.entries.map { it.name }.toSet()
        store.values["LinkingWords_type_gaps"] = false
        store.values["Expressions_exercises"] = setOf("Gap")
        store.values["Constructions_type_gaps"] = true
        val setup = PhraseSetup(store)
        assertFalse(PhraseExercise.Function in setup.choices(PhraseKind.LinkingWords).forLevel(PhraseKind.LinkingWords, Level.B2).exercises)
        assertTrue(setup.choices(PhraseKind.LinkingWords).forLevel(PhraseKind.LinkingWords, Level.B2).typeGaps)
        assertEquals(setOf(PhraseExercise.Gap), setup.choices(PhraseKind.Expressions).forLevel(PhraseKind.Expressions, Level.A1).exercises)
        assertTrue(setup.choices(PhraseKind.Constructions).forLevel(PhraseKind.Constructions, Level.A1).typeGaps)
    }
}
