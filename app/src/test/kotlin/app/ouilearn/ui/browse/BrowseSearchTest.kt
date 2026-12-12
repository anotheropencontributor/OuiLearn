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

package app.ouilearn.ui.browse

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.DeckRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseSearchTest {
    private fun text(term: String, vararg en: String) =
        DeckRepository.searchText(Entry(id = term, type = EntryType.Word, level = Level.A1, term = term, en = en.toList()))

    private val maison = text("maison", "house", "home")
    private val maisonnette = text("maisonnette", "cottage")
    private val ecole = text("école", "school")
    private val car = text("car", "because")
    private val voiture = text("voiture", "car")
    private val carte = text("carte", "card", "map")
    private val placard = text("placard", "cupboard")

    @Test
    fun theWordItselfComesFirst() {
        val search = BrowseSearch("car")
        val ranked = listOf(placard, carte, voiture, car).sortedBy { search.rank(it) }
        assertEquals(listOf(car, voiture, carte, placard), ranked)
    }

    @Test
    fun aLookedUpNounIsFoundWithoutItsArticle() {
        assertTrue(BrowseSearch("la maison").matches(maison))
        assertTrue(BrowseSearch("l’École").matches(ecole))
        val search = BrowseSearch("la maison")
        assertEquals(listOf(maison, maisonnette), listOf(maisonnette, maison).sortedBy { search.rank(it) })
    }

    @Test
    fun anArticleOnItsOwnIsAQuery() {
        assertTrue(BrowseSearch("la").matches(text("la", "the")))
        assertFalse(BrowseSearch("le").isEmpty)
    }

    @Test
    fun writtenTextIsComparedWithoutAccentsOrCapitals() {
        assertTrue(BrowseSearch("été").matchesText("été | être | to be"))
        assertTrue(BrowseSearch("Fûmes").matchesText("fûmes"))
    }

    @Test
    fun aFewLettersAreNotTheWholeWord() {
        assertTrue(BrowseSearch("maison").isWhole(maison))
        assertTrue(BrowseSearch("house").isWhole(maison))
        assertTrue(BrowseSearch("la maison").isWhole(maison))
        assertFalse(BrowseSearch("mai").isWhole(maison))
        assertFalse(BrowseSearch("hou").isWhole(maison))
        assertFalse(BrowseSearch("").isWhole(maison))
    }
}
