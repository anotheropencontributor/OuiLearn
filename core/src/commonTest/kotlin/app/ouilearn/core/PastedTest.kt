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

import app.ouilearn.core.text.plainLine
import kotlin.test.Test
import kotlin.test.assertEquals

class PastedTest {
    @Test
    fun otherApostrophesBecomeOneBetweenLetters() {
        for (mark in "´`‘′ʼ＇") assertEquals("L’école est là.", plainLine("L${mark}école est là."), "with $mark")
        // An opening quotation mark, minutes, and an apostrophe that is right already stay.
        assertEquals("‘Oui’ en 5′ : l'été, l’hiver", plainLine("‘Oui’ en 5′ : l'été, l’hiver"))
    }

    @Test
    fun aZeroWidthSpaceIsASpaceOnlyBetweenWords() {
        assertEquals("le chat dort.", plainLine("le\u200Bchat dort\u200B."))
        assertEquals("le chat", plainLine("\u200Ble \u200Bchat\u200B"))
        assertEquals("aujourd'hui", plainLine("aujourd'\u200Bhui"))
        assertEquals("bonjour", plainLine("bon\u00ADjour"))
    }

    @Test
    fun aPictureLeftBehindIsNoLetter() {
        assertEquals("le chat", plainLine("\uFFFCle chat\uFFFC"))
    }
}
