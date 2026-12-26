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

import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

/**
 * Where the iOS app keeps the learner's data: Application Support/OuiLearn in its container. The
 * folder is in the device's iCloud and computer backups, like the Android app's data.
 */
val appFolder: String by lazy {
    val support = NSFileManager.defaultManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask)
        .first() as NSURL
    val folder = requireNotNull(support.URLByAppendingPathComponent("OuiLearn")) { "No Application Support folder" }
    NSFileManager.defaultManager.createDirectoryAtURL(folder, withIntermediateDirectories = true, attributes = null, error = null)
    requireNotNull(folder.path)
}

/**
 * The same for what stays on this device: a folder inside [appFolder] that iOS leaves out of those
 * backups. The folder has the mark, since a file loses its own each time it is written again.
 */
val deviceFolder: String by lazy {
    val folder = NSURL.fileURLWithPath("$appFolder/device", isDirectory = true)
    NSFileManager.defaultManager.createDirectoryAtURL(folder, withIntermediateDirectories = true, attributes = null, error = null)
    folder.setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
    requireNotNull(folder.path)
}

/** The version name the app was built from ("1.0.0"), which the build writes into Info.plist. */
fun appVersionName(): String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("OuiLearnVersionName") as? String
        ?: NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
        ?: "dev"
