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

import app.ouilearn.core.reading.HeardPlace
import app.ouilearn.core.reading.HeardText
import app.ouilearn.core.text.SentencePairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeardTextTest {
    /** 20 letters, 10, and 20 again: sentences at 0, 10, 20, 30, and 40. */
    private val text = HeardText(listOf("Il pleut. Tu viens ?", "Oui, zut !", "Je mange. Tu manges."))

    @Test
    fun aVoiceCanStartAtEachSentence() {
        assertEquals(listOf(0, 24), SentencePairs.starts("M. Seguin a une chèvre. « Viens ! » dit-il."))
        assertEquals("a line of verse", listOf(0, 20), SentencePairs.starts("La cigale, ayant ch\nTout l'été"))
        assertEquals("the same words twice", listOf(0, 4, 8), SentencePairs.starts("Ah. Ah. Ah."))
        assertEquals(listOf(0), SentencePairs.starts(""))
    }

    @Test
    fun aPlaceOnTheBarIsTheSentenceThere() {
        assertEquals(listOf(0.4f, 0.6f), text.borders)
        assertEquals(0.5f, text.along(HeardPlace(1, 5)))
        assertEquals(HeardPlace(0), text.at(0.19f))
        assertEquals(HeardPlace(0, 10), text.at(0.39f))
        assertEquals(HeardPlace(1), text.at(0.4f))
        assertEquals(HeardPlace(2, 10), text.at(1f))
        assertEquals(HeardPlace(0), text.at(-1f))
    }

    @Test
    fun theNextSentenceCanBeInTheNextParagraph() {
        assertEquals(HeardPlace(0, 10), text.next(HeardPlace(0, 4)))
        assertEquals(HeardPlace(1), text.next(HeardPlace(0, 12)))
        assertNull(text.next(HeardPlace(2, 12)))
        assertEquals(HeardPlace(0, 10), text.previous(HeardPlace(1, 4)))
        assertEquals(HeardPlace(0), text.previous(HeardPlace(0, 12)))
        assertNull(text.previous(HeardPlace(0, 4)))
        assertEquals("a paragraph heard to its end", HeardPlace(0, 10), text.previous(HeardPlace(0, 20)))
        assertEquals(HeardPlace(1), text.next(HeardPlace(0, 20)))
    }
}
