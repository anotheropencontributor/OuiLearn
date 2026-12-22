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

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

actual fun ImageBitmap.toPng(): ByteArray = ByteArrayOutputStream().use {
    check(asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
    it.toByteArray()
}

@Composable
actual fun rememberPictureSharing(): PictureSharing {
    val context = LocalContext.current
    return remember(context) { SystemShare(context) }
}

private class SystemShare(private val context: Context) : PictureSharing {
    override val copies = false

    override fun send(png: ByteArray, name: String, text: String): Boolean = try {
        // In a folder of its own in the cache, the only one other apps can be let into (shared_files.xml).
        // The app it goes to may read it after this returns, so the last picture stays until the next.
        val folder = File(context.cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
        val file = File(folder, name).apply { writeBytes(png) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".shared", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, null))
        true
    } catch (_: IOException) {
        false
    } catch (_: ActivityNotFoundException) {
        false
    }
}
