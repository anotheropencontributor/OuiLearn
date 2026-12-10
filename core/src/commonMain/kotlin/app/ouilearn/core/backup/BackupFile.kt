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

package app.ouilearn.core.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed class BackupException(message: String) : Exception(message) {
    class PasswordRequired : BackupException("This backup is encrypted")
    class WrongPassword : BackupException("Wrong password or damaged file")
    class Unsupported(detail: String) : BackupException(detail)
}

/**
 * What every platform shares about backup files. The full description, with the rules for changing
 * the format, is in docs/DATA.md.
 *
 * A plain backup is a [Backup] as UTF-8 JSON. An encrypted backup is a header and the gzipped JSON
 * sealed with AES-256-GCM:
 *
 * | Bytes | Holds                                                                     |
 * |-------|---------------------------------------------------------------------------|
 * | 4     | [MAGIC], "OUIB" in ASCII                                                  |
 * | 1     | [ENCRYPTED_VERSION]                                                       |
 * | 4     | PBKDF2 iterations, a big-endian signed integer                            |
 * | 16    | salt                                                                      |
 * | 12    | AES-GCM nonce                                                             |
 * | rest  | AES-256-GCM of gzip(JSON), with [MAGIC] as associated data and the 16-byte tag at the end |
 *
 * The key is PBKDF2-HMAC-SHA256 of the password's UTF-8 bytes with that salt and count, 256 bits long.
 * Gzip and the cryptography come from the platform, so they live in `BackupCodec` (JVM).
 */
object BackupFile {
    val MAGIC: ByteArray = "OUIB".encodeToByteArray()
    const val ENCRYPTED_VERSION: Byte = 1
    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val TAG_BITS = 128
    const val KEY_BITS = 256
    const val HEADER_BYTES = 4 + 1 + 4 + SALT_BYTES + IV_BYTES

    /**
     * The largest backup JSON a reader accepts, as a file or once decompressed. A review takes about
     * 140 bytes, so this holds well over a million of them, while a damaged or crafted file can't
     * fill the phone's memory.
     */
    const val MAX_JSON_BYTES = 256 * 1024 * 1024

    /** Iteration counts a reader accepts. Anything else is a damaged header, not a slow password. */
    val ITERATIONS = 10_000..10_000_000

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun isEncrypted(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC.size) return false
        for (i in MAGIC.indices) if (bytes[i] != MAGIC[i]) return false
        return true
    }

    fun encodeJson(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    /**
     * Reads a backup's JSON. Fields this version doesn't know are skipped and missing ones take their
     * defaults, so newer and older backups of the same [Backup.VERSION] both load.
     */
    @Serializable
    private data class BackupHeader(val format: String = "", val version: Int = 0)

    fun decodeJson(text: String): Backup {
        if (text.length > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup file is too large")
        val header = try {
            json.decodeFromString(BackupHeader.serializer(), text)
        } catch (e: SerializationException) {
            throw BackupException.Unsupported("Not an OuiLearn backup")
        } catch (e: IllegalArgumentException) {
            throw BackupException.Unsupported("Not an OuiLearn backup")
        }
        if (header.format != Backup.FORMAT || header.version < 1) throw BackupException.Unsupported("Not an OuiLearn backup")
        if (header.version > Backup.VERSION) throw BackupException.Unsupported("Made by a newer version of OuiLearn")
        return try {
            json.decodeFromString(Backup.serializer(), text)
        } catch (e: SerializationException) {
            throw BackupException.Unsupported("Not an OuiLearn backup")
        } catch (e: IllegalArgumentException) {
            throw BackupException.Unsupported("Not an OuiLearn backup")
        }
    }
}
