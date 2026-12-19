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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.AlsoListedAs
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.text.GrammarWords
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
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

    /**
     * Sentence cards' other forms: with the other "you" (tools/sentence_address.tsv) and said by or
     * to a woman (tools/sentence_gender.tsv).
     */
    private val otherForms: Map<String, List<String>> =
        listOf("tools/sentence_address.tsv", "tools/sentence_gender.tsv")
            .flatMap { File(dir.parentFile.parentFile.parentFile.parentFile.parentFile, it).readLines() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t') }
            .groupBy({ it[0] }, { it[1] })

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
    fun entriesUseOnlyTheKeysTheAppReads() {
        // The parser skips a key it doesn't know, so a misspelt one (« note » for « notes ») hides
        // what was written under it without any error.
        val entryKeys = setOf(
            "id", "type", "level", "term", "en", "gender", "pos", "register", "region", "definition", "examples", "variants",
            "synonyms", "antonyms", "notes", "tags", "uses", "rank", "unlisted", "feminine", "crude",
        )
        val exampleKeys = setOf("fr", "en", "region")
        val alternativeKeys = setOf("term", "register", "region", "note", "gender")
        fun keys(element: JsonElement?) = (element as? JsonArray).orEmpty().flatMap { it.jsonObject.keys }.toSet()
        for (deck in index) {
            for (entry in Json.parseToJsonElement(File(dir, deck.file).readText()).jsonObject.getValue("entries").jsonArray) {
                val e = entry.jsonObject
                val unknown = (e.keys - entryKeys) + (keys(e["examples"]) - exampleKeys) +
                    (listOf("variants", "synonyms", "antonyms").flatMap { keys(e[it]) } - alternativeKeys)
                assertTrue(unknown.isEmpty(), "${e["id"]} in ${deck.file} has keys the app doesn't read: $unknown")
            }
        }
    }

    @Test
    fun aTapLeavesOutCrudeMeaningsTheCardKeeps() {
        for (e in all.filter { it.crude.isNotEmpty() }) {
            assertTrue(e.en.containsAll(e.crude), "${e.id} marks a meaning it doesn't have")
            assertTrue(e.tapMeanings.isNotEmpty(), "${e.id} would show no meaning when tapped")
        }
        val brouter = all.first { it.id == "lx-brouter-verb" }
        assertEquals(listOf("to graze; to browse", "to perform cunnilingus"), brouter.en)
        assertEquals(listOf("to graze; to browse"), brouter.tapMeanings)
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
        val swearing = unlisted.filter { it.type != EntryType.Sentence }.map { it.term.lowercase() }.filter { it !in homographs && ' ' !in it }.toSet()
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
    fun everyPartOfSpeechHasAnEnglishName() {
        val unknown = all.mapNotNull { it.pos }.filter { PartOfSpeech.of(it) == null }.toSet()
        assertTrue(unknown.isEmpty(), "Add these to PartOfSpeech and give them an English name: $unknown")
    }

    @Test
    fun namesAreTheOnlyNounsShownWithLeOrLa() {
        val names = all.filter { e -> Region.entries.any { Articles.isName(e.termFor(it)) } && e.gender != null }.map { it.id }.toSet()
        assertEquals(
            setOf("tp-assemblee-nationale", "tp-senat", "tp-chambre-des-communes", "tp-premier-ministre", "tp-49-3"),
            names,
            "A new noun starting with a capital or a number is shown with le, la or l'; add it here if it is a name",
        )
    }

    @Test
    fun nounsShownWithTheDefiniteArticleExist() {
        val definite = all.filter { e -> Region.entries.any { Articles.takesDefinite(e, it) } }
        // Each in its own region: in France, the Chambre des communes card shows the Assemblée nationale.
        val shown = definite.associate { it.id to Articles.withArticle(it, if (it.region == Region.Quebec) Region.Quebec else Region.France) }
        assertEquals(
            mapOf(
                "tp-assemblee-nationale" to "l'Assemblée nationale",
                "tp-senat" to "le Sénat",
                "tp-chambre-des-communes" to "la Chambre des communes",
                "tp-premier-ministre" to "le Premier ministre / la Première ministre",
                "tp-49-3" to "le 49.3",
                "tp-president-republique" to "le président de la République / la présidente de la République",
                "tp-la-gauche" to "la gauche (politique)",
                "tp-la-droite" to "la droite (politique)",
                "tp-urgences" to "les urgences",
                "tp-soldes" to "les soldes",
                "tp-verlan" to "le verlan",
                "tp-rentree-litteraire" to "la rentrée littéraire",
                "tp-transition-ecologique" to "la transition écologique",
            ),
            shown,
        )
    }

    @Test
    fun noWordIsInTwoDecks() {
        val byTerm = all.filter { it.type == EntryType.Word }
            .groupBy { "${it.term.lowercase()}|${it.pos}" }.filterValues { it.size > 1 }
        assertTrue(byTerm.isEmpty(), "Same word in several entries: ${byTerm.values.map { g -> g.map { it.id } }}")
    }

    @Test
    fun noWordHasACardForEachOfItsSpellings() {
        // « chariot » and « charriot », « base-ball » and « baseball »: one card, which shows the other spelling.
        val words = all.filter { it.type == EntryType.Word }.groupBy { "${it.term.lowercase()}|${it.pos}" }
        val twice = words.entries.mapNotNull { (key, entries) ->
            val other = ReformSpelling.other(key.substringBefore('|')) ?: return@mapNotNull null
            words["$other|${key.substringAfter('|')}"]?.let { entries.map { e -> e.id } + it.map { e -> e.id } }
        }
        assertTrue(twice.isEmpty(), "One word, a card for each spelling (merge them and rename one ID in ids.json): $twice")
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
        val core = decks.first { it.id == "core" }.entries.flatMap { e -> keys(e.term).map { it to e } }.toMap()
        // Another part of speech is another word: the noun « supporter » beside the verb.
        val repeats = decks.first { it.id == "topics" }.entries
            .flatMap { e ->
                keys(e.term).mapNotNull { k ->
                    core[k]?.takeIf { it.pos == null || e.pos == null || it.pos == e.pos }?.let { "${e.id} = ${it.id}" }
                }
            }
        assertTrue(repeats.isEmpty(), "Topic cards that repeat a core entry: $repeats")
    }

    @Test
    fun indexMatchesFiles() {
        index.zip(decks).forEach { (file, d) ->
            assertTrue(file.id == d.id && file.version == d.version, "index.json is out of date for ${file.file}")
        }
    }

    @Test
    fun everyLessonPhraseIsASentenceCard() {
        // tools/build_sentences.py makes the cards; a lesson edited without rebuilding them would
        // review the old wording.
        val lessons = Lessons.parse(File(dir, "lessons.json").readText()).lessons
        val cards = decks.first { it.id == "sentences" }.entries
        val sentences = cards.filterNot { it.tags.first().startsWith(MISTAKE) }
        val expected = lessons.flatMap { l -> l.phrases.map { Triple(l.id, it.fr, it.en) } }
        assertEquals(expected, sentences.map { Triple(it.tags.first(), it.term, it.en.single()) })
        cards.forEach { e ->
            assertTrue(e.type == EntryType.Sentence && e.unlisted, "${e.id} must be an unlisted sentence")
        }
        sentences.forEach { e ->
            val lesson = lessons.first { it.id == e.tags.first() }
            assertTrue(lesson.level == e.level, "${e.id} has another level than its lesson")
            // Other right answers come from the lesson's own translate exercises that ask for or accept the phrase.
            val accepted = lesson.exercises
                .filter { it.type == ExerciseType.Translate && (it.answer == e.term || e.term in it.accept) }
                .flatMap { listOf(it.answer) + it.accept }
            // And the sentence with the other "you" or the other gender, where the English doesn't say.
            val other = otherForms[e.id].orEmpty()
            assertEquals((accepted + other).filter { it != e.term }.toSet(), e.synonyms.map { it.term }.toSet(), "${e.id}: synonyms out of date")
        }
        assertTrue(all.filter { it.type == EntryType.Sentence }.all { it in cards }, "Sentences belong in sentences.json")
    }

    @Test
    fun typedSentenceCardsTakeTheOtherYouWhereTheEnglishDoesntSay() {
        val checker = AnswerChecker()
        val children = all.first { it.id == "ls-a1-family-tu-as-des-enfants" }
        assertEquals(Verdict.Correct, checker.checkFrench("Vous avez des enfants ?", children, Region.France).verdict)
        // In a café the sentence settles it: the customer says vous.
        val cafe = all.first { it.id == "ls-a1-cafe-vous-avez-des-croissants" }
        assertEquals(Verdict.Wrong, checker.checkFrench("Tu as des croissants ?", cafe, Region.France).verdict)
        val cards = all.map { it.id }.toSet()
        assertTrue(otherForms.keys.all { it in cards }, "tools/sentence_address.tsv or sentence_gender.tsv names cards that don't exist")
    }

    @Test
    fun typedSentenceCardsTakeTheFeminineWhereTheEnglishDoesntSayWhoSpeaks() {
        val checker = AnswerChecker()
        val ready = all.first { it.id == "ls-a1-verbs-je-suis-pret-et-toi" }
        assertEquals(Verdict.Correct, checker.checkFrench("Je suis prête, et toi ?", ready, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("Je suis prête, et vous ?", ready, Region.France).verdict)
        val tired = all.first { it.id == "ls-a2-describe-people-tu-as-l-air-fatigue" }
        assertEquals(Verdict.Correct, checker.checkFrench("Vous avez l'air fatiguée.", tired, Region.France).verdict)
        // A card written in the feminine takes the masculine.
        val nurse = all.first { it.id == "ls-a2-work-studies-je-suis-infirmiere-a-l-hopital" }
        assertEquals(Verdict.Correct, checker.checkFrench("Je suis infirmier à l'hôpital.", nurse, Region.France).verdict)
        // « On » meaning a group the speaker is in agrees with it, in a set phrase too.
        val auberge = all.first { it.id == "ls-c1-idioms-on-n-est-pas-sortis-de" }
        assertEquals(Verdict.Correct, checker.checkFrench("On n'est pas sorties de l'auberge.", auberge, Region.France).verdict)
        // Where the English says who it is, the other gender is still only close.
        val wentOut = all.first { it.id == "ls-a2-went-tu-es-sortie-hier-soir" }
        assertEquals(Verdict.Close, checker.checkFrench("Tu es sorti hier soir ?", wentOut, Region.France).verdict)
    }

    @Test
    fun everyCommonMistakeExampleIsASentenceCard() {
        val mistakes = Mistakes.parse(File(dir, "mistakes.json").readText()).mistakes
        val cards = decks.first { it.id == "sentences" }.entries.filter { it.tags.first().startsWith(MISTAKE) }
        val expected = mistakes.flatMap { m -> m.examples.map { Triple(MISTAKE + m.id, it.right, it.en) } }
        assertEquals(expected, cards.map { Triple(it.tags.first(), it.term, it.en.single()) })
        cards.forEach { e ->
            val mistake = mistakes.first { MISTAKE + it.id == e.tags.first() }
            assertEquals(mistake.level, e.level, "${e.id} has another level than its mistake")
            assertTrue(e.notes.orEmpty().contains(mistake.examples.first { it.right == e.term }.wrong), "${e.id}: the note shows the wrong version")
            assertEquals(otherForms[e.id].orEmpty().toSet(), e.synonyms.map { it.term }.toSet(), "${e.id}: synonyms out of date")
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

    @Test
    fun wordsAlsoListedUnderAnotherTypeExist() {
        // A linking word or construction named in AlsoListedAs must be a real grammar word or card,
        // or the Browse filter quietly misses it.
        val grammar = GrammarWords.parse(File(dir, "grammar.json").readText()).map { AlsoListedAs.key(it.term) }
        val known = (grammar + all.map { AlsoListedAs.key(it.term) }).toSet()
        val missing = (AlsoListedAs.linking + AlsoListedAs.constructions).filter { it !in known }
        assertTrue(missing.isEmpty(), "AlsoListedAs names words that aren't in the content: $missing")
    }
}

private const val MISTAKE = "mistake:"
