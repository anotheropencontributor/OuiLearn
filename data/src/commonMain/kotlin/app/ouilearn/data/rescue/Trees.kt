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
 * One row as it stands in a [page]: [id] is SQLite's own number for it, and the values are read when asked
 * for. A row too long for its page goes on in others, and [isCut] says that one of those couldn't be read.
 */
internal class Row private constructor(
    val id: Long,
    val page: Int,
    private val bytes: ByteArray,
    private val kinds: LongArray,
    private val starts: IntArray,
    val isCut: Boolean,
) {
    /** The number of values. A row written before a column was added has none for it. */
    val size: Int get() = kinds.size

    fun isNull(column: Int): Boolean = column >= size || kinds[column] == 0L

    /** A whole number, or null where there is none. */
    fun long(column: Int): Long? {
        if (column >= size) return null
        val length = when (val kind = kinds[column]) {
            in 1L..4L -> kind.toInt()
            5L -> 6
            6L -> 8
            8L, 9L -> return kind - 8
            else -> return null
        }
        val at = starts[column]
        if (at + length > bytes.size) return null
        var value = bytes[at].toLong()
        for (n in at + 1 until at + length) value = (value shl 8) or bytes.u8(n).toLong()
        return value
    }

    /** A number with decimals, which SQLite stores as a whole one where it has none. */
    fun double(column: Int): Double? {
        if (column >= size || kinds[column] != 7L) return long(column)?.toDouble()
        val at = starts[column]
        if (at + 8 > bytes.size) return null
        return Double.fromBits((bytes.i32(at).toLong() shl 32) or (bytes.i32(at + 4).toLong() and 0xffffffffL))
    }

    /** A text, or null where there is none. Of one that is cut, what there is. */
    fun text(column: Int): String? {
        if (column >= size || kinds[column] < 13 || kinds[column] and 1L == 0L) return null
        val end = minOf(starts[column].toLong() + (kinds[column] - 13) / 2, bytes.size.toLong()).toInt()
        return if (starts[column] > end) null else bytes.decodeToString(starts[column], end)
    }

    /** Whether the text has characters in it that nobody types: a part of it was written over. */
    fun isGarbled(column: Int): Boolean = text(column)?.any { it == '\uFFFD' || it < ' ' && it != '\n' && it != '\t' && it != '\r' } == true

    companion object {
        private const val MOST_COLUMNS = 64

        /** Reads the row in [bytes], or null if its head doesn't fit its [length]: SQLite writes both, so one of them is damaged then. */
        fun read(id: Long, page: Int, bytes: ByteArray, length: Long): Row? {
            val cursor = Cursor(bytes)
            val head = cursor.varint() ?: return null
            if (head > bytes.size || head < 1) return null
            val kinds = ArrayList<Long>()
            var end = head
            val starts = ArrayList<Int>()
            while (cursor.at < head) {
                val kind = cursor.varint() ?: return null
                if (kind < 0 || kind == 10L || kind == 11L || kinds.size == MOST_COLUMNS) return null
                kinds += kind
                starts += end.toInt()
                end += when (kind) {
                    0L, 8L, 9L -> 0
                    in 1L..4L -> kind
                    5L -> 6
                    6L, 7L -> 8
                    else -> (kind - 12) / 2
                }
                if (end > length) return null
            }
            if (cursor.at.toLong() != head || end != length) return null
            return Row(id, page, bytes, kinds.toLongArray(), starts.toIntArray(), isCut = bytes.size < length)
        }
    }
}

/** Reads SQLite's numbers of one to nine bytes. */
internal class Cursor(private val bytes: ByteArray, var at: Int = 0) {
    fun varint(): Long? {
        var value = 0L
        for (n in 0 until 9) {
            if (at >= bytes.size) return null
            val next = bytes.u8(at++)
            if (n == 8) return (value shl 8) or next.toLong()
            value = (value shl 7) or (next and 0x7f).toLong()
            if (next < 0x80) return value
        }
        return value
    }
}

/**
 * The pages of one table that can be reached from its first one, and how many couldn't be. The rows on each have
 * numbers in one of the [ranges], by the page above.
 */
internal class Tree(val leaves: List<Int>, val broken: Int, private val ranges: List<LongRange>) {
    private val rangeOf = leaves.indices.associate { leaves[it] to ranges[it] }

    /** Whether a [row] stands where it doesn't belong, as on a page from before a restore, or where nothing leads to while another page has its place. */
    fun isMisplaced(row: Row): Boolean {
        rangeOf[row.page]?.let { return row.id !in it }
        val at = ranges.binarySearch { if (row.id in it) 0 else it.first.compareTo(row.id) }
        return at >= 0
    }
}

/**
 * Reads tables and indexes from the [pages] of a database that may be damaged, one page at a time: a
 * page that can't be read costs its own rows and none of the others. SQLite itself gives up on a table at
 * the first of them.
 */
