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
import app.ouilearn.core.answer.EnglishMeaning
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.answer.WordKind
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The other ways to write a right answer, in French and in English, and the wrong ones that look like them. */
class AnswerFormsTest {
    private val checker = AnswerChecker()

    private fun card(term: String, vararg en: String, type: EntryType = EntryType.Expression, gender: Gender? = null, pos: String? = null) =
        Entry(id = term, type = type, level = Level.A2, term = term, en = en.toList(), gender = gender, pos = pos)

    private fun Entry.english(typed: String) = checker.checkEnglish(typed, this).verdict
    private fun Entry.french(typed: String, region: Region = Region.France) = checker.checkFrench(typed, this, region).verdict
    private fun Entry.takes(vararg typed: String) = typed.forEach { assertEquals(Verdict.Correct, english(it), it) }
    private fun Entry.refuses(vararg typed: String) = typed.forEach { assertEquals(Verdict.Wrong, english(it), it) }
    private fun Entry.nearly(vararg typed: String) = typed.forEach { assertEquals(Verdict.Close, english(it), it) }

    @Test
    fun aSentenceIsNotCutAtItsCommas() {
        val again = card("Vous pouvez répéter, s'il vous plaît ?", "Can you say that again, please?", type = EntryType.Sentence)
        again.takes("can you say that again please", "Can you say that again, please?")
        again.refuses("please", "can you say that again")
    }

    @Test
    fun theLastWordsOfAPhraseMayNotAnswerAlone() {
        val bill = card("l'addition, s'il vous plaît", "the bill, please", "the check, please")
        bill.takes("the bill, please", "the bill", "the check please")
        bill.refuses("please")
        card("vous n'avez pas tort, mais…", "you have a point, but…").run { takes("you have a point"); refuses("but") }
        card("je vous en prie", "please, go ahead").takes("please", "go ahead")
        card("merci", "thank you, thanks").takes("thanks")
        card("ça va bien, merci", "I'm fine, thanks").run { takes("I'm fine"); refuses("thanks") }
        card("ça va bien, merci", "I'm fine, thanks").copy(accept = listOf("I'm good, thanks", "I'm well, thank you")).run {
            takes("I'm good", "I'm good, thanks", "I'm well")
            refuses("thank you")
        }
        card("comme tu veux", "it's up to you").copy(accept = listOf("as you please")).refuses("as you")
        card("un ours mal léché", "a grumpy, unsociable person").refuses("a grumpy")
        card("si + imparfait, conditionnel", "if (something) were…, (someone) would…").refuses("would")
    }

    @Test
    fun anExtraAnswerOfAPhraseIsOneAnswer() {
        val first = card("d'abord… ensuite… enfin", "first… then… finally").copy(accept = listOf("firstly, then, last"))
        first.takes("first, then, finally", "firstly then last")
        first.refuses("firstly", "last")
    }

    @Test
    fun somethingIsLetOffOnlyAfterAVerb() {
        card("dénoncer", "to report (someone to the police)", type = EntryType.Word, pos = "verbe").takes("to report someone to the police", "to report to the police")
        card("un truc de ouf", "something crazy").refuses("crazy")
        card("il est temps de + infinitif", "it's time", type = EntryType.Construction).takes("it's time to", "it's time to do")
        card("de plus", "in addition", type = EntryType.Construction).refuses("in addition to")
        card("avoir de quoi + infinitif", "to have something to", type = EntryType.Construction).refuses("to have to")
    }

    /** « S'il te plaît » for « s'il vous plaît » is another way to ask, and nothing asks without either. */
    @Test
    fun thePleaseOfARequest() {
        val bill = card("l'addition, s'il vous plaît", "the bill, please")
        assertEquals(Verdict.Correct, bill.french("l'addition s'il vous plaît"))
        assertEquals(Verdict.Alternative, bill.french("l'addition, s'il te plaît"))
        assertEquals(Verdict.Close, bill.french("l'addition"))
        assertEquals(Verdict.Wrong, bill.french("s'il vous plaît"))
        listOf("l'addition svp", "l'addition, stp", "s'il vous plaît, l'addition").forEach { assertEquals(Verdict.Alternative, bill.french(it), it) }
        val again = card("pouvez-vous répéter, s'il vous plaît ?", "could you repeat that, please?").copy(synonyms = listOf(Alternative("tu peux répéter ?")))
        assertEquals(Verdict.Alternative, again.french("peux-tu répéter, s'il te plaît ?"))
        assertEquals(Verdict.Alternative, again.french("peux-tu répéter ?"))
        assertEquals(Verdict.Correct, card("s'il vous plaît / s'il te plaît", "please").french("s'il te plaît"))
    }

