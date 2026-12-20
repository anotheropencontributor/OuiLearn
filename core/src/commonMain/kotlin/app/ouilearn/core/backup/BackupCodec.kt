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

/**
 * Reads and writes backup files, laid out as [BackupFile] describes. Each platform has its own
 * version, with its own gzip and cryptography; the backups in core's test resources check that every
 * one reads the same files.
 */
expect class BackupCodec(iterations: Int = BackupFile.DEFAULT_ITERATIONS) {
    /**
     * An encrypted backup when [password] isn't empty, which is always compressed first. Otherwise
     * the JSON, gzipped when [compress] is set: versions before 1.1.0 refuse that as not a backup.
     */
    fun encode(backup: Backup, password: CharArray? = null, compress: Boolean = false): ByteArray

    fun isEncrypted(bytes: ByteArray): Boolean

    /** Throws a [BackupException] for a damaged, foreign or newer file, or a missing or wrong password. */
    fun decode(bytes: ByteArray, password: CharArray? = null): Backup
}
