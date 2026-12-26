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

package app.ouilearn.ui.reading

import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.data.DataServices
import kotlinx.coroutines.flow.first

/**
 * Counts again how many words of each text a beginner knows, for the text that Today and Reading suggest.
 * It waits for something else to need the word finder first, which every study session does: building it
 * for this would slow down the start, and the last count is kept.
 */
internal suspend fun DataServices.countKnownInTexts() {
    deckReady.first { it }
    val level = settings.current().startLevel
    if (ReadingLibrary.goesByKnownWords(level) && deck.finder.ready) lastActivity.keepKnownInTexts(deck.finder.knownIn(level))
}
