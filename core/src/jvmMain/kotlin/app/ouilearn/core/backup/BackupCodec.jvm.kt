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

package app.ouilearn.core.backup

import app.ouilearn.core.backup.BackupFile.ENCRYPTED_VERSION
import app.ouilearn.core.backup.BackupFile.HEADER_BYTES
import app.ouilearn.core.backup.BackupFile.IV_BYTES
import app.ouilearn.core.backup.BackupFile.KEY_BITS
import app.ouilearn.core.backup.BackupFile.MAGIC
import app.ouilearn.core.backup.BackupFile.MAX_JSON_BYTES
import app.ouilearn.core.backup.BackupFile.SALT_BYTES
import app.ouilearn.core.backup.BackupFile.TAG_BITS
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

/** Backup files on the JVM (Android and desktop), with Java's cryptography and gzip. */
actual class BackupCodec actual constructor(private val iterations: Int) {

    actual fun encode(backup: Backup, password: CharArray?, compress: Boolean): ByteArray {
        val encrypt = password != null && password.isNotEmpty()
        // The JSON goes straight into the file's bytes, compressed as it is written. Made into one
        // string first, a few years of reviews needed more memory than many phones give an app.
        val out = Blocks()
        if (encrypt || compress) GZIPOutputStream(out, BLOCK_BYTES).use { writeJson(backup, it) } else writeJson(backup, out)
        val written = out.toByteArray()
        if (!encrypt) return written

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        val sealed = cipher.doFinal(written)

        return ByteBuffer.allocate(HEADER_BYTES + sealed.size)
            .put(MAGIC).put(ENCRYPTED_VERSION).putInt(iterations).put(salt).put(iv).put(sealed)
            .array()
    }

    actual fun isEncrypted(bytes: ByteArray): Boolean = BackupFile.isEncrypted(bytes)

    actual fun decode(bytes: ByteArray, password: CharArray?): Backup {
        if (isEncrypted(bytes)) {
            if (password == null || password.isEmpty()) throw BackupException.PasswordRequired()
            val zipped = decrypt(bytes, password)
            return read { GZIPInputStream(zipped.inputStream()) }
        }
        if (bytes.size > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup is too large")
        if (!BackupFile.isGzipped(bytes)) return read { bytes.inputStream() }
        // Any gzipped file passes BackupFile.looksLikeBackup, so its first unpacked bytes are checked
        // before the rest of it is read.
        val start = damagedIfIo { GZIPInputStream(bytes.inputStream()).use { it.readUpTo(BackupFile.START_BYTES) } }
        if (!BackupFile.looksLikeJson(start)) throw BackupException.Unsupported("Not an OuiLearn backup")
        return read { GZIPInputStream(bytes.inputStream()) }
    }

    /**
     * Reads the JSON as it is unpacked, from [open], once for its header and once whole. A long
     * history read into one string first, and as bytes before that, took more memory than many
     * phones give an app.
     */
    private fun read(open: () -> InputStream): Backup = damagedIfIo {
        BackupFile.decodeJson(
            header = { parse(BackupFile.BackupHeader.serializer(), open) },
            backup = { parse(Backup.serializer(), open) },
        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun <T> parse(strategy: DeserializationStrategy<T>, open: () -> InputStream): T =
        Capped(open()).use { BackupFile.json.decodeFromStream(strategy, it.withoutByteOrderMark()) }

    private inline fun <T> damagedIfIo(block: () -> T): T = try {
        block()
    } catch (e: java.io.IOException) {
        throw BackupException.Unsupported("Damaged backup")
    }

    /** A stream that refuses to give more than [MAX_JSON_BYTES], so a crafted file can't fill the memory. */
    private class Capped(private val input: InputStream) : InputStream() {
        private var count = 0L

        override fun read(): Int = input.read().also { if (it >= 0) counted(1) }

        override fun read(b: ByteArray, off: Int, len: Int): Int = input.read(b, off, len).also { if (it > 0) counted(it) }

        private fun counted(n: Int) {
            count += n
            if (count > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup is too large")
        }

        override fun close() = input.close()
    }

    /** The stream without the byte-order mark some text editors put in front when they save a file again. */
    private fun InputStream.withoutByteOrderMark(): InputStream {
        val buffered = BufferedInputStream(this)
        buffered.mark(BackupFile.BYTE_ORDER_MARK.size)
        if (!buffered.readUpTo(BackupFile.BYTE_ORDER_MARK.size).contentEquals(BackupFile.BYTE_ORDER_MARK)) buffered.reset()
        return buffered
    }

    // InputStream.readNBytes needs Android 13.
    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val out = ByteArray(limit)
        var n = 0
        while (n < limit) {
            val read = read(out, n, limit - n)
            if (read < 0) break
            n += read
        }
        return if (n == limit) out else out.copyOf(n)
    }

    private fun decrypt(bytes: ByteArray, password: CharArray): ByteArray {
        // A file cut short (an interrupted copy or download) can't even hold the header.
        if (bytes.size < HEADER_BYTES + TAG_BITS / 8) throw BackupException.Unsupported("Damaged backup")
        val buffer = ByteBuffer.wrap(bytes)
        buffer.position(MAGIC.size)
        val version = buffer.get()
        if (version != ENCRYPTED_VERSION) throw BackupException.Unsupported("Made by a newer version of OuiLearn")
        val rounds = buffer.int
        if (rounds !in BackupFile.ITERATIONS) throw BackupException.Unsupported("Damaged backup header")
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val iv = ByteArray(IV_BYTES).also(buffer::get)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, rounds), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(MAGIC)
            cipher.doFinal(bytes, HEADER_BYTES, bytes.size - HEADER_BYTES)
        } catch (e: GeneralSecurityException) {
            throw BackupException.WrongPassword()
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, rounds: Int): SecretKeySpec {
        // The JVM's and Android's PBKDF2 take the password's characters as UTF-8.
        val spec = PBEKeySpec(password, salt, rounds, KEY_BITS)
        try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(key, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    /** The same bytes as [BackupFile.encodeJson] in UTF-8, without the whole text in memory at once. */
    @OptIn(ExperimentalSerializationApi::class)
    private fun writeJson(backup: Backup, out: OutputStream) =
        BackupFile.json.encodeToStream(Backup.serializer(), backup, out)

    /**
     * Bytes written in blocks and put together once at the end. A [java.io.ByteArrayOutputStream] doubles its
     * array as it grows, so a large plain backup briefly needed three times its size.
     */
    private class Blocks : OutputStream() {
        private val full = ArrayList<ByteArray>()
        private var block = ByteArray(BLOCK_BYTES)
        private var used = 0

        override fun write(b: Int) {
            if (used == block.size) next()
            block[used++] = b.toByte()
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            var from = off
            var left = len
            while (left > 0) {
                if (used == block.size) next()
                val n = minOf(left, block.size - used)
                b.copyInto(block, used, from, from + n)
                used += n
                from += n
                left -= n
            }
        }

        private fun next() {
            full += block
            block = ByteArray(BLOCK_BYTES)
            used = 0
        }

        fun toByteArray(): ByteArray {
            val all = ByteArray(full.size * BLOCK_BYTES + used)
            full.forEachIndexed { i, b -> b.copyInto(all, i * BLOCK_BYTES) }
            block.copyInto(all, full.size * BLOCK_BYTES, 0, used)
            return all
        }
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val BLOCK_BYTES = 256 * 1024
    }
}
