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

package app.ouilearn.data.rescue

/**
 * How much of a table was read: [lost] rows are known to be missing, and [cut] texts lack a part. With
 * [unsure] there may be more, since what would tell how many rows there were is damaged too.
 */
internal class Reach(
    val lost: Int,
    val cut: Int,
    val unsure: Boolean,
    /** Whether a row was read that the whole index of its table doesn't have, so that one of the two is from earlier. */
    val isOlder: Boolean,
) {
    val isWhole: Boolean get() = lost == 0 && cut == 0 && !unsure
}

/**
 * The tables of the damaged database in [pages], as far as each can be read.
 *
 * SQLite notes in the first pages where every table and index begins. A table is followed from there. Where
 * a page on the way is damaged, the pages below it still say by their rows whose they are, and an index,
 * which names every row of its table, says whether they are the right ones and what is missing.
 */
internal class DamagedDatabase(private val pages: Pages) {
    private val trees = Trees(pages)
    private val places: List<Place>
    private val roots: Map<String, Int?>
    private val reached: Map<String, Tree?>
    private val strays: List<Int> by lazy { trees.strays() }

    /** The strays of each table that lacks some of its pages, worked out once for all of them. */
    private val homes: Map<String, List<Int>> by lazy { findHomes() }

    /** Whether all of what SQLite notes about its tables could be read. */
    private val placesWhole: Boolean

    init {
        val first = trees.table(1) { true }
        val known = first.leaves.flatMap { trees.rows(it) }.map { row -> row?.let(Tables.schema.read) }
        placesWhole = first.broken == 0 && null !in known
        // With the first page damaged, which leads to the others that hold them, those have to be looked for.
        places = known.filterNotNull() + if (placesWhole) emptyList() else Trees(pages).strays().flatMap(::placesOn)
        roots = Tables.all.associate { table ->
            table.name to places.filter { !it.isIndex && it.name == table.name }.map { it.root }.distinct().firstOrNull { trees.isTable(it) && fits(table, it) }
        }
        reached = Tables.all.associate { table -> table.name to roots[table.name]?.let { root -> trees.table(root) { fits(table, it) } } }
        // Those without progress too, or their rows would be taken for strays.
        for (other in places) if (!other.isIndex && other.name !in roots && trees.isTable(other.root)) trees.table(other.root) { true }
    }

    /** Whether the file has anything of an OuiLearn database left in it. */
    val isKnown: Boolean get() = roots.values.any { it != null } || homes.isNotEmpty()

    /** Whether [table] can have been in the database. An older version may not have made it yet. */
    fun mayHave(table: Table<*>): Boolean = !placesWhole || places.any { !it.isIndex && it.name == table.name }

    /** The tables that lack some of their pages. */
    private val gaps: Set<String> = Tables.all.filter { mayHave(it) && hasGaps(it) }.mapTo(HashSet()) { it.name }

    private fun hasGaps(table: Table<*>): Boolean {
        val tree = reached[table.name]
        if (tree == null || tree.broken > 0) return true
        // A page that the drive never wrote again is sound, and leaves out what was added below it since.
        val rows = tree.leaves.sumOf { trees.rowCount(it).toLong() }
        return indexesOf(table).any { (trees.count(it.root) ?: 0) > rows }
    }

    /** The indexes of [table] that name every row of it, that of its key first. */
    private fun indexesOf(table: Table<*>): List<Place> = places.filter { it.isIndex && it.table == table.name }.sortedBy { !it.name.startsWith(OF_KEY) }

    private fun placesOn(page: Int): List<Place> {
        val rows = trees.rows(page).toList()
        val read = rows.mapNotNull { row -> row?.let(Tables.schema.read) }
        return if (2 * read.size > rows.size) read else emptyList()
    }

    /** Whether [page] can hold rows of [table]. One that SQLite never wrote there, or wrote for another table, doesn't. */
    private fun fits(table: Table<*>, page: Int): Boolean {
        val rows = trees.rows(page).iterator()
        if (!rows.hasNext()) return true
        for (row in rows) if (row != null && table.read(row) != null) return true
        return false
    }

    private fun findHomes(): Map<String, List<Int>> {
        val open = Tables.all.filter { it.name in gaps }
        if (open.isEmpty()) return emptyMap()
        val homes = HashMap<String, MutableList<Int>>()
        for (page in strays) {
            val rows = trees.rows(page).toList()
            val whose = open.filter { table -> rows.isNotEmpty() && 2 * rows.count { it != null && table.read(it) != null } > rows.size }
            // Two tables can have rows of the same form. The one whose index names these is theirs.
            val home = whose.singleOrNull() ?: whose.singleOrNull { table -> namedByIndex(table)?.let { ids -> rows.all { it == null || it.id in ids } } == true }
            if (home != null) homes.getOrPut(home.name) { ArrayList() } += page
        }
        return homes
    }

