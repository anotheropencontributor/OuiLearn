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

package app.ouilearn

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import app.ouilearn.ui.platform.Store
import app.ouilearn.ui.platform.StoreListing

private const val PLAY_STORE = "com.android.vending"

/**
 * True when Google Play installed this copy or its latest update. Android always lets an app see the
 * one that installed it, so the manifest needs no entry for Google Play.
 */
internal fun fromGooglePlay(context: Context): Boolean = installer(context) == PLAY_STORE

/** Null for a copy that no app installed, and when Android can't say. */
private fun installer(context: Context): String? {
    val packages = context.packageManager
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packages.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            packages.getInstallerPackageName(context.packageName)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** OuiLearn's page on Google Play. It opens in Google Play, or in the browser if Google Play is turned off. */
internal class GooglePlayListing(private val context: Context) : StoreListing {
    override val store = Store.GooglePlay
    override val page = "https://play.google.com/store/apps/details?id=${context.packageName}"

    override fun rate() {
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!start(context, Intent(open).setPackage(PLAY_STORE))) start(context, open)
    }
}

private fun start(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
