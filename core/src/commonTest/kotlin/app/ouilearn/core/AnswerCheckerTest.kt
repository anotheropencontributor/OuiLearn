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

package app.ouilearn.core

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerCheckerTest {
    private val checker = AnswerChecker()

    private val oasis = Entry(
        id = "oasis", type = EntryType.Word, level = Level.B2, term = "oasis",
        en = listOf("oasis"), gender = Gender.Feminine,
    )
    private val inLove = Entry(
        id = "tomber-amoureux", type = EntryType.Expression, level = Level.B1, term = "tomber amoureux",
        en = listOf("to fall in love"),
        variants = listOf(Alternative("tomber en amour", Register.Neutral, Region.Quebec)),
        synonyms = listOf(Alternative("s'éprendre", Register.Formal)),
    )

    @Test
    fun articleWithWrongGenderIsFlagged() {
        assertEquals(Verdict.WrongGender, checker.checkFrench("un oasis", oasis, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("une oasis", oasis, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("oasis", oasis, Region.France).verdict)
    }

    @Test
    fun regionalVariantCounts() {
        assertEquals(Verdict.Correct, checker.checkFrench("tomber en amour", inLove, Region.Quebec).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("tomber amoureux", inLove, Region.Quebec).verdict)
        assertEquals(Verdict.Alternative, checker.checkFrench("tomber en amour", inLove, Region.France).verdict)
        assertEquals(Verdict.Alternative, checker.checkFrench("s’éprendre", inLove, Region.France).verdict)
    }

    @Test
    fun regionalFormUsesItsOwnGender() {
        val essence = Entry(
            id = "essence", type = EntryType.Word, level = Level.B1, term = "essence", en = listOf("petrol"),
            gender = Gender.Feminine, variants = listOf(Alternative("gaz", Register.Neutral, Region.Quebec, gender = Gender.Masculine)),
        )
        assertEquals("gaz", essence.termFor(Region.Quebec))
        assertEquals(Gender.Masculine, essence.genderFor(Region.Quebec))
        assertEquals(Gender.Feminine, essence.genderFor(Region.France))
        assertEquals(Verdict.Correct, checker.checkFrench("le gaz", essence, Region.Quebec).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("la gaz", essence, Region.Quebec).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("l'essence", essence, Region.Quebec).verdict)
    }

    @Test
    fun otherRegionWordFallsBackToTheCommonOne() {
        val char = Entry(
            id = "char", type = EntryType.Word, level = Level.B1, term = "char", en = listOf("car"),
            gender = Gender.Masculine, region = Region.Quebec, register = Register.Informal,
            variants = listOf(
                Alternative("voiture", Register.Neutral, gender = Gender.Feminine),
                Alternative("bagnole", Register.Informal, Region.France, gender = Gender.Feminine),
            ),
        )
        assertEquals("voiture", char.termFor(Region.France))
        assertEquals("char", char.termFor(Region.Quebec))
    }

    @Test
    fun everydayWordIsNotSwappedForAFamiliarRegionalOne() {
        val struggle = Entry(
            id = "avoir-du-mal-a", type = EntryType.Construction, level = Level.B1, term = "avoir du mal à",
            en = listOf("to struggle to"),
            variants = listOf(Alternative("avoir de la misère à", Register.Informal, Region.Quebec)),
        )
        assertEquals("avoir du mal à", struggle.termFor(Region.Quebec))
        assertEquals(Verdict.Correct, checker.checkFrench("avoir de la misère à", struggle, Region.Quebec).verdict)

        // A familiar headword still gives way to the familiar word of the learner's region.
        val fedUp = struggle.copy(
            id = "en-avoir-marre", term = "en avoir marre", register = Register.Informal,
            variants = listOf(Alternative("être tanné", Register.Informal, Region.Quebec)),
        )
        assertEquals("être tanné", fedUp.termFor(Region.Quebec))
        // So does a word that belongs to the other region.
        val lazy = fedUp.copy(id = "avoir-la-flemme", term = "avoir la flemme", region = Region.France,
            variants = listOf(Alternative("ne pas avoir le goût", Register.Informal, Region.Quebec)))
        assertEquals("ne pas avoir le goût", lazy.termFor(Region.Quebec))
    }

    @Test
    fun alternativeAnswerPointsAtTheExpectedTerm() {
        val result = checker.checkFrench("s'éprendre", inLove, Region.France)
        assertEquals(Verdict.Alternative, result.verdict)
        assertEquals("tomber amoureux", result.matched)
    }

    @Test
    fun accentsAndTypos() {
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("s'eprendre", inLove.copy(term = "s'éprendre"), Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("tomber amoureu", inLove, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("aimer", inLove, Region.France).verdict)
        val strict = AnswerChecker(strictAccents = true)
        assertEquals(Verdict.Wrong, strict.checkFrench("s'eprendre", inLove.copy(term = "s'éprendre"), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("cafe", inLove.copy(term = "café"), Region.France).verdict)
        assertEquals(Verdict.Close, strict.checkFrench("tomber amoureu", inLove, Region.France).verdict)
    }

    @Test
    fun englishAnswers() {
        assertEquals(Verdict.Correct, checker.checkEnglish("fall in love", inLove).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("To fall in love.", inLove).verdict)
        // Keyboards often add a space after the final stop.
        assertEquals(Verdict.Correct, checker.checkEnglish("To fall in love. ", inLove).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("tomber amoureux ! ", inLove, Region.France).verdict)
        val avoir = inLove.copy(en = listOf("to have; to own, to possess"))
        assertEquals(Verdict.Correct, checker.checkEnglish("own", avoir).verdict)
        val embark = inLove.copy(en = listOf("To embark (upon)"))
        assertEquals(Verdict.Correct, checker.checkEnglish("embark", embark).verdict)
    }

    @Test
    fun bundledCardNotationMatchesTypedAnswers() {
        val flemme = inLove.copy(term = "avoir la flemme (de + infinitif)")
        assertEquals(Verdict.Correct, checker.checkFrench("avoir la flemme", flemme, Region.France).verdict)

        val ellipsis = inLove.copy(term = "je m'appelle…")
        assertEquals(Verdict.Correct, checker.checkFrench("je m'appelle", ellipsis, Region.France).verdict)

        val slash = inLove.copy(term = "s'il vous plaît / s'il te plaît")
        assertEquals(Verdict.Correct, checker.checkFrench("s'il vous plaît", slash, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("s'il te plaît", slash, Region.France).verdict)

        val feminine = inLove.copy(term = "enchanté(e)")
        assertEquals(Verdict.Correct, checker.checkFrench("enchanté", feminine, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("enchantée", feminine, Region.France).verdict)

        val qqn = inLove.copy(term = "qqn / qqch")
        assertEquals(Verdict.Correct, checker.checkFrench("qqn", qqn, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("qqch", qqn, Region.France).verdict)
    }
}