internal class Trees(private val pages: Pages) {
    /** What every table reached so far takes up. No page belongs to two. */
    private val reached = HashSet<Int>()

    private fun headAt(page: Int) = if (page == 1) FILE_HEADER else 0

    private fun treePage(number: Int): ByteArray? = pages[number]?.takeIf { Pages.isTreePage(it, headAt(number), pages.size) }

    /** Whether a table can begin at page [root]. */
    fun isTable(root: Int): Boolean = treePage(root)?.u8(headAt(root)).let { it == Pages.INNER_TABLE || it == Pages.LEAF_TABLE }

    /** The rows' pages of the table that begins at page [root], in order, without those that don't fit it. */
    fun table(root: Int, fits: (page: Int) -> Boolean): Tree {
        val leaves = ArrayList<Int>()
        val ranges = ArrayList<LongRange>()
        var broken = 0
        // Each with the numbers its rows can have by the page above.
        val open = ArrayDeque(listOf(root to Long.MIN_VALUE..Long.MAX_VALUE))
        while (open.isNotEmpty()) {
            val (number, ids) = open.removeLast()
            val page = if (number in reached) null else treePage(number)
            when (page?.u8(headAt(number))) {
                Pages.LEAF_TABLE -> if (fits(number)) {
                    leaves += number
                    ranges += ids
                } else {
                    broken++
                    continue
                }
                Pages.INNER_TABLE -> {
                    var from = ids.first
                    val all = cells(page, headAt(number), inner = true).map { at ->
                        // The number beside each of them is the highest of its rows.
                        val to = Cursor(page, at + 4).varint() ?: from
                        ((if (at + 4 <= pages.usable) page.i32(at) else 0) to from..to).also { from = to + 1 }
                    } + (page.i32(headAt(number) + 8) to from..ids.last)
                    val good = all.filter { (below, _) -> below in 2..pages.count }.distinctBy { it.first }
                    open += good.asReversed()
                    broken += all.size - good.size
                }
                else -> {
                    broken++
                    continue
                }
            }
            reached += number
        }
        return Tree(leaves, broken, ranges)
    }

    /** The pages that an inner page leads to, in order, and how many of them can't be right. */
    private fun below(number: Int, page: ByteArray): Pair<List<Int>, Int> {
        val head = headAt(number)
        val all = cells(page, head, inner = true).map { if (it + 4 <= pages.usable) page.i32(it) else 0 } + page.i32(head + 8)
        val good = all.filter { it in 2..pages.count }.distinct()
        return good to all.size - good.size
    }

    /** Where the cells of a page stand. */
    private fun cells(page: ByteArray, head: Int, inner: Boolean): List<Int> {
        val first = head + if (inner) 12 else 8
        return List(page.u16(head + 3)) { page.u16(first + 2 * it) }
    }

    /** The rows of the table's page [number], with null for each that can't be read. */
    fun rows(number: Int): Sequence<Row?> {
        val page = treePage(number) ?: return emptySequence()
        val head = headAt(number)
        if (page.u8(head) != Pages.LEAF_TABLE) return emptySequence()
        val first = head + 8 + 2 * page.u16(head + 3)
        return cells(page, head, inner = false).asSequence().map { at ->
            if (at < first || at >= pages.usable) return@map null
            val cursor = Cursor(page, at)
            val length = cursor.varint() ?: return@map null
            val id = cursor.varint() ?: return@map null
            val bytes = payload(page, cursor.at, length, inPage = pages.usable - 35) ?: return@map null
            Row.read(id, number, bytes, length)
        }
    }

    /**
     * Hands each entry of the index that begins at page [root] to [visit]. The last value of an entry is the
     * number of its row. False when a part of the index can't be read, after some of it was handed over. With an
     * [order], entries that stand where they don't belong by it, as on a page from an earlier time, are left out.
     */
    fun index(root: Int, order: Comparator<Row>? = null, visit: (Row) -> Unit): Boolean {
        val open = ArrayDeque(listOf(Branch(root, null, null)))
        val seen = HashSet<Int>()
        var whole = true
        while (open.isNotEmpty()) {
            val branch = open.removeLast()
            val number = branch.page
            val page = treePage(number) ?: return false
            if (!seen.add(number)) return false
            val inner = when (page.u8(0)) {
                Pages.INNER_INDEX -> true
                Pages.LEAF_INDEX -> false
                else -> return false
            }
            var after = branch.after
            for (at in cells(page, 0, inner)) {
                // The shortest entry, that of an empty value in the first row, is four bytes and can be the last of its page.
                val start = if (inner) at + 4 else at
                if (at < 8 || start >= pages.usable) return false
                val cursor = Cursor(page, start)
                val length = cursor.varint() ?: return false
                val bytes = payload(page, cursor.at, length, inPage = (pages.usable - 12) * 64 / 255 - 23) ?: return false
                val row = Row.read(0, number, bytes, length)
                if (row == null || row.isCut || row.size == 0) return false
                if (inner) open += Branch(page.i32(at), after, row)
                val isPlaced = order == null || (after == null || order.compare(after, row) < 0) && (branch.before == null || order.compare(row, branch.before) < 0)
                if (isPlaced) visit(row) else whole = false
                if (inner) after = row
            }
            if (inner) open += Branch(page.i32(8), after, branch.before)
        }
        return whole
    }

