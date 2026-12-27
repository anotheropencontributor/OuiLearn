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

import app.ouilearn.data.fileSize

internal fun ByteArray.u8(at: Int): Int = this[at].toInt() and 0xff
internal fun ByteArray.u16(at: Int): Int = (u8(at) shl 8) or u8(at + 1)
internal fun ByteArray.i32(at: Int): Int = (u16(at) shl 16) or u16(at + 2)

/**
 * The pages of the SQLite database at [path] as its last whole change left them: those in its write-ahead
 * log stand before those in the file. Any page can be damaged, the first one included, and nothing is
 * taken for granted that isn't checked. The form of both files is in https://www.sqlite.org/fileformat.html.
 * [onPage] runs before each page is read, and can stop the reading by throwing.
 */
internal class Pages(path: String, private val onPage: () -> Unit = {}) : AutoCloseable {
    private val file = PageFile(path)
    private val log: PageFile? = "$path-wal".takeIf { (fileSize(it) ?: 0) > LOG_HEADER }?.let(::PageFile)

    /** Where the log holds the newest copy of a page. */
    private val inLog = HashMap<Int, Long>()

    /** Whether the log holds changes that can't be told from damaged ones, so that the last few answers may be missing. */
    var logCut = false
        private set

    /** Whether the file's first bytes are those of a database. Without them its page size is worked out, and its free pages have to be found. */
    val hasHeader: Boolean

    /** The bytes of a page. */
    val size: Int

    /** The bytes of a page that SQLite uses. */
    val usable: Int

    val count: Int

