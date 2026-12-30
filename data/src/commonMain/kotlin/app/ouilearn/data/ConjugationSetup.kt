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
 * Whether new forms are chosen before they are typed. [Beginner] is for someone who started here as a new
 * learner and hasn't picked: they choose up to A2, and type from B1. [stored] is never changed.
 */
enum class Choosing(internal val stored: String) { On("on"), Off("off"), Beginner("beginner") }

/**
 * How the learner last set up Conjugation practice: [typing] false means flip cards. Until they tick
 * or untick a tense ([tensesPicked]), the tenses follow their level: see [tensesFor]. [commonVerbs]
 * is null until the learner turns common verbs first on or off themselves; until then it also follows
 * their level (see [commonVerbsFirst]). [length] is how many questions a round has, [KEEP_GOING] for
 * one without an end, and null until the first round (see [lengthFor]). [choosing] is whether new forms
 * are chosen from three before they are typed, and null until then too (see [choosesFirst]).
 */
data class ConjugationChoices(
    val mode: ConjugationMode = ConjugationMode.Conjugate,
    val direction: TranslationDirection = TranslationDirection.ToEnglish,
    val typing: Boolean = true,
    val tenses: Set<VerbTense> = ConjugationDrill.DEFAULT_TENSES,
    val tensesPicked: Boolean = false,
    val commonVerbs: Boolean? = null,
    val length: Int? = null,
    val choosing: Choosing? = null,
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

    /** [choosing] before it is saved: anyone who had [practised] before it existed goes on typing. */
    fun choosingFor(practised: Boolean): Choosing = choosing ?: if (practised) Choosing.Off else Choosing.Beginner

    /** Whether a new form is chosen from three before it is typed, for a learner at [level]. */
    fun choosesFirst(practised: Boolean, level: Level): Boolean = typing && when (choosingFor(practised)) {
        Choosing.On -> true
        Choosing.Off -> false
        Choosing.Beginner -> level <= CHOOSING_BY_DEFAULT_UP_TO
    }

    companion object {
        val CHOOSING_BY_DEFAULT_UP_TO = Level.A2

        /**
         * Whether a form is still new enough to choose rather than type, after so many answers [right] in its
         * tense. First every form of the tense is, then only those of verbs the learner hasn't [started] a card of.
         */
        fun isNew(right: Int, started: Boolean): Boolean = right < TENSE_IS_NEW || right < MOST_COUNTED && !started

        /** One round's worth of right answers. */
        private const val TENSE_IS_NEW = 10

        /** Two rounds' worth. Nothing is counted after that. */
        internal const val MOST_COUNTED = 20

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
 * same way. They are preferences for one screen, not progress. Stored by enum name; a name this
 * version doesn't know falls back to the default.
 */
class ConjugationSetup(private val prefs: KeyValueStore) : TrainerSetup {
    private val _choices = MutableStateFlow(read(prefs))
    val choices: StateFlow<ConjugationChoices> = _choices.asStateFlow()

    fun update(change: (ConjugationChoices) -> ConjugationChoices): Unit = locked(this) {
        val next = change(_choices.value).let { if (it.tenses.isEmpty()) it.copy(tenses = ConjugationDrill.DEFAULT_TENSES) else it }
        prefs.edit { put(next) }
        _choices.value = next
    }

    private fun KeyValueStore.Editor.put(choices: ConjugationChoices) {
        putString(KEY_MODE, choices.mode.name)
        putString(KEY_DIRECTION, choices.direction.name)
        putBoolean(KEY_TYPING, choices.typing)
        putStringSet(KEY_TENSES, choices.tenses.map { it.name }.toSet())
        putBoolean(KEY_TENSES_PICKED, choices.tensesPicked)
        putString(KEY_COMMON_VERBS, choices.commonVerbs?.let { if (it) ON else OFF })
        putString(KEY_LENGTH, choices.length?.toString())
        putString(KEY_CHOOSING, choices.choosing?.stored)
    }

    /**
     * How many French answers in [tense] were right on the first try since the learner began with choosing, up to
     * [ConjugationChoices.MOST_COUNTED]. It only says when to stop helping, and nothing about what they know.
     */
    fun rightIn(tense: VerbTense): Int = locked(this) { counted()[tense.name] ?: 0 }

    fun countRight(tense: VerbTense): Unit = locked(this) {
        val all = counted()
        val right = all[tense.name] ?: 0
        if (right >= ConjugationChoices.MOST_COUNTED) return@locked
        prefs.edit { putCounted(all + (tense.name to right + 1)) }
    }

    private fun KeyValueStore.Editor.putCounted(counted: Map<String, Int>) =
        putString(KEY_RIGHT, counted.entries.joinToString(",") { "${it.key}=${it.value}" }.ifEmpty { null })

    private fun counted(prefs: KeyValueStore = this.prefs): Map<String, Int> = prefs.string(KEY_RIGHT).orEmpty().split(',').mapNotNull { one ->
        one.substringAfter('=', "").toIntOrNull()?.let { one.substringBefore('=') to it }
    }.toMap()

    /** Whether the learner has ever set anything up here, or started a round. */
    val isTouched: Boolean get() = prefs.string(KEY_MODE) != null

    fun clear(): Unit = locked(this) {
        prefs.edit { clear() }
        _choices.value = ConjugationChoices()
    }

    override fun export(): Map<String, String> = locked(this) {
        TextValues().apply {
            edit {
                if (isTouched) put(_choices.value)
                putCounted(counted())
            }
        }.values
    }

    override fun restore(values: Map<String, String>): Unit = locked(this) {
        val backup = TextValues(values)
        val next = if (backup.string(KEY_MODE) == null) null else read(backup)
        val right = counted(backup).filterKeys { name -> VerbTense.entries.any { it.name == name } }.mapValues { it.value.coerceIn(0, ConjugationChoices.MOST_COUNTED) }
        prefs.edit {
            clear()
            if (next != null) put(next)
            putCounted(right)
        }
        _choices.value = next ?: ConjugationChoices()
    }

    private fun read(prefs: KeyValueStore): ConjugationChoices {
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
            // With none that this version knows, as from a later one, they follow the level again.
            tensesPicked = tenses != null && prefs.boolean(KEY_TENSES_PICKED, tenses != ConjugationDrill.DEFAULT_TENSES),
            commonVerbs = when (prefs.string(KEY_COMMON_VERBS)) {
                ON -> true
                OFF -> false
                else -> null
            },
            length = prefs.string(KEY_LENGTH)?.toIntOrNull()?.takeIf { it in ConjugationChoices.LENGTHS },
            choosing = prefs.string(KEY_CHOOSING)?.let { stored -> Choosing.entries.firstOrNull { it.stored == stored } },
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
        const val KEY_CHOOSING = "choosing"
        const val KEY_RIGHT = "right_by_tense"
        const val ON = "on"
        const val OFF = "off"
    }
}
