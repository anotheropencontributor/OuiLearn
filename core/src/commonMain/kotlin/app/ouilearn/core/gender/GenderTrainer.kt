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

package app.ouilearn.core.gender

import app.ouilearn.core.deck.Level
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** How far an ending can be trusted, measured on the bundled nouns. */
@Serializable
enum class Strength {
    @SerialName("always") Always,
    @SerialName("usually") Usually,
}

@Serializable
enum class NounGender {
    @SerialName("m") Masculine,
    @SerialName("f") Feminine,
}

/** A common word that breaks its ending's rule, such as la plage for -age. */
@Serializable
data class RuleBreaker(val term: String, val gender: NounGender, val en: String, val fr: String)

/**
 * An ending that points to one gender, with words that show it and the common words that don't.
 * [note] is for an ending that meaning splits better than counting does: -eur is masculine for
 * jobs and machines and feminine for qualities and feelings.
 */
@Serializable
data class EndingRule(
    val ending: String,
    val gender: NounGender,
    val strength: Strength,
    val examples: List<String>,
    val exceptions: List<RuleBreaker> = emptyList(),
    val note: Sense? = null,
)

@Serializable
data class Sense(val en: String, val fr: String)

/** A word whose meaning changes with its gender: le tour (a turn), la tour (a tower). */
@Serializable
data class DoubleGender(val term: String, val masculine: Sense, val feminine: Sense)

@Serializable
data class GenderFile(
    val version: Int,
    val endings: List<EndingRule>,
    val doubles: List<DoubleGender> = emptyList(),
) {
    /** Longest first, so -ment wins over -ent and -tion over -ion. */
    val byLength: List<EndingRule> by lazy { endings.sortedByDescending { it.ending.length } }
}

/** One question in a round. [meaning] is shown under the word; for doubles it decides the answer. */
data class GenderQuestion(
    val id: String,
    val term: String,
    val gender: NounGender,
    val meaning: String,
    val kind: Kind = Kind.Word,
    val level: Level = Level.A1,
) {
    enum class Kind { Word, Exception, Double }
}

/** What an ending says about a word: the rule, and whether this word follows it or breaks it. */
data class Hint(val rule: EndingRule, val follows: Boolean)

object GenderTrainer {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): GenderFile = json.decodeFromString(GenderFile.serializer(), text)

    /** The ending rule for [term], judged on its first word (pomme de terre goes by pomme). */
    fun hint(file: GenderFile, term: String, gender: NounGender): Hint? {
        val head = term.trim().lowercase().substringBefore(' ').substringBefore('-')
        val rule = file.byLength.firstOrNull { head.endsWith(it.ending) } ?: return null
        return Hint(rule, follows = rule.gender == gender)
    }

    /**
     * True when the word starts with a vowel or h, so le and la would both become l'. A y doesn't
     * count: le yaourt, le yoga.
     */
    fun elides(term: String): Boolean =
        term.trim().firstOrNull()?.lowercaseChar()?.let { it in "aeiouhàâéèêëîïôûüœ" } == true

    /**
     * The word with an article a learner can say aloud: le or la when the article stays whole,
     * un or une before a vowel or h, where l' would hide the gender.
     */
    fun withArticle(term: String, gender: NounGender): String {
        val article = when {
            elides(term) && gender == NounGender.Masculine -> "un "
            elides(term) -> "une "
            gender == NounGender.Masculine -> "le "
            else -> "la "
        }
        return article + term.trim()
    }

    /** Every exception and both senses of every double, as questions. */
    fun specials(file: GenderFile, english: Boolean): List<GenderQuestion> {
        val exceptions = file.endings.flatMap { rule ->
            rule.exceptions.map {
                GenderQuestion("x:${it.term}", it.term, it.gender, if (english) it.en else it.fr, GenderQuestion.Kind.Exception)
            }
        }
        val doubles = file.doubles.flatMap { d ->
            listOf(
                GenderQuestion("d:${d.term}:m", d.term, NounGender.Masculine, if (english) d.masculine.en else d.masculine.fr, GenderQuestion.Kind.Double),
                GenderQuestion("d:${d.term}:f", d.term, NounGender.Feminine, if (english) d.feminine.en else d.feminine.fr, GenderQuestion.Kind.Double),
            )
        }
        return exceptions + doubles
    }

    /**
     * A round of [size] questions (fewer if there aren't enough): about a fifth exceptions, two
     * words that change meaning with gender, and the rest everyday nouns from [pool], which is
     * expected in frequency order. Anything in [missed] comes back first.
     *
     * With [upTo], half of the everyday nouns come from anywhere up to that level instead of the most
     * frequent few hundred, so a learner past the basics meets the less common nouns they get wrong.
     */
    fun round(
        file: GenderFile,
        pool: List<GenderQuestion>,
        missed: Set<String>,
        size: Int,
        random: Random,
        english: Boolean = true,
        upTo: Level? = null,
    ): List<GenderQuestion> {
        val specials = specials(file, english)
        val exceptions = specials.filter { it.kind == GenderQuestion.Kind.Exception }
        val doubles = specials.filter { it.kind == GenderQuestion.Kind.Double }
        val picked = LinkedHashMap<String, GenderQuestion>()
        fun add(items: List<GenderQuestion>, limit: Int) = items.filter { it.id !in picked }.take(limit.coerceAtLeast(0)).forEach { picked[it.id] = it }

        add(exceptions.filter { it.id in missed }.shuffled(random), size / 5)
        add(exceptions.shuffled(random), size / 5 - picked.size)
        add(doubles.filter { it.id in missed }.shuffled(random), if (size >= 10) 2 else 0)
        add(doubles.shuffled(random), if (size >= 10) 2 - picked.values.count { it.kind == GenderQuestion.Kind.Double } else 0)

        // Words that change meaning with gender are only asked with their meaning, and an exception
        // already in the round isn't asked twice.
        val skip = picked.values.map { it.term.lowercase() }.toSet() + file.doubles.map { it.term.lowercase() }
        val words = pool.filter { it.term.lowercase() !in skip }.distinctBy { it.term.lowercase() }
        add(words.filter { it.id in missed }.shuffled(random), (size - picked.size) / 2)

        // Then, with a level, half of what's left from every noun up to it.
        if (upTo != null) {
            val wider = words.filter { it.level <= upTo && it.id !in picked }.shuffled(random)
            add(wider, (size - picked.size) / 2)
        }

        // Then draw from the most frequent part of the pool, widening it as it runs out.
        var window = minOf(words.size, maxOf(size * 10, 200))
        while (picked.size < size) {
            val candidates = words.take(window).filter { it.id !in picked }
            if (candidates.isEmpty()) {
                if (window >= words.size) break
                window = minOf(words.size, window * 2)
                continue
            }
            val pick = candidates[random.nextInt(candidates.size)]
            picked[pick.id] = pick
        }
        return picked.values.shuffled(random)
    }
}
