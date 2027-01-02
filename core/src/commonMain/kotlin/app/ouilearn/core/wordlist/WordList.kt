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

import app.ouilearn.core.text.PastedError
import app.ouilearn.core.text.cut
import app.ouilearn.core.text.plainLine
import app.ouilearn.core.text.unquoted
import app.ouilearn.core.text.withLineEnds

/** Why a line of a list gives no card. */
sealed interface ListProblem {
    data object NoFrench : ListProblem

    data class TooLong(val length: Int, val most: Int) : ListProblem
}

/** Line [number] of a list: what stands [first] on it, and [second] if it has more. [mark] is a column that only gives the gender. */
data class ListLine(val number: Int, val first: String, val second: String?, val mark: String? = null)

/**
 * A list as the learner pasted or wrote it, one word or expression to a line, with its English after a
 * tab, an equals sign, an arrow, a semicolon, a colon, or a dash or a stroke that has spaces around it.
 */
class WordList private constructor(
    val lines: List<ListLine>,
    val errors: List<PastedError<ListProblem>>,
    /** How many lines there are with something on them. */
    val size: Int,
    /** The most columns a line has besides the two that are used. */
    val leftOut: Int,
    /** Which side the list's own heading says the English is on, or null when it has none. */
    val englishFirst: Boolean?,
) {
    companion object {
        /** More words than anyone learns from one list. At the usual pace they take over two months. */
        const val LINES = 500

        /** A list is kept as a note, so it has the room a note has. */
        const val LENGTH = 40_000

        /** The most either side of a line has. A pasted paragraph is no word to learn. */
        const val SIDE = 300

        internal val FRENCH_NAMES = setOf("french", "français", "francais", "fr", "mot français", "french word", "mot en français")
        internal val ENGLISH_NAMES = setOf("english", "anglais", "en", "translation", "traduction", "meaning", "english translation", "traduction anglaise", "english word", "mot anglais", "mot en anglais")

        /** Columns that can have the English, but not beside one of [ENGLISH_NAMES]. */
        internal val DEFINITION_NAMES = setOf("definition", "définition", "sens")

        /** What the French is also called, when the column beside it is called one of [ENGLISH_NAMES] or [DEFINITION_NAMES]. */
        internal val WORD_NAMES = setOf("mot", "mots", "word", "words", "term", "terme", "vocabulaire", "vocabulary", "expression")

        /** Reads [text]. One with more than [LINES] lines has its [size] and nothing else, since it can't be added. */
        fun read(text: String): WordList {
            val raw = withLineEnds(text).split('\n').map(::unmarked)
            val size = raw.count { it.isNotBlank() }
            if (size > LINES) return WordList(emptyList(), emptyList(), size, 0, null)
            val lines = ArrayList<ListLine>()
            val errors = ArrayList<PastedError<ListProblem>>()
            var leftOut = 0
            var englishFirst: Boolean? = null
            // A tab in front of a line is an empty first cell in a table, and an indent anywhere else.
            val table = raw.any { it.trim().contains('\t') }
            val commas = commasSeparate(raw)
            val numbered = areNumbered(raw)
            fun isHeading(line: String) = line.trimEnd().endsWith(':')
            // In a list where every line ends in a colon, the English is still to be written.
            val headed = raw.any { line -> line.any { it.isLetterOrDigit() } && !isHeading(line) }
            for ((i, line) in raw.withIndex()) {
                if (line.none { it.isLetterOrDigit() }) continue
                val cells = cells(if (table) line else line.trim(), commas, numbered)
                val first = if (cells.size == 1) cells[0].removeSuffix(":").trimEnd() else cells[0]
                val rest = cells.drop(1).filter { it.isNotEmpty() }
                // « un verbe = verb »
                val kind = rest.size == 1 && rest[0].lowercase() in KINDS
                val mark = if (kind) null else rest.firstOrNull { ListedFrench.isMark(it) }
                val others = if (kind) rest else rest.filterNot { ListedFrench.isMark(it) }
                if (lines.isEmpty() && errors.isEmpty() && englishFirst == null && others.isNotEmpty()) {
                    englishFirst = heading(first, others[0])
                    if (englishFirst != null) continue
                }
                // « Here are this week’s words: » stands over them, first or after an empty line. Between two words it is one without its English.
                if (others.isEmpty() && mark == null && headed && isHeading(line) && (lines.isEmpty() || raw[i - 1].isBlank())) continue
                val long = listOfNotNull(first, others.firstOrNull())
                when {
                    first.none { it.isLetterOrDigit() } -> errors += PastedError(i + 1, plainLine(line).cut(SHOWN), ListProblem.NoFrench)
                    long.any { it.length > SIDE } -> errors += PastedError(i + 1, plainLine(line).cut(SHOWN), ListProblem.TooLong(long.maxOf { it.length }, SIDE))
                    else -> {
                        lines += ListLine(i + 1, first, others.firstOrNull(), mark)
                        leftOut = maxOf(leftOut, others.size - 1)
                    }
                }
            }
            return WordList(lines, errors, size, leftOut, englishFirst)
        }

        /** Whether [text], shared from another app, looks like a list and not like something to read. */
        fun isLikely(text: String): Boolean {
            if (ListFile.isTable(text)) return true
            val list = read(text)
            val count = list.lines.size
            if (count < 2 || list.errors.size > count / 10) return false
            if (list.lines.any { maxOf(it.first.length, it.second.orEmpty().length) > LIKELY }) return false
            return list.lines.count { it.second != null } * 2 > count || list.lines.all { it.second == null && it.first.count { c -> c == ' ' } < 4 && it.first.last() !in ".!?" }
        }

        private fun heading(first: String, second: String): Boolean? = when {
            (first.lowercase() in FRENCH_NAMES || first.lowercase() in WORD_NAMES) && (second.lowercase() in ENGLISH_NAMES || second.lowercase() in DEFINITION_NAMES) -> false
            first.lowercase() in ENGLISH_NAMES && second.lowercase() in FRENCH_NAMES -> true
            else -> null
        }

        /**
         * Whether the lines of a list have a comma between the two sides, as some sites export them. They
         * don't in « beau, belle », where both sides start the same, or in « école, l’ ».
         */
        private fun commasSeparate(lines: List<String>): Boolean {
            val written = lines.filter { line -> line.any { it.isLetterOrDigit() } }
            if (written.size < 2 || written.any { line -> '\t' in line || (STRONG + WEAK).any { it in line } }) return false
            // « table, table » says nothing either way.
            val sides = written.map { line -> line.split(',').map { it.trim().lowercase() } }.filterNot { it.size == 2 && it[0] == it[1] }
            val pairs = sides.count { side ->
                side.size == 2 && side.all { it.length > 1 } && side[0].take(2) != side[1].take(2) && side[1].first() !in "-–‑" && !ListedFrench.isArticle(side[1])
            }
            return pairs > 1 && pairs * 10 >= sides.size * 9
        }

        /** Whether the first cells only count the lines: 1, 2, 3. */
        private fun areNumbered(lines: List<String>): Boolean {
            val first = lines.filter { it.isNotBlank() }.map { it.substringBefore('\t', "").trim() }
            return first.size > 1 && first.withIndex().all { (i, cell) -> cell == (i + 1).toString() }
        }

        private fun cells(line: String, commas: Boolean, numbered: Boolean): List<String> {
            if ('\t' in line.trimEnd()) {
                val cells = line.trimEnd().split('\t').map { plain(it) }
                // A table's first column is often only the number of the row.
                val number = (numbered || cells.size > 2) && cells[0].isNotEmpty() && cells[0].all { it.isDigit() || it == '.' } && cells[1].any { it.isLetter() }
                return if (number) cells.drop(1) else cells
            }
            val text = plain(line)
            val at = STRONG.mapNotNull { text.at(it) }.minByOrNull { it.first } ?: WEAK.mapNotNull { text.at(it) }.minByOrNull { it.first } ?: (if (commas) text.at(",") else null) ?: text.tight() ?: return line.trim().split(GAP).map { plain(it) }
            val first = text.take(at.first).trim()
            val rest = text.drop(at.first + at.second).trim()
            // « école - n.f. - school »
            val mark = rest.at(text.substring(at.first, at.first + at.second)) ?: return listOf(first, rest)
            val between = rest.take(mark.first).trim()
            return if (ListedFrench.isMark(between)) listOf(first, between, rest.drop(mark.first + mark.second).trim()) else listOf(first, rest)
        }

        private fun String.at(separator: String): Pair<Int, Int>? = indexOf(separator).takeIf { it >= 0 }?.let { it to separator.length }

        /** « le chat—cat », as Word makes of two hyphens, and « le chat|cat ». At the start of a line it is a bullet or someone speaking. */
        private fun String.tight(): Pair<Int, Int>? = (1 until length - 1).firstOrNull { (this[it] == '—' || this[it] == '|') && this[it - 1] != ' ' && this[it + 1] != ' ' }?.let { it to 1 }

        /**
         * [line] without what stands before its words: the number or the bullet of a list, after which Word
         * writes a tab, the marks of an answer to an email, and the sender of a message copied from a chat.
         * The strokes of a Markdown table become the tabs of one from a spreadsheet.
         */
        private fun unmarked(line: String): String {
            val plain = line.replace('\u00A0', ' ').replace('\u202F', ' ').replace("**", "")
            val text = (if (plain.trimStart().startsWith('>')) unquoted(plain) else plain).replace(SENDER, "")
            val start = text.trimStart()
            if (ROW.matches(start)) return start.trim().removeSurrounding("|").split('|').joinToString("\t") { it.trim() }
            return BULLET.find(start)?.let { start.drop(it.value.length) } ?: text
        }

        /** [text] with plain spaces, and without the quotation marks around all of it. */
        private fun plain(text: String): String {
            val line = plainLine(text)
            return if (line.length > 1 && line.first() == '"' && line.last() == '"') line.substring(1, line.length - 1).trim() else line
        }

        /** « | une valise | suitcase | » */
        private val ROW = Regex("""\|[^|]*\|.*\|\s*""")

        /** « [10:05, 12/01/2027] Prof Martin: », which WhatsApp puts before each message when several are copied. */
        private val SENDER = Regex("""^\s*[\u200E\u200F]?\[(?=[^\]]*\d:\d\d)[\d:/., \-apmAPM]{8,30}] [^:]{1,60}: ?""")

        private val KINDS = setOf("noun", "verb", "adjective", "adverb", "masculine", "feminine")
        private const val SHOWN = 300
        private const val LIKELY = 100

        /** An arrow typed in Word becomes one of its symbol font: the two before the last. */
        private val STRONG = listOf("==>", "-->", "=>", "=", "→", "⇒", "➔", "➜", "⟶", "\uF0E0", "\uF0E8", "->")
        private val WEAK = listOf(";", " - ", " – ", " — ", " − ", " ‒ ", " ― ", " | ", ": ", " :")

        /** Two columns kept apart with spaces alone. */
        private val GAP = Regex(" {3,}")

        /** The last ones are Word's own, in the letters of its symbol fonts, and « o » is its second level. A box to tick can follow: « - [x] ». */
        private val BULLET = Regex("^(?:(?:\\d{1,3}[.)-]|\\(\\d{1,3}\\)|[a-zA-Z]\\)|\\[[ xX]]|[-–—•*·∙▪▫▸►◦‣✓✔✅☑●○■□➢➤❖⁃☐★\uF020-\uF0FF])[ \\t]+(?:\\[[ xX]] )?|o\\t[ \\t]*)")
    }
}