    @Test
    fun aLittleIsNotLittle() {
        val little = card("peu", "little, not much", "not many, few (peu de)", type = EntryType.Word)
        little.takes("little", "few")
        little.refuses("a little", "a few")
        card("un peu", "a little, a bit").run { takes("a little", "a bit"); nearly("little") }
        card("fillette", "little girl", type = EntryType.Word, gender = Gender.Feminine).takes("a little girl")
    }

    @Test
    fun aVerbForANounIsAlmostRight() {
        card("sommeil", "sleep", type = EntryType.Word, gender = Gender.Masculine).run { takes("sleep", "a sleep", "the sleep"); nearly("to sleep") }
        card("boire", "to drink", type = EntryType.Word, pos = "verbe").run { takes("to drink", "drink"); nearly("a drink") }
        // The card gives the verb as well, in a meaning that comes after the noun's.
        card("patin", "skate", "(faire du patin) to skate", type = EntryType.Word, gender = Gender.Masculine).takes("skate", "to skate")
    }

    @Test
    fun theOtherNumberAndTheIngFormAreAlmostRight() {
        card("chat", "cat", type = EntryType.Word, gender = Gender.Masculine).run { nearly("cats"); refuses("cots") }
        card("enfant", "child", type = EntryType.Word, gender = Gender.Both).nearly("children")
        card("dent", "tooth", type = EntryType.Word, gender = Gender.Feminine).nearly("teeth")
        card("loup", "wolf", type = EntryType.Word, gender = Gender.Masculine).nearly("wolves")
        card("manger", "to eat", type = EntryType.Word, pos = "verbe").run { nearly("eating"); refuses("eaten") }
        card("courir", "to run", type = EntryType.Word, pos = "verbe").nearly("running")
        card("mourir", "to die", type = EntryType.Word, pos = "verbe").nearly("dying")
        card("chercher", "to look for", type = EntryType.Word, pos = "verbe").nearly("looking for")
        card("enfant", "child", type = EntryType.Word, gender = Gender.Both).nearly("kids")
        // A glass isn't one of your glasses.
        card("lunettes", "glasses", type = EntryType.Word, gender = Gender.Feminine).refuses("glass", "a glass")
    }

    /** "House" is no typo for "horse", but "hrose" is. */
    @Test
    fun anotherEnglishWordIsNoTypo() {
        val words = setOf("house", "month", "friend")
        val checker = AnswerChecker(isEnglishWord = { it in words })
        fun verdict(typed: String, meaning: String) =
            checker.checkEnglish(typed, card("x", meaning, type = EntryType.Word, gender = Gender.Masculine)).verdict
        assertEquals(Verdict.Wrong, verdict("house", "horse"))
        assertEquals(Verdict.Wrong, verdict("a house", "horse"))
        assertEquals(Verdict.Close, verdict("hrse", "horse"))
        assertEquals(Verdict.Wrong, verdict("month", "mouth"))
        assertEquals(Verdict.Close, verdict("friend", "friendly"))
        // "Loose" is a word, but no verb, and the "to" says that a verb was meant.
        assertEquals(Verdict.Close, AnswerChecker(isEnglishWord = { it == "loose" }).checkEnglish("to loose", card("perdre", "to lose", type = EntryType.Word, pos = "verbe")).verdict)
    }

    @Test
    fun theLastSmallWordOfAConstructionIsLetOff() {
        fun construction(term: String, vararg en: String) = card(term, *en, type = EntryType.Construction)
        construction("décider de + infinitif", "to decide to").takes("to decide to", "to decide", "decide", "to decide to do")
        construction("aimer + infinitif", "to like (doing)").takes("to like doing", "to like to", "to like")
        construction("avoir peur (de)", "to be afraid of").takes("to be afraid")
        construction("beaucoup de", "a lot of").takes("a lot")
        construction("arrêter de + infinitif", "to stop (doing)").run { takes("to stop doing", "to stop"); refuses("to stop to") }
        construction("en raison de", "because of").refuses("because")
        construction("être sur le point de + infinitif", "to be about to").refuses("to be about", "to be")
        construction("avoir à + infinitif", "to have to").refuses("to have")
        construction("avoir l'air", "to look").refuses("to look for")
        construction("en plus de", "in addition to").refuses("in addition")
        card("de plus", "moreover, in addition").refuses("in addition to")
        card("pour finir", "finally").refuses("to finally do")
        // Only a phrase ends in a word that says what follows.
        card("ressembler", "to take after", type = EntryType.Word, pos = "verbe").refuses("to take")
    }

