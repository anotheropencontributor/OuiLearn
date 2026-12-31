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

import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.reading.OwnText.Companion.shortened
import app.ouilearn.core.text.PastedError
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.text.isEndLine
import app.ouilearn.core.text.marksBefore
import app.ouilearn.core.text.pastedLines
import app.ouilearn.core.text.plainLine
import app.ouilearn.core.text.startsLine
import app.ouilearn.core.text.unquoted
import app.ouilearn.core.whichtense.TenseGroup

/** What is wrong with a line of a routine, or with all of it. */
sealed interface RoutineProblem {
    /** No lesson, text, topic, or tense, by [kind], has this [name]. The [close] ones could have been meant. */
    data class NoSuchName(val kind: RoutineKind, val name: String, val close: List<KnownName>) : RoutineProblem

    /** The learner's own text called [title] is neither here nor in the message. */
    data class NoSuchOwnText(val title: String) : RoutineProblem

    /** The step asks for one lesson, text, topic, or tense, and doesn't say which. */
    data class NameMissing(val kind: RoutineKind) : RoutineProblem

    /** Nothing to practise is called [word]. */
    data class NoSuchStep(val word: String) : RoutineProblem

    /** The line starts with [word], which isn't when to do something. */
    data class NoSuchDay(val word: String) : RoutineProblem

    /** The line has none of the parts a line has. */
    data object NotALine : RoutineProblem

    /** The step doesn't say how much, up to [most]. */
    data class NoNumber(val most: Int) : RoutineProblem

    data class NumberOutOfRange(val number: Int, val most: Int) : RoutineProblem

    /** The step has no place for [part], which could have meant something, so it is left out. */
    data class NotUsed(val part: String) : RoutineProblem

    /** Flashcards and new words are as many as the learner chose, so the line has no number. The step is kept. */
    data object NumberNotNeeded : RoutineProblem

    /** A lesson or text with more than one day. */
    data object OneDayOnly : RoutineProblem

    /** `from` before a step that repeats. */
    data object FromNotHere : RoutineProblem

    /** The step is in this week already, on [line]. */
    data class StepTwice(val line: Int) : RoutineProblem

    /** The step comes before the first week. */
    data object NoWeekYet : RoutineProblem

    /** More steps than a routine can have. */
    data object TooManySteps : RoutineProblem

    /** [text] isn't a date, or not one that exists. The week is kept without it, as with the next two. */
    data class NoSuchDate(val text: String) : RoutineProblem

    /** [day], an epoch day, isn't a Monday. */
    data class NotMonday(val day: Long) : RoutineProblem

    /** The date isn't after that of the week before. */
    data object DateTooEarly : RoutineProblem

    /** The line of a week has no number. The steps under it can't be used either, as with the next two. */
    data object NoWeekNumber : RoutineProblem

    /** The week with this [number] is there already, or comes after a later one. */
    data class WeekOutOfOrder(val number: Int) : RoutineProblem

    data object TooManyWeeks : RoutineProblem

    /** What a week is about has [length] characters. It is kept as far as it fits, and so is the name. */
    data class AboutTooLong(val length: Int) : RoutineProblem
    data class NameTooLong(val length: Int) : RoutineProblem

    /** The routine has a name already. */
    data object NameTwice : RoutineProblem

    data object NoName : RoutineProblem

    /** There is no `:end`, so the rest may be missing. */
    data object NoEnd : RoutineProblem

    /** Not one week. Nothing is left to use. */
    data object NoWeeks : RoutineProblem

    /** There is another routine after this one, and only the first is read. */
    data object AnotherRoutine : RoutineProblem

    /** The whole routine has [length] characters. Nothing of it can be used. */
    data class TooLong(val length: Int) : RoutineProblem

    /** There are [count] more errors than are named one by one. */
    data class More(val count: Int) : RoutineProblem
}

/** The [course] that [CourseForm.read] found in a message, as far as it could be read, and what couldn't. It is null when nothing is left. [leftOut] says how many lines each week is without, by its number. A [whole] one has all the weeks there are. */
data class ReadCourse(val course: Course?, val errors: List<PastedError<RoutineProblem>> = emptyList(), val leftOut: Map<Int, Int> = emptyMap(), val whole: Boolean = false) {
    /** How many errors there are, with those that [errors] doesn't name. */
    val wrong: Int get() = errors.sumOf { (it.problem as? RoutineProblem.More)?.count ?: 1 }
}

