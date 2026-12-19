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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.text.EnglishVerbGloss
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.text.WordForms
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrenchConjugatorTest {

    @Test
    fun coreIrregularVerbs() {
        val avoir = assertNotNull(FrenchConjugator.conjugate("avoir"))
        assertEquals(VerbAuxiliary.Avoir, avoir.auxiliary)
        assertEquals("eu", avoir.pastParticiple)
        assertEquals(listOf("ai", "as", "a", "avons", "avez", "ont"), avoir.tenses[VerbTense.Present]!!.map { it.form })
        assertEquals("j’", avoir.tenses[VerbTense.Present]!![0].pronoun)
        assertEquals("j’ai", avoir.tenses[VerbTense.Present]!![0].spoken)
        assertEquals("ai eu", avoir.tenses[VerbTense.PasseCompose]!![0].form)
        assertEquals("aurai", avoir.tenses[VerbTense.FuturSimple]!![0].form)
        assertEquals("aie", avoir.tenses[VerbTense.Subjonctif]!![0].form)

        val etre = assertNotNull(FrenchConjugator.conjugate("être"))
        assertEquals(VerbAuxiliary.Avoir, etre.auxiliary)
        assertEquals("été", etre.pastParticiple)
        assertEquals(listOf("suis", "es", "est", "sommes", "êtes", "sont"), etre.tenses[VerbTense.Present]!!.map { it.form })
        assertEquals("étais", etre.tenses[VerbTense.Imparfait]!![0].form)
        assertEquals("j’", etre.tenses[VerbTense.Imparfait]!![0].pronoun)
        assertEquals("serai", etre.tenses[VerbTense.FuturSimple]!![0].form)
        assertEquals("sois", etre.tenses[VerbTense.Subjonctif]!![0].form)

        val aller = assertNotNull(FrenchConjugator.conjugate("aller"))
        assertEquals(VerbAuxiliary.Etre, aller.auxiliary)
        assertEquals(listOf("vais", "vas", "va", "allons", "allez", "vont"), aller.tenses[VerbTense.Present]!!.map { it.form })
        assertEquals("suis allé", aller.tenses[VerbTense.PasseCompose]!![0].form)
        assertEquals("sommes allés", aller.tenses[VerbTense.PasseCompose]!![3].form)
        assertEquals("aille", aller.tenses[VerbTense.Subjonctif]!![0].form)

        val faire = assertNotNull(FrenchConjugator.conjugate("faire"))
        assertEquals(listOf("fais", "fais", "fait", "faisons", "faites", "font"), faire.tenses[VerbTense.Present]!!.map { it.form })
        assertEquals("fasse", faire.tenses[VerbTense.Subjonctif]!![0].form)
    }

    @Test
    fun verbsFoundWrongAgainstLexique() {
        fun forms(verb: String, tense: VerbTense) = FrenchConjugator.conjugate(verb)!!.tenses[tense]!!.map { it.form }

        // assaillir and tressaillir conjugate like cueillir in the present, not like finir.
        assertEquals(listOf("assaille", "assailles", "assaille", "assaillons", "assaillez", "assaillent"), forms("assaillir", VerbTense.Present))
        assertEquals("assailli", FrenchConjugator.conjugate("assaillir")!!.pastParticiple)
        assertEquals("assaillirai", forms("assaillir", VerbTense.FuturSimple)[0])
        assertEquals("tressaillent", forms("tressaillir", VerbTense.Present)[5])

        assertEquals(listOf("sèvre", "sèvres", "sèvre", "sevrons", "sevrez", "sèvrent"), forms("sevrer", VerbTense.Present))
        assertEquals("sèvrerai", forms("sevrer", VerbTense.FuturSimple)[0])
        assertEquals("dépucelle", forms("dépuceler", VerbTense.Present)[0])

        val provenir = assertNotNull(FrenchConjugator.conjugate("provenir"))
        assertEquals(VerbAuxiliary.Etre, provenir.auxiliary)
        assertEquals("suis provenu", provenir.tenses[VerbTense.PasseCompose]!![0].form)

        // Aspirated h: no elision.
        for (verb in listOf("hennir", "harponner", "houspiller", "héler", "harder", "houer")) {
            assertEquals("je", FrenchConjugator.conjugate(verb)!!.tenses[VerbTense.Present]!![0].pronoun, verb)
        }
        assertEquals("se hèle", FrenchConjugator.conjugate("se héler")!!.tenses[VerbTense.Present]!![2].form)

        // Like bouillir, débouillir isn't guessed rather than conjugated like finir.
        assertNull(FrenchConjugator.conjugate("débouillir"))
    }

    @Test
    fun anIndirectReflexiveParticipleDoesNotAgree() {
        val complaire = assertNotNull(FrenchConjugator.conjugate("se complaire"))
        assertEquals("se sont complu", complaire.tenses[VerbTense.PasseCompose]!![5].form)
        assertEquals(false, complaire.participleAgrees)
        val lever = assertNotNull(FrenchConjugator.conjugate("se lever"))
        assertEquals("se sont levés", lever.tenses[VerbTense.PasseCompose]!![5].form)
        assertEquals(true, lever.participleAgrees)
    }

    @Test
    fun regularAndSpellingChangeVerbs() {
        val manger = assertNotNull(FrenchConjugator.conjugate("manger"))
        assertEquals("mangeons", manger.tenses[VerbTense.Present]!![3].form)
        assertEquals("mangeais", manger.tenses[VerbTense.Imparfait]!![0].form)

        val commencer = assertNotNull(FrenchConjugator.conjugate("commencer"))
        assertEquals("commençons", commencer.tenses[VerbTense.Present]!![3].form)
        assertEquals("commençait", commencer.tenses[VerbTense.Imparfait]!![2].form)

        val appeler = assertNotNull(FrenchConjugator.conjugate("appeler"))
        assertEquals("appelle", appeler.tenses[VerbTense.Present]!![0].form)
        assertEquals("appelons", appeler.tenses[VerbTense.Present]!![3].form)
        assertEquals("appellerai", appeler.tenses[VerbTense.FuturSimple]!![0].form)

        val acheter = assertNotNull(FrenchConjugator.conjugate("acheter"))
        assertEquals("achète", acheter.tenses[VerbTense.Present]!![0].form)
        assertEquals("achetons", acheter.tenses[VerbTense.Present]!![3].form)
        assertEquals("achèterai", acheter.tenses[VerbTense.FuturSimple]!![0].form)

        val preferer = assertNotNull(FrenchConjugator.conjugate("préférer"))
        assertEquals("préfère", preferer.tenses[VerbTense.Present]!![0].form)
        assertEquals("préférons", preferer.tenses[VerbTense.Present]!![3].form)
        assertEquals("préférerai", preferer.tenses[VerbTense.FuturSimple]!![0].form)

        val finir = assertNotNull(FrenchConjugator.conjugate("finir"))
        assertEquals(listOf("finis", "finis", "finit", "finissons", "finissez", "finissent"), finir.tenses[VerbTense.Present]!!.map { it.form })

        val vendre = assertNotNull(FrenchConjugator.conjugate("vendre"))
        assertEquals(listOf("vends", "vends", "vend", "vendons", "vendez", "vendent"), vendre.tenses[VerbTense.Present]!!.map { it.form })
        assertEquals("vendu", vendre.pastParticiple)
    }

    @Test
    fun reflexiveImpersonalAndAspiratedH() {
        val seLever = assertNotNull(FrenchConjugator.conjugate("se lever"))
        assertTrue(seLever.reflexive)
        assertEquals(VerbAuxiliary.Etre, seLever.auxiliary)
        assertEquals("me lève", seLever.tenses[VerbTense.Present]!![0].form)
        assertEquals("je me suis levé", seLever.tenses[VerbTense.PasseCompose]!![0].spoken)
        assertEquals("nous nous sommes levés", seLever.tenses[VerbTense.PasseCompose]!![3].spoken)

        val sAppeler = assertNotNull(FrenchConjugator.conjugate("s'appeler"))
        assertEquals("m’appelle", sAppeler.tenses[VerbTense.Present]!![0].form)
        assertEquals("je m’appelle", sAppeler.tenses[VerbTense.Present]!![0].spoken)
        assertEquals("je me suis appelé", sAppeler.tenses[VerbTense.PasseCompose]!![0].spoken)

        val falloir = assertNotNull(FrenchConjugator.conjugate("falloir"))
        assertEquals(1, falloir.tenses[VerbTense.Present]!!.size)
        assertEquals("il faut", falloir.tenses[VerbTense.Present]!![0].spoken)
        assertEquals("il a fallu", falloir.tenses[VerbTense.PasseCompose]!![0].spoken)

        val heurter = assertNotNull(FrenchConjugator.conjugate("heurter"))
        assertEquals("je", heurter.tenses[VerbTense.Present]!![0].pronoun)
        assertEquals("je heurte", heurter.tenses[VerbTense.Present]!![0].spoken)

        assertNull(FrenchConjugator.conjugate("maison", pos = "nom"))
        assertNull(FrenchConjugator.conjugate("boulanger", pos = null))
        assertNull(FrenchConjugator.conjugate("haïr"))
        assertNull(FrenchConjugator.conjugate("pouvoir")!!.tenses[VerbTense.Imperatif])
        assertNull(FrenchConjugator.conjugate("falloir")!!.tenses[VerbTense.Imperatif])
        assertEquals(1, FrenchConjugator.conjugate("neiger")!!.tenses[VerbTense.Present]!!.size)
        assertEquals("je", FrenchConjugator.conjugate("handicaper")!!.tenses[VerbTense.Present]!![0].pronoun)
    }

    @Test
    fun plusQueParfaitPasseSimpleAndImperatif() {
        val etre = assertNotNull(FrenchConjugator.conjugate("être"))
        assertEquals(listOf("fus", "fus", "fut", "fûmes", "fûtes", "furent"), etre.tenses[VerbTense.PasseSimple]!!.map { it.form })
        assertEquals(listOf("sois", "soyons", "soyez"), etre.tenses[VerbTense.Imperatif]!!.map { it.form })
        assertEquals("j’avais été", etre.tenses[VerbTense.PlusQueParfait]!![0].spoken)

        val avoir = assertNotNull(FrenchConjugator.conjugate("avoir"))
        assertEquals(listOf("eus", "eus", "eut", "eûmes", "eûtes", "eurent"), avoir.tenses[VerbTense.PasseSimple]!!.map { it.form })
        assertEquals(listOf("aie", "ayons", "ayez"), avoir.tenses[VerbTense.Imperatif]!!.map { it.form })

        val aller = assertNotNull(FrenchConjugator.conjugate("aller"))
        assertEquals("j’étais allé", aller.tenses[VerbTense.PlusQueParfait]!![0].spoken)
        assertEquals("nous étions allés", aller.tenses[VerbTense.PlusQueParfait]!![3].spoken)
        assertEquals(listOf("va", "allons", "allez"), aller.tenses[VerbTense.Imperatif]!!.map { it.form })
        assertEquals("alla", aller.tenses[VerbTense.PasseSimple]!![2].form)

        val venir = assertNotNull(FrenchConjugator.conjugate("venir"))
        assertEquals(listOf("vins", "vins", "vint", "vînmes", "vîntes", "vinrent"), venir.tenses[VerbTense.PasseSimple]!!.map { it.form })

        val manger = assertNotNull(FrenchConjugator.conjugate("manger"))
        assertEquals(listOf("mangeai", "mangeas", "mangea", "mangeâmes", "mangeâtes", "mangèrent"), manger.tenses[VerbTense.PasseSimple]!!.map { it.form })
        assertEquals(listOf("mange", "mangeons", "mangez"), manger.tenses[VerbTense.Imperatif]!!.map { it.form })

        val commencer = assertNotNull(FrenchConjugator.conjugate("commencer"))
        assertEquals("commença", commencer.tenses[VerbTense.PasseSimple]!![2].form)
        assertEquals("commencèrent", commencer.tenses[VerbTense.PasseSimple]!![5].form)

        val seLever = assertNotNull(FrenchConjugator.conjugate("se lever"))
        assertEquals("je m’étais levé", seLever.tenses[VerbTense.PlusQueParfait]!![0].spoken)
        assertEquals("je vais me lever", seLever.tenses[VerbTense.FuturProche]!![0].spoken)
        assertEquals("je me serai levé", seLever.tenses[VerbTense.FuturAnterieur]!![0].spoken)
        assertEquals("je me serais levé", seLever.tenses[VerbTense.ConditionnelPasse]!![0].spoken)
        assertEquals("je viens de me lever", seLever.tenses[VerbTense.PasseRecent]!![0].spoken)
        assertEquals(listOf("lève-toi", "levons-nous", "levez-vous"), seLever.tenses[VerbTense.Imperatif]!!.map { it.form })

        val arriver = assertNotNull(FrenchConjugator.conjugate("arriver"))
        assertEquals("je vais arriver", arriver.tenses[VerbTense.FuturProche]!![0].spoken)
        assertEquals("je serai arrivé", arriver.tenses[VerbTense.FuturAnterieur]!![0].spoken)
        assertEquals("je serais arrivé", arriver.tenses[VerbTense.ConditionnelPasse]!![0].spoken)
        assertEquals("je viens d’arriver", arriver.tenses[VerbTense.PasseRecent]!![0].spoken)
        assertEquals("que je sois arrivé", arriver.tenses[VerbTense.SubjonctifPasse]!![0].spoken)
        assertEquals("que nous soyons arrivés", arriver.tenses[VerbTense.SubjonctifPasse]!![3].spoken)

        val sAppeler = assertNotNull(FrenchConjugator.conjugate("s'appeler"))
        assertEquals("je vais m’appeler", sAppeler.tenses[VerbTense.FuturProche]!![0].spoken)
        assertEquals("je viens de m’appeler", sAppeler.tenses[VerbTense.PasseRecent]!![0].spoken)
        assertEquals("que je me sois appelé", sAppeler.tenses[VerbTense.SubjonctifPasse]!![0].spoken)
        assertEquals("que j’aie eu", avoir.tenses[VerbTense.SubjonctifPasse]!![0].spoken)
        assertEquals("qu’il ait fallu", FrenchConjugator.conjugate("falloir")!!.tenses[VerbTense.SubjonctifPasse]!![0].spoken)
    }

    @Test
    fun bundledDeckVerbsMatchLexiqueForms() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }
            .first { File(it, "forms.json").isFile }
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val formsById = HashMap<String, MutableSet<String>>()
        forms.forms.forEach { (form, ids) ->
            ids.forEach { id -> if (id != WordForms.GRAMMAR) formsById.getOrPut(id) { HashSet() }.add(form) }
        }
        val entries = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries
        }.filter { it.pos.orEmpty().lowercase().startsWith("verb") }

        // Valid forms that Lexique tags under another lemma/POS, or leaves out, rather than these verb IDs.
        val lexiqueOmissions = setOf(
            "lx-plaire-verb:plu", "lx-espionner-verb:espionne",
            "lx-kiffer-verb:kiffé", "lx-reverifier-verb:revérifié", "lx-entretuer-verb:entretua",
        )
        var supported = 0
        val mismatches = mutableListOf<String>()
        for (entry in entries) {
            val conj = FrenchConjugator.conjugate(entry.term, entry.pos) ?: continue
            supported++
            val lexForms = formsById[entry.id] ?: continue
            // Check 3rd-person singular present, past participle, and passé simple 3sg (for verbs with rich Lexique forms).
            if (lexForms.size >= 15) {
                val pres3 = conj.tenses[VerbTense.Present]!!.let { if (it.size == 1) it[0].form else it[2].form }
                    .substringAfterLast(' ').substringAfterLast('’')
                if (pres3 !in lexForms && pres3 != entry.term && "${entry.id}:$pres3" !in lexiqueOmissions) {
                    mismatches += "${entry.term} (${entry.id}): present 3sg '$pres3' not in Lexique"
                }
                if (conj.pastParticiple !in lexForms && conj.pastParticiple != entry.term && "${entry.id}:${conj.pastParticiple}" !in lexiqueOmissions) {
                    mismatches += "${entry.term} (${entry.id}): pp '${conj.pastParticiple}' not in Lexique"
                }
            }
            if (lexForms.size >= 30) {
                val ps3 = conj.tenses[VerbTense.PasseSimple]!!.let { if (it.size == 1) it[0].form else it[2].form }
                    .substringAfterLast(' ').substringAfterLast('’')
                if (ps3 !in lexForms && ps3 != entry.term && "${entry.id}:$ps3" !in lexiqueOmissions) {
                    mismatches += "${entry.term} (${entry.id}): passé simple 3sg '$ps3' not in Lexique"
                }
            }
        }
        assertTrue(supported > entries.size * 0.95, "Expected >95% verb coverage, got $supported / ${entries.size}")
        assertTrue(mismatches.isEmpty(), "Conjugator mismatches against Lexique (${mismatches.size}):\n${mismatches.take(30).joinToString("\n")}")
    }

    @Test
    fun includesIelAndTranslatesConjugations() {
        val conj = FrenchConjugator.conjugate("parler", "verbe")!!
        val present = conj.tenses[VerbTense.Present]!!
        assertEquals("il / elle / on / iel", present[2].pronoun)
        assertEquals("ils / elles / iels", present[5].pronoun)
        assertEquals("I speak", app.ouilearn.core.text.EnglishVerbGloss.translate("to speak", VerbTense.Present, 0))
        assertEquals("he / she / one speaks", app.ouilearn.core.text.EnglishVerbGloss.translate("to speak", VerbTense.Present, 2))
        assertEquals("I spoke / have spoken", app.ouilearn.core.text.EnglishVerbGloss.translate("to speak", VerbTense.PasseCompose, 0))
        assertEquals("I am", app.ouilearn.core.text.EnglishVerbGloss.translate("to be", VerbTense.Present, 0))
        assertEquals("I will go", app.ouilearn.core.text.EnglishVerbGloss.translate("to go", VerbTense.FuturSimple, 0))
        assertEquals("I will be able to", app.ouilearn.core.text.EnglishVerbGloss.translate("can, to be able to", VerbTense.FuturSimple, 0))
        assertEquals("I had to / have had to", app.ouilearn.core.text.EnglishVerbGloss.translate("must, to have to", VerbTense.PasseCompose, 0))
        assertEquals("I stopped / have stopped", app.ouilearn.core.text.EnglishVerbGloss.translate("to stop", VerbTense.PasseCompose, 0))
        assertEquals("I borrow", app.ouilearn.core.text.EnglishVerbGloss.translate("to borrow (~ à (\"from\"))", VerbTense.Present, 0))
        assertEquals("wash yourself!", app.ouilearn.core.text.EnglishVerbGloss.translate("to wash oneself", VerbTense.Imperatif, 0))
        assertEquals("let’s wash ourselves!", app.ouilearn.core.text.EnglishVerbGloss.translate("to wash oneself", VerbTense.Imperatif, 1))

    }

    @Test
    fun englishPastFormsForShortRegularAndIrregularVerbs() {
        val gloss = app.ouilearn.core.text.EnglishVerbGloss
        assertEquals("I tanned / have tanned", gloss.translate("to tan", VerbTense.PasseCompose, 0))
        assertEquals("I tripped / have tripped", gloss.translate("to trip", VerbTense.PasseCompose, 0))
        assertEquals("I visited / have visited", gloss.translate("to visit", VerbTense.PasseCompose, 0))
        assertEquals("I fixed / have fixed", gloss.translate("to fix", VerbTense.PasseCompose, 0))
        assertEquals("I burned / have burned", gloss.translate("to burn", VerbTense.PasseCompose, 0))
        assertEquals("I quit / have quit", gloss.translate("to quit", VerbTense.PasseCompose, 0))
        assertEquals("I lied / have lied", gloss.translate("to lie (say something untrue)", VerbTense.PasseCompose, 0))
        assertEquals("I lay down / have lain down", gloss.translate("to lie down", VerbTense.PasseCompose, 0))
        assertEquals("I am unaware of", gloss.translate("not to know, to be unaware of", VerbTense.Present, 0))
    }

    @Test
    fun englishVerbGlossCleanAcrossAllBundledVerbs() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }
            .first { File(it, "core.json").isFile }
        val verbs = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries
        }.filter { it.pos.orEmpty().lowercase().startsWith("verb") }

        val badPatterns = listOf(
            Regex("""[()]"""),
            Regex("""\bmusts\b"""),
            Regex("""\b(?:will|would|used to) (?:can|must)\b"""),
            Regex("""\b(?:stoped|planed|prefered|droped|sliped|grabed|chated)\b"""),
            Regex("""\b(?:taned|triped|slaped|knited|trimed|swaped|driped|humed)\b"""),
            Regex("""\bnot (?:knows|know)\b"""),
        )
        val issues = mutableListOf<String>()
        for (entry in verbs) {
            val conj = FrenchConjugator.conjugate(entry.term, entry.pos) ?: continue
            val en = entry.en.firstOrNull().orEmpty()
            for ((tense, rows) in conj.tenses) {
                for (i in rows.indices) {
                    val gloss = app.ouilearn.core.text.EnglishVerbGloss.translate(en, tense, i)
                    if (gloss.isNullOrBlank()) continue
                    val body = gloss.removePrefix("(that) ")
                    for (pat in badPatterns) {
                        if (pat.containsMatchIn(body)) {
                            issues += "${entry.id} ($en) $tense[$i]: '$gloss'"
                        }
                    }
                    if (tense == VerbTense.Imperatif && "myself!" in gloss) {
                        issues += "${entry.id} ($en) Imperatif[$i]: '$gloss'"
                    }
                }
            }
        }
        assertTrue(issues.isEmpty(), "EnglishVerbGloss issues (${issues.size}):\n${issues.take(25).joinToString("\n")}")
    }

    @Test
    fun otherSpellingsAndAuxiliaries() {
        fun others(verb: String, tense: VerbTense, person: Int) = FrenchConjugator.alternatives(verb, tense, person)
        assertEquals(listOf("paye"), others("payer", VerbTense.Present, 0))
        assertEquals(listOf("payent"), others("payer", VerbTense.Present, 5))
        assertEquals(emptyList(), others("payer", VerbTense.Present, 3))
        assertEquals(listOf("payerais"), others("payer", VerbTense.Conditionnel, 0))
        assertEquals(listOf("me paye"), others("se payer", VerbTense.Present, 0))
        // Verbs in -oyer and -uyer only change the y.
        assertEquals(emptyList(), others("envoyer", VerbTense.Present, 0))
        assertEquals(emptyList(), others("essuyer", VerbTense.Present, 0))
        assertEquals(listOf("assois"), others("asseoir", VerbTense.Present, 0))
        assertEquals(listOf("assoit"), others("asseoir", VerbTense.Present, 2))
        assertEquals(listOf("assoyez"), others("asseoir", VerbTense.Present, 4))
        assertEquals(listOf("assoient"), others("asseoir", VerbTense.Present, 5))
        assertEquals(listOf("assoirai"), others("asseoir", VerbTense.FuturSimple, 0))
        assertEquals(listOf("assoyais"), others("asseoir", VerbTense.Imparfait, 0))
        assertEquals(listOf("assois-toi"), others("s'asseoir", VerbTense.Imperatif, 0))
        // The participle is the same in both.
        assertEquals(emptyList(), others("asseoir", VerbTense.PasseCompose, 0))
        assertEquals(listOf("puis"), others("pouvoir", VerbTense.Present, 0))
        assertEquals(emptyList(), others("pouvoir", VerbTense.Present, 1))
        // Avoir is right for monter only with an object, which the drill's questions don't have.
        assertEquals(emptyList(), others("monter", VerbTense.PasseCompose, 0))
        assertTrue(FrenchConjugator.takesAvoirWithObject("monter"))
        assertFalse(FrenchConjugator.takesAvoirWithObject("aller"))
    }

    @Test
    fun englishPastFormsThatDoubleOrAreIrregular() {
        fun said(gloss: String, tense: VerbTense) = EnglishVerbGloss.translate(gloss, tense, 0)
        assertEquals("I allotted / have allotted", said("to allot", VerbTense.PasseCompose))
        assertEquals("I zigzagged / have zigzagged", said("to zigzag", VerbTense.PasseCompose))
        assertEquals("I have just formatted", said("to format", VerbTense.PasseRecent))
        assertEquals("I sublet / have sublet", said("to sublet", VerbTense.PasseCompose))
        assertEquals("I prepaid / have prepaid", said("to prepay", VerbTense.PasseCompose))
        assertTrue("was frolicking" in EnglishVerbGloss.alsoAccepted("to frolic", VerbTense.Imparfait, 0))
        assertTrue("am incurring" in EnglishVerbGloss.alsoAccepted("to incur", VerbTense.Present, 0))
    }

    @Test
    fun verbsWithFewFormsAreKnownAsSuch() {
        for (verb in listOf("advenir", "résulter", "incomber", "urger")) assertTrue(FrenchConjugator.thirdPersonOnly(verb), verb)
        assertFalse(FrenchConjugator.thirdPersonOnly("venir"))
        assertFalse(FrenchConjugator.thirdPersonOnly("arriver"))
        // « poindre » is hardly used outside « il point » and « poindra », so it is left to the dictionary.
        assertNull(FrenchConjugator.conjugate("poindre"))
        // « renaître » goes like naître, with être, though its compound tenses are hardly used.
        assertEquals("je suis rené", FrenchConjugator.conjugate("renaître")!!.tenses[VerbTense.PasseCompose]!![0].spoken)
        assertTrue(FrenchConjugator.compoundTensesUnused("renaître"))
        assertFalse(FrenchConjugator.compoundTensesUnused("naître"))
    }
}
