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

package app.ouilearn.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Space between and around things. Screens use these steps rather than their own numbers. */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner rounding: small for chips and keys, medium for rows and buttons, large for panels. */
object Corners {
    val small = 6.dp
    val medium = 12.dp
    val large = 16.dp
}

/** The Material shapes, set to [Corners]. Sheets and dialogs keep Material's larger rounding. */
val OuiLearnShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(Corners.small),
    medium = RoundedCornerShape(Corners.medium),
    large = RoundedCornerShape(Corners.large),
    extraLarge = RoundedCornerShape(28.dp),
)
