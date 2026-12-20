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

import app.ouilearn.core.backup.AesGcm
import app.ouilearn.core.backup.BackupCrypto
import app.ouilearn.ui.IosLanguage
import platform.Foundation.NSData

/**
 * AES-GCM for encrypted backups, which the Swift side gives from CryptoKit: Kotlin can't call
 * CryptoKit, a Swift-only framework.
 */
interface BackupCipher {
    fun seal(key: NSData, nonce: NSData, aad: NSData, plain: NSData): NSData

    fun open(key: NSData, nonce: NSData, aad: NSData, sealed: NSData): NSData?
}

/** The app as Swift sees it: started once, then asked for its pages. */
object OuiLearnApp {
    private var container: IosContainer? = null

    /** Reads the kept language and opens the learner's data; call once, before [pages]. */
    fun start(cipher: BackupCipher) {
        if (container != null) return
        useCipher(cipher)
        IosLanguage.apply()
        container = IosContainer().also { it.start() }
    }

    /** Hands encrypted backups [cipher]; [start] does it, and the tests do it without opening any data. */
    fun useCipher(cipher: BackupCipher) {
        BackupCrypto.aesGcm = object : AesGcm {
            override fun seal(key: NSData, nonce: NSData, aad: NSData, plain: NSData) = cipher.seal(key, nonce, aad, plain)

            override fun open(key: NSData, nonce: NSData, aad: NSData, sealed: NSData) = cipher.open(key, nonce, aad, sealed)
        }
    }

    /** [reload] has WidgetKit read the Today widget's file again; the app calls it each time the file changes. */
    fun whenWidgetChanges(reload: () -> Unit) {
        started.widget.reload = reload
    }

    internal val started: IosContainer get() = checkNotNull(container) { "OuiLearnApp.start comes first" }

    /** The pages, for the SwiftUI app's tabs and stacks; [start] comes first. */
    val pages: Pages by lazy { Pages(started) }
}
