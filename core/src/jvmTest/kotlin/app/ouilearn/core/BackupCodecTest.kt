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
import app.ouilearn.core.backup.BackupCard
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.BackupFile
import app.ouilearn.core.backup.BackupReview
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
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

    /**
     * The JSON is written straight into the file, not made into one string first. The bytes must be
     * the string's, with notes that hold accents, ligatures, a no-break space, quotes, a backslash, a
     * line break, a tab, and characters outside the Basic Multilingual Plane. Half of a surrogate pair
     * on its own isn't text and can't be written as UTF-8 at all: the string's bytes give « ? » for
     * it and the stream's give the replacement character. Either way the backup still reads.
     */
    @Test
    fun theWrittenFileIsTheJsonTextInUtf8() {
        val notes = mapOf(
            "lx-coeur-noun" to "cœur, « là-bas », l’été, déjà vu",
            "user-1" to "quote \" backslash \\ line\nbreak\ttab \u0001 end",
            "user-2" to "😀 𝄞",
        )
        val full = backup.copy(notes = notes, reviews = List(3_000) { BackupReview("x", "fr_en", it.toLong(), 3, "Review", 1440, 5000) })
        assertEquals(BackupFile.encodeJson(full), codec.encode(full).toString(Charsets.UTF_8))
        assertEquals(BackupFile.encodeJson(full), GZIPInputStream(codec.encode(full, compress = true).inputStream()).readBytes().toString(Charsets.UTF_8))
        assertEquals(full, codec.decode(codec.encode(full, "pw".toCharArray(), compress = false), "pw".toCharArray()))
        val lone = backup.copy(notes = mapOf("user-3" to "a lone \uD83D half"))
        assertTrue(codec.decode(codec.encode(lone)).notes.getValue("user-3").let { it.startsWith("a lone ") && it.endsWith(" half") })
    }

    @Test
    fun compressedPlainRoundTripReadsWithJavasGzip() {
        val bytes = codec.encode(backup, compress = true)
        assertTrue(BackupFile.isGzipped(bytes) && !codec.isEncrypted(bytes))
        assertEquals(BackupFile.encodeJson(backup), GZIPInputStream(bytes.inputStream()).readBytes().toString(Charsets.UTF_8))
        assertEquals(backup, codec.decode(bytes))
    }

    /** A password always compresses before it encrypts, whatever the compression setting. */
    @Test
    fun anEncryptedBackupIsTheSameWithCompressionOff() {
        val bytes = codec.encode(backup, "correct horse".toCharArray(), compress = false)
        assertTrue(codec.isEncrypted(bytes))
        assertEquals(backup, codec.decode(bytes, "correct horse".toCharArray()))
    }

    @Test
    fun gzippedPlainRoundTrip() {
        val gzipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(codec.encode(backup)) } }.toByteArray()
        assertTrue(BackupFile.isGzipped(gzipped) && !codec.isEncrypted(gzipped))
        assertEquals(backup, codec.decode(gzipped))
        // Gzipped bytes that aren't a backup inside are no backup either.
        val other = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write("[1, 2]".toByteArray()) } }.toByteArray()
        assertFailsWith<BackupException.Unsupported> { codec.decode(other) }
    }

    @Test
    fun aGzippedFileThatIsNotJsonIsRefusedFromItsFirstBytes() {
        // 300 MB of spaces gzipped to about 300 KB: unpacked to the end, it would pass the 256 MB limit first.
        val spaces = ByteArray(1 shl 20) { ' '.code.toByte() }
        val zipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { z -> repeat(300) { z.write(spaces) } } }.toByteArray()
        assertEquals("Not an OuiLearn backup", assertFailsWith<BackupException.Unsupported> { codec.decode(zipped) }.message)
    }

    @Test
    fun aGzippedBackupIsReadAsItIsUnpackedAndStillCapped() {
        // 300 MB of a long list that gzips to under 1 MB: refused once the unpacked JSON passes 256 MB.
        val start = "{\"format\":\"${Backup.FORMAT}\",\"version\":1,\"list\":[".toByteArray()
        val items = ("\"" + "a".repeat(1_021) + "\",").repeat(1_024).toByteArray()
        val zipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { z -> z.write(start); repeat(300) { z.write(items) } } }.toByteArray()
        assertEquals("Backup is too large", assertFailsWith<BackupException.Unsupported> { codec.decode(zipped) }.message)

        // A gzipped backup cut short, as by an interrupted copy, is damaged rather than not a backup.
        val whole = codec.encode(backup.copy(reviews = List(3_000) { BackupReview("x", "fr_en", it.toLong(), 3, "Review", 1440, 5000) }), compress = true)
        assertEquals("Damaged backup", assertFailsWith<BackupException.Unsupported> { codec.decode(whole.copyOf(whole.size / 2)) }.message)
    }

    @Test
    fun aPlainBackupCutShortIsDamagedAndOtherJsonIsNoBackup() {
        val whole = testResource("backups/2.3.0.ouilearn").let { if (it[0] == 0x1F.toByte()) java.util.zip.GZIPInputStream(it.inputStream()).readBytes() else it }
        for (size in listOf(60, whole.size / 2, whole.size - 1)) assertFailsWith<BackupException.Damaged>("cut at $size") { codec.decode(whole.copyOf(size)) }
        val other = assertFailsWith<BackupException.Unsupported> { codec.decode("{\"cards\":[1,2".toByteArray()) }
        assertEquals("Not an OuiLearn backup", other.message)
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