    init {
        val start = ByteArray(LOG_HEADER)
        file.read(0, start)
        val said = start.u16(16).let { if (it == 1) MOST_SIZE else it }
        hasHeader = start.decodeToString(0, MAGIC.length) == MAGIC && said in SIZES
        val head = ByteArray(LOG_HEADER)
        val logged = if (log?.read(0, head) == LOG_HEADER && head.i32(0) and 1.inv() == LOG_MAGIC) head.i32(8).takeIf { it in SIZES } else null
        size = if (hasHeader) said else logged ?: likelySize()
        usable = if (hasHeader && start.u8(20) <= MOST_RESERVED) size - start.u8(20) else size
        if (log != null) if (logged == size) readLog(log, head) else logCut = true
        val pages = (file.length + size - 1) / size
        count = maxOf(pages, (inLog.keys.maxOrNull() ?: 0).toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** Page [number], from 1 on. Null where nothing can be read. What a file that was cut short lacks of its last page is zeros. */
    operator fun get(number: Int): ByteArray? {
        if (number !in 1..count) return null
        onPage()
        val page = ByteArray(size)
        val at = inLog[number]
        val read = if (at != null) log!!.read(at, page) else file.read((number - 1L) * size, page)
        return page.takeIf { read > 0 }
    }

    /**
     * Follows the log as SQLite does: each page in it carries a sum over all before it, and a change counts
     * once its last page is there.
     */
    private fun readLog(log: PageFile, head: ByteArray) {
        val little = head.i32(0) == LOG_MAGIC
        val sum = Sum(little)
        sum.add(head, 0, LOG_SUM)
        if (!sum.fits(head, LOG_SUM)) {
            logCut = true
            return
        }
        val frame = ByteArray(FRAME_HEADER + size)
        val waiting = HashMap<Int, Long>()
        var at = LOG_HEADER.toLong()
        var whole = true
        while (at + frame.size <= log.length) {
            val read = log.read(at, frame) == frame.size
            // A log is used again from its start, and older pages can follow those of now.
            val ofNow = read && frame.i32(8) == head.i32(16) && frame.i32(12) == head.i32(20)
            if (whole) {
                sum.add(frame, 0, 8)
                sum.add(frame, FRAME_HEADER, size)
                whole = ofNow && frame.i32(0) > 0 && sum.fits(frame, 16)
            }
            if (whole) {
                waiting[frame.i32(0)] = at + FRAME_HEADER
                if (frame.i32(4) != 0) {
                    inLog += waiting
                    waiting.clear()
                }
            } else if (ofNow && frame.i32(4) != 0) {
                logCut = true
                return
            }
            at += frame.size
        }
    }

    /** The log's sum of 32-bit words, in the byte order of the computer that wrote it. */
    private class Sum(private val little: Boolean) {
        private var a = 0
        private var b = 0

        fun add(bytes: ByteArray, from: Int, length: Int) {
            for (at in from until from + length step 8) {
                a += word(bytes, at) + b
                b += word(bytes, at + 4) + a
            }
        }

        private fun word(bytes: ByteArray, at: Int) =
            if (little) (bytes.u8(at + 3) shl 24) or (bytes.u8(at + 2) shl 16) or (bytes.u8(at + 1) shl 8) or bytes.u8(at) else bytes.i32(at)

        fun fits(bytes: ByteArray, at: Int) = bytes.i32(at) == a && bytes.i32(at + 4) == b
    }

    /**
     * The page size of a file whose first page is damaged. Where a page begins, there is the head of a
     * table's or an index's page. Twice the right size finds such heads as often, and half of it only half as often.
     */
    private fun likelySize(): Int {
        val head = ByteArray(PAGE_HEADER)
        val shares = SIZES.map { size ->
            val pages = file.length / size
            val step = maxOf(1, pages / SAMPLES)
            var looked = 0
            var fit = 0
            for (page in 1 until pages step step) {
                looked++
                if (file.read(page * size, head) == head.size && isTreePage(head, 0, size)) fit++
            }
            if (looked == 0) 0.0 else fit.toDouble() / looked
        }
        val most = shares.max()
        return if (most == 0.0) USUAL_SIZE else SIZES[shares.indexOfFirst { it > most * 0.75 }]
    }

    override fun close() {
        file.close()
        log?.close()
    }

    companion object {
        private const val MAGIC = "SQLite format 3\u0000"
        private const val USUAL_SIZE = 4096
        private const val MOST_SIZE = 65_536
        private const val MOST_RESERVED = 32
        private val SIZES = generateSequence(512) { it * 2 }.takeWhile { it <= MOST_SIZE }.toList()
        private const val SAMPLES = 2_000L
        private const val PAGE_HEADER = 8
        private const val LOG_MAGIC = 0x377f0682
        private const val LOG_HEADER = 32

        /** Where the sum over the log's own header stands. */
        private const val LOG_SUM = 24
        private const val FRAME_HEADER = 24

        const val INNER_INDEX = 2
        const val INNER_TABLE = 5
        const val LEAF_INDEX = 10
        const val LEAF_TABLE = 13

        /** Whether a page of a table or an index has its head [at] this place: its kind, its number of rows, and where they begin. */
        fun isTreePage(page: ByteArray, at: Int, size: Int): Boolean {
            val kind = page.u8(at)
            if (kind != INNER_INDEX && kind != INNER_TABLE && kind != LEAF_INDEX && kind != LEAF_TABLE) return false
            val head = at + if (kind == INNER_INDEX || kind == INNER_TABLE) 12 else 8
            val cells = page.u16(at + 3)
            val content = page.u16(at + 5).let { if (it == 0) MOST_SIZE else it }
            return head + 2 * cells <= content && content <= size
        }
    }
}

/** The numbers of rows, a bit for each. A history of years has millions, nearly all in one run. */
internal class RowIds {
    private val blocks = HashMap<Long, LongArray>()
    var size = 0
        private set

    /** The highest of them. */
    var last = Long.MIN_VALUE
        private set

    /** False when [id] was there already. */
    fun add(id: Long): Boolean {
        last = maxOf(last, id)
        val block = blocks.getOrPut(id shr BLOCK_BITS) { LongArray(1 shl BLOCK_BITS - 6) }
        val word = (id shr 6).toInt() and block.size - 1
        val bit = 1L shl (id and 63).toInt()
        if (block[word] and bit != 0L) return false
        block[word] = block[word] or bit
        size++
        return true
    }

    operator fun contains(id: Long): Boolean {
        val block = blocks[id shr BLOCK_BITS] ?: return false
        return block[(id shr 6).toInt() and block.size - 1] and (1L shl (id and 63).toInt()) != 0L
    }

    private companion object {
        const val BLOCK_BITS = 12
    }
}
