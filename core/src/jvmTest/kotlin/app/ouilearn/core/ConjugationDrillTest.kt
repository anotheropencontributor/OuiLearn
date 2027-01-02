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
import app.ouilearn.core.conjugation.VerbMeanings
import app.ouilearn.core.conjugation.VerbSenses
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.OtherAuxiliary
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
        // « jeûne » keeps its circumflex, to stay apart from « jeune »; the forms nothing looks like lose it.
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(question("jeûner", "to fast", VerbTense.Present, 3), "nous jeunons", strictAccents = true))
        assertEquals(ConjugationResult.Wrong, ConjugationDrill.check(question("jeûner", "to fast", VerbTense.Present, 0), "je jeune"))
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(question("arguer", "to argue", VerbTense.Present, 3), "nous argüons", strictAccents = true))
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
    fun aParticipleAgreesOnlyWhereSeIsTheObject() {
        val coltiner = question("se coltiner", "to get stuck with", VerbTense.PasseCompose, 2)
        assertEquals(ConjugationResult.Correct, check(coltiner, "elle s'est coltiné"))
        assertEquals(ConjugationResult.Wrong, check(coltiner, "elle s'est coltinée"))
        val demander = question("se demander", "to wonder", VerbTense.PasseCompose, 5)
        assertEquals(ConjugationResult.Correct, check(demander, "elles se sont demandé"))
        assertEquals(ConjugationResult.Wrong, check(demander, "elles se sont demandées"))
        val mouvoir = question("se mouvoir", "to move", VerbTense.PasseCompose, 5)
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(mouvoir, "elles se sont mues", strictAccents = true))
        assertEquals(ConjugationResult.Correct, ConjugationDrill.check(mouvoir, "ils se sont mus", strictAccents = true))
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
        // As the drill itself shows it.
        assertEquals(ConjugationResult.Correct, check(subj, "(that) you speak"))
        val imp = question("parler", "to speak", VerbTense.Imperatif, 1, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(imp, "let's speak!"))
        assertEquals(ConjugationResult.Correct, check(imp, "let us speak"))
    }

    @Test
    fun aVerbWithAlmostInItsMeaningIsConjugatedAfterIt() {
        val almost = question("faillir", "to almost do something", VerbTense.PasseCompose, 0, inEnglish = true)
        for (right in listOf("I almost did something", "I have almost done something", "I nearly did something", "I've nearly done something")) {
            assertEquals(ConjugationResult.Correct, check(almost, right), right)
        }
        assertEquals(ConjugationResult.Wrong, check(almost, "I did something"))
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
        assertEquals(setOf(VerbTense.Present), ConjugationDrill.defaultTenses(Level.A1, beginning = true))
        assertEquals(ConjugationDrill.defaultTenses(Level.A2), ConjugationDrill.defaultTenses(Level.A2, beginning = true))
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
    fun commonVerbsGoNoFurtherThanALevelAboveTheLearners() {
        assertEquals(listOf(Level.A2, Level.B1, Level.B1, Level.B1), listOf(Level.A1, Level.A2, Level.B1, Level.C1).map(ConjugationDrill::commonUpTo))
        // The top 50 are asked whatever their level.
        val levels = List(50) { Level.B1 } + List(50) { Level.A2 } + List(50) { Level.B1 }
        val verbs = levels.mapIndexed { i, level -> ConjugationVerb("v$i", "parler", "to speak", level) }
        val drill = ConjugationDrill(verbs, setOf(VerbTense.Present), ConjugationMode.Conjugate, commonVerbsFirst = true, upTo = ConjugationDrill.commonUpTo(Level.A1))
        val random = Random(6)
        repeat(200) { i ->
            val index = drill.next(random)!!.verbId.removePrefix("v").toInt()
            assertEquals(if (i % ConjugationDrill.COMMON_EVERY == 0) Level.B1 else Level.A2, levels[index], "question $i: v$index")
        }
    }

    @Test
    fun bothSpellingsOfEclotCount() {
        val q = question("éclore", "to hatch", VerbTense.Present, 2)
        assertEquals(ConjugationResult.Correct, check(q, "éclôt"))
        assertEquals(ConjugationResult.Correct, check(q, "éclot"))
    }

    @Test
    fun britishAndAmericanPastFormsAreBothAccepted() {
        val q = question("brûler", "to burn", VerbTense.PasseCompose, 0, inEnglish = true)
        assertEquals("I burned / have burned", q.english)
        assertEquals(ConjugationResult.Correct, check(q, "I burned"))
        assertEquals(ConjugationResult.Correct, check(q, "I burnt"))
        assertEquals(ConjugationResult.Correct, check(q, "I have burnt"))
        val swell = question("gonfler", "to swell", VerbTense.PasseCompose, 0, inEnglish = true)
        assertEquals("I swelled / have swollen", swell.english)
        assertEquals(ConjugationResult.Correct, check(swell, "I have swelled"))
        val label = question("étiqueter", "to label", VerbTense.PasseCompose, 0, inEnglish = true)
        assertEquals("I labelled / have labelled", label.english)
        assertEquals(ConjugationResult.Correct, check(label, "I labeled"))
    }

    @Test
    fun aVerbOnlyUsedWithSeIsAskedWithIt() {
        fun verb(infinitive: String, vararg senses: String) = ConjugationVerb.of("v", senses.toList(), infinitive, Level.B1)
        assertEquals("se réfugier", verb("réfugier", "(se réfugier) to take refuge, to shelter")?.infinitive)
        assertEquals("s'évaporer", verb("évaporer", "(s’évaporer) to evaporate")?.infinitive)
        assertEquals("se soucier", verb("soucier", "(se soucier de) to worry about, to care about")?.infinitive)
        // A meaning of its own comes first, and a phrase or a participle is no verb to ask.
        assertEquals("dépêcher", verb("dépêcher", "to hurry (se dépêcher)", "to dispatch")?.infinitive)
        assertEquals(null, verb("boumer", "(ça boume ?, informal) how's things?"))
        assertEquals(null, verb("réputer", "(être réputé) to be reputed"))
        assertEquals(null, verb("rendre", "(se rendre compte) to realise"))
        assertEquals(null, verb("s'ensuivre", "to follow, to ensue (il s'ensuit que: it follows that)"))
        assertEquals("advenir", verb("advenir", "to happen, to come about")?.infinitive)

        val senses = listOf("(se soucier de) to worry about, to care about")
        val drill = ConjugationDrill(
            listOf(verb("soucier", *senses.toTypedArray())!!), setOf(VerbTense.Present), ConjugationMode.Translate, TranslationDirection.ToEnglish,
            meanings = VerbMeanings(VerbSenses.wordings(senses, "soucier", Region.France)),
        )
        val question = generateSequence { drill.next(Random(1)) }.first()
        assertEquals("se soucier", question.infinitive)
        assertTrue("worr" in question.english, question.english)
        assertTrue(question.otherGlosses.any { "care about" in it }, question.otherGlosses.toString())
    }

    /** What a verb's page conjugates. */
    @Test
    fun aVerbOnlyUsedWithSeIsConjugatedWithIt() {
        assertEquals("se réfugier", VerbSenses.conjugated(listOf("(se réfugier) to take refuge, to shelter"), "réfugier"))
        assertEquals("s'aliter", VerbSenses.conjugated(listOf("(s'aliter) to take to one's bed", "(alité) bedridden"), "aliter"))
        assertEquals("taire", VerbSenses.conjugated(listOf("(se taire) to be quiet", "to keep quiet about"), "taire"))
        assertEquals("se lever", VerbSenses.conjugated(listOf("to get up"), "se lever"))
        assertEquals("rendre", VerbSenses.conjugated(listOf("(se rendre compte) to realise"), "rendre"))
    }

    @Test
    fun aReflexiveVerbIsFoundWithOrWithoutSe() {
        val verbs = listOf("se réfugier", "s'évaporer", "se marier", "marier").map { ConjugationVerb(it, it, "", Level.B1) }
        for ((typed, found) in listOf(
            "réfugier" to "se réfugier", "refugier" to "se réfugier", "se réfugier" to "se réfugier",
            "évaporer" to "s'évaporer", "s’évaporer" to "s'évaporer", "marier" to "marier",
        )) assertEquals(found, ConjugationVerb.typed(verbs, typed)?.infinitive, typed)
        assertEquals(null, ConjugationVerb.typed(verbs, "fuir"))
    }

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
        // A bracket that gives its own English only adds to the sense.
        val delude = "to deceive, to delude (se leurrer: to delude oneself)"
        assertEquals(delude, ConjugationVerb.glossFor(listOf(delude), "leurrer"))
        // The reflexive under a label is still another verb.
        assertEquals(null, ConjugationVerb.glossFor(listOf("(informal, se gourer) to get it wrong"), "gourer"))
        assertEquals("to block", ConjugationVerb.glossFor(listOf("(informal: se barrer) to clear off", "to block"), "barrer"))
        // Two senses written as one.
        assertEquals("to scold", ConjugationVerb.glossFor(listOf("to scold; (se chicaner) to argue"), "chicaner"))
    }

    @Test
    fun aMeaningOfTheOtherRegionIsLeftOut() {
        val lunch = listOf("to have lunch (France), to have breakfast (Québec)")
        assertEquals("to have lunch (France)", ConjugationVerb.glossFor(lunch, "déjeuner", Region.France))
        assertEquals("to have breakfast (Québec)", ConjugationVerb.glossFor(lunch, "déjeuner", Region.Quebec))
        val chialer = listOf("to cry (France)", "to complain, to moan (Québec)")
        assertEquals("to cry (France)", ConjugationVerb.glossFor(chialer, "chialer", Region.France))
        assertEquals("to complain, to moan (Québec)", ConjugationVerb.glossFor(chialer, "chialer", Region.Quebec))
        // A Québec sense doesn't jump ahead of the usual one.
        val mouiller = listOf("to make wet, to get wet", "(Québec) to rain")
        assertEquals("to make wet, to get wet", ConjugationVerb.glossFor(mouiller, "mouiller", Region.Quebec))
        assertEquals(listOf("to make wet, to get wet"), VerbSenses.forRegion(mouiller, Region.France))
        assertEquals(mouiller, VerbSenses.forRegion(mouiller, Region.All))
    }

    @Test
    fun aCardsWordingsKnowWhoseTheyAre() {
        val wordings = VerbSenses.wordings(
            listOf(
                "to stuff, to cram (a bag)", "(se bourrer) (informal) to get drunk", "(of a referee) to blow the whistle for",
                "(bourrer le crâne) to brainwash", "(informal) to wreck", "(se bourrer de) to stuff oneself with", "stuffed",
            ),
            "bourrer", Region.France,
        )
        assertEquals(
            listOf("bourrer: to stuff", "bourrer: to cram (a bag)", "se bourrer: to get drunk", "bourrer: to blow the whistle for", "bourrer: to wreck",
                "se bourrer: to stuff oneself with"),
            wordings.map { "${it.infinitive}: ${it.english}" },
        )
        assertEquals(listOf("to stuff"), wordings.filter { it.first }.map { it.english })
        assertEquals(listOf("to cram (a bag)", "to blow the whistle for", "to stuff oneself with"), wordings.filter { it.narrowed }.map { it.english })
    }

    @Test
    fun aCountryDoesNotNarrowAMeaning() {
        val wordings = VerbSenses.wordings(listOf("to correct", "to mark (UK, Canada), to grade (US, schoolwork)"), "corriger", Region.All)
        assertEquals(listOf("to grade (US, schoolwork)"), wordings.filter { it.narrowed }.map { it.english })
    }

    @Test
    fun aMeaningGivenForTheNegativeIsNotAsked() {
        // « il en démord » is the opposite of "he sticks to his guns".
        assertEquals(null, ConjugationVerb.glossFor(listOf("(ne pas en démordre) to stick to one's guns"), "démordre"))
        assertEquals("to load (dice)", ConjugationVerb.glossFor(listOf("(ne pas piper mot) to not say a word", "to load (dice)"), "piper"))
        // The bracket after the English only shows a use.
        assertEquals("to compromise (ne pas transiger sur)", ConjugationVerb.glossFor(listOf("to compromise (ne pas transiger sur)"), "transiger"))
    }

    @Test
    fun importerAsToMatterIsAskedOfThingsAlone() {
        fun persons(gloss: String): Set<Int> {
            val drill = ConjugationDrill(listOf(ConjugationVerb("i", "importer", gloss)), setOf(VerbTense.Present, VerbTense.Imperatif), ConjugationMode.Conjugate)
            val random = Random(3)
            return (1..80).mapNotNull { drill.next(random) }.filter { it.tense == VerbTense.Present }.map { it.person }.toSet()
        }
        assertEquals(setOf(2, 5), persons("to matter"))
        assertEquals((0..5).toSet(), persons("to import"))
    }

    /** The drill's only question about [infinitive] in [tense], with the meanings of [cards]. */
    private fun asked(infinitive: String, tense: VerbTense, person: Int, toEnglish: Boolean, cards: Map<String, List<String>>): ConjugationQuestion {
        val meanings = VerbMeanings(cards.flatMap { (verb, senses) -> VerbSenses.wordings(senses, verb, Region.France) })
        val verb = ConjugationVerb("v", infinitive, ConjugationVerb.glossFor(cards.getValue(infinitive), infinitive, Region.France)!!)
        val direction = if (toEnglish) TranslationDirection.ToEnglish else TranslationDirection.ToFrench
        val drill = ConjugationDrill(listOf(verb), setOf(tense), ConjugationMode.Translate, direction, meanings = meanings)
        val random = Random(1)
        return generateSequence { drill.next(random) }.first { it.person == person }
    }

    @Test
    fun anyMeaningOnTheCardTranslatesTheFrench() {
        val cards = mapOf(
            "relever" to listOf("to raise, to lift", "to note, to notice", "(relever de) to come under"),
            "lever" to listOf("to raise", "(se lever) to get up"),
        )
        val q = asked("relever", VerbTense.Present, 2, toEnglish = true, cards)
        assertEquals("he / she / one raises", q.english)
        for (typed in listOf("he raises", "she lifts", "he is lifting", "one notices", "it comes under")) {
            assertEquals(ConjugationResult.Correct, check(q, typed), typed)
        }
        for (typed in listOf("he/she raises", "he or she raises", "he / she / one raises")) {
            assertEquals(ConjugationResult.Correct, check(q, typed), typed)
            assertFalse(ConjugationDrill.isOtherForm(q, typed), typed)
        }
        assertFalse(ConjugationDrill.isOtherForm(q, "he raises"))
        assertTrue(ConjugationDrill.isOtherForm(q, "he lifts"))
        assertEquals(ConjugationResult.Wrong, check(q, "he lift"))
        assertEquals(ConjugationResult.Wrong, check(q, "he lifted"))
        // « il se lève » gets up; « il lève » doesn't.
        assertEquals(ConjugationResult.Wrong, check(asked("lever", VerbTense.Present, 2, toEnglish = true, cards), "he gets up"))
    }

    @Test
    fun anotherVerbWithTheSameMeaningTranslatesTheEnglish() {
        val cards = mapOf(
            "arrêter" to listOf("to stop", "to arrest", "(s'arrêter) to stop"),
            "cesser" to listOf("to cease, to stop"),
            "jouer" to listOf("to play"),
            "lire" to listOf("to read", "to play (a video)"),
            "avoir" to listOf("to have"),
            "disposer" to listOf("(disposer de) to have", "to arrange"),
            "savoir" to listOf("to know (a fact)"),
            "connaître" to listOf("to know (a person)"),
        )
        val stop = asked("arrêter", VerbTense.PasseCompose, 0, toEnglish = false, cards)
        assertEquals("j’ai arrêté", stop.french)
        for (typed in listOf("j'ai arrêté", "j'ai cessé", "je me suis arrêtée", "me suis arrêté")) {
            assertEquals(ConjugationResult.Correct, check(stop, typed), typed)
        }
        assertTrue(ConjugationDrill.isOtherForm(stop, "j'ai cessé"))
        assertFalse(ConjugationDrill.isOtherForm(stop, "j’ ai arrêté"))
        assertEquals(ConjugationSlip.OtherTense(VerbTense.Present), ConjugationDrill.diagnose(stop, "j’ arrête"))
        assertEquals(ConjugationResult.Wrong, check(stop, "je cesse"))
        assertEquals(null, ConjugationDrill.diagnose(stop, "j'ai cessé"))
        assertEquals(ConjugationSlip.OtherTense(VerbTense.Present), ConjugationDrill.diagnose(stop, "j'arrête"))
        assertEquals(ConjugationResult.Correct, check(asked("savoir", VerbTense.Present, 0, toEnglish = false, cards), "je connais"))
        // "To play (a video)" and « disposer de » need the rest of their meaning.
        assertEquals(ConjugationResult.Wrong, check(asked("jouer", VerbTense.Present, 0, toEnglish = false, cards), "je lis"))
        assertEquals(ConjugationResult.Wrong, check(asked("avoir", VerbTense.Present, 0, toEnglish = false, cards), "je dispose"))
        // Conjugate names the verb, so only that verb is right.
        val named = ConjugationDrill(
            listOf(ConjugationVerb("a", "arrêter", "to stop")), setOf(VerbTense.Present), ConjugationMode.Conjugate,
            meanings = VerbMeanings(VerbSenses.wordings(cards.getValue("cesser"), "cesser", Region.France)),
        ).next(Random(1))!!
        assertEquals(emptyList(), named.sameMeaning)
    }

    @Test
    fun aFormTwoVerbsShareTakesTheEnglishOfEither() {
        val cards = mapOf("être" to listOf("to be"), "suivre" to listOf("to follow"))
        val suis = asked("être", VerbTense.Present, 0, toEnglish = true, cards)
        assertEquals(ConjugationResult.Correct, check(suis, "I am"))
        assertEquals(ConjugationResult.Correct, check(suis, "I follow"))
        assertEquals(ConjugationResult.Wrong, check(asked("être", VerbTense.Present, 1, toEnglish = true, cards), "you follow"))
    }

    /** [VerbMeanings.SAME_FORMS] names every pair of verbs in the decks with a form in common in one tense and person. */
    @Test
    fun everyPairOfVerbsWithSharedFormsIsListed() {
        val dir = File("../app/src/main/assets/deck")
        val verbs = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(dir, name).readText()).entries.filter { it.pos == "verbe" && !it.unlisted }.map { it.term }
        }.distinct()
        val byForm = HashMap<Triple<VerbTense, Int, String>, MutableSet<String>>()
        for (verb in verbs) {
            FrenchConjugator.conjugate(verb)?.tenses?.forEach { (tense, lines) ->
                lines.forEachIndexed { person, line -> if (line.form.isNotBlank()) byForm.getOrPut(Triple(tense, person, line.form)) { sortedSetOf() } += verb }
            }
        }
        val pairs = byForm.values.filter { it.size > 1 }.toSet()
        assertEquals(VerbMeanings.SAME_FORMS.entries.map { sortedSetOf(it.key, it.value) }.toSet<Set<String>>(), pairs.toSet<Set<String>>())
    }

    @Test
    fun aMeaningInTheNegativeCanBeTyped() {
        val q = question("ignorer", "to be unaware of", VerbTense.Present, 0, inEnglish = true).copy(otherGlosses = listOf("not to know"))
        assertEquals(ConjugationResult.Correct, check(q, "I don't know"))
        assertEquals(ConjugationResult.Correct, check(q, "I do not know"))
        assertEquals(ConjugationResult.Wrong, check(q, "I know"))
        val past = question("ignorer", "to be unaware of", VerbTense.PasseCompose, 2, inEnglish = true).copy(otherGlosses = listOf("not to know"))
        assertEquals(ConjugationResult.Correct, check(past, "she didn't know"))
        assertEquals(ConjugationResult.Correct, check(past, "he hasn't known"))
        val future = question("ignorer", "to be unaware of", VerbTense.FuturSimple, 5, inEnglish = true).copy(otherGlosses = listOf("not to know"))
        assertEquals(ConjugationResult.Correct, check(future, "they won't know"))
    }

    @Test
    fun englishPronounsAndTheSubjunctiveAreMarkedLoosely() {
        val wash = question("se laver", "to wash oneself", VerbTense.Present, 2, inEnglish = true)
        for (typed in listOf("he washes himself", "she washes herself", "it washes itself", "one washes oneself", "he washes themselves")) {
            assertEquals(ConjugationResult.Correct, check(wash, typed), typed)
        }
        assertEquals(ConjugationResult.Correct, check(question("se laver", "to wash oneself", VerbTense.Present, 4, inEnglish = true), "you wash yourself"))
        assertEquals(ConjugationResult.Correct, check(question("se laver", "to wash oneself", VerbTense.Imperatif, 2, inEnglish = true), "wash yourself"))
        assertEquals(ConjugationResult.Wrong, check(question("se laver", "to wash oneself", VerbTense.Present, 5, inEnglish = true), "they wash himself"))
        val mind = question("se raviser", "to change one's mind", VerbTense.Present, 2, inEnglish = true)
        assertEquals(ConjugationResult.Correct, check(mind, "she changes her mind"))
        assertEquals(ConjugationResult.Correct, check(mind, "he changes his mind"))
        val eat = question("manger", "to eat", VerbTense.Subjonctif, 2, inEnglish = true)
        for (typed in listOf("that he eats", "that he eat", "he eat", "that it eats", "that she is eating")) {
            assertEquals(ConjugationResult.Correct, check(eat, typed), typed)
        }
        assertEquals(ConjugationResult.Wrong, check(question("manger", "to eat", VerbTense.Present, 2, inEnglish = true), "he eat"))
        assertEquals(ConjugationResult.Correct, check(question("être", "to be", VerbTense.Subjonctif, 0, inEnglish = true), "that I be"))
        val used = question("habituer", "(habituer à) to get (someone) used to", VerbTense.Present, 0, inEnglish = true)
        for (typed in listOf("I get someone used to", "I get somebody used to", "I get used to")) {
            assertEquals(ConjugationResult.Correct, check(used, typed), typed)
        }
    }

    @Test
    fun verbsWithEitherAuxiliaryTakeBoth() {
        val apparaitre = question("apparaître", "to appear", VerbTense.PasseCompose, 2)
        assertEquals("il est apparu", apparaitre.french)
        for (typed in listOf("il est apparu", "elle est apparue", "il a apparu", "elle a apparu")) {
            assertEquals(ConjugationResult.Correct, check(apparaitre, typed), typed)
        }
        assertEquals(ConjugationResult.Correct, check(apparaitre, "il/elle est apparu"))
        assertEquals(ConjugationResult.Wrong, check(apparaitre, "elle a apparue"))
        assertEquals(null, ConjugationDrill.diagnose(apparaitre, "il a apparu"))
        assertTrue(ConjugationDrill.isOtherForm(apparaitre, "il a apparu"))
        val disparaitre = question("disparaître", "to disappear", VerbTense.PlusQueParfait, 5)
        for (typed in listOf("ils avaient disparu", "ils étaient disparus", "elles étaient disparues")) {
            assertEquals(ConjugationResult.Correct, check(disparaitre, typed), typed)
        }
        assertEquals(ConjugationResult.Wrong, check(question("grandir", "to grow", VerbTense.PasseCompose, 0), "je suis grandi"))
        for ((verb, typed) in listOf(
            "demeurer" to "elle est demeurée", "demeurer" to "elle a demeuré", "déchoir" to "il a déchu", "déchoir" to "il est déchu",
            "surgir" to "il a surgi", "surgir" to "elle est surgie", "résulter" to "il a résulté", "résulter" to "il est résulté",
        )) assertEquals(ConjugationResult.Correct, check(question(verb, "to do", VerbTense.PasseCompose, 2), typed), typed)
        // « nous sommes convenus de partir » is "we agreed"; "it suited" is only « il a convenu ».
        assertEquals(ConjugationResult.Wrong, check(question("convenir", "to suit", VerbTense.PasseCompose, 2), "il est convenu"))
        assertEquals(ConjugationResult.Correct, check(question("vouloir", "to want", VerbTense.Imperatif, 2), "voulez"))
    }

    /** Every verb in the bundled decks that the drill can ask about gives a question it accepts. */
    @Test
    fun everyBundledVerbAcceptsItsOwnAnswer() {
        val dir = File("../app/src/main/assets/deck")
        val verbs = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(dir, name).readText()).entries.filter { it.pos == "verbe" }
        }.mapNotNull { e -> ConjugationVerb.of(e.id, e.en, e.term, e.level) }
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
        // The second spelling can start with an accented vowel.
        assertEquals(ConjugationResult.Correct, check(question("égayer", "to cheer up", VerbTense.Present, 0), "j'égaye"))
        assertEquals(ConjugationResult.Correct, check(question("étayer", "to prop up", VerbTense.Subjonctif, 0), "que j'étaye"))
        for (typed in listOf("elle a dissous", "elle a dissout")) {
            assertEquals(ConjugationResult.Correct, check(question("dissoudre", "to dissolve", VerbTense.PasseCompose, 2), typed), typed)
        }
        assertEquals(ConjugationResult.Correct, check(question("choir", "to fall", VerbTense.FuturSimple, 2), "elle cherra"))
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
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Etre, OtherAuxiliary.WithObject), slip("monter", VerbTense.PasseCompose, 0, "j'ai monté"))
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Etre, OtherAuxiliary.WithObject), slip("sortir", VerbTense.PlusQueParfait, 5, "ils avaient sorti"))
        // The drill asks « repasser » as "to iron"; être is for passing by again.
        assertEquals(ConjugationSlip.Auxiliary(VerbAuxiliary.Avoir, OtherAuxiliary.Movement), slip("repasser", VerbTense.PasseCompose, 0, "je suis repassé"))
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

    private val few = listOf("parler" to "to speak", "finir" to "to finish", "venir" to "to come").map { (french, english) -> ConjugationVerb(french, french, english) }

    /** Ten questions means ten new ones: a miss is asked again before the end, and only first tries score. */
    @Test
    fun aRoundEndsOnceItsQuestionsAndTheMissesAreAsked() {
        val drill = ConjugationDrill(few, setOf(VerbTense.Present), ConjugationMode.Conjugate)
        val session = ConjugationSession(drill, Random(3), length = 5)
        var asked = 0
        while (true) {
            val question = session.next() ?: break
            asked++
            // The last two are missed, too late to come back three questions later.
            session.record(question, correct = !question.firstTry || session.asked < 4)
        }
        assertTrue(session.complete)
        assertEquals(7, asked)
        assertEquals(5, session.asked)
        assertEquals(3, session.right)
        assertEquals(2, session.missed.size)
    }

    @Test
    fun aRoundGoesOnFromWhatWasSaved() {
        val drill = ConjugationDrill(few, setOf(VerbTense.Present, VerbTense.Imparfait), ConjugationMode.Translate, TranslationDirection.Both)
        val session = ConjugationSession(drill, Random(8), length = 6)
        repeat(3) { session.record(session.next()!!, correct = it != 1) }
        session.next()
        val back = assertNotNull(ConjugationSession.restore(drill, session.saved(), Random(1)))
        assertEquals(session.current, back.current)
        assertEquals(session.missed, back.missed)
        assertEquals(session.saved(), back.saved())
        back.record(back.current!!, correct = true)
        while (true) back.record(back.next() ?: break, correct = true)
        assertEquals(6, back.asked)
        assertEquals(5, back.right)
        // A verb that has gone from the cards can't be asked again.
        assertEquals(null, ConjugationSession.restore(ConjugationDrill(few.take(1), setOf(VerbTense.PasseCompose), ConjugationMode.Conjugate), listOf("0,0,1,5", "true|gone|Present|0|false", "", "", "", "")))
    }

    /** What a round missed can be a round of its own: just those questions, in their order, and what is missed again comes back. */
    @Test
    fun aRoundOfWhatWasMissedAsksJustThat() {
        val drill = ConjugationDrill(few, setOf(VerbTense.Present), ConjugationMode.Conjugate)
        val given = listOf("parler|Present|0|false", "venir|Present|2|false", "finir|Present|1|false").map { assertNotNull(drill.question(it)) }
        var session = ConjugationSession(drill, given = given)
        assertEquals(3, session.length)
        session.record(session.next()!!, correct = false)
        assertEquals(given[1], session.next()?.question)
        session = assertNotNull(ConjugationSession.restore(drill, session.saved()))
        session.record(session.current!!, correct = true)
        val rest = generateSequence { session.next()?.also { session.record(it, correct = true) } }.toList()
        assertEquals(listOf(given[2] to true, given[0] to false), rest.map { it.question to it.firstTry })
        assertEquals(2, session.right)
        assertTrue(session.complete)
        // Without one of its verbs, it isn't that round any more.
        assertEquals(null, ConjugationSession.restore(ConjugationDrill(few.take(1), setOf(VerbTense.Present), ConjugationMode.Conjugate), session.saved()))
    }

    /** One tense and three verbs make eighteen questions, so a round of ten has no need to ask one twice. */
    @Test
    fun aRoundAsksNoQuestionTwice() {
        for (seed in 0..200) {
            var drill = ConjugationDrill(few, setOf(VerbTense.Present), ConjugationMode.Conjugate)
            var session = ConjugationSession(drill, Random(seed), length = 10)
            val asked = ArrayList<String>()
            while (true) {
                val question = session.next() ?: break
                asked += question.question.key
                session.record(question, correct = true)
                if (asked.size == 5) {
                    drill = ConjugationDrill(few, setOf(VerbTense.Present), ConjugationMode.Conjugate)
                    session = assertNotNull(ConjugationSession.restore(drill, session.saved(), Random(seed + 1)))
                }
            }
            assertEquals(10, asked.toSet().size, "seed $seed: $asked")
        }
    }

    /** « falloir » has one form in the présent, so the round has to ask it again, and each miss is one of its own. */
    @Test
    fun aRoundWithFewerFormsThanQuestionsStillEnds() {
        val must = ConjugationVerb("falloir", "falloir", "to be necessary")
        val session = ConjugationSession(ConjugationDrill(listOf(must), setOf(VerbTense.Present), ConjugationMode.Conjugate), Random(1), length = 4)
        repeat(2) { session.record(session.next()!!, correct = false) }
        session.overrule(session.current!!)
        assertEquals(1, session.right)
        assertEquals(1, session.missed.size)
        while (true) session.record(session.next() ?: break, correct = true)
        assertEquals(4, session.asked)
        assertEquals(3, session.right)
    }

    /** A round of as many questions as a verb has forms asks each of them once. */
    @Test
    fun aVerbsFormsAreCountedAsTheyAreAsked() {
        val counts = mapOf(
            "finir" to setOf(VerbTense.Present, VerbTense.Imperatif) to 9,
            "falloir" to setOf(VerbTense.Present, VerbTense.Imparfait) to 2,
            "falloir" to setOf(VerbTense.Imperatif) to 0,
            "advenir" to setOf(VerbTense.Present, VerbTense.Imperatif) to 2,
            "renaître" to setOf(VerbTense.Present, VerbTense.PasseCompose) to 6,
            "pouvoir" to setOf(VerbTense.Present, VerbTense.PasseRecent) to 6,
            "devoir" to setOf(VerbTense.PasseRecent) to 0,
            "manger" to setOf(VerbTense.PasseRecent) to 6,
            "frire" to setOf(VerbTense.Present) to 3,
        )
        for ((asked, forms) in counts) {
            val (verb, tenses) = asked
            val drill = ConjugationDrill(listOf(ConjugationVerb(verb, verb, "to do")), tenses, ConjugationMode.Conjugate)
            assertEquals(forms, drill.forms(), verb)
            val session = ConjugationSession(drill, Random(3), length = forms.coerceAtLeast(1))
            val keys = generateSequence { session.next()?.also { session.record(it, correct = true) } }.map { it.question.key }.toList()
            assertEquals(forms, keys.toSet().size, "$verb: $keys")
        }
    }

    /** Every verb of the decks, every tense and person: one of the three forms is right, and the others are forms the verb has. */
    @Test
    fun theFormsToChooseFromHoldOneRightAnswer() {
        val verbs = listOf("core", "frequency").flatMap { DeckParser.parse(File("../app/src/main/assets/deck/$it.json").readText()).entries }
            .filter { it.type == EntryType.Word && it.pos.orEmpty().startsWith("verbe") }
            .mapNotNull { ConjugationVerb.of(it.id, it.en, it.term, it.level) }
        assertTrue(verbs.size > 1_000)
        var without = 0
        for (verb in verbs.distinctBy { it.infinitive }) {
            // Each verb draws its own questions, so a new verb doesn't change those of the others.
            val random = Random(verb.infinitive.hashCode())
            val table = FrenchConjugator.conjugate(verb.infinitive) ?: continue
            val real = table.tenses.values.flatten().mapTo(HashSet()) { it.form }
            for (drill in listOf(setOf(VerbTense.Present), VerbTense.entries.toSet()).map { ConjugationDrill(listOf(verb), it, ConjugationMode.Conjugate) }) {
                repeat(12) {
                    val q = drill.next(random) ?: return@repeat
                    val options = drill.options(q, random) ?: return@repeat without++.let { }
                    assertEquals(3, options.distinct().size, "${q.key} $options")
                    assertEquals(1, options.count { ConjugationDrill.check(q, it) != ConjugationResult.Wrong }, "${q.key} $options")
                    assertTrue(real.containsAll(options), "${q.key} $options")
                }
            }
        }
        assertTrue(without < 20, "$without questions had no forms to choose from")
    }

    @Test
    fun theWrongFormsAreOnesALearnerMixesUp() {
        fun wrong(infinitive: String, practised: Set<VerbTense>, tense: VerbTense, person: Int): Set<String> {
            val verb = ConjugationVerb("v", infinitive, "to do")
            val drill = ConjugationDrill(listOf(verb), practised, ConjugationMode.Conjugate)
            val q = drill.question("v|${tense.name}|$person|false")!!
            val right = FrenchConjugator.conjugate(infinitive)!!.tenses.getValue(tense)[person].form
            return (0 until 40).flatMap { drill.options(q, Random(it))!! }.toSet() - right
        }
        val present = setOf(VerbTense.Present)
        // Nothing but the present while that is all they practise.
        assertEquals(setOf("manges", "mangez", "mangent"), wrong("manger", present, VerbTense.Present, 0))
        assertEquals(setOf("mangeais"), wrong("manger", present + VerbTense.Imparfait, VerbTense.Present, 0) - setOf("manges", "mangez", "mangent"))
        assertTrue(wrong("parler", present, VerbTense.FuturSimple, 0).containsAll(setOf("parlerais", "vais parler", "parleras")))
        // The conditionnel waits until they practise it, when there is a tense they have met.
        assertEquals(setOf("vais parler", "parleras", "parlera", "parlerez"), wrong("parler", present + VerbTense.FuturProche, VerbTense.FuturSimple, 0))
        // « il parle » is right in both, so the present isn't offered as wrong.
        assertFalse("parle" in wrong("parler", present, VerbTense.Subjonctif, 2))
        assertEquals(setOf("fallait", "faille"), wrong("falloir", present, VerbTense.Present, 0))
        assertEquals(setOf("mangeons", "mangez", "manges"), wrong("manger", present, VerbTense.Imperatif, 0))
    }
}
