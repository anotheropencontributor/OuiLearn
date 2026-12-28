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

package app.ouilearn.core.export

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.withLineEnds

/**
 * Writes a tab-separated file that Anki's "Import File" dialog reads directly
 * (fields: French, English, Details, Tags).
 */
object AnkiExporter {
    /** For whoever is handed the file. Anki skips a line that starts with # and isn't one of its headers. */
    private const val CREDIT =
        "# Cards from OuiLearn (https://github.com/anotheropencontributor/OuiLearn) by Adil Amarsi and contributors, " +
            "partly adapted from Lexique 4.15 (http://www.lexique.org) and Wiktionary (https://www.wiktionary.org), " +
            "CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/). Cards you wrote yourself are yours."

    /** [topics] gives the ids of the topics a card is in, which become tags like « topic::health ». */
    fun export(entries: List<Entry>, showExplicit: Boolean = false, topics: Map<String, List<String>> = emptyMap()): String = buildString {
        appendLine("#separator:tab")
        appendLine("#html:true")
        appendLine("#columns:French\tEnglish\tDetails\tTags")
        appendLine("#tags column:4")
        // After the headers, which Anki and ListFile look for first.
        appendLine(CREDIT)
        for (entry in entries) {
            // Anki takes a line that starts with # for a comment, and a card of the learner's own can be a hashtag.
            append(clean(front(entry)).let { if (it.startsWith('#')) "&#35;" + it.drop(1) else it }).append('\t')
            append(clean(escape(entry.meanings(showExplicit).joinToString("; ")))).append('\t')
            append(clean(details(entry))).append('\t')
            appendLine(clean(tags(entry, topics[entry.id].orEmpty())))
        }
    }

    private fun front(entry: Entry): String {
        val term = Punctuation.slashes(entry.shownTerm())
        val gender = when (entry.gender) {
            Gender.Masculine -> " <i>(m.)</i>"
            Gender.Feminine -> " <i>(f.)</i>"
            Gender.Both -> " <i>(m./f.)</i>"
            Gender.MasculinePlural -> " <i>(m. pl.)</i>"
            Gender.FemininePlural -> " <i>(f. pl.)</i>"
            null -> ""
        }
        return escape(term) + gender
    }

    private fun details(entry: Entry): String {
        val parts = mutableListOf<String>()
        if (entry.register != Register.Neutral) parts += "<small>${label(entry.register)}</small>"
        entry.definition?.let { parts += escape(it) }
        if (entry.examples.isNotEmpty()) {
            parts += entry.examples.joinToString("<br>") { "${escape(it.fr)} <span style=\"color:gray\">${escape(it.en)}</span>" }
        }
        val alternatives = entry.variants + entry.synonyms
        if (alternatives.isNotEmpty()) {
            parts += "≈ " + alternatives.joinToString(", ") { alt ->
                escape(alt.term) + (alt.register?.takeIf { it != Register.Neutral }?.let { " <small>(${label(it)})</small>" } ?: "")
            }
        }
        if (entry.antonyms.isNotEmpty()) parts += "≠ " + entry.antonyms.joinToString(", ") { escape(it.term) }
        entry.notes?.let { parts += "<i>${escape(it)}</i>" }
        return parts.joinToString("<br><br>")
    }

    private fun tags(entry: Entry, topics: List<String>) = buildList {
        add("ouilearn")
        add(entry.type.name.lowercase())
        add(entry.level.name)
        if (entry.region != Region.All) add(entry.region.name.lowercase())
        addAll(entry.tags.map { it.replace(' ', '_') })
        addAll(topics.map { "topic::$it" })
    }.joinToString(" ")

    private fun label(register: Register) = when (register) {
        Register.Formal -> "soutenu"
        Register.Neutral -> "courant"
        Register.Informal -> "familier"
        Register.Slang -> "populaire"
        Register.Vulgar -> "vulgaire"
        Register.Literary -> "littéraire"
        Register.Technical -> "technique"
    }

    // A double quote too: Anki reads a field that starts with one as quoted, up to the next quote,
    // so a card of the learner's own starting with one would swallow the notes after it.
    private fun escape(text: String) =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** On one line, without the ends of lines that Word, PDFs, and web pages use either: a list read back takes them for one. */
    private fun clean(text: String) = withLineEnds(text).replace('\n', ' ').replace('\t', ' ')
}
