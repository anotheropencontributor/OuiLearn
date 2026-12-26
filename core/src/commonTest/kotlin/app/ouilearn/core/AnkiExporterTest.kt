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

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Register
import app.ouilearn.core.export.AnkiExporter
import app.ouilearn.core.wordlist.ListFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnkiExporterTest {
    private fun notes(text: String) = text.lines().filter { it.isNotEmpty() && !it.startsWith("#") }

    @Test
    fun aFieldThatStartsWithAQuoteDoesNotSwallowTheNotesAfterIt() {
        // Anki reads a field that starts with " as quoted, up to the next ", across lines and tabs.
        val own = Entry("user-1", EntryType.Expression, Level.A2, "« Santé ! »", listOf("\"Cheers!", "to your health"))
        val chat = Entry("lx-chat", EntryType.Word, Level.A1, "chat", listOf("cat"))
        val lines = notes(AnkiExporter.export(listOf(own, chat)))
        assertEquals(2, lines.size)
        assertTrue(lines.all { line -> line.split('\t').none { it.startsWith("\"") } }, lines.toString())
        assertEquals(4, lines[0].split('\t').size)
        assertTrue("&quot;Cheers!" in lines[0])
    }

    @Test
    fun theFileNamesItsSourcesAndLicenceWithoutAddingACard() {
        val chat = Entry("lx-chat", EntryType.Word, Level.A1, "chat", listOf("cat"))
        val text = AnkiExporter.export(listOf(chat))
        assertTrue(text.startsWith("#separator:tab\n#html:true\n#columns:"), text)
        val credit = text.lines().single { it.startsWith("# ") }
        for (name in listOf("OuiLearn", "Lexique", "Wiktionary", "CC BY-SA 4.0")) assertTrue(name in credit, credit)
        assertEquals(1, notes(text).size)
        assertEquals(ListFile.Read("chat\tcat"), ListFile.read(text.encodeToByteArray(), "words.txt"))
    }

    /** Anki takes a line that starts with # for a comment. */
    @Test
    fun aCardThatStartsWithAHashIsNotLeftOut() {
        val own = Entry("user-1", EntryType.Expression, Level.A2, "#jesuis", listOf("a hashtag"))
        val text = AnkiExporter.export(listOf(own))
        assertTrue(notes(text).single().startsWith("&#35;jesuis\t"), text)
        assertEquals(ListFile.Read("#jesuis\ta hashtag"), ListFile.read(text.encodeToByteArray(), "words.txt"))
    }

    @Test
    fun explicitMeaningsGoOutOnlyWhenTheyAreShown() {
        val word = Entry("lx-mot", EntryType.Word, Level.B1, "mot", listOf("thing"), explicit = listOf("(vulgar) other thing"))
        assertEquals("thing", notes(AnkiExporter.export(listOf(word))).single().split('\t')[1])
        assertEquals("thing; (vulgar) other thing", notes(AnkiExporter.export(listOf(word), showExplicit = true)).single().split('\t')[1])
    }

    @Test
    fun aNoteSaysHowCasualTheWordIsAndWhichTopicsItIsIn() {
        val word = Entry("lx-fric", EntryType.Word, Level.B1, "fric", listOf("money"), register = Register.Informal, tags = listOf("argent"))
        val plain = Entry("lx-chat", EntryType.Word, Level.A1, "chat", listOf("cat"))
        val (first, second) = notes(AnkiExporter.export(listOf(word, plain), topics = mapOf("lx-fric" to listOf("money", "slang")))).map { it.split('\t') }
        assertTrue("familier" in first[2])
        assertEquals("ouilearn word B1 argent topic::money topic::slang", first[3])
        assertEquals("", second[2])
        assertEquals("ouilearn word A1", second[3])
    }

    /** The lines of a text pasted from Word, Pages, or a web page into the notes of a card. */
    @Test
    fun everyKindOfLineEndStaysInItsCard() {
        for (end in listOf("\n", "\r\n", "\r", "\u000B", "\u000C", "\u0085", "\u2028", "\u2029")) {
            val own = Entry("user-1", EntryType.Word, Level.A1, "chat", listOf("cat"), notes = "le mien${end}et le tien")
            val text = AnkiExporter.export(listOf(own))
            assertTrue("le mien et le tien" in notes(text).single(), text)
            assertEquals(ListFile.Read("chat\tcat", leftOut = 1), ListFile.read(text.encodeToByteArray(), "words.txt"))
        }
    }
}
