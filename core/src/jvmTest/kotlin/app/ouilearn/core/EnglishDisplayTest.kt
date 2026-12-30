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

import app.ouilearn.core.text.Punctuation
import kotlin.test.Test
import kotlin.test.assertEquals

class EnglishDisplayTest {
    /** The cards write a comma after each wording, also after its ? or !, which looks like a slip on the screen. */
    @Test
    fun wordingsWithAMarkOfTheirOwnHaveASlashBetweenThem() {
        assertEquals("how are you? / how’s it going?", Punctuation.english("how are you?, how's it going?"))
        assertEquals("no kidding? / really? / you’re joking!", Punctuation.english("no kidding?, really?, you're joking!"))
        assertEquals("Mrs, Ms, madam", Punctuation.english("Mrs, Ms, madam"))
        assertEquals("“Really?” she said. “No!”", Punctuation.english("\"Really?\" she said. \"No!\""))
    }
}
