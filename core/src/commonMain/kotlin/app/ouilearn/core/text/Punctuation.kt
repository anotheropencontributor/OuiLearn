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

package app.ouilearn.core.text

import app.ouilearn.core.deck.Region

/**
 * Spacing around French punctuation differs between France and Québec.
 *
 * - France: a narrow no-break space before ? ! ; and a no-break space before : and inside « ».
 * - Québec (Office québécois de la langue française): no space before ? ! ;, a no-break space
 *   before : and inside « ».
 *
 * Deck text is written in the France style; [format] adapts it for display. It only changes spaces
 * that are already there or that it removes, so English text and times such as 10:30 are left alone.
 *
 * Deck text also types the apostrophe and quotation marks as ' and ", which is what a learner's
 * keyboard gives and what answers are compared with. [typographic] turns them into the marks screens
 * show, in English as in French, and [display] is [format] plus [typographic].
 */
object Punctuation {
    const val APOSTROPHE = '’'
    private const val OPENING_SINGLE = '‘'
    private const val OPENING_DOUBLE = '“'
    private const val CLOSING_DOUBLE = '”'

    const val NBSP = ' '
    const val NARROW_NBSP = ' '

    private val beforeTight = Regex("[   ]+([?!;])")
    private val beforeColon = Regex("[   ]+:")
    private val afterOpen = Regex("«[   ]*")
    private val beforeClose = Regex("[   ]*»")
    /** « 2 500 000 »: groups of three digits stay together. */
    private val digitGroup = Regex("(?<=\\d) (?=\\d{3}(?!\\d))")
    /** « 3,5 % », « 12,50 $ », « 85 M$ »: a sign or unit stays with its number. */
    private val beforeSign = Regex("(?<=\\d) (?=%|€|\\$|[kMG]\\$)")
    /** « 19 h 30 », « 18 h »: an hour stays with its h and its minutes. */
    private val hourMark = Regex("(?<=\\d) h(?![\\p{L}\\d])( (?=\\d{2}(?!\\d)))?")

    fun format(text: String, region: Region): String {
        if (text.isEmpty() || text.none { it == '?' || it == '!' || it == ';' || it == ':' || it == '«' || it == '»' || it.isDigit() }) return text
        var s = text
        if (s.any { it.isDigit() }) {
            s = digitGroup.replace(s, NARROW_NBSP.toString())
            s = beforeSign.replace(s, NBSP.toString())
            s = hourMark.replace(s) { if (it.groupValues[1].isEmpty()) "${NBSP}h" else "${NBSP}h$NBSP" }
        }
        s = when (region) {
            Region.Quebec -> beforeTight.replace(s) { it.groupValues[1] }
            else -> beforeTight.replace(s) { "$NARROW_NBSP${it.groupValues[1]}" }
        }
        s = beforeColon.replace(s, "$NBSP:")
        s = afterOpen.replace(s, "«$NBSP")
        s = beforeClose.replace(s, "$NBSP»")
        return s
    }

    /** French or mixed [text] as a screen shows it: spaced for [region], with typographic apostrophes and quotation marks. */
    fun display(text: String, region: Region): String = typographic(format(slashes(text), region))

    /** "how are you?, how's it going?": wordings that have a mark of their own. */
    private val markedWordings = Regex("(?<=[?!]), ")

    /** English [text] as a screen shows it. Where the cards have a comma after ? or !, a slash stands. What it quotes in French stays with its « », so that no line starts with a »: "(« un score honorable »: a decent score)". */
    fun english(text: String): String =
        typographic((if ('«' in text) beforeClose.replace(afterOpen.replace(text, "«$NBSP"), "$NBSP»") else text).replace(markedWordings, " / "))

    private val slashSegment = Regex("[^(),;]+")
    private val singleWordChoices = Regex("\\s*[^\\s/]+(?:\\s+/\\s+[^\\s/]+)++\\s*")
    private val spacedSlash = Regex("\\s+/\\s+")

    /**
     * A slash as French typography writes it, the same in France and Québec: none of its own space
     * between single words (« tu/vous », « ami/amie »), a space each side between longer parts
     * (« la carte / le menu », « petit ami / petite amie »), as the OQLF advises. The cards write
     * every slash spaced, which is the notation typed answers are checked against.
     */
    fun slashes(text: String): String {
        if (" / " !in text) return text
        return slashSegment.replace(text) { m ->
            if (singleWordChoices.matches(m.value)) m.value.replace(spacedSlash, "/") else m.value
        }
    }

