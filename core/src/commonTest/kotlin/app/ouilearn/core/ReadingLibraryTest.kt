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
import app.ouilearn.core.reading.CultureGroup
import app.ouilearn.core.reading.KnownWords
import app.ouilearn.core.reading.ReadingFilter
import app.ouilearn.core.reading.ReadingForm
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLength
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingParagraph
import app.ouilearn.core.reading.ReadingSort
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.reading.ReadingTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReadingLibraryTest {
    private fun text(
        id: String,
        level: Level = Level.B2,
        kind: ReadingKind = ReadingKind.Original,
        form: ReadingForm = ReadingForm.Story,
        theme: ReadingTheme = ReadingTheme.Literature,
        region: Region? = null,
        title: String = id,
        author: String = "Victor Hugo",
        year: Int = 1850,
        words: Int = 50,
        pages: Int = 1,
    ) = ReadingText(
        id = id, level = level, kind = kind, title = title, titleEn = "$title in English", author = author, work = "W",
        year = year, form = form, theme = theme, region = region,
        paragraphs = (0 until pages).map { n -> ReadingParagraph(List(words) { "mot" }.joinToString(" "), "en", page = if (pages > 1) "$n" else null) },
    )

    private val texts = listOf(
        text("fable", level = Level.A1, kind = ReadingKind.Retold, form = ReadingForm.Fable, author = "Jean de La Fontaine", year = 1668),
        text("poeme", form = ReadingForm.Poem, title = "L’Étranger", author = "Charles Baudelaire", year = 1869, words = 20),
        text("charte", form = ReadingForm.Law, theme = ReadingTheme.Rights, region = Region.Quebec, author = "Loi constitutionnelle du Canada", year = 1982),
        text("roman", form = ReadingForm.Novel, author = "Émile Zola", year = 1885, words = 400, pages = 3),
        text("essai", form = ReadingForm.Essay, theme = ReadingTheme.Ideas, author = "Blaise Pascal", year = 1670, words = 90),
    )

    private fun ids(filter: ReadingFilter, read: Set<String> = emptySet()) = ReadingLibrary.apply(texts, filter, read).map { it.id }

    @Test
    fun oneLevelAtATimeInTheShippedOrder() {
        assertEquals(listOf("poeme", "charte", "roman", "essai"), ids(ReadingFilter(level = Level.B2)))
        assertEquals(listOf("fable"), ids(ReadingFilter(level = Level.A1)))
        assertEquals(texts.map { it.id }, ids(ReadingFilter()))
    }

    @Test
    fun todaysTextsMoveUpOnceTheLevelIsRead() {
        fun daily(level: Level, vararg read: String) = ReadingLibrary.daily(texts, level, read.toSet()).map { it.id }
        assertEquals(listOf("fable"), daily(Level.A1))
        assertEquals(listOf("poeme", "charte", "essai"), daily(Level.A1, "fable"))
        assertEquals(listOf("charte"), daily(Level.B2, "poeme", "essai"))
        // Nothing higher is left, so the level starts over.
        assertEquals(listOf("poeme", "charte", "essai"), daily(Level.B2, "poeme", "charte", "essai"))
        assertEquals(emptyList(), daily(Level.C2))
    }

    /** A text about culture comes to Today by its tile or its step, never as the text of the day. */
    @Test
    fun todaysTextsAreNeverAboutCulture() {
        val withCulture = texts + texts.first { it.id == "fable" }.copy(id = "apero", culture = CultureGroup.Life)
        assertEquals(listOf("fable"), ReadingLibrary.daily(withCulture, Level.A1, emptySet()).map { it.id })
        assertEquals(ReadingLibrary.daily(texts, Level.A1, setOf("fable")), ReadingLibrary.daily(withCulture, Level.A1, setOf("fable")))
    }

    @Test
    fun choicesInOneGroupWidenAndGroupsNarrow() {
        assertEquals(listOf("poeme", "roman"), ids(ReadingFilter(forms = setOf(ReadingForm.Poem, ReadingForm.Novel))))
        assertEquals(listOf("roman"), ids(ReadingFilter(forms = setOf(ReadingForm.Poem, ReadingForm.Novel), lengths = setOf(ReadingLength.Long))))
        assertEquals(listOf("charte"), ids(ReadingFilter(regions = setOf(Region.Quebec))))
        assertEquals(listOf("fable", "poeme", "roman", "essai"), ids(ReadingFilter(regions = setOf(Region.France))))
        assertEquals(listOf("essai"), ids(ReadingFilter(themes = setOf(ReadingTheme.Ideas))))
        assertEquals(listOf("fable"), ids(ReadingFilter(kinds = setOf(ReadingKind.Retold))))
        assertEquals(listOf("poeme", "essai"), ids(ReadingFilter(level = Level.B2, unreadOnly = true), read = setOf("charte", "roman")))
    }

    @Test
    fun sortsByLengthAuthorAndYear() {
        assertEquals(listOf("poeme", "charte", "essai", "roman"), ids(ReadingFilter(level = Level.B2, sort = ReadingSort.Shortest)))
        assertEquals(listOf("poeme", "charte", "essai", "roman"), ids(ReadingFilter(level = Level.B2, sort = ReadingSort.Author)))
        assertEquals(listOf("essai", "poeme", "roman", "charte"), ids(ReadingFilter(level = Level.B2, sort = ReadingSort.Year)))
    }

    @Test
    fun theWordCountIsOfTheTextsOwnParagraphs() {
        val long = text("long", words = 100)
        assertEquals(100, long.wordCount)
        // The count is kept once made, so a changed copy must count again.
        val short = long.copy(paragraphs = listOf(ReadingParagraph("Un, deux… trois !", "en")))
        assertEquals(3, short.wordCount)
        assertEquals(1, short.minutes)
        assertEquals(100, long.wordCount)
    }

    @Test
    fun aLongReadLeftLongAgoStaysAfterTheNewerOnes() {
        fun unfinished(recent: List<String>, started: Set<String>, read: Set<String> = emptySet()) =
            ReadingLibrary.unfinished(texts, recent, started, read).map { it.id }
        assertEquals(listOf("essai", "poeme", "roman"), unfinished(listOf("essai", "poeme"), setOf("essai", "poeme", "roman", "fable")))
        assertEquals(listOf("roman", "essai"), unfinished(listOf("roman", "essai"), setOf("roman", "essai")))
        assertEquals(emptyList(), unfinished(emptyList(), setOf("roman", "fable"), read = setOf("roman")))
        // A place kept for a text the app no longer has.
        assertEquals(emptyList(), unfinished(listOf("gone"), setOf("gone")))
    }

    @Test
    fun theNextTextIsTheFirstUnread() {
        assertEquals("charte", ReadingLibrary.next(texts, Level.B2, setOf("poeme"), Region.Quebec)?.id)
        assertNull(ReadingLibrary.next(texts, Level.A1, setOf("fable"), Region.France))
    }

    @Test
    fun anEverydayTextFromTheOtherRegionWaits() {
        val a1 = listOf(
            text("texto", Level.A1, ReadingKind.Written, region = Region.Quebec),
            text("frigo", Level.A1, ReadingKind.Written, region = Region.France),
            text("fable", Level.A1, ReadingKind.Retold),
        )
        assertEquals("frigo", ReadingLibrary.next(a1, Level.A1, emptySet(), Region.France)?.id)
        assertEquals("fable", ReadingLibrary.next(a1, Level.A1, setOf("frigo"), Region.France)?.id)
        assertEquals("texto", ReadingLibrary.next(a1, Level.A1, setOf("frigo", "fable"), Region.France)?.id)
        assertEquals("texto", ReadingLibrary.next(a1, Level.A1, emptySet(), Region.Quebec)?.id)
        assertEquals("fable", ReadingLibrary.next(a1, Level.A1, setOf("texto"), Region.Quebec)?.id)
        // An original is no harder for where it comes from.
        assertEquals("charte", ReadingLibrary.next(texts, Level.B2, setOf("poeme"), Region.France)?.id)
    }

    @Test
    fun aBeginnerStartsWithTheTextTheyKnowMostOf() {
        val a1 = listOf(
            text("frigo", Level.A1, ReadingKind.Written, region = Region.France),
            text("texto", Level.A1, ReadingKind.Written, region = Region.Quebec),
            text("fable", Level.A1, ReadingKind.Retold),
            text("long", Level.A1, ReadingKind.Retold, pages = 3),
            text("conte", Level.A2, ReadingKind.Retold),
        )
        val known = mapOf("frigo" to KnownWords(30, 90), "texto" to KnownWords(40, 50), "fable" to KnownWords(25, 50), "long" to KnownWords(50, 50), "conte" to KnownWords(50, 50))
        fun first(level: Level, region: Region, known: Map<String, KnownWords>, vararg read: String) =
            ReadingLibrary.mostKnown(a1 + texts.drop(1), level, read.toSet(), region, known).map { it.id }
        // The share counts, not the number. The other region's text waits, and a long read is for another day.
        assertEquals(listOf("fable", "frigo", "texto"), first(Level.A1, Region.France, known))
        assertEquals("texto", first(Level.A1, Region.Quebec, known).first())
        assertEquals("frigo", first(Level.A1, Region.France, known, "fable").first())
        assertEquals("conte", first(Level.A2, Region.France, known).single())
        // Too little is known to tell the texts apart, or the learner is past the start.
        assertEquals(emptyList(), first(Level.A1, Region.France, known.mapValues { it.value.copy(known = 5) }))
        assertEquals(emptyList(), first(Level.A1, Region.France, emptyMap()))
        // Knowing much of the other region's text is no reason to start with one they hardly know.
        assertEquals(emptyList(), first(Level.A1, Region.France, mapOf("texto" to KnownWords(40, 50), "fable" to KnownWords(3, 50))))
        assertEquals(emptyList(), first(Level.B2, Region.France, texts.associate { it.id to KnownWords(9, 10) }))
    }

    @Test
    fun textsToHearAreShortAndTheUnreadComeFirst() {
        val a1 = listOf(
            text("texto", Level.A1, ReadingKind.Written, region = Region.Quebec),
            text("frigo", Level.A1, ReadingKind.Written, region = Region.France),
            text("fable", Level.A1, ReadingKind.Retold),
            text("long", Level.A1, ReadingKind.Retold, pages = 3),
            text("conte", Level.A2, ReadingKind.Retold),
        )
        fun order(region: Region, vararg read: String) = ReadingLibrary.toHear(a1, Level.A1, read.toSet(), region).map { it.id }
        assertEquals(listOf("frigo", "fable", "texto"), order(Region.France))
        assertEquals(listOf("texto", "fable", "frigo"), order(Region.Quebec))
        assertEquals(listOf("fable", "texto", "frigo"), order(Region.France, "frigo"))
        val withCulture = a1 + a1.first().copy(id = "apero", culture = CultureGroup.Life)
        assertEquals(order(Region.France), ReadingLibrary.toHear(withCulture, Level.A1, emptySet(), Region.France).map { it.id })
    }

    @Test
    fun theFilterCountLeavesOutLevelAndSort() {
        assertEquals(0, ReadingFilter(level = Level.C1, sort = ReadingSort.Year).count)
        val busy = ReadingFilter(level = Level.C1, forms = setOf(ReadingForm.Poem, ReadingForm.Song), unreadOnly = true)
        assertEquals(2, busy.count)
        assertEquals(ReadingFilter(level = Level.C1), busy.cleared())
    }

    @Test
    fun authorsSortByLastName() {
        assertEquals("la fontaine", ReadingLibrary.authorKey("Jean de La Fontaine"))
        assertEquals("hugo", ReadingLibrary.authorKey("Victor Hugo"))
        assertEquals("balzac", ReadingLibrary.authorKey("Honoré de Balzac"))
        assertEquals("rousseau", ReadingLibrary.authorKey("Jean-Jacques Rousseau"))
        assertEquals("gouges", ReadingLibrary.authorKey("Olympe de Gouges"))
        // A hyphenated last name is one name, and some last names take several words.
        assertEquals("desbordes-valmore", ReadingLibrary.authorKey("Marceline Desbordes-Valmore"))
        assertEquals("leprince de beaumont", ReadingLibrary.authorKey("Jeanne-Marie Leprince de Beaumont"))
        assertEquals("aubert de gaspe", ReadingLibrary.authorKey("Philippe Aubert de Gaspé fils"))
        // A title before the name is not a first name, and some writers are known by their whole name.
        assertEquals("aulnoy", ReadingLibrary.authorKey("Madame d'Aulnoy"))
        assertEquals("la fayette", ReadingLibrary.authorKey("Madame de La Fayette"))
        assertEquals("segur", ReadingLibrary.authorKey("Comtesse de Ségur"))
        assertEquals("marie de france", ReadingLibrary.authorKey("Marie de France"))
        assertEquals("christine de pizan", ReadingLibrary.authorKey("Christine de Pizan"))
        // A pen name sorts as it is credited, without the real name in brackets after it.
        assertEquals("fadette", ReadingLibrary.authorKey("Fadette (Henriette Dessaulles)"))
        assertEquals("barry", ReadingLibrary.authorKey("Robertine Barry (Françoise)"))
        // A body is not a first name and a last name.
        assertEquals("republique francaise", ReadingLibrary.authorKey("République française"))
        assertEquals("loi constitutionnelle du canada", ReadingLibrary.authorKey("Loi constitutionnelle du Canada"))
        assertEquals("chanson populaire", ReadingLibrary.authorKey("Chanson populaire"))
    }
}
