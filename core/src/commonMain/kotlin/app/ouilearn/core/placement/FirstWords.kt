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

package app.ouilearn.core.placement

import app.ouilearn.core.deck.Level

/**
 * The word setup teaches at each level, by its card's id. They are picked by hand: the most common new
 * word of a level can be slang, or a poor welcome (« tuer » at A2). Each has an example, and is said the
 * same in France and Québec.
 */
object FirstWords {
    private val ids = mapOf(
        Level.A1 to "lx-oui-adv",
        Level.A2 to "lx-partager-verb",
        Level.B1 to "lx-volontiers-adv",
        Level.B2 to "enjeu",
        Level.C1 to "lx-apercu-noun",
        Level.C2 to "gageure",
    )

    fun id(level: Level): String = ids.getValue(level)
}
