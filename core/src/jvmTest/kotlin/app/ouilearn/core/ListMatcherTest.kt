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
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.otherForms
import app.ouilearn.core.export.AnkiExporter
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import app.ouilearn.core.wordlist.ListFile
import app.ouilearn.core.wordlist.ListItem
import app.ouilearn.core.wordlist.ListMatch
import app.ouilearn.core.wordlist.ListMatcher
import app.ouilearn.core.wordlist.WordList
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Lists matched with the real decks. */
class ListMatcherTest {
    private fun items(text: String, vararg own: Entry): List<ListItem> {
        val all = entries + own.associateBy { it.id }
        val matcher = if (own.isEmpty()) shared else matcher(all.values)
        val list = WordList.read(text)
        val englishFirst = matcher.englishFirst(list)
        return matcher.items(list, englishFirst, matcher.wanted(list, englishFirst).associateWith { all.getValue(it) })
    }

    private fun match(line: String) = items(line).single().match

    private fun one(line: String): Entry = assertIs<ListMatch.One>(match(line), line).also { assertFalse(it.differs, line) }.entry

    @Test
    fun aWordIsFoundHoweverAListWritesIt() {
        for (line in listOf("une valise", "la valise = suitcase", "valise", "Valise (n.f.)", "VALISE = a suitcase", "valise (à roulettes) = suitcase")) {
            assertEquals("valise", one(line).term, line)
        }
        assertEquals("à coups de", one("à coup de = by means of").term)
        assertEquals("salle de bains", one("la salle de bain = bathroom").term)
        assertEquals("tromper", one("se tromper = to be wrong").term)
        assertEquals("tromper", one("(se) tromper = to be wrong").term)
        assertEquals("école", one("l’école = school").term)
        assertEquals("connaître", one("connaitre = to know").term)
        assertEquals("sœur", one("une soeur = sister").term)
        assertEquals("rater son train", one("rater son train = to miss one’s train").term)
    }

    /** As a list has them side by side, and as the card and the export for Anki had them until 2.1.1. */
    @Test
    fun twoPhrasesOnOneLineLeadToBothCards() {
        for ((line, cards) in mapOf(
            "avoir chaud / avoir froid = to be hot / to be cold (a person)" to listOf("avoir-chaud", "avoir-froid"),
            "avoir faim/avoir soif" to listOf("j-ai-faim", "avoir-soif"),
            "il fait chaud / il fait froid = it's hot / it's cold (the weather)" to listOf("il-fait-chaud", "il-fait-froid"),
            "être de bonne humeur / être de mauvaise humeur" to listOf("de-bonne-humeur", "de-mauvaise-humeur"),
            "brancher / débrancher = to plug in / to unplug" to listOf("lx-brancher-verb", "lx-debrancher-verb"),
        )) assertEquals(cards, assertIs<ListMatch.Near>(match(line), line).entries.map { it.id }, line)
        assertEquals("avoir-froid", one("avoir froid = to be cold").id)
        assertEquals("lx-dixieme-adj", one("dixième = tenth").id)
        for (line in listOf("l'anglais", "anglais / anglaise = English", "anglaise = English")) assertEquals("lx-anglais-noun", one(line).id, line)
        assertEquals(ListMatch.None, match("avoir chaud / avoir zzz"))
    }

    @Test
    fun aConstructionIsFoundByTheHalfThatIsOnTheLine() {
        assertEquals("jusqu-a-ce-que", one("jusqu'à ce que = until").id)
        assertEquals("il-vaut-mieux", one("il vaut mieux que").id)
        assertEquals("il-vaut-mieux", one("il vaut mieux = it's better to").id)
    }

    /** The learner is asked, and a line whose English is another word's isn't offered the card. */
    @Test
    fun aLineALetterAwayFromACardIsOfferedIt() {
        fun near(line: String) = assertIs<ListMatch.Near>(match(line), line).entries.map { it.id }
        assertTrue("jusqu-a-ce-que" in near("jusqu'a se que = until"))
        assertTrue("lx-grammaire-noun" in near("la gramaire = grammar"))
        assertEquals(ListMatch.None, match("la gramaire = potato"))
        assertEquals(ListMatch.None, match("zzz"))
    }