/**
 * A routine in weeks, as lines that a person or a program can write, which is how it is shared and saved:
 *
 * ```
 * OuiLearn-routine:2:
 * course | French 102, winter
 * week 3 | 2027-01-25 | The past with être
 * every day | flashcards
 * Mon Wed Fri | conjugation | PasseCompose | 10
 * from Tue | lesson | a2-went | Say where you went
 * from Thu | my text | Une fin de semaine à Québec
 * :end
 * ```
 *
 * Each line has when, what, which one, and how much, with a stroke between them. A title after a name is
 * for people alone. A line that an email program broke is put together again, as the second half starts
 * with nothing that a line can start with.
 *
 * Messages people have kept are in this form, so what it reads now it always has to read.
 *
 * A message has the number of its form. A saved routine has none, so a later version that saves more starts
 * those lines with `+`, as in a text of the learner's own. This version keeps them after the weeks.
 *
 * A message with every week of a routine says so under its end, as `+ weeks | 12`, since one can also have
 * only the weeks that changed. Versions before 2.3.0 pass over that line there, and would name it as wrong
 * above the end. Dates that belong to a class are said there too, as `+ dates | class`.
 */
object CourseForm {
    private const val START = "OuiLearn-routine:"

    /** The number of this form, beside the codes of [RoutineCode], which are the first. */
    internal const val FORM = "2"
    private const val END = ":end"
    private const val AGAIN = "again"
    private const val OF_CLASS = "+ dates | class"
    private const val EVERY_DAY = "every day"
    private const val OWN_TEXT = "my text"

    /** What each step is called. */
    val WORDS = mapOf(
        RoutineKind.Reviews to "flashcards",
        RoutineKind.NewWords to "new words",
        RoutineKind.LeOuLa to "le or la",
        RoutineKind.Conjugation to "conjugation",
        RoutineKind.Expressions to "expressions",
        RoutineKind.Constructions to "constructions",
        RoutineKind.LinkingWords to "linking words",
        RoutineKind.SmallWords to "small words",
        RoutineKind.WhichTense to "which tense",
        RoutineKind.Lessons to "lessons",
        RoutineKind.Readings to "texts",
        RoutineKind.Culture to "culture",
        RoutineKind.Mistakes to "common mistakes",
        RoutineKind.Situations to "situations",
        RoutineKind.Topic to "topic",
        RoutineKind.NamedLesson to "lesson",
        RoutineKind.NamedText to "text",
    )
    private val KINDS = WORDS.entries.associate { (kind, word) -> word to kind } +
        mapOf(
            "flashcard" to RoutineKind.Reviews, "expression" to RoutineKind.Expressions, "le ou la" to RoutineKind.LeOuLa, "petits mots" to RoutineKind.SmallWords,
            "which tense?" to RoutineKind.WhichTense, "quel temps choisir" to RoutineKind.WhichTense,
            OWN_TEXT to RoutineKind.NamedText,
        )

    private const val MONTH = "(?:jan(?:uary|v(?:ier)?)?|feb(?:ruary)?|f[ée]v(?:r(?:ier)?)?|mar(?:ch|s)?|apr(?:il)?|avr(?:il)?|may|mai|june?|juin|july?|juil(?:let)?|" +
        "aug(?:ust)?|ao[ûu]t|sept?(?:ember|embre)?|oct(?:ober|obre)?|nov(?:ember|embre)?|dec(?:ember)?|d[ée]c(?:embre)?)\\.?"

    private val FRENCH_DAYS = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")
    private val DAYS = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")

    /** [course] as a message to send, with titles from [names], and whether it is [whole] or only some of the weeks. */
    fun write(course: Course, names: RoutineNames, whole: Boolean = false): String =
        "$START$FORM:\n${lines(course, names, saved = false)}\n$END" + (if (whole) "\n+ weeks | ${course.weeks.size}" else "") + if (course.isOfClass) "\n$OF_CLASS" else ""

    /** [course] as it is saved in a note. The learner's own texts go by their IDs there, as two can have one title. */
    fun saved(course: Course, names: RoutineNames): String = lines(course, names, saved = true)

    private fun lines(course: Course, names: RoutineNames, saved: Boolean): String = buildList {
        course.name?.let { add("course | ${it.asPart()}") }
        for (week in if (saved) course.weeks else course.weeks.map { it.toSend() }) {
            add(listOfNotNull("week ${week.number}", week.start?.let(::dateText) ?: "".takeIf { week.about?.let(::looksLikeDate) == true }, week.about?.asPart()).joinToString(" | "))
            week.items.mapTo(this) { line(it, names, saved) }
        }
        if (saved) {
            if (course.ofClass) add(OF_CLASS)
            addAll(course.later)
        }
    }.joinToString("\n")

