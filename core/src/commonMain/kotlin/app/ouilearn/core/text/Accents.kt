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

/**
 * [text] without accents or any other combining mark: « élève » becomes « eleve », « ça » becomes
 * « ca ». Œ and æ are letters of their own and stay. It needs Unicode decomposition, which Kotlin
 * leaves to each platform, so every platform has its own version (`Accents.jvm.kt` on the JVM).
 * `AnswerCheckerTest` runs on every platform and checks they agree.
 */
expect fun stripAccents(text: String): String

/**
 * [stripAccents], quicker for the text OuiLearn mostly holds: plain ASCII is returned as it is, and
 * the accented letters of French and its neighbours are swapped one by one. Anything else (a mark
 * typed on its own, a letter from further afield) goes through [stripAccents], so the result is
 * always the same as its.
 */
fun foldAccents(text: String): String {
    var i = 0
    while (i < text.length && text[i].code < 0x80) i++
    if (i == text.length) return text
    val out = StringBuilder(text.length)
    out.append(text, 0, i)
    while (i < text.length) {
        val c = text[i]
        if (c.code < 0x80) {
            out.append(c)
        } else {
            val plain = FOLDED[c] ?: if (c in KEPT) c else return stripAccents(text)
            out.append(plain)
        }
        i++
    }
    return out.toString()
}

private val FOLDED: Map<Char, Char> = buildMap {
    fun add(letters: String, to: Char) = letters.forEach { put(it, to) }
    add("àáâãäå", 'a'); add("ÀÁÂÃÄÅ", 'A')
    add("ç", 'c'); add("Ç", 'C')
    add("èéêë", 'e'); add("ÈÉÊË", 'E')
    add("ìíîï", 'i'); add("ÌÍÎÏ", 'I')
    add("ñ", 'n'); add("Ñ", 'N')
    add("òóôõö", 'o'); add("ÒÓÔÕÖ", 'O')
    add("ùúûü", 'u'); add("ÙÚÛÜ", 'U')
    add("ýÿ", 'y'); add("Ý", 'Y')
}

/** Characters with nothing to strip: ligatures, quotation marks, dashes, spaces and the like. */
private val KEPT: Set<Char> = "œŒæÆ«»‹›…–—‘’‚“”„·•€£°§©®×÷\u00A0\u202F\u2009\u2007".toSet()
