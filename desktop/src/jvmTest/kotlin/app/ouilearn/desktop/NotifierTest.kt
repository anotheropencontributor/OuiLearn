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

package app.ouilearn.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotifierTest {
    @Test
    fun linuxSendsTheTextAsGVariantStrings() {
        val command = Notifier.command("Linux", "C’est l’heure", "It's \\ time")!!
        assertEquals("gdbus", command.first())
        assertTrue("'C’est l’heure'" in command)
        assertTrue("'It\\'s \\\\ time'" in command)
    }

    @Test
    fun macPassesTheTextAsArgumentsNotScript() {
        val command = Notifier.command("Mac OS X", "Title \"quoted\"", "Body")!!
        assertEquals(listOf("Title \"quoted\"", "Body"), command.takeLast(2))
    }

    @Test
    fun windowsUsesATrayBalloon() {
        assertNull(Notifier.command("Windows 11", "a", "b"))
    }
}
