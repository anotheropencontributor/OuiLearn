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

package app.ouilearn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import app.ouilearn.core.deck.Region
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.text.Punctuation
import app.ouilearn.ui.frenchUi

/** The learner's main variety of French, which decides how punctuation is spaced on screen. */
val LocalRegion = staticCompositionLocalOf { Region.France }

/**
 * Deck text as a screen shows it: punctuation spaced for the learner's region (France: « Ça va ? »,
 * Québec: « Ça va? ») and typographic apostrophes. The decks keep the apostrophe a keyboard types.
 */
@Composable
fun fr(text: String): String = Punctuation.display(text, LocalRegion.current)

/** The language tag of this variety of French. */
val Region.frenchTag: String get() = if (this == Region.Quebec) "fr-CA" else "fr-FR"

/**
 * [text], which is French and nothing else, marked as such: a screen reader then reads it with a French
 * voice in an English app too. Phones and tablets hear the mark, a computer's screen readers don't.
 */
@Composable
fun saidInFrench(text: AnnotatedString): AnnotatedString {
    val tag = LocalRegion.current.frenchTag
    return remember(text, tag) {
        buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(localeList = LocaleList(tag)), 0, text.length)
        }
    }
}

@Composable
fun saidInFrench(text: String): AnnotatedString = saidInFrench(remember(text) { AnnotatedString(text) })

/** [text] with its French [part] marked the same way, for a line with English around it: « Exceptions: un avion ». */
@Composable
fun saidInFrench(text: String, part: String): AnnotatedString = saidInFrench(remember(text) { AnnotatedString(text) }, part)

@Composable
fun saidInFrench(text: AnnotatedString, part: String): AnnotatedString {
    val tag = LocalRegion.current.frenchTag
    return remember(text, part, tag) {
        // The French comes last in most of these lines, and the words before it can hold the same letters.
        val at = text.text.lastIndexOf(part)
        buildAnnotatedString {
            append(text)
            if (at >= 0) addStyle(SpanStyle(localeList = LocaleList(tag)), at, at + part.length)
        }
    }
}

/**
 * [text], a note in the interface's language, with the French it quotes « like this » marked as French. In a French
 * app the whole note is, and what it quotes may be English.
 */
@Composable
fun quotesInFrench(text: AnnotatedString): AnnotatedString {
    if (frenchUi()) return text
    val tag = LocalRegion.current.frenchTag
    return remember(text, tag) {
        buildAnnotatedString {
            append(text)
            QUOTED.findAll(text.text).forEach { addStyle(SpanStyle(localeList = LocaleList(tag)), it.range.first + 1, it.range.last) }
        }
    }
}

@Composable
fun quotesInFrench(text: String): AnnotatedString = quotesInFrench(remember(text) { AnnotatedString(text) })

private val QUOTED = Regex("«[^«»]+»")

/**
 * English deck text as a screen shows it, with the apostrophes and quotation marks the interface's
 * own English has. Text that can hold French as well (a note, an explanation, a title in either
 * language) goes through [fr], which does the same and spaces the French.
 */
fun en(text: String): String = Punctuation.english(text)

/** A mistake's title as [fr] shows it. The one about punctuation spacing sets the two regions side by side, so it stays as written. */
@Composable
fun Mistake.shownTitle(): String = if (verbatim) title else fr(title)
