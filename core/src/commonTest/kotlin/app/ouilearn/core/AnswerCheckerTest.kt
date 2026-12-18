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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Articles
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
    fun anAccentThatMakesAnotherWordIsNotASlip() {
        val where = Entry(id = "ou-est", type = EntryType.Expression, level = Level.A1, term = "où est la gare", en = listOf("where is the station"))
        assertEquals(Verdict.Wrong, checker.checkFrench("ou est la gare", where, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("où est la gare", where, Region.France).verdict)
        val forest = Entry(id = "foret", type = EntryType.Word, level = Level.A2, term = "forêt", en = listOf("forest"), gender = Gender.Feminine)
        assertEquals(Verdict.Wrong, checker.checkFrench("foret", forest, Region.France).verdict)
        val coffee = Entry(id = "cafe", type = EntryType.Word, level = Level.A1, term = "café", en = listOf("coffee"), gender = Gender.Masculine)
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("cafe", coffee, Region.France).verdict)
    }

    @Test
    fun oeForTheLigatureIsNotAnAccentMistake() {
        val heart = oasis.copy(id = "lx-coeur-noun", term = "cœur", gender = Gender.Masculine)
        val strict = AnswerChecker(strictAccents = true)
        assertEquals(Verdict.CorrectWithAccentSlip, strict.checkFrench("coeur", heart, Region.France).verdict)
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("le coeur", heart, Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("coeür", heart, Region.France).verdict)
        val sentence = heart.copy(id = "ls-coeur", type = EntryType.Sentence, term = "J'ai mal au cœur.", gender = null, pos = null)
        assertEquals(Verdict.CorrectWithAccentSlip, strict.checkFrench("J'ai mal au coeur", sentence, Region.France).verdict)
    }

    @Test
    fun wordsTheReformJoinsAreRightWithOrWithoutTheirHyphen() {
        fun word(term: String, gender: Gender? = Gender.Masculine) = oasis.copy(id = term, term = term, gender = gender)
        for (checker in listOf(checker, AnswerChecker(strictAccents = true))) {
            assertEquals(Verdict.Correct, checker.checkFrench("weekend", word("week-end"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("le weekend", word("week-end"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("week-end", word("weekend"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("un piquenique", word("pique-nique"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("l'autostop", word("l'auto-stop", null), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("un ognon", word("oignon"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("un révolver", word("revolver"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("s'assoir", word("s'asseoir", null), Region.France).verdict)
            // A noun the reform leaves alone, though the verb « il étiquette » may be « il étiquète ».
            assertEquals(Verdict.Close, checker.checkFrench("étiquète", word("étiquette", Gender.Feminine), Region.France).verdict)
            // Other hyphens are part of the spelling.
            assertEquals(Verdict.Close, checker.checkFrench("grandmère", word("grand-mère", Gender.Feminine), Region.France).verdict)
        }
        val sentence = oasis.copy(id = "ls-weekend", type = EntryType.Sentence, term = "Tu as passé de bons week-ends ?", gender = null, pos = null)
        assertEquals(Verdict.Correct, checker.checkFrench("Tu as passé de bons weekends ?", sentence, Region.France).verdict)
    }

    @Test
    fun reformSpellingsAreRightEvenWithStrictAccents() {
        val strict = AnswerChecker(strictAccents = true)
        fun word(term: String, gender: Gender? = Gender.Feminine) = oasis.copy(id = term, term = term, gender = gender)
        for (checker in listOf(checker, strict)) {
            assertEquals(Verdict.Correct, checker.checkFrench("boite", word("boîte"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("une boite", word("boîte"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("connaitre", word("connaître", null), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("évènement", word("événement", Gender.Masculine), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("événement", word("évènement", Gender.Masculine), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("réglementation", word("règlementation"), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("aigüe", word("aiguë", null), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("l'ile", word("l'île", null), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("un ouvre-boite", word("ouvre-boîte", Gender.Masculine), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("il connait", word("il connaît", null), Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("surement", word("sûrement", null), Region.France).verdict)
        }
        val sentence = oasis.copy(id = "ls-boite", type = EntryType.Sentence, term = "Ça me plaît, cette boîte.", gender = null, pos = null)
        assertEquals(Verdict.Correct, strict.checkFrench("Ça me plait, cette boite.", sentence, Region.France).verdict)
        // Where the circumflex tells two words apart, the reform keeps it.
        assertEquals(Verdict.Wrong, strict.checkFrench("sur", word("sûr", null), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("du", word("dû", null), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("le jeune", word("jeûne", Gender.Masculine), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("il croit", word("il croît", null), Region.France).verdict)
        // And in the passé simple and the imperfect subjunctive.
        assertEquals(Verdict.Wrong, strict.checkFrench("qu'il fut", word("qu'il fût", null), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("vous vites", word("vous vîtes", null), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("nous dimes", word("nous dîmes", null), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("nous vinmes", word("nous vînmes", null), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("vous tintes", word("vous tîntes", null), Region.France).verdict)
        // Other accents are still checked: the reform changes î, û and a few é, not ê or à.
        assertEquals(Verdict.Wrong, strict.checkFrench("fenetre", word("fenêtre"), Region.France).verdict)
        assertEquals(Verdict.Wrong, strict.checkFrench("evenement", word("événement", Gender.Masculine), Region.France).verdict)
    }

    @Test
    fun theFutureOfCederTakesEitherAccent() {
        val strict = AnswerChecker(strictAccents = true)
        val cede = oasis.copy(id = "je-cederai", type = EntryType.Expression, term = "je céderai", gender = null, pos = null)
        assertEquals(Verdict.Correct, strict.checkFrench("je cèderai", cede, Region.France).verdict)
        assertEquals(Verdict.Correct, strict.checkFrench("nous lèguerions", cede.copy(term = "nous léguerions"), Region.France).verdict)
        // Lever was never written with é, so « léverai » is still a slip.
        val lift = cede.copy(term = "je lèverai")
        assertEquals(Verdict.Wrong, strict.checkFrench("je léverai", lift, Region.France).verdict)
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("je léverai", lift, Region.France).verdict)
    }

    @Test
    fun aSpaceAfterAnApostropheIsIgnored() {
        val ok = oasis.copy(id = "d-accord", type = EntryType.Expression, term = "d'accord", gender = null, pos = null)
        assertEquals(Verdict.Correct, checker.checkFrench("d' accord", ok, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("d’ accord", ok, Region.France).verdict)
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

    @Test
    fun wordsInBracketsCanBeTypedOrLeftOut() {
        fun verdict(typed: String, term: String) = checker.checkFrench(typed, inLove.copy(term = term), Region.France).verdict
        assertEquals(Verdict.Correct, verdict("en avoir marre", "en avoir marre (de)"))
        assertEquals(Verdict.Correct, verdict("en avoir marre de", "en avoir marre (de)"))
        assertEquals(Verdict.Correct, verdict("je suis d'accord avec toi", "je suis d'accord (avec toi)"))
        assertEquals(Verdict.Correct, verdict("Bienvenue chez nous !", "bienvenue (chez nous) !"))
        assertEquals(Verdict.Correct, verdict("avoir la flemme de", "avoir la flemme (de + infinitif)"))
        assertEquals(Verdict.Correct, verdict("il s'en est fallu de peu que", "il s'en est fallu de peu (que + subjonctif)"))
        // Someone and something are never needed, and don't hurt.
        assertEquals(Verdict.Correct, verdict("tomber amoureux de", "tomber amoureux (de qqn)"))
        assertEquals(Verdict.Correct, verdict("tomber amoureux de qqn", "tomber amoureux (de qqn)"))
        assertEquals(Verdict.Correct, verdict("avoir le coup de foudre pour", "avoir le coup de foudre (pour qqn / qqch)"))
        assertEquals(Verdict.Correct, verdict("avoir qqch sur le bout de la langue", "avoir (qqch) sur le bout de la langue"))
        // Either word of a choice, but not both and not the second alone.
        assertEquals(Verdict.Correct, verdict("non seulement… mais encore", "non seulement… mais (aussi / encore)…"))
        assertEquals(Verdict.Correct, verdict("non seulement mais", "non seulement… mais (aussi / encore)…"))
        assertEquals(Verdict.Wrong, verdict("encore", "non seulement… mais (aussi / encore)…"))
        // A bracket that says which sense is meant is not typed.
        assertEquals(Verdict.Correct, verdict("planter", "planter (ordinateur, appli)"))
        assertEquals(Verdict.Wrong, verdict("planter ordinateur, appli", "planter (ordinateur, appli)"))
        assertEquals(Verdict.Correct, verdict("enchantée", "enchanté(e)"))
    }

    @Test
    fun aGapInATermIsTypedAnyWay() {
        fun verdict(typed: String, term: String) = checker.checkFrench(typed, inLove.copy(term = term), Region.France).verdict
        for (typed in listOf("ne… jamais", "ne... jamais", "ne ... jamais", "ne…jamais", "ne jamais")) {
            assertEquals(Verdict.Correct, verdict(typed, "ne… jamais"), typed)
        }
        assertEquals(Verdict.Correct, verdict("soit... soit...", "soit… soit…"))
        assertEquals(Verdict.Correct, verdict("ne pas pour autant", "(ne…) pas pour autant"))
        assertEquals(Verdict.Correct, verdict("pas pour autant", "(ne…) pas pour autant"))
        assertEquals(Verdict.Wrong, verdict("ne plus", "ne… jamais"))
    }

    @Test
    fun whatFollowsAPlusIsGrammarUnlessItIsAnotherPhrase() {
        fun verdict(typed: String, term: String) = checker.checkFrench(typed, inLove.copy(term = term), Region.France).verdict
        assertEquals(Verdict.Correct, verdict("afin de", "afin de + infinitif / afin que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("afin que", "afin de + infinitif / afin que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("il est temps de", "il est temps de + infinitif / que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("il est temps que", "il est temps de + infinitif / que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("il vaut mieux", "il vaut mieux + infinitif / que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("il vaut mieux que", "il vaut mieux + infinitif / que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("avoir l'air de", "avoir l'air + adjectif / de + infinitif"))
        assertEquals(Verdict.Correct, verdict("après être", "après avoir / être + participe passé"))
        assertEquals(Verdict.Correct, verdict("de crainte que", "de peur que / de crainte que + (ne) subjonctif"))
        assertEquals(Verdict.Correct, verdict("le moins", "le plus / le moins + adjectif"))
        // The kind of word that follows is not an answer.
        assertEquals(Verdict.Correct, verdict("faute de", "faute de + nom / infinitif"))
        assertEquals(Verdict.Wrong, verdict("infinitif", "faute de + nom / infinitif"))
        assertEquals(Verdict.Wrong, verdict("que", "il vaut mieux + infinitif / que + subjonctif"))
        // Without a +, a link word after the slash still replaces the one before it.
        assertEquals(Verdict.Correct, verdict("se rendre compte que", "se rendre compte de / que"))
        assertEquals(Verdict.Correct, verdict("se rendre compte", "se rendre compte de / que"))
    }

    @Test
    fun aNounNeedsItsArticleWhenGenderCounts() {
        val strict = AnswerChecker(requireArticle = true)
        assertEquals(Verdict.MissingArticle, strict.checkFrench("oasis", oasis, Region.France).verdict)
        // l' and les don't show the gender.
        assertEquals(Verdict.MissingArticle, strict.checkFrench("l'oasis", oasis, Region.France).verdict)
        assertEquals(Verdict.Correct, strict.checkFrench("une oasis", oasis, Region.France).verdict)
        assertEquals(Verdict.Correct, strict.checkFrench("la oasis", oasis, Region.France).verdict)
        assertEquals(Verdict.WrongGender, strict.checkFrench("un oasis", oasis, Region.France).verdict)
        // Expressions, and nouns that are both genders, don't need one.
        assertEquals(Verdict.Correct, strict.checkFrench("tomber amoureux", inLove, Region.France).verdict)
        val livre = oasis.copy(id = "livre", term = "livre", gender = Gender.Both)
        assertEquals(Verdict.Correct, strict.checkFrench("livre", livre, Region.France).verdict)
    }

    @Test
    fun aNearMissThatIsAnotherWordIsWrong() {
        val poisson = oasis.copy(id = "lx-poisson-noun", term = "poisson", gender = Gender.Masculine)
        val forms = mapOf(
            "poison" to listOf("lx-poison-noun"),
            "poisson" to listOf("lx-poisson-noun"),
            "poissons" to listOf("lx-poisson-noun"),
        )
        val checker = AnswerChecker(formsOf = { forms[it].orEmpty() })
        assertEquals(Verdict.Wrong, checker.checkFrench("poison", poisson, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("le poison", poisson, Region.France).verdict)
        // A typo that isn't a word, or another form of the same word, is still close.
        assertEquals(Verdict.Close, checker.checkFrench("poissin", poisson, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("poissons", poisson, Region.France).verdict)
        // In an expression or a sentence, one slipped word is still a near miss.
        val crush = oasis.copy(id = "lx-coup-de-foudre", term = "coup de foudre", type = EntryType.Expression, gender = null, pos = null)
        val words = mapOf("cou" to listOf("lx-cou-noun"), "foudre" to listOf("lx-foudre-noun"))
        val phraseChecker = AnswerChecker(formsOf = { words[it].orEmpty() })
        assertEquals(Verdict.Close, phraseChecker.checkFrench("cou de foudre", crush, Region.France).verdict)
    }

    @Test
    fun aSentenceIsCheckedWordForWord() {
        val hello = oasis.copy(id = "ls-a1-greetings-bonjour-madame", type = EntryType.Sentence, term = "Bonjour, madame.", gender = null, pos = null)
        val checker = AnswerChecker(requireArticle = true)
        assertEquals(Verdict.Correct, checker.checkFrench("bonjour madame", hello, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("bonjour madam", hello, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("bonsoir monsieur", hello, Region.France).verdict)
        val question = hello.copy(term = "Tu aimes le cinéma ?")
        assertEquals(Verdict.Correct, checker.checkFrench("Tu aimes le cinéma?", question, Region.France).verdict)
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("tu aimes le cinema", question, Region.France).verdict)
        // A sentence that starts with an article is typed with it, and that is right.
        val film = hello.copy(term = "Le film commence à vingt heures.")
        assertEquals(Verdict.Correct, checker.checkFrench("Le film commence à vingt heures.", film, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("Le film comence à vingt heures", film, Region.France).verdict)
        // « a » for « à » is another word, not a slip.
        assertEquals(Verdict.Wrong, checker.checkFrench("le film commence a vingt heures", film, Region.France).verdict)
        val bill = hello.copy(term = "L'addition, s'il vous plaît.")
        assertEquals(Verdict.Correct, checker.checkFrench("L’addition s’il vous plaît", bill, Region.France).verdict)
        // The lesson's other right translations count in full.
        val call = hello.copy(term = "Je t'appelle demain.", synonyms = listOf(Alternative("Je vous appelle demain.")))
        assertEquals(Verdict.Correct, checker.checkFrench("Je vous appelle demain", call, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("Je vous apelle demain", call, Region.France).verdict)
    }

    @Test
    fun aWordThatSoundsTheSameWasHeardRight() {
        val green = oasis.copy(id = "lx-vert-adj", term = "vert", en = listOf("green"), gender = null, pos = "adjectif")
        val checker = AnswerChecker(formsOf = { if (it == "verre") listOf("lx-verre-noun") else emptyList() })
        val like = listOf("vers", "verre", "ver")
        assertEquals(Verdict.Correct, checker.checkHeard("vert", green, Region.France, like).verdict)
        assertEquals(Verdict.SameSound, checker.checkHeard("verre", green, Region.France, like).verdict)
        assertEquals(Verdict.SameSound, checker.checkHeard("un verre", green, Region.France, like).verdict)
        assertEquals(Verdict.Wrong, checker.checkHeard("vin", green, Region.France, like).verdict)
        // Without the list, « verre » is another word and wrong, as in a typed English to French card.
        assertEquals(Verdict.Wrong, checker.checkFrench("verre", green, Region.France).verdict)
    }

    @Test
    fun nounsTakeUnOrUne() {
        assertEquals("une oasis", Articles.withArticle(oasis, Region.France))
        assertEquals(null, Articles.withArticle(inLove, Region.France))
        assertEquals(null, Articles.withArticle(oasis.copy(gender = Gender.Both), Region.France))
        assertEquals("des gens", Articles.withArticle(oasis.copy(term = "gens", gender = Gender.MasculinePlural, pos = "nom"), Region.France))
        assertEquals(null, Articles.withArticle(oasis.copy(pos = "adjectif"), Region.France))
        val essence = oasis.copy(term = "essence", variants = listOf(Alternative("gaz", Register.Neutral, Region.Quebec, gender = Gender.Masculine)), region = Region.France)
        assertEquals("un gaz", Articles.withArticle(essence, Region.Quebec))
    }

    @Test
    fun namesTakeLeOrLa() {
        val senate = oasis.copy(id = "tp-senat", term = "Sénat", gender = Gender.Masculine)
        val assembly = oasis.copy(id = "tp-assemblee-nationale", term = "Assemblée nationale", gender = Gender.Feminine)
        val article = oasis.copy(id = "tp-49-3", term = "49.3", gender = Gender.Masculine)
        assertEquals("le Sénat", Articles.withArticle(senate, Region.France))
        assertEquals("l'Assemblée nationale", Articles.withArticle(assembly, Region.France))
        assertEquals("le 49.3", Articles.withArticle(article, Region.France))
        // Initials are common nouns, and so is a word with a name after it.
        assertEquals("un CV", Articles.withArticle(oasis.copy(term = "CV", gender = Gender.Masculine), Region.France))
        assertEquals("une IA générative", Articles.withArticle(oasis.copy(term = "IA générative"), Region.France))
        assertEquals("une carte Vitale", Articles.withArticle(oasis.copy(term = "carte Vitale"), Region.France))
        assertEquals("un blé d'Inde", Articles.withArticle(oasis.copy(term = "blé d'Inde", gender = Gender.Masculine), Region.France))
        assertEquals("un 4 et demi", Articles.withArticle(oasis.copy(term = "4 et demi", gender = Gender.Masculine), Region.Quebec))
        val premier = oasis.copy(id = "tp-premier-ministre", term = "Premier ministre", gender = Gender.Masculine)
        assertEquals("le Premier ministre", Articles.withArticle(premier, Region.France))
        assertEquals("la Chambre des communes", Articles.withArticle(oasis.copy(term = "Chambre des communes", gender = Gender.Feminine), Region.France))
        // A name needs no article typed, but a wrong one is still wrong.
        val checker = AnswerChecker(requireArticle = true)
        assertEquals(Verdict.Correct, checker.checkFrench("Sénat", senate, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("le Sénat", senate, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("la Sénat", senate, Region.France).verdict)
        assertEquals(Verdict.MissingArticle, checker.checkFrench("CV", oasis.copy(term = "CV", gender = Gender.Masculine), Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("le Premier ministre", premier, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("l'Assemblée nationale", assembly, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("Assemblée nationale", assembly, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("le Assemblée nationale", assembly, Region.France).verdict)
    }

    private val friend = Entry(
        id = "lx-ami-noun", type = EntryType.Word, level = Level.A1, term = "ami", en = listOf("friend"),
        gender = Gender.Both, pos = "nom", feminine = listOf("amie"),
    )
    private val author = friend.copy(id = "lx-auteur-noun", term = "auteur", en = listOf("author"), feminine = listOf("autrice", "auteure"))
    private val old = Entry(
        id = "lx-vieux-adj", type = EntryType.Word, level = Level.A1, term = "vieux", en = listOf("old"),
        pos = "adjectif", feminine = listOf("vieille"),
    )

    @Test
    fun eitherFormOfAPersonNounIsRight() {
        assertEquals(Verdict.Correct, checker.checkFrench("ami", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("amie", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("une amie", friend, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("une ami", friend, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("le amie", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("auteure", author, Region.Quebec).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("vieille", old, Region.France).verdict)
    }

    @Test
    fun bothFormsTypedAtOnceAreRight() {
        assertEquals(Verdict.Correct, checker.checkFrench("ami/amie", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("un ami / une amie", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("vieux/vieille", old, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("ami/copain", friend, Region.France).verdict)
        val please = Entry(
            id = "tp-stp-svp", type = EntryType.Word, level = Level.A2, term = "stp / svp", en = listOf("please"),
        )
        assertEquals(Verdict.Correct, checker.checkFrench("stp/svp", please, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("svp", please, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("stp", please.copy(term = "stp/svp"), Region.France).verdict)
    }

    @Test
    fun aPersonNounShowsBothForms() {
        assertEquals("ami / amie", friend.shownTerm(Region.France))
        assertEquals("auteur / autrice (auteure)", author.shownTerm(Region.France))
        assertEquals("un ami / une amie", Articles.withArticle(friend, Region.France))
        assertEquals("vieux / vieille", old.shownTerm(Region.France))
        assertEquals(null, Articles.withArticle(old, Region.France))
    }
}
