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

package app.ouilearn.core

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.text.WordForms
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Learners' progress points at content by ID, so an ID that has been in the content must stay, or
 * be renamed to its replacement, or be retired, and never come back with another meaning.
 * `tools/known_ids.txt` lists every ID there has been; `deck/ids.json` says where the missing ones went.
 */
class IdRegistryTest {
    private val root = generateSequence(File("").canonicalFile) { it.parentFile }.first { File(it, "tools/known_ids.txt").isFile }
    private val deckDir = File(root, "app/src/main/assets/deck")
    private val changes = IdChanges.parse(File(deckDir, "ids.json").readText())

    private val known: Map<String, Set<String>> = File(root, "tools/known_ids.txt").readLines()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { it.split(' ', limit = 2) }
        .groupBy({ it[0] }, { it[1] })
        .mapValues { it.value.toSet() }

    private val index = DeckParser.parseIndex(File(deckDir, "index.json").readText())

    private val current: Map<String, Set<String>> = run {
        val decks = index.map { DeckParser.parse(File(deckDir, it.file).readText()) }
        mapOf(
            "deck" to index.map { it.id }.toSet(),
            "entry" to decks.flatMap { d -> d.entries.map { it.id } }.toSet(),
            "topic" to decks.flatMap { d -> d.topics.map { it.id } }.toSet(),
            "lesson" to Lessons.parse(File(deckDir, "lessons.json").readText()).lessons.map { it.id }.toSet(),
            "point" to GrammarPoints.parse(File(deckDir, "points.json").readText()).points.map { it.id }.toSet(),
            "reading" to Reading.parse(File(deckDir, "reading.json").readText()).texts.map { it.id }.toSet(),
            "situation" to DeckParser.parseSituations(File(deckDir, "situations.json").readText()).map { it.id }.toSet(),
            "mistake" to Mistakes.parse(File(deckDir, "mistakes.json").readText()).mistakes.map { it.id }.toSet(),
        )
    }

    private fun table(kind: String): IdTable = when (kind) {
        "deck" -> changes.decks
        "entry" -> changes.entries
        "lesson" -> changes.lessons
        "topic" -> changes.topics
        "point" -> changes.points
        "reading" -> changes.readings
        "situation" -> changes.situations
        "mistake" -> changes.mistakes
        else -> error("Unknown kind $kind in known_ids.txt")
    }

    @Test
    fun theFileIsOneWeCanRead() {
        assertEquals(IdChanges.FORMAT, changes.format)
        assertEquals(setOf("deck", "entry", "lesson", "mistake", "point", "reading", "situation", "topic"), known.keys)
    }

    @Test
    fun everyIdInTheContentIsRecorded() {
        val missing = current.flatMap { (kind, ids) -> (ids - known[kind].orEmpty()).map { "$kind $it" } }
        assertTrue(missing.isEmpty(), "Run python3 tools/update_ids.py to record new IDs: ${missing.take(20)}")
    }

    @Test
    fun everyIdThatLeftIsRenamedOrRetired() {
        val undecided = known.flatMap { (kind, ids) ->
            val table = table(kind)
            (ids - current.getValue(kind)).filter { it !in table.renamed && it !in table.retired }.map { "$kind $it" }
        }
        assertTrue(undecided.isEmpty(), "Add these to deck/ids.json, renamed or retired (docs/DATA.md): $undecided")
    }

    @Test
    fun renamesEndAtContentThatExists() {
        for (kind in known.keys) {
            val table = table(kind)
            for (old in table.renamed.keys) {
                val target = table.current(old)
                assertTrue(target in current.getValue(kind), "$kind $old is renamed to $target, which isn't in the content")
            }
        }
    }

    @Test
    fun noIdComesBackOrIsDecidedTwice() {
        for (kind in known.keys) {
            val table = table(kind)
            val back = (table.renamed.keys + table.retired).filter { it in current.getValue(kind) }
            assertTrue(back.isEmpty(), "$kind IDs in the content again after leaving: $back. Use a new ID.")
            val both = table.renamed.keys.intersect(table.retired.toSet())
            assertTrue(both.isEmpty(), "$kind IDs both renamed and retired: $both")
            val unknown = (table.renamed.keys + table.retired).filter { it !in known.getValue(kind) }
            assertTrue(unknown.isEmpty(), "$kind IDs in ids.json that never shipped: $unknown")
        }
    }

