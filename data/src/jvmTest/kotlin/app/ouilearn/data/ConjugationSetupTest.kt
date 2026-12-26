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
import app.ouilearn.core.text.VerbTense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConjugationSetupTest {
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
    fun commonVerbsFollowTheLevelUntilChosen() {
        val store = MemoryStore()
        val setup = ConjugationSetup(store)
        assertNull(setup.choices.value.commonVerbs)
        assertTrue(setup.choices.value.commonVerbsFirst(Level.A1))
        assertTrue(setup.choices.value.commonVerbsFirst(Level.B1))
        assertFalse(setup.choices.value.commonVerbsFirst(Level.B2))

        setup.update { it.copy(commonVerbs = false) }
        assertFalse(ConjugationSetup(store).choices.value.commonVerbsFirst(Level.A1))
        setup.update { it.copy(commonVerbs = true) }
        assertTrue(ConjugationSetup(store).choices.value.commonVerbsFirst(Level.C1))
        setup.update { it.copy(commonVerbs = null) }
        assertNull(ConjugationSetup(store).choices.value.commonVerbs)
    }

    /** Up to 1.2.0 a round had no end, so it keeps none for those who practised then. */
    @Test
    fun aRoundHasTenQuestionsForNewLearnersOnly() {
        val store = MemoryStore()
        val setup = ConjugationSetup(store)
        assertFalse(setup.isTouched)
        assertEquals(10, setup.choices.value.lengthFor(practised = false))
        assertEquals(ConjugationChoices.KEEP_GOING, setup.choices.value.lengthFor(practised = true))

        setup.update { it.copy(length = 20) }
        assertTrue(ConjugationSetup(store).isTouched)
        assertEquals(20, ConjugationSetup(store).choices.value.lengthFor(practised = true))
        setup.update { it.copy(length = ConjugationChoices.KEEP_GOING) }
        assertEquals(ConjugationChoices.KEEP_GOING, ConjugationSetup(store).choices.value.lengthFor(practised = false))
    }

    /** Before 2.1.0 every form was typed, and still is for those who practised then and from B1 up. */
    @Test
    fun beginnersChooseAFormBeforeTheyTypeIt() {
        val store = MemoryStore()
        val setup = ConjugationSetup(store)
        val new = setup.choices.value
        assertTrue(new.choosesFirst(practised = false, Level.A2))
        assertFalse(new.choosesFirst(practised = false, Level.B1))
        assertFalse(new.choosesFirst(practised = true, Level.A1))
        assertFalse("cards are turned", new.copy(typing = false, choosing = Choosing.On).choosesFirst(practised = false, Level.A1))

        // Saved with the first round, it still ends with A2, unlike a choice of their own.
        setup.update { it.copy(choosing = it.choosingFor(practised = false)) }
        val saved = ConjugationSetup(store).choices.value
        assertTrue(saved.choosesFirst(practised = true, Level.A2))
        assertFalse(saved.choosesFirst(practised = true, Level.B1))
        setup.update { it.copy(choosing = Choosing.On) }
        assertTrue(ConjugationSetup(store).choices.value.choosesFirst(practised = true, Level.C2))
        setup.update { it.copy(choosing = Choosing.Off) }
        assertFalse(ConjugationSetup(store).choices.value.choosesFirst(practised = false, Level.A1))
    }

    /** After a round of right answers in a tense only new verbs are chosen, and after two none. */
    @Test
    fun aTenseIsNewUntilItWasRightAFewTimes() {
        val store = MemoryStore()
        val setup = ConjugationSetup(store)
        repeat(9) { setup.countRight(VerbTense.Present) }
        assertEquals(9, ConjugationSetup(store).rightIn(VerbTense.Present))
        assertEquals(0, setup.rightIn(VerbTense.Imparfait))
        setup.countRight(VerbTense.Imparfait)
        assertEquals(listOf(9, 1), listOf(VerbTense.Present, VerbTense.Imparfait).map(setup::rightIn))
        assertEquals(listOf(true, true, false, true, false), listOf(9 to true, 9 to false, 10 to true, 19 to false, 20 to false).map { (right, started) -> ConjugationChoices.isNew(right, started) })
        repeat(30) { setup.countRight(VerbTense.Present) }
        assertEquals("it stops there", 20, setup.rightIn(VerbTense.Present))
        store.values["right_by_tense"] = "Present=x,Sometime=4,Imparfait=2,"
        assertEquals(listOf(0, 2), listOf(VerbTense.Present, VerbTense.Imparfait).map(setup::rightIn))
    }

    /** Le or la opened with nouns without an end up to 1.2.0, and still does for those who practised then. */
    @Test
    fun leOrLaStartsWithARoundForNewLearnersOnly() {
        val new = MemoryStore()
        GenderSetup(new).settle(practised = false)
        assertEquals(GenderPractice.Round, GenderSetup(new).practice.value)
        val used = MemoryStore()
        GenderSetup(used).settle(practised = true)
        assertEquals(GenderPractice.Infinite, GenderSetup(used).practice.value)
    }

    @Test
    fun leOrLaKeepsTheLastChoice() {
        val store = MemoryStore()
        assertNull(GenderSetup(store).practice.value)
        GenderSetup(store).choose(GenderPractice.Endings)
        assertEquals(GenderPractice.Endings, GenderSetup(store).practice.value)
        // A choice that was made stays when the default is asked for.
        GenderSetup(store).settle(practised = false)
        assertEquals(GenderPractice.Endings, GenderSetup(store).practice.value)
        store.values["practice"] = "Something newer"
        assertNull(GenderSetup(store).practice.value)
        GenderSetup(store).clear()
        assertTrue(store.values.isEmpty())
    }
}