    private fun line(item: RoutineItem, names: RoutineNames, saved: Boolean): String {
        val days = item.days?.takeIf { it != Routine.ALL_DAYS }?.sorted()?.joinToString(" ") { DAYS[it - 1].take(3).replaceFirstChar(Char::uppercase) }
        val title = names.titleOf(item.step)?.asPart()
        val own = item.kind == RoutineKind.NamedText && item.of.orEmpty().startsWith(FREE_NOTE_PREFIX)
        return listOfNotNull(
            if (days != null && item.kind.named) "from $days" else days ?: EVERY_DAY,
            if (own && !saved) OWN_TEXT else WORDS.getValue(item.kind),
            if (own && !saved) null else item.of,
            // In a note the ID says which one it is, and a title at the end that is the word itself would be read as it.
            title.takeIf { item.kind.named && !(saved && it.equals(AGAIN, ignoreCase = true)) },
            if (item.kind.named || item.kind.linked) null else item.target.toString(),
            AGAIN.takeIf { item.again },
        ).joinToString(" | ")
    }

    /** What a stroke or a line end in a title or name would do to the line it is in. */
    private fun String.asPart() = replace('|', '/').replace('\n', ' ').trim()

    /** Whether [message] has a routine in this form in it, whole or not. */
    fun isIn(message: String): Boolean = BEGINS.containsMatchIn(message)

    /** The lines of the routine in [message] with the first one, and no text that comes after them. */
    fun only(message: String): String? = begin(message)?.let { part(message, it) }

    /** Where the routine starts. The errors that were sent back about one name its first line in a sentence. */
    private fun begin(message: String): MatchResult? =
        BEGINS.findAll(message).firstOrNull { startsLine(message, it.range.first) } ?: BEGINS.find(message)

    private fun part(message: String, begin: MatchResult): String {
        val next = NEXT.find(message, begin.range.last + 1)?.range?.first
        return message.substring(begin.range.first, next?.let { it - marksBefore(message, it).length } ?: message.length)
    }

    private fun isQuoted(message: String, begin: MatchResult) = '>' in marksBefore(message, begin.range.first)

    /** The first routine in [message], or null when there is none. */
    fun read(message: String, names: RoutineNames): ReadCourse? {
        val begin = begin(message) ?: return null
        val part = part(message, begin)
        if (part.length > MOST_READ) return ReadCourse(null, listOf(PastedError(null, "", RoutineProblem.TooLong(part.length))))
        val quoted = isQuoted(message, begin)
        val all = pastedLines(part).map { if (quoted) unquoted(it) else it }
        val end = endOf(all)
        // Whatever a program has put behind the first line is read as one of its own.
        val first = BEGINS.replaceFirst(all.first(), "").takeIf { rest -> rest.any { it.isLetterOrDigit() } }.orEmpty()
        val lines = whole(listOf(first) + all.subList(1, if (end < 0) all.size else end).map { if (isEnd(it)) "" else it }, names)
        // Without an end, what a person or a program wrote under the routine isn't a part of it.
        val read = Reader(if (end >= 0) lines else lines.dropLastWhile { !isStart(it.text) }, names)
        val errors = read.errors.toMutableList()
        val course = Course(read.name, read.weeks, ofClass = end >= 0 && all.drop(end + 1).any(::saysClass) && read.weeks.any { it.start != null })
        if (!read.named) errors += PastedError(1, all.first(), RoutineProblem.NoName)
        if (end < 0) {
            val last = lines.lastOrNull { isStart(it.text) } ?: Line(1, all.first())
            errors += PastedError(last.number, last.text, RoutineProblem.NoEnd)
        }
        if (course.weeks.isEmpty()) errors += PastedError(null, "", RoutineProblem.NoWeeks)
        another(message, part, begin)?.let { errors += PastedError(null, it, RoutineProblem.AnotherRoutine) }
        val length = saved(course, names).length
        if (length > NoteLimits.TEXT) return ReadCourse(null, listOf(PastedError(null, "", RoutineProblem.TooLong(length))))
        val named = errors.sortedBy { it.line ?: 0 }.take(PastedError.MOST).map { it.copy(at = it.at.shortened(PastedError.MOST_AT)) }
        val more = if (errors.size > named.size) listOf(PastedError(null, "", RoutineProblem.More(errors.size - named.size))) else emptyList()
        // Someone who writes a week more, or leaves one out, seldom corrects the number.
        val whole = end >= 0 && all.drop(end + 1).firstNotNullOfOrNull { WHOLE.matchEntire(spaced(it))?.groupValues?.get(1)?.toIntOrNull() } == course.weeks.size
        return ReadCourse(course.takeIf { it.weeks.isNotEmpty() }, named + more, read.leftOut, whole && course.weeks.isNotEmpty())
    }

