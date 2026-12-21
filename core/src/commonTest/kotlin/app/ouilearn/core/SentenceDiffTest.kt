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

package app.ouilearn.core

import app.ouilearn.core.answer.SentenceDiff
import kotlin.test.Test
import kotlin.test.assertEquals

class SentenceDiffTest {
    private fun marked(words: List<app.ouilearn.core.answer.DiffWord>) = words.filterNot { it.matched }.map { it.text }

    @Test
    fun marksTheWordsThatDiffer() {
        val expected = "Je ne le trouve pas."
        val typed = "Je le ne trouve pas"
        // One of « le, ne » is out of place; the rest lines up.
        assertEquals(1, marked(SentenceDiff.typed(typed, expected)).size)
        assertEquals(listOf("vous", "appelle"), marked(SentenceDiff.typed("Je vous appelle demain", "Je t'appelle demain.")))
        assertEquals(listOf("t'appelle"), marked(SentenceDiff.expected("Je vous appelle demain", "Je t'appelle demain.")))
    }

    @Test
    fun caseAndPunctuationDontCountButAccentsDo() {
        assertEquals(emptyList(), marked(SentenceDiff.typed("tu aimes le cinéma", "Tu aimes le cinéma ?")))
        assertEquals(emptyList(), marked(SentenceDiff.expected("tu aimes le cinéma", "Tu aimes le cinéma ?")))
        assertEquals(listOf("cinema"), marked(SentenceDiff.typed("tu aimes le cinema", "Tu aimes le cinéma ?")))
    }

    @Test
    fun wordsAreSplitAtAnySpaceAndCompareHoweverTheirAccentsWereTyped() {
        // A Mac types a no-break space with Option and space, and the French keyboard puts one before « ? ».
        assertEquals(listOf("vas"), marked(SentenceDiff.typed("Où\u00A0est-ce\u00A0que\u00A0tu\u00A0vas", "Où est-ce que tu iras ?")))
        assertEquals(emptyList(), marked(SentenceDiff.typed("Ou\u0300 sont les toilettes\u202F?", "Où sont les toilettes ?")))
        assertEquals(emptyList(), marked(SentenceDiff.typed("Où sont les toilettes ?\u200B", "Où sont les toilettes ?")))
    }
}
