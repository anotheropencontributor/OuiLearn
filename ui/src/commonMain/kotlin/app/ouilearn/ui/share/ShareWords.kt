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

package app.ouilearn.ui.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.ouilearn.data.SharePeriod
import app.ouilearn.data.ShareSpan
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.inWords
import app.ouilearn.ui.components.interfaceLocale
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.rememberDayAndMonth
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.share_keep
import app.ouilearn.ui.res.share_known_words
import app.ouilearn.ui.res.share_lesson
import app.ouilearn.ui.res.share_lessons
import app.ouilearn.ui.res.share_new_words
import app.ouilearn.ui.res.share_on_day
import app.ouilearn.ui.res.share_range
import app.ouilearn.ui.res.share_said
import app.ouilearn.ui.res.share_seasons
import app.ouilearn.ui.res.share_text
import app.ouilearn.ui.res.share_texts
import app.ouilearn.ui.res.share_title_keeping
import app.ouilearn.ui.res.share_title_month
import app.ouilearn.ui.res.share_title_sofar
import app.ouilearn.ui.res.share_title_week
import app.ouilearn.ui.res.share_title_year
import app.ouilearn.ui.res.share_until
import app.ouilearn.ui.res.share_words_with
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the picture says of [shared], with the [parts] the learner left on. */
@Composable
internal fun shareContent(shared: SharedPeriod, parts: Set<SharePart>, today: LocalDate): ShareContent {
    val french = frenchUi()
    val keep = shared.keep?.takeIf { SharePart.Keep in parts }
    val words = SharePart.Words in parts
    val lessons = shared.lessons.takeIf { SharePart.Lessons in parts }.orEmpty().map { if (french) it.french else it.english }
    val texts = shared.texts.takeIf { SharePart.Texts in parts }.orEmpty().map { it.french }
    val figure = shared.figure
    val seasons = shared.seasons && words
    val date = if (seasons) stringResource(Res.string.share_seasons) else dates(shared.period, today)
    return ShareContent(
        title = title(shared),
        date = date,
        // « Du 14 au 20 décembre » and "Up to 22 December", but not "December 14 to 20".
        dateInText = if (french || seasons || shared.period.span == ShareSpan.SoFar) date.replaceFirstChar { it.lowercase() } else date,
        // The note takes the room of a card.
        words = if (words) shared.shown.take(if (keep != null) 4 else 5).map { fr(it.french) } else emptyList(),
        number = if (words && figure != null) grouped(figure) else null,
        numberLabel = pluralStringResource(if (shared.known != null) Res.plurals.share_known_words else Res.plurals.share_new_words, figure ?: 0),
        lines = lines(lessons, texts, together = keep != null),
        keep = keep?.let { KeptWord(stringResource(Res.string.share_keep), fr(it.french), en(EnglishChoice.gloss(it.id, it.meaning))) },
    )
}

@Composable
private fun title(shared: SharedPeriod): String = when {
    shared.period.span == ShareSpan.SoFar -> stringResource(Res.string.share_title_sofar)
    shared.keeping -> stringResource(Res.string.share_title_keeping)
    shared.period.span == ShareSpan.Week -> stringResource(Res.string.share_title_week)
    shared.period.span == ShareSpan.Month -> stringResource(Res.string.share_title_month, monthName(shared.period.from))
    else -> stringResource(Res.string.share_title_year, shared.period.from.year.toString())
}

/** One lesson or text by its title, several as a number. With a note there is one line for both. */
@Composable
private fun lines(lessons: List<String>, texts: List<String>, together: Boolean): List<ShareLine> {
    val lesson = when (lessons.size) {
        0 -> null
        1 -> stringResource(Res.string.share_lesson, fr(lessons.single()))
        else -> pluralStringResource(Res.plurals.share_lessons, lessons.size, grouped(lessons.size))
    }
    val text = when (texts.size) {
        0 -> null
        1 -> stringResource(Res.string.share_text, fr(texts.single()))
        else -> pluralStringResource(Res.plurals.share_texts, texts.size, grouped(texts.size))
    }
    if (together && lesson != null && text != null) {
        val both = listOf(
            pluralStringResource(Res.plurals.share_lessons, lessons.size, grouped(lessons.size)),
            pluralStringResource(Res.plurals.share_texts, texts.size, grouped(texts.size)),
        )
        return listOf(ShareLine(inWords(both), book = false))
    }
    return listOfNotNull(lesson?.let { ShareLine(it, book = false) }, text?.let { ShareLine(it, book = true) })
}

/** The picture in words, for the message, the clipboard, and a screen reader. */
@Composable
internal fun inPlainWords(content: ShareContent): String {
    val sentences = buildList {
        add("${content.title}, ${content.dateInText}")
        val number = content.number?.let { "$it ${content.numberLabel}" }
        val words = content.words.takeIf { it.isNotEmpty() }?.let { inWords(it) }
        when {
            number != null && words != null -> add(stringResource(Res.string.share_words_with, number, words))
            number != null || words != null -> add(number ?: words!!)
        }
        content.lines.forEach { add(it.text) }
        content.keep?.let { add(stringResource(Res.string.share_said, it.label, "${it.french} (${it.meaning})")) }
    }
    // A title can end with a mark of its own.
    return sentences.joinToString(" ") { if (it.last() in ".!?…") it else "$it." }
}

/** "14 to 20 December", "December 14 to 20", or « Du 14 au 20 décembre », with the year when it isn't this one. */
@Composable
internal fun dates(period: SharePeriod, today: LocalDate): String {
    val write = rememberDayAndMonth()
    if (period.span == ShareSpan.SoFar) return stringResource(Res.string.share_until, write(period.to))
    val from = period.from
    val to = period.to
    val whole = write(to)
    val dayFirst = whole.first().isDigit()
    val french = interfaceLocale().language == "fr"
    fun day(date: LocalDate) = if (french && date.day == 1) "1er" else date.day.toString()
    val year = if (to.year == today.year) "" else if (dayFirst) " ${to.year}" else ", ${to.year}"
    return when {
        from == to -> stringResource(Res.string.share_on_day, whole + year)
        from.month != to.month -> stringResource(Res.string.share_range, write(from), whole + year)
        dayFirst -> stringResource(Res.string.share_range, day(from), whole + year)
        else -> stringResource(Res.string.share_range, write(from), day(to) + year)
    }
}

/** "December", from the calendar's title. */
@Composable
private fun monthName(date: LocalDate): String {
    val write = rememberDateFormatter(DateStyle.MonthYear)
    return remember(write, date) { write(date).replace(date.year.toString(), "").trim() }
}

/** What stands between the arrows: the days of a week, "December 2026", or "2026". */
@Composable
internal fun periodName(period: SharePeriod, today: LocalDate): String = when (period.span) {
    ShareSpan.Week, ShareSpan.SoFar -> dates(period, today)
    ShareSpan.Month -> rememberDateFormatter(DateStyle.MonthYear)(period.from)
    ShareSpan.Year -> period.from.year.toString()
}