    private val Course.isOfClass get() = ofClass && start != null

    private fun saysClass(line: String) = CLASS.matches(spaced(line))

    private fun isEnd(line: String) = isEndLine(line.trim('|', ' '))

    /**
     * Which of the [lines] of a message is the last of the routine, or -1 when it has none. Someone who adds
     * a week can write it under the old `:end`, so one with steps after it isn't the last. Nor is one with a
     * week after it and then another `:end`.
     */
    fun endOf(lines: List<String>): Int {
        val texts = lines.map { spaced(plainLine(it)) }
        val ends = texts.indices.filter { isEnd(texts[it]) }
        val first = ends.firstOrNull() ?: return -1
        val above = texts.take(first).map { partsOf(it.replace(BULLET, "")) }
        val inList = texts.subList(minOf(1, first), first).any { BULLET.containsMatchIn(it) && isStep(partsOf(it.replace(BULLET, ""))) }
        val weeks = above.mapNotNull(::weekOf)
        // Under a week that the routine doesn't have, a step can be one of another week again.
        val newWeek = (first..texts.lastIndex).firstOrNull { i -> weekOf(partsOf(texts[i].replace(BULLET, ""))).let { it != null && it !in weeks } } ?: texts.size
        val lastStep = (texts.lastIndex downTo first).firstOrNull { i ->
            val step = partsOf(texts[i].replace(BULLET, ""))
            isStep(step) && (inList || !BULLET.containsMatchIn(texts[i]) || isNew(step, if (i > newWeek) emptyList() else above))
        } ?: -1
        val end = ends.firstOrNull { it > lastStep } ?: return -1
        val lastStart = (ends.last() downTo end).firstOrNull { isStart(texts[it].replace(BULLET, "")) } ?: end
        return ends.first { it >= lastStart }
    }

    private fun weekOf(parts: List<String>): Int? = parts.firstOrNull()?.let(::weekNumber)

    /** The number in « Week 3 » or « Semaine 3 : ». */
    private fun weekNumber(first: String): Int? =
        WEEK.matchEntire(first)?.groupValues?.get(1)?.trim()?.removeSuffix(":")?.trimEnd()?.toIntOrNull()

    private fun isStep(parts: List<String>) = parts.size > 1 && parts[1].asWord() in KINDS && whenOf(parts[0]) != null

    /**
     * Whether [step], in a list under a routine that is none itself, is one that somebody added. An assistant
     * lists what it wasn't sure of there: steps that are [above] already, or with its reason in the last part.
     */
    private fun isNew(step: List<String>, above: List<List<String>>): Boolean {
        val kind = KINDS.getValue(step[1].asWord())
        if (!kind.named) return (if (kind.linked) step.size == 2 else step.last().all(Char::isDigit)) && above.none { it.withoutTitle() == step.withoutTitle() }
        val of = step.getOrNull(2) ?: return false
        val isName = step[1].asWord() == OWN_TEXT || of.all { it.isLetterOrDigit() || it == '-' }
        return isName && above.none { it.size > 2 && KINDS[it[1].asWord()] == kind && of.startsWith(it[2], ignoreCase = true) }
    }

    /** The days, the word, the name, and the number of a step, as an assistant can quote it without the title. */
    private fun List<String>.withoutTitle() = (take(3) + takeLast(1)).map { it.asWord() }

    /** How a second routine in [message] starts, after the [part] that is read. An older one in an answered email isn't news. */
    private fun another(message: String, part: String, begin: MatchResult): String? =
        BEGINS.findAll(message, begin.range.last + 1)
            .filter { !isQuoted(message, it) && startsLine(message, it.range.first) }
            .map { linesUpToEnd(part(message, it)) }.firstOrNull { it.size > 1 && it != linesUpToEnd(part) }
            ?.take(2)?.joinToString("\n")

    private fun linesUpToEnd(part: String): List<String> =
        pastedLines(part).let { lines -> endOf(lines).let { if (it < 0) lines else lines.take(it) } }.filter(String::isNotEmpty)

