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
import app.ouilearn.core.smallwords.WordGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmallWordsSetupTest {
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
        val setup = SmallWordsSetup(store)
        assertNull(setup.practice.value)
        val chosen = SmallWordsPractice(setOf(WordGroup.YEn, WordGroup.DuDe), typing = false, endless = true)
        setup.choose(chosen)
        assertEquals(mapOf("groups" to "du-de,y-en", "typing" to "off", "length" to "Endless"), store.values)
        assertEquals(chosen, SmallWordsSetup(store).practice.value)
        setup.clear()
        assertNull(SmallWordsSetup(store).practice.value)
    }

    @Test
    fun whatIsLeftAloneFollowsTheLevel() {
        val store = MemoryStore()
        SmallWordsSetup(store).choose(SmallWordsPractice(endless = true))
        val kept = SmallWordsSetup(store).practice.value!!
        assertEquals(WordGroup.startingAt(Level.A1), kept.groupsFor(Level.A1))
        assertEquals(WordGroup.startingAt(Level.B2), kept.groupsFor(Level.B2))
        assertEquals(listOf(false, false, true, true, true, true), Level.entries.map(kept::typesFor))
        assertEquals(setOf(WordGroup.Quel), kept.copy(groups = setOf(WordGroup.Quel)).groupsFor(Level.C1))
        assertEquals(false, kept.copy(typing = false).typesFor(Level.C1))
        assertEquals(true, kept.copy(typing = true).typesFor(Level.A1))
    }

    @Test
    fun aGroupOfALaterVersionIsLeftOut() {
        val store = MemoryStore()
        store.values += mapOf("length" to "Round", "groups" to "later-group,quel")
        assertEquals(SmallWordsPractice(setOf(WordGroup.Quel)), SmallWordsSetup(store).practice.value)
        store.values["groups"] = "later-group"
        assertEquals(SmallWordsPractice(), SmallWordsSetup(store).practice.value)
    }
}
