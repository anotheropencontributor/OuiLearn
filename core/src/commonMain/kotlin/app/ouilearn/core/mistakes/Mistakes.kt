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

package app.ouilearn.core.mistakes

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.near
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.practice.Mixed
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class MistakeFile(val version: Int, val categories: List<MistakeCategory>, val mistakes: List<Mistake>)

@Serializable
data class MistakeCategory(val id: String, val title: String)

/** A mistake English speakers tend to make, how to fix it, and a few drills to practise the fix. */
@Serializable
data class Mistake(
    val id: String,
    val category: String,
    val level: Level,
    val title: String,
    val summary: String,
    val explanation: String,
    val examples: List<MistakeExample> = emptyList(),
    val drills: List<Drill> = emptyList(),
    /** Shown exactly as written, without adapting punctuation to the learner's region. */
    val verbatim: Boolean = false,
    /** Trainers that practise the right form too. */
    val practice: Practice = Practice(),
    /** The ids of the cards it is about, which lead to it from their own pages. */
    val words: List<String> = emptyList(),
    /** The same for grammar words, by their terms, since they have no card. */
    val grammarWords: List<String> = emptyList(),
)

@Serializable
data class MistakeExample(val wrong: String, val right: String, val en: String)

/** Multiple choice when [choices] is set, otherwise typed. [accept] lists other correct answers. */
@Serializable
data class Drill(
    val prompt: String,
    val answer: String,
    val choices: List<String> = emptyList(),
    val accept: List<String> = emptyList(),
    val why: String? = null,
    val en: String? = null,
) {
    val isChoice: Boolean get() = choices.isNotEmpty()

    /** « Cette route est large » means… asks for the English. Every other answer is French. */
    val answerInEnglish: Boolean get() = prompt.endsWith("means…")

    /** English to say in French, such as "in Japan", and not a question with its own words, such as "Which is correct?". */
    val saysInFrench: Boolean get() = Lessons.GAP !in prompt && !answerInEnglish && !ABOUT_FRENCH.containsMatchIn(prompt)
}

private val ABOUT_FRENCH = Regex("\\bwhich\\b|^How are ", RegexOption.IGNORE_CASE)

enum class DrillResult { Correct, AccentSlip, Wrong }

/** One of a mistake's questions, and the key it is found by. */
data class MistakeDrill(val mistake: Mistake, val drill: Drill, val key: String)

object Mistakes {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): MistakeFile = json.decodeFromString(MistakeFile.serializer(), text)

    /** The mistakes a mix for a learner at [level] draws on. */
    fun toMix(mistakes: List<Mistake>, level: Level): List<Mistake> = mistakes.filter { it.level in level.near }.ifEmpty { mistakes }

    /** Every question about [mistakes]. */
    fun drills(mistakes: List<Mistake>): List<MistakeDrill> =
        mistakes.flatMap { m -> m.drills.mapIndexed { i, drill -> MistakeDrill(m, drill, "${m.id}-$i") } }

    /**
     * [size] questions for a learner at [level], from as many mistakes as there are. Those [asked] before, by key and
     * in order, come back only once the others run out, the oldest first.
     */
    fun mix(mistakes: List<Mistake>, level: Level, asked: List<String>, size: Int, random: Random): List<MistakeDrill> =
        inTurn(toMix(mistakes, level), asked, random).take(size).shuffled(random)

    /**
     * The same from the mistakes of the learner's own [level] alone, but for a question now and then from the one
     * below or above it ([LevelMix]). It is [done] once every question of their level has been asked.
     */
    fun mixed(mistakes: List<Mistake>, level: Level, asked: List<String>, size: Int, done: Boolean, random: Random): List<Mixed<MistakeDrill>> {
        fun at(level: Level) = inTurn(mistakes.filter { it.level == level }, asked, random)
        return LevelMix.round(at(level), at(LevelMix.easier(level)), at(LevelMix.harder(level)), level, size, done || hasAskedAll(mistakes, level, asked), random)
    }

    private fun hasAskedAll(mistakes: List<Mistake>, level: Level, asked: List<String>): Boolean {
        val keys = asked.toHashSet()
        return drills(mistakes.filter { it.level == level }).all { it.key in keys }
    }

    /** The questions about [mistakes], those to ask first at the front. */
    private fun inTurn(mistakes: List<Mistake>, asked: List<String>, random: Random): List<MistakeDrill> {
        val turn = drills(mistakes).shuffled(random).groupBy { asked.lastIndexOf(it.key) }
        val fresh = turn[-1].orEmpty().groupBy { it.mistake.id }.values.flatMap { it.withIndex() }.sortedBy { it.index }.map { it.value }
        val again = (turn - -1).entries.sortedBy { it.key }.flatMap { it.value }
        return fresh + again
    }

    /**
     * A typed answer, with accents counted as in study: a missing one is a slip unless [strictAccents],
     * « oe » for « œ » is one even then, and one that makes another word (« ou » for « où ») is wrong.
     */
    fun check(drill: Drill, input: String, strictAccents: Boolean = false): DrillResult {
        val options = listOf(drill.answer) + drill.accept
        val given = AnswerChecker.tidy(input)
        AnswerChecker.withCapitalAccent(given, options)?.takeUnless { strictAccents }?.let { accented ->
            return check(drill, accented).let { if (it == DrillResult.Correct) DrillResult.AccentSlip else it }
        }
        val strict = clean(given, accents = true)
        if (options.any { ReformSpelling.same(strict, clean(it, accents = true)) }) return DrillResult.Correct
        val loose = clean(given, accents = false)
        val verdicts = options.filter { clean(it, accents = false) == loose }
            .map { AnswerChecker.accentVerdict(strict, clean(it, accents = true), strictAccents) }
        return when {
            Verdict.Correct in verdicts -> DrillResult.Correct
            Verdict.CorrectWithAccentSlip in verdicts -> DrillResult.AccentSlip
            else -> DrillResult.Wrong
        }
    }

    /** Whether [given] is one of [options] once accents, case, and punctuation are left out. */
    fun sameLetters(options: List<String>, given: String): Boolean =
        clean(AnswerChecker.tidy(given), accents = false).let { letters -> letters.isNotEmpty() && options.any { clean(it, accents = false) == letters } }

    private val punctuation = Regex("[«»\"“”.!?,;:—–…-]")

    private fun clean(text: String, accents: Boolean) =
        AnswerChecker.normalize(AnswerChecker.spacedFigures(text).replace(punctuation, " "), accents)
}
