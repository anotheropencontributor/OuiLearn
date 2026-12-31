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

package app.ouilearn.core.reading

import app.ouilearn.core.deck.Level
import app.ouilearn.core.reading.OwnText.Companion.shortened
import app.ouilearn.core.text.PastedError
import app.ouilearn.core.text.isEndLine
import app.ouilearn.core.text.marksBefore
import app.ouilearn.core.text.pastedLines
import app.ouilearn.core.text.startsLine
import app.ouilearn.core.text.unquoted

/** What is wrong with a line of a text in the form, or with all of it. */
sealed interface TextProblem {
    /** [level] isn't one of the six. */
    data class NoSuchLevel(val level: String) : TextProblem

    /** The line starts with a [word] that the form doesn't have, as `picture |` does. */
    data class NoSuchWord(val word: String) : TextProblem

    /** The line of [word] is there already. */
    data class Twice(val word: String) : TextProblem

    /** What follows [word] has [length] characters, and can have [most]. */
    data class LineTooLong(val word: String, val length: Int, val most: Int) : TextProblem

    /** English that has no French above it, or a paragraph that has English already. */
    data object EnglishAlone : TextProblem

    data object NoTitle : TextProblem

    /** There is no `:end`, so the rest may be missing. */
    data object NoEnd : TextProblem

    /** No paragraph in French. Nothing is left to add. */
    data object NoFrench : TextProblem

    /** The whole text has [length] characters. Nothing of it can be added. */
    data class TooLong(val length: Int) : TextProblem

    /** There are [count] more errors than are named one by one. */
    data class More(val count: Int) : TextProblem
}

/** What [OwnTextForm.read] found in a message. */
sealed interface SharedText {
    /** The [text] as far as it could be read, and what couldn't. It is null when nothing is left to add. */
    data class Read(val text: OwnText?, val errors: List<PastedError<TextProblem>> = emptyList()) : SharedText {
        /** How many errors there are, with those that [errors] doesn't name. */
        val wrong: Int get() = errors.sumOf { (it.problem as? TextProblem.More)?.count ?: 1 }
    }

    /** The text is of a form that only a later version of the app reads. */
    data object Newer : SharedText

    /** There is no text in this form in the message. */
    data object None : SharedText
}

/**
 * A text the learner added, as lines that a person or a program can write, which is how it is shared
 * and saved:
 *
 * ```
 * OuiLearn-text:1:
 * title | Une fin de semaine à Québec
 * title in English | A Weekend in Québec City
 * level | A2
 * from | Written for French 102
 * Samedi matin, notre classe a pris l’autobus pour Québec.
 * en | On Saturday morning, our class took the bus to Québec City.
 * :end
 * ```
 *
 * A paragraph is one line, with its English under it. The app writes `fr |` before each French one.
 * Then a line that starts with no word goes on from the one above, so an email program that breaks long
 * lines changes nothing. One that starts with a word the form doesn't have is an error all the same. A
 * line that starts with `|` is the next line of the same paragraph, as in a verse.
 *
 * Messages people have kept are in this form, so what it reads now it always has to read.
 *
 * A message has the number of its form. A saved text has none, so a later version that saves more starts
 * those lines with `+`, as in `+ question | Où sont-ils ?`. This version keeps them after the paragraphs.
 */
object OwnTextForm {
    private const val START = "OuiLearn-text:"
    private const val END = ":end"
    private const val FORM = "1"

    const val TITLE = "title"
    const val TITLE_EN = "title in English"
    const val LEVEL = "level"
    const val FROM = "from"
    const val FRENCH = "fr"
    const val ENGLISH = "en"

    /** [text] as a message to send. */
    fun write(text: OwnText): String = "$START$FORM:\n$TITLE | ${text.title}\n${lines(text)}\n$END"

    /** [text] as it is saved in a note, without the title, which is the note's own. */
    fun saved(text: OwnText): String = (listOf(lines(text)) + text.later).joinToString("\n")

    /** The text that [saved] made of [title] and [lines]. Whatever has been changed since, none of the words are left out. */
    fun ofSaved(title: String, lines: String): OwnText {
        val read = Reader(pastedLines(lines), keepAll = true)
        val paragraphs = read.paragraphs.ifEmpty { listOf(OwnParagraph(title)) }
        return OwnText(title.ifBlank { OwnText.titleOf(paragraphs) }, paragraphs, read.titleEn, read.level, read.from, read.later)
    }

