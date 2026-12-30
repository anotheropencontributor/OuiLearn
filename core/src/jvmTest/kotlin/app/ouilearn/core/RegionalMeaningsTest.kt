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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.RegionalMeanings
import app.ouilearn.core.deck.meaningsFor
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegionalMeaningsTest {
    @Test
    fun aMeaningOfTheLearnersRegionComesBeforeTheOtherRegions() {
        val lunch = listOf("(France) lunch", "(Québec) breakfast")
        assertEquals(lunch.reversed(), RegionalMeanings.ordered(lunch, Region.Quebec))
        assertEquals(lunch, RegionalMeanings.ordered(lunch, Region.France))
        assertEquals(lunch, RegionalMeanings.ordered(lunch, Region.All))
    }

    @Test
    fun aMeaningBothRegionsShareStaysFirst() {
        val warm = listOf("warm, hot", "keen", "(France) pricey", "(Québec, informal) drunk")
        assertEquals(listOf("warm, hot", "(Québec, informal) drunk", "keen", "(France) pricey"), RegionalMeanings.ordered(warm, Region.Quebec))
        assertEquals(listOf("warm, hot", "(France) pricey", "keen", "(Québec, informal) drunk"), RegionalMeanings.ordered(warm, Region.France))
    }

    @Test
    fun onlyALabelInFrontNamesTheRegion() {
        assertEquals(Region.All, RegionalMeanings.regionOf("president (of France)"))
        assertEquals(Region.All, RegionalMeanings.regionOf("(à Québec) Québec City"))
        assertEquals(Region.All, RegionalMeanings.regionOf("(France, Québec) shared"))
        assertEquals(Region.Quebec, RegionalMeanings.regionOf("(Québec, informal) to lock"))
    }

    @Test
    fun noBundledCardOpensWithTheOtherRegionsMeaningWhenItHasAnother() {
        val entries = listOf("core", "topics", "frequency").flatMap { DeckParser.parse(File("../app/src/main/assets/deck/$it.json").readText()).entries }
        for (region in listOf(Region.France, Region.Quebec)) {
            for (entry in entries) {
                val shown = entry.meaningsFor(region)
                assertEquals(entry.en.toSet(), shown.en.toSet(), entry.id)
                if (entry.en.any { !RegionalMeanings.isOther(it, region) }) assertFalse(RegionalMeanings.isOther(shown.en.first(), region), "${entry.id} for $region")
            }
        }
        fun first(id: String, region: Region) = entries.first { it.id == id }.meaningsFor(region).en.first()
        assertTrue(first("lx-football-noun", Region.Quebec).contains("American football"))
        assertTrue(first("lx-football-noun", Region.France).contains("soccer"))
    }
}
