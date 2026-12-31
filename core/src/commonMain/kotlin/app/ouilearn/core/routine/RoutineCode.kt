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

package app.ouilearn.core.routine

/** What [RoutineCode.read] found in a text. */
sealed interface SharedRoutine {
    /** A routine's name, steps, and days. [unknown] steps were left out, as a later version of the app knows them. */
    data class Read(val routine: Routine, val unknown: Int = 0) : SharedRoutine

    /** The routine is in weeks, as lines that [CourseForm] reads. */
    data object InWeeks : SharedRoutine

    /** There is a code, but some of it is missing or was changed. */
    data object Damaged : SharedRoutine

    /** The code is of a form that only a later version of the app reads. */
    data object Newer : SharedRoutine

    /** There is no code in the text. */
    data object None : SharedRoutine
}

/**
 * A routine as a code at the end of a message: `OuiLearn-routine:1:` and letters and digits, up to `:end`.
 *
 * It holds the name, the steps with their days, and the date a lesson or text waits for, and nothing about
 * the learner: no level, daily goal, new words a day, long-term goals, or reminders. Email programs wrap
 * long lines, put quote marks before them, and change dashes and underscores, so the code has only letters,
 * digits, and colons, and everything else is passed over when it is read. Four bytes at its end say whether
 * all of it is there.
 *
 * The codes are in messages people have kept, so this form and the letters of the steps never change.
 */
object RoutineCode {
    private const val START = "OuiLearn-routine:"
    private const val END = ":end"
    private const val FORM = "1"

    /** The letter of each kind of step. */
    private val LETTERS = mapOf(
        RoutineKind.Reviews to 'R',
        RoutineKind.NewWords to 'N',
        RoutineKind.LeOuLa to 'G',
        RoutineKind.Conjugation to 'C',
        RoutineKind.Expressions to 'E',
        RoutineKind.Constructions to 'K',
        RoutineKind.LinkingWords to 'W',
        RoutineKind.SmallWords to 'P',
        RoutineKind.WhichTense to 'H',
        RoutineKind.Lessons to 'L',
        RoutineKind.Readings to 'X',
        RoutineKind.Culture to 'U',
        RoutineKind.Mistakes to 'M',
        RoutineKind.Situations to 'S',
        RoutineKind.Topic to 'T',
        RoutineKind.NamedLesson to 'l',
        RoutineKind.NamedText to 'x',
    )
    private val KINDS = LETTERS.entries.associate { (kind, letter) -> letter to kind }

    fun write(routine: Routine): String {
        val lines = listOf(routine.name.orEmpty(), daysText(routine.days)) + routine.items.map(::line)
        return write(lines.joinToString("\n"))
    }

    /** The code that holds [text], as it is. */
    internal fun write(text: String): String {
        val bytes = text.encodeToByteArray()
        return START + FORM + ":" + toLetters(bytes + checksum(bytes)) + END
    }

    /**
     * `C10|PasseCompose|246`: the kind and the amount, what narrows it, and its days. A lesson or text
     * can have the date of its day after that, as an epoch day. What is missing at the end is the usual.
     */
    private fun line(item: RoutineItem): String {
        val amount = if (item.kind.linked || item.kind.named) "" else item.target.toString()
        val date = item.from?.takeIf { item.kind.named && it in DATES } ?: ""
        return "${LETTERS.getValue(item.kind)}$amount|${item.of.orEmpty()}|${item.days?.let(::daysText).orEmpty()}|$date".trimEnd('|')
    }

    private fun daysText(days: Set<Int>) = days.sorted().joinToString("")

    /** Whether [text] has a code in it, whole or not. */
    fun isIn(text: String): Boolean = BEGINS.containsMatchIn(plain(text))

    /** The code in [text] that [read] goes by, alone, for a page to be opened with. It is never longer than a code can be. */
    fun find(text: String): String? {
        val plain = plain(text)
        // Lines can't be read without the signs between their parts, so of those it has only the start.
        if (isInWeeks(plain)) return "$START${CourseForm.FORM}:"
        val code = best(plain)?.first ?: BEGINS.find(plain)?.let { plain.substring(it.range.first) } ?: return null
        return START + code.drop(PLAIN_START.length).take(MAX_LENGTH)
    }

    fun read(text: String): SharedRoutine {
        val plain = plain(text)
        if (isInWeeks(plain)) return if (CourseForm.isIn(text)) SharedRoutine.InWeeks else SharedRoutine.Damaged
        best(plain)?.let { return it.second }
        // Only the first form is known to be one word of letters and digits with an end.
        val form = BEGINS.find(plain)?.groupValues?.get(1) ?: return SharedRoutine.None
        return if (form == FORM) SharedRoutine.Damaged else SharedRoutine.Newer
    }

    /** Whether the newest routine of [plain] is in the form of [CourseForm]. */
    private fun isInWeeks(plain: String) = BEGINS.find(plain)?.groupValues?.get(1) == CourseForm.FORM

