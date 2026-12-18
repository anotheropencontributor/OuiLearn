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

import android.app.Application
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Times what a first install does before the app is ready: reading and parsing the bundled decks,
 * writing them to the database, and parsing `deck/forms.json` for the word marker. Writes the times
 * to build/install-timing/report.txt, which CI prints.
 *
 * The numbers come from the build machine's JVM, not a phone: they show which step costs the most,
 * not how long a learner waits. Nothing here fails on time, so a slow runner can't break the build.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FirstInstallTimingTest {
    private lateinit var db: OuiDatabase
    private val lines = mutableListOf<String>()

    @Before
    fun setUp() {
        db = memoryDatabase(RuntimeEnvironment.getApplication())
    }

    @After
    fun tearDown() = db.close()

    private fun asset(name: String): String =
        RuntimeEnvironment.getApplication().assets.open("deck/$name").bufferedReader().use { it.readText() }

    private inline fun <T> timed(label: String, block: () -> T): T {
        val start = System.nanoTime()
        val result = block()
        lines += "%-44s %7d ms".format(label, (System.nanoTime() - start) / 1_000_000)
        return result
    }

    @Test
    fun firstInstall() = runBlocking {
        val installer = DeckInstaller(db)
        val decks = DeckParser.parseIndex(asset("index.json"))
        val words = mutableListOf<MarkWord>()
        for (file in decks) {
            val text = timed("read ${file.file}") { asset(file.file) }
            val deck = timed("parse ${file.file} (${text.length / 1024} KB)") { DeckParser.parse(text) }
            timed("write ${file.id} to the database (${deck.entries.size} entries)") { installer.install(deck) }
            deck.entries.mapTo(words) {
                MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All)
            }
        }
        val formsText = timed("read forms.json") { asset("forms.json") }
        val forms = timed("parse forms.json (${formsText.length / 1024} KB), first time") { WordForms.parse(formsText) }
        timed("parse forms.json again, warmed up") { WordForms.parse(formsText) }
        val grammar = GrammarWords.markWords(GrammarWords.parse(asset("grammar.json")))
        timed("build the word marker (${words.size} words)") { WordMarker(words, forms, grammar) }

        assertTrue(db.cards().count() > 0)
        val out = File("build/install-timing").apply { mkdirs() }
        File(out, "report.txt").writeText(lines.joinToString("\n", postfix = "\n"))
    }
}
