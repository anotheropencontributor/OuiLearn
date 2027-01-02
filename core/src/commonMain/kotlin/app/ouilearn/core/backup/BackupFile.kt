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

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed class BackupException(message: String) : Exception(message) {
    class PasswordRequired : BackupException("This backup is encrypted")
    class WrongPassword : BackupException("Wrong password or damaged file")

    /** Not a backup, unless it is one of the next two, which a learner can do something about. */
    open class Unsupported(detail: String) : BackupException(detail)
    class Newer : Unsupported("Made by a newer version of OuiLearn")

    /** A backup that was cut short or changed on its way, as by a download that stopped. */
    class Damaged : Unsupported("Damaged backup")
}

/**
 * What every platform shares about backup files. The full description, with the rules for changing
 * the format, is in docs/DATA.md.
 *
 * A plain backup is a [Backup] as UTF-8 JSON, gzipped unless the learner turned compression off.
 * Readers from 1.1.0 take both; versions before it refuse a gzipped one as not a backup. An
 * encrypted backup is a header and the gzipped JSON sealed with AES-256-GCM:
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
 * Gzip and the cryptography come from the platform, so each platform has its own `BackupCodec`.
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

    /** The PBKDF2 iterations a new encrypted backup uses. */
    const val DEFAULT_ITERATIONS = 600_000

    /** Iteration counts a reader accepts. Anything else is a damaged header, not a slow password. */
    val ITERATIONS = 10_000..10_000_000

    /** Also writes the JSON straight to a stream on the JVM (`BackupCodec`), so it must stay as it is here. */
    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    /** How many bytes from the start of a file [looksLikeBackup] needs. */
    const val START_BYTES = 16

    /** The name of the format is the first thing in the JSON, so it is within this many characters or bytes. */
    internal const val NAMED_WITHIN = 64

    /** The mark some text editors put at the start of a UTF-8 file they save: U+FEFF, as bytes and as text. */
    internal val BYTE_ORDER_MARK = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    private const val BYTE_ORDER_MARK_TEXT = "\uFEFF"

    fun isEncrypted(bytes: ByteArray): Boolean = bytes.startsWith(MAGIC)

    /** The first two bytes of every gzip stream. */
    private val GZIP_MAGIC = byteArrayOf(0x1F, 0x8B.toByte())

    /** Whether a plain backup is gzipped JSON. */
    fun isGzipped(bytes: ByteArray): Boolean = bytes.startsWith(GZIP_MAGIC)

    /**
     * Whether a file that begins with [start] can be a backup: an encrypted one, gzipped JSON or JSON.
     * A reader checks this before it loads up to [MAX_JSON_BYTES] of a file that turns out to be a photo.
     */
    fun looksLikeBackup(start: ByteArray): Boolean = isEncrypted(start) || isGzipped(start) || looksLikeJson(start)

    /**
     * Whether [start] can begin a backup's JSON: an opening brace, after a byte-order mark and spaces.
     * A gzipped file is checked with it once its first [START_BYTES] are unpacked.
     */
    fun looksLikeJson(start: ByteArray): Boolean {
        val text = if (start.startsWith(BYTE_ORDER_MARK)) start.drop(BYTE_ORDER_MARK.size) else start.asList()
        return text.firstOrNull { it.toInt().toChar() !in " \n\r\t" } == '{'.code.toByte()
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    fun encodeJson(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    @Serializable
    internal data class BackupHeader(val format: String = "", val version: Int = 0)

    /**
     * Reads a backup's JSON. Fields this version doesn't know are skipped and missing ones take their
     * defaults, so newer and older backups of the same version both load. A byte-order mark
     * in front, left by a text editor that saved the file again, is skipped.
     */
    fun decodeJson(file: String): Backup {
        if (file.length > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup file is too large")
        val text = file.removePrefix(BYTE_ORDER_MARK_TEXT)
        return decodeJson(text.take(NAMED_WITHIN), { json.decodeFromString(BackupHeader.serializer(), text) }, { json.decodeFromString(Backup.serializer(), text) })
    }

    /**
     * [decodeJson] with the parsing left to the caller, who reads the JSON without its byte-order mark:
     * [header] reads only the format and version, and [backup] the whole backup once those are known.
     * JSON that can't be read and has the name of the format in its [start] is a damaged backup.
     */
    internal fun decodeJson(start: String, header: () -> BackupHeader, backup: () -> Backup): Backup {
        fun unread() = if (Backup.FORMAT in start) BackupException.Damaged() else BackupException.Unsupported("Not an OuiLearn backup")
        val header = try {
            header()
        } catch (e: SerializationException) {
            throw unread()
        } catch (e: IllegalArgumentException) {
            throw unread()
        }
        if (header.format != Backup.FORMAT || header.version < 1) throw BackupException.Unsupported("Not an OuiLearn backup")
        if (header.version > Backup.NEWEST_VERSION) throw BackupException.Newer()
        return try {
            backup()
        } catch (e: SerializationException) {
            throw unread()
        } catch (e: IllegalArgumentException) {
            throw unread()
        }
    }
}
