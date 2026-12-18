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

import app.ouilearn.core.text.BrowseSearch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BrowseSearchTest {
    @Test
    fun aWordTheReformJoinsIsFoundWithoutItsHyphen() {
        assertTrue(BrowseSearch("piquenique").matches("pique-nique | picnic"))
        assertTrue(BrowseSearch("un piquenique").matches("pique-nique | picnic"))
        assertEquals(0, BrowseSearch("weekends").rank("week-ends"))
        assertEquals(0, BrowseSearch("base-ball").rank("baseball | baseball"))
    }

    @Test
    fun aWordTheReformRespellsIsFoundEitherWay() {
        assertEquals(0, BrowseSearch("ognon").rank("oignon | onion"))
        assertTrue(BrowseSearch("un nénufar").matches("nenuphar | water lily"))
        assertTrue(BrowseSearch("assoir").matches("s'asseoir | to sit down"))
        assertTrue(BrowseSearch("véto").matches("veto | veto"))
        assertFalse(BrowseSearch("grandmere").matches("grand-mere | grandmother"))
    }

    @Test
    fun bracketsAndAccentsDoNotChangeWhereATermSorts() {
        assertEquals("ne pas pour autant", BrowseSearch.sortKey("(ne…) pas pour autant"))
        assertEquals("a coup sur", BrowseSearch.sortKey("à coup sûr"))
        val sorted = listOf("(ne…) pas pour autant", "nager", "abeille", "neige").sortedBy { BrowseSearch.sortKey(it) }
        assertEquals(listOf("abeille", "nager", "(ne…) pas pour autant", "neige"), sorted)
    }
}
