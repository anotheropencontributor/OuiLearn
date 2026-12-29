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

import app.ouilearn.core.progress.IdTable

/**
 * The last words sorted on the easier-words screen, kept on disk so Undo still works after the
 * screen is closed and opened again. Only the entry and the choice are stored: every sorted word
 * was untouched before, so undoing means putting its cards back to new.
 */
class TriageHistory(private val prefs: KeyValueStore) : RenamesIds {

    fun all(): List<Pair<String, Sort>> =
        prefs.string(KEY).orEmpty().lines().mapNotNull { line ->
            val (id, choice) = line.split('\t').takeIf { it.size == 2 } ?: return@mapNotNull null
            val sort = Sort.entries.firstOrNull { it.name == choice } ?: return@mapNotNull null
            id to sort
        }

    fun push(entryId: String, sort: Sort): Unit = locked(this) { save((all() + (entryId to sort)).takeLast(MAX)) }

    fun pushAll(entryIds: Collection<String>, sort: Sort): Unit = locked(this) {
        if (entryIds.isEmpty()) return@locked
        save((all() + entryIds.map { it to sort }).takeLast(MAX))
    }

    fun remove(entryIds: Collection<String>, sort: Sort): Unit = locked(this) {
        if (entryIds.isEmpty()) return@locked
        val drop = entryIds.toSet()
        save(all().filterNot { (id, s) -> s == sort && id in drop })
    }

    fun pop(): Pair<String, Sort>? = locked(this) {
        val items = all()
        val last = items.lastOrNull() ?: return@locked null
        save(items.dropLast(1))
        last
    }

    fun clear(): Unit = locked(this) { prefs.edit { remove(KEY) } }

    /** Files sorted words under the current IDs of renamed entries, so Undo finds their cards. */
    override fun rename(table: IdTable): Unit = locked(this) {
        val items = all()
        if (items.any { table.isOld(it.first) }) save(items.map { (id, sort) -> table.current(id) to sort })
    }

    /**
     * Files [half], which has the second phrase of the card [of] since an update and the same mark, just
     * before it, so undoing goes on from one to the other.
     */
    fun addHalf(of: Set<String>, half: String): Unit = locked(this) {
        val items = all()
        val at = items.indexOfLast { it.first in of }
        if (at < 0 || items.any { it.first == half }) return@locked
        save((items.take(at) + (half to items[at].second) + items.drop(at)).takeLast(MAX))
    }

    private fun save(items: List<Pair<String, Sort>>) =
        prefs.edit { putString(KEY, items.joinToString("\n") { "${it.first}\t${it.second.name}" }) }

    companion object {
        private const val KEY = "history"
        private const val MAX = 50
    }
}
