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

package app.ouilearn.core.export

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register

/**
 * Writes a tab-separated file that Anki's "Import File" dialog reads directly
 * (fields: French, English, Details, Tags).
 */
object AnkiExporter {

    fun export(entries: List<Entry>, region: Region): String = buildString {
        appendLine("#separator:tab")
        appendLine("#html:true")
        appendLine("#columns:French\tEnglish\tDetails\tTags")
        appendLine("#tags column:4")
        for (entry in entries) {
            append(clean(front(entry, region))).append('\t')
            append(clean(escape(entry.en.joinToString("; ")))).append('\t')
            append(clean(details(entry))).append('\t')
            appendLine(clean(tags(entry)))
        }
    }

    private fun front(entry: Entry, region: Region): String {
        val term = entry.termFor(region)
        val gender = when (entry.genderFor(region)) {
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
        entry.definition?.let { parts += escape(it) }
        if (entry.examples.isNotEmpty()) {
            parts += entry.examples.joinToString("<br>") { "${escape(it.fr)} <span style=\"color:gray\">${escape(it.en)}</span>" }
        }
        val alternatives = entry.variants + entry.synonyms
        if (alternatives.isNotEmpty()) {
            parts += "≈ " + alternatives.joinToString(", ") { alt ->
                escape(alt.term) + (alt.register?.let { " <small>(${label(it)})</small>" } ?: "")
            }
        }
        if (entry.antonyms.isNotEmpty()) parts += "≠ " + entry.antonyms.joinToString(", ") { escape(it.term) }
        entry.notes?.let { parts += "<i>${escape(it)}</i>" }
        return parts.joinToString("<br><br>")
    }

    private fun tags(entry: Entry) = buildList {
        add("ouilearn")
        add(entry.type.name.lowercase())
        add(entry.level.name)
        if (entry.region != Region.All) add(entry.region.name.lowercase())
        addAll(entry.tags.map { it.replace(' ', '_') })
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

    private fun escape(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun clean(text: String) = text.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ')
}
