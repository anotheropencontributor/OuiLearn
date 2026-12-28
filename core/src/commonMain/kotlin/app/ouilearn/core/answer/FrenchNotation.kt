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

package app.ouilearn.core.answer

import app.ouilearn.core.answer.AnswerChecker.Companion.GAP
import app.ouilearn.core.answer.AnswerChecker.Companion.SLASH
import app.ouilearn.core.answer.AnswerChecker.Companion.splitArticle

/** Reads the notation the cards write French in, and gives the ways to type it. */
internal object FrenchNotation {
    /**
     * What may be typed for a card's term, which is written in the app's notation: « a / b » for two
     * ways to say it, « (de) » for words that can be left out, « + infinitif » for what follows,
     * qqn and qqch for someone and something. Each comes with the article it starts with, split off
     * unless [keepArticle] is set.
     */
    fun ways(candidate: String, keepArticle: Boolean): List<Pair<String?, String>> =
        withOptionalWords(candidate).flatMap { alternatives(it) }.flatMap { part ->
            if ("(e)" in part) listOf(part.replace("(e)", ""), part.replace("(e)", "e")) else listOf(part)
        }.map { if (keepArticle) null to it else splitArticle(it) }.filter { it.second.isNotBlank() }.distinctBy { it.second }

    /**
     * [text] as it is, and with its bracketed words kept: « en avoir marre (de) » is right with or
     * without « de ». A bracket that holds a list or a quoted gloss says which sense is meant
     * (« planter (ordinateur, appli) »), so it stays out.
     */
    private fun withOptionalWords(text: String): List<String> {
        val bracket = NON_FEM_PARENS.find(text) ?: return listOf(text)
        val inside = bracket.value.drop(1).dropLast(1)
        if (inside.any { it in ",«" }) return listOf(text)
        return listOf(text) + inside.split(SLASH).map { text.replaceRange(bracket.range, it.trim()) }
    }

    private fun alternatives(text: String): List<String> {
        val bare = text.replace(NON_FEM_PARENS, "")
        val plus = PLUS.find(bare) ?: return slashParts(stripPlaceholders(bare), sharedStart = false)
        val heads = slashParts(stripPlaceholders(bare.substring(0, plus.range.first)), sharedStart = true)
        val main = heads.firstOrNull() ?: return emptyList()
        // « si + adjectif + que + subjonctif » is « si… que », with the adjective in the gap.
        val steps = bare.split(PLUS)
        if (steps.size == 4 && steps.none { part -> part.any { it in "/," } }) return heads + "$main… ${steps[2].trim()}"
        // What follows the first + is grammar: « faute de + nom / infinitif » is one phrase. A later
        // part with a + of its own is another way to say it, whole (« afin de + infinitif / afin que
        // + subjonctif ») or as the link word that changes (« il est temps de + infinitif / que +
        // subjonctif »).
        val later = bare.substring(plus.range.first).split(SLASH).drop(1).filter { PLUS.containsMatchIn(it) }
            .map { stripPlaceholders(it) }.filter { it.isNotEmpty() }
            .map { part ->
                when {
                    part.lowercase() !in TRAILING_LINK -> part
                    main.substringAfterLast(' ').lowercase() in TRAILING_LINK -> "${main.substringBeforeLast(' ')} $part"
                    else -> "$main $part"
                }
            }
        return heads + later
    }

    /**
     * Each half of « tu devrais / vous devriez + infinitif » with what follows, as a card for it alone would write
     * it: « tu devrais + infinitif ». None for a term without both a slash and, after it, a single +.
     */
    fun halves(term: String): List<String> {
        val plus = PLUS.find(term) ?: return emptyList()
        val head = term.substring(0, plus.range.first)
        val tail = term.substring(plus.range.first)
        if (!SLASH.containsMatchIn(head) || PLUS.findAll(tail).count() > 1) return emptyList()
        return slashParts(head, sharedStart = true).map { it + tail }
    }

    /**
     * The parts of « a / b ». A link word alone after the slash replaces the one before it, and the
     * phrase is right without either: « avoir envie de / que ». With [sharedStart], in a term that
     * goes on with a +, or has a gap, any single word does the same: « après avoir / être + participe
     * passé », « ne… aucun / aucune ».
     */
    private fun slashParts(text: String, sharedStart: Boolean): List<String> {
        val parts = text.split(SLASH).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2 || ' ' !in parts[0] || ' ' in parts[1]) return parts
        val base = parts[0].substringBeforeLast(' ')
        return when {
            parts[1].lowercase() in TRAILING_LINK -> listOf(parts[0], "$base ${parts[1]}", base)
            // « ne… aucun / aucune »: the word after the slash takes the place of the one after the gap.
            sharedStart || GAP.containsMatchIn(parts[0]) -> listOf(parts[0], "$base ${parts[1]}")
            else -> parts
        }
    }

    private fun stripPlaceholders(text: String): String {
        val base = text.replace(NON_FEM_PARENS, "").replace(PLUS_TAIL, "").trim()
        val cleaned = base.replace(PLACEHOLDER, "").trim()
        return if (cleaned.any(Char::isLetter)) cleaned else base
    }

    private val TRAILING_LINK = setOf("de", "à", "que", "qu'")
    private val NON_FEM_PARENS = Regex("\\((?!e\\)).*?\\)")
    private val PLUS = Regex("\\s+\\+\\s+")
    private val PLUS_TAIL = Regex("\\s+\\+\\s+.*$")
    private val PLACEHOLDER = Regex("\\b(qqn|qqch)\\b")
}
