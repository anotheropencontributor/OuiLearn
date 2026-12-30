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

import app.ouilearn.core.deck.AlternativeCards
import app.ouilearn.core.deck.Level
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The inflected forms of the word list's entries, from Lexique (`deck/forms.json`, made by
 * `tools/build_forms.py`): « va » belongs to « aller », « yeux » to « œil », « belle » to « beau ».
 * Each form lists the entries it can belong to, most frequent reading first, so « suis » is « être »
 * before « suivre ». [GRAMMAR] in a list stands for the grammar word of the same spelling
 * (`deck/grammar.json`), where that reading is the more common one: « pendant » is « during » before
 * it is « hanging ».
 */
class WordForms(val forms: Map<String, List<String>>) {
    /** The entries whose forms are listed, so the finder doesn't guess theirs. */
    val ids: Set<String> by lazy {
        HashSet<String>().apply {
            forms.values.forEach(::addAll)
            remove(GRAMMAR)
        }
    }

    private val byEntry: Map<String, List<String>> by lazy {
        HashMap<String, MutableList<String>>().apply {
            forms.forEach { (form, ids) -> ids.forEach { getOrPut(it) { ArrayList() }.add(form) } }
        }
    }

    /** Every spelling filed under the entry [id]. */
    fun of(id: String): List<String> = byEntry[id].orEmpty()

    @Serializable
    private data class File(val format: Int, val source: String = "", val forms: Map<String, List<String>>)

    companion object {
        const val FORMAT = 1
        const val GRAMMAR = "*"
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): WordForms {
            val file = json.decodeFromString(File.serializer(), text)
            require(file.format <= FORMAT) { "forms.json format ${file.format} is newer than this app" }
            return WordForms(compact(file.forms))
        }

        /**
         * The same map, kept for as long as the app runs in a third less memory: each entry's id is one
         * string however many forms name it, and most forms, which have one reading, a list of one.
         */
        private fun compact(forms: Map<String, List<String>>): Map<String, List<String>> {
            val ids = HashMap<String, String>()
            val out = LinkedHashMap<String, List<String>>(forms.size + forms.size / 3)
            for ((form, list) in forms) {
                out[form] = if (list.size == 1) listOf(ids.getOrPut(list[0]) { list[0] }) else list.map { ids.getOrPut(it) { it } }
            }
            return out
        }
    }
}

/**
 * A small grammar word, explained when tapped: articles, pronouns, prepositions, conjunctions and
 * the like, most of which the word list leaves out because they are learned in sentences rather than
 * as cards. [forms] are the other spellings it takes (« d » for « de » before a vowel, « du », « des »).
 * [card] is the id of the card for one that a beginner needs first (« je », « avec »).
 */
@Serializable
data class GrammarWord(
    val term: String,
    val en: String,
    val forms: List<String> = emptyList(),
    val note: String? = null,
    val card: String? = null,
)

object GrammarWords {
    const val FORMAT = 1
    const val PREFIX = "grammar:"

    @Serializable
    private data class File(val format: Int, val words: List<GrammarWord>)

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): List<GrammarWord> {
        val file = json.decodeFromString(File.serializer(), text)
        require(file.format <= FORMAT) { "grammar.json format ${file.format} is newer than this app" }
        return file.words
    }

    /** [words] with only the cards that are [there]: a deck update that failed leaves a word without its new card. */
    fun withCards(words: List<GrammarWord>, there: (String) -> Boolean): List<GrammarWord> =
        words.map { if (it.card == null || there(it.card)) it else it.copy(card = null) }

    /** One finder word per spelling, all pointing back at the headword. */
    fun markWords(words: List<GrammarWord>): List<Pair<String, MarkWord>> = words.flatMap { g ->
        val word = MarkWord(PREFIX + g.term, g.term, g.en, Level.A1, grammar = true, note = g.note, card = g.card)
        (listOf(g.term) + g.forms).map { it to word }
    }

    /** The headword of each grammar word by every spelling a synonym may have for it. */
    fun spellings(words: List<GrammarWord>): Map<String, String> =
        words.flatMap { g -> (listOf(g.term) + g.forms).flatMap(AlternativeCards::keys).map { it to g.term } }.asReversed().toMap()
}
