/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core

import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.Punctuation
import kotlin.test.Test
import kotlin.test.assertEquals

class PunctuationTest {
    private val nb = Punctuation.NBSP
    private val thin = Punctuation.NARROW_NBSP

    @Test
    fun franceSpacesBeforeHighPunctuation() {
        assertEquals("Tu viens$thin?", Punctuation.format("Tu viens ?", Region.France))
        assertEquals("Attention$thin! Il a dit$nb: non$thin;", Punctuation.format("Attention ! Il a dit : non ;", Region.France))
        assertEquals("«${nb}Salut$nb»", Punctuation.format("« Salut »", Region.France))
    }

    @Test
    fun quebecDropsTheSpaceExceptBeforeColons() {
        assertEquals("Tu viens?", Punctuation.format("Tu viens ?", Region.Quebec))
        assertEquals("Attention! Il a dit$nb: non;", Punctuation.format("Attention ! Il a dit : non ;", Region.Quebec))
        assertEquals("«${nb}Salut$nb»", Punctuation.format("«Salut»", Region.Quebec))
    }

    @Test
    fun leavesUnspacedTextAlone() {
        assertEquals("It's 10:30, ok?", Punctuation.format("It's 10:30, ok?", Region.France))
        assertEquals("", Punctuation.format("", Region.Quebec))
    }
}