    /**
     * The routine called [name] that [saved] made these [lines] of. Its names were known when it was saved,
     * and one that has left the app since stays, so that nothing of it is lost when it is saved again.
     */
    fun ofSaved(name: String, lines: String): Course =
        pastedLines(lines).partition(LATER::containsMatchIn).let { (later, known) ->
            Course(name.ifBlank { null }, Reader(whole(known, names = null), names = null).weeks, later.filterNot(::saysClass), later.any(::saysClass))
        }

    private class Line(val number: Int, val text: String)

    /**
     * The lines that say something, each with the rest of it that an email program put on the next one.
     * A line with strokes is one of its own even when it can't be read, or a wrong one would go
     * unnoticed at the end of the one above. So would one without strokes under a title that is all there.
     */
    private fun whole(lines: List<String>, names: RoutineNames?): List<Line> {
        val out = ArrayList<Line>()
        var last = 0
        for ((i, line) in lines.withIndex()) {
            val text = spaced(line).replace(BULLET, "")
            val above = out.lastOrNull()
            when {
                RULE.matches(text) -> {}
                last >= FULL_LINE && above != null && !isStart(text) && isRest(text, above.text, names) -> out[out.lastIndex] = Line(above.number, above.text + " " + text)
                else -> out += Line(i + 1, text)
            }
            last = line.length
        }
        return out
    }

    /** Whether [line] can be the end of the title in [above], which has no stroke after it but the one before `again`. */
    private fun isRest(line: String, above: String, names: RoutineNames?): Boolean {
        if ('|' !in line) return line.none(Char::isLetterOrDigit) || (!isBareStep(line) && !isWhole(above, names))
        val parts = partsOf(line)
        return (parts.size <= 2 && parts.lastOrNull().equals(AGAIN, ignoreCase = true)) || (line.startsWith('|') && !above.startsWith('|'))
    }

    /** Whether [line] names a lesson or text and ends with its title, or with `again`, so that no more of it can come. */
    private fun isWhole(line: String, names: RoutineNames?): Boolean {
        val parts = partsOf(line)
        val kind = parts.getOrNull(1)?.let { KINDS[it.asWord()] } ?: return false
        if (names == null || !kind.named || parts.size < 4 || line.endsWith('|')) return false
        return parts.last().equals(AGAIN, ignoreCase = true) || names.isTitle(kind, parts[2], parts.last())
    }

    /** Whether [line] is a step without its strokes, such as « every day flashcards ». Those of a table can be tabs. */
    private fun isBareStep(line: String): Boolean {
        val words = line.asWord().split(' ')
        return (1..minOf(words.size - 1, MOST_DAY_WORDS)).any { n ->
            val rest = words.drop(n).joinToString(" ")
            KINDS.keys.any { rest == it || rest.startsWith("$it ") } && whenOf(words.take(n).joinToString(" ")) != null
        }
    }

    /** [line] with nothing but plain spaces between its words. */
    private fun spaced(line: String): String = line.map { if (it.isWhitespace()) ' ' else it }.joinToString("")

    private fun String.asWord() = lowercase().replace(SPACES, " ").trim()

    /**
     * What stands between the strokes of [line]. A table has one at each end too, and an assistant can
     * put marks around a word to make it bold.
     */
    private fun partsOf(line: String): List<String> =
        line.removePrefix("|").split('|').map { it.trim { c -> c.isWhitespace() || c in MARKS } }.dropLastWhile { it.isEmpty() }

    /** Whether [line] starts as the ones of this form do. */
    private fun isStart(line: String): Boolean {
        val parts = partsOf(line)
        val first = parts.firstOrNull() ?: return false
        return if (parts.size > 1) COURSE.matches(first) || WEEK.matches(first) || whenOf(first) != null else WEEK_ALONE.containsMatchIn(first)
    }

    /** The days that [text] says, with whether they are the first ones: null days are every day. */
    private fun whenOf(text: String): When? {
        val said = text.asWord()
        if (said in ALWAYS) return When(null, from = false)
        val from = said.startsWith("from ")
        val names = said.removePrefix("from ").split(BETWEEN_DAYS).filter { it.isNotEmpty() && it != "and" && it != "et" }
        val days = names.map { dayOfWeek(it.removeSuffix(".")) }
        return if (days.isEmpty() || 0 in days) null else When(days.toSet(), from)
    }

    /** From 1 for Monday, or 0 when [name] isn't a day in English or French. No short name of one is a day in the other. */
    private fun dayOfWeek(name: String): Int =
        if (name.length < 3) 0 else maxOf(DAYS.indexOfFirst { it.startsWith(name) || name == it + "s" }, FRENCH_DAYS.indexOfFirst { it.startsWith(name) || name == it + "s" }) + 1

