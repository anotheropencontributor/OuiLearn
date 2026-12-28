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

import app.ouilearn.core.text.BrowseSearch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BrowseSearchTest {
    @Test
    fun aWordTheReformJoinsIsFoundWithoutItsHyphen() {
        assertTrue(BrowseSearch("piquenique").matches("pique-nique | picnic"))
        assertTrue(BrowseSearch("un piquenique").matches("pique-nique | picnic"))
        assertEquals(0, BrowseSearch("weekends").rank("week-ends"))
        assertEquals(0, BrowseSearch("base-ball").rank("baseball | baseball"))
    }

    @Test
    fun oneOrTwoLettersAreFoundWhereAWordStarts() {
        assertFalse(BrowseSearch("a").matches("chat | cat"))
        assertTrue(BrowseSearch("a").matches("avoir | to have"))
        assertTrue(BrowseSearch("ca").matches("chat | cat"))
        assertFalse(BrowseSearch("at").matches("chat | cat"))
        assertTrue(BrowseSearch("hat").matches("chat | cat"))
        // Without its article too.
        assertFalse(BrowseSearch("la p").matches("grippe | flu"))
        assertTrue(BrowseSearch("la p").matches("porte | door"))
        assertTrue(BrowseSearch("-er").matches("verbe en -er | verb in -er"))
    }

    @Test
    fun aHyphenAndASpaceAreTheSame() {
        assertEquals(0, BrowseSearch("rendez vous").rank("rendez-vous | appointment"))
        assertEquals(1, BrowseSearch("un petit déjeuner").rank("petit-dejeuner | breakfast"))
        // Further down a card, it isn't taken for another form.
        assertEquals(BrowseSearch.OTHER_FORM + 1, BrowseSearch("un petit déjeuner").rank("dejeuner | lunch | petit-dejeuner"))
        assertEquals(1, BrowseSearch("mother in law").rank("belle-mere | mother-in-law"))
        assertEquals(1, BrowseSearch("living-room").rank("salon | living room"))
        assertEquals(2, BrowseSearch("show off").meaningMatch("show-off"), "the verb comes first")
        assertEquals(1, BrowseSearch("show off").meaningMatch("to show off"))
        assertTrue(BrowseSearch("rendez vous").phrases.any { it in BrowseSearch.names("rendez-vous") })
        assertTrue(BrowseSearch("rendez vous").isExactly("rendez-vous"))
        assertFalse(BrowseSearch("rendez vous").matches("rendre | to give back"))
    }

    @Test
    fun anEnglishWordMayBeTypedApart() {
        assertEquals(1, BrowseSearch("hair dryer").rank("seche-cheveux | hairdryer"))
        assertEquals(1, BrowseSearch("co-worker").rank("collegue | colleague, coworker"))
        assertFalse(BrowseSearch("in to").matches("dedans | into the box"), "only a whole meaning")
        for (same in listOf("a hair-dryer", "Hair dryer", "hairdryer")) assertEquals("hairdryer", BrowseSearch.answerKey(same), same)
        assertEquals(BrowseSearch.answerKey("movie theatre"), BrowseSearch.answerKey("the movie theater"))
        assertNotEquals(BrowseSearch.answerKey("overtime"), BrowseSearch.answerKey("over time"))
        assertEquals("", BrowseSearch.answerKey("?"))
    }

    @Test
    fun aPhraseIsFoundWhole() {
        assertTrue(BrowseSearch("sac de couchage").isPhraseIn("couchage | sleeping (sac de couchage: sleeping bag)"))
        assertFalse(BrowseSearch("sac").isPhraseIn("couchage | sleeping (sac de couchage: sleeping bag)"))
        assertTrue("s'il vous plaît" in BrowseSearch.names("s'il vous plaît / s'il te plaît"))
    }

    @Test
    fun aNameIsKnownByItsLetters() {
        assertTrue(BrowseSearch("jusqua").sameLetters("jusqu'à"))
        assertTrue(BrowseSearch("jusquà", strictAccents = true).sameLetters("jusqu'à"))
        assertFalse(BrowseSearch("jusqua", strictAccents = true).sameLetters("jusqu'à"))
        assertFalse(BrowseSearch("").sameLetters("…"))
        assertFalse(BrowseSearch("…").sameLetters("…"))
    }

    @Test
    fun anEnglishNounIsFoundWithItsArticle() {
        assertEquals(1, BrowseSearch("a book").rank("livre | book"))
        assertEquals(1, BrowseSearch("the cat").rank("chat | (male) cat, tomcat"))
        assertEquals(1, BrowseSearch("an onion").rank("oignon | onion"))
        assertEquals(1, BrowseSearch("the color").rank("couleur | colour"))
        assertEquals(1, BrowseSearch("the children").rank("enfant | child"))
        assertTrue(BrowseSearch("a book").isWhole("livre | book"))
        assertEquals(1, BrowseSearch("a book").meaningMatch("book"))
        assertEquals(1, BrowseSearch("an interview").meaningMatch("interview"))
        assertEquals(2, BrowseSearch("an interview").meaningMatch("to interview"), "the verb comes after the noun")
        // Only a whole meaning, and never the French.
        assertFalse(BrowseSearch("a book").matches("reserver | to book ahead"))
        assertFalse(BrowseSearch("a chat").matches("chat | cat"))
        assertFalse(BrowseSearch("à book").matches("livre | book"))
    }

    @Test
    fun toBeIsLeftOutOfAMeaning() {
        assertEquals(1, BrowseSearch("thirsty").rank("avoir soif | to be thirsty"))
        assertEquals(1, BrowseSearch("be thirsty").rank("avoir soif | to be thirsty"))
        assertEquals(1, BrowseSearch("thirsty").meaningMatch("to be thirsty"))
    }

    /** A page pasted by mistake is one long query, and each of its spellings would have to be worked out. */
    @Test
    fun aPastedPageIsSearchedForOnlyAsItIs() {
        val page = "le chien d'un ami/une amie, week-end color ".repeat(200)
        val search = BrowseSearch(page)
        assertEquals(emptySet(), search.phrases)
        assertFalse(search.matches("chien | dog"))
        assertTrue(search.matches("x | " + BrowseSearch.normalize(page, strictAccents = false)))
    }

    @Test
    fun anEnglishPluralFindsItsSingular() {
        val loup = "loup | louve | wolf"
        assertTrue(BrowseSearch("wolves").matches(loup))
        assertTrue(BrowseSearch("Wolves", strictAccents = true).matches(loup))
        assertEquals(2, BrowseSearch("wolves").rank(loup))
        assertTrue(BrowseSearch("cherries").matches("cerise | (fruit) cherry"))
        assertTrue(BrowseSearch("houses").matches("maison | house, home | bicoque"))
        assertTrue(BrowseSearch("boxes").matches("boite | box, tin"))
        assertTrue(BrowseSearch("colors").matches("couleur | colour"))
        assertTrue(BrowseSearch("mothers-in-law").matches("belle-mere | mother-in-law | stepmother"))
        // Only the whole of a meaning, and never the French.
        assertFalse(BrowseSearch("men").matches("mandat | mandate, term of office"))
        assertFalse(BrowseSearch("wolves").matches("louche | wolfish"))
        assertFalse(BrowseSearch("chats").matches("chat | cat"))
        assertFalse(BrowseSearch("ours").matches("notre | our"))
        assertFalse(BrowseSearch("thés").matches("le | the"))
    }

    @Test
    fun twoFormsLookedUpTogetherFindTheirWord() {
        val glissant = "glissant | glissante | slippery"
        assertEquals(0, BrowseSearch("glissant / glissante").rank(glissant))
        assertTrue(BrowseSearch("glissant/glissante").matches(glissant))
        assertTrue(BrowseSearch("un auteur / une autrice (auteure)").matches("auteur | autrice | author"))
        assertFalse(BrowseSearch("glissant / glissante").matches("sol | (sol glissant) floor"))
    }

    @Test
    fun aWordTheReformRespellsIsFoundEitherWay() {
        assertEquals(0, BrowseSearch("ognon").rank("oignon | onion"))
        assertTrue(BrowseSearch("un nénufar").matches("nenuphar | water lily"))
        assertTrue(BrowseSearch("assoir").matches("s'asseoir | to sit down"))
        assertTrue(BrowseSearch("véto").matches("veto | veto"))
        assertFalse(BrowseSearch("grandmere").matches("grand-mere | grandmother"))
    }

    /** The decks write British English, where "practice" and "check" are other words as well. */
    @Test
    fun americanSpellingsThatAreOtherWordsTooAreFound() {
        assertEquals(1, BrowseSearch("to practice").rank("pratiquer | to practise"))
        assertEquals(1, BrowseSearch("practice").rank("pratiquer | to practise"))
        assertEquals(1, BrowseSearch("check").rank("cheque | cheque"))
        assertEquals(1, BrowseSearch("check").rank("verifier | to check, to verify"))
        assertEquals(1, BrowseSearch("meter").rank("metre | metre"))
        assertEquals(1, BrowseSearch("story").rank("histoire | story, history"))
        assertTrue(BrowseSearch("tire").matches("pneu | tyre"))
        assertFalse(BrowseSearch("tiré").matches("pneu | tyre"))
    }

    @Test
    fun aPhraseIsFoundAsItIsSaid() {
        assertEquals(0, BrowseSearch("casser les pieds à quelqu'un").rank("casser les pieds a qqn | to annoy someone"))
        assertTrue(BrowseSearch("penser à quelque chose").matches("penser a qqch | to think of something"))
        for (typed in listOf("ne jamais", "ne... jamais", "ne… jamais")) assertEquals(0, BrowseSearch(typed).rank("ne… jamais | never"), typed)
    }

    @Test
    fun aPhraseHasTheNamesItIsTypedWith() {
        fun same(typed: String, term: String) = BrowseSearch(typed).phrases.any { it in BrowseSearch.names(term) }
        for ((typed, term) in listOf(
            "poser un lapin" to "poser un lapin (à qqn)",
            "casser la tête" to "se casser la tête",
            "me casser la tête" to "se casser la tête",
            "se poser un lapin" to "poser un lapin (à qqn)",
            "le coup de bol" to "un coup de bol",
            "rouler quelqu'un dans la farine" to "rouler (qqn) dans la farine",
            "rouler dans la farine" to "rouler (qqn) dans la farine",
            "chanter la pomme" to "chanter la pomme (à qqn)",
            "faire semblant" to "faire semblant (de + infinitif)",
            "s’il te plaît" to "s'il vous plaît / s'il te plaît",
            "me régaler" to "se régaler",
        )) assertTrue(same(typed, term), "$typed: $term")
        // One word has its own rules: « régaler » is a card of its own, and « carte » isn't only « la carte / le menu ».
        assertFalse(same("régaler", "se régaler"))
        assertFalse(same("la carte", "la carte / le menu"))
        assertFalse(same("poser", "poser un lapin (à qqn)"))
    }

    @Test
    fun aMeaningWithABracketIsReadWithItAndWithout() {
        val hand = "to give (someone) a hand, to help (out)"
        assertEquals(listOf("to give someone a hand", "to help out"), BrowseSearch.phraseMeanings(hand).whole)
        assertEquals(listOf("to give a hand", "to help"), BrowseSearch.phraseMeanings(hand).shortened)
        assertEquals(listOf("to run for office, or not"), BrowseSearch.phraseMeanings("to run (for office, or not); to fly").whole)
        // One word is found in the search text as it is.
        assertEquals(listOf("to run"), BrowseSearch.phraseMeanings("to run (for office, or not); help (out)").shortened)
        assertEquals(emptyList(), BrowseSearch.phraseMeanings("to help").whole)
    }

    /** What a construction takes isn't its name: « nom » is not « tenir à + infinitif / nom ». */
    @Test
    fun aConstructionIsTheWordsBeforeItsPlus() {
        val hold = "tenir a + infinitif / nom | to insist on"
        assertEquals(0, BrowseSearch("tenir à").rank(hold))
        assertTrue(BrowseSearch("nom").rank(hold) > 0)
        assertEquals(0, BrowseSearch("à ta place, je").rank("a ta place, je + conditionnel | if i were you"))
        val realise = "se rendre compte de / que | to realise"
        assertEquals(0, BrowseSearch("se rendre compte de").rank(realise))
        assertTrue(BrowseSearch("que").rank(realise) > 0)
        assertEquals(0, BrowseSearch("vous").rank("tu / vous | you"))
    }

    @Test
    fun bracketsAndAccentsDoNotChangeWhereATermSorts() {
        assertEquals("ne pas pour autant", BrowseSearch.sortKey("(ne…) pas pour autant"))
        assertEquals("a coup sur", BrowseSearch.sortKey("à coup sûr"))
        val sorted = listOf("(ne…) pas pour autant", "nager", "abeille", "neige").sortedBy { BrowseSearch.sortKey(it) }
        assertEquals(listOf("abeille", "nager", "(ne…) pas pour autant", "neige"), sorted)
    }

    // Search texts as SearchTexts.of writes them: term, feminine, meanings, variants,
    // synonyms and tags, each without accents or capitals.
    private val pate = "pate | (les pates) pasta, noodles | dough, pastry, batter | paste"
    private val pastis = "pastis | pastis (aniseed drink) | (regional, informal) mess | jaune | pastaga | imbroglio"
    private val nouille = "nouille | noodle (string or strip of pasta)"

    @Test
    fun aMeaningAmongOthersInAFieldIsAWholeMatch() {
        val search = BrowseSearch("pasta")
        assertEquals(1, search.rank(pate))
        assertEquals(4, search.rank(pastis))
        assertEquals(5, search.rank(nouille))
        assertEquals(listOf(pate, pastis, nouille), listOf(nouille, pastis, pate).sortedBy { search.rank(it) })
        assertEquals(1, BrowseSearch("Noodles").rank(pate))
        assertEquals(1, BrowseSearch("cat").rank("chat | cat (feline) | cat, tom, tomcat"))
        assertEquals(1, BrowseSearch("book").rank("livre | (le) book"))
    }

    @Test
    fun aVerbIsFoundWithoutTo() {
        val courir = "courir | to run | to hurry; to rush"
        assertEquals(1, BrowseSearch("run").rank(courir))
        assertEquals(1, BrowseSearch("to run").rank(courir))
        assertEquals(1, BrowseSearch("ocean").rank("mer | sea | the ocean"))
        assertEquals(4, BrowseSearch("runn").rank("courir | to runner"))
    }

    /** Without accents « à sec » reads "a sec": read without "a", it is no meaning "sec". */
    @Test
    fun aFrenchPhraseWithAIsNotAnEnglishMeaningWithA() {
        val fauche = "fauche | broke, skint | a sec | sans le sou"
        assertEquals(1, BrowseSearch("sec").rank(fauche))
        assertEquals(5, BrowseSearch("sec").rank(fauche, leadA = false))
        assertEquals(1, BrowseSearch("cat").rank("chat | a cat"))
        assertEquals(1, BrowseSearch("ocean").rank("mer | sea | the ocean", leadA = false))
    }

    @Test
    fun aWordStartingWithTheQueryComesAfterAWholeMeaning() {
        val seance = "seance | session"
        val mer = "mer | sea (large body of water) | the ocean"
        assertEquals(3, BrowseSearch("sea").rank("seance | session"))
        assertEquals(listOf(mer, seance), listOf(seance, mer).sortedBy { BrowseSearch("sea").rank(it) })
    }

    @Test
    fun theTermIsNotSplitAtACommaButIsFreedOfItsBrackets() {
        assertEquals(3, BrowseSearch("l'addition").rank("l'addition, s'il vous plait | the bill, please"))
        assertEquals(0, BrowseSearch("avoir la flemme").rank("avoir la flemme (de + infinitif) | can't be bothered"))
        assertEquals(0, BrowseSearch("je t'en prie").rank("je vous en prie / je t'en prie | you're welcome"))
    }

    @Test
    fun aMatchInsideAWordComesLast() {
        assertEquals(5, BrowseSearch("pasta").rank("penne | penne (pasta)"))
        assertEquals(6, BrowseSearch("asta").rank(pate))
    }

    @Test
    fun theFirstMeaningAsWrittenComesBeforeTheVerb() {
        assertEquals(0, BrowseSearch("cough").meaningMatch("cough"))
        assertEquals(1, BrowseSearch("cough").meaningMatch("to cough"))
        assertEquals(0, BrowseSearch("pasta").meaningMatch("(les pâtes) pasta, noodles"))
        assertEquals(0, BrowseSearch("color").meaningMatch("colour"))
        assertEquals(2, BrowseSearch("paste").meaningMatch("(les pâtes) pasta, noodles"))
    }

    @Test
    fun accentsAsTypedPickTheWordAmongThoseSpelledAlike() {
        assertTrue(BrowseSearch("pâté").isExactly("pâté"))
        assertFalse(BrowseSearch("pâté").isExactly("pâte"))
        assertTrue(BrowseSearch("PÂTE").isExactly("pâte"))
        assertTrue(BrowseSearch("la côte").isExactly("côte"))
        assertTrue(BrowseSearch("je vous en prie").isExactly("je vous en prie / je t’en prie"))
        assertFalse(BrowseSearch("pate").isExactly("pâte"))
        // Without accents, every spelling still matches and ranks the same.
        assertEquals(0, BrowseSearch("pate").rank("pate | paste"))
    }

    @Test
    fun aWordListedOnlyWhenSearchedInFullIsNotFoundByOneOfItsListedMeanings() {
        assertTrue(BrowseSearch("pate").isWhole(pate))
        assertTrue(BrowseSearch("paste").isWhole(pate))
        assertFalse(BrowseSearch("pasta").isWhole(pate))
        assertFalse(BrowseSearch("past").isWhole(pate))
    }

    @Test
    fun strictAccentsFindAWordOnlyWithTheAccentsTyped() {
        val pate = BrowseSearch.normalize("pâte | (les pâtes) pasta, noodles", strictAccents = true)
        val pateCharcuterie = BrowseSearch.normalize("pâté | pâté", strictAccents = true)
        assertEquals("pâte | (les pâtes) pasta, noodles", pate)
        assertTrue(BrowseSearch("Pâte", strictAccents = true).matches(pate))
        assertFalse(BrowseSearch("pâte", strictAccents = true).matches(pateCharcuterie))
        assertFalse(BrowseSearch("pate", strictAccents = true).matches(pate))
        assertTrue(BrowseSearch("pasta", strictAccents = true).matches(pate))
        assertEquals(1, BrowseSearch("pasta", strictAccents = true).rank(pate))
        assertTrue(BrowseSearch("été", strictAccents = true).matchesText("Été"))
        assertFalse(BrowseSearch("ete", strictAccents = true).matchesText("été"))
        // œ is how « oe » is typed on most keyboards, not an accent.
        assertTrue(BrowseSearch("oeuf", strictAccents = true).matches(BrowseSearch.normalize("œuf | egg", strictAccents = true)))
    }

    @Test
    fun strictAccentsStillFindTheSpellingOfThe1990Reform() {
        val boite = BrowseSearch.normalize("boîte | box", strictAccents = true)
        assertTrue(BrowseSearch("boite", strictAccents = true).matches(boite))
        assertTrue(BrowseSearch("boîte", strictAccents = true).matches(boite))
    }

    @Test
    fun aQueryTypedOrPastedAnyWayFindsTheWord() {
        val ecole = "ecole | school"
        for (q in listOf("l'école", "l’école", "lʼécole", "l' école", "l’ école", "e\u0301cole", "école\u200B", "\u00A0école")) {
            assertTrue(BrowseSearch(q).matches(ecole), "for « $q »")
            assertTrue(BrowseSearch(q).rank(ecole) <= 1, "rank for « $q »")
        }
        // With strict accents the search texts keep theirs (SearchTexts.accentedOf).
        val accented = "école | school"
        for (q in listOf("e\u0301cole", "l' école", "lʼe\u0301cole")) assertTrue(BrowseSearch(q, strictAccents = true).matches(accented), "strict, for « $q »")
        assertFalse(BrowseSearch("ecole", strictAccents = true).matches(accented))
        assertTrue(BrowseSearch("aujourd' hui").matches("aujourd'hui | today"))
        assertTrue(BrowseSearch("peut\u2011être").matches("peut-etre | maybe, perhaps"))
    }
}
