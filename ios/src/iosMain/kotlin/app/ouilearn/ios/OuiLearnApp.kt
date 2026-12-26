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

package app.ouilearn.ios

import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import app.ouilearn.core.backup.AesGcm
import app.ouilearn.core.backup.BackupCrypto
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.openUnlessFull
import app.ouilearn.ui.IosLanguage
import app.ouilearn.ui.components.DeviceFullPage
import app.ouilearn.ui.components.InterfaceLanguage
import app.ouilearn.ui.platform.appFolder
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSystemFreeSize
import platform.Foundation.NSNumber
import platform.UIKit.UIViewController

/**
 * AES-GCM for encrypted backups, which the Swift side gives from CryptoKit: Kotlin can't call
 * CryptoKit, a Swift-only framework.
 */
interface BackupCipher {
    fun seal(key: NSData, nonce: NSData, aad: NSData, plain: NSData): NSData

    fun open(key: NSData, nonce: NSData, aad: NSData, sealed: NSData): NSData?
}

/**
 * The app as Swift sees it: started once, then asked for its pages. On a device too full to open the
 * learner's data there are none yet: [fullDevicePage] shows until there is room, and [whenOpen] waits.
 */
object OuiLearnApp {
    private var container: IosContainer? = null
    private val settingsStore by lazy { IosContainer.settingsStore() }
    private val waiting = mutableListOf<() -> Unit>()

    /** Reads the kept language and opens the learner's data; call once, before anything else. */
    fun start(cipher: BackupCipher) {
        if (container != null) return
        useCipher(cipher)
        IosLanguage.apply()
        open()
    }

    /** Opens the learner's data and lets what waited for it go on. False when the device is too full. */
    private fun open(): Boolean {
        if (container != null) return true
        container = openUnlessFull(::freeSpace, isFirstStart()) { IosContainer(settingsStore) }?.also { it.start() } ?: return false
        waiting.toList().also { waiting.clear() }.forEach { it() }
        return true
    }

    /** Runs [work] once the learner's data is open, which is at once on nearly every start. */
    fun whenOpen(work: () -> Unit) {
        if (container != null) work() else waiting += work
    }

    /** The page that says the device is full and tries again. What waits in [whenOpen] runs once that works. */
    fun fullDevicePage(): UIViewController = ComposeUIViewController {
        val settings by produceState<Settings?>(null) { value = SettingsRepository(settingsStore).currentOrDefaults() }
        settings?.let { s ->
            InterfaceLanguage(IosLanguage.shown) {
                OuiLearnTheme(s) { DeviceFullPage(s, computer = false, warnOfUninstalling = true, retry = { open() }, first = remember { isFirstStart() }) }
            }
        }
    }

    /** Whether the app never had its data open here. */
    private fun isFirstStart(): Boolean = !NSFileManager.defaultManager.fileExistsAtPath("$appFolder/${OuiDatabase.NAME}")

    /** The room left where the app keeps its data, in bytes. */
    @OptIn(ExperimentalForeignApi::class)
    private fun freeSpace(): Long =
        (NSFileManager.defaultManager.attributesOfFileSystemForPath(appFolder, null)?.get(NSFileSystemFreeSize) as? NSNumber)?.longLongValue ?: Long.MAX_VALUE

    /** Hands encrypted backups [cipher]; [start] does it, and the tests do it without opening any data. */
    fun useCipher(cipher: BackupCipher) {
        BackupCrypto.aesGcm = object : AesGcm {
            override fun seal(key: NSData, nonce: NSData, aad: NSData, plain: NSData) = cipher.seal(key, nonce, aad, plain)

            override fun open(key: NSData, nonce: NSData, aad: NSData, sealed: NSData) = cipher.open(key, nonce, aad, sealed)
        }
    }

    /** [reload] has WidgetKit read the Today widget's file again; the app calls it each time the file changes. */
    fun whenWidgetChanges(reload: () -> Unit) = whenOpen { started.widget.reload = reload }

    internal val started: IosContainer get() = checkNotNull(container) { "The learner's data isn't open" }

    /** The pages, for the SwiftUI app's tabs and stacks. They are there once the data is open ([whenOpen]). */
    val pages: Pages by lazy { Pages(started) }
}