    /**
     * Progress on a card that showed one region another word is copied to that word's card once, so both
     * must stay, and no copy may be copied again.
     */
    @Test
    fun aSplitCardPointsAtTheCardOfTheOtherWord() {
        val entries = index.flatMap { DeckParser.parse(File(deckDir, it.file).readText()).entries }.associateBy { it.id }
        for (region in listOf(Region.France, Region.Quebec)) {
            val split = changes.splitFor(region)
            assertTrue(split.size > 20, "$region has ${split.size} split cards")
            for ((from, to) in split) {
                val shared = entries[from] ?: error("$from is split and isn't in the content")
                val own = entries[to] ?: error("$from is split to $to, which isn't in the content")
                assertTrue(shared.region != region && own.region in setOf(Region.All, region), "$from to $to in $region")
                assertTrue(shared.variants.any { it.card == to }, "$from doesn't name $to as the card of one of its variants")
                assertTrue(to !in split, "$to is split itself in $region")
            }
        }
        assertEquals(changes.split.keys, changes.split.keys.filter { it in known.getValue("entry") }.toSet())
    }

    /**
     * What a device has copied is saved as a number of these pairs, so one taken out or put in between
     * would leave a learner without what they know. Add a new pair at the end, here as well.
     */
    @Test
    fun aCardOfTwoPhrasesHasACardForEach() {
        val pairs = changes.pairs.map { it.from to it.to }
        assertEquals(
            listOf(
                "avoir-chaud" to "avoir-froid",
                "j-ai-faim" to "avoir-soif",
                "il-fait-chaud" to "il-fait-froid",
                "de-bonne-humeur" to "de-mauvaise-humeur",
                "tp-brancher" to "lx-debrancher-verb",
            ),
            pairs,
        )
        val entries = index.flatMap { DeckParser.parse(File(deckDir, it.file).readText()).entries }.associateBy { it.id }
        for ((from, to) in pairs) {
            val first = entries[changes.entries.current(from)] ?: error("$from has gone")
            val second = entries[changes.entries.current(to)] ?: error("$to isn't in the content")
            assertTrue(first.id != second.id && " / " !in first.term && " / " !in second.term, "${first.term}, ${second.term}")
            assertEquals(first.level, second.level, "someone who learnt both at one level finds both there")
        }
        assertTrue(pairs.none { (_, to) -> pairs.any { it.first == to } }, "No copy may be copied again")
    }

    /** A learner is asked about these by name, so each has to be a card that belongs to a region or did. */
    @Test
    fun cardsThatBecameRegionalAreStillThere() {
        val regional = changes.regional
        assertEquals(regional.sorted().distinct(), regional)
        val gone = regional.map(changes.entries::current).filter { it !in current.getValue("entry") }
        assertTrue(gone.isEmpty(), "ids.json calls these regional, and they aren't in the content: $gone")
        assertTrue(regional.none { it in changes.split }, "A split card pauses because the learner knows its other word")
    }

    @Test
    fun wordFormsPointAtEntriesThatExist() {
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val missing = forms.ids - current.getValue("entry")
        assertTrue(missing.isEmpty(), "forms.json lists entries that aren't in the decks; run tools/build_forms.py again: ${missing.take(20)}")
    }

    @Test
    fun learnersOwnCardsAndDecksCantClash() {
        assertTrue(known.getValue("entry").none { it.startsWith("user-") }, "Entry IDs starting with user- are for the learner's own cards")
        assertTrue(known.getValue("entry").none { it.startsWith(FREE_NOTE_PREFIX) }, "Entry IDs starting with note- are for the learner's free notes")
        assertTrue("custom" !in known.getValue("deck"), "The deck ID custom is for the learner's own cards")
    }

    @Test
    fun theListStaysSorted() {
        val lines = File(root, "tools/known_ids.txt").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(lines.sorted(), lines, "Run python3 tools/update_ids.py to sort tools/known_ids.txt")
        assertEquals(lines.distinct(), lines)
    }
}
