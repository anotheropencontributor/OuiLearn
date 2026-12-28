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

import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.AlternativeCards
import app.ouilearn.core.deck.AlternativeTarget
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlternativeCardsTest {
    private fun word(id: String, term: String, en: String, pos: String? = null, region: Region = Region.All, unlisted: Boolean = false, rare: Boolean = false) =
        Entry(id = id, type = EntryType.Word, level = Level.B1, term = term, en = en.split("; "), pos = pos, region = region, unlisted = unlisted, rare = rare)

    private fun open(term: String, on: Entry, vararg cards: Entry, region: Region = Region.All): String? {
        val alt = Alternative(term, region = region)
        val found = cards.filter { card -> AlternativeCards.keys(card.term).any { it in AlternativeCards.lookups(alt) } }
        return AlternativeCards.cardFor(alt, on, found)
    }

    private val big = word("grand", "grand", "big; tall", "adjectif")

    @Test
    fun aWordSpelledLikeAnotherOpensTheOneOfItsKind() {
        val fat = word("gros-adj", "gros", "fat; big", "adjectif")
        val bulk = word("gros-noun", "gros", "the bulk of", "nom")
        assertEquals("gros-adj", open("gros", big, bulk, fat))
        assertEquals("gros-noun", open("gros", word("masse", "masse", "mass", "nom"), bulk, fat))
    }

    @Test
    fun aWordOfAnotherKindOpensOnlyWhenTheEnglishAgrees() {
        val coward = word("couard", "couard", "coward", "nom")
        assertEquals("couard", open("couard", word("lache", "lâche", "slack; coward", "adjectif"), coward))
        assertNull(open("rasoir", word("barbant", "barbant", "boring", "adjectif"), word("rasoir", "rasoir", "razor", "nom")))
        val mad = word("cingle", "cinglé", "(informal) madman", "nom")
        assertNull(open("cinglé", word("gonfle", "gonflé", "swollen; (informal) cheeky", "adjectif"), mad), "a label isn't a meaning")
    }

    @Test
    fun whatIsNotCertainOpensNothing() {
        val hall = word("tour-1", "tour", "turn", "nom")
        val tower = word("tour-2", "tour", "tower", "nom")
        assertNull(open("tour", word("balade", "balade", "walk", "nom"), hall, tower))
        assertEquals("tour-2", open("tour", word("donjon", "donjon", "keep, tower", "nom"), hall, tower))
        assertNull(open("immense", big))
        assertNull(open("grand", big, big), "a word doesn't open its own page")
    }

    @Test
    fun anUnlistedCardOpensNothingAndNeitherDoesItsNamesake() {
        val kiss = word("baiser-noun", "baiser", "kiss", "nom")
        val crude = word("baiser-verb", "baiser", "crude", "verbe", unlisted = true)
        assertNull(open("baiser", word("coucher", "coucher", "to put to bed", "verbe"), kiss, crude))
    }

    @Test
    fun aRareWordOpensThoughItIsUnlisted() {
        val gaiter = word("houseau", "houseau", "gaiter", "nom", unlisted = true, rare = true)
        assertEquals("houseau", open("houseau", word("guetre", "guêtre", "gaiter", "nom"), gaiter))
    }

    @Test
    fun aWordMarkedForOneRegionNeverOpensTheOthers() {
        val car = word("char", "char", "car", "nom", region = Region.Quebec)
        val auto = word("auto", "auto", "car", "nom")
        assertEquals("char", open("char", auto, car))
        assertEquals("char", open("char", auto, car, region = Region.Quebec))
        assertNull(open("char", auto, car, region = Region.France))
    }

    @Test
    fun aVerbWithItsPronounOpensTheCardThatTeachesIt() {
        val err = word("gourer", "gourer", "to get it wrong", "verbe")
        assertEquals("tromper", open("se tromper", err, word("tromper", "tromper", "to deceive; (se tromper) to be mistaken", "verbe")))
        assertNull(open("se trouver", word("etre", "être", "to be located", "verbe"), word("trouver", "trouver", "to find", "verbe")))
        assertNull(open("se lever", err, word("lever", "lever", "sunrise", "nom")))
    }

    @Test
    fun aPhraseIsFoundHoweverItsCardWritesIt() {
        val realise = word("realiser", "réaliser", "to realise", "verbe")
        val card = word("compte", "se rendre compte de / que", "to realise", "verbe pronominal")
        assertEquals("compte", open("se rendre compte", realise, card))
        assertNull(open("se rendre compte", word("calculer", "calculer", "to count", "verbe"), card), "the English says something else")
        assertEquals("devoir", open("devoir + infinitif", word("falloir", "il faut que", "must"), word("devoir", "devoir", "must", "verbe")))
        assertTrue("moi non plus" in AlternativeCards.keys("moi aussi / moi non plus"))
    }

    @Test
    fun aSentenceOfALessonNeverHidesTheCardWithItsWords() {
        val birthday = word("joyeux-anniversaire", "joyeux anniversaire !", "happy birthday!")
        val sentence = word("ls-joyeux-anniversaire", "Joyeux anniversaire !", "Happy birthday!", unlisted = true).copy(type = EntryType.Sentence)
        assertEquals("joyeux-anniversaire", open("joyeux anniversaire !", word("bon-anniversaire", "bon anniversaire !", "happy birthday!"), birthday, sentence))
    }

    @Test
    fun aVerbIsFoundWithoutWhoItIsDoneTo() {
        val bother = word("embeter", "embêter", "to annoy", "verbe")
        assertEquals("embeter", open("embêter qqn", word("agacer", "agacer", "to annoy", "verbe"), bother))
        assertTrue("casser les pieds" in AlternativeCards.keys("casser les pieds à qqn"))
    }

    @Test
    fun whatHasNoCardOpensAGrammarWordOrItsWords() {
        val grammar = mapOf("donc" to "donc", "même si" to "même si")
        fun opens(term: String, on: Entry = big, vararg cards: Entry) = AlternativeCards.opens(Alternative(term), on, cards.toList(), grammar)
        assertEquals(AlternativeTarget.Grammar("même si"), opens("même si + indicatif"))
        assertEquals(AlternativeTarget.Words, opens("je suis ravi pour toi"))
        assertEquals(AlternativeTarget.Card("gros"), opens("gros", big, word("gros", "gros", "big", "adjectif")))
        // Its card is a razor, so its sheet would say the wrong thing.
        assertNull(opens("rasoir", word("barbant", "barbant", "boring", "adjectif"), word("rasoir", "rasoir", "razor", "nom")))
        // A variant without a card is the word itself, written another way.
        val card = big.copy(variants = listOf(Alternative("grand + nom")))
        assertEquals(AlternativeTarget.Words, opens("grand + nom", card, word("grand-2", "grand + nom", "great", "nom")))
    }

    @Test
    fun theNotationOfATermIsNoFrenchToLookUp() {
        fun left(term: String) = AlternativeCards.notation(term).fold(term) { text, range -> text.replaceRange(range, "~".repeat(range.count())) }.replace(Regex("~+"), "")
        assertEquals("devoir ", left("devoir + infinitif"))
        assertEquals("craindre (de )", left("craindre (de + infinitif)"))
        assertEquals("faire faux bond à ", left("faire faux bond à qqn"))
        assertEquals("pas question de / que ", left("pas question de + infinitif/ que + subjonctif"))
    }

    @Test
    fun aCardTheDeckNamesWins() {
        assertEquals("other", AlternativeCards.cardFor(Alternative("gros", card = "other"), big, listOf(word("gros", "gros", "big", "adjectif"))))
    }
}
