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
import app.ouilearn.core.answer.WordDifferences
import app.ouilearn.core.conjugation.VerbSenses
import app.ouilearn.core.deck.AlsoListedAs
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.AlternativeCards
import app.ouilearn.core.deck.AlternativeTarget
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.LINKS
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.LinkedNoun
import app.ouilearn.core.deck.LinkedNouns
import app.ouilearn.core.deck.NounsWithoutUn
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.deck.near
import app.ouilearn.core.deck.otherForms
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.phrases.ConstructionGaps
import app.ouilearn.core.reading.GlossaryCards
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.Homophones
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.plainCharacters
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class BundledDeckTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }

    private val index = DeckParser.parseIndex(File(dir, "index.json").readText())
    private val decks = index.map { DeckParser.parse(File(dir, it.file).readText()) }
    private val written = decks.filter { it.id == "core" || it.id == "topics" }.flatMap { it.entries }
    private val all = decks.flatMap { it.entries }
    /** The rows of tools/countries.tsv, which build_countries.py makes the cards of the countries from. */
    private val countries = File(dir, "../../../../../tools/countries.tsv").readLines()
        .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
        .map { Country(it[1], it[2], it[3], it[4], it[6].split(";").filter(String::isNotBlank).map { name -> name.substringBefore(':').trim() }) }

    /** The rows of tools/topics/places.tsv, which build_topics.py makes the cards of the places from. */
    private val places = File(dir, "../../../../../tools/topics/places.tsv").readLines()
        .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
        .map { Place("tp-${it[2]}", it[3], it[5], it[6], it[7]) }

    private class Place(val id: String, val name: String, val gender: String, val where: String, val from: String) {
        val shown get() = when {
            gender.isEmpty() -> null
            gender.endsWith("pl") -> "les $name"
            foldAccents(name).first().lowercaseChar() in "aeiou" -> "l'$name"
            gender == "m" -> "le $name"
            else -> "la $name"
        }
    }

    private class Country(val id: String, val name: String, val gender: String, val preposition: String, val otherNames: List<String>) {
        /** « À Cuba », and « en Israël » and « en Haïti », which have no article either. */
        val hasArticle = preposition != "à" && id != "israel" && id != "haiti"
        val shown get() = when {
            gender.endsWith("pl") -> "les $name"
            foldAccents(name).first() in "AEIOU" -> "l'$name"
            gender == "m" -> "le $name"
            else -> "la $name"
        }
    }

    private val situations = DeckParser.parseSituations(File(dir, "situations.json").readText())

    /**
     * Sentence cards' other forms: with the other "you" (tools/sentence_address.tsv), said by or
     * to a woman (tools/sentence_gender.tsv), with figures or times said another way
     * (tools/sentence_numbers.tsv), and in other words (tools/sentence_wordings.tsv).
     */
    private val otherForms: Map<String, List<String>> =
        listOf("tools/sentence_address.tsv", "tools/sentence_gender.tsv", "tools/sentence_numbers.tsv", "tools/sentence_wordings.tsv")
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
            "synonyms", "antonyms", "notes", "tags", "uses", "rank", "place", "unlisted", "rare", "feminine", "counterparts", "explicit", "explicitWarning", "explicitAnswers", "accept", "frontExample",
        )
        val exampleKeys = setOf("fr", "en", "region")
        val alternativeKeys = setOf("term", "register", "region", "note", "gender", "card")
        fun keys(element: JsonElement?) = (element as? JsonArray).orEmpty().flatMap { it.jsonObject.keys }.toSet()
        for (deck in index) {
            for (entry in Json.parseToJsonElement(File(dir, deck.file).readText()).jsonObject.getValue("entries").jsonArray) {
                val e = entry.jsonObject
                val unknown = (e.keys - entryKeys) + (keys(e["examples"]) - exampleKeys) +
                    (listOf("variants", "synonyms", "antonyms", "counterparts").flatMap { keys(e[it]) } - alternativeKeys)
                assertTrue(unknown.isEmpty(), "${e["id"]} in ${deck.file} has keys the app doesn't read: $unknown")
            }
        }
    }

    @Test
    fun explicitMeaningsAreApartAndStillRightWhenTyped() {
        val checker = AnswerChecker()
        val explicit = all.filter { it.explicit.isNotEmpty() }
        for (e in explicit) {
            assertTrue(e.en.none { it in e.explicit }, "${e.id} has an explicit meaning among the others too")
            for (answer in e.explicitAnswers) {
                val got = checker.checkEnglish(answer, e)
                assertEquals(Verdict.Correct, got.verdict, "${e.id} “$answer”")
                assertTrue(got.matched !in e.explicitAnswers, "${e.id} names its explicit meaning after an answer")
                assertNotEquals(Verdict.Correct, checker.checkEnglish(answer, e.copy(explicitAnswers = emptyList())).verdict, "${e.id} takes “$answer” already")
            }
        }
        // Slang counts, but an ordinary word a letter away from it isn't a slip for it, and « caisse » alone never means what « lâcher une caisse » does.
        fun verdict(id: String, typed: String) = checker.checkEnglish(typed, explicit.first { it.id == id }).verdict
        assertEquals(Verdict.Correct, verdict("lx-banane-noun", "dick"))
        assertEquals(Verdict.Wrong, verdict("lx-banane-noun", "duck"))
        assertEquals(Verdict.Wrong, verdict("lx-gaule-noun", "selection"))
        assertEquals(Verdict.Wrong, verdict("lx-caisse-noun", "to fart"))
        val brouter = explicit.first { it.id == "lx-brouter-verb" }
        assertEquals(listOf("to graze"), brouter.meanings(showExplicit = false))
        assertEquals(listOf("to graze", "(vulgar) to perform cunnilingus"), brouter.meanings(showExplicit = true))
    }

    @Test
    fun anExtraAnswerIsRightAndNotAlreadyOnItsCard() {
        val checker = AnswerChecker()
        val withAnswers = all.filter { it.accept.isNotEmpty() }
        assertTrue(withAnswers.any { it.id == "lx-fourgonnette-noun" && "van" in it.accept }, "The extra answers are missing")
        val wrong = mutableListOf<String>()
        for (e in withAnswers) {
            val bare = e.copy(accept = emptyList())
            for (answer in e.accept) {
                val got = checker.checkEnglish(answer, e)
                if (got.verdict != Verdict.Correct) wrong += "${e.id} “$answer”: ${got.verdict}"
                if (got.matched != e.en.first()) wrong += "${e.id} “$answer” names “${got.matched}”, not the card's meaning"
                if (checker.checkEnglish(answer, bare).verdict == Verdict.Correct) wrong += "${e.id} “$answer” is right without being listed"
            }
            if (e.accept.distinct().size != e.accept.size) wrong += "${e.id} lists an answer twice"
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} extra answers:\n" + wrong.joinToString("\n"))
    }

    @Test
    fun unlistedWordsStayOutOfWhatTheAppPicks() {
        // Profanity is unlisted so children never get it unasked: it can't be in a topic, a lesson,
        // or the examples and alternatives of a card that is listed.
        val unlisted = all.filter { it.unlisted }
        assertTrue(unlisted.any { it.term == "putain" } && unlisted.any { it.id == "lx-a-noun" }, "The unlisted marks are missing")
        val ids = unlisted.map { it.id }.toSet()
        decks.flatMap { it.topics }.forEach { t -> t.entries.filter { it in ids }.forEach { fail("Topic ${t.id} lists the unlisted $it") } }
        val homographs = setOf("a", "baiser", "cochon")
        val swearing = unlisted.filter { it.type != EntryType.Sentence && !it.rare }.map { it.term.lowercase() }.filter { it !in homographs && ' ' !in it }.toSet()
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
    fun theProverbsKeepTheTagTypedAnswersReadWhole() {
        // AnswerChecker takes a proverb's English whole; a renamed family would split it at its commas again.
        val proverbs = written.filter { AnswerChecker.PROVERBS in it.tags }
        assertTrue(proverbs.size > 20, "only ${proverbs.size} cards are tagged ${AnswerChecker.PROVERBS}")
        assertTrue(proverbs.all { it.type == EntryType.Expression })
    }

    /** Browse and the trainers list phrases by family, so one without would be out of reach there. */
    @Test
    fun everyExpressionAndConstructionHasAFamily() {
        val listed = PhraseFamily.entries.map { it.group.type }.toSet()
        assertEquals(setOf(EntryType.Expression, EntryType.Construction), listed)
        val phrases = decks.flatMap { it.entries }.filter { it.type != EntryType.Word && it.type != EntryType.Sentence }
        for (type in listed) {
            assertEquals(emptyList(), phrases.filter { it.type == type && PhraseFamily.among(it.tags).none { f -> f.group.type == type } }.map { it.id })
            val counts = PhraseFamily.listed(type).associateWith { f -> phrases.count { f.tag in it.tags } }
            assertEquals(emptyMap(), counts.filterValues { it < 5 })
        }
        // What the script writes is what the app reads, in one order.
        val script = generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "tools/apply_families.py") }.first { it.isFile }.readText()
        val names = Regex("(?s)\nFAMILIES = \\{(.*?)\n\\)}").find(script)!!.groupValues[1].lines().filterNot { it.trim().startsWith("#") }.joinToString("\n")
        assertEquals(PhraseFamily.entries.map { it.tag }, Regex("\"([^\"]+)\"").findAll(names.replace(Regex("\"\\w+\": \\("), "")).map { it.groupValues[1] }.toList())
        assertEquals(AnswerChecker.PROVERBS, PhraseFamily.Proverbs.tag)
    }

    @Test
    fun regionalEntriesOfferTheOtherRegion() {
        // Everyone calls these by their Québec name.
        val samePlace = setOf(
            "qc-poutine", "qc-cabane-a-sucre", "qc-fromage-en-grains", "qc-feves-au-lard", "qc-tire-d-erable", "qc-erabliere",
            "qc-temps-des-sucres", "qc-joual", "qc-bines", "qc-action-de-grace",
        )
        written.filter { it.region == Region.Quebec && it.id !in samePlace }
            .forEach { e ->
                assertTrue((e.variants + e.synonyms).any { it.region != Region.Quebec }, "${e.id} has no equivalent outside Québec")
            }
    }

    /**
     * One card teaches one word. « Je suis sous l'eau » says what avoir de la broue dans le toupet
     * means and is no example of it, so it belongs on the card of « être sous l'eau ».
     */
    @Test
    fun everyExampleUsesTheWordOfItsCard() {
        // Right, but the words are split, shortened, or inflected in a way the search below doesn't follow.
        val said = setOf("N'empêche, c'était drôle.", "Je suis tout à fait d'accord avec vous.", "Demain, je fais la grasse mat'.")
        fun plain(term: String) = term.replace(Regex("""\s*\([^)]*\)"""), "")
        fun uses(term: String, sentence: String) = plain(term).split(" / ").map { it.trim(' ', '!', '?', '…') }
            .any { ConstructionGaps.find(it, sentence) != null || sentence.contains(it, ignoreCase = true) }
        val wrong = written.flatMap { e ->
            e.examples.filter { !uses(e.term, it.fr) && it.fr !in said }.mapNotNull { ex ->
                val other = (e.variants + e.synonyms).firstOrNull { uses(it.term, ex.fr) }?.term
                when {
                    other != null -> "${e.id}: « ${ex.fr} » uses « $other », not « ${e.term} »"
                    e.region != Region.All && ex.region != Region.All && ex.region != e.region -> "${e.id}: « ${ex.fr} » is the other region's"
                    else -> null
                }
            }
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun anAlternativeNamesACardThatTeachesIt() {
        val byId = all.associateBy { it.id }
        // The card teaches the word inside the expression, or writes it out more fully.
        val inside = Regex("""[\p{L}]{3,}""")
        fun stem(word: String) = foldAccents(word).lowercase().take(4)
        val wrong = mutableListOf<String>()
        for (e in all) for (alt in e.variants + e.synonyms + e.antonyms + e.counterparts) {
            val card = byId[alt.card ?: continue]
            when {
                card == null -> wrong += "${e.id}: « ${alt.term} » names ${alt.card}, which isn't in the decks"
                card.id == e.id -> wrong += "${e.id} names itself"
                card.unlisted -> wrong += "${e.id}: ${card.id} is unlisted"
                alt.region != Region.All && card.region != Region.All && alt.region != card.region -> wrong += "${e.id}: « ${alt.term} » is ${alt.region}, ${card.id} is ${card.region}"
                alt.term != card.term && inside.findAll(card.term).map { stem(it.value) }.none { it in inside.findAll(alt.term).map { w -> stem(w.value) } } &&
                    // « il pleut » is a form of pleuvoir.
                    alt.term != "il pleut" -> wrong += "${e.id}: « ${alt.term} » names ${card.id}, « ${card.term} »"
            }
        }
        assertEquals(emptyList(), wrong)
    }

    /** « ça te dit ? / ça vous dit ? » is one title. The other form listed as a synonym would look like another phrase. */
    @Test
    fun theTuAndVousFormsOfAPhraseShareItsTitle() {
        val tu = setOf("tu", "te", "t", "toi", "ton", "ta", "tes")
        val vous = setOf("vous", "votre", "vos")
        val irregular = setOf("faites", "dites")
        fun words(side: String) = side.substringBefore(" +").lowercase().split(' ', '-', '\'', '’').map { it.trim(',', '…', '?', '!') }.filter { it.isNotEmpty() }
        /** The same words, but for who is spoken to. */
        fun samePhrase(a: List<String>, b: List<String>): Boolean {
            val differing = a.zip(b).filter { (x, y) -> x != y }
            return a.size == b.size && differing.isNotEmpty() && differing.all { (x, y) -> (x in tu && y in vous) || (x !in vous && x[0] == y[0] && (y.endsWith("ez") || y in irregular)) }
        }
        fun pair(a: String, b: String) = words(a).let { x -> words(b).let { y -> samePhrase(x, y) || samePhrase(y, x) } }
        assertTrue(pair("ça te dit ?", "ça vous dit ?") && pair("excusez-moi", "excuse-moi") && pair("vous devriez + infinitif", "tu devrais + infinitif"))
        assertFalse(pair("à demain", "à ce soir") || pair("tu devrais + infinitif", "tu pourrais + infinitif"))
        val apart = all.filter { it.type != EntryType.Sentence }.flatMap { e ->
            val others = (e.variants + e.synonyms).map { it.term }
            val sides = e.term.split(" / ")
            others.filter { other -> sides.any { pair(it, other) } }.map { "${e.id}: « $it » belongs in the title" } +
                others.flatMapIndexed { i, a -> others.drop(i + 1).filter { pair(a, it) }.map { "${e.id}: « $a » and « $it » are one synonym" } }
        }
        assertEquals(emptyList(), apart)
    }

    /** Read from either card. Nor is a word listed twice, where a page would show it on two lines. */
    @Test
    fun aWordIsNeverBothTheSameAndTheOpposite() {
        val byId = all.associateBy { it.id }
        val words = all.filter { it.type != EntryType.Sentence }
        val byTerm = words.filter { !it.unlisted }.groupBy { it.term to it.pos }
        val wrong = mutableListOf<String>()
        for (e in words) {
            val same = e.variants + e.synonyms
            same.map { it.term }.intersect(e.antonyms.map { it.term }.toSet()).forEach { wrong += "${e.id}: « $it » is both" }
            listOf(same, e.antonyms).forEach { list ->
                list.groupBy { it.term }.filterValues { it.size > 1 }.keys.forEach { wrong += "${e.id} lists « $it » twice" }
            }
            for (opposite in e.antonyms) {
                val card = opposite.card?.let(byId::get) ?: byTerm[opposite.term to e.pos]?.singleOrNull() ?: continue
                // « Avoir la flemme » is the same as « ne pas avoir le goût de », and names the card without the « ne pas ».
                if ((card.variants + card.synonyms).any { (it.card == e.id && !it.term.startsWith("ne pas ")) || (it.card == null && it.term == e.term) }) {
                    wrong += "${card.id} has « ${e.term} » as the same, ${e.id} has « ${opposite.term} » as the opposite"
                }
            }
        }
        assertEquals(emptyList(), wrong)
    }

    /** Neither as a slip, as « inutile » for « utile », nor as another way to say it. */
    @Test
    fun theOppositeOfAWordIsAWrongAnswer() {
        val wrong = mutableListOf<String>()
        for (e in all.filter { it.type != EntryType.Sentence && it.antonyms.isNotEmpty() }) for (checker in listOf(AnswerChecker(), AnswerChecker(strictAccents = true))) {
            for (opposite in e.antonyms) {
                val verdict = checker.checkFrench(opposite.term, e, Region.All).verdict
                if (verdict != Verdict.Wrong) wrong += "${e.id}: « ${opposite.term} » is $verdict"
            }
        }
        assertEquals(emptyList(), wrong.distinct())
    }

    /** A word linked to its own card counts for this one, also typed with its article as that card shows it. */
    @Test
    fun aLinkedWordIsAnotherWayToAnswer() {
        val byId = all.associateBy { it.id }
        val checker = AnswerChecker()
        val wrong = all.filter { it.type != EntryType.Sentence }.flatMap { e ->
            (e.variants + e.synonyms).filter { it.card != null }.flatMap { alt ->
                val card = byId.getValue(alt.card!!)
                // « Une petite amie » isn't « mon chum », so not where the card shows the feminine too.
                listOfNotNull(alt.term, Articles.withArticle(card).takeIf { alt.term == card.term && card.feminine.isEmpty() })
                    .filter { checker.checkFrench(it, e, Region.All).verdict != Verdict.Alternative }.map { "${e.id}: « $it »" }
            }
        }
        assertEquals(emptyList(), wrong)
    }

    /** « À coup de », « en tous cas », « salle de bain »: the dictionaries have both, so neither is a slip. */
    @Test
    fun aPhraseWrittenInTheSingularAndThePluralTakesBoth() {
        val byId = all.associateBy { it.id }
        val both = mapOf(
            "a-coups-de" to "à coup de", "de-toute-facon" to "de toutes façons", "en-tout-cas" to "en tous cas", "a-tout-moment" to "à tous moments",
            "contre-vents-et-marees" to "contre vent et marée", "tirer-a-boulets-rouges" to "tirer à boulet rouge",
            "sur-la-pointe-des-pieds" to "sur la pointe du pied", "sur-le-bout-des-doigts" to "connaître sur le bout du doigt",
            "tp-salle-de-bains" to "salle de bain", "jus-de-fruits" to "jus de fruit", "chambre-d-amis" to "chambre d'ami",
            "fr-chambre-d-hotes" to "chambre d'hôte", "tp-centre-d-achats" to "centre d'achat", "porte-cles" to "porte-clé", "compte-minute" to "compte-minutes",
        )
        for ((id, other) in both) {
            val card = byId.getValue(id)
            for (checker in listOf(AnswerChecker(), AnswerChecker(strictAccents = true))) for (region in listOf(Region.France, Region.Quebec)) {
                assertEquals(Verdict.Correct, checker.checkFrench(other, card, region).verdict, other)
            }
            val article = card.gender?.let { if (it == Gender.Feminine) "une " else "un " } ?: continue
            assertEquals(Verdict.Correct, AnswerChecker(requireArticle = true).checkFrench(article + other, card, Region.All).verdict, article + other)
        }
    }

    /** « se réfugier », not « réfugier ». « Gorger » stands without it because its card also teaches « gorgé de ». */
    @Test
    fun aVerbTaughtOnlyWithSeHasItInItsTitle() {
        val bare = all.filter { it.type == EntryType.Word && it.pos == "verbe" }
            .filter { VerbSenses.conjugated(it.en, it.term) != it.term }
            .map { it.term }
        assertEquals(listOf("gorger"), bare, "Add these to PRONOMINAL in tools/build_frequency_deck.py")
    }

    /** « des lunettes », not « une lunette »: the first meaning says so in its bracket. The singular of the ones listed is as usual, « un déchet ». */
    @Test
    fun aNounTaughtInThePluralHasItAsItsTitle() {
        val plural = Regex("""^\([^)]*\b[ld]es |\([ld]es [^):]*\)$|usually plural""")
        val singular = all.filter { it.type == EntryType.Word && it.pos == "nom" && it.gender?.plural == false && plural.containsMatchIn(it.en.first()) }.map { it.term }
        val asUsual = listOf(
            "acclamation", "actualité", "arrivant", "déchet", "der", "donnée", "effluve", "frasque", "guenille", "instruction", "manigance",
            "on-dit", "remerciement", "remontrance", "récrimination", "sou", "séquelle",
        )
        assertEquals(asUsual.toSet(), singular.toSet(), "Add these to a list of PLURAL_TITLES in tools/build_frequency_deck.py")
    }

    /** The singular leads to « vacances » too, whose gender the card says, since « les » and « des » don't. */
    @Test
    fun aPluralTitleKeepsItsGenderAndItsSingular() {
        val forms = WordForms.parse(File(dir, "forms.json").readText())
        val titles = mapOf(
            "vacance" to ("les vacances" to Gender.FemininePlural), "lunette" to ("des lunettes" to Gender.FemininePlural),
            "toilette" to ("les toilettes" to Gender.FemininePlural), "épinard" to ("des épinards" to Gender.MasculinePlural),
            "pectoral" to ("des pectoraux" to Gender.MasculinePlural), "environ" to ("les environs" to Gender.MasculinePlural),
        )
        for ((singular, title) in titles) {
            val card = all.single { it.id == "lx-${singular.replace('é', 'e')}-noun" }
            assertEquals(title, Articles.withArticle(card) to card.gender)
            assertTrue(card.id in forms.forms[singular].orEmpty(), singular)
        }
    }

    /** « La toilette » is washing, « les toilettes » are the toilet: two cards, each with a line that opens the other. */
    @Test
    fun aSingularThatMeansSomethingElseHasACardLinkedToThePlural() {
        val differences = WordDifferences.parse(File(dir, "differences.json").readText())
        val plurals = all.filter { it.id.startsWith("lx-") && it.pos == "nom" && it.gender?.plural == true }
        val pairs = plurals.mapNotNull { many ->
            all.firstOrNull { it.pos == "nom" && it.gender?.plural == false && (it.term + "s" == many.term || it.term + "x" == many.term) }?.let { many to it }
        }.filter { (many, one) -> many.synonyms.none { it.term == one.term } }
        assertEquals(
            setOf("vacance-poste", "toilette-soins", "pate-a-cuire", "lunette-astronomique", "ciseau-outil", "habit-tenue"),
            pairs.map { it.second.id }.toSet(),
        )
        for ((many, one) in pairs) {
            assertNotNull(differences.between(many.id, one.id), one.id)
            assertTrue(many.en.none { "(un" in it || "(la " in it }, "${many.id}: ${one.id} has the meaning of the singular")
        }
        // Québec's « la toilette », on the page of « les toilettes », is not the washing.
        val toilets = all.single { it.id == "lx-toilette-noun" }
        assertNull(AlternativeCards.opens(toilets.variants.single(), toilets, candidates("toilette"), emptyMap()))
        assertEquals("habit-tenue", opened("lx-costume-noun")["habit"])
        assertEquals("ciseau-outil", opened("lx-burin-noun")["ciseau"])
    }

    private val byKey by lazy {
        all.flatMap { e -> AlternativeCards.keys(e.term).map { it to e } }.groupBy({ it.first }, { it.second })
    }

    /** What a tap opens on [id]'s page for each synonym and opposite that has a card. */
    private fun opened(id: String): Map<String, String> {
        val entry = all.single { it.id == id }
        return (entry.synonyms + entry.antonyms).mapNotNull { alt ->
            AlternativeCards.cardFor(alt, entry, candidates(alt.term))?.let { alt.term to it }
        }.toMap()
    }

    private fun candidates(term: String): List<Entry> =
        AlternativeCards.lookups(Alternative(term)).flatMap { byKey[it].orEmpty() }.distinctBy { it.id }

    @Test
    fun aSynonymOrOppositeOpensTheCardOfItsOwnKind() {
        assertEquals("lx-gros-adj", opened("lx-mince-adj")["gros"])
        assertEquals("lx-fidele-adj", opened("lx-loyal-adj")["fidèle"])
        assertEquals("lx-mort-noun", opened("lx-trepas-noun")["mort"])
        assertEquals("lx-mort-adj", opened("lx-vivant-adj")["mort"])
        assertEquals("lx-tromper-verb", opened("lx-meprendre-verb")["se tromper"])
        assertEquals("se-rendre-compte", opened("lx-realiser-verb")["se rendre compte"])
        assertEquals("lx-pompe-noun", opened("lx-chaussure-noun")["pompe"])
        assertNull(opened("mis-a-part")["sauf"], "its card is « sain et sauf »")
        assertNull(opened("excepte")["sauf"])
        assertNull(opened("a-part")["sauf"])
        assertEquals("lx-trouver-verb", opened("lx-etre-verb")["se trouver"])
        assertEquals("lx-planter-verb", opened("lx-gourer-verb")["se planter"])
    }

    private val cardsById by lazy { all.associateBy { it.id } }

    /** What a tap on [alt] opens on [entry]'s page, when that is a card. */
    private fun cardBeside(entry: Entry, alt: Alternative): Entry? =
        (AlternativeCards.opens(alt, entry, candidates(alt.term), emptyMap()) as? AlternativeTarget.Card)?.let { cardsById.getValue(it.id) }

    /** How [id]'s page shows [term], one of its synonyms or opposites. */
    private fun listed(id: String, term: String): LinkedNoun? {
        val entry = cardsById.getValue(id)
        val alt = (entry.variants + entry.synonyms + entry.antonyms).first { it.term == term }
        return LinkedNouns.shown(alt, entry, cardBeside(entry, alt))
    }

    @Test
    fun aNounsPageListsOtherNounsWithTheirArticle() {
        val shown = mapOf(
            ("lx-grand-noun" to "petit") to "un petit / une petite",
            ("lx-hypermarche-noun" to "grande surface") to "une grande surface",
            ("lx-bon-noun" to "coupon") to "un coupon",
            // Only the woman, or only the man.
            ("blonde" to "copine") to "une copine",
            ("blonde" to "petite amie") to "une petite amie",
            ("chum" to "petit ami") to "un petit ami",
            // Another form of the card's word.
            ("qc-gougounes" to "tongs") to "des tongs",
            ("tp-paperasse" to "papiers") to "des papiers",
            ("lx-malchance-noun" to "manque de chance") to "un manque de chance",
            ("lx-menstruation-noun" to "règles") to "les règles",
            // Another sense than the card's title.
            ("fer-a-repasser" to "fer") to "un fer",
            ("lx-honnetete-noun" to "franchise") to "la franchise",
            ("tp-especes" to "liquide") to "du liquide",
            ("lx-ville-noun" to "campagne") to "la campagne",
            ("lx-passe-partout-noun" to "passe") to "un passe",
            ("lx-bouquin-noun" to "livre") to "un livre",
            ("lx-tranquillite-noun" to "calme") to "le calme",
            ("haute-mer" to "large") to "le large",
            // Without a card.
            ("lx-carafe-noun" to "pot à eau") to "un pot à eau",
            ("lx-guerre-noun" to "paix") to "la paix",
        )
        assertEquals(shown, shown.mapValues { (word, _) -> listed(word.first, word.second)?.text })
        assertEquals(LinkedNoun("l'audace", Gender.Feminine), listed("hardiesse", "audace"), "the article hides the gender")
        assertEquals(LinkedNoun("l'adresse", Gender.Feminine), listed("lx-habilete-noun", "adresse"), "and so does the one of this sense")
        assertNull(listed("lx-midi-noun", "minuit"), "its card has no article")
        assertNull(listed("coloc", "colocataire"), "its card has both genders in one word and no article")
        assertNull(listed("lx-gagnant-noun", "victorieux"), "its card is the adjective")
        // On an adjective's page nothing is a noun, whatever the card is.
        assertNull(listed("lx-grand-adj", "petit"))
        assertNull(listed("lx-dingue-adj", "cinglé"))
    }

    /** A noun left bare among others with an article looks like an adjective. The ones here have no article to show. */
    @Test
    fun noNounIsListedWithoutItsArticleByMistake() {
        val bare = mutableSetOf<String>()
        val used = mutableSetOf<String>()
        for (entry in all.filter { it.pos == "nom" }) for (alt in entry.variants + entry.synonyms + entry.antonyms + entry.counterparts) {
            val card = cardBeside(entry, alt)
            val noun = LinkedNouns.shown(alt, entry, card)
            if (noun != null) {
                assertTrue(noun.text.contains(alt.term, ignoreCase = true), "${entry.id}: ${noun.text}")
                assertFalse(noun.text.startsWith("de le"), "${entry.id}: ${noun.text}")
            }
            if (entry.id to alt.term in LinkedNouns.IN_THIS_SENSE) {
                if (noun?.text != LinkedNouns.byRule(alt, card)?.text) used += "${entry.id}: ${alt.term}"
                assertEquals(noun?.text.orEmpty().startsWith("l'"), noun?.gender != null, "${entry.id}: ${alt.term}")
            }
            if (card == null && alt.gender == null && alt.term in LinkedNouns.WITHOUT_CARD) used += alt.term
            if (card != null && alt.term in LinkedNouns.PLURALS_WITH_LES) used += "les ${alt.term}"
            if (noun == null && card == null) bare += alt.term
            if (noun == null && card?.pos == "nom" && card.term == alt.term) assertNull(Articles.withArticle(card), "${entry.id}: ${alt.term}")
        }
        assertEquals(setOf("COVID-19", "cinquante ans", "la plupart"), bare, "These nouns stand without an article and open no card. Give each its gender where its card is written, or a row in LinkedNouns.WITHOUT_CARD")
        val rows = LinkedNouns.IN_THIS_SENSE.keys.map { (id, term) -> "$id: $term" } + LinkedNouns.WITHOUT_CARD.keys + LinkedNouns.PLURALS_WITH_LES.map { "les $it" }
        assertEquals(emptySet(), rows.toSet() - used, "No card needs these rows of LinkedNouns any more")
    }

    private val LABEL = Regex("""\([^)]*\)""")

    private val grammarWords by lazy { GrammarWords.parse(File(dir, "grammar.json").readText()) }

    /** Forms of a verb that are right to open it: « reprenons » on « revenons à nos moutons ». */
    private val FORMS = setOf("reprenons")

    /**
     * Every synonym, opposite, and variant leads somewhere: to its card, to the page of a grammar word, or
     * to the sheets of its words. The ones in `waiting-alternatives.txt` have no card yet.
     */
    @Test
    fun everyAlternativeOpensSomething() {
        val grammar = GrammarWords.spellings(grammarWords)
        val marker = WordMarker(
            all.map { MarkWord(it.id, it.term, it.en.first(), it.level, it.pos, regional = it.region != Region.All, feminine = it.feminine, otherForms = it.variants.otherForms) },
            WordForms.parse(File(dir, "forms.json").readText()),
            GrammarWords.markWords(grammarWords),
        )
        val byId = all.associateBy { it.id }
        fun words(term: String): List<MarkWord> {
            val notation = AlternativeCards.notation(term)
            return marker.tappable(term).filter { found -> notation.none { found.start in it } }.mapNotNull { it.word }
        }
        // « bines » (beans) without a card is read as a form of « biner » (to hoe). An order opens its verb and its pronoun.
        fun isAnotherWord(alt: Alternative, e: Entry): Boolean {
            val found = words(alt.term)
            return e.type != EntryType.Sentence && alt !in e.variants && ' ' !in alt.term.trimEnd(' ', '!', '?', '…') && alt.term !in FORMS &&
                found.none { it.grammar || it.id == e.id || it.term == alt.term }
        }
        val dead = all.flatMap { e ->
            (e.variants + e.synonyms + e.antonyms).filter { alt ->
                when (AlternativeCards.opens(alt, e, candidates(alt.term), grammar)) {
                    null -> true
                    AlternativeTarget.Words -> words(alt.term).isEmpty() || isAnotherWord(alt, e)
                    else -> false
                }
            }.map { "${e.id}: ${it.term}" }
        }.toSet()
        val waiting = testResource("waiting-alternatives.txt").decodeToString().lines().filter { it.isNotBlank() && !it.startsWith("#") }.toSet()
        // « Le Bélarus » is another name of the country whose page is open, which its note explains.
        val names = countries.flatMap { country -> country.otherNames.map { "${country.id}: $it" } }.toSet()
        assertEquals(emptySet(), dead - waiting - names, "A tap on these does nothing. Give the word a card, name its card in AlternativeLinks.kt, or take it off")
        assertEquals(emptySet(), waiting - dead, "These open something now. Remove them from waiting-alternatives.txt")
        // A card that isn't listed opens only from a page that isn't either (« cul » from « faux-cul »).
        val crude = all.filterNot { it.unlisted }.flatMap { e ->
            (e.variants + e.synonyms + e.antonyms).filter { AlternativeCards.opens(it, e, candidates(it.term), grammar) == AlternativeTarget.Words }
                .filter { alt -> words(alt.term).any { found -> byId[found.id]?.let { it.unlisted && !it.rare && it.type != EntryType.Sentence } == true } }
                .map { "${e.id}: ${it.term}" }
        }.toSet()
        assertEquals(emptySet(), crude - waiting, "A word of these opens a crude word's sheet. Give them a card or take them off")
    }

    /** A tap on « maquereau » under « proxénète » never opens a page that has only the fish: its notice says there is more. */
    @Test
    fun aCardOpenedForItsHiddenMeaningSaysThatItHasOne() {
        val byId = all.associateBy { it.id }
        val grammar = GrammarWords.spellings(grammarWords)
        fun agree(a: List<String>, b: List<String>) = a.any { x -> b.any { y -> GlossaryCards.sameMeaning(x.replace(LABEL, " "), y.replace(LABEL, " ")) } }
        val silent = all.flatMap { e ->
            (e.variants + e.synonyms + e.antonyms).mapNotNull { alt ->
                val card = (AlternativeCards.opens(alt, e, candidates(alt.term), grammar) as? AlternativeTarget.Card)?.let { byId.getValue(it.id) }
                card?.takeIf { !it.explicitWarning && agree(e.en, it.explicitAnswers) && !agree(e.en, it.en) }?.let { "${e.id}: ${it.id}" }
            }
        }
        assertEquals(emptyList(), silent, "Mark these with warn in tools/explicit_meanings.tsv")
    }

    /** Each link is for a word that the rules leave without a card, and opens one that is studied. */
    @Test
    fun everyLinkIsNeeded() {
        val byId = all.associateBy { it.id }
        assertEquals(emptyList(), LINKS.filterValues { byId[it]?.unlisted != false }.toList(), "These cards aren't listed")
        val left = all.flatMap { e ->
            e.variants.filter { it.card == null } + (e.synonyms + e.antonyms).filter { AlternativeCards.cardFor(it, e, candidates(it.term)) == null }
        }.mapTo(HashSet()) { it.term }
        assertEquals(emptySet(), LINKS.keys - left, "Remove these from AlternativeLinks.kt")
    }

    /** The list is for words the rules would open. One whose word has gone, or that opens nothing anyway, leaves it. */
    @Test
    fun everyWordKeptFromItsCardStillNeedsIt() {
        val byId = all.associateBy { it.id }
        val unneeded = AlternativeCards.OTHER_SENSES.flatMap { (id, terms) ->
            val entry = byId[id]
            terms.filter { term ->
                val alt = entry?.let { e -> (e.variants + e.synonyms + e.antonyms).firstOrNull { it.term == term && it.card == null } }
                // Under an ID that isn't on the list, only the rules decide.
                alt == null || AlternativeCards.cardFor(alt, entry.copy(id = "$id-unlisted"), candidates(term).filter { it.id != id }) == null
            }.map { "$id: $it" }
        }
        assertEquals(emptyList(), unneeded, "Remove these from AlternativeCards.OTHER_SENSES")
    }

    /** A regional word that has a card is linked from the card that names it, so neither is a dead end. */
    @Test
    fun aRegionalWordWithACardIsLinked() {
        // The card of the same letters is another word, or means something else.
        val others = setOf("char: caisse", "piasse: balle")
        val cards = all.filter { !it.unlisted && it.region != Region.All }.groupBy { it.term }
        val missing = written.flatMap { e ->
            (e.variants + e.synonyms).filter { it.card == null && it.region != Region.All && it.term in cards && it.term != e.term }.map { "${e.id}: ${it.term}" }
        }
        assertEquals(emptyList(), missing - others)
    }

    /**
     * A card can name another one in the negative: « ne pas avoir le goût de » on « avoir la flemme ».
     * The page of that other card would list this one as the same, so it has it as an opposite.
     */
    @Test
    fun aCardNamedInTheNegativeHasTheOppositeAsAnAntonym() {
        val negation = Regex("""\b(n['’]|(ne|pas|sans|jamais|rien)(?![\p{L}]))""", RegexOption.IGNORE_CASE)
        val byId = all.associateBy { it.id }
        val negated = all.flatMap { e ->
            (e.variants + e.synonyms).mapNotNull { alt -> byId[alt.card]?.takeIf { (negation in alt.term) != (negation in it.term) } }.map { e to it }
        }
        assertTrue(negated.any { (from, to) -> from.id == "avoir-la-flemme" && to.id == "avoir-le-gout-de" })
        assertEquals(emptyList(), negated.filter { (from, to) -> to.antonyms.none { it.card == from.id } }.map { (from, to) -> "${to.id}: ${from.id}" })
    }

    /**
     * A word both regions say isn't marked as France's on a Québec card (« moustique » on that of
     * maringouin). Most of the word list's cards carry no region, so only hand-written ones are compared.
     */
    @Test
    fun anAlternativeHasTheRegionOfItsCard() {
        val byId = written.associateBy { it.id }
        // Québec has an Assemblée nationale too, but the one that answers to the House of Commons is France's.
        // « La gym » is said everywhere, and only Québec works out in « un gym ».
        val deliberate = setOf("tp-chambre-des-communes: Assemblée nationale", "fr-salle-de-sport: gym")
        val wrong = written.flatMap { e ->
            (e.variants + e.synonyms).filter { alt -> alt.region != Region.All && byId[alt.card]?.region == Region.All }.map { "${e.id}: ${it.term}" }
        }
        assertEquals(emptyList(), wrong - deliberate)
    }

    /**
     * « Un roux » names « une rousse », and « une rousse » names « un roux ». A card with the feminine in its title,
     * such as « brun / brune », doesn't name it again.
     */
    @Test
    fun theMasculineAndTheFeminineNameEachOther() {
        val paired = all.filter { it.counterparts.isNotEmpty() }
        assertTrue(paired.size > 100, "${paired.size} cards name their masculine or feminine")
        val bare = mutableSetOf<String>()
        for (e in paired) for (other in e.counterparts) {
            val card = cardsById.getValue(assertNotNull(other.card, e.id))
            assertEquals("nom", e.pos, e.id)
            assertTrue(e.counterparts.count { it.term == other.term } == 1, "${e.id} names « ${other.term} » twice")
            assertTrue(card.counterparts.any { it.card == e.id } || e.term in card.feminine || other.term in card.feminine, "${card.id} doesn't name ${e.id}")
            val article = if (e.gender == Gender.Feminine) "un " else "une "
            val shown = LinkedNouns.shown(other, e, card)?.text
            if (shown == null) bare += other.term else assertTrue(shown.startsWith(article), "${e.id} names « $shown »")
            assertEquals(card.region, other.region, "${e.id}: ${other.term}")
            // It would count as right for the other one, and be shown twice.
            assertTrue((e.synonyms + e.variants).none { it.term == other.term }, "${e.id} has « ${other.term} » as a synonym too")
        }
        assertEquals(setOf("madame"), bare)
    }

    /** « Tronche » under visage says France, as its own card does. */
    @Test
    fun aWordSaidInOneRegionIsLabelledOnOtherCards() {
        // Said everywhere in the sense of the card that names it: the army's char, a baby's jaser, and a woman with fair hair.
        val elsewhere = setOf("lx-tank-noun: char", "lx-babiller-verb: jaser", "lx-blond-noun: blonde")
        val regional = all.groupBy { it.term.lowercase() }.filterValues { cards -> cards.none { it.region == Region.All } }
        val unlabelled = all.flatMap { e ->
            (e.variants + e.synonyms + e.antonyms + e.counterparts).filter { it.region == Region.All && it.term.lowercase() in regional }.map { "${e.id}: ${it.term}" }
        }.toSet()
        assertEquals(elsewhere, unlabelled)
    }

    /**
     * A typed variant with no card counts as the card's own word, so only another form of that word,
     * or a regional word no card teaches, goes there. « En avoir assez » is no answer for être tanné:
     * other words go under synonyms.
     */
    @Test
    fun aVariantWithoutACardIsTheSameWord() {
        val same = setOf(
            "a-plus-tard: à plus", "il-va-de-soi: ça va de soi", "cellulaire: cell", "tp-cv: curriculum vitæ",
            "tp-faire-des-heures-sup: faire des heures supplémentaires", "tp-faire-du-stop: faire de l'auto-stop",
            "tp-bande-dessinee: BD", "etc: et cetera",
            // In the singular or the plural.
            "a-coups-de: à coup de", "de-toute-facon: de toutes façons", "en-tout-cas: en tous cas", "a-tout-moment: à tous moments",
            "contre-vents-et-marees: contre vent et marée", "tirer-a-boulets-rouges: tirer à boulet rouge (sur qqn)",
            "sur-la-pointe-des-pieds: sur la pointe du pied", "sur-le-bout-des-doigts: connaître (qqch) sur le bout du doigt",
            "tp-salle-de-bains: salle de bain", "jus-de-fruits: jus de fruit", "chambre-d-amis: chambre d'ami",
            "fr-chambre-d-hotes: chambre d'hôte", "tp-centre-d-achats: centre d'achat", "porte-cles: porte-clé", "compte-minute: compte-minutes",
        )
        val regional = setOf(
            "char: caisse", "piasse: balle", "qc-poudrerie: chasse-neige", "qc-tourtiere: tourte à la viande", "qc-souffleuse: fraise à neige",
            "qc-educatrice: éducatrice de jeunes enfants",
            "s-en-mordre-les-doigts: s'en mordre les pouces",
            // The card for « poêle » is the frying pan, « la poêle ».
            "cuisiniere: poêle",
        )
        // « Le Bélarus » is « la Biélorussie », and « la RDC » is short for its full name.
        val names = countries.flatMap { country -> country.otherNames.map { "${country.id}: $it" } }
        val found = written.flatMap { e -> e.variants.filter { it.card == null }.map { "${e.id}: ${it.term}" } }.toSet()
        assertEquals(same + regional + names, found)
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
        val names = all.filter { Articles.isName(it.term) && Articles.takesDefinite(it) && it.gender != null }.map { it.id }.toSet()
        assertEquals(
            setOf(
                "tp-assemblee-nationale", "tp-senat", "tp-chambre-des-communes", "tp-premier-ministre", "tp-49-3", "tp-moyen-age",
                "nouvel-an", "saint-valentin", "toussaint", "saint-jean", "mardi-gras", "chandeleur", "aid", "qc-action-de-grace", "pentecote",
                "coupe-du-monde", "jeux-olympiques",
            ) + countries.filter { it.hasArticle && Articles.isName(it.name) }.map { it.id } + places.filter { it.shown != null && Articles.isName(it.name) }.map { it.id },
            names,
            "A new noun starting with a capital or a number is shown with le, la or l'; add it here if it is a name",
        )
    }

    @Test
    fun aFestivalWithACapitalKeepsUn() {
        val noel = all.single { it.id == "lx-noel-noun" }
        assertEquals("Noël", noel.term)
        assertEquals("un Noël", Articles.withArticle(noel))
        assertTrue(Articles.hasGender(noel))
        val checker = AnswerChecker(requireArticle = true)
        assertEquals(Verdict.Correct, checker.checkFrench("un noël", noel, Region.France).verdict)
        assertEquals(Verdict.MissingArticle, checker.checkFrench("Noël", noel, Region.France).verdict)
    }

    /** The app takes words from two decks and expressions from the core deck in turn, so each has places of its own, with none missing or shared. */
    @Test
    fun everyListedCardHasItsPlaceInTheRecommendedOrder() {
        for ((core, cards) in decks.flatMap { deck -> deck.entries.map { (deck.id == "core") to it } }.groupBy({ it.first }, { it.second })) {
            val (listed, others) = cards.partition { !it.unlisted && it.type != EntryType.Sentence }
            assertEquals(emptyList(), others.filter { it.place != null }.map { it.id })
            for ((level, atLevel) in listed.groupBy { it.level }) {
                assertEquals((1..atLevel.size).toList(), atLevel.mapNotNull { it.place }.sorted(), "$level, core $core")
            }
        }
    }

    /** A beginner's first cards name people, food, and places, and no level opens with a country, a rare word, or an informal one. */
    @Test
    fun theRecommendedOrderOpensWithUsefulCards() {
        val a1 = all.filter { it.level == Level.A1 && it.place != null }.partition { it.id.startsWith("lx-") }
        assertEquals("bonjour", a1.second.filter { it.rank != null }.minBy { it.place!! }.id)
        assertEquals(listOf("oui", "non", "être", "avoir"), a1.first.sortedBy { it.place }.take(4).map { it.term })
        for (level in Level.entries) {
            val opening = all.filter { it.level == level && (it.place ?: Int.MAX_VALUE) <= 100 && it.id.startsWith("lx-") }
            assertEquals(emptyList(), opening.filter { it.register in setOf(Register.Vulgar, Register.Slang) || it.region != Region.All }.map { it.id }, "$level")
        }
    }

    /** Ranked core cards come first among new ones, so ranks on the numbers alone would hold « bonjour » back for weeks. */
    @Test
    fun theNumbersTakeTurnsWithTheFirstPhrases() {
        val ranked = all.filter { it.level == Level.A1 && it.rank != null && !it.id.startsWith("lx-") }.sortedBy { it.rank }
        assertEquals((1..ranked.size).toList(), ranked.map { it.rank })
        val first = ranked.take(58)
        assertEquals(grammarWords.mapNotNull { it.card }.toSet(), ranked.drop(58).map { it.id }.toSet(), "the small words come next")
        val (numbers, phrases) = first.partition { it.pos == PartOfSpeech.Numeral.french }
        assertEquals(numbers, first.filterIndexed { i, _ -> i % 2 == 1 })
        assertEquals(listOf("bonjour", "merci"), phrases.take(2).map { it.id })
        assertEquals((1..20) + (30..100 step 10) + 1000, numbers.map { n -> n.accept.first { it.all(Char::isDigit) }.toInt() })
    }

    /** A small word's sheet and page lead to its card, and a search for the word finds the card alone. */
    @Test
    fun aSmallWordLeadsToTheCardThatTeachesIt() {
        val taught = grammarWords.filter { it.card != null }.groupBy { it.card }
        val cards = all.filter { it.id in taught }
        assertEquals(taught.keys, cards.map { it.id }.toSet<String?>())
        for (card in cards) {
            assertEquals(Level.A1 to EntryType.Word, card.level to card.type, card.id)
            val spellings = taught.getValue(card.id).flatMap { listOf(it.term) + it.forms }
            assertTrue(card.term.split(" / ").all(spellings::contains), "${card.id} is not $spellings")
        }
        val marker = WordMarker(all.map { MarkWord(it.id, it.term, it.en.first(), it.level, it.pos) }, WordForms.parse(File(dir, "forms.json").readText()), GrammarWords.markWords(grammarWords))
        for ((spelled, id) in listOf("avec" to "mot-avec", "ma" to "mot-mon", "où" to "mot-ou-where", "tu" to "mot-tu", "parce qu'" to "mot-parce-que")) {
            val word = marker.tappable("$spelled ").first().word
            assertTrue(word != null && word.grammar && word.card == id, "« $spelled » opens $word")
            assertTrue(marker.lookup(spelled).entries.any { it.id == id }, spelled)
        }
        assertEquals("mot-avec", marker.lookup("avec").entries.first().id, "before the adverb")
        assertEquals("mot-sous", marker.word("mot-sous")?.id)
    }

    @Test
    fun aNumberTakesItsDigitsInEnglishOnly() {
        val checker = AnswerChecker(requireArticle = true)
        val numbers = all.filter { it.pos == PartOfSpeech.Numeral.french }
        assertEquals(29, numbers.size)
        for (number in numbers) {
            assertTrue(number.gender == null && !Articles.hasGender(number), "${number.id} is shown with no article")
            val digits = number.accept.firstOrNull { it.all(Char::isDigit) }
            assertTrue(digits != null, "${number.id}: add its digits to tools/accepted_answers.tsv")
            assertEquals(Verdict.Correct, checker.checkEnglish(digits, number).verdict, number.id)
            assertEquals(Verdict.Wrong, checker.checkFrench(digits, number, Region.France).verdict, number.id)
            assertEquals(Verdict.Wrong, checker.checkHeard(digits, number, Region.France, emptyList()).verdict, number.id)
        }
        val un = numbers.single { it.term == "un" }
        assertEquals(Verdict.Correct, checker.checkFrench("une", un, Region.Quebec).verdict)
        val mille = numbers.single { it.term == "mille" }
        assertEquals(Verdict.Correct, checker.checkEnglish("1,000", mille).verdict)
        assertEquals(Verdict.Correct, checker.checkEnglish("one thousand", mille).verdict)
        // Another number is wrong, however close it is written; a misspelt one is a typo.
        for (typed in listOf("100", "10000", "1001", "1.000", "a hundred")) {
            assertEquals(Verdict.Wrong, checker.checkEnglish(typed, mille).verdict, typed)
        }
        assertEquals(Verdict.Wrong, checker.checkEnglish("eighty", numbers.single { it.term == "huit" }).verdict)
        assertEquals(Verdict.Wrong, checker.checkEnglish("eight", numbers.single { it.term == "quatre-vingts" }).verdict)
        assertEquals(Verdict.Close, checker.checkEnglish("fourty", numbers.single { it.term == "quarante" }).verdict)
        assertEquals(Verdict.Close, checker.checkEnglish("a thousnd", mille).verdict)
        // The false friend is no typo either.
        val big = all.filter { it.id in setOf("million", "milliard", "billion") }.associateBy { it.id }
        for ((id, typed) in listOf("billion" to "billion", "billion" to "million", "milliard" to "million", "million" to "billion")) {
            assertEquals(Verdict.Wrong, checker.checkEnglish(typed, big.getValue(id)).verdict, "$typed for $id")
        }
        assertEquals(Verdict.Close, checker.checkEnglish("trillon", big.getValue("billion")).verdict)
    }

    @Test
    fun everyCountryIsShownWithItsArticle() {
        val byId = all.associateBy { it.id }
        assertTrue(countries.size > 200)
        assertEquals(
            countries.associate { it.id to it.shown.takeIf { _ -> it.hasArticle } },
            countries.associate { it.id to Articles.withArticle(byId.getValue(it.id)) },
        )
        // « Vient du Sénégal » and « habite au Sénégal » have to agree with « le Sénégal ».
        for (country in countries) {
            val examples = byId.getValue(country.id).examples.map { it.fr }
            assertEquals("Ma cousine habite ${country.preposition} ${country.name}.", examples[1])
            val from = when (country.preposition) {
                "au" -> "du "
                "aux" -> "des "
                "à la" -> "de la "
                else -> if (country.shown.startsWith("l'") || country.id == "haiti") "d'" else if (country.name.startsWith("République")) "de la " else "de "
            }
            assertEquals("Mon cousin vient $from${country.name}.", examples[0])
        }
    }

    @Test
    fun everyPlaceIsShownWithItsArticle() {
        val byId = all.associateBy { it.id }
        assertTrue(places.size > 70)
        assertEquals(places.associate { it.id to it.shown }, places.associate { it.id to Articles.withArticle(byId.getValue(it.id)) })
        for (place in places.filter { it.where.isNotEmpty() }) {
            val examples = byId.getValue(place.id).examples.map { it.fr }
            assertEquals(listOf("Mon cousin vient ${place.from}.", "Ma cousine habite ${place.where}."), examples, place.id)
            // « Au Havre » and « du Havre » hold the « Le » of the name.
            val name = place.name.removePrefix("Le ")
            assertTrue(place.where.endsWith(name) && place.from.endsWith(name), place.id)
            // « Dans les », « aux », and « des » go with a plural, and « au » and « du » with a masculine or a « Le ».
            val plural = place.gender.endsWith("pl")
            assertEquals(plural, Regex("^(aux|dans les|sur les) ").containsMatchIn(place.where), place.id)
            if (plural) assertTrue(place.from.startsWith("des "), place.id)
            if (Regex("^(au|dans le) ").containsMatchIn(place.where)) assertTrue(place.gender == "m" || place.name.startsWith("Le "), place.id)
            if (place.from.startsWith("du ")) assertTrue(place.gender == "m" || place.name.startsWith("Le "), place.id)
        }
    }

    @Test
    fun nounsShownWithTheDefiniteArticleExist() {
        // The longer list has a test of its own, below.
        val names = (countries.map { it.id } + places.map { it.id }).toSet()
        val definite = all.filter { Articles.takesDefinite(it) && it.id !in NounsWithoutUn.WITH_LE && it.id !in names }
        val shown = definite.associate { it.id to Articles.withArticle(it) }
        assertEquals(
            mapOf(
                "tp-assemblee-nationale" to "l'Assemblée nationale",
                "tp-senat" to "le Sénat",
                "tp-chambre-des-communes" to "la Chambre des communes",
                "tp-premier-ministre" to "le Premier ministre / la Première ministre",
                "tp-49-3" to "le 49.3",
                "tp-moyen-age" to "le Moyen Âge",
                "toussaint" to "la Toussaint",
                "saint-jean" to "la Saint-Jean",
                "mardi-gras" to "le Mardi gras",
                "chandeleur" to "la Chandeleur",
                "aid" to "l'Aïd",
                "qc-action-de-grace" to "l'Action de grâce",
                "pentecote" to "la Pentecôte",
                "coupe-du-monde" to "la Coupe du monde",
                "jeux-olympiques" to "les Jeux olympiques",
                "tp-president-republique" to "le président de la République / la présidente de la République",
                "tp-la-gauche" to "la gauche (politique)",
                "tp-la-droite" to "la droite (politique)",
                "tp-urgences" to "les urgences",
                "tp-soldes" to "les soldes",
                "tp-verlan" to "le verlan",
                "tp-rentree-litteraire" to "la rentrée littéraire",
                "tp-transition-ecologique" to "la transition écologique",
                "tp-echecs" to "les échecs",
                "web" to "le web",
                "nouvel-an" to "le Nouvel An",
                "saint-valentin" to "la Saint-Valentin",
                "jour-de-l-an" to "le jour de l'An",
                "fete-nationale" to "la fête nationale",
                "fete-des-meres" to "la fête des Mères",
                "fete-des-peres" to "la fête des Pères",
                "pere-noel" to "le père Noël",
                "eau-du-robinet" to "l'eau du robinet",
                "lx-nord-noun" to "le nord",
                "lx-sud-noun" to "le sud",
                "lx-est-noun" to "l'est",
                "lx-ouest-noun" to "l'ouest",
                "lx-nord-est-noun" to "le nord-est",
                "lx-nord-ouest-noun" to "le nord-ouest",
                "lx-sud-est-noun" to "le sud-est",
                "lx-sud-ouest-noun" to "le sud-ouest",
                "lx-occident-noun" to "l'occident",
                "ponant" to "le ponant",
                "petite-reine" to "la petite reine",
                "lx-toilette-noun" to "les toilettes",
                "lx-vacance-noun" to "les vacances",
                "lx-coulisse-noun" to "les coulisses",
                "lx-babine-noun" to "les babines",
                "lx-meninge-noun" to "les méninges",
                "lx-arcane-noun" to "les arcanes",
                "lx-catacombe-noun" to "les catacombes",
                "lx-water-noun" to "les waters",
                "lx-chiotte-noun" to "les chiottes",
                "lx-oubliette-noun" to "les oubliettes",
                "lx-tourtereau-noun" to "les tourtereaux",
                "lx-rudiment-noun" to "les rudiments",
                "lx-embrun-noun" to "les embruns",
                "lx-intemperie-noun" to "les intempéries",
                "lx-abysse-noun" to "les abysses",
                "wc" to "les WC",
                "fr-grandes-vacances" to "les grandes vacances",
                "tp-maths" to "les maths",
                "soins-intensifs" to "les soins intensifs",
                "lx-tenebres-noun" to "les ténèbres",
                "lx-annales-noun" to "les annales",
                "lx-affres-noun" to "les affres",
                "lx-premices-noun" to "les prémices",
                "lx-vepres-noun" to "les vêpres",
                "decombres" to "les décombres",
                "tp-legislatives" to "les législatives",
                "tp-droits-de-l-homme" to "les droits de l'homme",
                "droits-humains" to "les droits humains",
                "qc-droits-de-la-personne" to "les droits de la personne",
                "tp-reseaux-sociaux" to "les réseaux sociaux",
                "arts-plastiques" to "les arts plastiques",
                "ressources-humaines" to "les ressources humaines",
                "pompes-funebres" to "les pompes funèbres",
                "premiers-soins" to "les premiers soins",
                "fr-premiers-secours" to "les premiers secours",
                "fetes-de-fin-d-annee" to "les fêtes de fin d'année",
                "lx-aboutissant-noun" to "les aboutissants",
                "lx-auspice-noun" to "les auspices",
                "lx-beaux-arts-noun" to "les beaux-arts",
                "lx-bercail-noun" to "le bercail",
                "lx-centuple-noun" to "le centuple",
                "lx-chamade-noun" to "la chamade",
                "lx-confins-noun" to "les confins",
                "lx-dam-noun" to "le dam",
                "lx-depens-noun" to "les dépens",
                "lx-envi-noun" to "l'envi",
                "lx-environ-noun" to "les environs",
                "lx-etouffee-noun" to "l'étouffée",
                "lx-fisc-noun" to "le fisc",
                "lx-gent-noun" to "la gent",
                "lx-haute-noun" to "la haute",
                "lx-insu-noun" to "l'insu",
                "lx-jacques-noun" to "le jacques",
                "lx-limbe-noun" to "les limbes",
                "lx-marechaussee-noun" to "la maréchaussée",
                "lx-normale-noun" to "la normale",
                "lx-parage-noun" to "les parages",
                "lx-presente-noun" to "la présente",
                "lx-quadruple-noun" to "le quadruple",
                "lx-rancart-noun" to "le rancart",
                "lx-reel-noun" to "le réel",
                "lx-rescousse-noun" to "la rescousse",
                "lx-sauvette-noun" to "la sauvette",
                "lx-sortir-noun" to "le sortir",
                "lx-albanais-noun" to "l'albanais",
                "lx-anglais-noun" to "l'anglais",
                "lx-apache-noun" to "l'apache",
                "lx-arabe-noun" to "l'arabe",
                "lx-bengali-noun" to "le bengali",
                "lx-cantonais-noun" to "le cantonais",
                "lx-catalan-noun" to "le catalan",
                "lx-cherokee-noun" to "le cherokee",
                "lx-espagnol-noun" to "l'espagnol",
                "lx-flamand-noun" to "le flamand",
                "lx-gaelique-noun" to "le gaélique",
                "lx-gallo-noun" to "le gallo",
                "lx-gaulois-noun" to "le gaulois",
                "lx-haitien-noun" to "l'haïtien",
                "lx-hebreu-noun" to "l'hébreu",
                "lx-hindi-noun" to "le hindi",
                "lx-klingon-noun" to "le klingon",
                "lx-latin-noun" to "le latin",
                "lx-mandarin-noun" to "le mandarin",
                "lx-mandchou-noun" to "le mandchou",
                "lx-navajo-noun" to "le navajo",
                "lx-portugais-noun" to "le portugais",
                "lx-sanskrit-noun" to "le sanskrit",
                "lx-serbe-noun" to "le serbe",
                "lx-swahili-noun" to "le swahili",
                "lx-tchetchene-noun" to "le tchétchène",
                "lx-wu-noun" to "le wu",
                "lx-xiang-noun" to "le xiang",
                "lx-creve-noun" to "la crève",
                "lx-deche-noun" to "la dèche",
                "truchement" to "le truchement",
                "lx-casse-pipe-noun" to "le casse-pipe",
                "qc-joual" to "le joual",
                "lx-premier-noun" to "le premier / la première",
                "lx-suivant-noun" to "le suivant / la suivante",
                "lx-bienvenu-noun" to "le bienvenu / la bienvenue",
            ),
            shown,
        )
    }

    @Test
    fun nounsShownWithoutUnExist() {
        val cards = all.associateBy { it.id }
        assertEquals(emptySet(), NounsWithoutUn.WITH_DU intersect NounsWithoutUn.WITH_LE)
        val ids = NounsWithoutUn.WITH_DU + NounsWithoutUn.WITH_LE
        assertEquals(emptySet(), ids - cards.keys, "no card")
        for (id in ids) {
            val card = cards.getValue(id)
            // One gender and no feminine, or the title and the typed answer have nothing to agree with.
            assertTrue(Articles.hasGender(card), id)
            assertTrue(card.feminine.isEmpty() || card.hasFeminineAsAdjective, id)
            val masculine = card.gender == Gender.Masculine
            val articles = if (id in NounsWithoutUn.WITH_DU) listOf(if (masculine) "du " else "de la ", "de l'") else listOf(if (masculine) "le " else "la ", "l'")
            assertTrue(Articles.withArticle(card) in articles.map { it + card.term }, "$id: ${Articles.withArticle(card)}")
        }
    }

    /** « Français » is an adjective with its feminine, and « l'anglais » has the adjective's beside it. */
    @Test
    fun aLanguageShowsTheFeminineOfItsAdjective() {
        val cards = all.associateBy { it.id }
        assertEquals(
            mapOf(
                "lx-albanais-noun" to "albanaise", "lx-anglais-noun" to "anglaise", "lx-catalan-noun" to "catalane", "lx-espagnol-noun" to "espagnole",
                "lx-flamand-noun" to "flamande", "lx-gaulois-noun" to "gauloise", "lx-mandchou-noun" to "mandchoue", "lx-portugais-noun" to "portugaise",
            ),
            all.filter { it.hasFeminineAsAdjective }.associate { it.id to it.feminine.single() },
        )
        val anglais = cards.getValue("lx-anglais-noun")
        assertEquals("l'anglais", Articles.withArticle(anglais))
        assertEquals("anglais / anglaise", anglais.shownTerm())
        for (typed in listOf("anglais", "l'anglais", "anglaise")) assertEquals(Verdict.Correct, AnswerChecker().checkFrench(typed, anglais, Region.France).verdict, typed)
        assertFalse(GenderTrainer.asks(anglais, Region.France, emptySet()))
    }

    @Test
    fun everyOrdinalIsAnAdjective() {
        val ordinals = all.filter { it.en.first() in setOf("second", "third", "fifth", "ninth", "tenth", "eleventh", "twentieth") && it.term.endsWith("ième") }
        assertEquals(setOf("deuxième", "troisième", "cinquième", "neuvième", "dixième", "onzième", "vingtième"), ordinals.map { it.term }.toSet())
        assertTrue(ordinals.all { it.pos == "adjectif" && it.gender == null }, ordinals.toString())
    }

    @Test
    fun aNounHasTheArticleItIsMetWith() {
        val titles = mapOf(
            "lx-eau-noun" to "de l'eau", "lx-beurre-noun" to "du beurre", "lx-pain-noun" to "du pain",
            "lx-laine-noun" to "de la laine", "lx-huile-noun" to "de l'huile", "lx-houmous-noun" to "du houmous",
            "lx-sante-noun" to "la santé", "sida" to "le sida", "lx-informatique-noun" to "l'informatique", "hameconnage" to "l'hameçonnage",
            "lx-equitation-noun" to "l'équitation", "lx-soleil-noun" to "le soleil", "lx-tennis-noun" to "le tennis",
            "lx-chimie-noun" to "la chimie", "lx-police-noun" to "la police", "lx-present-noun" to "le présent",
            "lx-honneur-noun" to "l'honneur", "lx-honte-noun" to "la honte", "lx-haine-noun" to "la haine",
            // As usual with un or une in the first meaning of their card.
            "lx-cafe-noun" to "un café", "lx-the-noun" to "un thé", "lx-biere-noun" to "une bière",
            "lx-fromage-noun" to "un fromage", "lx-soupe-noun" to "une soupe", "lx-maison-noun" to "une maison",
        )
        val cards = all.associateBy { it.id }
        assertEquals(titles, titles.mapValues { (id, _) -> cards[id]?.let(Articles::withArticle) })
        assertEquals("de l'eau (f.)", Articles.inList(cards.getValue("lx-eau-noun")))
        assertEquals("du beurre", Articles.inList(cards.getValue("lx-beurre-noun")))
        assertEquals("l'est", Articles.inList(cards.getValue("lx-est-noun")))
    }

    @Test
    fun nounsFrenchUsesWithNoArticleStandAlone() {
        val months = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")
        val others = listOf(
            "midi", "minuit", "bâbord", "tribord", "cache-cache", "colin-maillard", "internet", "antan", "berne", "cesse", "confesse",
            "conteste", "encombre", "guise", "main-forte", "partance", "passe-passe", "venant", "verse", "vrac",
            "Pâques", "Halloween", "Hanoukka",
            "madame", "mademoiselle",
            "amont", "aval", "surnombre", "perpette", "roche-papier-ciseaux", "pierre-feuille-ciseaux",
        )
        val alone = all.filter { Articles.takesNone(it) }
        val countries = countries.filterNot { it.hasArticle }.map { it.name }
        val towns = places.filter { it.shown == null }.map { it.name }
        assertEquals((months + others + countries + towns).sorted(), alone.map { it.term }.sorted())
        for (entry in alone) {
            assertEquals(null, Articles.withArticle(entry), entry.id)
            assertFalse(GenderTrainer.asks(entry, Region.France, emptySet()), "${entry.id} in Le or la")
        }
    }

    /** Le or la writes un or une before a vowel, and « un est » and « un anglais » (the language) aren't French. */
    @Test
    fun leOrLaLeavesOutNounsWhoseArticleIsAlwaysElided() {
        fun asked(id: String) = GenderTrainer.asks(all.single { it.id == id }, Region.France, emptySet())
        for (id in listOf("lx-est-noun", "lx-ouest-noun", "lx-anglais-noun", "lx-hebreu-noun")) assertFalse(asked(id), id)
        for (id in listOf("lx-nord-noun", "lx-portugais-noun", "lx-arbre-noun", "lx-police-noun", "lx-lendemain-noun", "lx-eau-noun", "lx-informatique-noun")) assertTrue(asked(id), id)
    }

    /** Learners typed « un août » and « un nord » while the cards showed them that way, so those answers stay right. */
    @Test
    fun aNounShownWithoutUnTakesItsAnswerEitherWay() {
        val checker = AnswerChecker(requireArticle = true)
        for (entry in all.filter { it.feminine.isEmpty() && (Articles.takesNone(it) || Articles.takesDefinite(it) || Articles.takesPartitive(it)) }) {
            val articles = when (entry.gender) {
                Gender.Masculine -> listOf("", "un ", "le ", "du ")
                Gender.Feminine -> listOf("", "une ", "la ", "de la ")
                // « Le Havre » has its article already.
                null -> if (Articles.takesNone(entry) && ' ' in entry.term) listOf("") else listOf("", "des ", "les ")
                else -> listOf("", "des ", "les ")
            }
            for (article in articles + listOf("l'", "de l'").filter { Articles.hidesGender(entry) }) {
                val typed = article + entry.term
                // « Lendemain » alone still lacks its article: the card shows le or la to teach it.
                val wanted = if (article.isEmpty() && Articles.hasGender(entry)) Verdict.MissingArticle else Verdict.Correct
                assertEquals(wanted, checker.checkFrench(typed, entry, Region.France).verdict, typed)
            }
        }
        val august = all.single { it.id == "lx-aout-noun" }
        assertEquals(Verdict.WrongGender, checker.checkFrench("une août", august, Region.France).verdict)
        val opposite = mapOf(Gender.Masculine to listOf("une ", "la ", "de la "), Gender.Feminine to listOf("un ", "le ", "du "))
        for (entry in all.filter { it.id in NounsWithoutUn.WITH_DU || it.id in NounsWithoutUn.WITH_LE }) {
            for (article in opposite.getValue(entry.gender!!)) {
                val typed = article + entry.term
                assertEquals(Verdict.WrongGender, checker.checkFrench(typed, entry, Region.France).verdict, typed)
            }
        }
    }

    @Test
    fun noWordIsInTwoDecks() {
        // « Le Japon » is the country, « un japon » its porcelain, as « une grenade » is no island and « une manche » no sea.
        val names = (countries.map { it.id } + places.map { it.id }).toSet()
        // « Écœurant » is sickening everywhere, and high praise in Québec: a card for each, linked in differences.json.
        // So are « un box », a stall, and « la box », the router, and « une lime », a file and the fruit.
        val byTerm = all.filter { it.type == EntryType.Word && it.id !in names && it.id !in setOf("qc-ecoeurant", "box-internet", "qc-lime") }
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
                    core[k]?.takeIf { it.pos == null || e.pos == null || it.pos == e.pos }?.takeIf { Articles.isName(it.term) == Articles.isName(e.term) }?.let { "${e.id} = ${it.id}" }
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
            // And the other right orders of its own words.
            val orders = lesson.phrases.first { it.fr == e.term }.accept
            assertEquals((accepted + other + orders).filter { it != e.term }.toSet(), e.synonyms.map { it.term }.toSet(), "${e.id}: synonyms out of date")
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
        assertTrue(otherForms.keys.all { it in cards }, "A file of other forms (tools/sentence_*.tsv) names cards that don't exist")
    }

    @Test
    fun typedSentenceCardsTakeFiguresAndTimesSaidAnotherWay() {
        val checker = AnswerChecker()
        val leaving = all.first { it.id == "mk-date-numbers-je-pars-le-3-mai" }
        assertEquals(Verdict.Correct, checker.checkFrench("Je pars le trois mai.", leaving, Region.France).verdict)
        val quarter = all.first { it.id == "mk-il-est-heure-il-est-six-heures-et-quart" }
        assertEquals(Verdict.Correct, checker.checkFrench("Il est six heures quinze.", quarter, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("Il est 6 h 15.", quarter, Region.France).verdict)
        val noon = all.first { it.id == "ls-a1-time-il-est-midi-moins-le-quart" }
        assertEquals(Verdict.Correct, checker.checkFrench("Il est midi moins quart.", noon, Region.Quebec).verdict)
        // Typed without spaces, the time reads the same.
        assertEquals(Verdict.Correct, checker.checkFrench("Il est 6h15", quarter, Region.France).verdict)
        assertEquals(Verdict.Correct, checker.checkFrench("Il est 6:15.", quarter, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("Il est 6:45.", quarter, Region.France).verdict)
        // Another time is still wrong, even one digit away from a right answer.
        assertEquals(Verdict.Wrong, checker.checkFrench("Il est sept heures quinze.", quarter, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("Il est 6 h 45.", quarter, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("Il est 7 h 15.", quarter, Region.France).verdict)
        assertEquals(Verdict.Wrong, checker.checkFrench("Je pars le 4 mai.", leaving, Region.France).verdict)
        val halfPast = all.first { it.id == "ls-a1-time-il-est-huit-heures-et-demie" }
        assertEquals(Verdict.Wrong, checker.checkFrench("Il est 9 h 30.", halfPast, Region.France).verdict)
        // A slip in the words around the right figures is still close.
        assertEquals(Verdict.Close, checker.checkFrench("Je pars le 3 mia.", leaving, Region.France).verdict)
    }

    @Test
    fun quebecMoinsQuartCountsOnTheMoinsLeQuartCard() {
        val card = all.first { it.id == "moins-le-quart" }
        assertEquals(Verdict.Alternative, AnswerChecker().checkFrench("moins quart", card, Region.Quebec).verdict)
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
    fun typedSentenceCardsTakeVousForSeveralPeopleWhereTheSentenceAgreesWithIt() {
        val checker = AnswerChecker()
        fun correct(id: String, answer: String) =
            assertEquals(Verdict.Correct, checker.checkFrench(answer, all.first { it.id == id }, Region.France).verdict, "$id: $answer")
        correct("ls-a1-days-tu-es-libre-jeudi", "Vous êtes libres jeudi ?")
        correct("ls-a2-obligation-tu-n-es-pas-oblige-de", "Vous n'êtes pas obligés de venir.")
        correct("ls-a2-obligation-tu-n-es-pas-oblige-de", "Vous n'êtes pas obligées de venir.")
        correct("ls-a2-describe-people-tu-as-l-air-fatigue", "Vous avez l'air fatiguées.")
        correct("ls-b2-subjunctive-past-je-suis-content-que-tu-sois", "Je suis contente que vous soyez venus.")
        correct("mk-esperer-indicatif-j-espere-que-tu-es-bien", "J'espère que vous êtes bien arrivés.")
        // From the lessons' own translate exercises.
        correct("ls-b2-doubt-je-veux-que-tu-sois-honnete", "Je veux que vous soyez honnêtes envers moi.")
        correct("ls-b2-futur-anterieur-appelle-moi-quand-tu-seras-arrivee", "Appelez-moi dès que vous serez arrivées.")
        // "The only person" is one person.
        val only = all.first { it.id == "ls-c1-subjunctive-tu-es-la-seule-personne-qui" }
        assertNotEquals(Verdict.Correct, checker.checkFrench("Vous êtes les seules personnes qui puissent m'aider.", only, Region.France).verdict)
    }

    @Test
    fun wordDifferencesNameTheirWords() {
        val differences = WordDifferences.parse(File(dir, "differences.json").readText()).differences
        assertTrue(differences.size > 80)
        val cards = all.associateBy { it.id }
        differences.forEach { d ->
            assertTrue(d.words.size > 1 && d.words.all { it in cards }, "$d")
            assertEquals(d.text.count { it == '«' }, d.text.count { it == '»' }, d.text)
            val quoted = AnswerChecker.normalize(d.text, accents = true).split(Regex("[^\\p{L}'-]+")).flatMap { listOf(it, it.substringAfter('\'')) }.toSet()
            d.words.map { cards.getValue(it).term }.forEach { term ->
                assertTrue(term.split(' ').all { it in quoted || it.substringAfter('\'') in quoted }, "« $term » isn't named in: ${d.text}")
            }
        }
        differences.forEach { d ->
            d.either.forEach { (id, others) ->
                val terms = (d.words - id).map { cards.getValue(it).term }
                assertTrue(id in d.words && others.all { it in terms || it.removePrefix("se ") in terms }, "$id: $others")
            }
        }
        val pairs = differences.flatMap { d -> d.words.flatMapIndexed { i, a -> d.words.drop(i + 1).map { b -> setOf(a, b) } } }
        assertEquals(emptyList(), pairs.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList(), "told apart twice")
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

    /** A card of the topics deck comes only with its topic, so what every beginner needs is in the core deck. */
    @Test
    fun onlyPlacesAreLeftToATopicAtA1() {
        val topics = decks.first { it.id == "topics" }
        val places = topics.topics.first { it.id == "places" }.entries.toSet()
        assertEquals(emptyList(), topics.entries.filter { it.level == Level.A1 && it.id !in places }.map { it.id })
    }

    /** Someone who studies France's French alone finds words in the topic too. */
    @Test
    fun theTopicOfQuebecHasWordsOfBothRegions() {
        val byId = all.associateBy { it.id }
        val regions = decks.flatMap { it.topics }.first { it.id == "everyday-quebec" }.entries.map { byId.getValue(it).region }
        assertTrue(regions.count { it == Region.Quebec } >= 50 && regions.count { it == Region.All } >= 10, "$regions")
        assertTrue(regions.none { it == Region.France })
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

    /** **What would you say?** asks about these, so each level needs enough for a different one each time. */
    @Test
    fun everyLevelHasSituationsNearIt() {
        val pool = situations.associateWith { s -> written.filter { s.id in it.uses } }
        for (level in Level.entries) assertTrue(pool.near(level, least = 2).size >= 10, "$level: ${pool.near(level, least = 2).map { it.id }}")
        assertTrue(pool.near(Level.C1, least = 2).none { it.id == "greet" || it.id == "goodbye" })
        assertTrue(pool.near(Level.A1, least = 2).none { it.id == "concede" })
        val greetings = pool.filterKeys { it.id == "greet" }
        assertTrue(greetings.near(Level.C2, least = 2) == greetings.keys)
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

    /**
     * A learner copies what a card shows and what the voice reads, so each of those is a right
     * answer: the term, the heading with its feminine, either with its article, the words a
     * dictation speaks, and each English meaning as written.
     */
    @Test
    fun aWordCardTypedAsItIsShownOrReadIsRight() {
        val plain = AnswerChecker()
        val genderCounts = AnswerChecker(requireArticle = true)
        val wrong = mutableListOf<String>()
        for (entry in all.filter { it.type != EntryType.Sentence }) {
            for (region in listOf(Region.France, Region.Quebec)) {
                fun french(typed: String, bare: Boolean) {
                    val got = plain.checkFrench(typed, entry, region).verdict
                    if (got != Verdict.Correct) wrong += "${entry.id} $region « $typed »: $got"
                    val counted = genderCounts.checkFrench(typed, entry, region).verdict
                    val wanted = if (bare && Articles.hasGender(entry)) Verdict.MissingArticle else Verdict.Correct
                    if (counted != wanted) wrong += "${entry.id} $region « $typed », gender counts: $counted"
                }
                val shown = entry.shownTerm()
                val withArticle = Articles.withArticle(entry)
                listOf(entry.term, shown, Punctuation.display(shown, region)).distinct().forEach { french(it, bare = true) }
                withArticle?.let { listOf(it, Punctuation.display(it, region)).distinct().forEach { typed -> french(typed, bare = false) } }
                for (read in listOfNotNull(shown, withArticle)) {
                    for (typed in listOf(Punctuation.said(read), Punctuation.spoken(read)).distinct()) {
                        val got = plain.checkHeard(typed, entry, region, emptyList()).verdict
                        if (got != Verdict.Correct) wrong += "${entry.id} $region heard « $typed »: $got"
                    }
                }
            }
            for (meaning in entry.en) {
                val got = plain.checkEnglish(meaning, entry).verdict
                if (got != Verdict.Correct) wrong += "${entry.id} “$meaning”: $got"
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} answers typed as shown are not right:\n" + wrong.take(40).joinToString("\n"))
    }

    @Test
    fun wordsThatSoundTheSameAreHeardRight() {
        val homophones = Homophones.parse(File(dir, "homophones.json").readText())
        val byId = all.associateBy { it.id }
        val named = all.filterNot { it.unlisted }.map { it.term }.toSet()
        for ((id, sound) in homophones.words) {
            val entry = byId[id] ?: fail("homophones.json: no card $id")
            assertTrue(sound.all.isNotEmpty() && entry.term !in sound.all && sound.all.toSet().size == sound.all.size, "$id: $sound")
            assertTrue(named.containsAll(sound.like), "$id names a word with no card: ${sound.like}")
            assertTrue(sound.all.containsAll(sound.bare) && (sound.bare.isEmpty() || entry.pos == PartOfSpeech.Noun.french), "$id: $sound")
        }
        val checker = AnswerChecker()
        fun heard(typed: String, term: String, article: Boolean = false): Set<Verdict> {
            val cards = all.filter { it.term == term && it.id.startsWith("lx-") }
            assertTrue(cards.isNotEmpty(), term)
            return cards.map {
                val sounds = homophones.of(it.id)
                val same = if (article) sounds?.afterArticle() else sounds
                checker.checkHeard(typed, it, Region.France, same?.all.orEmpty(), sounds?.bare.orEmpty()).verdict
            }.toSet()
        }
        // Lexique also lists « cours » and « marché » as forms of verbs, and gives « blessé » and « blesser » two sounds.
        val same = listOf("court" to "cours", "cours" to "court", "marcher" to "marché", "aller" to "allée", "blesser" to "blessé", "session" to "cession", "elle" to "aile", "rit" to "ris")
        for ((typed, term) in same) assertEquals(setOf(Verdict.SameSound), heard(typed, term), "« $typed » for « $term »")
        // « hockey » and « hoquet » differ in Québec, and « corner » the noun ends like « fer ».
        for ((typed, term) in listOf("coter" to "côté", "botter" to "beauté", "halle" to "ale", "let" to "lait", "call" to "col", "hoquet" to "hockey", "pommer" to "paumer")) {
            assertTrue(Verdict.SameSound !in heard(typed, term), "« $typed » for « $term »")
        }
        // Heard as « un marché », it can't be « marcher »: the ear was right and the word wasn't.
        for ((typed, term) in listOf("marcher" to "marché", "un marcher" to "marché", "une entrer" to "entrée", "invitez" to "invité", "corner" to "cornée")) {
            assertEquals(setOf(Verdict.Close), heard(typed, term, article = true), "« $typed » for « $term »")
        }
        for ((typed, term) in listOf("un court" to "cours", "aller" to "allée", "session" to "cession", "blesser" to "blessé")) {
            assertEquals(setOf(Verdict.SameSound), heard(typed, term, article = true), "« $typed » for « $term »")
        }
    }

    @Test
    fun whatBrowseSearchesIsWrittenWithPlainCharacters() {
        // Answers and searches go through plainCharacters. Beyond the curly apostrophe and the no-break
        // spaces, which normalising always made plain, the decks must already be written that way: a
        // change there would leave the search texts stored on learners' devices out of step.
        val fields = all.flatMap { e -> listOf(e.term) + e.feminine + e.en + e.variants.map { it.term } + e.synonyms.map { it.term } + e.tags }
        val changed = fields.filter { plainCharacters(it) != it.replace('’', '\'').replace('\u00A0', ' ').replace('\u202F', ' ') }
        assertTrue(changed.isEmpty(), "written with characters plainCharacters changes: ${changed.take(10)}")
    }

    /**
     * A meaning names the French it belongs to: "(« capitaliser sur ») to capitalise on". Written like an
     * English word, that French would be respelt with the rest, « capitalizer sur », unless « » keep it.
     */
    @Test
    fun frenchNamedInAMeaningKeepsItsSpelling() {
        val changed = all.flatMap { entry ->
            val word = entry.term.substringAfterLast(' ').substringAfterLast('\'').take(4)
            entry.en.flatMap { meaning ->
                val labels = LEADING_LABEL.findAll(meaning) + NAMED_BEFORE_COLON.findAll(meaning)
                labels.map { it.groupValues[1] }.filter { it.contains(word, ignoreCase = true) }.flatMap { label ->
                    EnglishVariant.entries.map { label to EnglishSpelling.convert(label, it) }
                }
            }.filter { (label, respelt) -> label != respelt }.map { "${entry.id}: ${it.first} becomes ${it.second}" }
        }
        assertTrue(changed.isEmpty(), "put « » around the French: $changed")
    }

    /** "Draught (UK), draft (US)" would read "draft (UK), draft (US)" in American spelling: one word that is only spelt two ways is given once. */
    @Test
    fun aMeaningNeverGivesOneWordTwiceInAnySpelling() {
        val repeated = all.flatMap { entry ->
            entry.en.flatMap { meaning ->
                EnglishVariant.entries.map { EnglishSpelling.convert(meaning, it) }.filter { shown ->
                    val words = shown.replace(IN_BRACKETS, "").split(',').map { it.trim() }
                    words.distinct().size < words.size
                }
            }.map { "${entry.id}: $it" }
        }
        assertTrue(repeated.isEmpty(), "give the word once: $repeated")
    }
}

private val IN_BRACKETS = Regex("\\([^()]*\\)")
private val LEADING_LABEL = Regex("^\\(([^()]*)\\)")
private val NAMED_BEFORE_COLON = Regex("\\(([^():]*):")
private const val MISTAKE = "mistake:"