    /**
     * The rows that a whole index of [table] names, or null without one. [visit] gets the number of each row and
     * what the index holds of it, also from the sound part of a damaged index.
     */
    private fun follow(table: Table<*>, visit: (id: Long, entry: Row) -> Unit = { _, _ -> }): RowIds? {
        for (place in indexesOf(table)) {
            if (table.byKey && !place.name.startsWith(OF_KEY)) break
            val ids = RowIds()
            var whole = true
            val read = trees.index(place.root) { entry ->
                val id = entry.long(entry.size - 1)
                if (id == null || !ids.add(id)) whole = false else visit(id, entry)
            }
            if (read && whole) return ids
        }
        return null
    }

    /** Hands what the index [name] holds to [visit], as far as it can be read. */
    fun index(name: String, visit: (id: Long, entry: Row) -> Unit) {
        val place = places.firstOrNull { it.isIndex && it.name == name } ?: return
        trees.index(place.root) { entry -> entry.long(entry.size - 1)?.let { visit(it, entry) } }
    }

    private val named = HashMap<String, RowIds?>()

    private fun namedByIndex(table: Table<*>): RowIds? = named.getOrPut(table.name) { follow(table) }

    /** Every row on the pages of [table], with null for each that can't be read. */
    private fun rowsOf(table: Table<*>): Sequence<Row?> {
        val named = if (table.name in gaps) namedByIndex(table) else null
        return reached[table.name]?.leaves.orEmpty().asSequence().flatMap(trees::rows) +
            homes(table).asSequence().flatMap(trees::rows).filter { row -> named == null || row != null && row.id in named && hasItsKey(table, row) }
    }

    private val strayKeys = HashMap<String, Map<Long, Row>>()

    /**
     * Whether a [row] on a stray page has the key that the index has for its number. With the list of the free
     * pages damaged, a page can be from before a restore, which gave the numbers to other rows.
     */
    private fun hasItsKey(table: Table<*>, row: Row): Boolean {
        val keys = strayKeys.getOrPut(table.name) {
            val ids = homes(table).flatMapTo(HashSet()) { page -> trees.rows(page).mapNotNull { it?.id } }
            val found = HashMap<Long, Row>()
            indexesOf(table).firstOrNull { it.name.startsWith(OF_KEY) }?.let { place ->
                trees.index(place.root) { entry -> entry.long(entry.size - 1)?.let { if (it in ids) found[it] = entry } }
            }
            found
        }
        // The columns of the key are the first of each table.
        val key = keys[row.id] ?: return true
        return (0 until key.size - 1).all { key.text(it) == row.text(it) }
    }

    /** Every row of [table] that can be read, each once. */
    fun <T : Any> rows(table: Table<T>): Sequence<T> = sequence {
        val seen = RowIds()
        for (row in rowsOf(table)) {
            val value = row?.let(table.read)
            if (value != null && seen.add(row.id)) yield(value)
        }
    }

    /**
     * Hands every row of [table] that can be read to [visit], each once with its number, and says how much that was. [isLoss]
     * gets the number of each row that is missing and what the index of the table's key holds of it, and
     * [onCut] each row with a text that is damaged.
     */
    fun <T : Any> read(table: Table<T>, isLoss: (id: Long, key: Row) -> Boolean = { _, _ -> true }, onCut: (T) -> Unit = {}, visit: (id: Long, T) -> Unit): Reach {
        val seen = RowIds()
        var bad = 0
        var cut = 0
        for (row in rowsOf(table)) {
            val value = row?.let(table.read)
            if (value == null) {
                bad++
            } else if (seen.add(row.id)) {
                if (row.isCut || table.texts.any(row::isGarbled)) {
                    cut++
                    onCut(value)
                }
                visit(row.id, value)
            }
        }
        val missing = RowIds()
        var lost = 0
        val index = follow(table) { id, key -> if (id !in seen && missing.add(id) && isLoss(id, key)) lost++ }
        return Reach(lost, cut, unsure = index == null && (table.name in gaps || bad > 0), isOlder = index != null && seen.size + missing.size > index.size)
    }

    private fun homes(table: Table<*>): List<Int> = if (table.name in gaps) homes[table.name].orEmpty() else emptyList()

    private companion object {
        /** How SQLite's name for the index of a table's key begins. */
        const val OF_KEY = "sqlite_autoindex_"
    }
}
