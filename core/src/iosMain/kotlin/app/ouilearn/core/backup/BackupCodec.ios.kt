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

@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package app.ouilearn.core.backup

import app.ouilearn.core.backup.BackupFile.ENCRYPTED_VERSION
import app.ouilearn.core.backup.BackupFile.HEADER_BYTES
import app.ouilearn.core.backup.BackupFile.IV_BYTES
import app.ouilearn.core.backup.BackupFile.KEY_BITS
import app.ouilearn.core.backup.BackupFile.MAGIC
import app.ouilearn.core.backup.BackupFile.MAX_JSON_BYTES
import app.ouilearn.core.backup.BackupFile.SALT_BYTES
import app.ouilearn.core.backup.BackupFile.START_BYTES
import app.ouilearn.core.backup.BackupFile.TAG_BITS
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCKeyDerivationPBKDF
import platform.CoreCrypto.kCCPBKDF2
import platform.CoreCrypto.kCCPRFHmacAlgSHA256
import platform.CoreCrypto.kCCSuccess
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault
import platform.posix.memcpy
import platform.zlib.ZLIB_VERSION
import platform.zlib.Z_DEFAULT_COMPRESSION
import platform.zlib.Z_DEFAULT_STRATEGY
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.deflate
import platform.zlib.deflateBound
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2_
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2_
import platform.zlib.z_stream

/**
 * AES-256-GCM. On iOS only CryptoKit offers it, and CryptoKit can only be called from Swift, so the
 * app sets [BackupCrypto.aesGcm] to its Swift version as it starts.
 */
interface AesGcm {
    /** [plain] sealed with [key] and [nonce], [aad] authenticated with it: the ciphertext, then the 16-byte tag. */
    fun seal(key: NSData, nonce: NSData, aad: NSData, plain: NSData): NSData

    /** What [sealed] (ciphertext then tag) holds, or null when the tag doesn't match: a wrong key or a changed file. */
    fun open(key: NSData, nonce: NSData, aad: NSData, sealed: NSData): NSData?
}

/** Where the iOS app puts its [AesGcm] before any backup is read or written. */
object BackupCrypto {
    var aesGcm: AesGcm? = null
}

/**
 * Backup files on iOS: PBKDF2 from CommonCrypto, random bytes from the Security framework, gzip from
 * zlib and AES-GCM from [BackupCrypto]. The files are the same as the JVM's, byte for byte in layout.
 */
