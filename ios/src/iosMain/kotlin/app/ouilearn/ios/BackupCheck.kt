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

import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.toByteArray
import app.ouilearn.core.backup.toNSData
import platform.Foundation.NSData
import platform.Foundation.NSURL

/**
 * Backup files read and written outside the learner's data, for the app's tests: they check the
 * Swift cipher against files Android wrote, which Kotlin tests alone can't, as CryptoKit is Swift,
 * and the step that puts an automatic backup in its folder.
 */
object BackupCheck {
    private val codec = BackupCodec()

    /** Whether [encrypted] opens with [password] and holds what [plain] holds. */
    fun sameBackup(plain: NSData, encrypted: NSData, password: String): Boolean =
        codec.decode(plain.toByteArray(), null) == codec.decode(encrypted.toByteArray(), password.toCharArray())

    /** Whether [file] opens with [password]. */
    fun opens(file: NSData, password: String): Boolean = try {
        codec.decode(file.toByteArray(), password.toCharArray())
        true
    } catch (_: BackupException.WrongPassword) {
        false
    }

    /** Puts the file at [source] at [target], the way an automatic backup goes into its folder. */
    fun put(source: String, target: String): Boolean = putInPlace(NSURL.fileURLWithPath(source), NSURL.fileURLWithPath(target))

    /** The unencrypted backup [file], encrypted with [password]. */
    fun encrypt(file: NSData, password: String): NSData =
        codec.encode(codec.decode(file.toByteArray(), null), password.toCharArray()).toNSData()
}
