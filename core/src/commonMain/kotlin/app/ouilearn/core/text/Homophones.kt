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

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The other words that sound like one entry: [like] are headwords to show, [forms] other spellings.
 * [like] is empty when only other spellings sound the same (« vit » for « vie »). For a noun, [bare]
 * repeats those that can't follow an article: « un marché » isn't « marcher », « marché » alone may be.
 */
@Serializable
data class SoundsLike(val like: List<String> = emptyList(), val forms: List<String> = emptyList(), val bare: List<String> = emptyList()) {
    /** Every spelling a listener could write down for the sound. */
    val all: List<String> get() = like + forms

    /** What is left once the noun is heard with its article, or null when nothing is. */
    fun afterArticle(): SoundsLike? = SoundsLike(like.filter { it !in bare }, forms.filter { it !in bare }).takeIf { it.all.isNotEmpty() }
}

/**
 * deck/homophones.json, built by tools/build_homophones.py from Lexique's pronunciations: for each
 * word of the decks that sounds like another (« vert », « verre », « ver », « vers »), the others.
 * A listening card says so, and dictation counts them as heard right.
 */
@Serializable
class Homophones(val format: Int = 1, val words: Map<String, SoundsLike> = emptyMap()) {
    fun of(entryId: String): SoundsLike? = words[entryId]

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): Homophones = json.decodeFromString(serializer(), text)
    }
}
