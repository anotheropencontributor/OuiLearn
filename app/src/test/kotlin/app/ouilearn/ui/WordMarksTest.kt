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

package app.ouilearn.ui

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import app.ouilearn.ui.components.WordMarks
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class WordMarksTest {

    private val deckDir: File = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "reading.json").isFile }

    private fun bundledMarker(): WordMarker {
        val words = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries.map {
                MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All)
            }
        }
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val grammar = GrammarWords.markWords(GrammarWords.parse(File(deckDir, "grammar.json").readText()))
        return WordMarker(words, forms, grammar)
    }

    @Test
    fun glossaryOverlapNeverDropsSurroundingWords() {
        val marker = bundledMarker()
        // Simulate a glossary word « point » overlapping the multi-word span « n'y a point ».
        val glossary = WordMarker(listOf(MarkWord("glossary:point", "point", "not at all", Level.C2)))
        val marks = WordMarks(marker, glossary, Level.A1, emptySet(), underline = true)
        val sentence = "Il n’y a point de hasard."
        val found = marks.find(sentence)
        val covered = BooleanArray(sentence.length)
        for (fw in found) {
            for (i in fw.start until fw.end) covered[i] = true
        }
        for (i in sentence.indices) {
            if (sentence[i].isLetter()) {
                assertTrue(
                    "Letter '${sentence[i]}' at index $i in '$sentence' became unclickable; spans=${found.map { it.surface }}",
                    covered[i],
                )
            }
        }
        assertTrue(found.any { it.surface == "point" && it.word?.id == "glossary:point" })
        assertTrue(found.any { it.surface == "a" && it.word?.id == "lx-avoir-verb" })
    }

    @Test
    fun everyLetterInAllReadingPassagesAndLessonsIsTappable() {
        val marker = bundledMarker()
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts
        for (text in reading) {
            val glossary = text.glossary.takeIf { it.isNotEmpty() }?.let { list ->
                WordMarker(list.map { MarkWord("glossary:${it.term}", it.term, it.en, Level.C2) })
            }
            val marks = WordMarks(marker, glossary, Level.A1, emptySet(), underline = true)
            for (p in text.paragraphs) {
                val found = marks.find(p.fr)
                val covered = BooleanArray(p.fr.length)
                for (fw in found) {
                    for (i in fw.start until fw.end) covered[i] = true
                }
                for (i in p.fr.indices) {
                    if (p.fr[i].isLetter()) {
                        assertTrue(
                            "Uncovered letter '${p.fr[i]}' in reading '${text.id}' near '${p.fr.substring(maxOf(0, i - 10), minOf(p.fr.length, i + 10))}'",
                            covered[i],
                        )
                    }
                }
            }
        }

        val lessons = Lessons.parse(File(deckDir, "lessons.json").readText()).lessons
        val lessonMarks = WordMarks(marker, null, Level.A1, emptySet(), underline = true)
        fun assertAllLettersTappable(source: String, fr: String) {
            val found = lessonMarks.find(fr)
            val covered = BooleanArray(fr.length)
            for (fw in found) {
                for (i in fw.start until fw.end) covered[i] = true
            }
            for (i in fr.indices) {
                if (fr[i].isLetter()) {
                    assertTrue(
                        "Uncovered letter '${fr[i]}' in $source: '$fr'",
                        covered[i],
                    )
                }
            }
        }
        for (lesson in lessons) {
            for (ex in lesson.examples) {
                assertAllLettersTappable("lesson '${lesson.id}'", ex.fr)
            }
        }
        for (deckName in listOf("core.json", "topics.json")) {
            val entries = DeckParser.parse(File(deckDir, deckName).readText()).entries
            for (entry in entries) {
                for (ex in entry.examples) {
                    assertAllLettersTappable("$deckName '${entry.id}'", ex.fr)
                }
            }
        }
        val mistakes = app.ouilearn.core.mistakes.Mistakes.parse(File(deckDir, "mistakes.json").readText()).mistakes
        for (m in mistakes) {
            for (ex in m.examples) {
                assertAllLettersTappable("mistake '${m.id}' right", ex.right)
            }
        }
    }
}