    /**
     * The first code of [plain] that can be read, with what it holds, or the first of all when none can.
     * A thread of messages can have several, with the newest at the top.
     */
    private fun best(plain: String): Pair<String, SharedRoutine>? {
        val codes = WHOLE.findAll(plain).take(MAX_CODES)
            .map { code -> code.value to if (code.groupValues[1] == FORM) decode(code.groupValues[2]) else SharedRoutine.Newer }
        var first: Pair<String, SharedRoutine>? = null
        for (code in codes) {
            if (code.second is SharedRoutine.Read) return code
            if (first == null) first = code
        }
        return first
    }

    private fun decode(letters: String): SharedRoutine {
        val bytes = (if (letters.length > MAX_LENGTH) null else fromLetters(letters)) ?: return SharedRoutine.Damaged
        if (bytes.size <= CHECK_BYTES) return SharedRoutine.Damaged
        val text = bytes.copyOf(bytes.size - CHECK_BYTES)
        if (!checksum(text).contentEquals(bytes.copyOfRange(text.size, bytes.size))) return SharedRoutine.Damaged
        val lines = text.decodeToString().split('\n')
        val steps = lines.drop(2).filter { it.isNotBlank() }
        val items = steps.mapNotNull(::item)
        val routine = Routine(
            name = lines[0].takeUnless { LINK.containsMatchIn(it) },
            days = daysOf(lines.getOrElse(1) { "" }) ?: Routine.ALL_DAYS,
            items = items,
        ).sanitized()
        return SharedRoutine.Read(routine, unknown = steps.size - items.size)
    }

    private fun item(line: String): RoutineItem? {
        val parts = line.split('|')
        val kind = KINDS[parts[0].firstOrNull() ?: return null] ?: return null
        val of = parts.getOrNull(1)?.ifEmpty { null }
        val from = parts.getOrNull(3)?.toLongOrNull()?.takeIf { it in DATES }
        return RoutineItem(kind, parts[0].drop(1).toIntOrNull() ?: kind.suggested, of, parts.getOrNull(2)?.let(::daysOf), from = from).sanitized()
    }

    private fun daysOf(text: String): Set<Int>? = text.mapNotNull { it.digitToIntOrNull() }.filter { it in 1..7 }.toSet().ifEmpty { null }

    /** [text] with only what a code can be made of, so nothing that a program put into it is left. */
    private fun plain(text: String): String = text.filter { it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z' || it == ':' }

    /** The epoch days that a code can hold, up to the year 2243. */
    private val DATES = 0L..99_999L

    private const val CHECK_BYTES = 4

    /** Twelve steps with the longest IDs come to under 1,300. */
    private const val MAX_LENGTH = 4_000

    /** Reading a long code takes a moment, and a text made up to hold thousands mustn't stop the app. */
    private const val MAX_CODES = 10

    /** [START] as [plain] leaves it. */
    private val PLAIN_START = START.replace("-", "")
    private val BEGINS = Regex("$PLAIN_START(\\d+)")
    private val WHOLE = Regex("$PLAIN_START(\\d+):([0-9A-Za-z]+)$END")
    private val LINK = Regex("""://|\bwww\.""", RegexOption.IGNORE_CASE)

    /** CRC-32, which notices a letter changed or left out. */
    private fun checksum(bytes: ByteArray): ByteArray {
        var crc = -1
        for (b in bytes) {
            crc = crc xor (b.toInt() and 0xff)
            repeat(8) { crc = if (crc and 1 != 0) (crc ushr 1) xor 0xEDB88320.toInt() else crc ushr 1 }
        }
        crc = crc.inv()
        return ByteArray(CHECK_BYTES) { (crc ushr (24 - 8 * it)).toByte() }
    }

    private const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"

    /** The bytes as one number in base 62, after a 1 that keeps the zeros at their start. */
    private fun toLetters(bytes: ByteArray): String = rebase(listOf(1) + bytes.map { it.toInt() and 0xff }, 256, 62).joinToString("") { DIGITS[it].toString() }

    private fun fromLetters(letters: String): ByteArray? {
        val bytes = rebase(letters.map { DIGITS.indexOf(it) }, 62, 256)
        if (bytes.firstOrNull() != 1) return null
        return ByteArray(bytes.size - 1) { bytes[it + 1].toByte() }
    }

    /** The number with the [digits] of base [from], highest first, in base [to]. */
    private fun rebase(digits: List<Int>, from: Int, to: Int): List<Int> {
        // Lowest first, with room for the most digits it can have: a byte takes fewer than two letters.
        val out = IntArray(digits.size * 2)
        var size = 0
        for (digit in digits) {
            var carry = digit
            for (i in 0 until size) {
                carry += out[i] * from
                out[i] = carry % to
                carry /= to
            }
            while (carry > 0) {
                out[size++] = carry % to
                carry /= to
            }
        }
        return out.take(size).asReversed()
    }
}
