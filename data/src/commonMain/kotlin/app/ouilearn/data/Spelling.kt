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

package app.ouilearn.data

import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant
import kotlin.concurrent.Volatile

/**
 * The English spelling content is shown in. The app sets [variant] from the learner's choice before
 * the first screen (on Android, `EnglishChoice`); the content loaders and lists read it.
 */
object Spelling {
    @Volatile
    var variant: EnglishVariant = EnglishVariant.US

    /** [text] in the chosen spelling. */
    fun spell(text: String): String = EnglishSpelling.convert(text, variant)

    /** An entry's meaning from a database row in the chosen spelling; the learner's own cards stay as written. */
    fun gloss(id: String, gloss: String): String =
        if (id.startsWith(DeckRepository.CUSTOM_PREFIX)) gloss else spell(gloss)
}