    private class When(val days: Set<Int>?, val from: Boolean)

    /** Reads the lines between the first and the last. Without [names] every name is taken as it is. */
    private class Reader(lines: List<Line>, private val names: RoutineNames?) {
        var name: String? = null
        var named = false
        val weeks = ArrayList<CourseWeek>()
        val errors = ArrayList<PastedError<RoutineProblem>>()

        /** How many lines each week is without. */
        val leftOut = HashMap<Int, Int>()

        /** The lines that the steps of the last week are on. */
        private val stepLines = HashMap<RoutineStep, Int>()

        /** The last line of a week couldn't be used, so the steps under it belong nowhere. */
        private var skips = false

        init {
            for (line in lines) read(line)
        }

        private fun read(line: Line) {
            // What is saved has no marks but those the learner wrote.
            val parts = if (names == null) line.text.split('|').map { it.trim() }.dropLastWhile { it.isEmpty() } else partsOf(line.text)
            val first = parts.firstOrNull().orEmpty()
            val problem = when {
                COURSE.matches(first) && parts.size > 1 -> course(parts.drop(1).joinToString(" "))
                WEEK.matches(first) -> week(first, parts.drop(1), line)
                isOtherWeek(first, parts) -> RoutineProblem.NoWeekNumber.also { skips = true }
                parts.size < 2 -> RoutineProblem.NotALine.also { leaveOut() }
                skips -> null
                else -> step(first, parts.drop(1), line).also { if (it != null && it != RoutineProblem.NumberNotNeeded) leaveOut() }
            }
            if (problem != null) errors += PastedError(line.number, line.text, problem)
        }

        /** Whether a line such as « Weeks 3-4 » or « Unit 3 » starts something new. Its steps mustn't go to the week above. */
        private fun isOtherWeek(first: String, parts: List<String>): Boolean =
            names != null && (OTHER_WEEK.containsMatchIn(first) || (first.any { it.isDigit() } && parts.size > 1 && parts[1].asWord() !in KINDS)) && whenOf(first) == null

        private fun leaveOut() {
            val week = weeks.lastOrNull()?.takeUnless { skips } ?: return
            leftOut[week.number] = (leftOut[week.number] ?: 0) + 1
        }

        private fun course(text: String): RoutineProblem? {
            if (named) return RoutineProblem.NameTwice
            named = true
            name = Routine.plainName(text)
            return if (text.length > Routine.MAX_NAME) RoutineProblem.NameTooLong(text.length) else null
        }

        private fun week(first: String, parts: List<String>, line: Line): RoutineProblem? {
            val number = weekNumber(first)?.takeIf { it in 1..MOST_WEEK }
            val problem = when {
                number == null -> RoutineProblem.NoWeekNumber
                weeks.isNotEmpty() && number <= weeks.last().number -> RoutineProblem.WeekOutOfOrder(number)
                weeks.size >= Course.MAX_WEEKS -> RoutineProblem.TooManyWeeks
                else -> null
            }
            skips = problem != null
            if (number == null || problem != null) return problem
            val dated = parts.firstOrNull()?.takeIf { looksLikeDate(it) || parts.size > 1 }
            val about = parts.drop(if (dated == null) 0 else 1).joinToString(" ")
            val day = dated?.let(::dayOf)
            val before = weeks.lastOrNull { it.start != null }?.start
            val wrong = when {
                dated.isNullOrEmpty() -> null
                day == null -> RoutineProblem.NoSuchDate(dated)
                names == null -> null
                Routine.isoDayOf(day) != 1 -> RoutineProblem.NotMonday(day)
                before != null && day <= before -> RoutineProblem.DateTooEarly
                else -> null
            }
            // A message can move one week past the next. What was saved keeps both dates.
            weeks += CourseWeek(number, day.takeIf { wrong == null }, Routine.plainName(about))
            stepLines.clear()
            // Both can be wrong with one line, and each has its own reason.
            if (wrong != null && about.length > Routine.MAX_NAME) errors += PastedError(line.number, line.text, wrong)
            return if (about.length > Routine.MAX_NAME) RoutineProblem.AboutTooLong(about.length) else wrong
        }

