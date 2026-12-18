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

package app.ouilearn.desktop

import app.ouilearn.data.FileKeyValueStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoredBackupOfferTest {
    private val file = File(Files.createTempDirectory("ouilearn").toFile(), "backup_offer.json")

    @Test
    fun anAnswerLastsUntilAReset() {
        val offer = StoredBackupOffer(FileKeyValueStore(file.path))
        assertFalse(offer.answered.value)
        offer.answer()
        assertTrue(offer.answered.value)
        assertTrue(StoredBackupOffer(FileKeyValueStore(file.path)).answered.value)

        offer.reset()
        assertFalse(offer.answered.value)
        assertFalse(StoredBackupOffer(FileKeyValueStore(file.path)).answered.value)
    }

    @Test
    fun theKeyKeepsItsName() {
        StoredBackupOffer(FileKeyValueStore(file.path)).answer()
        assertTrue(FileKeyValueStore(file.path).boolean("answered", false))
    }
}
