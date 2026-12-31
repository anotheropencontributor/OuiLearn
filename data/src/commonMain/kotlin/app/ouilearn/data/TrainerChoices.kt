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

/** What the learner chose in one trainer, which goes into backups as text under the keys it is kept by. */
interface TrainerSetup {
    /** The choices as a backup has them. Empty when the learner has never set the trainer up. */
    fun export(): Map<String, String>

    /** Takes the choices of a backup in place of those here. A value this version doesn't know goes to its default. */
    fun restore(values: Map<String, String>)
}

/** The choices of every trainer for backups, by the name of the store that keeps them (docs/DATA.md). */
class TrainerChoices(private val setups: Map<String, TrainerSetup>) {
    fun export(): Map<String, Map<String, String>> = setups.mapValues { it.value.export() }.filterValues { it.isNotEmpty() }

    /** A trainer that isn't in [choices] was never set up there. A backup from before 2.3.0 has no choices (null), and those here stay. */
    fun restore(choices: Map<String, Map<String, String>>?) {
        if (choices == null) return
        setups.forEach { (name, setup) -> setup.restore(choices[name].orEmpty()) }
    }
}

/**
 * The values of a [KeyValueStore] as text, the form they have in a backup: `true` or `false`, and sets with
 * commas between their members, like settings. A setup reads and writes it like the store on the device, so
 * what comes from a backup is checked in the same way.
 */
internal class TextValues(values: Map<String, String> = emptyMap()) : KeyValueStore {
    private val kept = LinkedHashMap(values)
    val values: Map<String, String> get() = kept

    override fun string(key: String): String? = kept[key]

    override fun boolean(key: String, default: Boolean): Boolean = kept[key]?.toBooleanStrictOrNull() ?: default

    override fun stringSet(key: String): Set<String>? = kept[key]?.split(',')?.map { it.trim() }?.filterTo(LinkedHashSet()) { it.isNotEmpty() }

    override fun edit(change: KeyValueStore.Editor.() -> Unit) = object : KeyValueStore.Editor {
        override fun putString(key: String, value: String?) {
            if (value == null) kept.remove(key) else kept[key] = value
        }

        override fun putBoolean(key: String, value: Boolean) {
            kept[key] = value.toString()
        }

        override fun putStringSet(key: String, value: Set<String>) {
            kept[key] = value.joinToString(",")
        }

        override fun remove(key: String) {
            kept.remove(key)
        }

        override fun clear() = kept.clear()
    }.change()
}
