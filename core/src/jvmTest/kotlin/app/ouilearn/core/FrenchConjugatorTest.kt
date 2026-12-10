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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.text.WordForms
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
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
        assertNull(FrenchConjugator.conjugate("haïr"))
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

        // Two valid forms that Lexique 3.83 tags under another lemma/POS rather than these verb IDs.
        val lexiqueOmissions = setOf("lx-plaire-verb:plu", "lx-espionner-verb:espionne")
        var supported = 0
        val mismatches = mutableListOf<String>()
        for (entry in entries) {
            val conj = FrenchConjugator.conjugate(entry.term, entry.pos) ?: continue
            supported++
            val lexForms = formsById[entry.id] ?: continue
            // Check 3rd-person singular present and past participle against Lexique whenever Lexique has a broad set of forms.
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
        }
        assertTrue(supported > entries.size * 0.95, "Expected >95% verb coverage, got $supported / ${entries.size}")
        assertTrue(mismatches.isEmpty(), "Conjugator mismatches against Lexique (${mismatches.size}):\n${mismatches.take(30).joinToString("\n")}")
    }
}
