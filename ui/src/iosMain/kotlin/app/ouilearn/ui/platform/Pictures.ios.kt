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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.ouilearn.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import app.ouilearn.core.backup.toNSData
import kotlinx.cinterop.useContents
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIImage
import platform.UIKit.popoverPresentationController

actual fun ImageBitmap.toPng(): ByteArray =
    checkNotNull(Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)).bytes

@Composable
actual fun rememberPictureSharing(): PictureSharing = remember { SystemShare }

private object SystemShare : PictureSharing {
    override val copies = false

    override fun send(png: ByteArray, name: String, text: String): Boolean {
        val picture = UIImage(data = png.toNSData())
        return showShareSheet(listOf(picture, text))
    }
}

/** The system's share menu over the page in front, for [items]. False when there is no page. */
internal fun showShareSheet(items: List<Any>): Boolean {
    val presenter = topViewController() ?: return false
    val sheet = UIActivityViewController(activityItems = items, applicationActivities = null)
    // An iPad shows it as a popover, which has to point at something: the foot of the page.
    presenter.view.let { view ->
        sheet.popoverPresentationController?.sourceView = view
        sheet.popoverPresentationController?.sourceRect = view.bounds.useContents { CGRectMake(size.width / 2, size.height - 80, 1.0, 1.0) }
    }
    presenter.presentViewController(sheet, animated = true, completion = null)
    return true
}
