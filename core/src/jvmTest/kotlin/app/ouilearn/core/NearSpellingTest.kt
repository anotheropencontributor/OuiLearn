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

import app.ouilearn.core.text.NearSpelling
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NearSpellingTest {
    private fun slips(typed: String, word: String) = NearSpelling(typed).slips(word)

    @Test
    fun aLetterAddedLeftOutChangedOrMovedIsOneSlip() {
        assertEquals(1, slips("bonjur", "bonjour"))
        assertEquals(1, slips("bonjoure", "bonjour"))
        assertEquals(1, slips("bonjoir", "bonjour"))
        assertEquals(1, slips("oridnateur", "ordinateur"))
        assertEquals(0, slips("aujourdhui", "aujourd’hui"))
        assertEquals(0, slips("fenetre", "fenêtre"))
    }

    @Test
    fun aLongWordCanHaveTwoSlips() {
        assertEquals(2, slips("apartements", "appartement"))
        assertNull(slips("maisan", "raison"))
    }

    @Test
    fun oneSearchGoesThroughManyWords() {
        val spelling = NearSpelling("ecolle")
        for (word in listOf("école", "ÉCOLE", "École !")) assertEquals(1, spelling.slips(word), word)
        for (word in listOf("colline", "zzzzzz", "e.-c.-o.-l.-e.-s.-t.")) assertNull(spelling.slips(word), word)
        assertEquals(1, spelling.slips("école"))
        assertEquals(1, NearSpelling("oeuvr").slips("œuvre"))
    }

    @Test
    fun aFewLettersOrAWholeTextAreNotGuessedFrom() {
        assertFalse(NearSpelling("chie").isLongEnough)
        assertNull(slips("chie", "chien"))
        assertFalse(NearSpelling("a".repeat(5_000)).isLongEnough)
        assertTrue(NearSpelling("chein").isLongEnough)
    }

    @Test
    fun theFirstLetterTellsTheNearerOfTwo() {
        assertTrue(NearSpelling("écolle").startsAlike("école"))
        assertFalse(NearSpelling("hécole").startsAlike("école"))
    }
}
