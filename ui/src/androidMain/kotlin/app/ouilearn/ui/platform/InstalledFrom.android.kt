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

import android.content.Context
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun installedFrom(): InstalledFrom? {
    val context = LocalContext.current
    return remember(context) { installedFrom(context) }
}

/**
 * What installed this copy or its latest update. Every store gets the same build, which can't say it itself,
 * so Android is asked. It always lets an app see the one that installed it, so the manifest needs no entry
 * for a store.
 */
fun installedFrom(context: Context): InstalledFrom? = try {
    val packages = context.packageManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val source = packages.getInstallSourceInfo(context.packageName)
        when (source.installingPackageName) {
            in STORES -> STORES[source.installingPackageName]
            // Android's own installer, which opens a downloaded file, doesn't name itself as the one that installed it.
            null, in FILE_INSTALLERS -> InstalledFrom.Apk.takeIf {
                source.initiatingPackageName in FILE_INSTALLERS ||
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && source.packageSource in FILES
            }
            else -> null
        }
    } else {
        @Suppress("DEPRECATION")
        val installer = packages.getInstallerPackageName(context.packageName)
        STORES[installer] ?: InstalledFrom.Apk.takeIf { installer in FILE_INSTALLERS }
    }
} catch (_: Exception) {
    // Settings opens without the answer, whatever a phone's own Android throws here.
    null
}

private val STORES = mapOf(
    "com.android.vending" to InstalledFrom.GooglePlay,
    "org.fdroid.fdroid" to InstalledFrom.FDroid,
    "org.fdroid.basic" to InstalledFrom.FDroid,
    // Installs for F-Droid on systems that come with it, under its own name.
    "org.fdroid.fdroid.privileged" to InstalledFrom.FDroid,
)

/** The part of Android that asks whether to install a file, with Google's apps, without, and on Xiaomi's phones. */
private val FILE_INSTALLERS = setOf("com.google.android.packageinstaller", "com.android.packageinstaller", "com.miui.packageinstaller")

private val FILES = setOf(PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE, PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