    private fun lines(text: OwnText): String = buildList {
        text.titleEn?.let { add("$TITLE_EN | $it") }
        text.level?.let { add("$LEVEL | ${it.name}") }
        text.from?.let { add("$FROM | $it") }
        for (it in text.paragraphs) {
            add("$FRENCH | ${it.fr.replace("\n", "\n| ")}")
            it.en?.let { en -> add("$ENGLISH | ${en.replace("\n", "\n| ")}") }
        }
    }.joinToString("\n")

    /** Whether [message] has a text in this form in it, whole or not, or in a later one. */
    fun isIn(message: String): Boolean = BEGINS.containsMatchIn(message)

    /** The first text in [message]. */
    fun read(message: String): SharedText = readAll(message, 1).firstOrNull() ?: SharedText.None

    /** The texts in [message], such as those a routine names, at most [most]. */
    fun readAll(message: String, most: Int): List<SharedText> {
        // A text or the errors sent back about one can name the first line in a sentence.
        val starts = BEGINS.findAll(message).filter { startsLine(message, it.range.first) }.take(most + 1).toList()
            .ifEmpty { BEGINS.findAll(message).take(most + 1).toList() }
        return starts.take(most).mapIndexed { i, start ->
            val from = start.range.first
            val end = starts.getOrNull(i + 1)?.range?.first?.let { it - marksBefore(message, it).length } ?: message.length
            if (start.groupValues[1] != FORM) SharedText.Newer else readOne(message.substring(from, end), marksBefore(message, from))
        }
    }

    /** [part] of a message from the first line of a text on. In an answer to an email [quoted] is what stands before each line. */
    private fun readOne(part: String, quoted: String): SharedText {
        // Far more than a text can have, so that a message of any length is read in a moment.
        val whole = part.length <= MOST_READ
        val all = pastedLines(part.take(MOST_READ)).map { if ('>' in quoted) unquoted(it) else it }
        val end = all.indexOfFirst(::isEndLine)
        // Whatever a program has put behind the first line is read as one of its own.
        val first = BEGINS.replaceFirst(all.first(), "").takeIf { rest -> rest.any { it.isLetterOrDigit() } }.orEmpty()
        val read = Reader(listOf(first) + all.subList(1, if (end < 0) all.size else end), keepAll = false)
        val errors = read.errors.toMutableList()
        val length = if (whole) 0 else part.length
        val paragraphs = read.paragraphs
        val text = OwnText(read.title ?: OwnText.titleOf(paragraphs), paragraphs, read.titleEn, read.level, read.from)
        val long = maxOf(length, saved(text).length)
        if (long > OwnText.LENGTH) return SharedText.Read(null, listOf(PastedError(null, "", TextProblem.TooLong(long))))
        if (!read.hasTitle) errors += PastedError(1, all.first(), TextProblem.NoTitle)
        if (end < 0) {
            val last = all.indexOfLast { it.isNotEmpty() }
            errors += PastedError(last + 1, all[last], TextProblem.NoEnd)
        }
        if (paragraphs.isEmpty()) errors += PastedError(null, "", TextProblem.NoFrench)
        // An error of a line and a missing end can be on the same one.
        val named = errors.sortedBy { it.line ?: 0 }.take(PastedError.MOST).map { it.copy(at = it.at.shortened(PastedError.MOST_AT)) }
        val more = if (errors.size > named.size) listOf(PastedError(null, "", TextProblem.More(errors.size - named.size))) else emptyList()
        return SharedText.Read(text.takeIf { paragraphs.isNotEmpty() }, named + more)
    }

    /**
     * The text of a field to change [text] in. A line without a word is French, and an empty one ends
     * the paragraph. English keeps its word.
     */
    fun toField(text: OwnText): String = text.paragraphs.joinToString("\n\n") { it.fr + it.en?.let { en -> "\n$ENGLISH | $en" }.orEmpty() }

