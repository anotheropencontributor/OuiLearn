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

import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.TypedNoun
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a card's form makes of the French the learner types: the article, the gender, and whether to ask for it. */
class TypedNounTest {
    @Test
    fun theArticleShowsTheGenderAndGoes() {
        for ((typed, word, gender) in listOf(
            Triple("une maison", "maison", Gender.Feminine),
            Triple("Un arbre", "arbre", Gender.Masculine),
            Triple(" la  maison ", "maison", Gender.Feminine),
            Triple("le bac", "bac", Gender.Masculine),
            Triple("une pomme de terre", "pomme de terre", Gender.Feminine),
        )) {
            val noun = TypedNoun.read(typed)
            assertEquals(word, noun.word, typed)
            assertEquals(gender, noun.gender, typed)
            assertTrue(noun.article, typed)
        }
    }

    /** With either apostrophe, l' hides the gender, and so does a plural. */
    @Test
    fun someArticlesHideTheGender() {
        for (typed in listOf("l'arbre", "l’arbre", "les lunettes", "des lunettes")) {
            assertNull(TypedNoun.read(typed).gender, typed)
            assertTrue(TypedNoun.read(typed).article, typed)
        }
        assertEquals("arbre", TypedNoun.read("l’arbre").word)
        assertEquals(listOf("pain", "farine", "eau"), listOf("du pain", "de la farine", "de l'eau").map { TypedNoun.read(it).word })
        assertEquals(Gender.FemininePlural, TypedNoun.read("des lunettes").keeps(Gender.Feminine))
        assertEquals(Gender.Feminine, TypedNoun.read("une maison").keeps(Gender.Feminine))
    }

    /** « Le long de » and « la plupart » start with an article and are never said with un or une. */
    @Test
    fun aPhraseWithLeIsNotTakenForANoun() {
        for (typed in listOf("le long de", "la plupart", "le mien", "la goutte d'eau qui fait déborder le vase", "le plus", "un peu", "un par un", "une fois que", "du coup", "le", "un", "maison", "lent", "unique")) {
            assertNull(TypedNoun.read(typed).gender, typed)
        }
    }

    /** Whatever is typed, the card then shows the article once. */
    @Test
    fun theCardShowsOneArticle() {
        for ((typed, shown) in listOf("une maison" to "une maison", "la maison" to "une maison", "un jardin" to "un jardin", "la Loire" to "la Loire")) {
            val noun = TypedNoun.read(typed)
            val card = Entry(id = "", type = EntryType.Word, level = Level.A1, term = noun.word, en = emptyList(), gender = noun.keeps(noun.gender))
            assertEquals(shown, Articles.withArticle(card), typed)
        }
    }

    @Test
    fun aGenderIsAskedOnlyOfWhatMayBeANoun() {
        assertTrue(TypedNoun.mayBe("maison", ""))
        assertTrue(TypedNoun.mayBe("chemin de fer", "railway"))
        assertTrue(TypedNoun.mayBe("le dîner", "to dine"))
        assertFalse(TypedNoun.mayBe("manger", "to eat"))
        for (typed in listOf("la plupart", "les miens", "Le mieux")) assertFalse(TypedNoun.mayBe(typed, ""), typed)
        assertFalse(TypedNoun.mayBe(" ", "house"))
        assertFalse(TypedNoun.mayBe("il ne faut pas vendre la peau de l'ours", "don't count your chickens"))
    }
}
