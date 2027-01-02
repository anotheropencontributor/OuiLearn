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

package app.ouilearn.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.ouilearn.ui.components.onOneLine
import app.ouilearn.ui.components.within
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** What is left out of a text that is too long for its field. */
class WithinTest {
    @Test
    fun whatIsTypedGoesInWhole() {
        assertEquals("un chien", "un chien".within("un chie"))
        assertEquals("a".repeat(1_000), "a".repeat(1_000).within(""))
    }

    @Test
    fun aPasteIsCutAndTheTextAroundItStays() {
        assertEquals("a".repeat(1_000), "a".repeat(400_000).within(""))
        assertEquals("a".repeat(999), ("a".repeat(999) + "😀").within("a".repeat(999)), "no half of an emoji")
        val cut = ("Le " + "très ".repeat(5_000) + "chien").within("Le chien")
        assertEquals(1_000, cut.length)
        assertEquals("Le très" to "chien", cut.take(7) to cut.takeLast(5))
    }

    /** From a version without a limit. It can be made shorter and changed, but takes no more. */
    @Test
    fun aLongerTextStaysWhole() {
        val old = "début " + "mot ".repeat(300) + "fin"
        assertEquals(old, "un $old".within(old))
        assertEquals(old, "${old}ir".within(old))
        assertEquals(old.drop(3), old.drop(3).within(old))
        assertEquals(old.replaceFirst("début", "Début"), old.replaceFirst("début", "Début").within(old))
    }

    @Test
    fun theCursorStaysBehindWhatWasTyped() {
        val old = "a".repeat(600) + "b".repeat(600)
        val typed = TextFieldValue("a".repeat(600) + "é" + "b".repeat(600), TextRange(601))
        assertEquals(TextFieldValue(old, TextRange(600)), typed.within(old))
        val pasted = TextFieldValue("Le " + "é".repeat(5_000) + "chien", TextRange(5_003)).within("Le chien")
        assertEquals("Le " + "é".repeat(992) + "chien", pasted.text)
        assertEquals(TextRange(995), pasted.selection)
    }

    @Test
    fun `lines pasted in a field of one line come on one line`() {
        val pasted = TextFieldValue("la clé\nkey\n", TextRange(7))
        assertEquals(TextFieldValue("la clé key ", TextRange(7)), pasted.onOneLine())
        val typed = TextFieldValue("la clé", TextRange(2))
        assertSame(typed, typed.onOneLine())
    }
}
