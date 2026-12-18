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

package app.ouilearn.ui.platform

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CanadaTest {
    @Test
    fun canadianZonesAreKnownByEitherName() {
        assertTrue(isCanadianTimeZone("America/Toronto"))
        assertTrue(isCanadianTimeZone("America/Montreal"))
        assertTrue(isCanadianTimeZone("America/St_Johns"))
        assertTrue(isCanadianTimeZone("Canada/Eastern"))
    }

    @Test
    fun neighbouringZonesAreNot() {
        assertFalse(isCanadianTimeZone("America/New_York"))
        assertFalse(isCanadianTimeZone("America/Detroit"))
        assertFalse(isCanadianTimeZone("Europe/Paris"))
        assertFalse(isCanadianTimeZone(""))
    }
}
