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
    fun ligaturesAndPlainTextStay() {
        assertEquals("œuvre, æquo", stripAccents("œuvre, æquo"))
        assertEquals("plain text, 123 ?!", stripAccents("plain text, 123 ?!"))
        assertEquals("", stripAccents(""))
    }
}
