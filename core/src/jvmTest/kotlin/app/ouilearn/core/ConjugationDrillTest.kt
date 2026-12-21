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
import app.ouilearn.core.conjugation.ConjugationSlip
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.SessionQuestion
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbAuxiliary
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
    fun theImparfaitDuSubjonctifIsAskedOnlyWhenTicked() {
        val q = question("parler", "to speak", VerbTense.SubjonctifImparfait, 2)
        assertEquals(ConjugationResult.Correct, check(q, "qu'il parlât"))
        assertEquals(ConjugationResult.Correct, check(q, "parlât"))
        assertEquals(ConjugationResult.Wrong, check(q, "qu'il parla"))
        assertEquals(ConjugationSlip.OtherTense(VerbTense.PasseSimple), ConjugationDrill.diagnose(q, "il parla"))
        assertEquals(ConjugationResult.Correct, check(question("venir", "to come", VerbTense.SubjonctifImparfait, 5), "qu'ils vinssent"))
        val literary = setOf(VerbTense.PasseAnterieur, VerbTense.SubjonctifImparfait, VerbTense.SubjonctifPlusQueParfait)
        Level.entries.forEach { level -> assertTrue(ConjugationDrill.defaultTenses(level).none { it in literary }, "$level") }
    }

    @Test
    fun theLiteraryCompoundTensesAgreeAndTellTheAuxiliaryApart() {
        val q = question("partir", "to leave", VerbTense.PasseAnterieur, 2)
        assertEquals(ConjugationResult.Correct, check(q, "il fut parti"))
        assertEquals(ConjugationResult.Correct, check(q, "elle fut partie"))
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Etre), ConjugationDrill.diagnose(q, "il eut parti"))
        val subj = question("parler", "to speak", VerbTense.SubjonctifPlusQueParfait, 2)
        assertEquals(ConjugationResult.Correct, check(subj, "qu'il eût parlé"))
        assertEquals(ConjugationResult.Correct, check(subj, "eût parlé"))
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Avoir), ConjugationDrill.diagnose(subj, "qu'il fût parlé"))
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
        // The card for a reflexive verb names itself.
        assertEquals("(se cabrer) to rear up", ConjugationVerb.glossFor(listOf("(se cabrer) to rear up"), "se cabrer"))
        assertEquals(null, ConjugationVerb.glossFor(listOf("(être navré) to be sorry"), "se navrer"))
        // What the participle or a set phrase means is not the verb's meaning: « je doue » is not "I gifted".
        assertEquals(null, ConjugationVerb.glossFor(listOf("(doué) gifted, talented", "(doué de) endowed with"), "douer"))
        assertEquals("to tare (weigh)", ConjugationVerb.glossFor(listOf("(informal, taré) crazy, nuts", "to tare (weigh)"), "tarer"))
        assertEquals("can, to be able to", ConjugationVerb.glossFor(listOf("can, to be able to"), "pouvoir"))
        assertEquals("not to know, to be unaware of", ConjugationVerb.glossFor(listOf("not to know, to be unaware of"), "ignorer"))
    }

    @Test
    fun everyBundledVerbAcceptsItsOwnAnswer() {
        val dir = File("../app/src/main/assets/deck")
        val verbs = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(dir, name).readText()).entries.filter { it.pos == "verbe" }
        }.mapNotNull { e -> ConjugationVerb.glossFor(e.en, e.term)?.let { ConjugationVerb(e.id, e.term, it) } }
        val drill = ConjugationDrill(verbs, VerbTense.entries.toSet(), ConjugationMode.Translate, TranslationDirection.Both)
        val random = Random(4)
        repeat(3000) {
            val q = drill.next(random) ?: return@repeat
            val answer = if (q.answerInEnglish) ConjugationDrill.englishAnswers(q).last() else q.french
            val result = ConjugationDrill.check(q, answer)
            assertEquals(ConjugationResult.Correct, result, "${q.infinitive} ${q.tense} ${q.person}: $answer")
        }
    }

    @Test
    fun otherCorrectFormsAreRight() {
        // Verbs in -ayer keep the y or change it to i.
        val payer = question("payer", "to pay", VerbTense.Present, 0)
        assertEquals(ConjugationResult.Correct, check(payer, "je paie"))
        assertEquals(ConjugationResult.Correct, check(payer, "je paye"))
        assertEquals(ConjugationResult.Correct, check(question("payer", "to pay", VerbTense.FuturSimple, 0), "je payerai"))
        assertEquals(ConjugationResult.Correct, check(question("essayer", "to try", VerbTense.Present, 2), "elle essaye"))
        assertEquals(ConjugationResult.Wrong, check(question("payer", "to pay", VerbTense.Present, 3), "nous paions"))
        // « asseoir » has two conjugations.
        assertEquals(ConjugationResult.Correct, check(question("asseoir", "to seat", VerbTense.Present, 0), "j'assois"))
        assertEquals(ConjugationResult.Correct, check(question("asseoir", "to seat", VerbTense.Present, 0), "j'assieds"))
        assertEquals(ConjugationResult.Correct, check(question("asseoir", "to seat", VerbTense.Present, 3), "nous assoyons"))
        assertEquals(ConjugationResult.Correct, check(question("asseoir", "to seat", VerbTense.FuturSimple, 0), "j'assoirai"))
        assertEquals(ConjugationResult.Correct, check(question("asseoir", "to seat", VerbTense.Subjonctif, 0), "que j'assoie"))
        assertEquals(ConjugationResult.Correct, check(question("pouvoir", "can", VerbTense.Present, 0), "je puis"))
        // The drill asks these in their sense of movement, where avoir is wrong.
        val monter = question("monter", "to go up", VerbTense.PasseCompose, 0)
        assertEquals(ConjugationResult.Correct, check(monter, "je suis monté"))
        assertEquals(ConjugationResult.Wrong, check(monter, "j'ai monté"))
        assertEquals(ConjugationResult.Wrong, check(question("sortir", "to go out", VerbTense.PasseCompose, 2), "elle a sorti"))
        assertEquals(ConjugationResult.Wrong, check(question("aller", "to go", VerbTense.PasseCompose, 0), "j'ai allé"))
        assertEquals(ConjugationResult.Wrong, check(question("manger", "to eat", VerbTense.PasseCompose, 0), "je suis mangé"))

        assertTrue(ConjugationDrill.isOtherForm(payer, "je paye"))
        assertFalse(ConjugationDrill.isOtherForm(monter, "j'ai monté"))
        assertFalse(ConjugationDrill.isOtherForm(payer, "je paie"))
        assertFalse(ConjugationDrill.isOtherForm(payer, "paie"))
        assertFalse(ConjugationDrill.isOtherForm(monter, "je suis montée"))
        assertFalse(ConjugationDrill.isOtherForm(payer, "je payes"))
    }

    @Test
    fun englishTakesTheOtherWaysToSayATense() {
        val imparfait = question("manger", "to eat", VerbTense.Imparfait, 0, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(imparfait, "I used to eat"))
        assertEquals(ConjugationResult.Correct, check(imparfait, "I was eating"))
        assertEquals(ConjugationResult.Correct, check(imparfait, "I ate"))
        assertEquals(ConjugationResult.Wrong, check(imparfait, "I have eaten"))
        assertEquals(ConjugationResult.Correct, check(question("savoir", "to know", VerbTense.Imparfait, 0, inEnglish = true), "I knew"))
        assertEquals(ConjugationResult.Correct, check(question("être", "to be", VerbTense.Imparfait, 2, inEnglish = true), "she was"))
        val present = question("manger", "to eat", VerbTense.Present, 0, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(present, "I eat"))
        assertEquals(ConjugationResult.Correct, check(present, "I'm eating"))
        assertEquals(ConjugationResult.Correct, check(question("voyager", "to travel", VerbTense.Present, 5, inEnglish = true), "they are traveling"))
        assertEquals(ConjugationResult.Correct, check(question("mourir", "to die", VerbTense.Present, 2, inEnglish = true), "he is dying"))
        val recent = question("manger", "to eat", VerbTense.PasseRecent, 0, inEnglish = true)
        assertEquals("I have just eaten", recent.english)
        assertEquals(ConjugationResult.Correct, check(recent, "I've just eaten"))
        assertEquals(ConjugationResult.Correct, check(recent, "I just ate"))
        // The futur simple is not the futur proche.
        assertEquals(ConjugationResult.Wrong, check(question("manger", "to eat", VerbTense.FuturSimple, 0, inEnglish = true), "I am going to eat"))

        assertTrue(ConjugationDrill.isOtherForm(imparfait, "I was eating"))
        assertFalse(ConjugationDrill.isOtherForm(imparfait, "I used to eat"))
        assertFalse(ConjugationDrill.isOtherForm(imparfait, "used to eat"))
    }

    @Test
    fun aWrongAnswerIsToldApartWhereItCanBe() {
        fun slip(infinitive: String, tense: VerbTense, person: Int, typed: String) = ConjugationDrill.diagnose(question(infinitive, "to do", tense, person), typed)
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Etre), slip("aller", VerbTense.PasseCompose, 0, "j'ai allé"))
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Etre), slip("se lever", VerbTense.PasseCompose, 0, "je m'ai levé"))
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Avoir), slip("manger", VerbTense.PasseCompose, 0, "je suis mangé"))
        // Avoir is right for these with a direct object, and the feedback says so.
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Etre, withObject = true), slip("monter", VerbTense.PasseCompose, 0, "j'ai monté"))
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Etre, withObject = true), slip("sortir", VerbTense.PlusQueParfait, 5, "ils avaient sorti"))
        assertEquals(ConjugationSlip.OtherSubject(listOf("nous")), slip("manger", VerbTense.Present, 4, "mangeons"))
        assertEquals(ConjugationSlip.OtherSubject(listOf("je", "il / elle / on / iel")), slip("manger", VerbTense.Present, 1, "mange"))
        assertEquals(ConjugationSlip.OtherSubject(listOf("vous")), slip("manger", VerbTense.Subjonctif, 3, "que vous mangiez"))
        assertEquals(ConjugationSlip.OtherSubject(listOf("il / elle / on / iel")), slip("finir", VerbTense.Subjonctif, 5, "qu'il finisse"))
        assertEquals(ConjugationSlip.OtherTense(VerbTense.Conditionnel), slip("manger", VerbTense.FuturSimple, 0, "je mangerais"))
        assertEquals(ConjugationSlip.OtherTense(VerbTense.Imparfait), slip("finir", VerbTense.PasseCompose, 2, "il finissait"))
        // Nothing to say about a right answer, a missing accent or a form no tense has.
        assertEquals(null, slip("manger", VerbTense.Present, 0, "je mange"))
        assertEquals(null, slip("manger", VerbTense.PasseCompose, 0, "j'ai mange"))
        assertEquals(null, slip("manger", VerbTense.Present, 0, "je mangi"))
        assertEquals(null, ConjugationDrill.diagnose(question("manger", "to eat", VerbTense.Present, 0, inEnglish = true), "I eated"))
    }

    @Test
    fun renaitreIsNotAskedInTenseNobodyUses() {
        val drill = ConjugationDrill(listOf(ConjugationVerb("r", "renaître", "to be reborn")), VerbTense.entries.toSet(), ConjugationMode.Conjugate)
        val random = Random(5)
        val asked = (1..200).map { assertNotNull(drill.next(random)).tense }.toSet()
        assertTrue(VerbTense.Present in asked)
        assertTrue(asked.none { it in setOf(VerbTense.PasseCompose, VerbTense.PlusQueParfait, VerbTense.FuturAnterieur, VerbTense.ConditionnelPasse, VerbTense.SubjonctifPasse) }, "$asked")
    }

    @Test
    fun verbsOnlyUsedInTheThirdPersonAreAskedInItAlone() {
        val verbs = listOf("advenir", "résulter", "incomber", "urger").mapIndexed { n, v -> ConjugationVerb("v$n", v, "to happen") }
        val drill = ConjugationDrill(verbs, VerbTense.entries.toSet(), ConjugationMode.Conjugate)
        val random = Random(2)
        repeat(300) {
            val q = assertNotNull(drill.next(random))
            assertTrue(q.person == 2 || q.person == 5, "${q.infinitive} asked for ${q.subject}")
            assertTrue(q.tense != VerbTense.Imperatif, "${q.infinitive} has no imperative")
        }
    }

    @Test
    fun anElisionTypedAnyWayIsRight() {
        val q = question("aimer", "to love", VerbTense.Present, 0)
        for (typed in listOf("j'aime", "j’aime", "j‘aime", "jʼaime", "j' aime", "J’ aime", "j\u2019aime\u200B")) {
            assertEquals(ConjugationResult.Correct, check(q, typed), "for « $typed »")
        }
        val past = question("aimer", "to love", VerbTense.PasseCompose, 0)
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(past, "j'ai aime\u0301", strictAccents = true))
        assertEquals(ConjugationResult.Correct, check(question("aimer", "to love", VerbTense.Present, 3), "nous\u00A0aimons"))
        assertEquals(ConjugationResult.Correct, check(question("aimer", "to love", VerbTense.Present, 3), "nous\u2009aimons"))
    }

    @Test
    fun oeForTheLigatureIsNotAMissingAccent() {
        // As for typed answers in study: most keyboards have no « œ », so strict accents let « oe » pass with a note.
        val q = question("manœuvrer", "to manoeuvre", VerbTense.Present, 0)
        assertEquals(ConjugationResult.AccentSlip, check(q, "je manoeuvre"))
        assertEquals(ConjugationResult.AccentSlip, ConjugationDrill.check(q, "je manoeuvre", strictAccents = true))
        assertEquals(ConjugationResult.Wrong, ConjugationDrill.check(question("aimer", "to love", VerbTense.PasseCompose, 0), "j'ai aime", strictAccents = true))
    }

    @Test
    fun anAccentThatMakesAnotherWordIsWrong() {
        val must = question("devoir", "to have to", VerbTense.PasseCompose, 0)
        assertEquals(ConjugationResult.Wrong, check(must, "j'ai du"))
        assertEquals(ConjugationResult.Correct, check(must, "j'ai dû"))
    }
}
