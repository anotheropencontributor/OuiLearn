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

package app.ouilearn.core.deck

/**
 * The order a card's meanings are read in, which depends on the French the learner studies. « Un déjeuner »
 * is "(France) lunch; (Québec) breakfast" in the deck, and breakfast first in Québec.
 */
object RegionalMeanings {
    private val LEADING = Regex("^\\(([^)]*)\\)")

    /** The one region that [meaning] is marked for: "(Québec, informal) to lock". */
    fun regionOf(meaning: String): Region {
        val labels = LEADING.find(meaning)?.groupValues?.get(1)?.split(',')?.map { it.trim() } ?: return Region.All
        return when {
            "Québec" in labels == "France" in labels -> Region.All
            "Québec" in labels -> Region.Quebec
            else -> Region.France
        }
    }

    /** Whether [meaning] is only the other region's than the learner's [region]. */
    fun isOther(meaning: String, region: Region): Boolean =
        region != Region.All && regionOf(meaning).let { it != Region.All && it != region }

    /**
     * [meanings] for a learner of [region]. The deck's first one stays first unless it is the other region's:
     * « chaud » is warm before it is drunk. The meanings of the learner's region come next, so that a
     * question that shows two always has one of them, then the shared ones, and the other region's last.
     */
    fun ordered(meanings: List<String>, region: Region): List<String> {
        if (region == Region.All || meanings.size < 2 || meanings.all { regionOf(it) == Region.All }) return meanings
        val (other, usable) = meanings.partition { isOther(it, region) }
        val (own, shared) = usable.drop(1).partition { regionOf(it) == region }
        return usable.take(1) + own + shared + other
    }
}

/** The card as a learner of [region] reads it, with its meanings in the order of [RegionalMeanings]. */
fun Entry.meaningsFor(region: Region): Entry {
    val en = RegionalMeanings.ordered(en, region)
    val explicit = RegionalMeanings.ordered(explicit, region)
    return if (en == this.en && explicit == this.explicit) this else copy(en = en, explicit = explicit)
}
