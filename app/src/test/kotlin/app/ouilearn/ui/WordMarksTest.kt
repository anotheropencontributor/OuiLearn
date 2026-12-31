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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import app.ouilearn.ui.components.FoundWord
import app.ouilearn.ui.components.WordMarks
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordMarksTest {

    private val deckDir: File = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "reading.json").isFile }

    /** Every meaning of every card, as the app reads them for a text's glossary words. */
    private val meanings: Map<String, List<String>> by lazy {
        DECKS.flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries.map { it.id to it.en }
        }.toMap()
    }

    private fun bundledMarker(): WordMarker {
        val words = DECKS.flatMap { name ->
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
        assertTrue(found.any { it.surface == "y a" && it.word?.id == "il-y-a" })
    }

    /** « Repartit » shows the glossary's « repartir » (to reply), not the card for leaving again. */
    @Test
    fun aGlossaryTermInItsDictionaryFormCoversItsOtherForms() {
        val marker = bundledMarker()
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts
        fun found(id: String): List<FoundWord> {
            val text = reading.first { it.id == id }
            return text.paragraphs.flatMap { marksFor(text, marker).find(it.fr) }
        }
        assertTrue(found("lievre-tortue").any { it.surface == "Repartit" && it.word?.id == "glossary:repartir" && it.underline })
        assertTrue(found("roses-de-saadi").any { it.surface == "embaumée" && it.word?.id == "glossary:embaumé" })
        // A form the glossary copied from the text (« fût ») does not speak for every form of être.
        assertTrue(found("discours-methode").any { it.surface == "est" && it.word?.id == "lx-etre-verb" })
    }

    /** A word of the decks opens its card in every bundled text, even where the text's glossary explains it. */
    @Test
    fun readingWordsInTheDeckOpenTheirCards() {
        val marker = bundledMarker()
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts
        val problems = mutableListOf<String>()
        for (text in reading) {
            val marks = marksFor(text, marker)
            val textOnly = WordMarks.textOnly(text.glossary)
            for (p in text.paragraphs) {
                for (found in marks.find(p.fr)) {
                    val id = found.word?.id
                    // The anthem, which has no card. The word on its own is a woman from Marseille.
                    if (id == null && found.surface == "Marseillaise") continue
                    if (id != null && (!id.startsWith(WordMarks.GLOSSARY_PREFIX) || id in textOnly)) continue
                    // A glossary word means what the text says; it opens a card that means the same.
                    WordMarks.deckWord(found.surface, marker, found.word?.gloss, meanings)?.let { deck ->
                        problems += "${text.id}: « ${found.surface} » opens as ${id ?: "unknown"}, not its card ${deck.id}"
                    }
                }
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())

        /** What each place [surface] stands in the text opens. */
        fun opens(textId: String, surface: String): Set<String?> {
            val text = reading.first { it.id == textId }
            val marks = marksFor(text, marker)
            return text.paragraphs.flatMap { marks.find(it.fr) }.filter { it.surface.equals(surface, ignoreCase = true) }.map { it.word?.id }.toSet()
        }
        assertTrue("lx-corbeau-noun" in opens("corbeau-renard-simple", "corbeau"))
        assertTrue("lx-renard-noun" in opens("corbeau-renard-simple", "renard"))
        // A meaning further down the card counts: « Rien ne pousse » is pousser, to grow.
        assertEquals(setOf("lx-pousser-verb"), opens("soleil-mariage-simple", "pousse"))
        // The word the sentence reads, not the spelling alone: « Il sèche la terre » is sécher, not sec.
        assertEquals(setOf("lx-secher-verb"), opens("soleil-mariage-simple", "sèche"))
        // A card the text names (« tonne » is tonner here), and a word the text keeps as its own.
        assertEquals(setOf("lx-tonner-verb"), opens("barbier-calomnie", "tonne"))
        assertEquals(setOf(WordMarks.GLOSSARY_PREFIX + "brève"), opens("vaisseau-d-or", "brève"))
        // A card named by its dictionary form covers its forms the decks read as another word: « qui mousse de rayons ».
        assertEquals(setOf("lx-mousser-verb"), opens("dormeur-du-val", "mousse"))
        assertEquals(setOf("lx-recouvrer-verb"), opens("contrat-social", "recouvrant"))
        // A card named with its article is that word only: « le bien » is wealth, « il voyait bien » still the adverb.
        assertEquals(setOf("lx-bien-noun"), opens("princesse-de-cleves", "le bien"))
        assertEquals(setOf("lx-bien-adv"), opens("princesse-de-cleves", "bien"))
        // « Un sage » glossed "wise man" is the noun, not the adjective the spelling alone reads.
        assertEquals(setOf("lx-sage-noun"), opens("bisclavret-simple", "sage"))
    }

    /** An expression of a glossary opens where its text uses it, conjugated or with a word in between. */
    @Test
    fun everyGlossaryExpressionOpensInItsText() {
        val marker = bundledMarker()
        val texts = Reading.parse(File(deckDir, "reading.json").readText()).texts
        fun words(text: ReadingText): List<FoundWord> {
            val marks = marksFor(text, marker)
            return text.paragraphs.flatMap { listOfNotNull(it.fr, it.footnote) }.flatMap(marks::find)
        }
        val unopened = texts.flatMap { text ->
            val words = words(text).mapNotNull { it.word }
            text.glossary.filter { g ->
                (' ' in g.term || g.forms.isNotEmpty()) && words.none {
                    it.id == WordMarks.GLOSSARY_PREFIX + g.term || it.note == g.en || it.id == g.card
                }
            }.map { "${text.id}: « ${it.term} »" }
        }
        assertTrue("Glossary expressions that no tap opens (see tools/reading/glossary_forms.py):\n${unopened.joinToString("\n")}", unopened.isEmpty())

        fun word(textId: String, surface: String) = words(texts.first { it.id == textId }).firstOrNull { it.surface == surface }?.word
        // The sheet is headed by the glossary's term, not by the words of the text.
        assertEquals("tailler sa plume", word("monologue-figaro", "taille encore ma plume")?.term)
        assertEquals("rendre le change", word("egalite-hommes-femmes", "rendent le change")?.term)
        assertEquals("lx-fonde-adj", word("contrat-social", "est fondé à")?.id)
        assertEquals("s-y-prendre", word("barbier-calomnie", "s'y prenant")?.id)
    }

    /** « Avenant » is a name the decks have as a word. The glossary says who he is, and the name isn't underlined all through the tale. */
    @Test
    fun aNameTheGlossaryExplainsOpensWithoutAnUnderline() {
        val marker = bundledMarker()
        val texts = Reading.parse(File(deckDir, "reading.json").readText()).texts
        for ((id, name) in listOf("belle-aux-cheveux-d-or" to "Avenant", "candide-jardin" to "Martin", "tour-du-monde-simple" to "Suez", "chasse-galerie-simple" to "Baptiste")) {
            val text = texts.first { it.id == id }
            val marks = marksFor(text, marker)
            val found = text.paragraphs.flatMap { marks.find(it.fr) }.filter { it.surface == name }
            assertTrue("$id: $name", found.isNotEmpty() && found.all { it.word?.id == WordMarks.GLOSSARY_PREFIX + name && !it.underline })
        }
        // « L'université Laval » is no city there, and its glossary says what it is.
        val laval = texts.first { it.id == "universite-laval" }.let { text -> text.paragraphs.flatMap { marksFor(text, marker).find(it.fr) } }
        assertEquals(setOf(WordMarks.GLOSSARY_PREFIX + "Laval"), laval.filter { it.surface == "Laval" }.map { it.word?.id }.toSet())
        // A name no glossary explains still has no meaning.
        assertTrue(marker.tappable("Bonjour, Martin.").any { it.text == "martin" && it.word == null })
    }

    @Test
    fun aGlossaryWordInAnotherSenseKeepsTheTextsMeaning() {
        val marker = bundledMarker()
        val text = Reading.parse(File(deckDir, "reading.json").readText()).texts.first { it.id == "la-parure" }
        val marks = marksFor(text, marker)
        // « point » glossed "not" is not the card for a dot.
        val points = text.paragraphs.flatMap { marks.find(it.fr) }.filter { it.surface == "point" }
        assertTrue(points.isNotEmpty() && points.all { it.word?.id == WordMarks.GLOSSARY_PREFIX + "point" })
    }

    private fun marksFor(text: ReadingText, marker: WordMarker) = WordMarks(
        marker, WordMarks.glossaryMarker(text.glossary, marker), Level.A1, emptySet(), underline = true,
        lemmas = WordMarks.glossaryLemmas(text.glossary, marker),
        meanings = meanings,
        textOnly = WordMarks.textOnly(text.glossary),
    )

    @Test
    fun everyLetterInAllReadingPassagesAndLessonsIsTappable() {
        val marker = bundledMarker()
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts
        for (text in reading) {
            val glossary = WordMarks.glossaryMarker(text.glossary, marker)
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

    /**
     * A text stays open while the learner adds a word from its sheet or changes their level or the
     * underline in Settings. Its words then match those of the same text opened afresh with the new
     * choices, in every reading text with its glossary.
     */
    @Test
    fun aTextKeepsMatchingAFreshOneAsKnownWordsAndSettingsChange() {
        val marker = bundledMarker()
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts
        for (text in reading) {
            val open = marksFor(text, marker)
            val lines = text.paragraphs.flatMap { listOfNotNull(it.fr, it.footnote) }
            val ids = lines.flatMap { open.find(it) }.mapNotNull { it.word?.id }.distinct()
            val known = ids.filterIndexed { i, _ -> i % 2 == 0 }.toSet()
            for ((from, underline) in listOf(Level.B1 to true, Level.A1 to true, Level.C1 to false)) {
                val changed = open.copy(from = from, known = known, underline = underline)
                val fresh = WordMarks(
                    marker, WordMarks.glossaryMarker(text.glossary, marker), from, known, underline,
                    lemmas = WordMarks.glossaryLemmas(text.glossary, marker),
                    meanings = meanings,
                    textOnly = WordMarks.textOnly(text.glossary),
                )
                for (line in lines) {
                    assertEquals("'${text.id}' at $from, underline $underline: $line", fresh.find(line), changed.find(line))
                }
            }
        }
    }

    /**
     * The app reads the meanings of only the cards a glossary word may be ([WordMarks.cardsToCheck]);
     * in every reading text that must mark the words as the meanings of every card would.
     */
    @Test
    fun theCardsCheckedForAGlossaryAreEnoughToMarkEveryText() {
        val marker = bundledMarker()
        for (text in Reading.parse(File(deckDir, "reading.json").readText()).texts) {
            val checked = WordMarks.cardsToCheck(text.glossary, marker)
            val few = WordMarks(
                marker, WordMarks.glossaryMarker(text.glossary, marker), Level.A1, emptySet(), underline = true,
                lemmas = WordMarks.glossaryLemmas(text.glossary, marker),
                meanings = meanings.filterKeys { it in checked },
                textOnly = WordMarks.textOnly(text.glossary),
            )
            val all = marksFor(text, marker)
            for (line in text.paragraphs.flatMap { listOfNotNull(it.fr, it.footnote) }) {
                assertEquals("'${text.id}': $line", all.find(line), few.find(line))
            }
        }
    }

    private companion object {
        /** The decks the app reads words from, as `WordFinder.wordMarker` does. */
        val DECKS = listOf("core.json", "frequency.json", "topics.json")
    }
}
