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
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.smallwords.WordGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What Small words asks, in a round of 10 or until the learner stops ([endless]). [groups] is empty and
 * [typing] is null until they choose, and until then both follow their level.
 */
data class SmallWordsPractice(val groups: Set<WordGroup> = emptySet(), val typing: Boolean? = null, val endless: Boolean = false) {
    fun groupsFor(level: Level): Set<WordGroup> = groups.ifEmpty { WordGroup.startingAt(level) }

    /** Whether the word is typed and not picked. It is from the level where a lesson's gaps can be. */
    fun typesFor(level: Level): Boolean = typing ?: (level >= Lessons.TYPED_GAPS_FROM)
}

/**
 * What the learner last chose to practise in Small words, or null before they have. Like [GenderSetup],
 * it is a preference for one screen, not progress.
 */
class SmallWordsSetup(private val prefs: KeyValueStore) : TrainerSetup {
    private val _practice = MutableStateFlow(read(prefs))
    val practice: StateFlow<SmallWordsPractice?> = _practice.asStateFlow()

    private fun read(prefs: KeyValueStore): SmallWordsPractice? {
        val length = prefs.string(KEY_LENGTH) ?: return null
        // A group of a later version is left out, and with none left the level chooses again.
        val groups = prefs.string(KEY_GROUPS).orEmpty().split(',').mapNotNullTo(LinkedHashSet(), WordGroup::of)
        val typing = when (prefs.string(KEY_TYPING)) {
            ON -> true
            OFF -> false
            else -> null
        }
        return SmallWordsPractice(groups, typing, endless = length == ENDLESS)
    }

    fun choose(practice: SmallWordsPractice): Unit = locked(this) {
        prefs.edit { put(practice) }
        _practice.value = practice
    }

    private fun KeyValueStore.Editor.put(practice: SmallWordsPractice) {
        putString(KEY_GROUPS, WordGroup.entries.filter { it in practice.groups }.joinToString(",") { it.id }.ifEmpty { null })
        putString(KEY_TYPING, practice.typing?.let { if (it) ON else OFF })
        putString(KEY_LENGTH, if (practice.endless) ENDLESS else ROUND)
    }

    fun clear(): Unit = locked(this) {
        prefs.edit { clear() }
        _practice.value = null
    }

    override fun export(): Map<String, String> = TextValues().apply { _practice.value?.let { edit { put(it) } } }.values

    override fun restore(values: Map<String, String>) {
        val practice = read(TextValues(values))
        if (practice == null) clear() else choose(practice)
    }

    private companion object {
        const val KEY_GROUPS = "groups"
        const val KEY_TYPING = "typing"
        const val KEY_LENGTH = "length"
        const val ON = "on"
        const val OFF = "off"
        const val ENDLESS = "Endless"
        const val ROUND = "Round"
    }
}
