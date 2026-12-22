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

package app.ouilearn.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** An open book with both pages in outline. Material's has one page filled, which looks half chosen in a tab. */
val OpenBook: ImageVector by lazy {
    val ink = SolidColor(Color.Black)
    ImageVector.Builder("OpenBook", 24.dp, 24.dp, 24f, 24f, autoMirror = true)
        .path(stroke = ink, strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 7f)
            curveTo(10.5f, 6f, 8.4f, 5.5f, 6.5f, 5.5f)
            curveTo(4.9f, 5.5f, 3.4f, 5.8f, 2f, 6.5f)
            verticalLineTo(19.8f)
            curveTo(3.4f, 19.3f, 4.9f, 19f, 6.5f, 19f)
            curveTo(8.4f, 19f, 10.5f, 19.5f, 12f, 20.5f)
            curveTo(13.5f, 19.5f, 15.6f, 19f, 17.5f, 19f)
            curveTo(19.1f, 19f, 20.6f, 19.3f, 22f, 19.8f)
            verticalLineTo(6.5f)
            curveTo(20.6f, 5.8f, 19.1f, 5.5f, 17.5f, 5.5f)
            curveTo(15.6f, 5.5f, 13.5f, 6f, 12f, 7f)
            close()
            moveTo(12f, 7f)
            verticalLineTo(20.5f)
        }
        // Three lines of writing.
        .path(stroke = ink, strokeLineWidth = 1.4f, strokeLineCap = StrokeCap.Round) {
            for (y in listOf(9.6f, 12.4f, 15.2f)) {
                moveTo(14.9f, y + 0.3f)
                curveTo(16.3f, y - 0.1f, 17.8f, y - 0.2f, 19.2f, y)
            }
        }
        .build()
}