    @Test
    fun wordsWrittenTogetherOrApartAreAlike() {
        fun noun(en: String) = card("x", en, type = EntryType.Word, gender = Gender.Feminine)
        noun("light bulb").takes("lightbulb", "light-bulb")
        noun("bookshop").takes("book shop")
        noun("flatmate").takes("flat mate")
        noun("goosebumps").takes("goose bumps")
        noun("overtime").run { assertFalse(english("over time") == Verdict.Correct) }
        card("à la longue", "over time").run { assertFalse(english("overtime") == Verdict.Correct) }
    }

    @Test
    fun regionalWordsAreLetOffInsideALongerAnswer() {
        card("aller au cinéma", "to go to the cinema").takes("to go to the movie theater")
        card("Je vais prendre l'ascenseur.", "I'm going to take the lift.", type = EntryType.Sentence).takes("I'm going to take the elevator")
        card("bonnes vacances !", "have a good holiday!", "enjoy your holiday!").takes("have a good vacation", "enjoy your vacation")
        card("vitrine", "shop window", type = EntryType.Word, gender = Gender.Feminine).takes("store window")
        // "Gas" has other meanings beside petrol, and "fall" beside autumn.
        card("cuisinière à gaz", "gas cooker").refuses("petrol cooker")
        card("s'endormir", "to fall asleep").refuses("to autumn asleep")
    }

    @Test
    fun smallDifferencesInEnglishAreLetOff() {
        card("plaire à tout le monde", "to please everyone").takes("to please everybody")
        card("personne", "no one", type = EntryType.Word).takes("nobody", "no-one")
        card("c'est cher", "it's expensive").takes("that's expensive", "that is expensive", "this is expensive")
        card("il fait froid", "it's cold").refuses("that's cold")
        card("rouge comme une tomate", "as red as a beetroot").takes("red as a beetroot")
        card("ne pas durer", "not to last").takes("to not last")
        card("J'ai deux frères.", "I have two brothers.", type = EntryType.Sentence).takes("I've got two brothers")
        card("Je dois partir.", "I have to leave.", type = EntryType.Sentence).takes("I must leave", "I've got to leave")
        card("Tu ne dois pas partir.", "You must not leave.", type = EntryType.Sentence).refuses("you don't have to leave")
        card("Je pense qu'il dort.", "I think that he's asleep.", type = EntryType.Sentence).takes("I think he's asleep")
    }

