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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordMarker
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which words of a synonym or a note can be tapped. */
class TextPartTest {
    private val marks = WordMarks(
        WordMarker(listOf("bon", "ami").map { MarkWord(it, it, "good", Level.A1) }),
        glossary = null, from = Level.A1, known = emptySet(), underline = false,
    )

    private fun tapped(part: TextPart, text: String) = marks.copy(part = part).find(text).map { text.substring(it.start, it.end) }

    @Test
    fun aNoteOpensTheFrenchItQuotes() {
        assertEquals(listOf("bon", "ami"), tapped(TextPart.Quotes, "Only « bon ami » is said, not ami."))
        assertEquals(emptyList<String>(), tapped(TextPart.Quotes, "Literally « bon voyage »."))
    }

    @Test
    fun aNameOrNotationLeavesTheRestOfTheQuoteOpen() {
        assertEquals(listOf("bon", "ami"), tapped(TextPart.Quotes, "Not « Renaud bon ami »."))
        assertEquals(listOf("bon", "ami"), tapped(TextPart.Quotes, "« bon ami qqn » and « bon ami + infinitif »").distinct())
    }

    @Test
    fun aSynonymOpensItsWordsButNotItsNotation() {
        assertEquals(listOf("bon", "ami"), tapped(TextPart.Term, "bon ami qqn"))
    }
}
