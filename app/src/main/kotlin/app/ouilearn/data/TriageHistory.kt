/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.content.Context
import app.ouilearn.core.progress.IdTable
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag

/** How a word was sorted on the easier-words screen. */
enum class Sort { Learn, Unsure, Familiar, Ignore }

/**
 * The last words sorted on the easier-words screen, kept on disk so Undo still works after the
 * screen is closed and opened again. Only the entry and the choice are stored: every sorted word
 * was untouched before, so undoing means putting its cards back to new.
 */
class TriageHistory(context: Context) {
    private val prefs = context.getSharedPreferences("triage", Context.MODE_PRIVATE)

    fun all(): List<Pair<String, Sort>> =
        prefs.getString(KEY, null).orEmpty().lines().mapNotNull { line ->
            val (id, choice) = line.split('\t').takeIf { it.size == 2 } ?: return@mapNotNull null
            val sort = Sort.entries.firstOrNull { it.name == choice } ?: return@mapNotNull null
            id to sort
        }

    @Synchronized
    fun push(entryId: String, sort: Sort) = save((all() + (entryId to sort)).takeLast(MAX))

    @Synchronized
    fun pushAll(entryIds: Collection<String>, sort: Sort) {
        if (entryIds.isEmpty()) return
        save((all() + entryIds.map { it to sort }).takeLast(MAX))
    }

    @Synchronized
    fun remove(entryIds: Collection<String>, sort: Sort) {
        if (entryIds.isEmpty()) return
        val drop = entryIds.toSet()
        save(all().filterNot { (id, s) -> s == sort && id in drop })
    }

    @Synchronized
    fun pop(): Pair<String, Sort>? {
        val items = all()
        val last = items.lastOrNull() ?: return null
        save(items.dropLast(1))
        return last
    }

    @Synchronized
    fun clear() = prefs.edit().remove(KEY).apply()

    /** Files sorted words under the current IDs of renamed entries, so Undo finds their cards. */
    @Synchronized
    fun rename(table: IdTable) {
        val items = all()
        if (items.any { table.isOld(it.first) }) save(items.map { (id, sort) -> table.current(id) to sort })
    }

    private fun save(items: List<Pair<String, Sort>>) =
        prefs.edit().putString(KEY, items.joinToString("\n") { "${it.first}\t${it.second.name}" }).apply()

    companion object {
        private const val KEY = "history"
        private const val MAX = 50

        /** True while the cards still look exactly as sorting left them, so undoing loses nothing. */
        fun canUndo(cards: List<CardEntity>, sort: Sort): Boolean = cards.isNotEmpty() && cards.all { card ->
            card.reps == 0 && when (sort) {
                Sort.Learn -> card.flag == Flag.None && card.priority > 0
                Sort.Unsure -> card.flag == Flag.Shaky
                Sort.Familiar -> card.flag == Flag.Mastered
                Sort.Ignore -> card.flag == Flag.Ignored
            }
        }
    }
}