    @Test
    fun aQuestionMayBeAskedAnyWay() {
        fun question(term: String) = card(term, "?", type = EntryType.Sentence)
        fun Entry.asks(vararg typed: String) = typed.forEach { assertEquals(Verdict.Correct, french(it), it) }
        fun Entry.nearlyAsks(vararg typed: String) = typed.forEach { assertEquals(Verdict.Close, french(it), it) }
        question("Tu as des enfants ?").run {
            asks("Est-ce que tu as des enfants ?", "As-tu des enfants ?", "est-ce que tu as des enfants")
            nearlyAsks("As tu des enfants ?", "est ce que tu as des enfants", "T'as des enfants ?")
            assertEquals(Verdict.Wrong, french("Est-ce que tu as un enfant ?"))
        }
        question("Où est la gare ?").run {
            asks("La gare est où ?", "Où est-ce que la gare est ?")
            assertEquals(Verdict.Wrong, french("La gare est ou ?"))
        }
        question("Qu'est-ce que vous faites dimanche ?").asks("Que faites-vous dimanche ?", "Vous faites quoi dimanche ?")
        question("Le train part à quelle heure ?").asks("À quelle heure part le train ?", "À quelle heure le train part-il ?", "À quelle heure est-ce que le train part ?")
        question("Combien d'enfants est-ce que vous avez ?").asks("Vous avez combien d'enfants ?", "Combien d'enfants avez-vous ?")
        question("Comment vous appelez-vous ?").asks("Vous vous appelez comment ?", "Comment est-ce que vous vous appelez ?")
        question("Il y a une pharmacie ?").asks("Y a-t-il une pharmacie ?", "Est-ce qu'il y a une pharmacie ?")
        question("Pourquoi tu n'essaies pas ?").asks("Pourquoi n'essaies-tu pas ?")
        question("Excusez-moi, vous avez l'heure ?").asks("Excusez-moi, avez-vous l'heure ?")
        question("Je peux entrer ?").asks("Puis-je entrer ?")
        question("Tu sais où il habite ?").asks("Sais-tu où il habite ?", "Est-ce que tu sais où il habite ?")
        question("Lequel tu préfères ?").run {
            asks("Lequel préfères-tu ?", "Lequel est-ce que tu préfères ?")
            assertEquals(Verdict.Wrong, french("Lequel préfères ?"))
        }
        // « Est-ce que » asks already, so no second question word goes with it.
        question("Où tu vas ?").run {
            assertEquals(Verdict.Wrong, french("Est-ce que où tu vas ?"))
            assertEquals(Verdict.Wrong, french("Est-ce que tu vas où ?"))
        }
        question("Tu sais pourquoi ?").asks("Est-ce que tu sais pourquoi ?")
        // « Tu viens-tu ? » is Québec's own, and only right where the card has it.
        question("Tu viens-tu avec nous ?").asks("Tu viens avec nous ?")
        assertEquals(Verdict.Wrong, question("Tu viens avec nous ?").french("Tu viens-tu avec nous ?"))
        // A statement stays one.
        assertEquals(Verdict.Wrong, question("Tu as des enfants.").french("As-tu des enfants ?"))
        assertEquals(Verdict.Correct, card("combien ça coûte ?", "how much is it?").french("combien est-ce que ça coûte ?"))
    }

    /** Learners put a question together from the ways they know, and some of what comes out is no French. */
    @Test
    fun anOrderFrenchDoesNotHaveIsWrong() {
        fun question(term: String) = card(term, "?", type = EntryType.Sentence)
        fun Entry.isNot(vararg typed: String) = typed.forEach { assertFalse(french(it) in listOf(Verdict.Correct, Verdict.CorrectWithAccentSlip), it) }
        question("Tu es où ?").isNot("Tu où es ?", "Es-tu où ?", "Est-ce que tu es où ?", "Où est-ce que es-tu ?")
        question("Où est la gare ?").isNot("Où la gare est ?", "Où est-ce que est la gare ?", "Où est-il la gare ?")
        question("Le train part à quelle heure ?").isNot("Est-ce que le train part à quelle heure ?", "À quelle heure le train part-elle ?", "Le train part quelle heure à ?")
        question("Quel est le loyer ?").isNot("Quel est-ce que est le loyer ?", "Le loyer est quel ?")
        question("Qu'est-ce que tu as fait ?").isNot("Quoi tu as fait ?", "Que tu as fait ?", "Quoi as-tu fait ?")
        question("Cette place est libre ?").isNot("Cette place est-il libre ?")
        question("Il part demain ?").isNot("Il part-il demain ?")
        question("Je peux entrer ?").isNot("Peux-je entrer ?")
    }

    /** A hyphen or an apostrophe left out is a near miss, and the learner's own order comes back put right. */
    @Test
    fun aSlipInWritingAQuestionIsAlmostRight() {
        fun check(term: String, typed: String) = checker.checkFrench(typed, card(term, "?", type = EntryType.Sentence), Region.France)
        listOf("Y a t il une pharmacie ?", "Y a-t'il une pharmacie ?").forEach {
            assertEquals(Verdict.Close, check("Il y a une pharmacie ?", it).verdict, it)
            assertEquals("Y a-t-il une pharmacie ?", check("Il y a une pharmacie ?", it).matched)
        }
        assertEquals("Est-ce qu'il y a une pharmacie ?", check("Il y a une pharmacie ?", "Est-ce que il y a une pharmacie ?").matched?.replaceFirstChar(Char::uppercase))
        assertEquals("Comment t'appelles-tu ?", check("Comment tu t'appelles ?", "Comment t'appelles tu ?").matched)
        assertEquals(Verdict.Close, check("Tu as quel âge ?", "Quel âge as tu ?").verdict)
    }

