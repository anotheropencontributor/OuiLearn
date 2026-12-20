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

package app.ouilearn.desktop

import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopTrayTest {
    @Test
    fun theTrayIconIsDrawnAtEverySizeWithClearCorners() {
        val images = trayImages()
        assertEquals(TRAY_SIZES, images.map { it.width })
        for (image in images) {
            assertEquals(image.width, image.height)
            assertEquals(0, image.getRGB(0, 0) ushr 24, "${image.width} px: a corner is clear")
            assertEquals(0xFF, image.getRGB(image.width / 2, image.height / 2) ushr 24, "${image.width} px: the middle is opaque")
        }
    }
}
