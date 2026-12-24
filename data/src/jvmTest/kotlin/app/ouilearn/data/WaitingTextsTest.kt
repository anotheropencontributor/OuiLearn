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

package app.ouilearn.data

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class WaitingTextsTest {
    private val file = File(Files.createTempDirectory("waiting").toFile(), "waiting_texts.json").path

    private fun texts() = WaitingTexts(FileKeyValueStore(file))

    private fun message(text: String) = WaitingText(SharedKind.Message, text)

    private fun lookUp(text: String) = WaitingText(SharedKind.LookUp, text)

    @Test
    fun keepsTextsWholeAndInOrderAfterARestart() {
        val long = "Bonjour à tous,\n\n« Ça va ? » \"\\\n".repeat(2_000)
        texts().add(message(long))
        texts().add(WaitingText(SharedKind.Note, "à jeudi"))
        assertEquals(listOf(message(long), WaitingText(SharedKind.Note, "à jeudi")), texts().current.value)

        texts().remove(message(long))
        texts().remove(message("never there"))
        assertEquals(listOf(WaitingText(SharedKind.Note, "à jeudi")), texts().current.value)
        texts().clear()
        assertEquals(emptyList<WaitingText>(), texts().current.value)
    }

    @Test
    fun keepsNothingTwiceAndOneWordToLookUp() {
        val texts = texts()
        texts.add(message("a"))
        texts.add(lookUp("chat"))
        texts.add(message("b"))
        texts.add(message("a"))
        texts.add(lookUp("chien"))
        assertEquals(listOf(message("b"), message("a"), lookUp("chien")), texts.current.value)
    }

    @Test
    fun keepsTheLatestFew() {
        val texts = texts()
        for (i in 1..WaitingTexts.MOST + 2) texts.add(message("$i"))
        assertEquals((3..WaitingTexts.MOST + 2).map { message("$it") }, texts.current.value)
    }

    @Test
    fun startsEmptyWhenItCannotBeRead() {
        for (stored in listOf("", "nonsense", """[{"kind":"Later","text":"a"}]""")) {
            FileKeyValueStore(file).edit { putString(WaitingTexts.KEY, stored) }
            assertEquals(emptyList<WaitingText>(), texts().current.value)
        }
    }
}
