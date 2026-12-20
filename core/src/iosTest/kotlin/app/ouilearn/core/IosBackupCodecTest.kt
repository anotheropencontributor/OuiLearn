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

import app.ouilearn.core.backup.AesGcm
import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupCard
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupCrypto
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.deriveKey
import app.ouilearn.core.backup.gunzip
import app.ouilearn.core.backup.gzip
import app.ouilearn.core.backup.toByteArray
import app.ouilearn.core.backup.toNSData
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import platform.Foundation.NSData

/**
 * The iOS codec's own parts: PBKDF2, gzip and the header. AES-GCM comes from CryptoKit in the app,
 * whose tests read the encrypted fixture; here a stand-in that only checks the key takes its place.
 */
class IosBackupCodecTest {
    @BeforeTest
    fun useStandIn() {
        BackupCrypto.aesGcm = KeyCheckingStandIn
    }

    @AfterTest
    fun forget() {
        BackupCrypto.aesGcm = null
    }

    @Test
    fun pbkdf2GivesTheStandardResults() {
        assertEquals(
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            deriveKey("password".toCharArray(), "salt".encodeToByteArray(), 1).toHex(),
        )
        // A password with an accent counts as its UTF-8 bytes, as on the JVM.
        assertEquals(
            "44c4962bfafc63500cf05a751b10b6643efca8ab13cb733f8a10b9f4b5b47bd8",
            deriveKey("mot de passe é".toCharArray(), "saltsaltsaltsalt".encodeToByteArray(), 10_000).toHex(),
        )
    }

    @Test
    fun gzipFromAnotherToolUnzips() {
        val made = byteArrayOf(
            31, -117, 8, 0, 0, 0, 0, 0, 2, -1, 115, -54, -49, -53, -54, 47, 45, -46, 81, 56, -68, 60, 81, -95, 44, 81,
            -63, 30, 0, 80, -100, -62, -78, 17, 0, 0, 0,
        )
        assertEquals("Bonjour, ça va ?", gunzip(made).decodeToString())
    }

    @Test
    fun gzipRoundTripsLargeText() {
        val text = (1..20_000).joinToString(",") { "carte $it" }.encodeToByteArray()
        val zipped = gzip(text)
        assertTrue(zipped.size < text.size)
        assertEquals(31, zipped[0].toInt())
        assertEquals(text.toList(), gunzip(zipped).toList())
        assertFailsWith<BackupException.Unsupported> { gunzip(zipped.copyOf(zipped.size / 2)) }
    }

    @Test
    fun aGzippedFileThatIsNotJsonIsRefusedFromItsFirstBytes() {
        val notJson = gzip((1..20_000).joinToString(",") { "carte $it" }.encodeToByteArray())
        assertEquals("Not an OuiLearn backup", assertFailsWith<BackupException.Unsupported> { gunzip(notJson, json = true) }.message)
        val json = "{\"format\": \"ouilearn\"}"
        assertEquals(json, gunzip(gzip(json.encodeToByteArray()), json = true).decodeToString())
    }

    @Test
    fun encryptedRoundTripAndWrongPassword() {
        val codec = BackupCodec(iterations = 10_000)
        val backup = Backup(
            createdAt = 1L,
            appVersion = "test",
            cards = listOf(BackupCard("x", "fr_en", "Review", 0, 3.0, 5.0, 10L, 1L, 2, 0, "None", 1L)),
            reviews = emptyList(),
            settings = mapOf("region" to "qc"),
        )
        val bytes = codec.encode(backup, "correct horse".toCharArray())
        assertTrue(codec.isEncrypted(bytes))
        assertEquals(10_000, (bytes[5].toInt() and 0xFF shl 24) or (bytes[6].toInt() and 0xFF shl 16) or (bytes[7].toInt() and 0xFF shl 8) or (bytes[8].toInt() and 0xFF))
        assertEquals(backup, codec.decode(bytes, "correct horse".toCharArray()))
        assertFailsWith<BackupException.PasswordRequired> { codec.decode(bytes) }
        assertFailsWith<BackupException.WrongPassword> { codec.decode(bytes, "nope".toCharArray()) }
        assertFailsWith<BackupException.Unsupported> { codec.decode(bytes.copyOf(12), "correct horse".toCharArray()) }
    }

    @Test
    fun plainBackupsNeedNoCryptography() {
        BackupCrypto.aesGcm = null
        val backup = BackupCodec().decode(testResource("backups/1.0.0-rc.17.ouilearn"))
        assertEquals(BackupCodec().decode(BackupCodec().encode(backup)), backup)
    }

    /** Not encryption: it keeps the text as it is and puts the key in place of the tag, so a wrong key fails. */
    private object KeyCheckingStandIn : AesGcm {
        override fun seal(key: NSData, nonce: NSData, aad: NSData, plain: NSData): NSData =
            (plain.toByteArray() + key.toByteArray().copyOf(16)).toNSData()

        override fun open(key: NSData, nonce: NSData, aad: NSData, sealed: NSData): NSData? {
            val bytes = sealed.toByteArray()
            val text = bytes.copyOf(bytes.size - 16)
            val tag = bytes.copyOfRange(bytes.size - 16, bytes.size)
            return if (tag.contentEquals(key.toByteArray().copyOf(16))) text.toNSData() else null
        }
    }

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
