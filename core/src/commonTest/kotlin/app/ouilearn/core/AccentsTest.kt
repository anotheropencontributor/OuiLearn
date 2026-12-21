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

import app.ouilearn.core.text.composeAccents
import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.plainCharacters
import app.ouilearn.core.text.stripAccents
import kotlin.test.Test
import kotlin.test.assertEquals

/** Each platform strips accents its own way; these are the results every one of them must give. */
class AccentsTest {
    @Test
    fun frenchAccentsAndCedillaGo() {
        assertEquals("eleve a l'ecole, ca coute cher", stripAccents("élève à l'école, ça coûte cher"))
        assertEquals("EVENEMENT NOEL MAIS", stripAccents("ÉVÉNEMENT NOËL MAÏS"))
        assertEquals("aeiou aeiou y", stripAccents("àéîôù âëïöü ÿ"))
    }

    @Test
    fun accentsTypedAsSeparateMarksGoToo() {
        // « é » typed as e followed by a combining acute accent, as some keyboards send it.
        assertEquals("cafe", stripAccents("café"))
    }

    @Test
    fun theQuickWayGivesWhatStrippingGives() {
        val samples = buildList {
            for (code in 0x20..0x24F) add("a${code.toChar()}b")
            for (c in "«»‹›…–—‘’‚“”„·•€£°§©®×÷\u00A0\u202F\u2009\u2007œŒæÆ") add("l${c}œuvre")
            addAll(listOf("", "plain", "élève à l'école", "ÉVÉNEMENT NOËL MAÏS", "café", "naïve façade", "Ångström", "ﬁn", "ǅ", "ŀl"))
        }
        for (text in samples) assertEquals(stripAccents(text), foldAccents(text), "for « $text »")
    }

    @Test
    fun ligaturesAndPlainTextStay() {
        assertEquals("œuvre, æquo", stripAccents("œuvre, æquo"))
        assertEquals("plain text, 123 ?!", stripAccents("plain text, 123 ?!"))
        assertEquals("", stripAccents(""))
    }

    @Test
    fun accentsComposeIntoTheirLetters() {
        assertEquals("élève à l'école, ça", composeAccents("e\u0301le\u0300ve a\u0300 l'e\u0301cole, c\u0327a"))
        assertEquals("NOËL œuvre", composeAccents("NOE\u0308L œuvre"))
        assertEquals("plain", composeAccents("plain"))
    }

    @Test
    fun charactersThatLookTheSameAreWrittenOneWay() {
        assertEquals("l'école", plainCharacters("l’e\u0301cole"))
        for (apostrophe in "’‘ʼʹ′`´") assertEquals("aujourd'hui", plainCharacters("aujourd${apostrophe}hui"))
        assertEquals("pomme de terre ?", plainCharacters("pomme\u00A0de\u2009terre\u202F?"))
        assertEquals("a b", plainCharacters("a\tb"))
        assertEquals("peut-être", plainCharacters("\uFEFFpeut\u2011être\u200B"))
        assertEquals("toilettes", plainCharacters("toi\u00ADlettes"))
        assertEquals("fin, flou", plainCharacters("\uFB01n, \uFB02ou"))
        assertEquals("Il", plainCharacters("İl"))
        assertEquals("il", plainCharacters("ıl"))
        // Letters, ligatures French writes and its punctuation stay as they are.
        assertEquals("« Œuvre » — ça, cœur…", plainCharacters("« Œuvre » — ça, cœur…"))
        assertEquals("plain text, 123", plainCharacters("plain text, 123"))
    }
}
