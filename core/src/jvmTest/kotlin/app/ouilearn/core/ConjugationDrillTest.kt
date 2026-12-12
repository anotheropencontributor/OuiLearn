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

import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationQuestion
import app.ouilearn.core.conjugation.ConjugationResult
import app.ouilearn.core.conjugation.ConjugationSession
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.SessionQuestion
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.deck.DeckParser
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
