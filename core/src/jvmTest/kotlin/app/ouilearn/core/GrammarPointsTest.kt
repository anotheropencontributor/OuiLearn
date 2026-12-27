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

import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.GrammarQuote
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.text.VerbTense
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GrammarPointsTest {
    private val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }
    private val points = GrammarPoints.parse(File(deckDir, "points.json").readText())
    private val lessons = Lessons.parse(File(deckDir, "lessons.json").readText()).lessons

    private fun found(query: String) = points.search(query).map { it.id }

    @Test
    fun everyLinkOpensSomething() {
        val lessonIds = lessons.map { it.id }.toSet()
        val mistakes = Mistakes.parse(File(deckDir, "mistakes.json").readText()).mistakes.map { it.id }.toSet()
        val texts = Reading.parse(File(deckDir, "reading.json").readText()).texts.associateBy { it.id }
        points.points.forEach { p ->
            assertTrue(p.lessons.isNotEmpty(), "${p.id}: no lesson")
            assertEquals(emptyList(), (p.lessons + p.also).filter { it !in lessonIds }, "${p.id}: unknown lessons")
            assertEquals(emptyList(), p.mistakes.filter { it !in mistakes }, "${p.id}: unknown mistakes")
            assertEquals(p.tenses.size, p.verbTenses.size, "${p.id}: unknown tense in ${p.tenses}")
            p.texts.forEach { q ->
                val paragraph = texts[q.id]?.paragraphs?.getOrNull(q.paragraph)
                assertTrue(paragraph != null && q.quote in paragraph.fr, "${p.id}: « ${q.quote} » isn't in paragraph ${q.paragraph} of ${q.id}")
            }
        }
    }

    @Test
    fun everyPointIsListedOnceInItsGroup() {
        val listed = points.byGroup()
        assertEquals(points.points.map { it.id }.sorted(), listed.flatMap { (_, all) -> all.map { it.id } }.sorted())
        assertTrue(listed.all { (_, all) -> all.isNotEmpty() }, "a group has no point")
        assertEquals(points.points.size, points.points.map { it.name }.toSet().size, "two points have the same name")
    }

    @Test
    fun aLessonHasOnePointOrNone() {
        assertEquals("cod", points.of("a2-object-pronouns")?.id)
        assertNull(points.of("a1-cafe"))
        val taught = points.points.flatMap { it.lessons }
        assertEquals(taught.size, taught.toSet().size, "a lesson has two points")
        lessons.forEach { lesson -> points.of(lesson.id)?.let { assertTrue(it.level <= lesson.level, "${it.id} is harder than ${lesson.id}") } }
    }

    @Test
    fun aLessonNamesItsPointOnlyWhereThatSaysMore() {
        assertEquals("présent de narration", points.beside("b2-anecdote", french = false))
        assertEquals("conditionnel", points.beside("b1-advice", french = false))
        assertNull(points.beside("c1-emphasis", french = false), "« Add emphasis » says it")
        assertEquals("stressed pronouns", points.beside("a1-moi-toi", french = false))
        assertNull(points.beside("a1-moi-toi", french = true), "the French title has « pronoms toniques »")
        assertNull(points.beside("a1-cafe", french = false))
        for (french in listOf(false, true)) lessons.forEach { lesson ->
            val name = points.beside(lesson.id, french) ?: return@forEach
            val text = "${lesson.title(french)} ${lesson.goal(french)}"
            assertTrue(!text.contains(name, ignoreCase = true), "${lesson.id} says « $name » twice")
        }
    }

    @Test
    fun theFirstLessonIsTheOneToOpenFirst() {
        val library = lessons.map { it.id }
        points.points.forEach { p ->
            for (ids in listOf(p.lessons, p.also)) assertEquals(ids.sortedBy(library::indexOf), ids, "${p.id}: not in the order of the library")
        }
    }

    @Test
    fun aMistakeAndATenseLeadToTheirPoints() {
        assertEquals(listOf("comparatif", "quantite"), points.forMistake("plus-de").map { it.id }.sorted())
        assertEquals(emptyList(), points.forMistake("no-such-mistake"))
        assertEquals(listOf("plus-que-parfait", "accord-participe", "discours-indirect"), points.forTense(VerbTense.PlusQueParfait).map { it.id })
        val without = VerbTense.entries.filter { points.forTense(it).isEmpty() }
        assertEquals(emptyList(), without, "tenses with no grammar point")
    }

    @Test
    fun aNameInEitherLanguageFindsThePoint() {
        val first = mapOf(
            "COD" to "cod",
            "direct object pronouns" to "cod",
            "complément direct" to "cod",
            "complement d'objet indirect" to "coi",
            "imparfait" to "imparfait",
            "imperfect" to "imparfait",
            "past tense" to "passe-compose",
            "subjunctive" to "subjonctif-present",
            "Subjonctif présent" to "subjonctif-present",
            "déterminants" to "articles",
            "passive" to "passif",
            "gérondif" to "gerondif",
            "-ing" to "gerondif",
            "reported speech" to "discours-indirect",
            "colors" to "adjectifs",
            "colour" to "adjectifs",
            "l’heure" to "heure",
            "il y a" to "il-y-a",
            "there is" to "il-y-a",
            "pronom COD" to "cod",
            "article contracté" to "articles-contractes",
            "PASSÉ COMPOSÉ VS IMPARFAIT" to "imparfait-passe-compose",
            "passé antérieur" to "passe-simple",
            "subjonctive" to "subjonctif-present",
            "si" to "hypothese-si",
            "some" to "articles",
            "il est" to "cest-il-est",
            "pourquoi" to "interrogation",
            "celui-ci" to "pronoms-demonstratifs",
        )
        first.forEach { (query, id) -> assertEquals(id, found(query).firstOrNull(), "for $query: ${found(query)}") }
        assertEquals(listOf("cod", "coi", "ordre-pronoms"), found("object pronouns"))
    }

    @Test
    fun wordsInAnotherOrderFindThePoint() {
        assertEquals("plus-que-parfait", found("plus que parfait").firstOrNull())
        assertEquals(listOf("ordre-pronoms"), found("pronoms ordre"))
        assertEquals(listOf("tu-vous"), found("tu vous"))
        assertEquals(listOf("possessifs"), found("his her"))
    }

    @Test
    fun aSearchThatNamesNothingFindsNothing() {
        for (query in listOf("", "  ", "?", "xyz", "ubjonct", "chat noir", "le chat")) assertEquals(emptyList(), found(query), "for « $query »")
    }

    @Test
    fun aTenseKeepsItsFrenchName() {
        val imparfait = points.point("imparfait")!!
        assertEquals("imparfait", imparfait.name(french = false))
        assertNull(imparfait.otherName(french = false))
        val cod = points.point("cod")!!
        assertEquals("direct object pronouns", cod.name(french = false))
        assertEquals("pronoms COD", cod.otherName(french = false))
        assertEquals("pronoms COD", cod.name(french = true))
        assertEquals("direct object pronouns", cod.otherName(french = true))
    }

    @Test
    fun aQuoteCutShortSaysSo() {
        val text = "L'hiver, les toits étaient encapuchonnés de neige. Un jour, Christine lisait : « Tu viens ? » Elle a ouvert un vieux livre, puis un autre."
        fun shown(quote: String) = GrammarQuote("t", quote, 0).shown(text)
        assertEquals("… les toits étaient encapuchonnés de neige.", shown("les toits étaient encapuchonnés de neige"))
        assertEquals("… les toits étaient encapuchonnés de neige.", shown("les toits étaient encapuchonnés de neige."))
        assertEquals("Un jour, Christine lisait…", shown("Un jour, Christine lisait"))
        assertEquals("Tu viens ?", shown("Tu viens ?"))
        assertEquals("Elle a ouvert un vieux livre…", shown("Elle a ouvert un vieux livre"))
        assertEquals("… Christine lisait…", shown("Christine lisait"))
        assertEquals("Si vous aviez un ami…", GrammarQuote("t", "Si vous aviez un ami", 0).shown("[…] Si vous aviez un ami et un seul"))
    }
}