    @Test
    fun aVerbMayTakeAPronounOrStandInItsOwnClause() {
        fun asks(term: String, vararg typed: String) = typed.forEach { assertEquals(Verdict.Correct, card(term, "?", type = EntryType.Sentence).french(it), it) }
        asks("Vous voulez que je vous aide ?", "Voulez-vous que je vous aide ?", "Est-ce que vous voulez que je vous aide ?")
        asks("Vous avez rendez-vous ?", "Avez-vous rendez-vous ?", "Est-ce que vous avez rendez-vous ?")
        asks("Tu viens avec qui ?", "Avec qui viens-tu ?", "Avec qui est-ce que tu viens ?")
        asks("Qui s'en occupe ?", "Qui est-ce qui s'en occupe ?")
        asks("Tu as combien d'enfants ?", "Combien as-tu d'enfants ?", "Combien d'enfants as-tu ?")
        asks("Depuis quand tu habites ici ?", "Depuis quand est-ce que tu habites ici ?", "Tu habites ici depuis quand ?")
    }

    /** A dictation is what was said, not another way to say it. */
    @Test
    fun aDictationKeepsTheWordsHeard() {
        fun heard(term: String, typed: String, type: EntryType = EntryType.Sentence) = checker.checkHeard(typed, card(term, "?", type = type), Region.France, emptyList()).verdict
        assertEquals(Verdict.Correct, heard("Tu as des enfants ?", "tu as des enfants"))
        assertEquals(Verdict.Wrong, heard("Tu as des enfants ?", "As-tu des enfants ?"))
        assertEquals(Verdict.Wrong, heard("Tu as des enfants ?", "Est-ce que tu as des enfants ?"))
        assertEquals(Verdict.Correct, heard("ça dépend", "ça dépend", EntryType.Expression))
        assertFalse(heard("ça dépend", "cela dépend", EntryType.Expression) == Verdict.Correct)
        assertFalse(heard("l'addition, s'il vous plaît", "l'addition, s'il te plaît", EntryType.Expression) in listOf(Verdict.Correct, Verdict.Alternative))
    }

    @Test
    fun eachQuestionOfACardMayBeAskedAnyWay() {
        val help = card("vous pouvez m'aider ? / tu peux m'aider ?", "can you help me?")
        listOf("vous pouvez m'aider ?", "pouvez-vous m'aider ?", "peux-tu m'aider", "est-ce que tu peux m'aider ?").forEach { assertEquals(Verdict.Correct, help.french(it), it) }
        assertEquals(Verdict.Wrong, help.french("m'aider pouvez-vous ?"))
        val age = card("quel âge as-tu ? / quel âge avez-vous ?", "how old are you?").copy(synonyms = listOf(Alternative("tu as quel âge ? / vous avez quel âge ?")))
        assertEquals(Verdict.Correct, age.french("quel âge est-ce que vous avez ?"))
        assertEquals(Verdict.Close, age.french("quel âge es-tu ?"))
    }

    @Test
    fun celaIsCa() {
        assertEquals(Verdict.Correct, card("ça dépend", "it depends").french("cela dépend"))
        assertEquals(Verdict.Wrong, card("ça va ?", "how are you?").french("cela va ?"))
        assertEquals(Verdict.Correct, card("Ça ne m'étonne pas.", "?", type = EntryType.Sentence).french("Cela ne m'étonne pas."))
        assertEquals(Verdict.Wrong, card("cela dit", "that said").french("ça"))
    }

    @Test
    fun thePhraseACardNamesIsRight() {
        val raise = card("lever", "to raise, to lift", "(se lever) to get up", type = EntryType.Word, pos = "verbe")
        assertEquals(Verdict.Alternative, raise.french("se lever"))
        assertEquals(Verdict.Wrong, raise.french("se laver"))
        val urge = card("envie", "desire, urge (avoir envie de: to feel like)", type = EntryType.Word, gender = Gender.Feminine)
        assertEquals(Verdict.Alternative, urge.french("avoir envie de"))
        assertEquals(Verdict.Alternative, urge.french("avoir envie"))
        // The English of a bracket is no answer in French.
        assertEquals(Verdict.Wrong, card("train", "train (in a station)", type = EntryType.Word, gender = Gender.Masculine).french("in a station"))
    }

    @Test
    fun aVerbWithoutItsSmallWordIsAlmostRight() {
        assertEquals(Verdict.Close, card("se moquer", "to make fun", type = EntryType.Word).french("moquer"))
        assertEquals(Verdict.Close, card("s'habituer à", "to get used to").french("s'habituer"))
        assertEquals(Verdict.Close, card("avoir besoin de", "to need").french("avoir besoin"))
    }

