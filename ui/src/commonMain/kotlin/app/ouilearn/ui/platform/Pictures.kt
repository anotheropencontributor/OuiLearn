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

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** This image as a PNG file, with nothing in it but the picture. */
expect fun ImageBitmap.toPng(): ByteArray

/** Hands a picture over the way the device does it: a phone's own share menu, a computer's clipboard. */
interface PictureSharing {
    /** True where [send] copies the picture, false where it opens the share menu. */
    val copies: Boolean

    /** Shares [png], named [name], with [text] as the message, or copies it. False when that couldn't be done. */
    fun send(png: ByteArray, name: String, text: String): Boolean
}

@Composable
expect fun rememberPictureSharing(): PictureSharing
