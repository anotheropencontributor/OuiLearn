/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupCard
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BackupCodecTest {
    private val codec = BackupCodec(iterations = 10_000)
    private val backup = Backup(
        createdAt = 1L,
        appVersion = "test",
        cards = listOf(BackupCard("x", "fr_en", "Review", 0, 3.0, 5.0, 10L, 1L, 2, 0, "None", 1L)),
        reviews = emptyList(),
        settings = mapOf("region" to "qc"),
    )

    @Test
    fun plainRoundTrip() {
        val bytes = codec.encode(backup)
        assertTrue(!codec.isEncrypted(bytes))
        assertEquals(backup, codec.decode(bytes))
    }

    @Test
    fun encryptedRoundTrip() {
        val bytes = codec.encode(backup, "correct horse".toCharArray())
        assertTrue(codec.isEncrypted(bytes))
        assertEquals(backup, codec.decode(bytes, "correct horse".toCharArray()))
    }

    @Test
    fun wrongPasswordFails() {
        val bytes = codec.encode(backup, "secret".toCharArray())
        assertFailsWith<BackupException.PasswordRequired> { codec.decode(bytes) }
        assertFailsWith<BackupException.WrongPassword> { codec.decode(bytes, "nope".toCharArray()) }
    }

    @Test
    fun garbageIsRejected() {
        assertFailsWith<BackupException.Unsupported> { codec.decode("{\"hello\":1}".toByteArray()) }
    }

    @Test
    fun aTruncatedEncryptedFileIsReportedAsDamaged() {
        val bytes = codec.encode(backup, "correct horse".toCharArray())
        assertFailsWith<BackupException.Unsupported> { codec.decode(bytes.copyOf(12), "correct horse".toCharArray()) }
    }
}
