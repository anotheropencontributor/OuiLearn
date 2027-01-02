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

import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.text.cut
import app.ouilearn.core.wordlist.ListFile
import app.ouilearn.data.SharedKind
import app.ouilearn.data.WaitingText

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

    /** Text shared from another app that is too long to look up, for a note or for Reading. */
    data class Keep(val text: String) : Launch

    /** A [message] shared from another app with a routine or a text for Reading in it. */
    data class Received(val message: String) : Launch

    /** A shared file that gives nothing to open: [why], or null when it couldn't be opened at all. */
    data class NotRead(val why: ListFile? = null) : Launch

    /** The list of keyboard shortcuts. */
    data object Shortcuts : Launch

    /** This as it waits for setup to be done, or null when nothing was shared that would be lost. */
    fun waiting(): WaitingText? = when (this) {
        is Received -> WaitingText(SharedKind.Message, message)
        is Keep -> WaitingText(SharedKind.Note, text)
        is LookUp -> WaitingText(SharedKind.LookUp, text)
        else -> null
    }

    companion object {
        /** On the widget's and a reminder's own intent, which otherwise opens the app as its icon does. */
        const val EXTRA_TODAY = "app.ouilearn.extra.TODAY"
        const val ACTION_STUDY = "app.ouilearn.action.STUDY"
        const val ACTION_GENDER = "app.ouilearn.action.GENDER"
        const val ACTION_SEARCH = "app.ouilearn.action.SEARCH"

        /** Longest selection worth searching for: more than this is a paragraph, not a word to look up. */
        const val MAX_LOOKUP = 80

        /** What opens [shared] once setup is done. */
        fun of(shared: WaitingText): Launch = when (shared.kind) {
            SharedKind.Message -> Received(shared.text)
            SharedKind.Note -> Keep(shared.text)
            SharedKind.LookUp -> LookUp(shared.text)
        }

        /** What to open for [text] selected in another app: it is looked up, unless it is too long to search for. */
        fun selected(text: CharSequence?): Launch = if ((text?.length ?: 0) > MAX_LOOKUP) shared(text) else lookUp(text)

        /** What to open for [text] from another app: a search for it, or an empty one. */
        fun lookUp(text: CharSequence?): Launch {
            received(text)?.let { return it }
            val cleaned = clean(text?.toString().orEmpty())
            return if (cleaned.isEmpty()) Search else LookUp(cleaned)
        }

        /**
         * What to open for [text] shared from another app: a short line is looked up, and anything longer
         * can be kept as a note or a text to read. A routine or a text for Reading in it opens as one. An app that shares a text often puts its address under it, which goes.
         */
        fun shared(text: CharSequence?): Launch {
            received(text)?.let { return it }
            val whole = text?.toString().orEmpty().replace("\r\n", "\n").replace('\r', '\n').trim()
            val kept = if (isLink(whole.substringAfterLast('\n').trim())) unquoted(whole.substringBeforeLast('\n', "").trim()) else whole
            return if ('\n' in kept || kept.length > MAX_LOOKUP) Keep(kept) else lookUp(kept)
        }

        /** [text] as a message, when it has a routine or a text for Reading in it. */
        fun received(text: CharSequence?): Received? =
            text?.toString()?.takeIf { RoutineCode.isIn(it) || OwnTextForm.isIn(it) }?.let(::Received)

        /** A browser puts what was selected between straight quotes, over the address. */
        private fun unquoted(text: String): String =
            if (text.length > 2 && text.first() == '"' && text.last() == '"' && text.count { it == '"' } == 2) text.substring(1, text.length - 1).trim() else text

        private fun isLink(line: String): Boolean =
            line.none { it.isWhitespace() } && line.indexOf("://", startIndex = 1) in 1 until line.length - 3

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
            return trimmed.cut(MAX_LOOKUP).trim()
        }
    }
}
