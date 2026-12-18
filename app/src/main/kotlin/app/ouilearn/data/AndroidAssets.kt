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

package app.ouilearn.data

import android.content.Context

/** Reads the files bundled in the APK's assets folder. */
class AndroidAssets(context: Context) : AssetLoader {
    private val assets = context.applicationContext.assets

    override fun read(path: String): String = assets.open(path).bufferedReader().use { it.readText() }
}