        private fun step(first: String, parts: List<String>, line: Line): RoutineProblem? {
            val days = whenOf(first) ?: return RoutineProblem.NoSuchDay(first)
            val word = parts[0].asWord()
            val kind = KINDS[word] ?: return RoutineProblem.NoSuchStep(parts[0])
            val week = weeks.lastOrNull() ?: return RoutineProblem.NoWeekYet
            if (!kind.named && days.from) return RoutineProblem.FromNotHere
            if (kind.named && (days.days?.size ?: 1) > 1) return RoutineProblem.OneDayOnly
            val again = if (kind.named) parts.indexOfLast { it.equals(AGAIN, ignoreCase = true) }.takeIf { it > 1 } else null
            val rest = parts.filterIndexed { i, _ -> i > 0 && i != again }
            // Written behind the title, without a stroke.
            val alsoAgain = names != null && kind.named && rest.size > 1 && rest.last().endsWith(" $AGAIN", ignoreCase = true) && names.isTitle(kind, rest[0], rest.last().dropLast(AGAIN.length))
            // A conjugation without a tense goes for any of them, and so do small words and which tense without a group. One that has it after the number still has it.
            val which = if (kind.takesOf) rest.firstOrNull { !NUMBER.matches(it) } else rest.firstOrNull()?.takeIf { kind.needsOf }
            if (which?.isEmpty() ?: kind.needsOf) return RoutineProblem.NameMissing(kind)
            val of = which?.let { written ->
                when {
                    names == null -> when (kind) {
                        RoutineKind.Conjugation -> written.takeIf { VerbTense.entries.any { tense -> tense.name == it } } ?: return null
                        RoutineKind.SmallWords -> written.takeIf { WordGroup.of(it) != null } ?: return null
                        RoutineKind.WhichTense -> written.takeIf { TenseGroup.of(it) != null } ?: return null
                        else -> written
                    }
                    word == OWN_TEXT -> names.findOwn(rest.joinToString(" ")) ?: return RoutineProblem.NoSuchOwnText(rest.joinToString(" "))
                    else -> names.find(kind, written) ?: return RoutineProblem.NoSuchName(kind, written, if (errors.size < PastedError.MOST) names.close(kind, written, rest.getOrNull(1)) else emptyList())
                }
            }
            val others = if (which == null) rest else rest - which
            val amount = others.firstNotNullOfOrNull { NUMBER.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
            if (!kind.named && !kind.linked) {
                if (amount == null) return RoutineProblem.NoNumber(kind.maxTarget)
                if (amount !in 1..kind.maxTarget) return RoutineProblem.NumberOutOfRange(amount, kind.maxTarget)
            }
            if (names != null && word != OWN_TEXT) others.firstOrNull { isLost(it, kind, of, amount, names) }?.let { return RoutineProblem.NotUsed(it) }
            val item = RoutineItem(kind, if (kind.linked || kind.named) kind.suggested else amount ?: kind.suggested, of, days.days ?: Routine.ALL_DAYS.takeIf { !kind.named }, again != null || alsoAgain)
            stepLines[item.step]?.let { return RoutineProblem.StepTwice(it) }
            if (week.items.size >= Routine.MAX_ITEMS) return RoutineProblem.TooManySteps
            stepLines[item.step] = line.number
            weeks[weeks.lastIndex] = week.copy(items = week.items + item)
            return if (kind.linked && amount != null) RoutineProblem.NumberNotNeeded else null
        }

        /**
         * Whether [part] says something that a step of [kind] for [of] and [amount] would be without: a second
         * name or number, or anything beside a step that has no name. Other words can be a title, for people to read.
         */
        private fun isLost(part: String, kind: RoutineKind, of: String?, amount: Int?, names: RoutineNames): Boolean {
            val number = NUMBER.matchEntire(part)?.groupValues?.get(1)?.toIntOrNull()
            return when {
                number != null && !kind.named -> !kind.linked && number != amount
                of == null -> part.any(Char::isLetterOrDigit)
                else -> names.find(kind, part).let { it != null && it != of }
            }
        }
    }

    /** Whether [text], alone after the number of a week, is when it starts and not what it is about: « Unit 2.1 » isn't. */
    private fun looksLikeDate(text: String): Boolean =
        DATE_LIKE.containsMatchIn(text) || (text.none { it.isLetter() } && SHORT_DATE.containsMatchIn(text)) || WRITTEN_DATE.matches(text.lowercase())

