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
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat

actual fun ImageBitmap.toPng(): ByteArray =
    checkNotNull(org.jetbrains.skia.Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)).bytes

@Composable
actual fun rememberPictureSharing(): PictureSharing = remember { ClipboardPicture }

private object ClipboardPicture : PictureSharing {
    override val copies = true

    // Another program can hold the clipboard for a moment, which AWT answers with an IllegalStateException.
    override fun send(png: ByteArray, name: String, text: String): Boolean = try {
        val image = ImageIO.read(ByteArrayInputStream(png))
        Toolkit.getDefaultToolkit().systemClipboard.setContents(Copied(image), null)
        true
    } catch (_: IllegalStateException) {
        false
    }

    private class Copied(private val image: Image) : Transferable {
        override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)
        override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.imageFlavor
        override fun getTransferData(flavor: DataFlavor): Any = if (isDataFlavorSupported(flavor)) image else throw UnsupportedFlavorException(flavor)
    }
}
