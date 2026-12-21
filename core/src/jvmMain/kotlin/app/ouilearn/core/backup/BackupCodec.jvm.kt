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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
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
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

/** Backup files on the JVM (Android and desktop), with Java's cryptography and gzip. */
actual class BackupCodec actual constructor(private val iterations: Int) {

    actual fun encode(backup: Backup, password: CharArray?, compress: Boolean): ByteArray {
        val encrypt = password != null && password.isNotEmpty()
        // The JSON goes straight into the file's bytes, compressed as it is written. Made into one
        // string first, a few years of reviews needed more memory than many phones give an app.
        val out = ByteArrayOutputStream()
        if (encrypt || compress) GZIPOutputStream(out).use { writeJson(backup, it) } else writeJson(backup, out)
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
        val plain = if (isEncrypted(bytes)) {
            if (password == null || password.isEmpty()) throw BackupException.PasswordRequired()
            decrypt(bytes, password)
        } else {
            if (bytes.size > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup is too large")
            if (BackupFile.isGzipped(bytes)) unzipPlain(bytes) else bytes
        }
        return decodeJson(plain)
    }

    /**
     * Reads the JSON from its bytes as they are, rather than from one string made of them first: for
     * a few years of reviews, that string took more memory than many phones give an app.
     */
    @OptIn(ExperimentalSerializationApi::class)
    private fun decodeJson(bytes: ByteArray): Backup {
        val bom = BackupFile.BYTE_ORDER_MARK
        val from = if (bytes.size >= bom.size && bom.indices.all { bytes[it] == bom[it] }) bom.size else 0
        fun input() = ByteArrayInputStream(bytes, from, bytes.size - from)
        return BackupFile.decodeJson(
            header = { BackupFile.json.decodeFromStream(BackupFile.BackupHeader.serializer(), input()) },
            backup = { BackupFile.json.decodeFromStream(Backup.serializer(), input()) },
        )
    }

    private fun unzipPlain(bytes: ByteArray): ByteArray = try {
        gunzip(bytes, json = true)
    } catch (e: java.io.IOException) {
        throw BackupException.Unsupported("Damaged backup")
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
            gunzip(cipher.doFinal(bytes, HEADER_BYTES, bytes.size - HEADER_BYTES))
        } catch (e: GeneralSecurityException) {
            throw BackupException.WrongPassword()
        } catch (e: java.io.IOException) {
            throw BackupException.Unsupported("Damaged backup")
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
     * With [json], a file whose first unpacked bytes can't begin JSON is refused there, rather than
     * once up to [MAX_JSON_BYTES] of it is unpacked, which a phone may not have the memory for: any
     * gzipped file passes [BackupFile.looksLikeBackup].
     */
    private fun gunzip(data: ByteArray, json: Boolean = false): ByteArray =
        GZIPInputStream(ByteArrayInputStream(data)).use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var checked = !json
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (out.size() + n > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup is too large")
                out.write(buffer, 0, n)
                if (!checked && out.size() >= BackupFile.START_BYTES) {
                    checked = true
                    if (!BackupFile.looksLikeJson(out.toByteArray())) throw BackupException.Unsupported("Not an OuiLearn backup")
                }
            }
            out.toByteArray()
        }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
