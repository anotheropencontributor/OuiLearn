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

import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.otherSpelling
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReformSpellingTest {
    @Test
    fun aRespelledWordIsTheSameWordEitherWay() {
        for ((older, reformed) in listOf(
            "oignon" to "ognon", "des oignons" to "des ognons", "nénuphar" to "nénufar", "s'asseoir" to "s'assoir",
            "eczéma" to "exéma", "combative" to "combattive", "relais" to "relai", "interpeller" to "interpeler",
            "nous interpellons" to "nous interpelons", "ballotter" to "balloter", "je ballotte" to "je ballote",
            "revolver" to "révolver", "veto" to "véto", "ambiguïté" to "ambigüité", "contre-attaque" to "contrattaque",
            "mille-pattes" to "millepatte", "renouvellement" to "renouvèlement",
        )) {
            assertTrue(ReformSpelling.same(reformed, older), "$reformed for $older")
            assertTrue(ReformSpelling.same(older, reformed), "$older for $reformed")
        }
    }

    @Test
    fun onlyTheListedWordsAreRespelled() {
        // « soignons » holds « oignon », « un ballot » starts like « balloter ».
        assertFalse(ReformSpelling.same("sognons", "soignons"))
        assertFalse(ReformSpelling.same("ballott", "ballot"))
        assertFalse(ReformSpelling.same("interpelation", "interpellation"))
        // « j'interpelle » keeps both l, like « j'appelle ».
        assertFalse(ReformSpelling.same("j'interpele", "j'interpelle"))
        assertFalse(ReformSpelling.same("combatit", "combattit"))
        assertFalse(ReformSpelling.same("grandmère", "grand-mère"))
        // The reform's participle « dissout » is not taken, since « je dissous » and « il dissout » are two persons.
        assertFalse(ReformSpelling.same("je dissout", "je dissous"))
    }

    @Test
    fun aVerbThatDoubledItsConsonantTakesAGraveAccentOnlyAsAVerb() {
        assertTrue(ReformSpelling.same("il étiquète", "il étiquette", "étiqueter"))
        assertTrue(ReformSpelling.same("elle ruissèlera", "elle ruissellera", "ruisseler"))
        assertTrue(ReformSpelling.same("j'épèle", "j'épelle", "épeler"))
        // « appeler », « jeter » and their families keep the double consonant.
        assertFalse(ReformSpelling.same("j'appèle", "j'appelle", "appeler"))
        assertFalse(ReformSpelling.same("il rejète", "il rejette", "rejeter"))
        assertFalse(ReformSpelling.same("je regrète", "je regrette", "regretter"))
        // With no verb named, « étiquette » may be the noun.
        assertFalse(ReformSpelling.same("étiquète", "étiquette"))
        // The other way round was never a spelling.
        assertFalse(ReformSpelling.same("il achette", "il achète", "acheter"))
    }

    @Test
    fun theCircumflexOfCroitreStaysWhereItTellsItFromCroire() {
        assertFalse(ReformSpelling.same("ils crurent", "ils crûrent"))
        assertFalse(ReformSpelling.same("il croit", "il croît"))
        assertTrue(ReformSpelling.same("croitre", "croître"))
        assertTrue(ReformSpelling.same("il accroit", "il accroît"))
    }

    @Test
    fun aTermShowsItsOtherSpelling() {
        assertEquals("boite", ReformSpelling.other("boîte"))
        assertEquals("weekend", ReformSpelling.other("week-end"))
        assertEquals("base-ball", ReformSpelling.other("baseball"))
        assertEquals("ognon", ReformSpelling.other("oignon"))
        assertEquals("veto", ReformSpelling.other("véto"))
        assertEquals("s'il vous plait", ReformSpelling.other("s'il vous plaît"))
        assertEquals("évènement", ReformSpelling.other("événement"))
        assertEquals("règlementaire", ReformSpelling.other("réglementaire"))
        // The reform leaves these alone, and « règlement » was never « réglement ».
        for (term in listOf("sûr", "dû", "mûr", "jeûne", "règlement", "dérèglement", "ballot", "grand-mère", "tâche", "être", "soigner")) {
            assertNull(ReformSpelling.other(term), term)
        }
    }

    @Test
    fun aCardShowsItsOtherSpellingForTheLearnersRegion() {
        fun word(term: String, type: EntryType = EntryType.Word) = Entry(id = term, type = type, level = Level.A1, term = term, en = listOf("x"))
        assertEquals("boite", word("boîte").otherSpelling(Region.France))
        assertEquals("s'il vous plait", word("s'il vous plaît", EntryType.Expression).otherSpelling(Region.France))
        assertNull(word("maison").otherSpelling(Region.France))
        assertNull(word("Je connais cette île.", EntryType.Sentence).otherSpelling(Region.France))
        // « fin de semaine » is « week-end » to a learner of France's French.
        val weekend = word("fin de semaine").copy(
            region = Region.Quebec, variants = listOf(Alternative("week-end", region = Region.France)),
        )
        assertEquals("weekend", weekend.otherSpelling(Region.France))
        assertNull(weekend.otherSpelling(Region.Quebec))
    }

    @Test
    fun aReformedWordIsLookedUpAsItWasWritten() {
        assertTrue("connaître" in ReformSpelling.spellings("connaitre"))
        assertTrue("île" in ReformSpelling.spellings("ile"))
        assertTrue("oignons" in ReformSpelling.spellings("ognons"))
        assertTrue("événement" in ReformSpelling.spellings("évènement"))
        assertTrue("week-end" in ReformSpelling.spellings("weekend"))
        assertTrue("baseball" in ReformSpelling.spellings("base-ball"))
        assertTrue("étiquette" in ReformSpelling.spellings("étiquète"))
        assertTrue("cédera" in ReformSpelling.spellings("cèdera"))
        // « sûr » is not what the reform writes « sur ».
        assertFalse("sûr" in ReformSpelling.spellings("sur"))
        assertFalse("dû" in ReformSpelling.spellings("du"))
    }

    @Test
    fun aSearchWithoutAccentsTriesTheOtherLetters() {
        assertEquals(listOf("oignon"), ReformSpelling.searchSpellings("ognon"))
        assertEquals(listOf("soupe a l'ognon"), ReformSpelling.searchSpellings("soupe a l'oignon"))
        assertTrue("nenuphar" in ReformSpelling.searchSpellings("nenufar"))
        assertTrue("week-end" in ReformSpelling.searchSpellings("weekend"))
        assertTrue("baseball" in ReformSpelling.searchSpellings("base-ball"))
        // An accent alone changes nothing once accents are dropped.
        assertEquals(emptyList(), ReformSpelling.searchSpellings("boite"))
        assertEquals(emptyList(), ReformSpelling.searchSpellings("revolver"))
        assertEquals(emptyList(), ReformSpelling.searchSpellings("maison"))
    }
}
