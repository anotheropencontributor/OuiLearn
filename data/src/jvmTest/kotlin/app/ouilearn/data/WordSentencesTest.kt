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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.reading.KnownWords
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/** The sentences a word's page shows, from the bundled lessons and texts. */
class WordSentencesTest {
    private suspend fun idOf(term: String, pos: String) =
        db.entries().withTerms(listOf(term)).map { it.id }.first { deck.get(it)?.pos == pos }

    private suspend fun meetings(term: String, pos: String, level: Level) = deck.finder.sentences.of(idOf(term, pos), level)

    @Test
    fun aCommonWordShowsThreeSentencesAndHasMore() = runBlocking {
        val aller = meetings("aller", "verbe", Level.A2)
        assertEquals(WordSentences.SENTENCES, aller.sentences.size)
        assertEquals(3, aller.sentences.map { it.source }.toSet().size)
        assertTrue(aller.sentences.any { it.source.lesson } && aller.sentences.any { !it.source.lesson })
        assertTrue(aller.more.isNotEmpty())
        assertTrue(aller.sources.containsAll(aller.more))
    }

    @Test
    fun aSentenceIsAtTheLearnersLevelAndReadsAsTheWord() = runBlocking {
        val marker = deck.finder.wordMarker()
        for ((term, pos) in listOf("aller" to "verbe", "femme" to "nom", "grand" to "adjectif", "temps" to "nom", "être" to "verbe")) {
            for (level in listOf(Level.A1, Level.B1)) {
                val id = idOf(term, pos)
                for (s in deck.finder.sentences.of(id, level).sentences) {
                    assertTrue("$term: ${s.source}", s.source.level <= level)
                    val word = marker.tappable(s.fr).single { it.start == s.start && it.end == s.end }
                    assertEquals(id, word.word?.id)
                    assertEquals(null, word.other)
                }
            }
        }
    }

    @Test
    fun aSentenceOfATextSaysWhichParagraphItIsIn() = runBlocking {
        val texts = ContentRepository(SourceAssets()).reading().texts.associateBy { it.id }
        val sentences = listOf("aller" to "verbe", "femme" to "nom", "temps" to "nom").flatMap { (term, pos) -> meetings(term, pos, Level.B1).sentences }
        assertTrue(sentences.any { (it.paragraph ?: 0) > 0 })
        for (s in sentences) {
            if (s.source.lesson) assertEquals(null, s.paragraph)
            else assertTrue(s.fr, s.fr in texts.getValue(s.source.id).paragraphs[s.paragraph!!].fr)
        }
    }

    @Test
    fun aTextThatExplainsAnotherWordIsNotListed() = runBlocking {
        // In « Le Barbier de Séville », « cuirassé » is wearing armour; in « L'Albatros », « mime » is the verb.
        val uses = deck.finder.textUses()
        assertTrue("barbier-calomnie" !in uses.of(idOf("cuirassé", "nom")))
        assertTrue("albatros" !in uses.of(idOf("mime", "nom")) && "albatros" in uses.of(idOf("mimer", "verbe")))
        assertTrue(meetings("cuirassé", "nom", Level.C2).sentences.none { it.source.id == "barbier-calomnie" })
        assertTrue(meetings("mimer", "verbe", Level.C2).sources.any { it.id == "albatros" })
    }

    /** The finder reads the feminine of a noun of several words from its stored card. */
    @Test
    fun aFeminineOfSeveralWordsOpensItsNoun() = runBlocking {
        val id = db.entries().withTerms(listOf("petit ami")).single().id
        assertEquals(listOf(id), deck.finder.wordMarker().marks("ma petite amie").map { it.word.id })
    }

    /** And its other spelling, « à coup de » for « à coups de », which a search finds too. */
    @Test
    fun aPhraseWrittenAnotherWayOpensItsCard() = runBlocking {
        val marker = deck.finder.wordMarker()
        for ((text, term) in mapOf("à coup de" to "à coups de", "en tous cas" to "en tout cas", "porte-clé" to "porte-clés", "salle de bain" to "salle de bains")) {
            val card = db.entries().withTerms(listOf(term)).single()
            assertEquals(text, listOf(card.id), marker.marks(text).map { it.word.id })
            assertTrue(text, BrowseSearch(text).isWhole(SearchTexts.of(DeckParser.decodeEntry(card.json))))
        }
    }

    @Test
    fun aWordsPageFindsItsExpressionsTheEasiestFirst() = runBlocking {
        val expressions = deck.finder.expressionWords()
        val entries = deck.getAll(expressions.using(idOf("besoin", "nom"))).values
        assertTrue(entries.any { it.term == "avoir besoin de" })
        val coup = expressions.using(idOf("coup", "nom")).let { ids -> deck.getAll(ids).let { found -> ids.map(found::getValue) } }
        assertEquals(coup.map { it.level }.sorted(), coup.map { it.level })
        assertTrue(coup.none { it.unlisted })
    }

