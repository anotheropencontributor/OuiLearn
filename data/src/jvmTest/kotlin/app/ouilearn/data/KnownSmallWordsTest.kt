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

package app.ouilearn.data

import app.ouilearn.core.backup.Backup
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.backup.BackupCodec
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** « Je » and « avec » are new cards for a beginner, and no news to a learner who was past A1 when they came. */
class KnownSmallWordsTest {
    private val folder = tempDir()
    private val app = AppData(
        database = memoryDatabase(), settingsStore = testSettingsStore(), assets = SourceAssets(), files = PathFiles, versionName = "test",
        store = { name -> FileKeyValueStore(File(folder, "$name.json").path) }, log = { message, e -> throw AssertionError(message, e) },
    )
    private val small = GrammarWords.parse(SourceAssets().read("deck/grammar.json")).mapNotNull { it.card }.distinct()

    @After
    fun close() = runBlocking {
        app.quit()
        app.database.close()
    }

    private suspend fun known() = small.filter { id -> app.database.cards().forEntry(id).all { it.flag == Flag.Mastered } }

    /** The database as an older version left it: no such cards, and no word about them. */
    private suspend fun before(level: Level) {
        app.start().join()
        app.settings.update { it.copy(startLevel = level) }
        app.database.cards().deleteFor(small)
        app.database.entries().delete(small)
        app.settings.record { it.copy(deckVersions = it.deckVersions + ("core" to 1)) }
        ActivityProgress.save(app.database, ActivityProgress.State(cardsSplit = true, asksRaised = true, pairsSplit = 99))
    }

    @Test
    fun aBeginnerGetsThemAsNewCards() = runBlocking {
        before(Level.A1)
        app.start().join()
        assertEquals(small.toSet(), app.database.cards().untouchedAmong(small).toSet())
        // Moving up later is no reason to mark them.
        app.settings.update { it.copy(startLevel = Level.B1) }
        app.start().join()
        assertEquals(emptyList<String>(), known())
    }

    @Test
    fun aLearnerPastA1KnowsThemOnce() = runBlocking {
        before(Level.A2)
        app.start().join()
        assertEquals(small, known())
        assertTrue(app.database.cards().forEntry("mot-je").all { it.state == CardState.Review })
        // One put back among the new cards stays there.
        app.study.setFlag("mot-chez", Flag.None, app.settings.current())
        app.start().join()
        assertEquals(small - "mot-chez", known())
    }

    @Test
    fun aNewAppHasNoneToMark() = runBlocking {
        app.start().join()
        app.settings.update { it.copy(startLevel = Level.B2) }
        app.start().join()
        assertEquals(emptyList<String>(), known())
    }

    @Test
    fun aBackupIsReadByItsAge() = runBlocking {
        app.start().join()
        app.settings.update { it.copy(startLevel = Level.B1) }
        fun file(name: String) = File(folder, name).path
        // Made now, it keeps the cards as they are here.
        app.study.prioritise("mot-avec")
        app.backups.export(file("new.ouilearn"), null)
        app.restore(file("new.ouilearn"), null)
        assertEquals(emptyList<String>(), known())
        assertEquals(ASKED, app.database.cards().forEntry("mot-avec").first { it.direction == Direction.Recognition }.priority)

        val old = Backup(createdAt = 1L, appVersion = "2.2.0", cards = emptyList(), reviews = emptyList(), activity = BackupActivity(genderRight = 4, cardsSplit = true, asksRaised = true, pairsSplit = 99), settings = mapOf("start_level" to "B1"))
        File(file("old.ouilearn")).writeBytes(BackupCodec().encode(old))
        app.restore(file("old.ouilearn"), null)
        assertEquals(small, known())
        app.restore(file("new.ouilearn"), null)
        assertEquals(emptyList<String>(), known())
    }
}
