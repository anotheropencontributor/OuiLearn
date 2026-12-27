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

package app.ouilearn.ui.search

import app.ouilearn.core.lessons.GrammarPointFile
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.search.ContentHits
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.ui.browse.PartCounts
import app.ouilearn.ui.components.shownAtFirst
import org.junit.Assert.assertEquals
import org.junit.Test

/** How many rows of a group the search shows before its link to the rest. */
class SearchFewTest {
    private val words = List(12) { WordHit("w$it", "mot $it", null, "word") }

    private fun ui(words: List<WordHit>, expressions: List<WordHit> = emptyList(), places: List<SearchPlace> = emptyList(), verb: VerbHit? = null) = SearchUi(
        "mot", words, expressions, PartCounts(words.size, expressions.size), expressionsFirst = false, pointsFirst = false, verb = verb,
        content = ContentHits(places = places), points = GrammarPoints(GrammarPointFile(1, emptyList(), emptyList())),
    )

    @Test
    fun theLinkNeverHidesOnlyOneOrTwo() {
        assertEquals(listOf(0, 1, 5, 6, 7, 5, 5), listOf(0, 1, 5, 6, 7, 8, 40).map { shownAtFirst(it, 5) })
    }

    @Test
    fun aGroupAloneShowsMore() {
        assertEquals(10, ui(words).few)
        assertEquals(5, ui(words, expressions = words.take(1)).few)
        assertEquals(5, ui(words, places = SearchPlace.entries.take(1)).few)
        assertEquals(5, ui(words, verb = VerbHit("aller", "vais")).few)
    }

    @Test
    fun aGroupAloneHasEveryRowItShows() {
        assertEquals(12, shownAtFirst(12, ui(words).few))
        assertEquals(10, shownAtFirst(13, ui(words).few))
    }
}
