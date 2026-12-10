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

package app.ouilearn.core.text

import app.ouilearn.core.deck.Region

/**
 * Spacing around French punctuation differs between France and Québec.
 *
 * - France: a narrow no-break space before ? ! ; and a no-break space before : and inside « ».
 * - Québec (Office québécois de la langue française): no space before ? ! ;, a no-break space
 *   before : and inside « ».
 *
 * Deck text is written in the France style; [format] adapts it for display. It only changes spaces
 * that are already there or that it removes, so English text and times such as 10:30 are left alone.
 */
object Punctuation {
    const val NBSP = ' '
    const val NARROW_NBSP = ' '

    private val beforeTight = Regex("[   ]+([?!;])")
    private val beforeColon = Regex("[   ]+:")
    private val afterOpen = Regex("«[   ]*")
    private val beforeClose = Regex("[   ]*»")

    fun format(text: String, region: Region): String {
        if (text.isEmpty() || text.none { it == '?' || it == '!' || it == ';' || it == ':' || it == '«' || it == '»' }) return text
        var s = text
        s = when (region) {
            Region.Quebec -> beforeTight.replace(s) { it.groupValues[1] }
            else -> beforeTight.replace(s) { "$NARROW_NBSP${it.groupValues[1]}" }
        }
        s = beforeColon.replace(s, "$NBSP:")
        s = afterOpen.replace(s, "«$NBSP")
        s = beforeClose.replace(s, "$NBSP»")
        return s
    }
}
