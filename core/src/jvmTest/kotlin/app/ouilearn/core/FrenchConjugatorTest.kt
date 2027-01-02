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
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.core.text.EnglishVerbGloss
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.OtherAuxiliary
import app.ouilearn.core.text.ParticipleWords
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbForm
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

        // Like bouillir, débouillir isn't conjugated like finir.
        assertEquals(listOf("débous", "débous", "débout", "débouillons", "débouillez", "débouillent"), forms("débouillir", VerbTense.Present))
    }

    @Test
    fun anIndirectReflexiveParticipleDoesNotAgree() {
        val complaire = assertNotNull(FrenchConjugator.conjugate("se complaire"))
        assertEquals("se sont complu", complaire.tenses[VerbTense.PasseCompose]!![5].form)
        assertEquals(false, complaire.participleAgrees)
        val lever = assertNotNull(FrenchConjugator.conjugate("se lever"))
        assertEquals("se sont levés", lever.tenses[VerbTense.PasseCompose]!![5].form)
        assertEquals(true, lever.participleAgrees)
        // « elle s'est coltiné la vaisselle »: what agrees is the object, when it comes first.
        for (verb in listOf("se coltiner", "se fader", "se farcir", "se rappeler", "s'arroger", "se demander", "se promettre", "s'adjoindre")) {
            assertEquals(false, FrenchConjugator.conjugate(verb)!!.participleAgrees, verb)
        }
        assertEquals("se sont coltiné", FrenchConjugator.conjugate("se coltiner")!!.tenses[VerbTense.PasseCompose]!![5].form)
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
        assertNull(FrenchConjugator.conjugate("gésir"))
        assertNull(FrenchConjugator.conjugate("pouvoir")!!.tenses[VerbTense.Imperatif])
        assertNull(FrenchConjugator.conjugate("falloir")!!.tenses[VerbTense.Imperatif])
        assertEquals(1, FrenchConjugator.conjugate("neiger")!!.tenses[VerbTense.Present]!!.size)
        assertEquals(listOf("il vente"), FrenchConjugator.conjugate("venter")!!.tenses[VerbTense.Present]!!.map { it.spoken })
        assertEquals("il a venté", FrenchConjugator.conjugate("venter")!!.tenses[VerbTense.PasseCompose]!![0].spoken)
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
    fun irregularVerbsOfTheDecks() {
        fun forms(verb: String, tense: VerbTense) = FrenchConjugator.conjugate(verb)!!.tenses[tense]!!.map { it.form }
        fun participle(verb: String) = FrenchConjugator.conjugate(verb)!!.pastParticiple

        assertEquals(listOf("hais", "hais", "hait", "haïssons", "haïssez", "haïssent"), forms("haïr", VerbTense.Present))
        assertEquals("je hais", FrenchConjugator.conjugate("haïr")!!.tenses[VerbTense.Present]!![0].spoken)
        assertEquals("je hume", FrenchConjugator.conjugate("humer")!!.tenses[VerbTense.Present]!![0].spoken)
        assertEquals(listOf("haïs", "haïs", "haït", "haïmes", "haïtes", "haïrent"), forms("haïr", VerbTense.PasseSimple))
        assertEquals("haït", forms("haïr", VerbTense.SubjonctifImparfait)[2])
        assertEquals(listOf("bous", "bous", "bout", "bouillons", "bouillez", "bouillent"), forms("bouillir", VerbTense.Present))
        assertEquals(listOf("croîs", "croîs", "croît", "croissons", "croissez", "croissent"), forms("croître", VerbTense.Present))
        assertEquals(listOf("crûs", "crûs", "crût", "crûmes", "crûtes", "crûrent"), forms("croître", VerbTense.PasseSimple))
        assertEquals(listOf("accrus", "accrus", "accrut", "accrûmes", "accrûtes", "accrurent"), forms("accroître", VerbTense.PasseSimple))
        assertEquals("décroît", forms("décroître", VerbTense.Present)[2])
        assertEquals(listOf("émeus", "émeus", "émeut", "émouvons", "émouvez", "émeuvent"), forms("émouvoir", VerbTense.Present))
        assertEquals(listOf("émus", "émus", "émut", "émûmes", "émûtes", "émurent"), forms("émouvoir", VerbTense.PasseSimple))
        assertEquals(listOf("ému", "promu", "mû"), listOf("émouvoir", "promouvoir", "mouvoir").map(::participle))
        assertEquals(listOf("luis", "luis", "luit", "luisons", "luisez", "luisent"), forms("luire", VerbTense.Present))
        assertEquals(listOf("lui", "relui", "nui", "conduit"), listOf("luire", "reluire", "nuire", "conduire").map(::participle))
        assertEquals(listOf("maudis", "maudis", "maudit", "maudissons", "maudissez", "maudissent"), forms("maudire", VerbTense.Present))
        assertEquals(listOf("distrais", "distrais", "distrait", "distrayons", "distrayez", "distraient"), forms("distraire", VerbTense.Present))
        assertEquals(listOf("extraie", "extraies", "extraie", "extrayions", "extrayiez", "extraient"), forms("extraire", VerbTense.Subjonctif))
        assertEquals(listOf("dissous", "dissous", "dissout", "dissolvons", "dissolvez", "dissolvent"), forms("dissoudre", VerbTense.Present))
        assertEquals("rassieds-toi", forms("se rasseoir", VerbTense.Imperatif)[0])
        assertEquals("reveuille", forms("revouloir", VerbTense.Subjonctif)[0])
        assertEquals("revaudrai", forms("revaloir", VerbTense.FuturSimple)[0])
        assertEquals(listOf("circoncis", "circoncis", "circoncit", "circoncîmes", "circoncîtes", "circoncirent"), forms("circoncire", VerbTense.PasseSimple))
        assertEquals("défaillirai", forms("défaillir", VerbTense.FuturSimple)[0])
        assertEquals("asservissons", forms("asservir", VerbTense.Present)[3])

        // No passé simple, so no imparfait du subjonctif either.
        for (verb in listOf("traire", "distraire", "extraire", "soustraire", "foutre", "dissoudre", "absoudre", "clore", "frire", "paître")) {
            val tenses = FrenchConjugator.conjugate(verb)!!.tenses
            assertNull(tenses[VerbTense.PasseSimple], verb)
            assertNull(tenses[VerbTense.SubjonctifImparfait], verb)
        }
        // The agreements a text can use: « absoute », « crue », « mue ».
        assertTrue(FrenchConjugator.wordForms("absoudre").containsAll(listOf("absous", "absoute", "absoutes")))
        assertFalse("absouse" in FrenchConjugator.wordForms("absoudre"))
        assertTrue(FrenchConjugator.wordForms("croître").containsAll(listOf("crû", "crue", "crus", "crues")))
        assertTrue(FrenchConjugator.wordForms("mouvoir").containsAll(listOf("mû", "mue", "mus")))
    }

    @Test
    fun defectiveVerbsShowOnlyWhatIsUsed() {
        val faillir = FrenchConjugator.conjugate("faillir")!!
        assertEquals(
            listOf(
                VerbTense.PasseCompose, VerbTense.FuturSimple, VerbTense.PlusQueParfait, VerbTense.Conditionnel,
                VerbTense.ConditionnelPasse, VerbTense.FuturAnterieur, VerbTense.SubjonctifPasse, VerbTense.PasseSimple,
                VerbTense.PasseAnterieur, VerbTense.SubjonctifImparfait, VerbTense.SubjonctifPlusQueParfait,
            ),
            faillir.tenses.keys.toList(),
        )
        assertEquals("j’ai failli", faillir.tenses[VerbTense.PasseCompose]!![0].spoken)

        // « il frit », but no nous, vous or ils: a blank line, which the table leaves out.
        val frire = FrenchConjugator.conjugate("frire")!!.tenses
        assertEquals(listOf("fris", "fris", "frit", "", "", ""), frire.getValue(VerbTense.Present).map { it.form })
        assertEquals(listOf("fris", "", ""), frire.getValue(VerbTense.Imperatif).map { it.form })
        assertNull(frire[VerbTense.Imparfait])
        assertEquals("", FrenchConjugator.conjugate("frire")!!.tenses.getValue(VerbTense.Present)[3].spoken)

        val clore = FrenchConjugator.conjugate("clore")!!.tenses
        assertEquals("clôt", clore.getValue(VerbTense.Present)[2].form)
        assertNull(clore[VerbTense.Imparfait])
        assertTrue("clot" in FrenchConjugator.wordForms("clore"))

        // No past participle in use, so no compound tenses: « paître », and « seoir » in its sense of « convenir ».
        for (verb in listOf("paître", "seoir")) {
            val table = FrenchConjugator.conjugate(verb)!!
            assertEquals("", table.pastParticiple, verb)
            assertNull(table.tenses[VerbTense.PasseCompose], verb)
            assertFalse(VerbForm.InfinitifPasse in table.otherForms, verb)
        }
        assertEquals("ils paissent", FrenchConjugator.conjugate("paître")!!.tenses.getValue(VerbTense.Present)[5].spoken)
        // « il forfait à l'honneur », « il a forfait », and nothing else.
        val forfaire = FrenchConjugator.conjugate("forfaire")!!.tenses
        assertEquals(listOf("forfais", "forfais", "forfait", "", "", ""), forfaire.getValue(VerbTense.Present).map { it.form })
        for (tense in listOf(VerbTense.Imparfait, VerbTense.FuturSimple, VerbTense.Subjonctif, VerbTense.PasseSimple)) assertNull(forfaire[tense], "$tense")
        assertEquals("j’ai forfait", forfaire.getValue(VerbTense.PasseCompose)[0].spoken)
        // Only the infinitive and the compound tenses.
        val depourvoir = FrenchConjugator.conjugate("dépourvoir")!!
        assertNull(depourvoir.tenses[VerbTense.Present])
        assertNull(depourvoir.tenses[VerbTense.FuturProche])
        assertEquals("il a dépourvu", depourvoir.tenses.getValue(VerbTense.PasseCompose)[2].spoken)

        // Third person only: the other persons are blank and there is no imperative.
        for (verb in listOf("échoir", "éclore", "seoir", "ensuivre", "résulter")) {
            val table = FrenchConjugator.conjugate(verb)!!
            assertTrue(FrenchConjugator.thirdPersonOnly(verb), verb)
            assertNull(table.tenses[VerbTense.Imperatif], verb)
            val present = table.tenses.getValue(VerbTense.Present)
            assertEquals(listOf(2, 5), present.indices.filter { present[it].form.isNotBlank() }, verb)
        }
        assertEquals("il sied", FrenchConjugator.conjugate("seoir")!!.tenses.getValue(VerbTense.Present)[2].spoken)
        assertEquals("qu’il siée", FrenchConjugator.conjugate("seoir")!!.tenses.getValue(VerbTense.Subjonctif)[2].spoken)
        assertNull(FrenchConjugator.conjugate("seoir")!!.tenses[VerbTense.FuturProche])
        assertEquals("il est échu", FrenchConjugator.conjugate("échoir")!!.tenses.getValue(VerbTense.PasseCompose)[2].spoken)
        assertEquals(listOf("éclot"), FrenchConjugator.alternatives("éclore", VerbTense.Present, 2))
        assertEquals("ils sont éclos", FrenchConjugator.conjugate("éclore")!!.tenses.getValue(VerbTense.PasseCompose)[5].spoken)
        // « s'ensuivre » takes se whatever the card writes.
        val ensuivre = FrenchConjugator.conjugate("ensuivre")!!
        assertTrue(ensuivre.reflexive)
        assertEquals("il s’ensuit", ensuivre.tenses.getValue(VerbTense.Present)[2].spoken)
        assertEquals("il s’est ensuivi", ensuivre.tenses.getValue(VerbTense.PasseCompose)[2].spoken)
        // « choir »: « nous choyons » is out of use and spelled like « choyer », but « qu'il chût » is still written.
        val choir = FrenchConjugator.conjugate("choir")!!
        assertEquals(listOf(0, 1, 2, 5), choir.tenses.getValue(VerbTense.Present).let { p -> p.indices.filter { p[it].form.isNotBlank() } })
        assertEquals("qu’il chût", choir.tenses.getValue(VerbTense.SubjonctifImparfait)[2].spoken)
        assertFalse(FrenchConjugator.wordForms("choir").contains("choyons"))

        // Every form of every person stays in the word forms, for texts that use them.
        assertTrue(FrenchConjugator.wordForms("échoir").containsAll(listOf("échoit", "échut", "échût", "échoirait")))
        assertTrue(FrenchConjugator.wordForms("rasseoir").containsAll(listOf("rasseyaient", "rassirent", "rassoient", "rassoyait")))
        assertTrue(FrenchConjugator.wordForms("ensuivre").contains("ensuivies"))
    }

    @Test
    fun participleWordsAreCardsSpelledUnlikeTheParticiple() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }
            .first { File(it, "forms.json").isFile }
        val cards = listOf("core.json", "frequency.json", "topics.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries
        }.associateBy { it.id }
        for ((verbId, wordIds) in ParticipleWords.all) {
            val verb = assertNotNull(cards[verbId], verbId)
            assertTrue(verb.pos.orEmpty().startsWith("verb"), verbId)
            val participle = assertNotNull(FrenchConjugator.conjugate(verb.term, verb.pos)).presentParticiple
            assertTrue(participle.isNotEmpty(), verbId)
            assertEquals(1, wordIds.map { cards.getValue(it).term }.distinct().size, verbId)
            for (wordId in wordIds) {
                val word = assertNotNull(cards[wordId], wordId)
                assertTrue(word.pos in setOf("adjectif", "nom"), wordId)
                assertTrue(word.term != participle && word.term.endsWith("nt"), "$wordId: ${word.term}, $participle")
                assertEquals(verbId, ParticipleWords.verbOf(wordId))
            }
        }
        assertEquals(listOf("lx-fatigant-adj"), ParticipleWords.wordsOf("lx-fatiguer-verb"))
        assertEquals("sachant", FrenchConjugator.conjugate("savoir", "verbe")?.presentParticiple)
        assertNull(ParticipleWords.verbOf("lx-violent-adj"))
    }

    @Test
    fun bundledDeckVerbsMatchLexiqueForms() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }
            .first { File(it, "forms.json").isFile }
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val entries = listOf("core.json", "frequency.json", "topics.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries
        }.filter { it.pos.orEmpty().lowercase().startsWith("verb") }

        // Spellings Lexique has that the conjugator doesn't make: older ones with a hyphen, « eussé-je »,
        // the plural of « pleuvoir » (« les coups pleuvent »), « tu ventas », three slips of its own, the passé simple of
        // « dépourvoir », which is only used in the infinitive and the compound tenses, and « sis », the
        // participle of « seoir » in its legal sense of « situé », not its sense of « convenir ».
        // « Chuis » is « je suis » as it is said.
        val onlyInLexique = setOf(
            "eussé", "co-signons", "dépucèle", "dépucèles", "empaquète", "neigeasse", "pleuvaient", "pleuvent", "pleuvront",
            "re-contacte", "re-contactent", "re-contacter", "re-contacterai", "re-diffuses", "re-penser", "re-programmée",
            "re-vérifier", "re-veux", "sousestimer", "dépourvut", "sis", "sise", "ventas", "chuis",
        )
        var supported = 0
        var checked = 0
        val mismatches = mutableListOf<String>()
        for (entry in entries) {
            val made = FrenchConjugator.wordForms(entry.term)
            if (made.isEmpty()) continue
            supported++
            val infinitive = entry.term.substringAfterLast(' ').substringAfterLast('\'').substringAfterLast('’')
            for (form in forms.of(entry.id)) {
                checked++
                if (form !in made && form != infinitive && form !in onlyInLexique) mismatches += "${entry.term}: $form"
            }
        }
        assertTrue(supported > entries.size * 0.95, "Expected >95% verb coverage, got $supported / ${entries.size}")
        assertTrue(checked > 60_000, "only $checked forms checked")
        assertTrue(mismatches.isEmpty(), "Lexique forms the conjugator doesn't make (${mismatches.size}):\n${mismatches.take(30).joinToString("\n")}")
    }

    @Test
    fun everyOneWordFormOfAVerb() {
        fun forms(verb: String) = FrenchConjugator.wordForms(verb)
        assertTrue(forms("parler").containsAll(listOf("parle", "parlions", "parlerai", "parlâmes", "parlèrent", "parlant", "parlé", "parlées")))
        // The imparfait du subjonctif comes from the passé simple, with a circumflex in the third person.
        assertTrue(forms("parler").containsAll(listOf("parlasse", "parlasses", "parlât", "parlassions", "parlassiez", "parlassent")))
        assertTrue(forms("finir").containsAll(listOf("finisse", "finît", "finissent")))
        assertTrue(forms("venir").containsAll(listOf("vinsse", "vînt", "vinssent")))
        assertTrue(forms("tenir").contains("tînt"))
        assertTrue(forms("être").containsAll(listOf("fusse", "fût", "fussent")))
        assertTrue(forms("avoir").containsAll(listOf("eusse", "eût", "eussent")))
        assertTrue(forms("savoir").contains("sût"))
        assertTrue(forms("pouvoir").containsAll(listOf("pût", "puis")))
        assertTrue(forms("voir").contains("vît"))
        assertTrue(forms("faire").contains("fît"))
        assertTrue(forms("s'envoler").containsAll(listOf("envolâmes", "envolât")))
        assertEquals(setOf("fallût"), forms("falloir").filter { it.endsWith("ût") }.toSet())
        // The second spellings the trainer accepts, and the agreements of « dû ».
        assertTrue(forms("payer").containsAll(listOf("paie", "paye", "paierai", "payerai")))
        assertTrue(forms("asseoir").containsAll(listOf("assieds", "assois")))
        assertTrue(forms("devoir").containsAll(listOf("dû", "due", "dus", "dues")))
        assertTrue("dûe" !in forms("devoir"))
        // A verb the conjugator doesn't know, and a card that isn't one verb.
        assertEquals(emptySet(), forms("gésir"))
        assertEquals(emptySet(), forms("faillir + infinitif"))
    }

    @Test
    fun theImparfaitDuSubjonctifIsATense() {
        fun line(verb: String, person: Int) = FrenchConjugator.conjugate(verb)!!.tenses[VerbTense.SubjonctifImparfait]!![person]
        assertEquals("parlasse", line("parler", 0).form)
        assertEquals("que je parlasse", line("parler", 0).spoken)
        assertEquals("parlât", line("parler", 2).form)
        assertEquals("qu’il parlât", line("parler", 2).spoken)
        assertEquals("vinssions", line("venir", 3).form)
        assertEquals("fussiez", line("être", 4).form)
        assertEquals("eussent", line("avoir", 5).form)
        assertEquals("me levasse", line("se lever", 0).form)
        assertEquals("qu’il fallût", FrenchConjugator.conjugate("falloir")!!.tenses[VerbTense.SubjonctifImparfait]!!.single().spoken)
        assertEquals("(that) I spoke", app.ouilearn.core.text.EnglishVerbGloss.translate("to speak", VerbTense.SubjonctifImparfait, 0))
        assertEquals("(that) he / she / one could", app.ouilearn.core.text.EnglishVerbGloss.translate("can, to be able to", VerbTense.SubjonctifImparfait, 2))
    }

    @Test
    fun thePasseAnterieurAndThePlusQueParfaitDuSubjonctif() {
        fun line(verb: String, tense: VerbTense, person: Int) = FrenchConjugator.conjugate(verb)!!.tenses[tense]!![person].spoken
        assertEquals("j’eus parlé", line("parler", VerbTense.PasseAnterieur, 0))
        assertEquals("nous eûmes fini", line("finir", VerbTense.PasseAnterieur, 3))
        assertEquals("il fut parti", line("partir", VerbTense.PasseAnterieur, 2))
        assertEquals("ils furent venus", line("venir", VerbTense.PasseAnterieur, 5))
        assertEquals("je me fus levé", line("se lever", VerbTense.PasseAnterieur, 0))
        assertEquals("que j’eusse parlé", line("parler", VerbTense.SubjonctifPlusQueParfait, 0))
        assertEquals("qu’il eût parlé", line("parler", VerbTense.SubjonctifPlusQueParfait, 2))
        assertEquals("que nous fussions partis", line("partir", VerbTense.SubjonctifPlusQueParfait, 3))
        assertEquals("qu’il se fût levé", line("se lever", VerbTense.SubjonctifPlusQueParfait, 2))
        assertEquals("il eut fallu", FrenchConjugator.conjugate("falloir")!!.tenses[VerbTense.PasseAnterieur]!!.single().spoken)
        val almost = "to almost do something"
        assertEquals("I almost did something / have almost done something", app.ouilearn.core.text.EnglishVerbGloss.translate(almost, VerbTense.PasseCompose, 0))
        assertEquals("he / she / one almost did something / has almost done something", app.ouilearn.core.text.EnglishVerbGloss.translate(almost, VerbTense.PasseCompose, 2))
        assertEquals("they had almost done something", app.ouilearn.core.text.EnglishVerbGloss.translate(almost, VerbTense.PlusQueParfait, 5))
        assertEquals("we will almost do something", app.ouilearn.core.text.EnglishVerbGloss.translate(almost, VerbTense.FuturSimple, 3))
        assertEquals("(that) you have almost done something", app.ouilearn.core.text.EnglishVerbGloss.translate(almost, VerbTense.SubjonctifPasse, 1))
        assertEquals("to have almost done something", app.ouilearn.core.text.EnglishVerbGloss.otherForm(almost, VerbForm.InfinitifPasse))
        assertEquals("having almost done something", app.ouilearn.core.text.EnglishVerbGloss.otherForm(almost, VerbForm.ParticipePasseCompose))
        assertEquals("I had spoken", app.ouilearn.core.text.EnglishVerbGloss.translate("to speak", VerbTense.PasseAnterieur, 0))
        assertEquals("(that) I had spoken", app.ouilearn.core.text.EnglishVerbGloss.translate("to speak", VerbTense.SubjonctifPlusQueParfait, 0))
        // The auxiliary is « avoir » or « être » in the passé simple and the imparfait du subjonctif, as the conjugator has them.
        for ((compound, simple) in listOf(VerbTense.PasseAnterieur to VerbTense.PasseSimple, VerbTense.SubjonctifPlusQueParfait to VerbTense.SubjonctifImparfait)) {
            for ((verb, auxiliary) in listOf("chanter" to "avoir", "tomber" to "être")) {
                val made = FrenchConjugator.conjugate(verb)!!.tenses[compound]!!.map { it.form.substringBefore(' ') }
                assertEquals(FrenchConjugator.conjugate(auxiliary)!!.tenses[simple]!!.map { it.form }, made, "$verb $compound")
            }
        }
        // The table shows the literary tenses together, after the others.
        assertEquals(
            listOf(VerbTense.PasseSimple, VerbTense.PasseAnterieur, VerbTense.SubjonctifImparfait, VerbTense.SubjonctifPlusQueParfait),
            FrenchConjugator.conjugate("parler")!!.tenses.keys.toList().takeLast(4),
        )
    }

    @Test
    fun theFormsThatTakeNoSubject() {
        fun forms(verb: String) = FrenchConjugator.conjugate(verb)!!.otherForms.values.toList()
        assertEquals(listOf("avoir parlé", "parlant", "ayant parlé", "en parlant"), forms("parler"))
        assertEquals(listOf("être parti", "partant", "étant parti", "en partant"), forms("partir"))
        assertEquals(listOf("s’être levé", "se levant", "s’étant levé", "en se levant"), forms("se lever"))
        assertEquals(listOf("s’être assis", "s’asseyant", "s’étant assis", "en s’asseyant"), forms("s'asseoir"))
        assertEquals(listOf("s’être habillé", "s’habillant", "s’étant habillé", "en s’habillant"), forms("s'habiller"))
        assertEquals(listOf("avoir eu", "ayant", "ayant eu", "en ayant"), forms("avoir"))
        assertEquals(listOf("avoir été", "étant", "ayant été", "en étant"), forms("être"))
        // « falloir » has no present participle, and « renaître » no compound tenses.
        assertEquals(listOf("avoir fallu", "ayant fallu"), forms("falloir"))
        assertEquals(listOf("renaissant", "en renaissant"), forms("renaître"))
        fun english(gloss: String) = app.ouilearn.core.text.VerbForm.entries.map { app.ouilearn.core.text.EnglishVerbGloss.otherForm(gloss, it) }
        assertEquals(listOf("to have spoken", "speaking", "having spoken", "while speaking"), english("to speak"))
        assertEquals(listOf("to have given up", "giving up", "having given up", "while giving up"), english("to give up"))
        assertEquals("to have got up", app.ouilearn.core.text.EnglishVerbGloss.otherForm("to get up", app.ouilearn.core.text.VerbForm.InfinitifPasse))
        assertEquals(
            "having gotten up",
            app.ouilearn.core.text.EnglishVerbGloss.otherForm("to get up", app.ouilearn.core.text.VerbForm.ParticipePasseCompose, app.ouilearn.core.english.EnglishVariant.US),
        )
        assertEquals(listOf("to have been able to", "being able to", "having been able to", "while being able to"), english("can, to be able to"))
        assertEquals(listOf("to have been", "being", "having been", "while being"), english("to be"))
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
        assertEquals("he / she / one behaves", gloss.translate("to behave (se comporter)", VerbTense.Present, 2))
        assertEquals("I behaved / have behaved", gloss.translate("to behave", VerbTense.PasseCompose, 0))
        assertEquals("I became / have become", gloss.translate("to become", VerbTense.PasseCompose, 0))
        assertEquals("I bid / have bid", gloss.translate("to bid", VerbTense.PasseCompose, 0))
        assertEquals("he / she / one focuses", gloss.translate("to focus", VerbTense.Present, 2))
        assertEquals("he / she / one passes", gloss.translate("to pass", VerbTense.Present, 2))
        assertEquals("I got stuck / have got stuck", gloss.translate("(s'enliser) to get stuck", VerbTense.PasseCompose, 0))
        for (variant in listOf(EnglishVariant.US, EnglishVariant.Canada)) {
            assertEquals("I got stuck / have gotten stuck", gloss.translate("(s'enliser) to get stuck", VerbTense.PasseCompose, 0, variant = variant))
            assertEquals("I forgot / have forgotten", gloss.translate("to forget", VerbTense.PasseCompose, 0, variant = variant))
        }
        // An object in the middle of the verb stays: "I get used to" would be « je m'habitue à ».
        assertEquals("I get someone used to", gloss.translate("(habituer à) to get (someone) used to", VerbTense.Present, 0))
        assertEquals("I speak a language badly", gloss.translate("to speak (a language) badly", VerbTense.Present, 0))
        assertEquals("I breathe life into", gloss.translate("to breathe (life, courage) into", VerbTense.Present, 0))
        assertEquals("I go home", gloss.translate("to go (back) home", VerbTense.Present, 0))
        assertEquals("I escape", gloss.translate("to escape (from)", VerbTense.Present, 0))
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
            Regex("""(?<![A-Za-z])one['’]s\b"""),
        )
        val issues = mutableListOf<String>()
        for (entry in verbs) {
            val verb = app.ouilearn.core.conjugation.VerbSenses.conjugated(entry.en, entry.term)
            val conj = FrenchConjugator.conjugate(verb, entry.pos) ?: continue
            // The verb's page shows the meaning the drill asks.
            val en = app.ouilearn.core.conjugation.ConjugationVerb.glossFor(entry.en, verb) ?: continue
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
        // « raieraient » has « raie » twice; only the stem changes.
        assertEquals(listOf("rayeraient"), others("rayer", VerbTense.Conditionnel, 5))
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
        assertEquals(listOf("veux"), others("vouloir", VerbTense.Imperatif, 0))
        assertEquals(listOf("voulez"), others("vouloir", VerbTense.Imperatif, 2))
        // Avoir is right for monter only with an object, which the drill's questions don't have.
        assertEquals(emptyList(), others("monter", VerbTense.PasseCompose, 0))
        // The 1990 reform writes « dissout » to match « dissoute ».
        assertEquals(listOf("a dissout"), others("dissoudre", VerbTense.PasseCompose, 2))
        assertEquals(listOf("ai absout"), others("absoudre", VerbTense.PasseCompose, 0))
        assertTrue(FrenchConjugator.wordForms("absoudre").containsAll(listOf("absout", "absouts")))
        // « Tire la chevillette, la bobinette cherra. »
        assertEquals(listOf("cherra"), others("choir", VerbTense.FuturSimple, 2))
        assertEquals(listOf("décherrions"), others("déchoir", VerbTense.Conditionnel, 3))
        assertEquals(listOf("écherront"), others("échoir", VerbTense.FuturSimple, 5))
        assertEquals(emptyList(), others("choir", VerbTense.FuturProche, 2))
        assertTrue(FrenchConjugator.wordForms("choir").containsAll(listOf("choira", "cherra", "cherrait")))
    }

    @Test
    fun aVerbSaysWhenItTakesTheOtherAuxiliary() {
        assertEquals(OtherAuxiliary.WithObject, FrenchConjugator.otherAuxiliary("monter"))
        assertEquals(OtherAuxiliary.Movement, FrenchConjugator.otherAuxiliary("repasser"))
        for (verb in listOf("disparaître", "choir", "déchoir", "résulter", "surgir", "demeurer")) {
            assertEquals(OtherAuxiliary.Either, FrenchConjugator.otherAuxiliary(verb), verb)
        }
        for (verb in listOf("aller", "manger", "convenir", "se monter")) assertNull(FrenchConjugator.otherAuxiliary(verb), verb)
        // The table of « se monter » has être alone.
        assertNull(FrenchConjugator.conjugate("se monter")!!.otherAuxiliary)
        assertEquals(OtherAuxiliary.WithObject, FrenchConjugator.conjugate("monter")!!.otherAuxiliary)
        assertEquals("il est demeuré", FrenchConjugator.conjugate("demeurer")!!.tenses[VerbTense.PasseCompose]!![2].spoken.replace("il / elle / on / iel", "il"))
    }

    @Test
    fun aParticipleAgreesAsItIsSpelled() {
        assertEquals(listOf("fini", "finie", "finis", "finies"), FrenchConjugator.agreedParticiples("fini"))
        assertEquals(listOf("pris", "prise", "pris", "prises"), FrenchConjugator.agreedParticiples("pris"))
        assertEquals(listOf("mû", "mue", "mus", "mues"), FrenchConjugator.agreedParticiples("mû"))
        assertEquals(listOf("dissous", "dissoute", "dissous", "dissoutes"), FrenchConjugator.agreedParticiples("dissous"))
        assertEquals("se sont mus", FrenchConjugator.conjugate("se mouvoir")!!.tenses[VerbTense.PasseCompose]!![5].form)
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
        assertEquals("I dispelled / have dispelled", said("to dispel", VerbTense.PasseCompose))
        assertEquals("I trod / have trodden", said("to tread", VerbTense.PasseCompose))
        assertEquals("I abhorred / have abhorred", said("to abhor", VerbTense.PasseCompose))
        assertEquals("I breastfed / have breastfed", said("to breastfeed", VerbTense.PasseCompose))
        assertEquals("I machine-gunned / have machine-gunned", said("to machine-gun", VerbTense.PasseCompose))
        assertEquals("I had unzipped", said("to unzip", VerbTense.PlusQueParfait))
        assertEquals("I had arisen", said("to arise", VerbTense.PlusQueParfait))
        assertEquals("I labelled / have labelled", said("to label", VerbTense.PasseCompose))
        assertEquals("I labeled / have labeled", EnglishVerbGloss.translate("to label", VerbTense.PasseCompose, 0, variant = EnglishVariant.US))
        assertEquals("he / she / one boos", EnglishVerbGloss.translate("to boo", VerbTense.Present, 2))
        assertEquals("he / she / one goes", EnglishVerbGloss.translate("to go", VerbTense.Present, 2))
    }

    @Test
    fun onesBecomesTheSubjectsOwn() {
        assertEquals("I change my mind", EnglishVerbGloss.translate("to change one's mind", VerbTense.Present, 0))
        assertEquals("they changed their mind / have changed their mind", EnglishVerbGloss.translate("to change one's mind", VerbTense.PasseCompose, 5))
        assertEquals("let’s change our mind!", EnglishVerbGloss.translate("to change one's mind", VerbTense.Imperatif, 1))
        assertEquals("I do someone's hair", EnglishVerbGloss.translate("to do someone's hair", VerbTense.Present, 0))
        assertTrue("was changing my mind" in EnglishVerbGloss.alsoAccepted("to change one's mind", VerbTense.Imparfait, 0))
    }

    @Test
    fun verbsWithFewFormsAreKnownAsSuch() {
        for (verb in listOf("advenir", "résulter", "incomber", "urger", "boumer")) assertTrue(FrenchConjugator.thirdPersonOnly(verb), verb)
        assertFalse(FrenchConjugator.thirdPersonOnly("venir"))
        assertFalse(FrenchConjugator.thirdPersonOnly("arriver"))
        // « poindre » is hardly used outside « il point » and « poindra », so it is left to the dictionary.
        assertNull(FrenchConjugator.conjugate("poindre"))
        // « renaître » goes like naître, with être, though its compound tenses are hardly used.
        assertEquals("je suis rené", FrenchConjugator.conjugate("renaître")!!.tenses[VerbTense.PasseCompose]!![0].spoken)
        assertTrue(FrenchConjugator.compoundTensesUnused("renaître"))
        assertFalse(FrenchConjugator.compoundTensesUnused("naître"))
    }

    @Test
    fun pastParticipleIsTheOneTheTablesGive() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }.first { File(it, "lessons.json").isFile }
        val terms = listOf("core.json", "frequency.json", "topics.json")
            .flatMap { DeckParser.parse(File(deckDir, it).readText()).entries }
            .filter { it.pos.orEmpty().startsWith("verb") }.map { it.term } + listOf("se lever", "s'asseoir", "", "aller / venir", "avoir (à)")
        assertTrue(terms.size > 3000)
        for (term in terms) assertEquals(FrenchConjugator.conjugate(term, "verbe")?.pastParticiple, FrenchConjugator.pastParticiple(term), term)
    }

    @Test
    fun anOwlsCallDoesNotElide() {
        assertEquals("je hulule", FrenchConjugator.conjugate("hululer")!!.tenses.getValue(VerbTense.Present).first().spoken)
    }

    @Test
    fun falloirHasNoRecentPast() {
        val falloir = FrenchConjugator.conjugate("falloir")!!.tenses
        assertEquals("il va falloir", falloir.getValue(VerbTense.FuturProche).single().spoken)
        assertTrue(VerbTense.PasseRecent !in falloir)
    }
}
