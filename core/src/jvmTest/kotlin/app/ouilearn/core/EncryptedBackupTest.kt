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

package app.ouilearn.core

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.BackupFile
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The encrypted backup from 0.4.0-alpha, read with Java's cryptography. The iOS app's tests read it with CryptoKit. */
class EncryptedBackupTest {
    private val codec = BackupCodec()

    private fun bytes(name: String): ByteArray = testResource("backups/$name")

    private fun read(name: String, password: String? = null): Backup = codec.decode(bytes(name), password?.toCharArray())

    @Test
    fun encryptedBackupsLoadWithTheirPassword() {
        assertTrue(codec.isEncrypted(bytes("0.4.0-alpha-encrypted.ouilearn")))
        assertEquals(read("0.4.0-alpha.ouilearn"), read("0.4.0-alpha-encrypted.ouilearn", "correct horse battery staple"))
        assertFailsWith<BackupException.WrongPassword> { read("0.4.0-alpha-encrypted.ouilearn", "Correct horse battery staple") }
    }

    @Test
    fun theEncryptedHeaderIsLaidOutAsDocumented() {
        val file = bytes("0.4.0-alpha-encrypted.ouilearn")
        assertContentEquals("OUIB".encodeToByteArray(), file.copyOfRange(0, 4))
        assertEquals(BackupFile.ENCRYPTED_VERSION, file[4])
        assertEquals(10_000, java.nio.ByteBuffer.wrap(file, 5, 4).int)
    }
}
