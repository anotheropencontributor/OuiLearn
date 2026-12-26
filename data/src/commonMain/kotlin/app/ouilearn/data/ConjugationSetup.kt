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

import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.text.VerbTense
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How the learner last set up Conjugation practice: [typing] false means flip cards. Until they tick
 * or untick a tense ([tensesPicked]), the tenses follow their level: see [tensesFor]. [commonVerbs]
 * is null until the learner turns common verbs first on or off themselves; until then it also follows
 * their level (see [commonVerbsFirst]). [length] is how many questions a round has, [KEEP_GOING] for
 * one without an end, and null until the first round (see [lengthFor]).
 */
data class ConjugationChoices(
    val mode: ConjugationMode = ConjugationMode.Conjugate,
    val direction: TranslationDirection = TranslationDirection.ToEnglish,
    val typing: Boolean = true,
    val tenses: Set<VerbTense> = ConjugationDrill.DEFAULT_TENSES,
    val tensesPicked: Boolean = false,
    val commonVerbs: Boolean? = null,
    val length: Int? = null,
) {
    /** [beginning] is as in [beginsVerbs]. */
    fun tensesFor(level: Level, beginning: Boolean): Set<VerbTense> = if (tensesPicked) tenses else ConjugationDrill.defaultTenses(level, beginning)

    /** Whether common verbs come first for a learner at [level]: their own choice, or on up to B1. */
    fun commonVerbsFirst(level: Level): Boolean = commonVerbs ?: (level <= ConjugationDrill.COMMON_BY_DEFAULT_UP_TO)

    /**
     * How many questions to ask. Practice had no end before rounds had a length, and stays that way
     * for anyone who had [practised] then, until they choose.
     */
    fun lengthFor(practised: Boolean): Int = length ?: if (practised) KEEP_GOING else LENGTHS.first()

    companion object {
        const val KEEP_GOING = 0
        val LENGTHS = listOf(10, 20, KEEP_GOING)

        /**
         * Whether the learner has yet to meet the forms of a verb: the lesson on the present isn't among those
         * [done], and fewer than [SOME_ROUNDS] answers here were [right].
         */
        fun beginsVerbs(lessons: List<Lesson>, done: Set<String>, right: Int): Boolean =
            right < SOME_ROUNDS && Lessons.teaching(VerbTense.Present, lessons)?.let { it.id !in done } == true

        private const val SOME_ROUNDS = 30
    }
}

/**
 * The choices on the Conjugation practice screen, kept on the device so the next session starts the
 * same way. They are preferences for one screen, not progress, so backups leave them out. Stored by
 * enum name; a name this version doesn't know falls back to the default.
 */
class ConjugationSetup(private val prefs: KeyValueStore) {
    private val _choices = MutableStateFlow(read())
    val choices: StateFlow<ConjugationChoices> = _choices.asStateFlow()

    fun update(change: (ConjugationChoices) -> ConjugationChoices): Unit = locked(this) {
        val next = change(_choices.value).let { if (it.tenses.isEmpty()) it.copy(tenses = ConjugationDrill.DEFAULT_TENSES) else it }
        prefs.edit {
            putString(KEY_MODE, next.mode.name)
            putString(KEY_DIRECTION, next.direction.name)
            putBoolean(KEY_TYPING, next.typing)
            putStringSet(KEY_TENSES, next.tenses.map { it.name }.toSet())
            putBoolean(KEY_TENSES_PICKED, next.tensesPicked)
            when (next.commonVerbs) {
                null -> remove(KEY_COMMON_VERBS)
                else -> putString(KEY_COMMON_VERBS, if (next.commonVerbs) ON else OFF)
            }
            putString(KEY_LENGTH, next.length?.toString())
        }
        _choices.value = next
    }

    /** Whether the learner has ever set anything up here, or started a round. */
    val isTouched: Boolean get() = prefs.string(KEY_MODE) != null

    fun clear(): Unit = locked(this) {
        prefs.edit { clear() }
        _choices.value = ConjugationChoices()
    }

    private fun read(): ConjugationChoices {
        val defaults = ConjugationChoices()
        val tenses = prefs.stringSet(KEY_TENSES)
            ?.mapNotNull { name -> VerbTense.entries.firstOrNull { it.name == name } }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
        return ConjugationChoices(
            mode = ConjugationMode.entries.firstOrNull { it.name == prefs.string(KEY_MODE) } ?: defaults.mode,
            direction = TranslationDirection.entries.firstOrNull { it.name == prefs.string(KEY_DIRECTION) } ?: defaults.direction,
            typing = prefs.boolean(KEY_TYPING, defaults.typing),
            tenses = tenses ?: defaults.tenses,
            // Before levels set the tenses, a set other than the old default could only be the learner's own.
            tensesPicked = prefs.boolean(KEY_TENSES_PICKED, tenses != null && tenses != ConjugationDrill.DEFAULT_TENSES),
            commonVerbs = when (prefs.string(KEY_COMMON_VERBS)) {
                ON -> true
                OFF -> false
                else -> null
            },
            length = prefs.string(KEY_LENGTH)?.toIntOrNull()?.takeIf { it in ConjugationChoices.LENGTHS },
        )
    }

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_DIRECTION = "direction"
        const val KEY_TYPING = "typing"
        const val KEY_TENSES = "tenses"
        const val KEY_TENSES_PICKED = "tenses_picked"
        const val KEY_COMMON_VERBS = "common_verbs"
        const val KEY_LENGTH = "length"
        const val ON = "on"
        const val OFF = "off"
    }
}
