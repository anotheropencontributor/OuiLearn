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
    /** Whether the index of the table's key was whole, so that no row can be missing without being counted. */
    val isNamed: Boolean,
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
        // If the page that leads to the last answers is outdated along with the indexes, no count shows that they are missing.
        if (table == Tables.reviews) return true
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
            val home = whose.singleOrNull() ?: whose.singleOrNull { table -> namedByIndex(table).any { ids -> rows.all { it == null || it.id in ids } } }
            if (home != null) homes.getOrPut(home.name) { ArrayList() } += page
        }
        return homes
    }

    /**
     * The rows that a whole index of [table] names, or null without one. [visit] gets the number of each row, also
     * from the sound part of a damaged index.
     */
    private fun follow(table: Table<*>, indexes: List<Place> = indexesOf(table), visit: (id: Long) -> Unit = {}): RowIds? {
        for (place in indexes) {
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

    private val named = HashMap<String, List<RowIds>>()

    /** What each whole index of [table] names. They can be from different times. */
    private fun namedByIndex(table: Table<*>): List<RowIds> = named.getOrPut(table.name) { indexesOf(table).mapNotNull { follow(table, listOf(it)) } }

    /**
     * The number of each row by its key, from the index of the table's key, which is [whole] if all of it was
     * read. A restore gives the numbers to other rows, so one on a page from before it stands there under a
     * number that is another row's by now, and mostly where that doesn't belong in the [tree].
     */
    private class Keys(
        val numbers: Map<String, Long>,
        private val ids: RowIds,
        private val twice: Set<Long>,
        private val tree: Tree?,
        private val columns: Int,
        val whole: Boolean,
    ) {
        fun of(row: Row): String = keyOf(row, columns)
        fun hasOther(row: Row): Boolean = numbers[of(row)].let { if (it == null) whole || isMisplaced(row) else it != row.id }

        fun isMisplaced(row: Row): Boolean = tree?.isMisplaced(row) == true

        /** The number that the index has for [key], or null if it has that for another one too. */
        fun numberOf(key: String): Long? = numbers[key]?.takeIf { it !in twice }

        /**
         * The number of a [row] by now, or null if that isn't sure. Where the index doesn't tell, the row's own
         * is right if no other key has it and no row [was renumbered][isRenumbered].
         */
        fun numberOf(row: Row, isRenumbered: Boolean): Long? = numberOf(of(row)) ?: row.id.takeIf { it !in ids && !whole && !isRenumbered }

        /** Whether the index has the key of the [row]. */
        fun isNamed(row: Row): Boolean = of(row) in numbers

        /** Whether the index has another number for the [row], or another row for its number. */
        fun isAnothers(row: Row): Boolean = numbers[of(row)].let { if (it == null) row.id in ids else it != row.id }

        private val ofOwn by lazy { numbers.filterKeys(Tables::isOwn).values.toHashSet() }

        /** Whether the index has the number [id] for a word that the learner didn't make. */
        fun isDecks(id: Long): Boolean = id in ids && id !in ofOwn
    }

    /** Null for a table whose key is the row's number itself. Without its index, or with none of that left, no key has a number. */
    private fun keysOf(table: Table<*>): Keys? {
        if (table.numbered) return null
        val place = indexesOf(table).firstOrNull { it.name.startsWith(OF_KEY) }
        val numbers = HashMap<String, Long>()
        val ids = RowIds()
        val twice = HashSet<Long>()
        var whole = true
        val read = place != null && trees.index(place.root, order = byKey(table.keys)) { entry ->
            // A page of another index can have landed among these.
            val id = if (entry.size == table.keys + 1) entry.long(table.keys) else null
            if (id == null) {
                whole = false
            } else {
                if (!ids.add(id)) twice += id
                val key = keyOf(entry, table.keys)
                val other = numbers.put(key, id)
                if (other != null) {
                    twice += other
                    twice += id
                }
            }
        }
        return Keys(numbers, ids, twice, reached[table.name], table.keys, whole = read && whole && twice.isEmpty())
    }

    /** Every row on the pages of [table], with null for each that can't be read. */
    private fun rowsOf(table: Table<*>, keys: Keys?): Sequence<Row?> {
        val named = if (table.name in gaps) namedByIndex(table) else emptyList()
        // An answer never gets the number of a deleted one, so an index that ends before it is outdated. An empty one shows that all were deleted.
        fun isNamed(id: Long) = named.any { id in it || table.numbered && it.size > 0 && id > it.last }
        return reached[table.name]?.leaves.orEmpty().asSequence().flatMap(trees::rows) +
            // With the list of the free pages damaged, a stray page can be from before a restore too.
            homes(table).asSequence().flatMap(trees::rows).filter { row -> named.isEmpty() || row != null && isNamed(row.id) && keys?.hasOther(row) != true }
    }

    /** Every row of [table] that can be read, each once. Those whose number is another row's come last. */
    fun <T : Any> rows(table: Table<T>): Sequence<T> = found(table, keysOf(table)) { _, _ -> false }.mapNotNull { it?.value }

    /** A [row] as [value], with the number it has [now], or null if that isn't sure. One that [is other][isOther] has a new one, may have one, or is gone. */
    private class Found<T>(val row: Row, val value: T, val now: Long?, val isOther: Boolean)

    /** The same with null for each row that can't be read. */
    private fun <T : Any> found(table: Table<T>, keys: Keys?, isAnother: (T, id: Long) -> Boolean): Sequence<Found<T>?> = sequence {
        val ids = RowIds()
        val there = HashSet<String>()
        fun isFirst(row: Row) = if (keys == null) ids.add(row.id) else there.add(keys.of(row)).also { if (it) ids.add(row.id) }
        fun numberOf(row: Row, isRenumbered: Boolean) = if (keys == null) row.id else keys.numberOf(row, isRenumbered)
        val others = ArrayList<Row>()
        val unnamed = ArrayList<Row>()
        for (row in rowsOf(table, keys)) {
            val value = row?.let(table.read)
            when {
                value == null -> yield(null)
                keys?.hasOther(row) ?: isElsewhere(table, row) -> others += row
                !isFirst(row) -> Unit
                keys?.isNamed(row) == false -> unnamed += row
                else -> yield(Found(row, value, numberOf(row, isRenumbered = false), isOther = false))
            }
        }
        if (keys == null) dropRepeated(table, others)
        // SQLite also moves rows to the page beside theirs, and they keep their numbers. Only a restore gives those to others,
        // and then also a row that stands where it belongs can be from before it. Its number can be what shows that. Once a card
        // the learner made is deleted, though, the next one they make gets its number.
        val isRenumbered = keys != null && (others + unnamed).any {
            if (Tables.isOwn(keys.of(it))) keys.isDecks(it.id) else keys.isAnothers(it) || it.id in ids && keys.of(it) !in there || isAnother(table.read(it)!!, it.id)
        }
        for (row in unnamed) table.read(row)?.let { yield(Found(row, it, numberOf(row, isRenumbered), isOther = isRenumbered)) }
        for (row in others) if (isFirst(row)) table.read(row)?.let { yield(Found(row, it, numberOf(row, isRenumbered), isOther = true)) }
    }

    /**
     * Whether a [row] with no key but its number stands where that doesn't belong. The same can then be there under
     * a new number, unless the number is all there is to it, as with a day.
     */
    private fun isElsewhere(table: Table<*>, row: Row): Boolean = row.size > 1 && reached[table.name]?.isMisplaced(row) == true

    /** Takes from the [others] those that are in the [table] a second time, where they belong. This goes through all of it once more, which only such a page asks for. */
    private fun dropRepeated(table: Table<*>, others: ArrayList<Row>) {
        if (others.isEmpty()) return
        val open = others.groupByTo(HashMap()) { keyOf(it, it.size) }
        for (row in rowsOf(table, keys = null)) if (row != null && !isElsewhere(table, row)) open.remove(keyOf(row, row.size))
        val left = open.values.mapTo(HashSet()) { it.first().id }
        others.retainAll { it.id in left }
    }

    /**
     * Hands every row of [table] that can be read to [visit], each once, with its page and its number, null where
     * that isn't sure, and says how much that was. [isLoss] gets the number and the key of each row that is
     * missing, from the index of the table's key, and [onCut] each row with a text that is damaged. [isAnother]
     * says whether another index shows that a row's number has gone to another one.
     */
    fun <T : Any> read(
        table: Table<T>,
        isLoss: (id: Long?, key: List<String>) -> Boolean = { _, _ -> true },
        onCut: (T) -> Unit = {},
        isAnother: (T, id: Long) -> Boolean = { _, _ -> false },
        visit: (T, id: Long?, page: Int) -> Unit,
    ): Reach {
        val keys = keysOf(table)
        val seen = RowIds()
        val there = HashSet<String>()
        var isOlder = false
        // A page from before a restore stands in the place of one with other rows.
        var isMixed = false
        var bad = 0
        var cut = 0
        for (one in found(table, keys, isAnother)) {
            if (one == null) {
                bad++
                continue
            }
            seen.add(one.row.id)
            if (keys != null) there += keys.of(one.row)
            if (one.isOther) isOlder = true
            if (one.isOther && keys?.isMisplaced(one.row) == true) isMixed = true
            if (one.row.isCut || table.texts.any(one.row::isGarbled)) {
                cut++
                onCut(one.value)
            }
            visit(one.value, one.now, one.row.page)
        }
        var lost = 0
        val missing = RowIds()
        // Another index names the rows as well, by their numbers alone.
        val index = if (keys != null && (keys.whole || table.byKey)) null else follow(table, indexesOf(table).filter { !it.name.startsWith(OF_KEY) }) { id -> if (id !in seen) missing.add(id) }
        if (index != null || keys == null) lost = missing.size
        else for (key in keys.numbers.keys) if (key !in there && isLoss(keys.numberOf(key), key.split(BETWEEN))) lost++
        return Reach(
            lost,
            cut,
            unsure = keys?.whole != true && index == null && (table.name in gaps || bad > 0 || isMixed),
            isOlder = isOlder || index != null && seen.size + missing.size > index.size,
            isNamed = keys?.whole == true,
        )
    }

    private fun homes(table: Table<*>): List<Int> = if (table.name in gaps) homes[table.name].orEmpty() else emptyList()

    private companion object {
        /** How SQLite's name for the index of a table's key begins. */
        const val OF_KEY = "sqlite_autoindex_"

        /** Stands between the parts of a key, and in none of them. */
        const val BETWEEN = '\u0000'

        /** The order of the first [columns] in an index. */
        fun byKey(columns: Int) = Comparator<Row> { a, b ->
            (0 until columns).firstNotNullOfOrNull { n ->
                val text = a.text(n)
                val other = b.text(n)
                // SQLite puts numbers before texts.
                (if (text == null && other == null) compareValues(a.long(n), b.long(n)) else compareValues(text, other)).takeIf { it != 0 }
            } ?: 0
        }

        fun keyOf(row: Row, columns: Int): String = (0 until columns).joinToString(BETWEEN.toString()) { row.text(it) ?: row.long(it).toString() }
    }
}
