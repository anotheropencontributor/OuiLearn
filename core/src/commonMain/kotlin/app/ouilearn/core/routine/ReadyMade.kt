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

package app.ouilearn.core.routine

import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.VerbTense

/** Routines to start from, each named by what it holds. All of them keep the flashcards every day. */
enum class ReadyMade {
    Verbs,
    Texts,
    GenderAndTopic,
    ExpressionsAndLinking,
    SmallWords,
    ;

    /** The steps for a learner at [level], under the [name] it has in their language. */
    fun routine(level: Level, name: String): Routine {
        val practice = when (this) {
            // At A1 most of the tenses are still to come.
            Verbs -> listOf(RoutineItem(RoutineKind.Conjugation, 10, of = VerbTense.Present.name.takeIf { level == Level.A1 }))
            Texts -> listOf(RoutineItem(RoutineKind.Readings, 1, days = setOf(1, 3)), RoutineItem(RoutineKind.Culture, 1, days = setOf(5)))
            GenderAndTopic -> listOf(RoutineItem(RoutineKind.LeOuLa, 10), RoutineItem(RoutineKind.Topic, 10, of = topic(level)))
            ExpressionsAndLinking -> listOf(
                RoutineItem(RoutineKind.Expressions, 10, days = setOf(2, 4)),
                RoutineItem(RoutineKind.LinkingWords, 10, days = setOf(6)),
            )
            SmallWords -> listOf(RoutineItem(RoutineKind.SmallWords, 10, days = setOf(1, 3, 5)))
        }
        return Routine(name = name, items = Routine.DEFAULT_ITEMS + practice)
    }

    companion object {
        fun of(level: Level): List<ReadyMade> = listOf(Verbs, Texts, if (level < Level.B2) GenderAndTopic else ExpressionsAndLinking, SmallWords)

        /** An everyday topic with many words of [level]. */
        private fun topic(level: Level) = when (level) {
            Level.A1 -> "daily"
            Level.A2 -> "food"
            else -> "health"
        }
    }
}
