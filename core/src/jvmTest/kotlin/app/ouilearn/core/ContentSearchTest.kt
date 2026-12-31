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
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.search.ContentSearch
import app.ouilearn.core.search.PracticeHit
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContentSearchTest {
    private val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }
    private val lessons = Lessons.parse(read("lessons")).lessons
    private val texts = Reading.parse(read("reading")).texts
    private val situations = DeckParser.parseSituations(read("situations"))
    private val search = ContentSearch(
        points = GrammarPoints.parse(read("points")),
        lessons = lessons,
        mistakes = Mistakes.parse(read("mistakes")).mistakes,
        situations = situations,
        texts = texts,
        topics = DeckParser.parse(read("topics")).topics,
    )

    private fun read(name: String) = File(deckDir, "$name.json").readText()

    private fun lessonsFor(query: String) = search.search(query).lessons.map { it.id }

    private fun teaching(tense: VerbTense) = Lessons.teaching(tense, lessons)!!.id

    private fun placesFor(query: String) = search.search(query).places

    @Test
    fun grammarFindsItsLessonInEitherLanguage() {
        assertContains(lessonsFor("object pronouns"), "a2-object-pronouns")
        assertContains(lessonsFor("COD"), "a2-object-pronouns")
        val imparfait = teaching(VerbTense.Imparfait)
        for (query in listOf("imparfait", "imperfect", "Imparfait ")) assertContains(lessonsFor(query), imparfait, query)
        val past = lessonsFor("past tense")
        assertContains(past, teaching(VerbTense.PasseCompose))
        assertContains(past, imparfait)
    }

    @Test
    fun aTopicIsFoundByItsNameAndItsSummary() {
        fun topicsFor(query: String) = search.search(query).topics.map { it.id }
        for (query in listOf("health", "Santé", "sante", "pharmacy", "pharmacie")) assertContains(topicsFor(query), "health", query)
        assertEquals("food", topicsFor("cooking").first())
        assertContains(topicsFor("animaux"), "animals")
        assertEquals(emptyList(), topicsFor("subjunctive"))
        // Work and careers comes before In the news, which has "work" in its summary.
        assertEquals("work", topicsFor("work").first())
        assertEquals("health", topicsFor("santé").first())
        for (query in listOf("the", "and", "with", "avec", "les", "pour")) assertEquals(emptyList(), topicsFor(query), query)
        assertContains(topicsFor("food and cooking"), "food")
    }

    @Test
    fun aTenseAndAMistakeArePracticeToo() {
        val practice = search.search("subjunctive").practice
        assertContains(practice, PracticeHit.Tense(VerbTense.Subjonctif))
        assertTrue(practice.any { it is PracticeHit.Slip }, "no mistake about the subjonctif")
        assertContains(search.search("past tense").practice, PracticeHit.Tense(VerbTense.PasseCompose))
    }

    @Test
    fun smallWordsAreFoundByWhatAClassCallsThem() {
        fun groups(query: String) = search.search(query).practice.filterIsInstance<PracticeHit.Words>().map { it.group }
        for (query in listOf("y or en", "y and en", "y et en")) assertContains(groups(query), WordGroup.YEn, query)
        for (query in listOf("pronoun order", "double pronouns", "doubles pronoms")) assertContains(groups(query), WordGroup.Order, query)
    }

    @Test
    fun aContrastOfTensesIsFoundEitherWayRound() {
        fun groups(query: String) = search.search(query).practice.filterIsInstance<PracticeHit.Contrast>().map { it.group }
        for (query in listOf("passé composé vs imparfait", "imparfait vs passé composé", "passe compose or imparfait", "imparfait ou passé composé")) assertContains(groups(query), TenseGroup.ImparfaitPasseCompose, query)
        for (query in listOf("futur simple vs futur proche", "futur proche or futur simple")) assertContains(groups(query), TenseGroup.ProcheSimple, query)
        for (query in listOf("when to use the subjonctif", "indicatif vs subjonctif")) assertContains(groups(query), TenseGroup.SubjonctifIndicatif, query)
        assertContains(groups("conditional perfect"), TenseGroup.ConditionnelPasse)
        assertContains(placesFor("compare the tenses"), SearchPlace.CompareTenses)
    }

    @Test
    fun everyTenseIsFoundByItsName() {
        for (tense in VerbTense.entries) {
            val name = tense.name.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ").replace("Plus Que Parfait", "plus-que-parfait")
            assertContains(search.search(name).practice, PracticeHit.Tense(tense), name)
        }
    }

    @Test
    fun aPageIsFoundByItsNameInEitherLanguage() {
        for (place in SearchPlace.entries) {
            for (name in place.names) {
                val hits = search.search(name)
                val found = if (place.trainer) hits.practice.contains(PracticeHit.Trainer(place)) else place in hits.places
                assertTrue(found, "$name doesn't find $place")
            }
        }
        assertEquals(listOf(SearchPlace.Routine, SearchPlace.PasteRoutine), placesFor("routine"))
        assertEquals(listOf(SearchPlace.Proverbs), placesFor("proverbs"))
    }

    @Test
    fun aSettingIsFoundByWhatItIsCalled() {
        for ((query, place) in listOf(
            "backup" to SearchPlace.DataSettings, "sauvegarde" to SearchPlace.DataSettings, "backups" to SearchPlace.DataSettings,
            "dark mode" to SearchPlace.AppearanceSettings, "text size" to SearchPlace.AppearanceSettings,
            "voice" to SearchPlace.SoundSettings, "daily goal" to SearchPlace.StudySettings, "vibrations" to SearchPlace.MotionSettings,
            "card direction" to SearchPlace.StudySettings, "langue de l'interface" to SearchPlace.GeneralSettings, "mode nuit" to SearchPlace.AppearanceSettings,
        )) {
            assertEquals(listOf(place), placesFor(query), query)
        }
        // The other pages come first: "card sets" would otherwise stand before the learner's own cards.
        for (query in listOf("cards", "cartes", "text", "language")) {
            val found = placesFor(query)
            assertEquals(found.sortedBy { it.inSettings }, found, query)
        }
        assertTrue(placesFor("cards").let { it.indexOf(SearchPlace.MyCards) < it.indexOf(SearchPlace.ContentSettings) })
        // A look at a word or a page shouldn't bring settings along.
        for (query in listOf("lesson", "français", "word", "topic", "reading")) {
            assertTrue(placesFor(query).none { it.name.endsWith("Settings") && it != SearchPlace.Settings }, "$query: ${placesFor(query)}")
        }
    }

    @Test
    fun accentsAndCapitalsDoNotMatter() {
        assertEquals(placesFor("Réglages"), placesFor("reglages"))
        assertEquals(search.search("Passé composé"), search.search("passe compose"))
    }

    @Test
    fun everyLessonTextAndSituationIsFoundByItsName() {
        for (l in lessons) for (name in listOfNotNull(l.title, l.titleFr)) assertContains(lessonsFor(name), l.id, name)
        for (t in texts) {
            assertContains(search.search(t.title).texts, t)
            assertContains(search.search(t.titleEn).texts, t)
        }
        for (s in situations) for (name in listOfNotNull(s.title, s.titleFr)) assertContains(search.search(name).situations, s, name)
    }

    @Test
    fun aSituationIsFoundByWhatItsLineSays() {
        fun situationsFor(query: String) = search.search(query).situations.map { it.id }
        for ((query, id) in listOf(
            "walk into a shop" to "greet", "walking into a sh" to "greet", "entrer dans une boutique" to "greet", "répondre au téléphone" to "greet",
            "at the restaurant" to "order", "Au restaurant" to "order", "I'm lost" to "help", "je suis perdu" to "help", "say sorry" to "apologise",
            "how to apologize" to "apologise", "im lost" to "help", "j’ai mal" to "unwell", "I don’t feel well" to "unwell", "having guests" to "welcome", "telling stories" to "sequence", "raconter une histoire" to "sequence",
        )) assertEquals(id, situationsFor(query).firstOrNull(), query)
        // Its name counts for more than another's line.
        assertEquals(listOf("greet", "order"), situationsFor("shop"))
        assertEquals("good-news", situationsFor("good news").first())
        assertEquals("phone", situationsFor("phone").first())
        // What was found stays on the page while the next word is typed.
        for (line in listOf("walk into the shop", "entrer dans une boutique")) for (typed in line.indexOf(' ') + 1..line.length)
            assertContains(situationsFor(line.take(typed)), "greet", line.take(typed))
        for (s in situations) assertContains(situationsFor(s.promptFr!!), s.id, s.promptFr)
        // "Someone asks what you would do" and the like have no word that tells them from the others.
        assertEquals(listOf("advise", "condition", "contrast", "purpose", "reproach", "surprise"), situations.filter { it.id !in situationsFor(it.prompt) }.map { it.id }.sorted())
    }

    /** Someone who types these looks for the word, and most lines have one of them. */
    @Test
    fun wordsThatSayNothingAloneBringNoSituation() {
        for (query in listOf("want", "to want", "something", "again", "vouloir", "quelque chose", "what time is it", "how are you", "I want to go", "car", "bien", "friend", "ami", "souvent", "besoin", "a thing", "j’ai", "bee"))
            assertEquals(emptyList(), search.search(query).situations, query)
    }

    @Test
    fun aTextIsFoundByItsAuthor() {
        val found = search.search("Maupassant").texts
        assertTrue(found.isNotEmpty())
        assertEquals(texts.filter { "Maupassant" in it.author }.toSet(), found.toSet())
    }

    @Test
    fun aLetterOrTwoFindOnlyGrammar() {
        assertTrue(search.search("").isEmpty)
        assertTrue(search.search("  ").isEmpty)
        val short = search.search("y")
        assertTrue(short.points.isNotEmpty(), "« y » is a grammar point")
        assertTrue(short.lessons.isEmpty() && short.practice.isEmpty() && short.situations.isEmpty() && short.texts.isEmpty() && short.places.isEmpty())
    }
}
