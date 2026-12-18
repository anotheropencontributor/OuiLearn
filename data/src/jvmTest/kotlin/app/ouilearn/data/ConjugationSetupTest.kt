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
}
