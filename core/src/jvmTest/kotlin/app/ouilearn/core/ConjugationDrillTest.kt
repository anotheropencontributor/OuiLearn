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

import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationQuestion
import app.ouilearn.core.conjugation.ConjugationResult
import app.ouilearn.core.conjugation.ConjugationSession
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.SessionQuestion
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ConjugationDrillTest {

    private fun question(infinitive: String, gloss: String, tense: VerbTense, person: Int, inEnglish: Boolean = false): ConjugationQuestion {
        val line = FrenchConjugator.conjugate(infinitive)!!.tenses.getValue(tense)[person]
        val english = app.ouilearn.core.text.EnglishVerbGloss.translate(gloss, tense, person, impersonal = false)!!
        return ConjugationQuestion("v", infinitive, gloss, tense, person, line.pronoun, line.spoken, english, inEnglish)
    }

    private fun check(q: ConjugationQuestion, typed: String) = ConjugationDrill.check(q, typed)

    @Test
    fun frenchAnswersWithOrWithoutTheSubject() {
        val q = question("aller", "to go", VerbTense.Present, 0)
        assertEquals(ConjugationResult.Correct, check(q, "je vais"))
        assertEquals(ConjugationResult.Correct, check(q, "vais"))
        assertEquals(ConjugationResult.Correct, check(q, "Je vais."))
        assertEquals(ConjugationResult.Wrong, check(q, "je va"))
        assertEquals(ConjugationResult.Wrong, check(q, ""))
    }

    @Test
    fun endingsAreNotForgivenAsTypos() {
        val q = question("parler", "to speak", VerbTense.Present, 1)
        assertEquals(ConjugationResult.Correct, check(q, "tu parles"))
        assertEquals(ConjugationResult.Wrong, check(q, "tu parle"))
    }

    @Test
    fun accentsSlipUnlessStrict() {
        val q = question("être", "to be", VerbTense.Imparfait, 0)
        assertEquals("j’étais", q.french)
        assertEquals(ConjugationResult.AccentSlip, check(q, "j'etais"))
        assertEquals(ConjugationResult.Correct, check(q, "j'étais"))
        assertEquals(ConjugationResult.Wrong, ConjugationDrill.check(q, "j'etais", strictAccents = true))
    }

    @Test
    fun reformSpellingsCountWithStrictAccents() {
        val q = question("connaître", "to know", VerbTense.Present, 2)
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(q, "il connait", strictAccents = true))
        val cede = question("céder", "to give way", VerbTense.FuturSimple, 0)
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(cede, "je cèderai", strictAccents = true))
        val label = question("étiqueter", "to label", VerbTense.Present, 2)
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(label, "il étiquette", strictAccents = true))
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(label, "il étiquète", strictAccents = true))
        val stream = question("ruisseler", "to stream", VerbTense.FuturSimple, 2)
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(stream, "il ruissèlera", strictAccents = true))
        val call = question("appeler", "to call", VerbTense.Present, 0)
        assertEquals(ConjugationResult.Wrong, ConjugationDrill.check(call, "j'appèle", strictAccents = true))
        val sit = question("asseoir", "to seat", VerbTense.FuturProche, 0)
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(sit, sit.french.replace("asseoir", "assoir"), strictAccents = true))
    }

    @Test
    fun thePasseSimpleKeepsItsCircumflexUnderTheReform() {
        for ((verb, gloss, person, typed) in listOf(
            listOf("venir", "to come", 3, "nous vinmes"),
            listOf("tenir", "to hold", 4, "vous tintes"),
            listOf("dire", "to say", 3, "nous dimes"),
        )) {
            val q = question(verb as String, gloss as String, VerbTense.PasseSimple, person as Int)
            assertEquals(ConjugationResult.Wrong, ConjugationDrill.check(q, typed as String, strictAccents = true), typed)
            assertEquals(ConjugationResult.AccentSlip, ConjugationDrill.check(q, typed, strictAccents = false), typed)
        }
    }

    @Test
    fun elisionAndElleForIl() {
        val q = question("aimer", "to love", VerbTense.Present, 0)
        assertEquals(ConjugationResult.Correct, check(q, "j’aime"))
        assertEquals(ConjugationResult.Correct, check(q, "j'aime"))
        val il = question("aimer", "to love", VerbTense.Present, 2)
        assertEquals(ConjugationResult.Correct, check(il, "elle aime"))
        assertEquals(ConjugationResult.Correct, check(il, "on aime"))
        val ils = question("finir", "to finish", VerbTense.Present, 5)
        assertEquals(ConjugationResult.Correct, check(ils, "elles finissent"))
    }

    @Test
    fun etreParticiplesAgreeWithTheSubject() {
        val je = question("aller", "to go", VerbTense.PasseCompose, 0)
        assertEquals(ConjugationResult.Correct, check(je, "je suis allé"))
        assertEquals(ConjugationResult.Correct, check(je, "je suis allée"))
        assertEquals(ConjugationResult.Wrong, check(je, "je suis allés"))
        val il = question("aller", "to go", VerbTense.PasseCompose, 2)
        assertEquals(ConjugationResult.Correct, check(il, "il est allé"))
        assertEquals(ConjugationResult.Correct, check(il, "elle est allée"))
        assertEquals(ConjugationResult.Wrong, check(il, "il est allée"))
        assertEquals(ConjugationResult.Wrong, check(il, "elle est allé"))
        val vous = question("partir", "to leave", VerbTense.PlusQueParfait, 4)
        listOf("parti", "partie", "partis", "parties").forEach {
            assertEquals(ConjugationResult.Correct, check(vous, "vous étiez $it"), it)
        }
        val ils = question("arriver", "to arrive", VerbTense.FuturAnterieur, 5)
        assertEquals(ConjugationResult.Correct, check(ils, "ils seront arrivés"))
        assertEquals(ConjugationResult.Correct, check(ils, "elles seront arrivées"))
        assertEquals(ConjugationResult.Wrong, check(ils, "ils seront arrivées"))
    }

    @Test
    fun avoirParticiplesDoNotAgree() {
        val q = question("manger", "to eat", VerbTense.PasseCompose, 3)
        assertEquals(ConjugationResult.Correct, check(q, "nous avons mangé"))
        assertEquals(ConjugationResult.Wrong, check(q, "nous avons mangés"))
    }

    @Test
    fun subjunctiveTakesQue() {
        val q = question("faire", "to do", VerbTense.Subjonctif, 2)
        assertEquals(ConjugationResult.Correct, check(q, "qu’il fasse"))
        assertEquals(ConjugationResult.Correct, check(q, "qu'elle fasse"))
        assertEquals(ConjugationResult.Correct, check(q, "fasse"))
        val je = question("avoir", "to have", VerbTense.Subjonctif, 0)
        assertEquals(ConjugationResult.Correct, check(je, "que j'aie"))
    }

    @Test
    fun imperativeHasNoSubject() {
        val q = question("venir", "to come", VerbTense.Imperatif, 2)
        assertEquals(ConjugationResult.Correct, check(q, "venez"))
        assertEquals(ConjugationResult.Wrong, check(q, "viens"))
    }

    @Test
    fun englishAnswersTakeAnySubjectAndChoice() {
        val q = question("aller", "to go", VerbTense.PasseCompose, 2, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(q, "he went"))
        assertEquals(ConjugationResult.Correct, check(q, "She has gone"))
        assertEquals(ConjugationResult.Correct, check(q, "she's gone"))
        assertEquals(ConjugationResult.Correct, check(q, "went"))
        assertEquals(ConjugationResult.Wrong, check(q, "he goes"))
        val future = question("aller", "to go", VerbTense.FuturProche, 0, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(future, "I'm going to go"))
        val would = question("parler", "to speak", VerbTense.Conditionnel, 3, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(would, "we'd speak"))
        val subj = question("parler", "to speak", VerbTense.Subjonctif, 4, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(subj, "that you speak"))
        assertEquals(ConjugationResult.Correct, check(subj, "you speak"))
        val imp = question("parler", "to speak", VerbTense.Imperatif, 1, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(imp, "let's speak!"))
        assertEquals(ConjugationResult.Correct, check(imp, "let us speak"))
    }

    @Test
    fun drillAsksOnlyTheChosenTensesAndSkipsVerbsItCannotDo() {
        val verbs = listOf(
            ConjugationVerb("a", "parler", "to speak"),
            ConjugationVerb("b", "faillir + infinitif", "to almost do"),
            ConjugationVerb("c", "finir", "to finish"),
        )
        val drill = ConjugationDrill(verbs, setOf(VerbTense.Imparfait), ConjugationMode.Conjugate)
        val random = Random(1)
        repeat(50) {
            val q = assertNotNull(drill.next(random))
            assertEquals(VerbTense.Imparfait, q.tense)
            assertTrue(q.verbId in setOf("a", "c"))
            assertFalse(q.answerInEnglish)
            assertEquals(ConjugationResult.Correct, ConjugationDrill.check(q, q.french))
        }
    }

    @Test
    fun translationDirection() {
        val verbs = listOf(ConjugationVerb("a", "parler", "to speak"))
        val toFrench = ConjugationDrill(verbs, emptySet(), ConjugationMode.Translate, TranslationDirection.ToFrench)
        val toEnglish = ConjugationDrill(verbs, emptySet(), ConjugationMode.Translate, TranslationDirection.ToEnglish)
        val random = Random(2)
        repeat(20) {
            assertFalse(toFrench.next(random)!!.answerInEnglish)
            val q = toEnglish.next(random)!!
            assertTrue(q.answerInEnglish)
            assertTrue(q.tense in ConjugationDrill.DEFAULT_TENSES)
        }
    }

    @Test
    fun defaultTensesFollowTheLevel() {
        for (level in Level.entries) {
            val tenses = ConjugationDrill.defaultTenses(level)
            assertTrue(tenses.isNotEmpty(), "$level has no tenses")
            // Every default can make questions: the drill falls back to DEFAULT_TENSES only when given none.
            val drill = ConjugationDrill(listOf(ConjugationVerb("a", "parler", "to speak")), tenses, ConjugationMode.Conjugate)
            repeat(10) { assertTrue(drill.next(Random(it))!!.tense in tenses) }
        }
        assertTrue(VerbTense.Present in ConjugationDrill.defaultTenses(Level.A1))
        assertFalse(VerbTense.Present in ConjugationDrill.defaultTenses(Level.B2))
        assertTrue(VerbTense.PasseSimple in ConjugationDrill.defaultTenses(Level.C1))
    }

    @Test
    fun missedQuestionsComeBackOnce() {
        val verbs = (1..30).map { ConjugationVerb("v$it", "parler", "to speak") }
        val session = ConjugationSession(ConjugationDrill(verbs, setOf(VerbTense.Present), ConjugationMode.Conjugate), Random(3))
        val missed = session.next()!!
        assertTrue(missed.firstTry)
        session.record(missed, correct = false)
        val seen = mutableListOf<SessionQuestion>()
        repeat(5) {
            val q = session.next()!!
            seen += q
            session.record(q, correct = true)
        }
        val again = seen.filter { it.question == missed.question }
        assertEquals(1, again.size)
        assertFalse(again.single().firstTry)
        assertEquals(3, seen.indexOf(again.single()), "after three other questions")
        assertEquals(6, session.answered)
        assertEquals(4, session.right)
    }

    @Test
    fun anOverruledMissCountsAndDoesNotComeBack() {
        val verbs = (1..30).map { ConjugationVerb("v$it", "parler", "to speak") }
        val session = ConjugationSession(ConjugationDrill(verbs, setOf(VerbTense.Present), ConjugationMode.Conjugate), Random(5))
        val missed = session.next()!!
        session.record(missed, correct = false)
        session.overrule(missed)
        assertEquals(1, session.right)
        repeat(6) {
            val q = session.next()!!
            assertTrue(q.firstTry)
            session.record(q, correct = true)
        }
    }

    @Test
    fun commonVerbsFirstAsksATopVerbOneTimeInFive() {
        val levels = List(50) { Level.A1 } + List(50) { Level.B1 } + List(100) { Level.C1 }
        val verbs = levels.mapIndexed { i, level -> ConjugationVerb("v$i", "parler", "to speak", level) }
        val drill = ConjugationDrill(verbs, setOf(VerbTense.Present), ConjugationMode.Conjugate, commonVerbsFirst = true)
        val random = Random(6)
        repeat(200) { i ->
            val index = drill.next(random)!!.verbId.removePrefix("v").toInt()
            if (i % ConjugationDrill.COMMON_EVERY == 0) assertTrue(index < ConjugationDrill.COMMON_TOP, "question $i: v$index")
            else assertTrue(levels[index] <= Level.B1, "question $i: v$index")
        }
        val off = ConjugationDrill(verbs, setOf(VerbTense.Present), ConjugationMode.Conjugate)
        val asked = (1..400).map { off.next(random)!!.verbId.removePrefix("v").toInt() }
        assertTrue(asked.any { levels[it] == Level.C1 }, "without it, any verb can come up")
    }

    @Test
    fun britishAndAmericanPastFormsAreBothAccepted() {
        val q = question("brûler", "to burn", VerbTense.PasseCompose, 0, inEnglish = true)
        assertEquals("I burned / have burned", q.english)
        assertEquals(ConjugationResult.Correct, check(q, "I burned"))
        assertEquals(ConjugationResult.Correct, check(q, "I burnt"))
        assertEquals(ConjugationResult.Correct, check(q, "I have burnt"))
    }

    /** Every verb in the bundled decks that the drill can ask about gives a question it accepts. */
    @Test
    fun aMeaningThatBelongsToAnotherVerbIsSkipped() {
        assertEquals("to dispatch", ConjugationVerb.glossFor(listOf("to hurry (se dépêcher)", "to dispatch")))
        assertEquals("to untangle", ConjugationVerb.glossFor(listOf("to manage, to get by (s’en sortir)", "to untangle")))
        assertEquals(null, ConjugationVerb.glossFor(listOf("to be sorry (être navré)")))
        assertEquals("to give up (renoncer à)", ConjugationVerb.glossFor(listOf("to give up (renoncer à)")))
    }

    @Test
    fun everyBundledVerbAcceptsItsOwnAnswer() {
        val dir = File("../app/src/main/assets/deck")
        val verbs = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(dir, name).readText()).entries.filter { it.pos == "verbe" }
        }.mapNotNull { e -> ConjugationVerb.glossFor(e.en)?.let { ConjugationVerb(e.id, e.term, it) } }
        val drill = ConjugationDrill(verbs, VerbTense.entries.toSet(), ConjugationMode.Translate, TranslationDirection.Both)
        val random = Random(4)
        repeat(3000) {
            val q = drill.next(random) ?: return@repeat
            val answer = if (q.answerInEnglish) ConjugationDrill.englishAnswers(q).last() else q.french
            val result = ConjugationDrill.check(q, answer)
            assertEquals(ConjugationResult.Correct, result, "${q.infinitive} ${q.tense} ${q.person}: $answer")
        }
    }
}