actual class BackupCodec actual constructor(private val iterations: Int) {

    actual fun encode(backup: Backup, password: CharArray?, compress: Boolean): ByteArray {
        val plain = BackupFile.encodeJson(backup).encodeToByteArray()
        if (password == null || password.isEmpty()) return if (compress) gzip(plain) else plain

        val salt = randomBytes(SALT_BYTES)
        val iv = randomBytes(IV_BYTES)
        val key = deriveKey(password, salt, iterations)
        val sealed = try {
            aesGcm().seal(key.toNSData(), iv.toNSData(), MAGIC.toNSData(), gzip(plain).toNSData()).toByteArray()
        } finally {
            key.fill(0)
        }
        check(sealed.size >= TAG_BITS / 8) { "AES-GCM gave no tag" }

        val out = ByteArray(HEADER_BYTES + sealed.size)
        MAGIC.copyInto(out, 0)
        out[MAGIC.size] = ENCRYPTED_VERSION
        writeInt(out, MAGIC.size + 1, iterations)
        salt.copyInto(out, MAGIC.size + 5)
        iv.copyInto(out, MAGIC.size + 5 + SALT_BYTES)
        sealed.copyInto(out, HEADER_BYTES)
        return out
    }

    actual fun isEncrypted(bytes: ByteArray): Boolean = BackupFile.isEncrypted(bytes)

    actual fun decode(bytes: ByteArray, password: CharArray?): Backup {
        val plain = if (isEncrypted(bytes)) {
            if (password == null || password.isEmpty()) throw BackupException.PasswordRequired()
            decrypt(bytes, password)
        } else {
            if (bytes.size > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup is too large")
            if (BackupFile.isGzipped(bytes)) gunzip(bytes, json = true) else bytes
        }
        return BackupFile.decodeJson(plain.decodeToString())
    }

    private fun decrypt(bytes: ByteArray, password: CharArray): ByteArray {
        // A file cut short (an interrupted copy or download) can't even hold the header.
        if (bytes.size < HEADER_BYTES + TAG_BITS / 8) throw BackupException.Unsupported("Damaged backup")
        if (bytes[MAGIC.size] != ENCRYPTED_VERSION) throw BackupException.Unsupported("Made by a newer version of OuiLearn")
        val rounds = readInt(bytes, MAGIC.size + 1)
        if (rounds !in BackupFile.ITERATIONS) throw BackupException.Unsupported("Damaged backup header")
        val salt = bytes.copyOfRange(MAGIC.size + 5, MAGIC.size + 5 + SALT_BYTES)
        val iv = bytes.copyOfRange(MAGIC.size + 5 + SALT_BYTES, HEADER_BYTES)
        val key = deriveKey(password, salt, rounds)
        val opened = try {
            aesGcm().open(key.toNSData(), iv.toNSData(), MAGIC.toNSData(), bytes.copyOfRange(HEADER_BYTES, bytes.size).toNSData())
        } finally {
            key.fill(0)
        } ?: throw BackupException.WrongPassword()
        return gunzip(opened.toByteArray())
    }

    private fun aesGcm(): AesGcm = checkNotNull(BackupCrypto.aesGcm) { "BackupCrypto.aesGcm is not set" }
}

/** PBKDF2-HMAC-SHA256 of the password's UTF-8 bytes, as the JVM takes them, [KEY_BITS] long. */
internal fun deriveKey(password: CharArray, salt: ByteArray, rounds: Int): ByteArray {
    val text = password.concatToString()
    val key = ByteArray(KEY_BITS / 8)
    val status = salt.usePinned { s ->
        key.usePinned { k ->
            // The password goes in as a C string, which Kotlin/Native writes in UTF-8.
            CCKeyDerivationPBKDF(
                kCCPBKDF2.convert(),
                text,
                text.encodeToByteArray().size.convert(),
                s.addressOf(0).reinterpret<UByteVar>(),
                salt.size.convert(),
                kCCPRFHmacAlgSHA256.convert(),
                rounds.convert(),
                k.addressOf(0).reinterpret<UByteVar>(),
                key.size.convert(),
            )
        }
    }
    check(status == kCCSuccess) { "PBKDF2 failed: $status" }
    return key
}

private fun randomBytes(count: Int): ByteArray {
    val bytes = ByteArray(count)
    val status = bytes.usePinned { SecRandomCopyBytes(kSecRandomDefault, count.convert(), it.addressOf(0)) }
    check(status == errSecSuccess) { "No random bytes: $status" }
    return bytes
}

/** Window bits for zlib that ask for a gzip header and trailer, as Java's GZIP streams write. */
private const val GZIP_WINDOW = 15 + 16

internal fun gzip(data: ByteArray): ByteArray = memScoped {
    val stream = alloc<z_stream>()
    check(deflateInit2_(stream.ptr, Z_DEFAULT_COMPRESSION, Z_DEFLATED, GZIP_WINDOW, 8, Z_DEFAULT_STRATEGY, ZLIB_VERSION, sizeOf<z_stream>().toInt()) == Z_OK)
    try {
        // deflateBound covers the gzip header and trailer once the stream is set up for them.
        val out = ByteArray(deflateBound(stream.ptr, data.size.convert()).toInt())
        val input = if (data.isEmpty()) ByteArray(1) else data
        input.usePinned { inp ->
            out.usePinned { outp ->
                stream.next_in = inp.addressOf(0).reinterpret()
                stream.avail_in = data.size.convert()
                stream.next_out = outp.addressOf(0).reinterpret()
                stream.avail_out = out.size.convert()
                check(deflate(stream.ptr, Z_FINISH) == Z_STREAM_END) { "gzip ran out of room" }
            }
        }
        out.copyOf(stream.total_out.toInt())
    } finally {
        deflateEnd(stream.ptr)
    }
}

/**
 * Unzips a backup, refusing more than [MAX_JSON_BYTES]; a damaged or cut-short stream is a damaged backup.
 * With [json], a file whose first unpacked bytes can't begin JSON is refused there, rather than once up
 * to [MAX_JSON_BYTES] of it is unpacked: any gzipped file passes [BackupFile.looksLikeBackup].
 */
internal fun gunzip(data: ByteArray, json: Boolean = false): ByteArray = memScoped {
    val stream = alloc<z_stream>()
    if (data.isEmpty() || inflateInit2_(stream.ptr, GZIP_WINDOW, ZLIB_VERSION, sizeOf<z_stream>().toInt()) != Z_OK) {
        throw BackupException.Unsupported("Damaged backup")
    }
    try {
        val parts = ArrayList<ByteArray>()
        var total = 0
        val chunk = ByteArray(CHUNK)
        data.usePinned { inp ->
            chunk.usePinned { buffer ->
                stream.next_in = inp.addressOf(0).reinterpret()
                stream.avail_in = data.size.convert()
                while (true) {
                    stream.next_out = buffer.addressOf(0).reinterpret()
                    stream.avail_out = CHUNK.convert()
                    val result = inflate(stream.ptr, Z_NO_FLUSH)
                    val produced = CHUNK - stream.avail_out.toInt()
                    if (produced > 0) {
                        total += produced
                        if (total > MAX_JSON_BYTES) throw BackupException.Unsupported("Backup is too large")
                        parts += chunk.copyOf(produced)
                        if (json && total - produced < START_BYTES && total >= START_BYTES && !BackupFile.looksLikeJson(head(parts))) {
                            throw BackupException.Unsupported("Not an OuiLearn backup")
                        }
                    }
                    // Each call gets an empty buffer, so anything but OK or the end means the stream is
                    // damaged or ran out before its end.
                    if (result == Z_STREAM_END) break
                    if (result != Z_OK) throw BackupException.Unsupported("Damaged backup")
                }
            }
        }
        val out = ByteArray(total)
        var at = 0
        for (part in parts) {
            part.copyInto(out, at)
            at += part.size
        }
        out
    } finally {
        inflateEnd(stream.ptr)
    }
}

private const val CHUNK = 64 * 1024

/** The first [START_BYTES] of what [parts] hold together. */
private fun head(parts: List<ByteArray>): ByteArray {
    val out = ByteArray(START_BYTES)
    var at = 0
    for (part in parts) {
        val take = minOf(part.size, out.size - at)
        part.copyInto(out, at, 0, take)
        at += take
        if (at == out.size) break
    }
    return out
}

private fun writeInt(bytes: ByteArray, at: Int, value: Int) {
    for (i in 0 until 4) bytes[at + i] = (value ushr (24 - 8 * i)).toByte()
}

private fun readInt(bytes: ByteArray, at: Int): Int =
    (0 until 4).fold(0) { acc, i -> (acc shl 8) or (bytes[at + i].toInt() and 0xFF) }

fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.convert()) }

fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val out = ByteArray(size)
    if (size > 0) out.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return out
}