    private val bracketed = Regex("\\(.*?\\)")
    private val whatFollows = Regex("\\s*\\+\\s*[^,;]*")
    private val someone = Regex("\\bqqn\\b")
    private val something = Regex("\\bqqch\\b")
    /** A gap with a word after it: « soit… soit… », « il y a… et… ». « Ne… jamais » is said in one go. */
    private val gap = Regex("(?<!\\b[Nn]e)(?<!\\s)\\s*…\\s*(?=\\p{L})")
    /** « le 49.3 » is said « le quarante-neuf trois ». */
    private val pointInNumber = Regex("(?<=\\d)\\.(?=\\d)")
    private val spaces = Regex("\\s+")

    /**
     * [text] as the voice reads it: without notes in brackets or what follows a +, with « qqn » and
     * « qqch » in full and a pause between two ways to say it and at a gap.
     */
    fun spoken(text: String): String = text
        .replace(bracketed, "")
        .replace(whatFollows, "")
        .replace(someone, "quelqu'un")
        .replace(something, "quelque chose")
        .replace(gap, ", ")
        .replace("…", "")
        .replace(pointInNumber, " ")
        .replace(spacedSlash, ", ")
        .replace(spaces, " ")
        .trim()

    /**
     * What people say where a message has only letters: « slt » is said « salut ». Those that are spelt
     * out in speech too, such as « mdr », « BD » and « MP », aren't here.
     */
    private val saidInFull = mapOf(
        "slt" to "salut", "cc" to "coucou", "bcp" to "beaucoup", "tkt" to "t'inquiète", "jsp" to "je sais pas",
        "dsl" to "désolé(e)", "pk" to "pourquoi", "pq" to "pourquoi", "pcq" to "parce que", "mtn" to "maintenant",
        "jpp" to "j'en peux plus", "jtm" to "je t'aime", "stp" to "s'il te plaît", "svp" to "s'il vous plaît",
        "rdv" to "rendez-vous", "RDV" to "rendez-vous",
    )

    /** As a word of its own, and not a unit: « 50 cc ». */
    private val shortened = Regex("(?<![\\p{L}\\d'’-])(?<!\\d[ \u00a0\u202f])(?:${saidInFull.keys.joinToString("|")})(?![\\p{L}\\d'’-])")

    /** [text] with the abbreviations of messages as the words they stand for, written like a card's: « désolé(e) ». */
    fun inFull(text: String): String =
        // Two ways to write one word are said once.
        shortened.replace(text.replace("pk / pq", "pk")) { saidInFull.getValue(it.value) }

    /** [spoken], with the abbreviations of messages [inFull]. A dictation takes both. */
    fun said(text: String): String = spoken(inFull(text))

    /**
     * Typed apostrophes and quotation marks as the typographic ones: « l'école » becomes « l’école »,
     * 'at the moment' becomes ‘at the moment’ and "so what?" becomes “so what?”. The text keeps its length.
     *
     * A ' between two letters is always an apostrophe. One that doesn't follow a letter or a digit
     * may open a quotation, and does if a later one closes it; a closing mark is not inside a word
     * and not after a space. Every other one is an apostrophe: an elision shown on its own (« j' »),
     * an English plural's (the students' books) or a dropped beginning ('em, '74). Double marks go
     * in pairs, and one left over stays as typed.
     */
    fun typographic(text: String): String {
        if ('\'' !in text && '"' !in text) return text
        fun letter(i: Int) = i in text.indices && text[i].isLetter()
        val out = text.toCharArray()
        var single = -1
        var double = -1
        for (i in text.indices) {
            when (text[i]) {
                '\'' -> {
                    out[i] = APOSTROPHE
                    when {
                        letter(i - 1) && letter(i + 1) -> Unit
                        single >= 0 && !text[i - 1].isWhitespace() -> {
                            out[single] = OPENING_SINGLE
                            single = -1
                        }
                        i == 0 || !text[i - 1].isLetterOrDigit() -> single = i
                    }
                }
                '"' -> if (double < 0) {
                    double = i
                } else {
                    out[double] = OPENING_DOUBLE
                    out[i] = CLOSING_DOUBLE
                    double = -1
                }
            }
        }
        return out.concatToString()
    }
}
