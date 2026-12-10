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

package app.ouilearn.core.mistakes

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Level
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
}

enum class DrillResult { Correct, AccentSlip, Wrong }

object Mistakes {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): MistakeFile = json.decodeFromString(MistakeFile.serializer(), text)

    fun check(drill: Drill, given: String): DrillResult {
        val options = listOf(drill.answer) + drill.accept
        val strict = clean(given, accents = true)
        if (options.any { clean(it, accents = true) == strict }) return DrillResult.Correct
        val loose = clean(given, accents = false)
        if (options.any { clean(it, accents = false) == loose }) return DrillResult.AccentSlip
        return DrillResult.Wrong
    }

    private val punctuation = Regex("[«»\"“”.!?,;:—–…-]")

    private fun clean(text: String, accents: Boolean) =
        AnswerChecker.normalize(text.replace(punctuation, " "), accents)
}
