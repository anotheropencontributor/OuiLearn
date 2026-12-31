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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What Le or la can ask: nouns until the learner stops, a round of 20 nouns, or the endings themselves. */
enum class GenderPractice {
    Infinite,
    Round,
    Endings,
    ;

    companion object {
        /** Before any choice: a round for a new learner, and what Le or la opened with until then for one who has [practised]. */
        fun default(practised: Boolean): GenderPractice = if (practised) Infinite else Round
    }
}

/**
 * What the learner last chose to practise in Le or la, or null before they have. Like [ConjugationSetup],
 * it is a preference for one screen, not progress.
 */
class GenderSetup(private val prefs: KeyValueStore) : TrainerSetup {
    private val _practice = MutableStateFlow(named(prefs.string(KEY_PRACTICE)))
    val practice: StateFlow<GenderPractice?> = _practice.asStateFlow()

    fun choose(practice: GenderPractice): Unit = locked(this) {
        prefs.edit { putString(KEY_PRACTICE, practice.name) }
        _practice.value = practice
    }

    /** Keeps the default as the choice of a learner who hasn't made one. */
    fun settle(practised: Boolean) {
        if (_practice.value == null) choose(GenderPractice.default(practised))
    }

    fun clear(): Unit = locked(this) {
        prefs.edit { clear() }
        _practice.value = null
    }

    override fun export(): Map<String, String> = _practice.value?.let { mapOf(KEY_PRACTICE to it.name) }.orEmpty()

    override fun restore(values: Map<String, String>) {
        val practice = named(values[KEY_PRACTICE])
        if (practice == null) clear() else choose(practice)
    }

    private fun named(name: String?): GenderPractice? = GenderPractice.entries.firstOrNull { it.name == name }

    private companion object {
        const val KEY_PRACTICE = "practice"
    }
}
