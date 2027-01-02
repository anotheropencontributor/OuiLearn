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

/**
 * [text] with each accent joined to its letter (Unicode NFC): « é » typed or pasted as e followed by a
 * combining acute accent becomes the one letter « é » that the decks and most keyboards use. Text copied
 * from a PDF in Preview on a Mac comes apart that way. Like [stripAccents], each platform has its own.
 */
expect fun composeAccents(text: String): String

/**
 * [text] with the characters that look the same written one way: accents joined to their letters,
 * every kind of apostrophe a keyboard types (’ ‘ ʼ and the like) as ', every space (no-break, thin, a
 * tab) as a plain one, a non-breaking hyphen as a hyphen, and the ﬁ and ﬂ ligatures of a PDF as two
 * letters. Characters that show nothing, such as a zero-width space, a soft hyphen or a byte-order
 * mark left by pasting, are left out. The dotted İ and dotless ı a Turkish keyboard types are i.
 * Answers, searches and the learner's own cards go through it before anything compares them. The
 * decks are written this way already, which `BundledDeckTest` checks, so the text Browse stores for
 * them doesn't change.
 */
fun plainCharacters(text: String): String {
    // Nearly all the text it sees, the decks' included, has none of these, and comes back as it is.
    if (text.none(::isChanged)) return text
    val composed = joinedAccents(text)
    val out = StringBuilder(composed.length)
    for (c in composed) {
        when {
            c in APOSTROPHE_LIKE -> out.append('\'')
            c.isWhitespace() -> out.append(' ')
            c == '\u2010' || c == '\u2011' -> out.append('-')
            c == 'İ' -> out.append('I')
            c == 'ı' -> out.append('i')
            c in LIGATURES -> out.append(LIGATURES.getValue(c))
            c.category == CharCategory.FORMAT -> Unit
            else -> out.append(c)
        }
    }
    return out.toString()
}

/** The first [length] characters, without half of one at the end, such as an emoji's. */
fun String.cut(length: Int): String =
    if (this.length <= length) this else take(if (length > 0 && this[length - 1].isHighSurrogate()) length - 1 else length)

/** [composeAccents], for the few texts that have an accent apart from its letter. */
internal fun joinedAccents(text: String): String =
    if (text.any { it.category == CharCategory.NON_SPACING_MARK }) composeAccents(text) else text

private fun isChanged(c: Char): Boolean = when {
    c.code < 0x80 -> c == '`' || (c != ' ' && c.isWhitespace())
    // The accented letters of French are most of what comes here, and are none of these.
    c in 'À'..'ÿ' -> false
    else -> when (c) {
        '’', '‘', '‛', 'ʼ', 'ˈ', 'ʹ', '′', '´', '＇', 'İ', 'ı', '\u2010', '\u2011', in 'ﬀ'..'ﬄ' -> true
        else -> c.isWhitespace() || c.category == CharCategory.NON_SPACING_MARK || c.category == CharCategory.FORMAT
    }
}

/** Marks keyboards type for an apostrophe: the curly one, the left quotes, the modifier letters, primes and the accents typed alone. */
internal const val APOSTROPHE_LIKE = "’‘‛ʼˈʹ′`´＇"

internal val LIGATURES: Map<Char, String> = mapOf('ﬀ' to "ff", 'ﬁ' to "fi", 'ﬂ' to "fl", 'ﬃ' to "ffi", 'ﬄ' to "ffl")
