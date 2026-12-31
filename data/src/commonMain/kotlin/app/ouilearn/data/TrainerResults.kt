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

import app.ouilearn.core.phrases.PhraseKind

/** The trainers that show how their last round went. The names are in settings and backups, so they never change. */
enum class Trainer {
    Conjugation,
    Gender,
    SmallWords,
    Expressions,
    Constructions,
    LinkingWords,
    Mistakes,
    WhichTense,
    ;

    companion object {
        fun of(kind: PhraseKind): Trainer = when (kind) {
            PhraseKind.Expressions -> Expressions
            PhraseKind.Constructions -> Constructions
            PhraseKind.LinkingWords -> LinkingWords
        }
    }
}

/** How a trainer's last round went: [right] out of [asked] on the first try, on [day] (a study day as an epoch day). */
data class TrainerResult(val right: Int, val asked: Int, val day: Long)

/** « Conjugation=8/10@20444;Gender=17/20@20440 ». What this version can't read is left out. */
internal object TrainerResults {
    fun encode(results: Map<Trainer, TrainerResult>): String =
        results.entries.sortedBy { it.key }.joinToString(";") { (trainer, r) -> "${trainer.name}=${r.right}/${r.asked}@${r.day}" }

    fun decode(stored: String): Map<Trainer, TrainerResult> = stored.split(';').mapNotNull { part ->
        val found = SHAPE.matchEntire(part.trim())?.groupValues ?: return@mapNotNull null
        val trainer = Trainer.entries.firstOrNull { it.name == found[1] } ?: return@mapNotNull null
        val right = found[2].toIntOrNull() ?: return@mapNotNull null
        val asked = found[3].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        val day = found[4].toLongOrNull()?.takeIf { it <= LAST_DAY } ?: return@mapNotNull null
        trainer to TrainerResult(right.coerceAtMost(asked), asked, day)
    }.toMap()

    private val SHAPE = Regex("(\\w+)=(\\d+)/(\\d+)@(\\d+)")

    /** The end of the year 9999, past which a date can't be written. */
    private const val LAST_DAY = 2_932_896L
}
