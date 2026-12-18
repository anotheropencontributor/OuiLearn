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
import app.ouilearn.core.phrases.PhraseDrill
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How the learner last set up one phrase trainer. Until they tick or untick a level
 * ([levelsPicked]), the levels follow theirs: see [levelsFor]. [typeGaps] false means a gap is
 * filled by picking from four.
 */
data class PhraseChoices(
    val exercises: Set<PhraseExercise>,
    val typeGaps: Boolean = false,
    val levels: Set<Level> = emptySet(),
    val levelsPicked: Boolean = false,
    val roundSize: Int = PhraseDrill.ROUND_SIZES.first(),
    val exercisesPicked: Boolean = false,
    val typeGapsPicked: Boolean = false,
) {
    fun levelsFor(level: Level, available: Set<Level>): Set<Level> =
        if (levelsPicked && levels.isNotEmpty()) levels else PhraseDrill.defaultLevels(level, available)

    /**
     * The choices as they apply to a learner at [level]: what they ticked themselves, and the
     * defaults for their level for what they left alone, so those follow them as they move up.
     */
    fun forLevel(kind: PhraseKind, level: Level): PhraseChoices = copy(
        exercises = if (exercisesPicked) exercises else exercisesFor(kind, level),
        typeGaps = if (typeGapsPicked) typeGaps else typeGapsFor(level),
    )

    companion object {
        /** The questions [kind] can ask: what it does is only asked about linking words. */
        fun exercisesFor(kind: PhraseKind): Set<PhraseExercise> =
            if (kind == PhraseKind.LinkingWords) PhraseExercise.entries.toSet() else PhraseExercise.entries.toSet() - PhraseExercise.Function

        /**
         * The questions ticked at first. From B2 on, « what it does » is left off: by then the
         * learner knows what a linking word does, and a gap asks the same thing in a sentence.
         */
        fun exercisesFor(kind: PhraseKind, level: Level): Set<PhraseExercise> =
            if (level >= Level.B2) exercisesFor(kind) - PhraseExercise.Function else exercisesFor(kind)

        /** Gaps are typed from B2, where the point is to produce the phrase, not recognise it. */
        fun typeGapsFor(level: Level): Boolean = level >= Level.B2

        fun defaults(kind: PhraseKind) = PhraseChoices(exercises = exercisesFor(kind))
    }
}

/**
 * The choices on the three phrase trainers' setup screens, kept on the device so the next round
 * starts the same way. Like [ConjugationSetup], they are preferences for a screen, not progress, so
 * backups leave them out. Keys start with the trainer's name; enum names are stored, and one this
 * version doesn't know falls back to the default.
 */
class PhraseSetup(private val prefs: KeyValueStore) {
    private val _choices = MutableStateFlow(PhraseKind.entries.associateWith { read(it) })
    val choices: StateFlow<Map<PhraseKind, PhraseChoices>> = _choices.asStateFlow()

    fun choices(kind: PhraseKind): PhraseChoices = _choices.value[kind] ?: PhraseChoices.defaults(kind)

    fun update(kind: PhraseKind, change: (PhraseChoices) -> PhraseChoices): Unit = locked(this) {
        val allowed = PhraseChoices.exercisesFor(kind)
        val next = change(choices(kind)).let { c ->
            c.copy(
                exercises = (c.exercises intersect allowed).ifEmpty { allowed },
                roundSize = c.roundSize.takeIf { it in PhraseDrill.ROUND_SIZES } ?: PhraseDrill.ROUND_SIZES.first(),
            )
        }
        val p = kind.name
        prefs.edit {
            putStringSet(p + KEY_EXERCISES, next.exercises.map { it.name }.toSet())
            putBoolean(p + KEY_TYPE_GAPS, next.typeGaps)
            putStringSet(p + KEY_LEVELS, next.levels.map { it.name }.toSet())
            putBoolean(p + KEY_LEVELS_PICKED, next.levelsPicked)
            putString(p + KEY_ROUND, next.roundSize.toString())
            putBoolean(p + KEY_EXERCISES_PICKED, next.exercisesPicked)
            putBoolean(p + KEY_TYPE_GAPS_PICKED, next.typeGapsPicked)
        }
        _choices.value = _choices.value + (kind to next)
    }

    fun clear(): Unit = locked(this) {
        prefs.edit { clear() }
        _choices.value = PhraseKind.entries.associateWith { PhraseChoices.defaults(it) }
    }

    private fun read(kind: PhraseKind): PhraseChoices {
        val defaults = PhraseChoices.defaults(kind)
        val p = kind.name
        val exercises = prefs.stringSet(p + KEY_EXERCISES)
            ?.mapNotNull { name -> PhraseExercise.entries.firstOrNull { it.name == name } }
            ?.toSet()
            ?.intersect(defaults.exercises)
            ?.takeIf { it.isNotEmpty() }
        val levels = prefs.stringSet(p + KEY_LEVELS)
            ?.mapNotNull { name -> Level.entries.firstOrNull { it.name == name } }
            ?.toSet()
            .orEmpty()
        return PhraseChoices(
            exercises = exercises ?: defaults.exercises,
            typeGaps = prefs.boolean(p + KEY_TYPE_GAPS, defaults.typeGaps),
            levels = levels,
            levelsPicked = prefs.boolean(p + KEY_LEVELS_PICKED, false) && levels.isNotEmpty(),
            roundSize = prefs.string(p + KEY_ROUND)?.toIntOrNull()?.takeIf { it in PhraseDrill.ROUND_SIZES } ?: defaults.roundSize,
            // Before these flags, every choice was saved at once, so a saved value only counts as
            // the learner's own when it differs from what was then the default for everyone.
            exercisesPicked = prefs.boolean(p + KEY_EXERCISES_PICKED, exercises != null && exercises != defaults.exercises),
            typeGapsPicked = prefs.boolean(p + KEY_TYPE_GAPS_PICKED, prefs.boolean(p + KEY_TYPE_GAPS, false)),
        )
    }

    private companion object {
        const val KEY_EXERCISES = "_exercises"
        const val KEY_TYPE_GAPS = "_type_gaps"
        const val KEY_LEVELS = "_levels"
        const val KEY_LEVELS_PICKED = "_levels_picked"
        const val KEY_ROUND = "_round"
        const val KEY_EXERCISES_PICKED = "_exercises_picked"
        const val KEY_TYPE_GAPS_PICKED = "_type_gaps_picked"
    }
}
