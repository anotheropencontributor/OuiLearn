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

package app.ouilearn.ui.routine

import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import kotlin.test.Test
import kotlin.test.assertEquals

/** What is left of a routine's message when Android closes the app behind its page and opens it again. */
class RoutineMessageTest {
    private val code = RoutineCode.write(Routine(name = "Week 3", items = listOf(RoutineItem(RoutineKind.LeOuLa, 15))))
    private val whole = "Voici :\n$code\n\nOuiLearn-text:1:\ntitle | Québec\nfr | Bonjour.\n:end"

    /** The page is opened with the code alone, as only that is part of its address. */
    @Test
    fun theWholeMessageComesBackWithItsTexts() {
        val kept = RoutineMessage(whole).kept()
        val again = RoutineMessage(code)
        again.restore(kept)
        assertEquals(whole, again.text)
        assertEquals(whole, again.asked)
    }

    @Test
    fun aMessageStillThereIsNotReplacedByWhatWasSaved() {
        val message = RoutineMessage(code)
        val kept = message.kept()
        message.write("Bonjour")
        message.restore(kept)
        assertEquals("Bonjour", message.text)
        message.again()
        message.restore(kept)
        assertEquals("", message.text)
    }
}
