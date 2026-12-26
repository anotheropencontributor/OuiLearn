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

package app.ouilearn.core.conjugation

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import kotlin.random.Random

/** The forms a beginner chooses from instead of typing one. */
internal object ConjugationOptions {
    private const val WRONG = 2

    /** The wrong persons come from this many that look most like the right form. */
    private const val CLOSEST = 3

    /**
     * The right form for [question] among two others of the same verb, in any order, or null when the verb
     * hasn't got two. The others are what a learner takes for it: the same tense for someone else
     * (« manges » or « mangent » for « je mange »), and the same person in a tense that is easily mixed up
     * with it, one they have [practised] where there is one: « parlerais » says little to someone who hasn't
     * met the conditionnel. While only the present is practised, both are in the present.
     *
     * The subject stands in the question, so the forms come without one: « nous mangez » isn't French.
     */
    fun of(question: ConjugationQuestion, practised: Set<VerbTense>, thirdPersonOnly: Boolean, random: Random): List<String>? {
        val table = FrenchConjugator.conjugate(question.infinitive) ?: return null
        val lines = table.tenses[question.tense] ?: return null
        val right = lines.getOrNull(question.person)?.form?.takeIf { it.isNotBlank() } ?: return null

        // An answer that counts can't stand among the wrong ones: « il mange » is right for the subjonctif too.
        fun wrong(form: String?) = form != null && form.isNotBlank() && ConjugationDrill.check(question, form) == ConjugationResult.Wrong

        fun inOther(tenses: List<VerbTense>) = tenses.mapNotNull { tense ->
            ConjugationDrill.samePerson(question.tense, question.person, tense, lines.size)?.let { table.tenses[tense]?.getOrNull(it)?.form }
        }.filter(::wrong).distinct()

        val persons = lines.indices.filter { !thirdPersonOnly || it in ConjugationDrill.THIRD_PERSONS }.map { lines[it].form }
            .filter(::wrong).distinct().sortedBy { AnswerChecker.levenshtein(right, it) }.take(CLOSEST).shuffled(random)
        val close = MIXED_UP.getValue(question.tense)
        val met = inOther(close.filter { it in practised })
        val tenses = met.ifEmpty { if (question.tense == VerbTense.Present) met else inOther(close) }.shuffled(random)
        // « Il faut » has one person, and « résulter » two.
        val wrong = (tenses.take(1) + persons + tenses.drop(1) + inOther(close)).distinct().take(WRONG)
        return if (wrong.size < WRONG) null else (wrong + right).shuffled(random)
    }

    /** The tenses whose forms look like those of another, or stand where a learner would put it. */
    private val MIXED_UP: Map<VerbTense, List<VerbTense>> = VerbTense.entries.associateWith { tense ->
        when (tense) {
            VerbTense.Present -> listOf(VerbTense.Imparfait, VerbTense.Subjonctif, VerbTense.FuturSimple)
            VerbTense.PasseCompose -> listOf(VerbTense.Imparfait, VerbTense.PlusQueParfait)
            VerbTense.Imparfait -> listOf(VerbTense.PasseCompose, VerbTense.Conditionnel)
            VerbTense.FuturProche -> listOf(VerbTense.PasseRecent, VerbTense.Present)
            VerbTense.FuturSimple -> listOf(VerbTense.Conditionnel, VerbTense.FuturProche)
            VerbTense.PlusQueParfait -> listOf(VerbTense.PasseCompose, VerbTense.ConditionnelPasse)
            VerbTense.Conditionnel -> listOf(VerbTense.FuturSimple, VerbTense.Imparfait)
            VerbTense.ConditionnelPasse -> listOf(VerbTense.FuturAnterieur, VerbTense.PlusQueParfait)
            VerbTense.FuturAnterieur -> listOf(VerbTense.ConditionnelPasse, VerbTense.FuturSimple)
            VerbTense.Subjonctif -> listOf(VerbTense.Present, VerbTense.Imparfait)
            VerbTense.SubjonctifPasse -> listOf(VerbTense.PasseCompose, VerbTense.PlusQueParfait)
            VerbTense.Imperatif -> listOf(VerbTense.Present, VerbTense.Subjonctif)
            VerbTense.PasseRecent -> listOf(VerbTense.FuturProche, VerbTense.PasseCompose)
            VerbTense.PasseSimple -> listOf(VerbTense.Imparfait, VerbTense.PasseCompose)
            VerbTense.PasseAnterieur -> listOf(VerbTense.PlusQueParfait, VerbTense.PasseSimple)
            VerbTense.SubjonctifImparfait -> listOf(VerbTense.PasseSimple, VerbTense.Subjonctif)
            VerbTense.SubjonctifPlusQueParfait -> listOf(VerbTense.SubjonctifPasse, VerbTense.PlusQueParfait)
        }
    }
}
