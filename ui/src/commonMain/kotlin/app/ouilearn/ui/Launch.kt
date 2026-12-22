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

package app.ouilearn.ui

/**
 * Where the app was asked to open: a word selected or shared in another app, a launcher shortcut,
 * the widget, or on the desktop the menu bar and the tray.
 */
sealed interface Launch {
    /**
     * The app as it was left, or Today: what the widget and a reminder open. It says only that the learner
     * came for that, so nothing else may open over it.
     */
    data object Today : Launch

    data class LookUp(val text: String) : Launch
    data object Study : Launch
    data object Gender : Launch
    data object Search : Launch

    /** Browse, with the cursor in its search field, as Ctrl K opens it. */
    data object Find : Launch

    /** One of the five pages, by its place among the tabs (0 is Today). */
    data class Page(val index: Int) : Launch

    data object About : Launch

    /** The list of keyboard shortcuts. */
    data object Shortcuts : Launch

    companion object {
        /** On the widget's and a reminder's own intent, which otherwise opens the app as its icon does. */
        const val EXTRA_TODAY = "app.ouilearn.extra.TODAY"
        const val ACTION_STUDY = "app.ouilearn.action.STUDY"
        const val ACTION_GENDER = "app.ouilearn.action.GENDER"
        const val ACTION_SEARCH = "app.ouilearn.action.SEARCH"

        /** Longest selection worth searching for: more than this is a paragraph, not a word to look up. */
        const val MAX_LOOKUP = 80

        /** What to open for [text] selected or shared in another app: a search for it, or an empty one. */
        fun lookUp(text: CharSequence?): Launch {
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
