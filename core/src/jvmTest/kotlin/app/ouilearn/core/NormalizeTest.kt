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

package app.ouilearn.core

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.plainCharacters
import app.ouilearn.core.text.stripAccents
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [AnswerChecker.normalize] skips the work for text that is plain already and swaps common accented
 * letters itself. Over every spelling the bundled decks hold, it must give what the full way gives.
 */
class NormalizeTest {
    private val trailing = Regex("[.!?,;:…]+$")
    private val spaces = Regex("\\s+")

    /** [AnswerChecker.normalize] the full way, without the quick paths. */
    private fun reference(text: String, accents: Boolean): String {
        var s = plainCharacters(text).lowercase().trim().replace(trailing, "")
        if (!accents) s = stripAccents(s).replace("œ", "oe").replace("æ", "ae")
        return s.replace(spaces, " ").trim()
    }

    @Test
    fun everyBundledSpellingNormalisesAsBefore() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }
            .first { File(it, "lessons.json").isFile }
        val texts = LinkedHashSet<String>()
        texts += WordForms.parse(File(deckDir, "forms.json").readText()).forms.keys
        for (name in listOf("core.json", "frequency.json", "topics.json", "sentences.json")) {
            DeckParser.parse(File(deckDir, name).readText()).entries.forEach { e ->
                texts += e.term
                texts += e.en
                e.examples.forEach { texts += it.fr; texts += it.en }
            }
        }
        texts += listOf("", " ", "  deux  espaces ", "Fin.", "l’école", "a  b", "-", "'", "x ", " x", "À LA UNE !")
        texts += listOf("l‘e\u0301cole", "a\tb", "\uFEFFoui\u200B", "İl", "\uFB01n", "peut\u2011être", "un\u2009deux\u3000trois", "`", "´")
        for (text in texts) {
            for (accents in listOf(false, true)) {
                assertEquals(reference(text, accents), AnswerChecker.normalize(text, accents), "for « $text », accents = $accents")
            }
        }
    }
}
