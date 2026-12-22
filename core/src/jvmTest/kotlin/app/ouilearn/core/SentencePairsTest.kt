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

import app.ouilearn.core.text.SentencePairs
import org.junit.Assert.assertEquals
import org.junit.Test

class SentencePairsTest {
    private fun french(fr: String, en: String) = SentencePairs.of(fr, en).map { it.fr }

    @Test
    fun sentencesPairWithTheirEnglish() {
        assertEquals(
            listOf("Elle va au marché." to "She is going to the market.", "Où est le lait ?" to "Where is the milk?", "Zut…" to "Darn…", "Tant pis !" to "Too bad!"),
            SentencePairs.of("Elle va au marché. Où est le lait ? Zut… Tant pis !", "She is going to the market. Where is the milk? Darn… Too bad!").map { it.fr to it.en },
        )
    }

    @Test
    fun aShortenedTitleDoesNotEndASentence() {
        assertEquals(listOf("M. Seguin a une chèvre.", "Elle s'appelle Blanquette."), french("M. Seguin a une chèvre. Elle s'appelle Blanquette.", "Mr. Seguin has a goat. Her name is Blanquette."))
    }

    @Test
    fun aParagraphWhoseSentencesDoNotMatchGivesNone() {
        assertEquals(emptyList<String>(), french("Il pleut. Je reste ici.", "It is raining, so I am staying here."))
        assertEquals(emptyList<String>(), french("Tu viens ? Je pars maintenant avec elle.", "I am leaving. Are you coming with her now?"))
    }

    @Test
    fun aSentenceCutOutOfAQuotationIsLeftOut() {
        assertEquals(listOf("Elle sort."), french("Elle dit : « Je pars. Adieu ! » Elle sort.", "She says: \"I am leaving. Farewell!\" She goes out."))
    }

    @Test
    fun aLineOfVerseThatIsNoSentenceIsLeftOut() {
        assertEquals(
            listOf("Il fait froid."),
            french("Maître Corbeau, sur un arbre perché,\nTenait en son bec un fromage.\nIl fait froid.", "Master Crow, perched on a tree,\nWas holding a cheese in his beak.\nIt is cold."),
        )
    }
}