    /** Nothing is left of « xxxx » once its plurals are off, and a card may be called that. */
    @Test
    fun aCardOfTheLearnersWithOnlyAPluralsLettersIsNoTrouble() {
        val own = Entry(id = "custom-1", type = EntryType.Word, level = Level.A1, term = "xxxx", en = listOf("a test"))
        assertIs<ListMatch.Near>(items("la gramaire = grammar", own).single().match)
    }

    @Test
    fun aFeminineFindsTheCardItIsOn() {
        val actor = one("un acteur = actor")
        assertEquals(actor.id, one("un acteur / une actrice = actor").id)
        assertEquals(actor.id, one("acteur, actrice = actor").id)
        assertEquals(actor.id, one("une actrice = actress").id)
        assertEquals("beau", one("beau, belle = beautiful").term)
        // As the export for Anki writes them.
        assertEquals("tp-demandeur-d-asile", one("demandeur d’asile / demandeuse d’asile = asylum seeker").id)
        val president = one("président de la République = president of France")
        assertEquals(president.id, one("président de la République / présidente de la République = president of France").id)
        // Two cards beside each other aren't one word.
        assertFalse(match("demandeur d’asile / demandeur d’emploi") is ListMatch.One)
    }

    @Test
    fun severalCardsAreToldApartByTheLineOrAskedAbout() {
        assertEquals(listOf("adjectif", "nom"), assertIs<ListMatch.Several>(match("frais")).entries.map { it.pos }.sortedBy { it })
        assertEquals("nom", one("les frais").pos)
        assertEquals("adjectif", one("frais = fresh").pos)
    }

    @Test
    fun anotherMeaningIsPointedOut() {
        assertTrue(assertIs<ListMatch.One>(match("un guichet = peephole")).differs)
        assertTrue(assertIs<ListMatch.One>(match("une valise = potato")).differs)
        assertFalse(assertIs<ListMatch.One>(match("une valise = suitcase, bag")).differs)
    }

    @Test
    fun aFormOrAMissingAccentIsOnlyOffered() {
        fun near(line: String) = assertIs<ListMatch.Near>(match(line), line).entries.map { it.term }
        assertTrue("cheval" in near("chevaux = horses"))
        assertTrue("été" in near("ete"))
        assertTrue("arc-en-ciel" in near("arcs en ciel"))
        assertTrue("tromper" in near("se tromper"))
        assertTrue("problème" in near("une problème"))
    }

    @Test
    fun aNumberInFiguresFindsItsCard() {
        for (line in listOf("4 = four", "four = 4", "4 = quatre", "quatre = 4")) assertEquals("quatre", one(line).term, line)
        assertEquals("troisième", one("3e = third").term.substringBefore(" / "))
        assertEquals(listOf("dix"), assertIs<ListMatch.Near>(match("10")).entries.map { it.term })
        // « Six » is French and English, so the other lines tell.
        assertEquals(listOf("à pied", "six"), items("on foot = à pied\n6 = six").map { assertIs<ListMatch.One>(it.match).entry.term })
        assertEquals("second", one("second = 2nd").term.substringBefore(" / "))
        // A list may number its lines.
        assertEquals("chien", assertIs<ListMatch.One>(match("1 = chien")).entry.term)
        assertEquals(ListMatch.None, match("47 = forty-seven"))
    }

    @Test
    fun aWordWithNoCardMakesOne() {
        val item = items("une salle d’embarquement géante = a giant departure lounge; big hall").single()
        assertEquals(ListMatch.None, item.match)
        val card = item.card(item.english.joinToString("; "), item.french.gender, Level.B1)
        assertEquals("salle d’embarquement géante", card.term)
        assertEquals(Gender.Feminine, card.gender)
        assertEquals(EntryType.Word, card.type)
        assertEquals(listOf("a giant departure lounge", "big hall"), card.en)
        assertEquals(listOf("custom"), card.tags)
        val phrase = items("filer entre les pattes du chat = to slip away").single()
        assertFalse(phrase.asksGender("to slip away"))
        assertEquals(EntryType.Expression, phrase.card("to slip away", null, Level.A1).type)
        assertTrue(items("zorglub = thing").single().asksGender("thing"))
    }

