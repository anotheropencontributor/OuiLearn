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
import app.ouilearn.data.db.LevelProgress
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.flow.first
import kotlin.concurrent.Volatile

/** The percentage of a level's words to know for the level to be finished. The rest are words not met yet or still in their first steps. */
private const val FINISHED_PERCENT = 98

/** A level that was finished stays so down to this percentage. Only a learner who takes marks back or resets words gets below it. */
private const val STAYS_FINISHED_PERCENT = 50

/**
 * Whether the learner has finished the words of the level: they know nearly all of them, or did before an
 * update or another region added words ([noted], from [Settings.finishedLevels]).
 */
fun LevelProgress.isFinished(noted: Set<Level>): Boolean =
    total > 0 && known * 100 >= total * if (of in noted) STAYS_FINISHED_PERCENT else FINISHED_PERCENT

private val LevelProgress.of: Level get() = Level.valueOf(level)

/**
 * What the page about finished [levels] says: how many of their words are [known], out of [total], and how
 * far each level is ([shares], from 0 to 1, with a finished one at 1). [next] is there when the learner can
 * move up from it, and [at] is their level.
 */
data class FinishedPage(val levels: List<Level>, val known: Int, val total: Int, val shares: Map<Level, Float>, val at: Level, val next: Level?)

/**
 * The levels whose words the learner has finished. Each is told once, on a page over Today, and stays
 * finished from then on ([Settings.finishedLevels]). An easier level they mostly marked as known or ignored is
 * noted without a word: that took them a minute, not months.
 */
class FinishedLevels internal constructor(private val db: OuiDatabase, private val settings: SettingsRepository, private val study: StudyRepository) {
    /** Those told since the app started, also while the device has no room to save that. */
    @Volatile
    private var toldNow = emptySet<Level>()

    /** The levels to tell the learner about now, the easiest first. */
    suspend fun toTell(): List<Level> {
        val now = settings.current()
        val progress = progress(now)
        val finished = progress.filter { it.isFinished(now.finishedLevels) }
        val lost = now.finishedLevels.intersect(progress.levels()) - finished.levels()
        toldNow = toldNow.intersect(finished.levels())
        val (tell, marked) = finished.filter { it.of !in now.finishedLevels && it.of !in toldNow }.partition { it.of == now.startLevel || it.learned > it.marked + it.ignored }
        if (marked.isNotEmpty() || lost.isNotEmpty()) settings.update { it.copy(finishedLevels = it.finishedLevels - lost + marked.levels()) }
        return tell.map { it.of }.sorted()
    }

    suspend fun page(levels: List<Level>): FinishedPage {
        val now = settings.current()
        val progress = progress(now)
        val told = progress.filter { it.of in levels }
        return FinishedPage(
            levels, told.sumOf { it.known }, told.sumOf { it.total },
            shares = progress.associate { it.of to if (it.isFinished(now.finishedLevels) || it.of in levels) 1f else it.known.toFloat() / it.total.coerceAtLeast(1) },
            at = now.startLevel,
            next = if (now.startLevel in levels) study.levelAfter(now) else null,
        )
    }

    /** To call once the page is on screen. */
    suspend fun told(levels: List<Level>) {
        toldNow = toldNow + levels
        settings.update { it.copy(finishedLevels = it.finishedLevels + levels) }
    }

    private suspend fun progress(now: Settings): List<LevelProgress> = db.cards().observeLevelProgress(StudyScope(now)).first()

    private fun List<LevelProgress>.levels(): Set<Level> = mapTo(LinkedHashSet()) { it.of }
}
