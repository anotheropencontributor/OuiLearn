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

package app.ouilearn.core.wordlist

import app.ouilearn.core.text.withLineEnds

/** What a file the learner opened holds: a list as [text], one word to a line, or why there is none. */
sealed interface ListFile {
    /** [leftOut] is how many columns the file has besides the French, the English, and what Anki adds. */
    data class Read(val text: String, val leftOut: Int = 0) : ListFile

    /** A spreadsheet or a deck saved as its program's own kind of file, which only that program reads. */
    data object OtherKind : ListFile

    data class TooLarge(val most: Int) : ListFile

    data object Empty : ListFile

    companion object {
        /** Far more than a list that can be added has. */
        const val BYTES = 1_000_000

        /** Reads the first [BYTES] + 1 bytes of the file called [name]. */
        fun read(bytes: ByteArray, name: String): ListFile {
            if (bytes.size > BYTES && !isOtherKind(bytes)) return TooLarge(BYTES)
            val text = textOf(bytes) ?: return OtherKind
            if (text.isBlank()) return Empty
            val kind = name.substringAfterLast('.', "").lowercase()
            return if (kind == "csv" || kind == "tsv" || isTable(text)) table(text) else Read(text.trim('\n'))
        }

        /** The text of a file with these [bytes], or null when it holds something else. */
        fun textOf(bytes: ByteArray): String? = if (isOtherKind(bytes)) null else withLineEnds(decode(bytes)).takeIf { '\u0000' !in it && !isMarkup(it) }

        /** Whether [text] is a page for a browser, which Excel and Google Sheets save too, or the one WordPad and TextEdit write with their own marks. */
        private fun isMarkup(text: String): Boolean = text.take(200).trimStart('\uFEFF', '\n', ' ', '\t').let { start -> MARKUP.any { start.startsWith(it, ignoreCase = true) } }

        /** Whether [text] was exported by a program, with marks of its own that a learner doesn't write. */
        fun isTable(text: String): Boolean {
            val start = text.trimStart('\uFEFF', '\n', ' ')
            return HEADERS.any { start.startsWith(it, ignoreCase = true) } || ('\t' in text && (HTML.containsMatchIn(text) || SPLIT_CELL.containsMatchIn(text) || ('\n' in start && hasMoreColumns(start.substringBefore('\n')))))
        }

        /** Whether [line] names the French, the English, and more: cells copied from a spreadsheet with their headings. */
        private fun hasMoreColumns(line: String): Boolean {
            val names = line.split('\t').map { it.trim() }
            return names.size > 2 && columnsOf(names, names.indices.toList()) != null
        }

        /** The list in [text], a table as Anki, Quizlet, or a spreadsheet saves one. */
        fun table(text: String): ListFile {
            val headers = HashMap<String, String>()
            val whole = withLineEnds(text).trimStart('\uFEFF', '\n')
            var at = 0
            // Worked out for the first line that needs it. Doing it again for each of thousands would take minutes.
            var guess: Char? = null
            while (whole.getOrNull(at) == '#' || whole.startsWith("sep=", at, ignoreCase = true)) {
                val end = whole.indexOf('\n', at).let { if (it < 0) whole.length else it }
                val line = whole.substring(at, end)
                if (line.startsWith('#')) {
                    val row = canBeRow(line) && (headers["separator"]?.let(::separatorNamed) ?: guess ?: separatorOf(whole.substring(at)).also { guess = it }) in line
                    if (row) break
                    if (':' in line) headers[line.drop(1).substringBefore(':').trim().lowercase()] = line.substringAfter(':')
                } else {
                    headers["separator"] = line.drop(4).trim()
                }
                at = minOf(end + 1, whole.length)
            }
            val rest = whole.substring(at)
            val separator = headers["separator"]?.let(::separatorNamed) ?: separatorOf(rest)
            val rows = rows(rest, separator).filter { row -> row.any { it.isNotBlank() } }
            if (rows.isEmpty()) return Empty
            val ankis = listOf("tags column", "deck column", "notetype column", "guid column").mapNotNull { headers[it]?.trim()?.toIntOrNull()?.minus(1) }.toSet()
            val html = headers["html"]?.trim() == "true" || HTML.containsMatchIn(rest)
            val columns = (0 until rows.maxOf { it.size }).filter { c -> c !in ankis && rows.any { it.getOrNull(c)?.isNotBlank() == true } }
            val names = headers["columns"]?.let { rows(it, separator).firstOrNull() } ?: rows.first()
            // « gare;nf;station » and « 1;gare;station »: a column of genders is passed on as one, and numbers aren't words.
            fun cells(column: Int) = rows.mapNotNull { row -> row.getOrNull(column)?.trim()?.takeIf { it.isNotEmpty() } }
            val marks = columns.firstOrNull { c -> cells(c).partition(ListedFrench::isMark).let { (marks, rest) -> marks.size > rest.size || (columns.size > 2 && marks.isNotEmpty() && rest.size == 1) } }
            val others = columns.filter { it != marks }
            val words = others.filterNot { c ->
                val (named, numbers) = cells(c).partition { cell -> cell.any { it.isLetter() } }
                others.size > 2 && numbers.isNotEmpty() && named.size <= 1
            }
            val named = columnsOf(names, words)
            val (first, second) = named ?: (words.getOrNull(0) to words.getOrNull(1))
            val out = rows.mapIndexedNotNull { i, row ->
                fun cell(column: Int?, between: String) = column?.let { row.getOrNull(it) }.orEmpty().let { if (html) withoutHtml(it, between) else it }
                    .split('\n').map { it.replace('\t', ' ').trim() }.filter { it.isNotEmpty() }.joinToString(between)
                val one = cell(first, " ")
                val two = cell(second, "; ")
                // Over a column of genders, « m/f » is a heading.
                val mark = cell(marks, " ").takeIf { ListedFrench.isMark(it) && (i > 0 || named == null) }.orEmpty()
                if (one.isEmpty() && two.isEmpty()) null else "$one\t$two\t$mark".trimEnd('\t')
            }
            return if (out.isEmpty()) Empty else Read(out.joinToString("\n"), leftOut = (others.size - 2).coerceAtLeast(0))
        }

        /** Whether [line] may be « #1,gare,station », or a word of the learner's own that starts with #, where Anki's headers and comments stand. */
        private fun canBeRow(line: String): Boolean =
            line.length > 1 && !line.startsWith("# ") && HEADERS.none { line.startsWith(it, ignoreCase = true) }

        /** The columns called French and English, if there are both. */
        private fun columnsOf(names: List<String>, columns: List<Int>): Pair<Int, Int>? {
            fun named(called: Set<String>) = columns.firstOrNull { names.getOrNull(it)?.trim()?.lowercase() in called }
            val english = named(WordList.ENGLISH_NAMES) ?: named(WordList.DEFINITION_NAMES) ?: return null
            return (named(WordList.FRENCH_NAMES) ?: named(WordList.WORD_NAMES))?.let { it to english }
        }

        /** Zip (Excel, Numbers, Anki), the older Office files, PDF, and SQLite. */
        private fun isOtherKind(bytes: ByteArray): Boolean = OTHER_KINDS.any { start -> bytes.size >= start.size && start.indices.all { bytes[it] == start[it] } }

        /** Excel saves a list in the letters of Windows or, on a Mac, in those of the first Macs, or in UTF-16 as "Unicode text". */
        private fun decode(bytes: ByteArray): String {
            fun starts(vararg start: Int) = bytes.size >= start.size && start.indices.all { bytes[it] == start[it].toByte() }
            return when {
                starts(0xEF, 0xBB, 0xBF) -> bytes.decodeToString(3)
                starts(0xFF, 0xFE) -> utf16(bytes, high = 1)
                starts(0xFE, 0xFF) -> utf16(bytes, high = 0)
                else -> try {
                    bytes.decodeToString(throwOnInvalidSequence = true)
                } catch (_: CharacterCodingException) {
                    oneLetterBroken(bytes) ?: if (isMac(bytes)) inLetters(bytes, ::mac) else inLetters(bytes, ::windows)
                }
            }
        }

        private fun inLetters(bytes: ByteArray, letter: (Int) -> Char): String = buildString(bytes.size) { for (b in bytes) append(letter(b.toInt() and 0xFF)) }

        /** UTF-8 that was damaged in a few places, or null. Accents in other letters hardly ever look like UTF-8. */
        private fun oneLetterBroken(bytes: ByteArray): String? = bytes.decodeToString().takeIf { text ->
            text.count { it in 'À'..'ſ' || it in '\u2010'..'\u20AC' } > text.count { it == '\uFFFD' }
        }

        /** Whether the accents are where a Mac has them. In the letters of Windows, hardly anything is there. */
        private fun isMac(bytes: ByteArray): Boolean {
            fun count(letters: String, code: (Char) -> Int) = letters.map(code).toSet().let { codes -> bytes.count { (it.toInt() and 0xFF) in codes } }
            return count(FRENCH_ON_MAC) { MAC.indexOf(it) + 0x80 } > count("àâçèéêëîïôùû") { it.code }
        }

        private fun mac(code: Int): Char = if (code >= 0x80) MAC[code - 0x80] else code.toChar()

        private fun utf16(bytes: ByteArray, high: Int): String = buildString(bytes.size / 2) {
            for (i in 2 until bytes.size - 1 step 2) append((((bytes[i + high].toInt() and 0xFF) shl 8) or (bytes[i + 1 - high].toInt() and 0xFF)).toChar())
        }

        private fun windows(code: Int): Char = if (code in 0x80..0x9F) WINDOWS[code - 0x80] else code.toChar()

        private fun separatorNamed(name: String): Char? = when (name.trim().lowercase()) {
            "tab" -> '\t'
            "comma" -> ','
            "semicolon" -> ';'
            "colon" -> ':'
            "pipe" -> '|'
            "space" -> ' '
            else -> name.trim().singleOrNull() ?: name.singleOrNull()
        }

        /** The one that most rows have. Excel in French writes a semicolon where Excel in English writes a comma. */
        private fun separatorOf(text: String): Char =
            listOf('\t', ';', ',', '|').maxBy { c -> rows(text, c).count { it.size > 1 } }

        /** [text] in rows of cells. A cell in quotation marks can hold the [separator], line ends, and marks written twice. */
        private fun rows(text: String, separator: Char): List<List<String>> {
            val rows = ArrayList<List<String>>()
            var row = ArrayList<String>()
            var i = 0
            while (i <= text.length) {
                val end = if (text.getOrNull(i) == '"') quoteEnd(text, i, separator) else null
                val stop = if (end != null) end + 1 else (i until text.length).firstOrNull { text[it] == separator || text[it] == '\n' } ?: text.length
                row += if (end != null) text.substring(i + 1, end).replace("\"\"", "\"") else text.substring(i, stop)
                if (stop >= text.length || text[stop] == '\n') {
                    rows += row
                    row = ArrayList()
                }
                i = stop + 1
            }
            return rows
        }

        /** Where the cell that opens with a mark at [start] closes, or null for a mark that only belongs to the words. */
        private fun quoteEnd(text: String, start: Int, separator: Char): Int? {
            var i = start + 1
            val last = minOf(text.length, start + LONGEST_CELL)
            while (i < last) {
                if (text[i] != '"') {
                    i++
                } else if (text.getOrNull(i + 1) == '"') {
                    i += 2
                } else {
                    val next = text.getOrNull(i + 1)
                    return i.takeIf { next == null || next == separator || next == '\n' }
                }
            }
            return null
        }

        private fun withoutHtml(text: String, between: String): String =
            text.replace(SOUND, "").replace(BREAK, between).replace(TAG, "").replace(ENTITY) { m ->
                val name = m.groupValues[1]
                when {
                    name.startsWith("#x", ignoreCase = true) -> letter(name.drop(2).toIntOrNull(16)) ?: m.value
                    name.startsWith('#') -> letter(name.drop(1).toIntOrNull()) ?: m.value
                    else -> ENTITIES[name] ?: m.value
                }
            }.trim().removeSuffix(between.trim()).trim()

        private fun letter(code: Int?): String? = code?.takeIf { it in 1..0xD7FF || it in 0xE000..0xFFFD }?.toChar()?.toString()

        private const val LONGEST_CELL = 5_000
        private val HEADERS = listOf("#separator:", "#html:", "#columns:", "#notetype", "#deck", "#tags", "#guid", "sep=")
        private val HTML = Regex("""</?(?:br|div|b|i|u|span|p|em|strong|font|small|ul|li|img|a)\b[^<>]*>|&(?:nbsp|amp|quot|lt|gt|#\d{1,5});""", RegexOption.IGNORE_CASE)

        /** A cell with a line end in it, which a spreadsheet copies in quotation marks. */
        private val SPLIT_CELL = Regex("(?:^|[\\t\\n])\"[^\"\\t\\n]*\\n[^\"\\t]*\"(?:[\\t\\n]|$)")
        private val BREAK = Regex("""<br\b[^<>]*>|</div>|</p>|</li>""", RegexOption.IGNORE_CASE)
        private val TAG = Regex("<[^<>]*>")
        private val SOUND = Regex("""\[sound:[^\[\]]*]""")
        private val ENTITY = Regex("&(#[0-9]{1,5}|#[xX][0-9a-fA-F]{1,4}|[a-zA-Z]{2,8});")
        private val ENTITIES = mapOf(
            "nbsp" to " ", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "rsquo" to "’", "laquo" to "«", "raquo" to "»",
            "agrave" to "à", "acirc" to "â", "ccedil" to "ç", "egrave" to "è", "eacute" to "é", "ecirc" to "ê", "euml" to "ë",
            "icirc" to "î", "iuml" to "ï", "ocirc" to "ô", "ugrave" to "ù", "ucirc" to "û", "oelig" to "œ",
        )
        private val OTHER_KINDS = listOf(
            byteArrayOf(0x50, 0x4B, 0x03, 0x04), byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte()), "%PDF".encodeToByteArray(), "SQLite format".encodeToByteArray(),
        )

        private val MARKUP = listOf("{\\rtf", "<!doctype html", "<html")

        /** The upper half of Mac OS Roman. */
        private const val MAC = "ÄÅÇÉÑÖÜáàâäãåçéèêëíìîïñóòôöõúùûü†°¢£§•¶ß®©™´¨≠ÆØ∞±≤≥¥µ∂∑∏π∫ªºΩæø¿¡¬√ƒ≈∆«»…\u00A0ÀÃÕŒœ–—“”‘’÷◊ÿŸ⁄€‹›ﬁﬂ‡·‚„‰ÂÊÁËÈÍÎÏÌÓÔ\uF8FFÒÚÛÙıˆ˜¯˘˙˚¸˝˛ˇ"

        /** Without those that stand where Windows has its quotation marks, its bullet, and ™. */
        private const val FRENCH_ON_MAC = "àâçéèêùû’"

        /** What Windows-1252 has where Latin-1 has none: 0x80 to 0x9F. */
        private const val WINDOWS = "€\u0081‚ƒ„…†‡ˆ‰Š‹Œ\u008DŽ\u008F\u0090‘’“”•–—˜™š›œ\u009DžŸ"
    }
}