    /**
     * The paragraphs of what was pasted or written in a field: those between empty lines, or each line
     * when there are none. With [joined] the lines of a PDF are put together where the sentence clearly
     * goes on. A text that was here before comes from [toField], so only an empty line parts its paragraphs.
     */
    fun ofField(field: String, joined: Boolean): List<OwnParagraph> {
        val lines = pastedLines(field).dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
        val apart = !joined || lines.any { it.isEmpty() }
        val out = ArrayList<Pair<StringBuilder, StringBuilder>>()
        var open = false
        var english = false
        for ((i, line) in lines.withIndex()) {
            val given = ENGLISH_LINE.matchEntire(line)?.groupValues?.get(1)?.trim()
            val last = out.lastOrNull()
            when {
                line.isEmpty() -> {
                    open = false
                    english = false
                }
                given != null && last != null && last.second.isEmpty() -> {
                    last.second.append(given)
                    open = true
                    english = given.isNotEmpty()
                }
                given != null && last != null && open && english && apart && ENGLISH_LINE.matches(lines[i - 1]) ->
                    // An English line with nothing in it isn't kept when the text is saved either.
                    if (given.isNotEmpty()) last.second.append('\n').append(given)
                // The line above another English one is the French it goes under.
                given != null && last != null && open && english && apart -> {
                    last.second.setLength(last.second.length - lines[i - 1].length - 1)
                    out += StringBuilder(lines[i - 1]) to StringBuilder(given)
                    english = given.isNotEmpty()
                }
                open && last != null && english && apart -> last.second.append('\n').append(line)
                open && last != null && !english && joined && goesOn(lines[i - 1], line) -> last.first.append(' ').append(line)
                open && last != null && !english && apart -> last.first.append('\n').append(line)
                else -> {
                    out += StringBuilder(line) to StringBuilder()
                    open = true
                    english = false
                }
            }
        }
        return out.map { (fr, en) -> OwnParagraph(fr.toString(), en.toString().ifEmpty { null }) }
    }

    /**
     * The title over what was pasted in a field: its first line, where an empty one follows and more
     * after that, and it doesn't end as a sentence does. Its English is the title in English, so where
     * that couldn't be one, it is a paragraph like the others.
     */
    fun headingOf(field: String): OwnParagraph? {
        val lines = pastedLines(field).dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
        val first = lines.firstOrNull() ?: return null
        if (lines.none { it.isEmpty() } || first.length > OwnText.TITLE || first.last() in ".?!…,;:" || '|' in first) return null
        val paragraphs = ofField(field, joined = true)
        return paragraphs.first().takeIf { paragraphs.size > 1 && it.fr == first && it.en.orEmpty().length <= OwnText.TITLE && '\n' !in it.en.orEmpty() }
    }

    /** Whether [next] is the same sentence as the line before it, broken only because the page was full. */
    private fun goesOn(line: String, next: String): Boolean =
        line.length >= FULL_LINE && next.first().isLowerCase() && (line.last().isLetterOrDigit() || line.last() in ",'’)»") && !ENGLISH_LINE.matches(line)

    /** Reads the lines between the first and the last. With [keepAll] what can't be used is French, instead of an error. */
    private class Reader(lines: List<String>, private val keepAll: Boolean) {
        var title: String? = null
        var titleEn: String? = null
        var level: Level? = null
        var from: String? = null
        var hasTitle = false
        val paragraphs = ArrayList<OwnParagraph>()
        val later = ArrayList<String>()
        val errors = ArrayList<PastedError<TextProblem>>()

        /** Whether French has its word too, so that a line without one was only broken off. */
        private val marked = lines.any { word(it)?.first == FRENCH }
        private val seen = HashSet<String>()

        /** What the last line and those that go on from it say so far, and what keeps it once it is whole. */
        private var open: StringBuilder? = null
        private var keep: (String) -> Unit = {}

        /** Whether that line was French, so that English can go under it. */
        private var underFrench = false

        /** Whether that line couldn't be used, so that what was broken off it can't be either. */
        private var failed = false

        init {
            for ((i, line) in lines.withIndex()) if (line.isNotEmpty()) read(line, i + 1)
            close()
        }

        private fun begin(text: String, keep: (String) -> Unit) {
            open = StringBuilder(text)
            failed = false
            this.keep = keep
        }

        private fun close() {
            open?.let { keep(it.toString().trim()) }
            open = null
        }

        private fun error(line: Int, at: String, problem: TextProblem) {
            val i = errors.size
            errors += PastedError(line, at, problem)
            begin(at) { errors[i] = errors[i].copy(at = it) }
            failed = true
        }

