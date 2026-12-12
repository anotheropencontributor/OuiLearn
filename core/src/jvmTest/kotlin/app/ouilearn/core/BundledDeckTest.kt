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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Region
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

class BundledDeckTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }

    private val index = DeckParser.parseIndex(File(dir, "index.json").readText())
    private val decks = index.map { DeckParser.parse(File(dir, it.file).readText()) }
    private val written = decks.filter { it.id == "core" || it.id == "topics" }.flatMap { it.entries }
    private val all = decks.flatMap { it.entries }
    private val situations = DeckParser.parseSituations(File(dir, "situations.json").readText())

    @Test
    fun idsAreUniqueAndStable() {
        val dupes = all.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue(dupes.isEmpty(), "Duplicate ids: $dupes")
        all.forEach { assertTrue(it.id.matches(Regex("[a-z0-9-]+")), "Bad id ${it.id}") }
    }

    @Test
    fun entriesAreComplete() {
        for (e in all) {
            if (e.term.isBlank() || e.en.isEmpty() || e.en.any { it.isBlank() }) fail("Incomplete entry ${e.id}")
            (e.variants + e.synonyms + e.antonyms).forEach { if (it.term.isBlank()) fail("Blank alternative in ${e.id}") }
            e.examples.forEach { if (it.fr.isBlank() || it.en.isBlank()) fail("Blank example in ${e.id}") }
            if (e.synonyms.any { it.term == e.term }) fail("${e.id} lists itself as a synonym")
        }
    }

    @Test
    fun unlistedWordsStayOutOfWhatTheAppPicks() {
        // Profanity is unlisted so children never get it unasked: it can't be in a topic, a lesson,
        // or the examples and alternatives of a card that is listed.
        val unlisted = all.filter { it.unlisted }
        assertTrue(unlisted.any { it.term == "putain" } && unlisted.any { it.id == "lx-a-noun" }, "The unlisted marks are missing")
        val ids = unlisted.map { it.id }.toSet()
        decks.flatMap { it.topics }.forEach { t -> t.entries.filter { it in ids }.forEach { fail("Topic ${t.id} lists the unlisted $it") } }
        val homographs = setOf("a", "baiser", "cochon", "monté")
        val swearing = unlisted.map { it.term.lowercase() }.filter { it !in homographs && ' ' !in it }.toSet()
        val word = Regex("[a-zàâäçéèêëîïôöùûüÿœæ]+")
        for (e in all.filter { !it.unlisted }) {
            e.examples.forEach { ex ->
                word.findAll(ex.fr.lowercase()).map { it.value }.firstOrNull { it in swearing }?.let { fail("${e.id}: example uses « $it »") }
            }
            (e.synonyms + e.antonyms + e.variants).forEach { alt ->
                if (alt.term.lowercase() in swearing) fail("${e.id} lists the unlisted « ${alt.term} »")
            }
        }
    }

    @Test
    fun aSingleLetterIsNeverACardToLearn() {
        // The letter « a » once came out of the frequency list as a C2 card. A letter isn't a word to
        // learn, so any that a deck rebuild brings back has to be unlisted.
        val letters = all.filter { it.term.trim().length == 1 }
        letters.filter { !it.unlisted }.forEach { fail("${it.id} « ${it.term} » is a single letter and isn't unlisted") }
    }

    @Test
    fun onlyTheTopicsDeckDefinesTopics() {
        // DeckInstaller replaces every topic link when it installs the deck that has topics.
        assertTrue(decks.filter { it.topics.isNotEmpty() }.all { it.id == "topics" }, "Only topics.json may list topics")
    }

    @Test
    fun regionalEntriesOfferTheOtherRegion() {
        written.filter { it.region == Region.Quebec }
            .forEach { e ->
                assertTrue(e.variants.any { it.region != Region.Quebec }, "${e.id} has no equivalent outside Québec")
            }
    }

    @Test
    fun regionalFormsCarryTheirOwnGender() {
        for (e in all.filter { it.gender != null }) {
            for (region in listOf(Region.France, Region.Quebec)) {
                val form = e.variantFor(region) ?: continue
                assertTrue(form.gender != null, "${e.id}: ${form.term} is shown to ${region.name} learners without a gender")
            }
        }
    }

    @Test
    fun nounsAreStoredWithoutArticles() {
        val article = Regex("^(un|une|le|la|les|des) |^l['’]", RegexOption.IGNORE_CASE)
        written.filter { it.gender != null }.forEach { e ->
            assertTrue(!article.containsMatchIn(e.term), "${e.id}: write « ${e.term} » without its article")
        }
    }

    @Test
    fun noWordIsInTwoDecks() {
        val byTerm = all.filter { it.type == app.ouilearn.core.deck.EntryType.Word }
            .groupBy { "${it.term.lowercase()}|${it.pos}" }.filterValues { it.size > 1 }
        assertTrue(byTerm.isEmpty(), "Same word in several entries: ${byTerm.values.map { g -> g.map { it.id } }}")
    }

    @Test
    fun noTopicCardRepeatsACoreExpression() {
        // « en avoir marre (de) » and « en avoir marre » are the same card: a topic lists the core entry instead.
        fun keys(term: String) = term.lowercase().replace('’', '\'').split(" / ").map { part ->
            part.replace(Regex("\\(.*?\\)|\\+.*$|[!?.…]"), " ")
                .replace(Regex("\\b(qqn|qqch|quelqu'un|quelque chose)\\b"), " ")
                .replace(Regex("\\s+"), " ").trim()
                .replace(Regex(" (de|d'|à|avec|que|qu'|pour)$"), "")
        }.filter { it.isNotEmpty() }
        val core = decks.first { it.id == "core" }.entries.flatMap { e -> keys(e.term).map { it to e.id } }.toMap()
        val repeats = decks.first { it.id == "topics" }.entries
            .flatMap { e -> keys(e.term).mapNotNull { k -> core[k]?.let { "${e.id} = $it" } } }
        assertTrue(repeats.isEmpty(), "Topic cards that repeat a core entry: $repeats")
    }

    @Test
    fun indexMatchesFiles() {
        index.zip(decks).forEach { (file, d) ->
            assertTrue(file.id == d.id && file.version == d.version, "index.json is out of date for ${file.file}")
        }
    }

    @Test
    fun situationsAreKnown() {
        val ids = situations.map { it.id }.toSet()
        val unknown = written.flatMap { it.uses }.toSet() - ids
        assertTrue(unknown.isEmpty(), "Unknown situations: $unknown")
        ids.forEach { id -> assertTrue(written.any { id in it.uses }, "Situation $id has no entries") }
    }

    @Test
    fun topicsPointAtRealEntries() {
        val ids = all.map { it.id }.toSet()
        val topics = decks.flatMap { it.topics }
        assertTrue(topics.isNotEmpty(), "No topics found")
        topics.forEach { t ->
            val missing = t.entries.filter { it !in ids }
            assertTrue(missing.isEmpty(), "Topic ${t.id} points at missing entries: $missing")
            assertTrue(t.entries.size == t.entries.toSet().size, "Topic ${t.id} lists an entry twice")
        }
        val orphans = decks.first { it.id == "topics" }.entries.map { it.id }.toSet() - topics.flatMap { it.entries }.toSet()
        assertTrue(orphans.isEmpty(), "Topic cards that belong to no topic: $orphans")
    }

    @Test
    fun navigationHasFrenchTitles() {
        decks.flatMap { it.topics }.forEach { t ->
            assertTrue(!t.titleFr.isNullOrBlank() && !t.summaryFr.isNullOrBlank(), "Topic ${t.id} has no French title or summary")
        }
        situations.forEach { s ->
            assertTrue(!s.titleFr.isNullOrBlank() && !s.promptFr.isNullOrBlank(), "Situation ${s.id} has no French title or prompt")
        }
    }

    @Test
    fun everySituationIsInAFolder() {
        val groups = DeckParser.parseSituationList(File(dir, "situations.json").readText()).groups
        val ids = groups.map { it.id }.toSet()
        assertTrue(ids.size == groups.size, "Duplicate situation folders")
        groups.forEach { g -> assertTrue(!g.titleFr.isNullOrBlank(), "Folder ${g.id} has no French title") }
        situations.forEach { s -> assertTrue(s.group in ids, "Situation ${s.id} is in no known folder (${s.group})") }
        ids.forEach { id -> assertTrue(situations.any { it.group == id }, "Folder $id is empty") }
    }
}
