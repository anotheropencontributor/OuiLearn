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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.reading.Culture
import app.ouilearn.core.reading.CultureGroup
import app.ouilearn.core.reading.JokeKind
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingForm
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLicence
import app.ouilearn.core.reading.ReadingTheme
import app.ouilearn.core.reading.from
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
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
            // Public domain everywhere OuiLearn is distributed, or an official text open to reproduction. In the
            // US a work published in 1930 became public domain on 1 January 2026; raise the year each January.
            // Written texts are OuiLearn's own.
            assertTrue(
                t.year < 1931 || t.licence != ReadingLicence.PublicDomain || t.kind == ReadingKind.Written,
                "${t.id}: ${t.year} is too recent to be sure it is in the public domain",
            )
            if (t.kind == ReadingKind.Original) {
                assertTrue(!t.edition.isNullOrBlank() || !t.source.isNullOrBlank(), "${t.id}: an original names its edition or source")
            }
            // Licence Ouverte asks for the source and the date of the version reused.
            if (t.licence == ReadingLicence.LicenceOuverte) assertTrue(!t.source.isNullOrBlank(), "${t.id}: Licence Ouverte needs its source")
            if (t.kind == ReadingKind.Written) assertEquals(ReadingLicence.PublicDomain, t.licence, "${t.id}: a written text is OuiLearn's own")
        }
    }

    @Test
    fun everyLevelHasSomethingToRead() {
        // Enough at every level that a learner doesn't run out within a few weeks.
        Level.entries.forEach { level ->
            assertTrue(texts.count { it.level == level } >= 9, "too little to read at $level")
        }
        // Retold texts bridge the gap before the originals: at least six up to B1, two at B2.
        mapOf(Level.A1 to 6, Level.A2 to 6, Level.B1 to 6, Level.B2 to 2).forEach { (level, least) ->
            assertTrue(texts.count { it.level == level && it.kind == ReadingKind.Retold } >= least, "too few retold texts at $level")
        }
        // Originals start at B2, apart from songs and very short pieces at B1.
        texts.filter { it.kind == ReadingKind.Original && it.level < Level.B2 }.forEach { t ->
            assertTrue(t.level == Level.B1 && (t.form == ReadingForm.Song || t.wordCount <= 160), "${t.id}: originals are too hard below B2")
        }
    }

    @Test
    fun everyTextAsksTwoOrThreeQuestionsItAnswers() {
        // A text about culture is for the pleasure of it.
        val (culture, asked) = texts.partition { it.culture != null }
        assertTrue(culture.all { it.questions.isEmpty() || it.questions.size in 2..3 })
        asked.forEach { t ->
            // A long read asks at the end of its pages, so it may have up to two a page.
            assertTrue(t.questions.size in 2..maxOf(3, 2 * t.pages.size), "${t.id}: ${t.questions.size} questions")
            assertEquals(t.questions.size, t.pages.sumOf { it.questions.size }, "${t.id}: a question on no page")
            t.questions.forEach { q ->
                assertTrue(q.answer in q.choices && q.choices.toSet().size == q.choices.size && q.choices.size >= 3, "${t.id}: ${q.question}")
            }
        }
    }

    @Test
    fun theRightAnswerIsNotUsuallyTheLongest() {
        val questions = texts.flatMap { it.questions }
        val share = questions.count { q -> (q.choices - q.answer).all { it.length < q.answer.length } }.toDouble() / questions.size
        assertTrue(share < 0.4, "the right answer is the longest in ${(share * 100).toInt()} % of questions")
    }

    @Test
    fun linkedLessonsExist() {
        val lessons = Lessons.parse(File(deckDir, "lessons.json").readText()).lessons.map { it.id }.toSet()
        texts.forEach { t -> t.lessons.forEach { assertTrue(it in lessons, "${t.id}: unknown lesson $it") } }
    }

    @Test
    fun readingTime() {
        // A long read is cut into pages, each short enough for one sitting.
        texts.forEach { t -> t.pages.forEach { assertTrue(it.minutes in 1..10, "${t.id} page ${it.index + 1}: ${it.minutes} minutes") } }
        texts.filter { !it.paged }.forEach { assertTrue(it.minutes in 1..10, "${it.id}: ${it.minutes} minutes and one page") }
    }

    @Test
    fun pagesCoverTheWholeText() {
        texts.forEach { t ->
            assertEquals(t.paragraphs, t.pages.flatMap { it.paragraphs }, t.id)
            t.pages.forEach { assertEquals(t.paragraphs.indexOf(it.paragraphs.first()), it.firstParagraph, t.id) }
        }
        val parsed = Reading.parse(
            """{"version":1,"texts":[{"id":"x","level":"C1","kind":"original","title":"T","title_en":"T","author":"A","work":"W","year":1900,
            "paragraphs":[{"fr":"Un.","en":"One.","page":"I"},{"fr":"Deux.","en":"Two."},{"fr":"Trois.","en":"Three.","page":"II"}],
            "questions":[{"question":"Q1","question_en":"Q1","choices":["a","b","c"],"answer":"a","why":"w","page":0},
            {"question":"Q2","question_en":"Q2","choices":["a","b","c"],"answer":"a","why":"w"}]}]}""",
        ).texts.single()
        assertTrue(parsed.paged)
        assertEquals(listOf("I", "II"), parsed.pages.map { it.title })
        assertEquals(listOf(0, 2), parsed.pages.map { it.firstParagraph })
        assertEquals(listOf(listOf("Q1"), listOf("Q2")), parsed.pages.map { p -> p.questions.map { it.question } })
        assertEquals(ReadingForm.Story, parsed.form)
        assertEquals(ReadingLicence.PublicDomain, parsed.licence)
    }

    @Test
    fun anAuthorsRecordReadsTheSameOnEachOfTheirTexts() {
        val record = texts.associateWith { it.note.orEmpty().substringAfter("Author controversy: ", "") }
        val byAuthor = texts.filter { record.getValue(it).isNotEmpty() }.groupBy { it.author }
        assertTrue(byAuthor.isNotEmpty(), "no author's record was read")
        byAuthor.forEach { (author, theirs) ->
            assertEquals(texts.count { it.author == author }, theirs.size, "$author: every text of theirs carries the record")
            assertEquals(1, theirs.map { record.getValue(it) }.toSet().size, "$author: one sentence on every text")
        }
    }

    @Test
    fun linesThatArentFrenchHaveTheirFrenchUnderThem() {
        val goat = texts.single { it.id == "chevre-de-monsieur-seguin" }
        val provencal = goat.paragraphs.filter { "lou loup la mangé" in it.fr }
        assertEquals(2, provencal.size)
        provencal.forEach { assertTrue(it.footnote?.contains("le loup la mangea") == true, "« ${it.fr} » needs the French under it") }
        assertTrue(texts.flatMap { it.paragraphs }.all { it.footnote == null || it.footnote.isNotBlank() })
    }

    @Test
    fun textsAboutCultureSayWhatTheyAreAbout() {
        val culture = texts.filter { it.culture != null }
        assertEquals(culture, texts.filter { it.theme == ReadingTheme.Culture })
        for (t in culture) assertTrue(!t.hook.isNullOrBlank() && t.kind == ReadingKind.Written && t.minutes <= 3, "${t.id}: needs a line that says what it is about, and is a short text")
        assertTrue(texts.none { it.culture == null && it.hook != null })
        for (group in CultureGroup.entries) for (region in listOf(Region.France, Region.Quebec)) assertTrue(culture.count { it.culture == group && it.from == region } >= 4, "$group, $region")
    }

    @Test
    fun theNextTextAboutCultureSuitsTheLearner() {
        val first = Culture.next(texts, Level.A2, emptySet(), Region.Quebec)!!
        assertEquals(listOf(Level.A2, Region.Quebec), listOf(first.level, first.from))
        // Every one of them comes once: the level first, then the region.
        val read = mutableSetOf(first.id)
        while (true) {
            val next = Culture.next(texts, Level.A2, read, Region.Quebec) ?: break
            if (next.level != Level.A2) assertTrue(texts.none { it.culture != null && it.level == Level.A2 && it.id !in read })
            read += next.id
        }
        assertEquals(texts.filter { it.culture != null }.map { it.id }.toSet(), read)
        // From C1 on they are the hardest there are.
        assertEquals(Level.B2, Culture.next(texts, Level.C1, emptySet(), Region.France)?.level)
    }

    @Test
    fun aJokeADay() {
        val jokes = Culture.parseJokes(File(deckDir, "jokes.json").readText()).jokes
        assertEquals(jokes.size, jokes.distinctBy { it.id }.size)
        for (joke in jokes) {
            assertTrue(joke.ask.isNotBlank() && joke.askEn.isNotBlank(), joke.id)
            assertEquals(joke.kind == JokeKind.Joke, listOf(joke.answer, joke.answerEn, joke.why).all { !it.isNullOrBlank() }, joke.id)
        }
        val today = Culture.jokes(jokes, Level.A1, 20_000)
        assertTrue(today.size >= 20 && today.all { it.level <= Level.A2 })
        assertEquals(today.size, (20_000L..<20_000L + today.size).map { Culture.jokes(jokes, Level.A1, it).first() }.distinct().size)
        assertEquals(today.drop(1) + today.first(), Culture.jokes(jokes, Level.A1, 20_001))
        assertEquals(jokes.toSet(), Culture.jokes(jokes, Level.B2, 3).toSet())
        assertTrue(Culture.jokes(emptyList(), Level.A1, 3).isEmpty())
    }

    @Test
    fun someTextsAreFromQuebec() {
        assertTrue(texts.any { it.region == Region.Quebec }, "nothing from Québec")
    }

    /** A message about a routine says which version its steps need. */
    @Test
    fun theTextsWrittenAboutCultureAreKnownToBeNew() {
        for (text in texts.filter { it.culture != null }) {
            val since = if (text.id in CULTURE_BEFORE) null else "2.3.0"
            assertEquals(since, RoutineStep(RoutineKind.NamedText, text.id).since, text.id)
        }
    }

    private companion object {
        /** Texts about culture that were in Reading before the others came. */
        val CULTURE_BEFORE = setOf("cabane-a-sucre", "premier-juillet")
    }
}