        private fun read(line: String, number: Int) {
            if (keepAll && LATER.containsMatchIn(line)) {
                close()
                begin(line) { later += it.replace("\n", "\n| ") }
                return
            }
            val (word, rest) = word(line) ?: (null to line)
            val above = open
            // A word alone says nothing, unless what follows it was broken off.
            if (word == "" && rest.isEmpty() || rest.isEmpty() && word in WORDS && !(marked && word !in HEADERS)) return
            if (above != null && (word == "" || word == null && marked)) {
                if (word == "" && !failed) above.append('\n').append(rest) else above.append(' ').append(line)
                return
            }
            close()
            val under = underFrench
            underFrench = false
            when {
                word == null || word == "" || word == FRENCH -> french(rest)
                word == ENGLISH -> english(line, rest, number, under)
                word in HEADERS -> header(word, rest, line, number)
                keepAll -> french(line)
                else -> error(number, line, TextProblem.NoSuchWord(line.substringBefore('|').trim()))
            }
        }

        private fun french(text: String) {
            underFrench = true
            begin(text) { if (it.isNotEmpty()) paragraphs += OwnParagraph(it) }
        }

        private fun english(line: String, text: String, number: Int, under: Boolean) {
            val last = paragraphs.lastOrNull()
            when {
                last != null && last.en == null && under -> begin(text) { paragraphs[paragraphs.lastIndex] = last.copy(en = it.ifEmpty { null }) }
                keepAll -> french(line)
                else -> error(number, line, TextProblem.EnglishAlone)
            }
        }

        private fun header(word: String, text: String, line: String, number: Int) {
            if (word == TITLE) hasTitle = true
            if (!seen.add(word)) return if (keepAll) french(line) else error(number, line, TextProblem.Twice(NAMES.getValue(word)))
            if (word == LEVEL) {
                level = Level.entries.firstOrNull { it.name.equals(text, ignoreCase = true) }
                if (level == null) if (keepAll) french(line) else error(number, line, TextProblem.NoSuchLevel(text))
                return
            }
            val most = if (word == FROM) OwnText.FROM else OwnText.TITLE
            fun store(value: String) {
                val fits = value.length <= most
                when (word) {
                    TITLE -> title = value.shortened(most)
                    FROM -> from = value.takeIf { fits || keepAll }
                    else -> titleEn = value.takeIf { fits || keepAll }
                }
                if (!fits && !keepAll) errors += PastedError(number, line, TextProblem.LineTooLong(NAMES.getValue(word), value.length, most))
            }
            // In a text that was written by hand the line after this one is French.
            if (marked) begin(text, ::store) else store(text)
        }

        /** The word that [line] starts with, in small letters, and what follows it, or null for a line without one. */
        private fun word(line: String): Pair<String, String>? {
            val at = line.indexOf('|')
            if (at < 0 || at > LONGEST_WORD) return null
            // Chat apps and web pages put no-break spaces here, which `\s` leaves out on some systems.
            val word = line.take(at).map { if (it.isWhitespace()) ' ' else it }.joinToString("").trim().lowercase().replace(SPACES, " ")
            if (word.any { !it.isLetter() && it != ' ' } || word.count { it == ' ' } > 2) return null
            return word to line.substring(at + 1).trim()
        }
    }

    private val NAMES = listOf(TITLE, TITLE_EN, LEVEL, FROM).associateBy { it.lowercase() }
    private val HEADERS = NAMES.keys
    private val WORDS = HEADERS + FRENCH + ENGLISH
    private val SPACES = Regex(" +")
    private val LATER = Regex("""^\+\s?\p{L}[^|]*\|""")
    private val ENGLISH_LINE = Regex("""$ENGLISH\s*\|(.*)""", RegexOption.IGNORE_CASE)

    /** The first line. Programs change a hyphen to a dash. */
    private val BEGINS = Regex("""OuiLearn(?:(?![\p{L}\d:])[\s\S]){0,3}text[\s\u00A0\u202F]?:[\s\u00A0\u202F]?(\d+)[\s\u00A0\u202F]?:""", RegexOption.IGNORE_CASE)

    private const val LONGEST_WORD = 30
    private const val FULL_LINE = 45
    private const val MOST_READ = 200_000
}
