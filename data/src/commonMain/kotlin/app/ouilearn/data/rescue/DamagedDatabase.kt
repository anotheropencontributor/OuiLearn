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
     * The rows that a whole index of [table] names, or null without one. [visit] gets the number of each row, also
     * from the sound part of a damaged index.
     */
    private fun follow(table: Table<*>, visit: (id: Long) -> Unit = {}): RowIds? {
        for (place in indexesOf(table)) {
            if (table.byKey && !place.name.startsWith(OF_KEY)) break
            val ids = RowIds()
            var whole = true
            val read = trees.index(place.root) { entry ->
                val id = entry.long(entry.size - 1)
                if (id == null || !ids.add(id)) whole = false else visit(id)
            }
            if (read && whole) return ids
        }
        return null
    }

    /** Hands what the index [name] holds to [visit], as far as it can be read, and says whether that was all of it. */
    fun index(name: String, visit: (id: Long, entry: Row) -> Unit): Boolean {
        val place = places.firstOrNull { it.isIndex && it.name == name } ?: return false
        return trees.index(place.root) { entry -> entry.long(entry.size - 1)?.let { visit(it, entry) } }
    }

    private val named = HashMap<String, RowIds?>()

    private fun namedByIndex(table: Table<*>): RowIds? = named.getOrPut(table.name) { follow(table) }

    /**
     * The number of each row by its key, from the index of the table's key, which is [whole] if all of it was
     * read. A restore gives the numbers to other rows, so one on a page from before it stands there under a
     * number that is another row's by now.
     */
    private class Keys(val numbers: Map<String, Long>, private val ids: RowIds, private val twice: Set<Long>, val columns: Int, val whole: Boolean) {
        fun of(row: Row): String = keyOf(row, columns)
        fun hasOther(row: Row): Boolean = numbers[of(row)].let { if (it == null) whole else it != row.id }

        /**
         * The number of a [row] that [has another][hasOther], or null if that isn't sure. Where two keys have the
         * same one, the index has a page from before, and the row's own is right if no key has it.
         */
        fun numberOf(row: Row): Long? = numbers[of(row)]?.let { if (it !in twice) it else row.id.takeIf { own -> own !in ids } }
    }

    private fun keysOf(table: Table<*>): Keys? {
        val place = indexesOf(table).firstOrNull()?.takeIf { it.name.startsWith(OF_KEY) } ?: return null
        val numbers = HashMap<String, Long>()
        val ids = RowIds()
        val twice = HashSet<Long>()
        var whole = true
        val read = trees.index(place.root) { entry ->
            // A page of another index can have landed among these.
            val id = if (entry.size == table.keys + 1) entry.long(table.keys) else null
            if (id == null) {
                whole = false
            } else {
                if (!ids.add(id)) twice += id
                if (numbers.put(keyOf(entry, table.keys), id) != null) whole = false
            }
        }
        return Keys(numbers, ids, twice, table.keys, whole = read && whole && twice.isEmpty()).takeIf { numbers.isNotEmpty() }
    }

    /** Every row on the pages of [table], with null for each that can't be read. */
    private fun rowsOf(table: Table<*>, keys: Keys?): Sequence<Row?> {
        val named = if (table.name in gaps) namedByIndex(table) else null
        return reached[table.name]?.leaves.orEmpty().asSequence().flatMap(trees::rows) +
            // With the list of the free pages damaged, a stray page can be from before a restore too.
            homes(table).asSequence().flatMap(trees::rows).filter { row -> named == null || row != null && row.id in named && keys?.hasOther(row) != true }
    }

    /** Every row of [table] that can be read, each once. Those whose number is another row's come last. */
    fun <T : Any> rows(table: Table<T>): Sequence<T> = found(table, keysOf(table)).mapNotNull { it?.value }

    /** A [row] as [value], with the number that the index of the table's key has [now] for it, or its own without that index. */
    private class Found<T>(val row: Row, val value: T, val now: Long?, val isOther: Boolean)

    /** The same with null for each row that can't be read. */
    private fun <T : Any> found(table: Table<T>, keys: Keys?): Sequence<Found<T>?> = sequence {
        val ids = RowIds()
        val there = HashSet<String>()
        val others = ArrayList<Row>()
        for (row in rowsOf(table, keys)) {
            val value = row?.let(table.read)
            when {
                value == null -> yield(null)
                keys?.hasOther(row) == true -> others += row
                if (keys == null) ids.add(row.id) else there.add(keys.of(row)) -> yield(Found(row, value, row.id, isOther = false))
            }
        }
        if (keys != null) for (row in others) {
            val key = keys.of(row)
            if (there.add(key)) table.read(row)?.let { yield(Found(row, it, keys.numberOf(row), isOther = true)) }
        }
    }

    /**
     * Hands every row of [table] that can be read to [visit], each once, with its page and the number the index
     * has for it, and says how much that was. [isLoss] gets the number and the key of each row that is missing,
     * from the index of the table's key, and [onCut] each row with a text that is damaged.
     */
    fun <T : Any> read(
        table: Table<T>,
        isLoss: (id: Long, key: List<String>) -> Boolean = { _, _ -> true },
        onCut: (T) -> Unit = {},
        visit: (T, id: Long?, page: Int) -> Unit,
    ): Reach {
        val keys = keysOf(table)
        val seen = RowIds()
        val there = HashSet<String>()
        var isOlder = false
        var bad = 0
        var cut = 0
        for (one in found(table, keys)) {
            if (one == null) {
                bad++
                continue
            }
            seen.add(one.row.id)
            if (keys != null) there += keys.of(one.row)
            if (one.isOther) isOlder = true
            if (one.row.isCut || table.texts.any(one.row::isGarbled)) {
                cut++
                onCut(one.value)
            }
            visit(one.value, one.now, one.row.page)
        }
        var lost = 0
        val missing = RowIds()
        // Another index names the rows as well, by their numbers alone.
        val index = if (keys != null && (keys.whole || table.byKey)) null else follow(table) { id -> if (id !in seen) missing.add(id) }
        if (index != null || keys == null) lost = missing.size
        else for ((key, id) in keys.numbers) if (key !in there && isLoss(id, key.split(BETWEEN))) lost++
        return Reach(
            lost,
            cut,
            unsure = keys?.whole != true && index == null && (table.name in gaps || bad > 0),
            isOlder = isOlder || index != null && seen.size + missing.size > index.size,
        )
    }

    private fun homes(table: Table<*>): List<Int> = if (table.name in gaps) homes[table.name].orEmpty() else emptyList()

    private companion object {
        /** How SQLite's name for the index of a table's key begins. */
        const val OF_KEY = "sqlite_autoindex_"

        /** Stands between the parts of a key, and in none of them. */
        const val BETWEEN = '\u0000'

        fun keyOf(row: Row, columns: Int): String = (0 until columns).joinToString(BETWEEN.toString()) { row.text(it) ?: row.long(it).toString() }
    }
}
