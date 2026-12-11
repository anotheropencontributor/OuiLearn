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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingKind
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReadingTest {
    private val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "reading.json").isFile }
    private val texts = Reading.parse(File(deckDir, "reading.json").readText()).texts

    @Test
    fun everyTextIsAttributedAndComplete() {
        assertEquals(texts.size, texts.map { it.id }.toSet().size)
        texts.forEach { t ->
            assertTrue(t.author.isNotBlank() && t.work.isNotBlank(), "${t.id}: needs an author and a work")
            assertTrue(!t.note.isNullOrBlank(), "${t.id}: needs a short context note")
            assertTrue(t.paragraphs.isNotEmpty() && t.paragraphs.all { it.fr.isNotBlank() && it.en.isNotBlank() }, "${t.id}: empty paragraph")
            // Public domain everywhere OuiLearn is distributed (published before 1930) or official federal law open to reproduction.
            val openLaw = t.edition?.contains("Reproduction of Federal Law Order") == true
            assertTrue(t.year < 1930 || openLaw, "${t.id}: ${t.year} is too recent to be sure it is in the public domain")
            if (t.kind == ReadingKind.Original) assertTrue(!t.edition.isNullOrBlank(), "${t.id}: an original names its edition")
        }
    }

    @Test
    fun everyLevelHasSomethingToRead() {
        listOf(Level.A1, Level.A2, Level.B1, Level.B2, Level.C1).forEach { level ->
            assertTrue(texts.any { it.level == level }, "nothing to read at $level")
        }
        assertTrue(texts.filter { it.level <= Level.B1 }.all { it.kind == ReadingKind.Retold }, "originals are too hard below B2")
    }

    @Test
    fun linkedLessonsExist() {
        val lessons = Lessons.parse(File(deckDir, "lessons.json").readText()).lessons.map { it.id }.toSet()
        texts.forEach { t -> t.lessons.forEach { assertTrue(it in lessons, "${t.id}: unknown lesson $it") } }
    }

    @Test
    fun readingTime() {
        texts.forEach { assertTrue(it.minutes in 1..10, "${it.id}: ${it.minutes} minutes") }
    }
}
