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
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.backup.BackupException
import app.ouilearn.core.backup.BackupFile
import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Every version's backups must load in every later version. The files in `resources/backups` were
 * written by each release; see the README there.
 */
class BackupFormatTest {
    private val codec = BackupCodec()

    private fun bytes(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/backups/$name")) { "missing fixture $name" }.use { it.readBytes() }

    private fun read(name: String, password: String? = null): Backup = codec.decode(bytes(name), password?.toCharArray())

    /** What every version's backup holds, whichever version wrote it. */
    private fun checkCommonParts(backup: Backup) {
        assertEquals(Backup.FORMAT, backup.format)
        assertEquals(1, backup.version)
        assertEquals(4, backup.cards.size)
        val bonAppetit = backup.cards.first { it.entryId == "tp-bon-appetit" }
        assertEquals("fr_en", bonAppetit.direction)
        assertEquals("Review", bonAppetit.state)
        assertEquals(21.5, bonAppetit.stability)
        assertEquals(1_766_100_000_000L, bonAppetit.lastReview)
        val own = backup.cards.first { it.entryId.startsWith("user-") }
        assertNull(own.lastReview)
        assertNull(own.introducedAt)
        assertEquals(1, own.priority)
        assertEquals("Mastered", backup.cards.first { it.entryId == "lx-vie-noun" }.flag)
        assertEquals(listOf(3, 1, 3), backup.reviews.map { it.rating })
        assertEquals(listOf("New", "Review", "Learning"), backup.reviews.map { it.stateBefore })
        val entry = backup.customEntries.single()
        assertEquals(own.entryId, entry.id)
        assertEquals(Gender.Feminine, entry.gender)
        assertEquals(Region.Quebec, entry.region)
        assertEquals("Quebec", backup.settings["region"])
        assertEquals("food,travel", backup.settings["topics"])
        assertEquals("« quelque chose » is masculine: quelque chose de bon", backup.notes["lx-chose-noun"])
    }

    @Test
    fun backupsFrom010AlphaTo020BetaLoad() {
        val backup = read("0.1.0-alpha.ouilearn")
        checkCommonParts(backup)
        assertEquals(emptyList(), backup.lessons)
        assertEquals(emptyList(), backup.genderMissed)
    }

    @Test
    fun backupsFrom030AlphaLoadWithLessonScores() {
        val backup = read("0.3.0-alpha.ouilearn")
        checkCommonParts(backup)
        assertEquals(listOf(BackupLesson("a1-cafe", 8, 9, 2, 1_767_000_000_000L)), backup.lessons)
        assertEquals(emptyList(), backup.genderMissed)
    }

    @Test
    fun backupsFrom040AlphaLoadWithMissedGenders() {
        val backup = read("0.4.0-alpha.ouilearn")
        checkCommonParts(backup)
        assertEquals(1, backup.lessons.size)
        assertEquals(listOf("lx-chose-noun", "lx-vie-noun"), backup.genderMissed)
    }

    @Test
    fun backupsFrom100Rc11LoadWithPracticeCounts() {
        val backup = read("1.0.0-rc.11.ouilearn")
        checkCommonParts(backup)
        assertEquals(listOf("lx-chose-noun", "lx-vie-noun"), backup.genderMissed)
        val activity = assertNotNull(backup.activity)
        assertEquals(listOf("cigale-fourmi-simple", "corbeau-renard-simple"), activity.readingsDone)
        assertEquals(47, activity.genderRight)
        assertEquals(3, activity.mistakeDrills)
        assertEquals(2, activity.situationDrills)
        assertEquals(25, activity.conjugationRight)
    }

    @Test
    fun backupsBefore100Rc11HaveNoPracticeCounts() {
        listOf("0.1.0-alpha.ouilearn", "0.3.0-alpha.ouilearn", "0.4.0-alpha.ouilearn").forEach {
            assertNull(read(it).activity, it)
        }
    }

    @Test
    fun encryptedBackupsLoadWithTheirPassword() {
        assertTrue(codec.isEncrypted(bytes("0.4.0-alpha-encrypted.ouilearn")))
        assertEquals(read("0.4.0-alpha.ouilearn"), read("0.4.0-alpha-encrypted.ouilearn", "correct horse battery staple"))
        assertFailsWith<BackupException.WrongPassword> { read("0.4.0-alpha-encrypted.ouilearn", "Correct horse battery staple") }
    }

    @Test
    fun theEncryptedHeaderIsLaidOutAsDocumented() {
        val file = bytes("0.4.0-alpha-encrypted.ouilearn")
        assertContentEquals("OUIB".encodeToByteArray(), file.copyOfRange(0, 4))
        assertEquals(BackupFile.ENCRYPTED_VERSION, file[4])
        assertEquals(10_000, java.nio.ByteBuffer.wrap(file, 5, 4).int)
    }

    @Test
    fun aBackupFromANewerVersionOfTheSameFormatLoads() {
        val newer = String(bytes("0.4.0-alpha.ouilearn"), Charsets.UTF_8)
            .replaceFirst("\"cards\":[", "\"somethingNew\":{\"a\":[1,2]},\"cards\":[")
            .replaceFirst("\"priority\":0}", "\"priority\":0,\"alsoNew\":true}")
        assertEquals(read("0.4.0-alpha.ouilearn").cards, BackupFile.decodeJson(newer).cards)
    }

    @Test
    fun aBackupInANewerFormatIsRefused() {
        val future = String(bytes("0.4.0-alpha.ouilearn"), Charsets.UTF_8).replaceFirst("\"version\":1", "\"version\":2")
        val error = assertFailsWith<BackupException.Unsupported> { BackupFile.decodeJson(future) }
        assertEquals("Made by a newer version of OuiLearn", error.message)

        val incompatible = """{"format":"ouilearn-backup","version":2,"cards":"not-a-list"}"""
        val incompatibleError = assertFailsWith<BackupException.Unsupported> { BackupFile.decodeJson(incompatible) }
        assertEquals("Made by a newer version of OuiLearn", incompatibleError.message)
    }

    /** When the format gains a field, add a backup from that version and point this test at it. */
    @Test
    fun theAppWritesTheNewestFormat() {
        val backup = read("1.0.0-rc.11.ouilearn")
        assertEquals(backup, codec.decode(codec.encode(backup)))
        assertEquals(String(bytes("1.0.0-rc.11.ouilearn"), Charsets.UTF_8), BackupFile.encodeJson(backup))
    }
}