    @Test
    fun aSuggestedTextIsUnreadAtTheLevelAndUsesTheWords() = runBlocking {
        val words = listOf("fromage", "corbeau", "renard").mapTo(LinkedHashSet()) { idOf(it, "nom") }
        val first = checkNotNull(deck.finder.textWith(words, Level.A1, emptySet(), Region.France, day = 0))
        assertEquals(Level.A1, first.text.level)
        assertTrue(words.count { first.text.id in deck.finder.textUses().of(it) } == first.words && first.words >= 2)
        val next = deck.finder.textWith(words, Level.A1, setOf(first.text.id), Region.France, day = 0)
        assertTrue(next?.text?.id != first.text.id)
        // The day after, words that two texts have don't lead to the same one.
        val more = words + listOf("train", "gare", "billet").map { idOf(it, "nom") }
        val days = (0L..3L).map { checkNotNull(deck.finder.textWith(more, Level.A1, emptySet(), Region.France, day = it)).text.id }
        assertTrue(days[0] != days[1] && days[0] == days[2] && days[1] == days[3])
        // One word, or words that most texts have, are no reason to read a text.
        assertEquals(null, deck.finder.textWith(setOf(words.first()), Level.A1, emptySet(), Region.France, day = 0))
        assertEquals(null, deck.finder.textWith(setOf(idOf("être", "verbe"), idOf("avoir", "verbe")), Level.A1, emptySet(), Region.France, day = 0))
    }

    @Test
    fun theWordsKnownInATextAreCountedOnce() = runBlocking {
        val texts = ContentRepository(SourceAssets()).reading().texts.filter { it.level == Level.A1 }
        val before = deck.finder.knownIn(Level.A1)
        assertEquals(texts.map { it.id }.toSet(), before.keys)
        assertTrue(before.values.all { it.known == 0 && it.words > 20 })
        // « le corbeau » stands in its fable several times.
        val raven = "corbeau-renard-simple"
        val study = StudyRepository(db)
        for (word in listOf("corbeau", "renard", "fromage")) study.mark(idOf(word, "nom"), Flag.Mastered, Settings())
        val after = deck.finder.knownIn(Level.A1)
        assertEquals(KnownWords(3, before.getValue(raven).words), after.getValue(raven))
        assertTrue(after.any { (id, known) -> id != raven && known.known > 0 } && after.values.any { it.known == 0 })
    }

    @Test
    fun aTextOfTheOtherRegionWaitsForOneWithAsManyWords() = runBlocking {
        // Each region's own everyday texts at A2, with the words only they have between them.
        val texts = ContentRepository(SourceAssets()).reading().texts.filter { it.level == Level.A2 }
        val uses = deck.finder.textUses()
        val marker = deck.finder.wordMarker()
        val words = texts.associate { t -> t.id to t.paragraphs.flatMapTo(HashSet()) { p -> marker.tappable(p.fr).mapNotNull { w -> w.word?.takeIf { !it.grammar }?.id } } }
        val quebec = texts.first { it.region == Region.Quebec }
        val france = texts.first { t -> t.region == Region.France && (words.getValue(t.id) intersect words.getValue(quebec.id)).count { t.id in uses.of(it) && quebec.id in uses.of(it) } > 3 }
        val others = texts.map { it.id }.toSet() - quebec.id - france.id
        val both = (words.getValue(france.id) intersect words.getValue(quebec.id)).filter { t -> france.id in uses.of(t) && quebec.id in uses.of(t) }.toSet()
        for (day in 0L..1L) {
            assertEquals(quebec.id, deck.finder.textWith(both, Level.A2, others, Region.Quebec, day)?.text?.id)
            assertEquals(france.id, deck.finder.textWith(both, Level.A2, others, Region.France, day)?.text?.id)
        }
    }

    @Test
    fun aWordOfTheLearnersOwnHasNone() = runBlocking {
        val id = DeckRepository.CUSTOM_PREFIX + "covoit"
        deck.own.save(Entry(id = id, type = EntryType.Word, level = Level.A1, term = "covoit", en = listOf("ride share")))
        assertEquals(WordMeetings(), deck.finder.sentences.of(id, Level.C2))
    }

    companion object {
        private lateinit var db: OuiDatabase
        private lateinit var deck: DeckRepository

        @BeforeClass
        @JvmStatic
        fun setUp() = runBlocking<Unit> {
            db = memoryDatabase()
            deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            deck.installBundledDecks()
        }

        @AfterClass
        @JvmStatic
        fun tearDown() = db.close()
    }
}