    /** The epoch day of a [date] such as 2027-01-25, or null for one that doesn't exist. */
    internal fun dayOf(date: String): Long? {
        val (year, month, day) = DATE.matchEntire(date.trim())?.destructured?.let { (y, m, d) -> Triple(y.toInt(), m.toInt(), d.toInt()) } ?: return null
        val leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
        val longest = if (month == 2) (if (leap) 29 else 28) else if (month in setOf(4, 6, 9, 11)) 30 else 31
        if (year !in YEARS || month !in 1..12 || day !in 1..longest) return null
        // Counted in years that start in March, so that the day a leap year adds is their last.
        val y = (if (month <= 2) year - 1 else year).toLong()
        return y * 365 + y / 4 - y / 100 + y / 400 + (153 * ((month + 9) % 12) + 2) / 5 + day - 1 - DAYS_TO_1970
    }

    /** [day] as [dayOf] reads it. */
    fun dateText(day: Long): String {
        var year = YEARS.first
        while (year < YEARS.last && dayOf("${year + 1}-01-01")!! <= day) year++
        val month = (12 downTo 1).first { dayOf("$year-${it.twoDigits()}-01")!! <= day }
        return "$year-${month.twoDigits()}-${(day - dayOf("$year-${month.twoDigits()}-01")!! + 1).toInt().twoDigits()}"
    }

    private fun Int.twoDigits() = toString().padStart(2, '0')

    private val ALWAYS = setOf(EVERY_DAY, "everyday", "each day", "daily", "tous les jours", "chaque jour")
    private val BETWEEN_DAYS = Regex("[\\s,;/&+]+")
    private val SPACES = Regex("\\s+")

    /** What lists have before each line, with the sign that Word uses, and the marks of a heading. */
    private val BULLET = Regex("^(?:[•·▪◦‣\\uF0B7\\uF0A7]\\s*|(?:[-*–—§o]|#{1,6}|\\d{1,2}[.)])\\s+)")

    /** An empty line, or the one under the first of a table. */
    private val RULE = Regex("[\\s|:*_=`\\\\–—-]*")
    private const val MARKS = "*_`\\"
    private val COURSE = Regex("course", RegexOption.IGNORE_CASE)
    private val WEEK = Regex("(?:week|semaine)(?!\\p{L})(.*)", RegexOption.IGNORE_CASE)

    /** The start of a week with no stroke after it. */
    private val WEEK_ALONE = Regex("^(?:weeks?|semaines?)(?!\\p{L}).*\\d", RegexOption.IGNORE_CASE)
    private val OTHER_WEEK = Regex("^(?:weeks?|semaines?)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("(\\d{1,6})(?:\\s.*)?")
    private val DATE_LIKE = Regex("\\d[-/.\\u2010-\\u2015\\u2212]\\d{1,2}[-/.\\u2010-\\u2015\\u2212]\\d")
    private val SHORT_DATE = Regex("\\d[-/.\\u2010-\\u2015\\u2212]\\d")

    /** « January 25 », « 25 janvier 2027 », and the like. */
    private val WRITTEN_DATE = Regex("(?:le |from )?(?:\\d{1,2}(?:st|nd|rd|th|er)? $MONTH|$MONTH \\d{1,2}(?:st|nd|rd|th)?)(?:,? \\d{4})?")
    private val DATE = Regex("(\\d{4})[-\\u2010-\\u2015\\u2212](\\d{1,2})[-\\u2010-\\u2015\\u2212](\\d{1,2})")
    private val YEARS = 2000..2199
    private const val DAYS_TO_1970 = 719_468L
    internal const val MOST_WEEK = 99

    /** « from », « and », and seven days with a comma after each. */
    private const val MOST_DAY_WORDS = 9

    /** Email programs break lines a little later than this. */
    private const val FULL_LINE = 55

    /** Far more than a routine can have, so that a message of any length is read in a moment. */
    private const val MOST_READ = 100_000

    private val WHOLE = Regex("""\s*\+ ?weeks ?\| ?(\d{1,2})\s*""", RegexOption.IGNORE_CASE)
    private val CLASS = Regex("""\s*\+ ?dates ?\| ?class\s*""", RegexOption.IGNORE_CASE)
    private val LATER = Regex("""^\+\s?\p{L}[^|]*\|""")

    private const val SPACE = """\s\u00A0\u202F"""

    /** The first line. Programs change a hyphen to a dash, and French ones put a no-break space before a colon. */
    private val BEGINS = Regex("""OuiLearn(?:(?![\p{L}\d:])[\s\S]){0,3}routine[$SPACE]?:[$SPACE]?$FORM[$SPACE]?:""", RegexOption.IGNORE_CASE)
    private val NEXT = Regex("""OuiLearn(?:(?![\p{L}\d:])[\s\S]){0,3}(?:text|routine)[$SPACE]?:[$SPACE]?\d+[$SPACE]?:""", RegexOption.IGNORE_CASE)
}
