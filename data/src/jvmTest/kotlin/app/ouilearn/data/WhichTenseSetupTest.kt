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
import app.ouilearn.core.whichtense.TenseGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhichTenseSetupTest {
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
    fun theChoiceIsKept() {
        val store = MemoryStore()
        val setup = WhichTenseSetup(store)
        assertNull(setup.practice.value)
        val chosen = WhichTensePractice(setOf(TenseGroup.Si, TenseGroup.Depuis), TenseAnswering.ChooseThenType, endless = true)
        setup.choose(chosen)
        assertEquals(mapOf("groups" to "depuis,si", "answering" to "choose_then_type", "length" to "Endless"), store.values)
        assertEquals(chosen, WhichTenseSetup(store).practice.value)
        setup.clear()
        assertNull(WhichTenseSetup(store).practice.value)
    }

    @Test
    fun whatIsLeftAloneFollowsTheLevel() {
        val kept = WhichTensePractice(endless = true)
        assertEquals(TenseGroup.startingAt(Level.B2), kept.groupsFor(Level.B2))
        assertEquals(listOf("choose", "choose", "choose_then_type", "choose_then_type", "type", "type"), Level.entries.map { kept.answeringFor(it).stored })
        assertEquals(listOf(false, true), listOf(9, 10).map { kept.types(TenseGroup.Si, Level.B1, it) })
        assertEquals(false, kept.types(TenseGroup.Si, Level.A2, 20))
        assertEquals(true, kept.types(TenseGroup.Si, Level.C1, 0))
        assertEquals(false, kept.types(TenseGroup.SubjonctifInfinitif, Level.C1, 20))
        assertEquals(true, kept.copy(answering = TenseAnswering.Type).types(TenseGroup.SubjonctifInfinitif, Level.A1, 0))
    }

    @Test
    fun onlyTheLastAnswersCount() {
        val store = MemoryStore()
        val setup = WhichTenseSetup(store)
        repeat(12) { setup.answered(TenseGroup.Si, right = false) }
        repeat(15) { setup.answered(TenseGroup.Si, right = true) }
        repeat(3) { setup.answered(TenseGroup.Depuis, right = it == 0) }
        assertEquals("depuis=100,si=00000111111111111111", store.values["answers"])
        assertEquals(listOf(15, 1, 0), listOf(TenseGroup.Si, TenseGroup.Depuis, TenseGroup.QuandFutur).map(setup::rightIn))
        assertEquals(mapOf(TenseGroup.Si to 0.0, TenseGroup.Depuis to 2 / 3.0), setup.misses())
        assertEquals(setup.answers.value, WhichTenseSetup(store).answers.value)
        assertNull("answers alone aren't a choice", WhichTenseSetup(store).practice.value)
    }

    @Test
    fun aContrastOfALaterVersionIsLeftOut() {
        val store = MemoryStore()
        store.values += mapOf("length" to "Round", "groups" to "later-group,si")
        assertEquals(WhichTensePractice(setOf(TenseGroup.Si)), WhichTenseSetup(store).practice.value)
        store.values["groups"] = "later-group"
        assertEquals(WhichTensePractice(), WhichTenseSetup(store).practice.value)
    }
}
