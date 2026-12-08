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

package app.ouilearn

import android.content.Intent

/** Where the app was asked to open: a word selected or shared in another app, a launcher shortcut or the widget. */
sealed interface Launch {
    data class LookUp(val text: String) : Launch
    data object Study : Launch
    data object Gender : Launch
    data object Search : Launch

    companion object {
        const val ACTION_STUDY = "app.ouilearn.action.STUDY"
        const val ACTION_GENDER = "app.ouilearn.action.GENDER"
        const val ACTION_SEARCH = "app.ouilearn.action.SEARCH"

        /** Longest selection worth searching for: more than this is a paragraph, not a word to look up. */
        private const val MAX_LOOKUP = 80

        fun from(intent: Intent?): Launch? {
            intent ?: return null
            return when (intent.action) {
                ACTION_STUDY -> Study
                ACTION_GENDER -> Gender
                ACTION_SEARCH -> Search
                Intent.ACTION_PROCESS_TEXT -> lookUp(text(intent, Intent.EXTRA_PROCESS_TEXT))
                Intent.ACTION_SEND -> lookUp(text(intent, Intent.EXTRA_TEXT))
                else -> null
            }
        }

        /** Another app's extras can be malformed or hold something other than text: treat that as no text. */
        private fun text(intent: Intent, key: String): CharSequence? = try {
            intent.getCharSequenceExtra(key)
        } catch (_: RuntimeException) {
            null
        }

        private fun lookUp(text: CharSequence?): Launch {
            val cleaned = clean(text?.toString().orEmpty())
            return if (cleaned.isEmpty()) Search else LookUp(cleaned)
        }

        /**
         * Trims a selection to something worth searching for: one line, no surrounding quotes or
         * punctuation (« chevaux », "relou!"), and no more than [MAX_LOOKUP] characters.
         */
        fun clean(text: String): String {
            val line = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
            // A shared link is not a word: open an empty search instead.
            if ("://" in line) return ""
            val trimmed = line.replace(Regex("\\s+"), " ")
                .trim { it.isWhitespace() || it in "\"'«»“”‘’„.,;:!?()[]{}…*_–—-" }
            return trimmed.take(MAX_LOOKUP).trim()
        }
    }
}