    @Test
    fun whatFollowsMayBeTyped() {
        val begin = card("commencer à + infinitif", "to start (doing)", type = EntryType.Construction)
        listOf("commencer à", "commencer à faire", "commencer à faire qqch", "commencer à infinitif", "commencer à + infinitif")
            .forEach { assertEquals(Verdict.Correct, begin.french(it), it) }
        assertEquals(Verdict.Wrong, begin.french("faire"))
    }

    /** « Printemps » is no answer for « ressort », though both are "spring". */
    @Test
    fun aBracketTellsTwoMeaningsApart() {
        fun alike(a: String, b: String) = EnglishMeaning.of(a).any { x -> EnglishMeaning.of(b).any(x::matches) }
        assertFalse(alike("spring (season)", "spring (coil)"))
        assertTrue(alike("spring", "spring (coil)"))
        // The card asks for one sense and the other word doesn't say which it has: almost right.
        assertFalse(alike("beam (of light)", "beam"))
        assertTrue(EnglishMeaning.of("beam (of light)").single().mayMatch(EnglishMeaning.of("beam").single()))
        assertFalse(EnglishMeaning.of("spring (season)").single().mayMatch(EnglishMeaning.of("spring (coil)").single()))
        assertTrue(alike("curtain (in a theatre)", "curtain (of a theater)"))
        assertTrue(alike("(informal) cop", "cop (police officer)"))
        assertTrue(alike("to be fed up (with)", "to be fed up (with something)"))
        assertTrue(alike("a heatwave", "heatwave (canicule)"))
        assertFalse(alike("a little", "little"))
        assertTrue(EnglishMeaning.isOfPhrase("(s'habituer à) to get used to", "habituer"))
        assertFalse(EnglishMeaning.isOfPhrase("(informal) cop", "flic"))
        assertTrue(EnglishMeaning.isOfPhrase("(une lunette) telescope", "lunettes"))
        // Nor does the French form a meaning belongs to: « la manche » is a round as « la tournée » is.
        assertTrue(alike("(la) round, set", "round (of drinks)"))
        // A verb whose first meaning has its pronoun answers for that meaning, a later one doesn't.
        assertFalse(EnglishMeaning.isOfPhrase("(se dépêcher) to hurry", "dépêcher", first = true))
        assertTrue(EnglishMeaning.isOfPhrase("(se tenir) to stand, to behave", "tenir"))
        assertTrue(EnglishMeaning.isOfPhrase("(s'habituer à) to get used to", "habituer", first = true))
        // The French form comes after the labels.
        assertFalse(EnglishMeaning.isOfPhrase("(informal, se pointer) to show up", "pointer", first = true))
        assertTrue(EnglishMeaning.isOfPhrase("(Québec, informal, se brancher) to make up one's mind", "brancher"))
        // An article is no phrase.
        assertFalse(EnglishMeaning.isOfPhrase("(un aide, une aide) helper", "aide"))
    }

    /** A label before the French form or before the meaning changes nothing about what is right. */
    @Test
    fun aLabelDoesNotHideAnAnswer() {
        val checker = AnswerChecker()
        val show = card("pointer", "to point", "(informal, se pointer) to show up", type = EntryType.Word, pos = "verbe")
        assertEquals(Verdict.Alternative, checker.checkFrench("se pointer", show, Region.France).verdict)
        val annoy = card("gonfler", "to inflate", "(informal) to get on (someone's) nerves", type = EntryType.Word, pos = "verbe")
        assertEquals(Verdict.Correct, checker.checkEnglish("to get on someone's nerves", annoy).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("to get on nerves", annoy).verdict)
    }

    /** "To the right" is no verb, so « à droite » isn't compared with verbs. */
    @Test
    fun toTheRightIsNoVerb() {
        assertEquals(WordKind.Other, WordKind.of("on the right, to the right", noun = false))
        assertEquals(WordKind.Other, WordKind.of("so much so that, to such an extent that", noun = false))
        assertEquals(WordKind.Verb, WordKind.of("can, to be able to", noun = false))
        assertEquals(WordKind.Noun, WordKind.of("damage (to a ship, to cargo)", noun = true))
        assertEquals(WordKind.Other, WordKind.of("passionately, to distraction", noun = false))
        assertEquals(WordKind.Verb, WordKind.of("(Québec, informal) to cry", noun = false))
    }
}
