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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.ConjugatedLine
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.core.text.EnglishVerbGloss
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbConjugation
import app.ouilearn.core.text.VerbTense

/** Where the verb of the day comes from, which its heading says. */
enum class VerbSource { Own, Common, Irregular }

/** The verb Conjugation writes out in full, a different one each day, from the learner's own cards where it can. */
object VerbOfTheDay {
    /**
     * The verb for [day] and where it comes from, or null when there is none. Up to A2 it is one of the cards the
     * learner has [started], or else a [common] one. From B1 it is an irregular verb of their [level], from B2 also of
     * the one below, and not one that follows another verb of its own level or an easier one, as « remettre » follows
     * « mettre ». It is from their own cards once those last a week, and from [every] verb until then.
     */
    fun choose(every: List<ConjugationVerb>, started: Set<String>, common: List<ConjugationVerb>, level: Level, day: Long): Pair<ConjugationVerb, VerbSource>? {
        if (level >= Level.B1) {
            // The irregular verbs of A2 are common ones too, such as « tenir » and « recevoir ».
            val near = setOf(level, maxOf(Level.B1, Level.entries[level.ordinal - 1]))
            val irregular = every.filter { FrenchConjugator.isIrregular(it.infinitive) }.let { verbs ->
                verbs.filter { verb ->
                    verb.level in near && isWhole(verb.infinitive) &&
                        FrenchConjugator.modelOf(verb.infinitive, verbs.filter { it.level <= verb.level }.map { it.infinitive }) == null
                }
            }
            val own = irregular.filter { it.id in started }
            if (own.size >= A_WEEK) return pick(own, day)?.let { it to VerbSource.Own }
            pick(irregular, day)?.let { return it to VerbSource.Irregular }
        }
        return pick(every.filter { it.id in started }, day)?.let { it to VerbSource.Own }
            ?: pick(common, day)?.let { it to VerbSource.Common }
    }

    /**
     * One of [verbs] for [day] (an epoch day), or null when none has all six persons. They take
     * turns in an order of their own, so words that were added together don't follow each other.
     */
    fun pick(verbs: List<ConjugationVerb>, day: Long): ConjugationVerb? {
        val whole = verbs.filter { isWhole(it.infinitive) }.sortedWith(compareBy({ scattered(it.id) }, { it.id }))
        return if (whole.isEmpty()) null else whole[day.mod(whole.size)]
    }

    /** Whether [infinitive] has all six persons in every tense that has six: not « falloir », « advenir », or « frire ». */
    fun isWhole(infinitive: String): Boolean {
        if (FrenchConjugator.thirdPersonOnly(infinitive) || FrenchConjugator.compoundTensesUnused(infinitive)) return false
        val table = FrenchConjugator.conjugate(infinitive) ?: return false
        return (VerbTense.entries - VerbTense.Imperatif).all { tense ->
            table.tenses[tense].orEmpty().let { lines -> lines.size == PERSONS && lines.all { it.form.isNotBlank() } }
        }
    }

    /** The tense it is written in: those the learner practises take turns. The impératif has three persons and is left out. */
    fun tense(practised: Set<VerbTense>, day: Long): VerbTense {
        val tenses = written(practised)
        return if (tenses.isEmpty()) VerbTense.Present else tenses[turn(tenses.size, day)]
    }

    /** The tense beside it where there is room for two: the next of theirs, or else the présent or the imparfait. */
    fun secondTense(practised: Set<VerbTense>, day: Long): VerbTense {
        val tenses = written(practised)
        return when {
            tenses.size > 1 -> tenses[(turn(tenses.size, day) + 1) % tenses.size]
            tense(practised, day) == VerbTense.Present -> VerbTense.Imparfait
            else -> VerbTense.Present
        }
    }

    private fun written(practised: Set<VerbTense>) = VerbTense.entries.filter { it in practised && it != VerbTense.Imperatif }

    /**
     * Whose turn it is among [size] on [day]. Each time around starts at another one: in step with
     * the verbs, which take turns by the day too, a verb would keep to the same tense for good.
     */
    private fun turn(size: Int, day: Long): Int = (day.mod(size) + scattered(day.floorDiv(size).toString()).mod(size)) % size

    /**
     * What to look at in [line]'s form, as ranges of it: the verb itself, without the pronoun of a
     * reflexive one, and in a compound tense the auxiliary and the ending that agrees.
     */
    fun marked(table: VerbConjugation, tense: VerbTense, line: ConjugatedLine): List<IntRange> {
        val form = line.form
        val start = CLITIC.find(form)?.takeIf { table.reflexive }?.range?.last?.plus(1) ?: 0
        return when (tense) {
            VerbTense.FuturProche, VerbTense.PasseRecent -> listOf(0 until form.indexOf(' '))
            in COMPOUND -> {
                val participle = form.lastIndexOf(' ') + 1
                val agreement = participle + table.pastParticiple.length
                listOf(start until participle - 1, agreement until form.length)
            }
            else -> listOf(start until form.length)
        }.filter { !it.isEmpty() }
    }

    /** What a line of the table means, in one wording: "he, she comes" where the drill has "he / she / one comes". */
    fun english(gloss: String, tense: VerbTense, person: Int, variant: EnglishVariant = EnglishVariant.UK): String? =
        EnglishVerbGloss.translate(gloss, tense, person, variant = variant)
            ?.removePrefix("(that) ")?.replace("he / she / one ", "he, she ")?.substringBefore(" / ")?.trim()

    private fun scattered(id: String): Int = id.fold(7) { sum, c -> (sum * 31 + c.code) * 0x5bd1e995 ushr 1 }

    private const val PERSONS = 6
    private const val A_WEEK = 7
    private val CLITIC = Regex("^(?:(?:me|te|se|nous|vous) |[mts]['’])")
    private val COMPOUND = setOf(
        VerbTense.PasseCompose, VerbTense.PlusQueParfait, VerbTense.ConditionnelPasse, VerbTense.FuturAnterieur,
        VerbTense.SubjonctifPasse, VerbTense.PasseAnterieur, VerbTense.SubjonctifPlusQueParfait,
    )
}