    @Test
    fun theSideWithTheEnglishIsFoundFromTheWholeList() {
        val turned = items("the station = la gare\nto eat = manger\ntrain = train\nsuitcase = valise")
        assertEquals(listOf("gare", "manger", "train", "valise"), turned.map { assertIs<ListMatch.One>(it.match).entry.term })
        assertEquals(listOf("train", "orange"), items("train = train\norange = orange").map { it.french.text })
    }

    @Test
    fun theWaysATextbookWritesANounFindItsCard() {
        val written = listOf("un/une élève" to "élève", "le ou la dentiste" to "dentiste", "un(e) ami(e)" to "ami", "élève (un, une)" to "élève", "dentiste, le/la" to "dentiste", "gare (feminine)" to "gare", "école, l’" to "école", "valise, une" to "valise", "gare (la)" to "gare", "une voiture [f]" to "voiture")
        for ((line, term) in written) {
            val match = items(line).single().match
            assertEquals(term, (match as? ListMatch.One)?.entry?.term, "$line: $match")
        }
        assertTrue("souvenir" in assertIs<ListMatch.Near>(items("se souvenir de = to remember").single().match).entries.map { it.term.removePrefix("se ") })
        assertTrue(assertIs<ListMatch.Near>(items("demander qqch à qqn = to ask").single().match).entries.any { it.term == "demander" })
    }

    @Test
    fun aWordWrittenTwiceIsThereOnce() {
        val items = items("une valise = suitcase\nvalise = case\nzorglub = thing\nzorglub = gadget")
        assertEquals(listOf(listOf(1, 2), listOf(3, 4)), items.map { it.lines })
        assertEquals(listOf("thing", "gadget"), items[1].english)
    }

    @Test
    fun theLearnersOwnCardComesFirst() {
        val own = Entry("user-1", EntryType.Word, Level.A1, "guichet", listOf("ticket window"), Gender.Masculine, tags = listOf("custom"))
        assertEquals("user-1", assertIs<ListMatch.One>(items("un guichet = ticket window", own).single().match).entry.id)
        assertEquals("user-1", assertIs<ListMatch.One>(items("un guichet", own).single().match).entry.id)
    }

    /** What the app exports for Anki can come back, so nearly every card must be found by its own line. */
    @Test
    fun theAppsOwnExportFindsItsCards() {
        val sample = entries.values.filter { !it.unlisted }.sortedBy { it.id }.filterIndexed { i, _ -> i % 53 == 0 }.take(WordList.LINES)
        val text = assertIs<ListFile.Read>(ListFile.table(AnkiExporter.export(sample))).text
        val found = items(text).mapNotNull { (it.match as? ListMatch.One)?.entry?.id }.toSet()
        val missing = sample.filter { it.id !in found }
        assertTrue(missing.size <= sample.size / 50, "${missing.size} of ${sample.size}: " + missing.take(30).joinToString { it.shownTerm() + " = " + it.en })
    }

    private companion object {
        val entries: Map<String, Entry> by lazy {
            listOf("core", "topics", "frequency").flatMap { DeckParser.parse(File("../app/src/main/assets/deck/$it.json").readText()).entries }.associateBy { it.id }
        }

        val forms by lazy { WordForms.parse(File("../app/src/main/assets/deck/forms.json").readText()) }

        val shared by lazy { matcher(entries.values) }

        fun matcher(all: Collection<Entry>) =
            ListMatcher(WordMarker(all.map { MarkWord(it.id, it.term, it.en.first(), it.level, it.pos, regional = it.region != Region.All, otherForms = it.variants.otherForms) }, forms))
    }

    @Test
    fun theLineThatIntroducesAListIsNoWord() {
        assertEquals(listOf("une valise", "le guichet"), WordList.read("Hi everyone, here are this week’s words:\nune valise = suitcase\n\nThe station:\nle guichet = ticket office").lines.map { it.first })
        assertEquals(1, WordList.read("bonjour:").lines.size)
        // Words whose English is still to be written are no headings.
        assertEquals(listOf("la valise", "le guichet"), WordList.read("la valise :\nle guichet :").lines.map { it.first })
        assertEquals(listOf("une valise", "le quai", "le guichet"), WordList.read("une valise: suitcase\nle quai:\nle guichet: ticket office").lines.map { it.first })
        assertEquals("hello", WordList.read("bonjour: hello\nsalut: hi").lines.first().second)
    }
}