    /** A [page] of an index, with the entries of the page above that its own stand [after] and [before]. */
    private class Branch(val page: Int, val after: Row?, val before: Row?)

    /** How many rows the index that begins at page [root] names, or null if some of its pages can't be read. */
    fun count(root: Int): Long? {
        val open = ArrayDeque(listOf(root))
        val seen = HashSet<Int>()
        var count = 0L
        while (open.isNotEmpty()) {
            val number = open.removeLast()
            val page = treePage(number) ?: return null
            if (!seen.add(number)) return null
            val inner = page.u8(0) == Pages.INNER_INDEX
            if (!inner && page.u8(0) != Pages.LEAF_INDEX) return null
            count += page.u16(3)
            if (inner) {
                val (below, lost) = below(number, page)
                if (lost > 0) return null
                open += below
            }
        }
        return count
    }

    /** How many rows a table's page says it has. */
    fun rowCount(number: Int): Int = treePage(number)?.u16(headAt(number) + 3) ?: 0

    /**
     * The bytes of a row, of which up to [inPage] stand [at] a place in the page itself. The rest is in other
     * pages, each of which names the next. Fewer than [length] bytes where one of those can't be read.
     */
    private fun payload(page: ByteArray, at: Int, length: Long, inPage: Int): ByteArray? {
        val usable = pages.usable
        if (length < 1 || length > pages.count.toLong() * usable) return null
        val least = (usable - 12) * 32 / 255 - 23
        val here = if (length <= inPage) length.toInt() else (least + ((length - least) % (usable - 4)).toInt()).let { if (it <= inPage) it else least }
        if (at + here > usable) return null
        if (here.toLong() == length) return page.copyOfRange(at, at + here)
        if (at + here + 4 > usable) return null
        val parts = arrayListOf(page.copyOfRange(at, at + here))
        var left = length - here
        var next = page.i32(at + here)
        val seen = HashSet<Int>()
        while (left > 0 && next in 2..pages.count && seen.add(next)) {
            val more = pages[next] ?: break
            val take = minOf(left, (usable - 4).toLong()).toInt()
            next = more.i32(0)
            // The last page names no other, and every other one does.
            if ((next == 0) != (take.toLong() == left)) break
            parts += more.copyOfRange(4, 4 + take)
            left -= take
        }
        val bytes = ByteArray(parts.sumOf { it.size })
        var to = 0
        for (part in parts) {
            part.copyInto(bytes, to)
            to += part.size
        }
        return bytes
    }

    /**
     * The pages with rows that no table led to, because the page above them is damaged. Those that SQLite has
     * given back as free are left out: they still hold rows that were deleted, or replaced by a restore. Call
     * it once every table has been followed.
     */
    fun strays(): List<Int> {
        val free = freePages()
        return (2..pages.count).filter { it !in reached && it !in free && treePage(it)?.u8(0) == Pages.LEAF_TABLE }
    }

    /** SQLite keeps the numbers of the free pages in some of them, each of which names the next. */
    private fun freePages(): Set<Int> {
        val free = HashSet<Int>()
        fun list(number: Int): Int? {
            val page = pages[number] ?: return null
            val next = page.i32(0)
            val named = page.i32(4)
            if (next !in 0..pages.count || named !in 0..pages.usable / 4 - 2) return null
            val all = List(named) { page.i32(8 + 4 * it) }
            if (all.any { it !in 2..pages.count } || all.distinct().size < named || next == 0 && named == 0) return null
            free += number
            free += all
            return next
        }
        val head = if (pages.hasHeader) pages[1] else null
        if (head != null) {
            var next = head.i32(32)
            val seen = HashSet<Int>()
            while (next in 2..pages.count && seen.add(next)) next = list(next) ?: if (pages[next].let { it != null && it.i32(0) == 0 && it.i32(4) == 0 }) 0 else -1
            if (next == 0 && free.size <= head.i32(36)) return free
        }
        // The list can't be followed from its start, so its pages are told by what is in them.
        for (number in 2..pages.count) if (number !in reached && number !in free) list(number)
        return free
    }

    private companion object {
        const val FILE_HEADER = 100
    }
}
