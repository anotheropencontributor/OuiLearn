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

/** Backup files on the JVM (Android and desktop), with Java's cryptography and gzip. */
actual class BackupCodec actual constructor(private val iterations: Int) {

    actual fun encode(backup: Backup, password: CharArray?, compress: Boolean): ByteArray {
        val plain = BackupFile.encodeJson(backup).toByteArray(Charsets.UTF_8)
        if (password == null || password.isEmpty()) return if (compress) gzip(plain) else plain

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        val sealed = cipher.doFinal(gzip(plain))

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
        return BackupFile.decodeJson(plain.toString(Charsets.UTF_8))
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

    private fun gzip(data: ByteArray): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(data) } }.toByteArray()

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
