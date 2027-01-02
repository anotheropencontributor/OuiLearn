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
import app.ouilearn.core.answer.AnswerResult
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.core.text.Punctuation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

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

    /** « Décélérer » is two letters from « accélérer », and the opposite. */
    @Test
    fun theOppositeIsNoTypo() {
        val faster = Entry(
            id = "accelerer", type = EntryType.Word, level = Level.B2, term = "accélérer", en = listOf("to accelerate"),
            antonyms = listOf(Alternative("décélérer"), Alternative("ralentir")),
        )
        assertEquals(Verdict.Wrong, checker.checkFrench("décélérer", faster, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("décelérer", faster, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("accélérerr", faster, Region.France).verdict)
        val male = Entry(
            id = "patriarcat", type = EntryType.Word, level = Level.C1, term = "patriarcat", en = listOf("patriarchy"),
            gender = Gender.Masculine, antonyms = listOf(Alternative("matriarcat", gender = Gender.Masculine)),
        )
        assertEquals(Verdict.Wrong, checker.checkFrench("le matriarcat", male, Region.France).verdict)
    }

    /** « Prendre une cuite » is right French for « prendre une brosse », but it is another card's answer. */
    @Test
    fun aWordWithACardOfItsOwnIsAnotherWayToSayIt() {
        val linked = inLove.copy(variants = listOf(Alternative("tomber en amour", region = Region.Quebec, card = "tomber-en-amour")))
        assertEquals(Verdict.Alternative, checker.checkFrench("tomber en amour", linked, Region.Quebec).verdict)
        assertEquals(Verdict.Alternative, checker.checkFrench("tomber en amour", linked, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("tomber amoureux", linked, Region.Quebec).verdict)
    }

    @Test
    fun anotherFormOfTheWordHasItsOwnGender() {
        val word = Entry(
            id = "essence", type = EntryType.Word, level = Level.B1, term = "essence", en = listOf("petrol"),
            gender = Gender.Feminine, variants = listOf(Alternative("gaz", Register.Neutral, Region.Quebec, gender = Gender.Masculine)),
        )
        assertEquals(Verdict.Correct, checker.checkFrench("le gaz", word, Region.Quebec).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("la gaz", word, Region.Quebec).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("l'essence", word, Region.Quebec).verdict)
    }

    @Test
    fun alternativeAnswerPointsAtTheExpectedTerm() {
        val result = checker.checkFrench("s'éprendre", inLove, Region.France)
        assertEquals(Verdict.Alternative, result.verdict)
        assertEquals("tomber amoureux", result.matched)
    }

    @Test
    fun aWordThatOnlySharesTheEnglishIsNotCalledRight() {
        val occasion = Entry(id = "fois", type = EntryType.Word, level = Level.A1, term = "fois", en = listOf("time (occasion)"), pos = "nom", gender = Gender.Feminine,
            synonyms = listOf(Alternative("coup")))
        fun check(typed: String) = checker.checkFrench(typed, occasion, Region.France, sameMeaning = listOf("époque", "temps"), mixedUp = listOf("temps", "heure")).verdict
        assertEquals(Verdict.Alternative, check("un coup"))
        assertEquals(Verdict.SameEnglish, check("une époque"))
        // A word learners mix up with it is a near miss, whether or not the English is the same.
        assertEquals(Verdict.Close, check("le temps"))
        assertEquals(Verdict.Close, check("heure"))
        assertEquals(Verdict.Wrong, check("maison"))
        assertEquals(Verdict.Correct, check("une fois"))
        val morning = Entry(id = "matinee", type = EntryType.Word, level = Level.A2, term = "matinée", en = listOf("morning"), pos = "nom", gender = Gender.Feminine,
            synonyms = listOf(Alternative("matin")))
        assertEquals(Verdict.Close, checker.checkFrench("le matin", morning, Region.France, mixedUp = listOf("matin")).verdict, "a synonym on the card too")
        assertEquals("temps", AnswerChecker.bareWord("  Le temps "))
        assertEquals("histoire", AnswerChecker.bareWord("l’histoire"))
    }

    @Test
    fun accentsAndTypos() {
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("s'eprendre", inLove.copy(term = "s'éprendre"), Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("tomber amoureu", inLove, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("aimer", inLove, Region.France).verdict)
        // Two letters the other way round are one slip, in a short word too, unless that makes another word.
        val breast = oasis.copy(id = "sein", term = "sein", en = listOf("breast"), gender = Gender.Masculine)
        assertEquals(Verdict.Close, checker.checkFrench("oaiss", oasis, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkEnglish("raeson", oasis.copy(en = listOf("reason"))).verdict)
        for (typed in listOf("modernisaiton", "modernizaiton")) assertEquals(Verdict.Close, checker.checkEnglish(typed, oasis.copy(en = listOf("modernisation"))).verdict, typed)
        assertEquals(Verdict.Wrong, checker.checkFrench("osaiss", oasis, Region.France).verdict)
        assertEquals(Verdict.Wrong, AnswerChecker(formsOf = { if (it == "sien") listOf("sien") else emptyList() }).checkFrench("sien", breast, Region.France).verdict)
        // The words are right and only the hyphens are missing, however many there are.
        val saint = oasis.copy(id = "saint", term = "Saint-Vincent-et-les-Grenadines", gender = null)
        assertEquals(Verdict.Close, checker.checkFrench("Saint Vincent et les Grenadines", saint, Region.France).verdict)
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
        for (short in listOf("avoir qch sur le bout de la langue", "avoir qqch. sur le bout de la langue", "avoir qch. sur le bout de la langue")) {
            assertEquals(Verdict.Correct, verdict(short, "avoir (qqch) sur le bout de la langue"), short)
        }
        assertEquals(Verdict.Correct, verdict("avoir le coup de foudre pour qn", "avoir le coup de foudre (pour qqn / qqch)"))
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

    /** The opposite has no card here, as most don't, so nothing else says that it is a word. */
    @Test
    fun aNearMissThatIsTheOppositeIsWrong() {
        val visibly = oasis.copy(
            id = "lx-visiblement-adv", term = "visiblement", gender = null, pos = "adverbe", antonyms = listOf(Alternative("invisiblement")),
        )
        val checker = AnswerChecker()
        assertEquals(Verdict.Wrong, checker.checkFrench("invisiblement", visibly, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("visiblemant", visibly, Region.France).verdict)
        val objectivity = oasis.copy(id = "lx-objectivite-noun", term = "objectivité", gender = Gender.Feminine, antonyms = listOf(Alternative("subjectivité")))
        assertEquals(Verdict.Wrong, checker.checkFrench("la subjectivite", objectivity, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("l'objectivitée", objectivity, Region.France).verdict)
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
        assertEquals("une oasis", Articles.withArticle(oasis))
        assertEquals(null, Articles.withArticle(inLove))
        assertEquals(null, Articles.withArticle(oasis.copy(gender = Gender.Both)))
        assertEquals("des gens", Articles.withArticle(oasis.copy(term = "gens", gender = Gender.MasculinePlural, pos = "nom")))
        assertEquals(null, Articles.withArticle(oasis.copy(pos = "adjectif")))
    }

    @Test
    fun namesTakeLeOrLa() {
        val senate = oasis.copy(id = "tp-senat", term = "Sénat", gender = Gender.Masculine)
        val assembly = oasis.copy(id = "tp-assemblee-nationale", term = "Assemblée nationale", gender = Gender.Feminine)
        val article = oasis.copy(id = "tp-49-3", term = "49.3", gender = Gender.Masculine)
        assertEquals("le Sénat", Articles.withArticle(senate))
        assertEquals("l'Assemblée nationale", Articles.withArticle(assembly))
        assertEquals("le 49.3", Articles.withArticle(article))
        // Initials are common nouns, and so is a word with a name after it.
        assertEquals("un CV", Articles.withArticle(oasis.copy(term = "CV", gender = Gender.Masculine)))
        assertEquals("une IA générative", Articles.withArticle(oasis.copy(term = "IA générative")))
        assertEquals("une carte Vitale", Articles.withArticle(oasis.copy(term = "carte Vitale")))
        assertEquals("un blé d'Inde", Articles.withArticle(oasis.copy(term = "blé d'Inde", gender = Gender.Masculine)))
        assertEquals("un 4 et demi", Articles.withArticle(oasis.copy(term = "4 et demi", gender = Gender.Masculine)))
        val premier = oasis.copy(id = "tp-premier-ministre", term = "Premier ministre", gender = Gender.Masculine)
        assertEquals("le Premier ministre", Articles.withArticle(premier))
        assertEquals("la Chambre des communes", Articles.withArticle(oasis.copy(term = "Chambre des communes", gender = Gender.Feminine)))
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
        assertEquals("ami / amie", friend.shownTerm())
        assertEquals("auteur / autrice (auteure)", author.shownTerm())
        assertEquals("un ami / une amie", Articles.withArticle(friend))
        assertEquals("vieux / vieille", old.shownTerm())
        assertEquals(null, Articles.withArticle(old))
    }

    @Test
    fun theCardsOwnNotationTypedAsShownIsRight() {
        fun verdict(typed: String, term: String) = checker.checkFrench(typed, inLove.copy(term = term), Region.France).verdict
        assertEquals(Verdict.Correct, verdict("avoir beau + infinitif", "avoir beau + infinitif"))
        assertEquals(Verdict.Correct, verdict("Avoir beau + infinitif.", "avoir beau + infinitif"))
        assertEquals(Verdict.Correct, verdict("tomber amoureux (de qqn)", "tomber amoureux (de qqn)"))
        assertEquals(Verdict.Correct, verdict("en avoir marre (de)", "en avoir marre (de)"))
        assertEquals(Verdict.Correct, verdict("enchanté(e)", "enchanté(e)"))
        assertEquals(Verdict.Correct, verdict("se rendre compte de / que", "se rendre compte de / que"))
        assertEquals(Verdict.Correct, verdict("se rendre compte de/que", "se rendre compte de / que"))
        assertEquals(Verdict.Correct, verdict("après avoir / être + participe passé", "après avoir / être + participe passé"))
        assertEquals(Verdict.Correct, verdict("non seulement… mais (aussi / encore)…", "non seulement… mais (aussi / encore)…"))
        assertEquals(Verdict.Correct, verdict("non seulement... mais (aussi/encore)...", "non seulement… mais (aussi / encore)…"))
        assertEquals(Verdict.Correct, verdict("planter (ordinateur, appli)", "planter (ordinateur, appli)"))
        assertEquals(Verdict.CorrectWithAccentSlip, verdict("etre cense + infinitif", "être censé + infinitif"))
        assertEquals(Verdict.Wrong, AnswerChecker(strictAccents = true).checkFrench("etre cense + infinitif", inLove.copy(term = "être censé + infinitif"), Region.France).verdict)
        // Another card's notation is still another answer.
        assertEquals(Verdict.Wrong, verdict("avoir beau + subjonctif", "avoir beau + infinitif"))
        // A noun shown with its article and both forms.
        assertEquals(Verdict.Correct, checker.checkFrench("un auteur / une autrice (auteure)", author, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("auteur/autrice (auteure)", author, Region.France).verdict)
        val gum = oasis.copy(id = "gomme", term = "gomme (à mâcher)", pos = "nom")
        val gender = AnswerChecker(requireArticle = true)
        assertEquals(Verdict.Correct, gender.checkFrench("une gomme (à mâcher)", gum, Region.France).verdict)
        assertEquals(Verdict.MissingArticle, gender.checkFrench("gomme (à mâcher)", gum, Region.France).verdict)
        assertEquals(Verdict.WrongGender, gender.checkFrench("un gomme (à mâcher)", gum, Region.France).verdict)
        // Another way to say it, as its own card writes it.
        val struggle = inLove.copy(term = "avoir du mal à + infinitif", synonyms = listOf(Alternative("peiner à + infinitif"), Alternative("comment ça va, toi ?")))
        assertEquals(Verdict.Alternative, checker.checkFrench("peiner à + infinitif", struggle, Region.France).verdict)
        assertEquals(Verdict.Alternative, checker.checkFrench("comment ça va, toi ?", struggle, Region.France).verdict)
    }

    @Test
    fun bracketsMayBeTypedAsTheCardWritesThem() {
        assertEquals(Verdict.Correct, checker.checkFrench("ami(e)", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("un(e) ami(e)", friend.copy(gender = Gender.Both), Region.France).verdict)
        val small = old.copy(id = "lx-petit-adj", term = "petit", feminine = listOf("petite"))
        assertEquals(Verdict.Correct, checker.checkFrench("petit(e)", small, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("petit(s)", small, Region.France).verdict)
    }

    @Test
    fun frenchQuotedInAMeaningNeedsNoGuillemets() {
        val formal = old.copy(id = "vouvoyer", term = "vouvoyer", en = listOf("to address someone as « vous », to use « vous » with"))
        for (typed in listOf("to address someone as vous", "to address as vous", "to use \"vous\" with", "to use « vous » with someone")) {
            assertEquals(Verdict.Correct, checker.checkEnglish(typed, formal).verdict, typed)
        }
        assertEquals(Verdict.Wrong, checker.checkEnglish("to address someone as tu", formal).verdict)
    }

    @Test
    fun commasAndQuotationMarksDontCount() {
        fun verdict(typed: String, term: String) = checker.checkFrench(typed, inLove.copy(term = term), Region.France).verdict
        assertEquals(Verdict.Correct, verdict("ça va bien merci", "ça va bien, merci"))
        assertEquals(Verdict.CorrectWithAccentSlip, verdict("ca va bien merci", "ça va bien, merci"))
        assertEquals(Verdict.Correct, verdict("l'addition s'il vous plaît", "l'addition, s'il vous plaît"))
        assertEquals(Verdict.Correct, verdict("Pouvez-vous répéter s'il vous plaît?", "pouvez-vous répéter, s'il vous plaît ?"))
        assertEquals(Verdict.Correct, verdict("à ta place je", "à ta place, je / à votre place, je + conditionnel"))
        assertEquals(Verdict.Correct, verdict("à votre place, je", "à ta place, je / à votre place, je + conditionnel"))
        assertEquals(Verdict.Correct, verdict("vous feriez mieux de", "tu ferais mieux de / vous feriez mieux de + infinitif"))
        // One half with what follows, as a card for it alone would write it.
        assertEquals(Verdict.Correct, verdict("tu devrais + infinitif", "tu devrais / vous devriez + infinitif"))
        assertEquals(Verdict.Correct, verdict("à votre place, je + conditionnel", "à ta place, je / à votre place, je + conditionnel"))
        assertEquals(Verdict.Correct, verdict("après être + participe passé", "après avoir / être + participe passé"))
        assertEquals(Verdict.Wrong, verdict("être + participe passé", "après avoir / être + participe passé"))
        assertEquals(Verdict.Correct, verdict("après la pluie le beau temps", "après la pluie, le beau temps"))
        assertEquals(Verdict.Correct, verdict("merci, beaucoup", "merci beaucoup"))
        assertEquals(Verdict.Correct, verdict("« tomber amoureux »", "tomber amoureux"))
        assertEquals(Verdict.Correct, verdict("\"tomber amoureux\"", "tomber amoureux"))
        // A phone's keyboard types these for « », in a sentence too.
        val said = oasis.copy(id = "s", type = EntryType.Sentence, term = "Il a dit : « Viens ! »", gender = null)
        for (typed in listOf("Il a dit : “Viens !”", "Il a dit : „Viens !“")) assertEquals(Verdict.Correct, checker.checkFrench(typed, said, Region.France).verdict, typed)
        assertEquals(Verdict.Close, verdict("ça va bien mercy", "ça va bien, merci"))
        assertEquals(Verdict.Wrong, verdict("ça va bien", "ça va bien, merci"))
        // A number keeps its point.
        val article = oasis.copy(id = "tp-49-3", term = "49.3", gender = Gender.Masculine)
        assertEquals(Verdict.Correct, checker.checkFrench("le 49.3", article, Region.France).verdict)
    }

    @Test
    fun formsTypedWithAnOrAreRightWhenEachOneIs() {
        val friend = oasis.copy(id = "ami", term = "ami", feminine = listOf("amie"), gender = Gender.Masculine)
        for (typed in listOf("ami ou amie", "un ami ou une amie")) assertEquals(Verdict.Correct, checker.checkFrench(typed, friend, Region.France).verdict, typed)
        assertEquals(Verdict.Wrong, checker.checkFrench("ami ou chat", friend, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("tôt ou tar", inLove.copy(term = "tôt ou tard"), Region.France).verdict)
    }

    @Test
    fun formsTypedWithACommaAreRightWhenEachOneIs() {
        assertEquals(Verdict.Correct, checker.checkFrench("ami, amie", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("un ami, une amie", friend, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("vieux; vieille", old, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("un ami, un amie", friend, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("ami, copain", friend, Region.France).verdict)
        // A card with a comma of its own is one answer.
        val fine = inLove.copy(term = "ça va bien, merci")
        assertEquals(Verdict.Wrong, checker.checkFrench("ça va bien, ça va bien", fine, Region.France).verdict)
    }

    @Test
    fun aDictationIsRightAsTheVoiceReadsIt() {
        fun heard(typed: String, entry: Entry) = checker.checkHeard(typed, entry, Region.France, emptyList()).verdict
        // Both forms of a noun are read with a pause between them.
        assertEquals(Verdict.Correct, heard("ami, amie", friend))
        assertEquals(Verdict.Correct, heard("ami amie", friend))
        assertEquals(Verdict.Correct, heard("un ami, une amie", friend))
        assertEquals(Verdict.Correct, heard("un ami une amie", friend))
        assertEquals(Verdict.Correct, heard("auteur, autrice", author))
        assertEquals(Verdict.Correct, heard("vieux vieille", old))
        assertEquals(Verdict.WrongGender, heard("une ami, un amie", friend))
        fun phrase(term: String) = inLove.copy(term = term)
        // « qqn » and « qqch » are read in full.
        assertEquals(Verdict.Correct, heard("casser les pieds à quelqu'un", phrase("casser les pieds à qqn")))
        assertEquals(Verdict.Correct, heard("Casser les pieds à quelqu’un", phrase("casser les pieds à qqn")))
        assertEquals(Verdict.Correct, heard("faire une montagne de quelque chose", phrase("faire une montagne de qqch")))
        assertEquals(Verdict.Correct, heard("casser les pieds à", phrase("casser les pieds à qqn")))
        // Where the words are the phrase itself, they are needed.
        assertEquals(Verdict.Correct, heard("ça me dit quelque chose", phrase("ça me dit quelque chose")))
        assertEquals(Verdict.Wrong, heard("ça me dit", phrase("ça me dit quelque chose")))
        // The abbreviations are a card of their own, and the words in full are not its answer.
        assertEquals(Verdict.Wrong, heard("quelqu'un", phrase("qqn / qqch")))
        // Two ways to say it, one after the other.
        assertEquals(Verdict.Correct, heard("se rendre compte de, que", phrase("se rendre compte de / que")))
        assertEquals(Verdict.Correct, heard("tu, vous", phrase("tu / vous")))
        assertEquals(Verdict.Correct, heard("tu vous", phrase("tu / vous")))
        assertEquals(Verdict.Correct, heard("après avoir, être", phrase("après avoir / être + participe passé")))
        assertEquals(Verdict.Correct, heard("il fait chaud, il fait froid", phrase("il fait chaud / il fait froid")))
        assertEquals(Verdict.Wrong, heard("tu, il", phrase("tu / vous")))
    }

    @Test
    fun otherKeyboardsApostrophesAreApostrophes() {
        val man = oasis.copy(id = "lx-homme-noun", term = "homme", gender = Gender.Masculine)
        for (mark in listOf("'", "’", "‘", "‛", "ʼ", "ˈ", "′", "`", "´", "＇")) {
            assertEquals(Verdict.Correct, checker.checkFrench("l${mark}homme", man, Region.France).verdict, mark)
            assertEquals(Verdict.Correct, checker.checkFrench("s${mark}éprendre", inLove.copy(term = "s'éprendre"), Region.France).verdict, mark)
        }
        assertEquals(Verdict.Correct, checker.checkFrench("l´ homme", man, Region.France).verdict)
        val oclock = inLove.copy(en = listOf("it's five o'clock"))
        for (mark in listOf("'", "’", "‘", "‛", "ʼ", "ˈ", "′", "`", "´", "＇")) {
            assertEquals(Verdict.Correct, checker.checkEnglish("it${mark}s five o${mark}clock", oclock).verdict, mark)
        }
    }

    @Test
    fun aPhraseThatStartsWithItsArticleHasThatGender() {
        val sunburn = inLove.copy(id = "coup-de-soleil", term = "un coup de soleil", en = listOf("a sunburn"))
        assertEquals(Verdict.Correct, checker.checkFrench("un coup de soleil", sunburn, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("coup de soleil", sunburn, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("le coup de soleil", sunburn, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("une coup de soleil", sunburn, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("la coup de soleil", sunburn, Region.France).verdict)
        // It is not a noun card, so it is right without an article even when gender counts.
        assertEquals(Verdict.Correct, AnswerChecker(requireArticle = true).checkFrench("coup de soleil", sunburn, Region.France).verdict)
        val menu = inLove.copy(id = "tp-carte-menu", term = "la carte / le menu")
        assertEquals(Verdict.Correct, checker.checkFrench("la carte", menu, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("le menu", menu, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("menu", menu, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("la menu", menu, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("la carte / la menu", menu, Region.France).verdict)
        // l' and les show no gender.
        val bill = inLove.copy(term = "l'addition, s'il vous plaît")
        assertEquals(Verdict.Correct, checker.checkFrench("la addition, s'il vous plaît", bill, Region.France).verdict)
    }

    @Test
    fun aLinkingWordKeepsItsFirstArticle() {
        val once = inLove.copy(id = "une-fois-que", type = EntryType.Connector, term = "une fois que", en = listOf("once"))
        assertEquals(Verdict.Correct, checker.checkFrench("une fois que", once, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("fois que", once, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("la fois que", once, Region.France).verdict)
        val most = inLove.copy(id = "le-plus-le-moins", type = EntryType.Construction, term = "le plus / le moins + adjectif")
        assertEquals(Verdict.Correct, checker.checkFrench("le plus", most, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("le moins", most, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("le plus / le moins", most, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("plus", most, Region.France).verdict)
        val same = most.copy(id = "le-meme-que", term = "le même… que")
        assertEquals(Verdict.Correct, checker.checkFrench("le même que", same, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("même que", same, Region.France).verdict)
    }

    @Test
    fun duAndDeLaAreArticlesToo() {
        val bread = oasis.copy(id = "lx-pain-noun", term = "pain", gender = Gender.Masculine, pos = "nom")
        val flour = oasis.copy(id = "lx-farine-noun", term = "farine", pos = "nom")
        val water = oasis.copy(id = "lx-eau-noun", term = "eau", pos = "nom")
        val gender = AnswerChecker(requireArticle = true)
        for (checker in listOf(checker, gender)) {
            assertEquals(Verdict.Correct, checker.checkFrench("du pain", bread, Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("Du pain.", bread, Region.France).verdict)
            assertEquals(Verdict.Correct, checker.checkFrench("de la farine", flour, Region.France).verdict)
            assertEquals(Verdict.WrongGender, checker.checkFrench("de la pain", bread, Region.France).verdict)
            assertEquals(Verdict.WrongGender, checker.checkFrench("du farine", flour, Region.France).verdict)
        }
        // « de l' » shows no gender, like « l' », but it is enough where the card itself shows it.
        val school = oasis.copy(id = "lx-ecole-noun", term = "école", pos = "nom")
        for (typed in listOf("de l'eau", "de l’eau", "l'eau", "une eau", "la eau")) {
            assertEquals(Verdict.Correct, checker.checkFrench(typed, water, Region.France).verdict, typed)
            assertEquals(Verdict.Correct, gender.checkFrench(typed, water, Region.France).verdict, typed)
        }
        assertEquals(Verdict.WrongGender, gender.checkFrench("un eau", water, Region.France).verdict)
        assertEquals(Verdict.MissingArticle, gender.checkFrench("eau", water, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("l'école", school, Region.France).verdict)
        assertEquals(Verdict.MissingArticle, gender.checkFrench("l'école", school, Region.France).verdict)
        // Only a noun takes one, and a phrase that starts with « du » is typed whole.
        val so = inLove.copy(id = "du-coup", type = EntryType.Connector, term = "du coup")
        assertEquals(Verdict.Correct, checker.checkFrench("du coup", so, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("coup", so, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("du vieux", old, Region.France).verdict)
    }

    @Test
    fun aNounOnlyUsedInThePluralTakesLeOrLaOfItsGender() {
        val people = oasis.copy(id = "lx-gens-noun", term = "gens", gender = Gender.MasculinePlural, pos = "nom")
        val holidays = people.copy(id = "lx-vacances-noun", term = "vacances", gender = Gender.FemininePlural)
        assertEquals(Verdict.Correct, checker.checkFrench("les gens", people, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("des gens", people, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("le gens", people, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("la gens", people, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("la vacances", holidays, Region.France).verdict)
        assertEquals(Verdict.WrongGender, checker.checkFrench("un vacances", holidays, Region.France).verdict)
    }

    @Test
    fun theSingularOfAPluralTitleIsNearAndRightWhereTheCardNamesIt() {
        val glasses = oasis.copy(id = "lx-lunette-noun", term = "lunettes", gender = Gender.FemininePlural, pos = "nom", en = listOf("glasses", "(une lunette) telescope"))
        val toilet = glasses.copy(
            id = "lx-toilette-noun", term = "toilettes", en = listOf("toilet", "(la toilette) washing"),
            variants = listOf(Alternative("toilette", region = Region.Quebec, gender = Gender.Feminine)),
        )
        val forms = mapOf("lunette" to listOf("lx-lunette-noun"), "toilette" to listOf("lx-toilette-noun"))
        val checker = AnswerChecker(formsOf = { forms[it].orEmpty() })
        fun check(typed: String, card: Entry, region: Region = Region.France) = checker.checkFrench(typed, card, region).verdict
        for (typed in listOf("lunettes", "des lunettes", "les lunettes")) assertEquals(Verdict.Correct, check(typed, glasses), typed)
        assertEquals(Verdict.WrongGender, check("un lunettes", glasses))
        assertEquals(Verdict.Alternative, check("une lunette", glasses))
        for (typed in listOf("lunette", "la lunette", "un lunette")) assertEquals(Verdict.Close, check(typed, glasses), typed)
        for (typed in listOf("la toilette", "toilette", "les toilettes")) assertEquals(Verdict.Correct, check(typed, toilet, Region.Quebec), typed)
        assertEquals(Verdict.WrongGender, check("le toilette", toilet, Region.Quebec))
        assertEquals(Verdict.Alternative, check("la toilette", toilet))
        assertEquals(Verdict.WrongGender, check("un toilette", toilet))
    }

    @Test
    fun anotherFormOfTheCardsWordIsClose() {
        val horse = oasis.copy(id = "lx-cheval-noun", term = "cheval", gender = Gender.Masculine, pos = "nom")
        val eye = horse.copy(id = "lx-oeil-noun", term = "œil")
        val forms = mapOf(
            "chevaux" to listOf("lx-cheval-noun"), "cheval" to listOf("lx-cheval-noun"), "cheveu" to listOf("lx-cheveu-noun"),
            "yeux" to listOf("lx-oeil-noun"), "bel" to listOf("lx-beau-adj"), "beaux" to listOf("lx-beau-adj"),
        )
        val checker = AnswerChecker(formsOf = { forms[it].orEmpty() })
        assertEquals(Verdict.Close, checker.checkFrench("chevaux", horse, Region.France).verdict)
        assertEquals("cheval", checker.checkFrench("chevaux", horse, Region.France).matched)
        assertEquals(Verdict.Close, checker.checkFrench("les chevaux", horse, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("yeux", eye, Region.France).verdict)
        // Another card's word is still wrong.
        assertEquals(Verdict.Wrong, checker.checkFrench("cheveu", horse, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("yeux", horse, Region.France).verdict)
        // The masculine an adjective takes before a vowel is right.
        val fine = old.copy(id = "lx-beau-adj", term = "beau", feminine = listOf("belle"))
        assertEquals(Verdict.Correct, checker.checkFrench("bel", fine, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("beau/bel/belle", fine, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("vieil", old, Region.France).verdict)
        assertEquals(Verdict.Close, checker.checkFrench("beaux", fine, Region.France).verdict)
        // A noun spelled the same has no such form.
        assertEquals(Verdict.Wrong, checker.checkFrench("bel", fine.copy(id = "lx-beau-noun", pos = "nom", gender = Gender.Masculine, feminine = emptyList()), Region.France).verdict)
    }

    @Test
    fun aGapBeforeTheSlashIsSharedByBothForms() {
        fun verdict(typed: String, term: String) = checker.checkFrench(typed, inLove.copy(type = EntryType.Construction, term = term), Region.France).verdict
        assertEquals(Verdict.Correct, verdict("ne… aucun", "ne… aucun / aucune"))
        assertEquals(Verdict.Correct, verdict("ne… aucune", "ne… aucun / aucune"))
        assertEquals(Verdict.Correct, verdict("ne aucune", "ne… aucun / aucune"))
        assertEquals(Verdict.Correct, verdict("ne… aucun / aucune", "ne… aucun / aucune"))
        // Like « jamais » for « ne… jamais », the second half alone is not the construction.
        assertEquals(Verdict.Wrong, verdict("aucune", "ne… aucun / aucune"))
        assertEquals(Verdict.Wrong, verdict("jamais", "ne… jamais"))
        // Two pluses hold the phrase's second word, after a gap.
        assertEquals(Verdict.Correct, verdict("si… que", "si + adjectif + que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("si que", "si + adjectif + que + subjonctif"))
        assertEquals(Verdict.Correct, verdict("si", "si + adjectif + que + subjonctif"))
        assertEquals(Verdict.Wrong, verdict("que", "si + adjectif + que + subjonctif"))
        assertEquals(Verdict.Wrong, verdict("si… adjectif", "si + adjectif + que + subjonctif"))
    }

    @Test
    fun theVoiceReadsACardWithoutItsNotation() {
        assertEquals("avoir beau", Punctuation.spoken("avoir beau + infinitif"))
        assertEquals("casser les pieds à quelqu'un", Punctuation.spoken("casser les pieds à qqn"))
        assertEquals("faire une montagne de quelque chose", Punctuation.spoken("faire une montagne de qqch"))
        assertEquals("tomber amoureux", Punctuation.spoken("tomber amoureux (de qqn)"))
        assertEquals("un ami, une amie", Punctuation.spoken("un ami / une amie"))
        assertEquals("auteur, autrice", Punctuation.spoken("auteur / autrice (auteure)"))
        assertEquals("ne jamais", Punctuation.spoken("ne… jamais"))
        assertEquals("soit, soit", Punctuation.spoken("soit… soit…"))
        assertEquals("avoir, ans", Punctuation.spoken("avoir … ans"))
        assertEquals("Ne pas", Punctuation.spoken("Ne… pas"))
        assertEquals("ne jamais", Punctuation.spoken("ne … jamais"))
        assertEquals("où est ?, où sont ?", Punctuation.spoken("où est… ? / où sont… ?"))
        assertEquals("49 3", Punctuation.spoken("49.3"))
        assertEquals("tu devrais, vous devriez", Punctuation.spoken("tu devrais / vous devriez + infinitif"))
        assertEquals("afin de", Punctuation.spoken("afin de + infinitif / afin que + subjonctif"))
        assertEquals("Il fait beau.", Punctuation.spoken("Il fait beau."))
        assertEquals("salut, ça va ?", Punctuation.said("slt, ça va ?"))
        assertEquals("pourquoi", Punctuation.said("pk / pq"))
        assertEquals("s'il te plaît, s'il vous plaît", Punctuation.said("stp / svp"))
        assertEquals("un rendez-vous", Punctuation.said("un RDV"))
        for (spelt in listOf("mdr", "une BD", "un scooter de 50 cc", "un scooter de 50\u00a0cc")) assertEquals(spelt, Punctuation.said(spelt))
    }

    @Test
    fun anAbbreviationHeardInFullIsCheckedLikeAnyWord() {
        fun heard(typed: String, term: String) =
            checker.checkHeard(typed, Entry(id = term, type = EntryType.Word, term = term, level = Level.A2, en = listOf("x"), pos = "abréviation"), Region.France, emptyList()).verdict
        for (typed in listOf("dsl", "désolé", "désolée")) assertEquals(Verdict.Correct, heard(typed, "dsl"), typed)
        for (typed in listOf("stp", "s'il te plaît", "s'il te plait", "s'il te plaît, s'il vous plaît")) assertEquals(Verdict.Correct, heard(typed, "stp / svp"), typed)
        assertEquals(Verdict.CorrectWithAccentSlip, heard("desole", "dsl"))
        assertEquals(Verdict.Close, heard("t'inquète", "tkt"))
        assertEquals(Verdict.Wrong, heard("bonjour", "slt"))
        assertEquals(Verdict.Wrong, heard("mort de rire", "mdr"))
    }

    @Test
    fun aWrongAnswerThatOnlyMissesItsAccentsSaysSo() {
        val soon = inLove.copy(id = "a-bientot", term = "à bientôt", en = listOf("see you soon"), variants = emptyList(), synonyms = emptyList())
        // « a » is another word than « à », so lenient accents don't cover it.
        val missed = checker.checkFrench("a bientot", soon, Region.France)
        assertEquals(Verdict.Wrong, missed.verdict)
        assertEquals(true, missed.accentsOnly)
        assertEquals("à bientôt", missed.matched)
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("à bientot", soon, Region.France).verdict)
        assertEquals(false, checker.checkFrench("à bientot", soon, Region.France).accentsOnly)
        assertEquals(false, checker.checkFrench("à demain", soon, Region.France).accentsOnly)
        val strict = AnswerChecker(strictAccents = true)
        val summer = oasis.copy(id = "lx-ete-noun", term = "été", en = listOf("summer"), gender = Gender.Masculine)
        assertEquals(true, strict.checkFrench("ete", summer, Region.France).accentsOnly)
        assertEquals(true, strict.checkFrench("l'ete", summer, Region.France).accentsOnly)
        assertEquals(false, strict.checkFrench("étés", summer, Region.France).accentsOnly)
        val sentence = oasis.copy(id = "s", type = EntryType.Sentence, term = "Il est allé à Paris.", en = listOf("He went to Paris."), gender = null)
        val typed = strict.checkFrench("il est alle a Paris", sentence, Region.France)
        assertEquals(Verdict.Wrong, typed.verdict)
        assertEquals(true, typed.accentsOnly)
        assertEquals("Il est allé à Paris.", typed.matched)
    }

    private fun english(typed: String, vararg meanings: String, type: EntryType = EntryType.Word) =
        checker.checkEnglish(typed, oasis.copy(id = "any", type = type, en = meanings.toList(), gender = null)).verdict

    /** Opposites are often two letters apart in English, and "nearly" would tell the learner they knew it. */
    @Test
    fun theOppositesMeaningIsNoTypo() {
        val abnormal = oasis.copy(id = "anormal", term = "anormal", en = listOf("abnormal"), gender = null)
        val normal = oasis.copy(id = "normal", term = "normal", en = listOf("normal"), gender = null)
        assertEquals(Verdict.Close, checker.checkEnglish("normal", abnormal).verdict)
        assertEquals(Verdict.Wrong, checker.checkEnglish("normal", abnormal, listOf(normal)).verdict)
        assertEquals(Verdict.Close, checker.checkEnglish("abnormall", abnormal, listOf(normal)).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("abnormal", abnormal, listOf(normal, abnormal)).verdict, "its own meaning comes first")
    }

    @Test
    fun severalMeaningsTypedAtOnceAreRightWhenEachOneIs() {
        assertEquals(Verdict.Correct, english("house, home", "house", "home"))
        assertEquals(Verdict.Correct, english("home; a house", "a house", "home"))
        assertEquals(Verdict.Correct, english("house / home", "house", "home"))
        assertEquals(Verdict.Correct, english("to clear (a table, a desk), to tidy", "to clear (a table, a desk)", "to tidy"))
        assertEquals(Verdict.Correct, english("house,", "house", "home"))
        assertEquals(Verdict.Close, english("house, houme", "house", "home"))
        assertEquals(Verdict.Correct, english("a house or home", "house", "home"))
        assertEquals(Verdict.Close, english("house or houme", "house", "home"))
        assertEquals(Verdict.Wrong, english("house or garden", "house", "home"))
        assertEquals(Verdict.Correct, english("lulled, dulled", "dulled, lulled"))
        assertEquals(Verdict.Correct, english("attached, fond of, attached to", "attached to, fond of", "attached"))
        assertEquals(Verdict.Wrong, english("house, garden", "house", "home"))
        assertEquals(Verdict.Wrong, english("1, 2", "one"))
        assertEquals(Verdict.Wrong, english("house home", "house", "home"))
        val proverb = oasis.copy(id = "any", type = EntryType.Expression, en = listOf("like father, like son", "blood will tell"), tags = listOf("proverbs"), gender = null)
        assertEquals(Verdict.Wrong, checker.checkEnglish("like father, blood will tell", proverb).verdict)
    }

    @Test
    fun aCardTakesItsExtraAnswersAndNamesOnlyItsOwnMeaning() {
        val van = oasis.copy(id = "any", en = listOf("small van"), accept = listOf("van"), gender = null)
        assertEquals(AnswerResult(Verdict.Correct, "small van"), checker.checkEnglish("small van", van))
        assertEquals(AnswerResult(Verdict.Correct, "small van"), checker.checkEnglish("van", van))
        assertEquals(Verdict.Wrong, checker.checkEnglish("lorry", van).verdict)
        assertEquals(Verdict.Wrong, checker.checkEnglish("van", van.copy(accept = emptyList())).verdict)
        // The extra answers are written like meanings: brackets, commas and "to" work the same way.
        val birth = oasis.copy(id = "any", en = listOf("to give birth to, to bring forth"), accept = listOf("to bear (a child), to give birth"), gender = null)
        listOf("give birth", "to bear", "to bear a child", "bring forth").forEach {
            assertEquals(Verdict.Correct, checker.checkEnglish(it, birth).verdict, it)
        }
        // A slip in an extra answer is close, and the message still gives the card's meaning.
        val dealer = oasis.copy(id = "any", en = listOf("drug trafficker"), accept = listOf("drug dealer"), gender = null)
        assertEquals(AnswerResult(Verdict.Close, "drug trafficker"), checker.checkEnglish("drug dealr", dealer))
        assertEquals(AnswerResult(Verdict.Close, "drug trafficker"), checker.checkEnglish("drug traficker", dealer))
    }

    @Test
    fun aCommaInsideABracketDoesNotCutTheMeaning() {
        assertEquals(Verdict.Correct, english("dregs", "lees, dregs (of wine, of society)"))
        assertEquals(Verdict.Correct, english("lees", "lees, dregs (of wine, of society)"))
        assertEquals(Verdict.Correct, english("lees, dregs", "lees, dregs (of wine, of society)"))
        assertEquals(Verdict.Wrong, english("of society", "lees, dregs (of wine, of society)"))
        assertEquals(Verdict.Correct, english("to take advantage", "to take advantage [with de ‘of’]"))
    }

    @Test
    fun bracketedWordsMayBeTypedInEnglish() {
        assertEquals(Verdict.Correct, english("group", "group (of friends)"))
        assertEquals(Verdict.Correct, english("group of friends", "group (of friends)"))
        assertEquals(Verdict.Correct, english("group (of friends)", "group (of friends)"))
        assertEquals(Verdict.Correct, english("to consist of", "to consist (of/in)"))
        assertEquals(Verdict.Correct, english("consist in", "to consist (of/in)"))
        assertEquals(Verdict.Correct, english("after having done", "after (doing / having done)", type = EntryType.Construction))
        assertEquals(Verdict.Correct, english("radio set", "(le) job, post, (TV/radio) set"))
        assertEquals(Verdict.Correct, english("to bear a child", "to bear [a child], bring into the world"))
        assertEquals(Verdict.Correct, english("to clear a table", "to clear (a table, a desk etc.)"))
        assertEquals(Verdict.Correct, english("to clear a desk", "to clear (a table, a desk etc.)"))
        assertEquals(Verdict.Correct, english("to clear", "to clear (a table, a desk etc.)"))
        assertEquals(Verdict.Wrong, english("a table", "to clear (a table, a desk etc.)"))
        assertEquals(Verdict.Correct, english("rags", "rag(s)"))
        assertEquals(Verdict.Correct, english("rag", "rag(s)"))
        assertEquals(Verdict.Correct, english("favourite", "favo(u)rite, sideburns"))
        assertEquals(Verdict.Correct, english("favorite", "favo(u)rite, sideburns"))
    }

    @Test
    fun eachSideOfAnEnglishSlashIsRight() {
        assertEquals(Verdict.Correct, english("cooker", "gas stove / cooker"))
        assertEquals(Verdict.Correct, english("gas stove", "gas stove / cooker"))
        assertEquals(Verdict.Correct, english("gas cooker", "gas stove / cooker"))
        assertEquals(Verdict.Correct, english("gas stove / cooker", "gas stove / cooker"))
        assertEquals(Verdict.Correct, english("my girlfriend", "my boyfriend / my girlfriend", type = EntryType.Expression))
        assertEquals(Verdict.Correct, english("to switch points", "to change / switch points (railway)"))
        assertEquals(Verdict.Correct, english("to change points", "to change / switch points (railway)"))
        assertEquals(Verdict.Correct, english("lunch", "breakfast / lunch / dinner (Québec)"))
        assertEquals(Verdict.Correct, english("truck driver", "lorry/truck driver"))
        assertEquals(Verdict.Correct, english("to point at", "to point to/at"))
        assertEquals(Verdict.Wrong, english("at", "to point to/at"))
        assertEquals(Verdict.Correct, english("flat tire", "puncture, flat (of a tyre / tire)"))
        assertEquals(Verdict.Wrong, english("tyre", "puncture, flat (of a tyre / tire)"))
        assertEquals(Verdict.Correct, english("not very many", "little; not very much/many"))
        assertEquals(Verdict.Correct, english("stabilization", "stabilisation/stabilization"))
        assertEquals(Verdict.Correct, english("to be thirsty", "to be hungry / to be thirsty", type = EntryType.Expression))
    }

    @Test
    fun aWordCardsOrIsTwoAnswers() {
        assertEquals(Verdict.Correct, english("glutton", "glutton or wolverine"))
        assertEquals(Verdict.Correct, english("wolverine", "glutton or wolverine"))
        assertEquals(Verdict.Correct, english("glutton or wolverine", "glutton or wolverine"))
        assertEquals(Verdict.Correct, english("a basement", "a cellar or basement"))
        assertEquals(Verdict.Correct, english("to examine", "to check or examine"))
        assertEquals(Verdict.Wrong, english("not", "like it or not", type = EntryType.Expression))
        assertEquals(Verdict.Wrong, english("less", "more or less", type = EntryType.Expression))
        assertEquals(Verdict.Wrong, english("tasting", "act of tasting or trying out food"))
        assertEquals(Verdict.Correct, english("a hundred or so", "a hundred or so, about a hundred"))
        assertEquals(Verdict.Wrong, english("so", "a hundred or so, about a hundred"))
        assertEquals(Verdict.Correct, english("more or less", "approximately, more or less"))
        assertEquals(Verdict.Wrong, english("less", "approximately, more or less"))
        assertEquals(Verdict.Wrong, english("other", "somehow or other"))
    }

    @Test
    fun aProverbIsAnsweredWhole() {
        val proverb = oasis.copy(
            id = "any", type = EntryType.Expression, gender = null, tags = listOf(AnswerChecker.PROVERBS),
            en = listOf("like father, like son"),
        )
        assertEquals(Verdict.Correct, checker.checkEnglish("like father, like son", proverb).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("like father like son", proverb).verdict)
        assertEquals(Verdict.Wrong, checker.checkEnglish("like son", proverb).verdict)
        assertEquals(Verdict.Wrong, checker.checkEnglish("like father", proverb).verdict)
        // Another expression still takes each way to say it on its own.
        assertEquals(Verdict.Correct, checker.checkEnglish("like son", proverb.copy(tags = emptyList())).verdict)
    }

    @Test
    fun anEnglishGapNeedsNoDots() {
        assertEquals(Verdict.Correct, english("either or", "either… or…", type = EntryType.Connector))
        assertEquals(Verdict.Correct, english("either... or...", "either… or…", type = EntryType.Connector))
        assertEquals(Verdict.Correct, english("either… or…", "either… or…", type = EntryType.Connector))
        assertEquals(Verdict.Correct, english("where is", "where is…? / where are…?", type = EntryType.Expression))
        assertEquals(Verdict.Correct, english("if at all", "if … at all", type = EntryType.Connector))
        assertEquals(Verdict.Correct, english("you have a point but", "you have a point, but…", type = EntryType.Expression))
    }

    @Test
    fun hyphensAndApostrophesDontCountInEnglish() {
        assertEquals(Verdict.Correct, english("mother of pearl", "mother-of-pearl"))
        assertEquals(Verdict.Correct, english("hardworking", "hard-working"))
        assertEquals(Verdict.Correct, english("hard working", "hard-working"))
        assertEquals(Verdict.Correct, english("e-mail", "email"))
        assertEquals(Verdict.Correct, english("drivers licence", "driver's license"))
        assertEquals(Verdict.Correct, english("its hot", "it's hot (the weather)", type = EntryType.Expression))
        assertEquals(Verdict.Correct, english("I cant believe it", "I can't believe it", type = EntryType.Expression))
        assertEquals(Verdict.Close, english("hardwurking", "hard-working"))
    }

    @Test
    fun contractionsAreTheirWordsInFull() {
        assertEquals(Verdict.Correct, english("it is hot", "it's hot", type = EntryType.Expression))
        assertEquals(Verdict.Correct, english("I don't know", "I do not know", type = EntryType.Expression))
        assertEquals(Verdict.Correct, english("let us say", "let's say…", type = EntryType.Expression))
        assertEquals(Verdict.Correct, english("if I were you I would", "if I were you, I'd…", type = EntryType.Construction))
        assertEquals(Verdict.Correct, english("I can not", "I can't", type = EntryType.Expression))
    }

    @Test
    fun onesStandsForMyYourHis() {
        assertEquals(Verdict.Correct, english("to break your back", "to break one's back"))
        assertEquals(Verdict.Correct, english("to break one's back", "to break one's back"))
        assertEquals(Verdict.Correct, english("salt & pepper", "salt and pepper"))
        assertEquals(Verdict.Correct, english("to enjoy yourself", "to enjoy oneself"))
        assertEquals(Verdict.Correct, english("to enjoy themself", "to enjoy oneself"))
        assertEquals(Verdict.Wrong, english("my", "their"))
        assertEquals(Verdict.Wrong, english("his", "her"))
    }

    @Test
    fun someoneAndSomethingMayBeLeftOutInEnglish() {
        assertEquals(Verdict.Correct, english("to wrap", "to wrap someone or something"))
        assertEquals(Verdict.Correct, english("to wrap something", "to wrap someone or something"))
        assertEquals(Verdict.Correct, english("to tell somebody", "to tell someone"))
        for (short in listOf("to tell sb. sth.", "to tell sb sth", "to tell smb smth")) assertEquals(Verdict.Correct, english(short, "to tell someone something"))
        assertEquals(Verdict.Correct, english("to put off", "to put someone off"))
        assertEquals(Verdict.Correct, english("someone", "someone"))
        assertEquals(Verdict.Wrong, english("to hurt feelings", "to hurt someone's feelings"))
    }

    @Test
    fun anAccentTypedAsASeparateMarkIsTheSameLetter() {
        // « é » as e followed by a combining acute accent, as text copied from a PDF in Preview on a Mac comes.
        val ecole = Entry(id = "ecole", type = EntryType.Word, level = Level.A1, term = "école", en = listOf("school"), gender = Gender.Feminine)
        val decomposed = "l'e\u0301cole"
        assertEquals(Verdict.Correct, checker.checkFrench(decomposed, ecole, Region.France).verdict)
        assertEquals(Verdict.Correct, AnswerChecker(strictAccents = true).checkFrench(decomposed, ecole, Region.France).verdict)
        val toilets = Entry(id = "s", type = EntryType.Sentence, level = Level.A1, term = "Où sont les toilettes ?", en = listOf("Where are the toilets?"))
        assertEquals(Verdict.Correct, AnswerChecker(strictAccents = true).checkFrench("Ou\u0300 sont les toilettes ?", toilets, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("cafe\u0301", Entry(id = "c", type = EntryType.Word, level = Level.A1, term = "café", en = listOf("café"))).verdict)
    }

    @Test
    fun spacesAndInvisibleCharactersFromPastingDoNotCount() {
        val toilets = Entry(id = "s", type = EntryType.Sentence, level = Level.A1, term = "Où sont les toilettes ?", en = listOf("Where are the toilets?"))
        for (typed in listOf("Où\u2009sont\u2009les toilettes ?", "Où sont les toilettes ?\u200B", "\uFEFFOù sont les toilettes", "Où sont les toi\u00ADlettes ?")) {
            assertEquals(Verdict.Correct, checker.checkFrench(typed, toilets, Region.France).verdict, "for « $typed »")
        }
        val potato = Entry(id = "p", type = EntryType.Word, level = Level.A1, term = "pomme de terre", en = listOf("potato"), gender = Gender.Feminine)
        assertEquals(Verdict.Correct, checker.checkFrench("une pomme\u2009de\u2009terre", potato, Region.France).verdict)
        val whatever = Entry(id = "w", type = EntryType.Expression, level = Level.B1, term = "peut-être", en = listOf("maybe"))
        assertEquals(Verdict.Correct, checker.checkFrench("peut\u2011être", whatever, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("\u2009maybe\u200B", whatever).verdict)
        // The fi ligature of a PDF is two letters.
        val end = Entry(id = "fin", type = EntryType.Word, level = Level.A1, term = "fin", en = listOf("end"), gender = Gender.Feminine)
        assertEquals(Verdict.Correct, checker.checkFrench("la \uFB01n", end, Region.France).verdict)
    }

    @Test
    fun aTurkishKeyboardsIIsAnI() {
        val il = Entry(id = "il", type = EntryType.Sentence, level = Level.A1, term = "Il pleut.", en = listOf("It's raining."))
        assertEquals(Verdict.Correct, AnswerChecker(strictAccents = true).checkFrench("İl pleut.", il, Region.France).verdict)
        assertEquals(Verdict.Correct, AnswerChecker(strictAccents = true).checkFrench("ıl pleut", il, Region.France).verdict)
    }

    @Test
    fun aCapitalAWithoutItsAccentIsASlip() {
        val soon = Entry(id = "s", type = EntryType.Sentence, level = Level.A1, term = "À bientôt !", en = listOf("See you soon!"))
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("A bientôt !", soon, Region.France).verdict)
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("A bientot", soon, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("À bientôt", soon, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("a bientôt", soon, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("A demain", soon, Region.France).verdict)
        assertEquals(Verdict.Wrong, AnswerChecker(strictAccents = true).checkFrench("A bientôt !", soon, Region.France).verdict)
        val card = Entry(id = "c", type = EntryType.Expression, level = Level.A1, term = "À demain !", en = listOf("See you tomorrow!"))
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("A demain", card, Region.France).verdict)
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkHeard("A demain", card, Region.France, soundsLike = emptyList()).verdict)
        val question = Entry(id = "q", type = EntryType.Sentence, level = Level.A1, term = "À quelle heure est-ce que tu arrives ?", en = listOf("What time do you arrive?"))
        assertEquals(Verdict.CorrectWithAccentSlip, checker.checkFrench("A quelle heure arrives-tu ?", question, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("a quelle heure arrives-tu ?", question, Region.France).verdict)
        // The accent goes on the first word alone, and only where the answer has it.
        val has = Entry(id = "h", type = EntryType.Sentence, level = Level.A1, term = "Il a faim.", en = listOf("He's hungry."))
        assertEquals(Verdict.Wrong, checker.checkFrench("Il à faim.", has, Region.France).verdict)
    }

    /** All of it takes about a second. When the whole page was read, an iPhone took minutes. */
    @Test
    fun aPastedPageIsJudgedAtOnce() {
        val spaced = "l' école est ce que vas tu ".repeat(10_000)
        val english = "I do have a ' cat and it is a dog ".repeat(10_000)
        val took = measureTime {
            assertEquals(Verdict.Wrong, checker.checkFrench(spaced, oasis, Region.France).verdict)
            assertEquals(Verdict.Wrong, checker.checkFrench(spaced, inLove, Region.France).verdict)
            assertEquals(Verdict.Wrong, checker.checkHeard(spaced, inLove, Region.France, soundsLike = emptyList()).verdict)
            assertEquals(Verdict.Wrong, checker.checkEnglish(english, inLove).verdict)
            BrowseSearch(spaced)
        }
        assertTrue(took < 60.seconds, "$took")
        assertEquals(Verdict.Correct, checker.checkFrench(" ".repeat(5_000) + "une oasis", oasis, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("\n".repeat(5_000) + "oasis", oasis).verdict)
    }
}
