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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.otherForms
import app.ouilearn.core.notes.NoteSearch
import app.ouilearn.core.notes.NoteWords
import app.ouilearn.core.notes.noteFirstLine
import app.ouilearn.core.notes.noteStart
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The word line under a note, with the decks the app ships. */
class NoteWordsTest {
    /** Every word the line shows as the cursor goes through [text], by its dictionary form. */
    private fun shown(text: String): Set<String> = (0..text.length).mapNotNull { words.at(text, it)?.word?.term }.toSet()

    private fun at(text: String, word: String) = words.at(text, text.indexOf(word) + word.length)

    @Test
    fun aGlossOfManyPartsIsRead() {
        NoteWords(WordMarker(listOf(MarkWord("ha", "ha", "ha" + "-ha".repeat(6_000), Level.A1)))).prepare()
    }

    @Test
    fun aNoteBegunOnATurkishKeyboardIsRead() {
        assertEquals(null, words.at("İ", 1))
        assertEquals("il", words.at("İl", 2)?.word?.term)
    }

    @Test
    fun englishLinesAreLeftAlone() {
        for (line in listOf(
            "The main point is on page 32", "but it can change", "Do the four exercises", "two coins", "a seat or a square",
            "Bring the book on Monday", "ask about the difference", "Don't forget the accent!", "The verb comes at the end",
            "I still mix these up", "Test on chapter 4 next week",
        )) assertEquals(emptySet(), shown(line), line)
    }

    @Test
    fun aWordSelectedInAnEnglishLineIsLookedUp() {
        val line = "The main point is on page 32"
        val from = line.indexOf("main")
        assertEquals("main", words.selected(line, from, from + 4)?.word?.term)
        assertEquals(null, words.selected(line, 0, 3))
        assertEquals("avoir la flemme", words.selected("« avoir la flemme »", 0, 19)?.word?.term?.substringBefore(" ("))
    }

    @Test
    fun wordsWithoutTheirAccentsAreFound() {
        for ((typed, term) in listOf("eleve" to "élève", "ecole" to "école", "tres" to "très", "fenetre" to "fenêtre", "premiere" to "premier")) {
            val found = assertNotNull(words.at(typed, typed.length), typed)
            assertTrue(found.guessed, typed)
            assertEquals(term, found.word.term.substringBefore("/").substringBefore(" ("), typed)
            val inLine = "la $typed de ma soeur"
            assertEquals(term, assertNotNull(at(inLine, typed), inLine).word.term.substringBefore("/").substringBefore(" ("), inLine)
        }
        assertFalse(assertNotNull(words.at("élève", 2)).guessed)
    }

    @Test
    fun frenchLinesAndListsOfWordsAreRead() {
        assertEquals("accord", at("L'accord du participe passé", "accord")?.word?.term)
        assertEquals("rendre", at("rendre = to give back", "rendre")?.word?.term)
        assertEquals("but", at("but : goal", "but")?.word?.term)
        assertEquals("main", at("la main (hand)", "main")?.word?.term)
        assertEquals("aller", at("Je vais au marché.", "vais")?.word?.term)
        assertEquals("coin", at("au coin de la rue", "coin")?.word?.term)
        assertEquals(emptySet(), shown("= to give back"))
    }

    @Test
    fun theWordIsFoundWhereItStands() {
        val text = "Première ligne\nune fenêtre ouverte, et puis\nThe end"
        val found = assertNotNull(words.at(text, text.indexOf("fenêtre") + 3))
        assertEquals("fenêtre", text.substring(found.start, found.end))
        assertEquals(null, words.at(text, text.length))
        assertEquals(null, words.at("", 0))
        // A pasted page without a line break.
        val long = "Il y avait une fenêtre. ".repeat(1_500)
        assertEquals("fenêtre", words.at(long, long.lastIndexOf("fenêtre") + 2)?.word?.term)
    }

    @Test
    fun theSearchIgnoresAccentsAndOrder() {
        assertTrue(NoteSearch("ecole oeuvre").matches("L’œuvre", "Après l’école"))
        assertTrue(NoteSearch("ÉCOLE").matches("", "ecole"))
        assertTrue(NoteSearch("  ").isEmpty)
        assertFalse(NoteSearch("école gare").matches("école", "le train"))
        assertEquals("Une ligne puis une autre", noteStart("Une ligne\n\n  puis une autre\n"))
        assertTrue(noteStart("mot ".repeat(500)).length <= 201)
        assertEquals("Une ligne", noteFirstLine("\n  \nUne ligne\nune autre"))
    }

    @Test
    fun aResultShowsTheLineWithTheWordsFound() {
        val text = "Lundi\nune étagère\n\nune étagère et un fauteuil"
        assertEquals("une étagère et un fauteuil", NoteSearch("fauteuil etagere").line(text))
        assertEquals("une étagère", NoteSearch("etagere").line(text))
        assertEquals("Lundi", NoteSearch("cours").line(text))
        assertEquals("", NoteSearch("cours").line(" \n"))
        val long = "Il y avait dans la grande pièce du bas une table, quatre chaises, et un fauteuil"
        assertEquals("…chaises, et un fauteuil", NoteSearch("fauteuil").line(long))
        assertTrue("oeuvre".let { NoteSearch(it).line("œ".repeat(300) + " œuvre") }.isNotEmpty())
    }

    private companion object {
        val words: NoteWords by lazy {
            val dir = generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "app/src/main/assets/deck") }.first { File(it, "lessons.json").isFile }
            val all = DeckParser.parseIndex(File(dir, "index.json").readText()).filter { it.id != "sentences" }.flatMap { file ->
                DeckParser.parse(File(dir, file.file).readText()).entries.map {
                    MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All, otherForms = it.variants.otherForms)
                }
            }
            val grammar = GrammarWords.markWords(GrammarWords.parse(File(dir, "grammar.json").readText()))
            NoteWords(WordMarker(all, WordForms.parse(File(dir, "forms.json").readText()), grammar))
        }
    }
}
