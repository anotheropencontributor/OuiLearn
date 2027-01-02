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

import app.ouilearn.core.deck.AlsoListedAs
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.idiomsFollowExpressions
import app.ouilearn.core.deck.otherForms
import app.ouilearn.core.deck.withIdiomsMerged
import app.ouilearn.core.phrases.Interchangeable
import app.ouilearn.core.phrases.LinkFunction
import app.ouilearn.core.phrases.LinkingWords
import app.ouilearn.core.phrases.PhraseDrill
import app.ouilearn.core.phrases.PhraseExample
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseItems
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.phrases.PhrasePool
import app.ouilearn.core.phrases.PhraseQuestion
import app.ouilearn.core.phrases.PhraseResult
import app.ouilearn.core.phrases.PhraseShape
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PhraseDrillTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "lessons.json").isFile }
    private val core = DeckParser.parse(File(dir, "core.json").readText()).entries
    private val topics = DeckParser.parse(File(dir, "topics.json").readText()).entries
    private val frequency = DeckParser.parse(File(dir, "frequency.json").readText()).entries
    private val grammar = GrammarWords.parse(File(dir, "grammar.json").readText())
    private val marker by lazy {
        val words = (core + frequency + topics).map { MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All, otherForms = it.variants.otherForms) }
        WordMarker(words, WordForms.parse(File(dir, "forms.json").readText()), GrammarWords.markWords(grammar))
    }

    /** A family with few phrases at the levels picked takes in the nearest levels, whole, until there are enough for a round. */
    @Test
    fun aSmallFamilyTakesInTheNearestLevels() {
        var next = 0
        fun some(count: Int, level: Level, family: PhraseFamily) = List(count) { PhraseItem("e${next++}", "e$next", listOf("m$next"), level, families = setOf(family)) }
        val animals = some(2, Level.A1, PhraseFamily.Animals) + some(3, Level.B1, PhraseFamily.Animals) + some(6, Level.B2, PhraseFamily.Animals) + some(9, Level.C1, PhraseFamily.Animals)
        val all = animals + some(30, Level.B1, PhraseFamily.Food)
        fun levels(vararg picked: Level) = PhrasePool(all, picked.toSet(), PhraseFamily.Animals).levels
        // A2 and B2 are as near to B1, and A2 has none.
        assertEquals(setOf(Level.B1, Level.B2, Level.A1), levels(Level.B1))
        assertEquals(setOf(Level.C1, Level.B2), levels(Level.C1))
        assertEquals(setOf(Level.B2, Level.C1), levels(Level.B2, Level.C1))
        assertEquals(setOf(Level.C1, Level.B2), levels(Level.C2))
        // Without a family the levels are those picked, and every phrase is asked about.
        val whole = PhrasePool(all, setOf(Level.B1))
        assertEquals(setOf(Level.B1), whole.levels)
        assertEquals(null, whole.asked)
        assertEquals(33, whole.drill(setOf(PhraseExercise.Meaning), typeGaps = false).askable(atMost = 100))
        assertEquals(10, whole.drill(setOf(PhraseExercise.Meaning), typeGaps = false).askable(atMost = 10))
    }

    /** A round on a family asks only about it, and its wrong choices are of the family too, or the answer would stand out. */
    @Test
    fun aRoundOnAFamilyAsksAboutThatFamily() {
        for (region in listOf(Region.France, Region.Quebec)) for ((kind, type) in listOf(PhraseKind.Expressions to EntryType.Expression, PhraseKind.Constructions to EntryType.Construction)) {
            val all = items(kind, region)
            for (family in PhraseFamily.listed(type)) for (level in Level.entries) {
                val pool = PhrasePool(all, setOf(level), family)
                val drill = pool.drill(setOf(PhraseExercise.Meaning, PhraseExercise.InFrench), typeGaps = false)
                val questions = drill.round(10, Random(level.ordinal), only = pool.asked)
                assertEquals(drill.askable(pool.asked, atMost = 10), questions.size, "$region $family $level")
                assertTrue(questions.size >= 5, "$region $family $level: ${questions.size}")
                assertTrue(questions.all { family in it.item.families }, "$region $family $level")
                val byText = all.filter { family in it.families }.flatMap { listOf(it.term, it.meaning) }.toSet()
                val strangers = questions.sumOf { q -> q.choices.count { it !in byText } }
                assertTrue(strangers * 10 <= questions.size * 4, "$region $family $level: $strangers choices from other families")
            }
        }
    }

    /** Every expression of the level has its turn before one comes back, and a level without any takes the nearest. */
    @Test
    fun theExpressionsToReadTakeTurns() {
        fun item(id: Int, level: Level) = PhraseItem("e$id", "e$id", listOf("m$id"), level)
        val items = (0 until 24).map { item(it, Level.A1) } + item(99, Level.B2)
        val first = PhraseItems.toRead(items, Level.A1, day = 5, count = 12)
        val second = PhraseItems.toRead(items, Level.A1, day = 6, count = 12)
        assertEquals(24, (first + second).toSet().size)
        assertEquals(listOf("e99"), PhraseItems.toRead(items, Level.C1, day = 5, count = 12).map { it.id })
        assertEquals(emptyList(), PhraseItems.toRead(emptyList(), Level.A1, day = 5, count = 12))
        for (level in Level.entries) for (region in listOf(Region.France, Region.Quebec)) {
            assertEquals(12, PhraseItems.toRead(items(PhraseKind.Expressions, region), level, day = 5, count = 12).size, "$level $region")
        }
    }

    private fun items(kind: PhraseKind, region: Region) = PhraseItems.build(kind, region, core + topics, frequency, grammar, marker)

    @Test
    fun idiomsAreFiledWithExpressions() {
        assertTrue((core + topics + frequency).none { it.type == EntryType.Idiom }, "decks write idioms as expressions")
        assertEquals(EntryType.Expression, EntryType.Idiom.category)
        assertFalse(EntryType.Idiom in EntryType.categories)
        // Either one saved on keeps the merged type on; turning expressions off turns idioms off.
        assertEquals(setOf(EntryType.Word, EntryType.Expression, EntryType.Idiom), setOf(EntryType.Word, EntryType.Idiom).withIdiomsMerged())
        assertEquals(setOf(EntryType.Word), setOf(EntryType.Word).withIdiomsMerged())
        assertEquals(setOf(EntryType.Word), setOf(EntryType.Word, EntryType.Idiom).idiomsFollowExpressions())
        assertEquals(setOf(EntryType.Expression, EntryType.Idiom), setOf(EntryType.Expression).idiomsFollowExpressions())
    }

    @Test
    fun everyLinkingWordSaysWhatItDoes() {
        val missing = (core + topics).filter { it.type == EntryType.Connector && LinkFunction.of(it.uses).isEmpty() }.map { it.term }
        assertEquals(emptyList(), missing, "connector cards need a use that says what they do")
        val terms = frequency.map { it.term }.toSet()
        assertEquals(emptySet(), LinkingWords.words.keys - terms, "linking adverbs must be in the word list")
        val asked = items(PhraseKind.LinkingWords, Region.France).map { it.term }
        assertEquals(emptyList(), LinkingWords.words.keys.filter { word -> asked.count { it == word } != 1 }, "each adverb is asked once")
        val grammarTerms = grammar.map { it.term }.toSet()
        assertEquals(emptySet(), LinkingWords.grammar.keys - grammarTerms, "linking grammar words must be in grammar.json")
        (LinkingWords.words.keys + LinkingWords.grammar.keys).forEach {
            assertEquals(EntryType.Connector, AlsoListedAs.typeOf(it), "$it is listed under Linking words in Browse too")
        }
    }

    @Test
    fun everyTrainerHasEnoughAtEveryLevelItTeaches() {
        for (region in listOf(Region.France, Region.Quebec)) {
            for (kind in PhraseKind.entries) {
                val all = items(kind, region)
                val byLevel = all.groupBy { it.level }
                for (level in Level.entries.filter { it <= Level.C1 }) {
                    val count = byLevel[level].orEmpty().size
                    assertTrue(count >= 4, "$kind, $region: only $count at $level")
                }
                val gaps = all.count { item -> item.examples.any { it.hasGap } }
                assertTrue(gaps * 2 >= all.count { it.card }, "$kind, $region: only $gaps of ${all.size} have an example with a gap")
            }
        }
    }

    @Test
    fun aGapTakesOutThePhraseAsWritten() {
        val beau = items(PhraseKind.Constructions, Region.France).first { it.id == "avoir-beau" }
        val example = beau.examples.first { it.fr.startsWith("J'ai beau") }
        assertEquals("ai beau", example.missing)
        val alone = items(PhraseKind.Constructions, Region.France).first { it.id == "il-n-y-a-que" }
        // The elided « qu' » takes its apostrophe with it.
        assertTrue(alone.examples.any { it.missing == "Il n'y a qu'" }, alone.examples.toString())
    }

    @Test
    fun questionsHaveOneRightChoiceAndNoOtherThatFits() {
        val random = Random(7)
        for (region in listOf(Region.France, Region.Quebec)) {
            for (kind in PhraseKind.entries) {
                val all = items(kind, region)
                val exercises = PhraseExercise.entries.filter { kind == PhraseKind.LinkingWords || it != PhraseExercise.Function }.toSet()
                val drill = PhraseDrill(all, exercises)
                assertFalse(drill.isEmpty)
                repeat(20) {
                    val round = drill.round(20, random)
                    assertEquals(20, round.size)
                    assertEquals(20, round.map { it.item.id }.distinct().size, "a round asks about each phrase once")
                    round.forEach { q -> checkQuestion(q, all) }
                }
                assertEquals(exercises, List(5) { drill.round(20, random) }.flatten().map { it.exercise }.toSet(), "$kind uses every kind of question")
            }
        }
    }

    private fun checkQuestion(q: PhraseQuestion, all: List<PhraseItem>) {
        assertEquals(PhraseDrill.CHOICES, q.choices.size, q.toString())
        assertEquals(q.choices.size, q.choices.distinct().size, q.toString())
        assertEquals(1, q.choices.count { it in q.right }, q.toString())
        if (q.exercise == PhraseExercise.Gap) assertTrue(q.example!!.hasGap && q.example.missing.isNotBlank())
        if (q.exercise == PhraseExercise.Function) {
            assertEquals(q.choices.filter { it !in q.right }.toSet(), q.glosses.keys, "every other job comes with words that do it")
            return
        }
        assertEquals(q.choices.toSet(), q.glosses.keys, "every choice can say what it is after the answer")
        val wrong = q.choices.filter { it !in q.right }
        val byChoice = { c: String -> all.first { (if (q.exercise == PhraseExercise.Meaning) it.asked else it.term) == c } }
        wrong.map(byChoice).forEach { other ->
            assertFalse(PhraseDrill.clashes(q.item, other), "${other.term} could also answer ${q.item.term}")
        }
    }

    @Test
    fun aTypedGapNeedsItsWordsButForgivesAccentsAndTheApostrophe() {
        val item = PhraseItem("x", "être censé + infinitif", listOf("to be supposed to"), Level.B1)
        val example = PhraseExample.at("Tu étais censé m'appeler hier.", "You were supposed to call me yesterday.", 3, 14)
        val q = PhraseQuestion(item, PhraseExercise.Gap, example, emptyList(), setOf(example.missing))
        assertEquals("étais censé", example.missing)
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q, " Étais censé "))
        assertEquals(PhraseResult.AccentSlip, PhraseDrill.check(q, "etais cense"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "etais cense", strictAccents = true))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "était censé"))
        val elided = PhraseExample.at("Il n'y a qu'un problème.", "There's only one problem.", 0, 11)
        val q2 = q.copy(example = elided, right = setOf(elided.missing))
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q2, "il n'y a qu"))
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q2, "Il n’y a qu’"))
    }

    @Test
    fun aPhraseTheSentenceElidesIsRightTypedInFull() {
        val item = PhraseItem("pour-peu-que", "pour peu que + subjonctif", listOf("provided"), Level.C1, others = setOf("pour autant que + subjonctif"))
        val example = PhraseExample.at("Pour peu qu'il fasse beau, on ira à la plage.", "As long as the weather's decent, we'll go.", 0, 11)
        assertTrue(example.elided)
        val q = PhraseDrill(listOf(item), setOf(PhraseExercise.Gap), typeGaps = true).question(item.copy(examples = listOf(example)), PhraseExercise.Gap, Random(1))!!
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q, "pour peu que"))
        assertEquals(PhraseResult.AlsoRight, PhraseDrill.check(q, "pour autant que"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "pour peu qui"))
        // The elided word is the card's own: « si » here, not « se ».
        val wonder = PhraseItem("se-demander-si", "se demander si", listOf("to wonder whether"), Level.B1)
        val ifHe = PhraseExample.at("Je me demande s'il viendra.", "I wonder whether he'll come.", 3, 15)
        val q2 = PhraseQuestion(wonder, PhraseExercise.Gap, ifHe, emptyList(), setOf(ifHe.missing))
        assertEquals("me demande s'", ifHe.missing)
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q2, "me demande si"))
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q2, "me demande s'"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q2, "me demande se"))
        assertEquals("il s'agit de", PhraseDrill.unelided("il s'agit d'", "il s'agir de"))
        assertEquals("Si intelligent que", PhraseDrill.unelided("Si intelligent qu'", "si + adjectif + que + subjonctif"))
        assertEquals(null, PhraseDrill.unelided("étais censé", "être censé + infinitif"))
        assertFalse(PhraseExample.at("Tu étais censé m'appeler hier.", "", 3, 14).elided)
    }

    @Test
    fun aQuestionThatComesBackHasTheSameChoicesInANewOrder() {
        val items = (1..6).map { PhraseItem("p$it", "phrase $it", listOf("meaning $it"), Level.B1) }
        val question = PhraseDrill(items, setOf(PhraseExercise.Meaning)).round(1, Random(1)).single()
        val again = question.reshuffled(Random(1))
        assertEquals(question.choices.toSet(), again.choices.toSet())
        assertNotEquals(question.choices, again.choices)
        assertEquals(question, again.copy(choices = question.choices))
        // A typed gap has no choices to move.
        val typed = question.copy(choices = emptyList())
        assertEquals(typed, typed.reshuffled(Random(1)))
    }

    @Test
    fun aDrillWithNothingToAskIsEmpty() {
        val items = (1..6).map { PhraseItem("p$it", "phrase $it", listOf("meaning $it"), Level.B1) }
        assertTrue(PhraseDrill(items, setOf(PhraseExercise.Gap)).isEmpty)
        assertTrue(PhraseDrill(items.take(3), setOf(PhraseExercise.Meaning)).isEmpty)
        assertFalse(PhraseDrill(items, setOf(PhraseExercise.Meaning)).isEmpty)
    }

    @Test
    fun practisingTheMissedOnesAsksOnlyAboutThem() {
        val items = (1..8).map { PhraseItem("p$it", "phrase $it", listOf("meaning $it"), Level.B1) }
        val drill = PhraseDrill(items, setOf(PhraseExercise.Meaning, PhraseExercise.InFrench))
        val questions = drill.round(10, Random(3), only = setOf("p2", "p5"))
        assertEquals(setOf("p2", "p5"), questions.map { it.item.id }.toSet())
        assertTrue(questions.all { it.choices.size == PhraseDrill.CHOICES })
    }

    @Test
    fun aLessonsOwnPhrasesAreAskedFirst() {
        val items = (1..12).map { PhraseItem("p$it", "phrase $it", listOf("meaning $it"), Level.B1) }
        val drill = PhraseDrill(items, setOf(PhraseExercise.Meaning))
        repeat(5) { seed ->
            val questions = drill.round(6, Random(seed), first = setOf("p3", "p7", "p11"))
            assertEquals(6, questions.size)
            assertEquals(setOf("p3", "p7", "p11"), questions.take(3).map { it.item.id }.toSet())
            // Wrong answers still come from the whole selection.
            assertTrue(questions.flatMap { it.choices }.any { c -> items.filter { it.id !in setOf("p3", "p7", "p11") }.any { it.meaning == c } })
        }
    }

    @Test
    fun defaultLevelsAreTheLearnersAndTheOneBelow() {
        val all = Level.entries.toSet()
        assertEquals(setOf(Level.A1), PhraseDrill.defaultLevels(Level.A1, all))
        assertEquals(setOf(Level.B1, Level.B2), PhraseDrill.defaultLevels(Level.B2, all))
        assertEquals(setOf(Level.C1), PhraseDrill.defaultLevels(Level.C2, all - Level.C2))
        assertEquals(setOf(Level.B1), PhraseDrill.defaultLevels(Level.C2, setOf(Level.A1, Level.B1)))
    }

    /** A group inside a larger one says nothing new, and hides which of the two to change. */
    @Test
    fun noGroupOfPhrasesStandsInsideAnother() {
        val groups = Interchangeable.groups.map { it.toSet() }
        assertEquals(emptyList(), groups.filterIndexed { i, group -> groups.indices.any { it != i && groups[it].containsAll(group) } })
    }

    @Test
    fun phrasesThatCanStandInForEachOtherAreNeverEachOthersWrongChoice() {
        val pools = listOf(Region.France, Region.Quebec).flatMap { region -> PhraseKind.entries.flatMap { items(it, region) } }
        val keys = pools.map { PhraseDrill.key(it.term) }.toSet()
        val gone = Interchangeable.terms.filter { PhraseDrill.key(it) !in keys }
        assertEquals(emptyList(), gone, "every phrase in the stand-in list is asked by a trainer")
        fun item(kind: PhraseKind, region: Region, term: String) = items(kind, region).first { it.term == term }
        val pairs = listOf(
            Triple(PhraseKind.Expressions, "coup sur coup", "de suite"),
            Triple(PhraseKind.Expressions, "tant pis", "ce n'est pas grave"),
            Triple(PhraseKind.Expressions, "bonjour", "salut"),
            Triple(PhraseKind.LinkingWords, "au fait", "d'ailleurs"),
            Triple(PhraseKind.LinkingWords, "après tout", "puisque"),
            Triple(PhraseKind.LinkingWords, "alors que", "lorsque"),
            Triple(PhraseKind.LinkingWords, "alors que", "pendant que"),
            Triple(PhraseKind.Constructions, "avoir intérêt à + infinitif", "tu devrais / vous devriez + infinitif"),
            Triple(PhraseKind.Expressions, "c'est dommage", "tant pis"),
            Triple(PhraseKind.Expressions, "trop bien", "c'est trop bien"),
            Triple(PhraseKind.Expressions, "à la longue", "petit à petit"),
            Triple(PhraseKind.Expressions, "en faire tout un plat", "en faire tout un fromage"),
            Triple(PhraseKind.LinkingWords, "d'ailleurs", "de toute façon"),
            Triple(PhraseKind.LinkingWords, "en dernier lieu", "pour conclure"),
            Triple(PhraseKind.Constructions, "ce n'est pas la peine de + infinitif", "rien ne sert de + infinitif"),
            Triple(PhraseKind.Expressions, "se faire des cheveux blancs", "se faire du souci"),
            Triple(PhraseKind.Expressions, "bon gré mal gré", "à contrecœur"),
            Triple(PhraseKind.Expressions, "être sur son trente-et-un", "tiré à quatre épingles"),
            Triple(PhraseKind.Expressions, "c'est bon", "c'est carré"),
            Triple(PhraseKind.Constructions, "il faut que + subjonctif", "avoir à + infinitif"),
            Triple(PhraseKind.Constructions, "avoir tout pour + infinitif", "avoir de quoi + infinitif"),
            Triple(PhraseKind.Constructions, "de là à + infinitif", "(ne…) pas pour autant"),
            Triple(PhraseKind.Expressions, "mettre au monde", "donner naissance (à)"),
            Triple(PhraseKind.Expressions, "fauché comme les blés", "sans le sou"),
            Triple(PhraseKind.Expressions, "ne pas se sentir bien", "ne pas être dans son assiette"),
            Triple(PhraseKind.LinkingWords, "somme toute", "au demeurant"),
            Triple(PhraseKind.Constructions, "beaucoup de", "des tonnes de"),
        )
        for ((kind, a, b) in pairs) {
            assertTrue(PhraseDrill.clashes(item(kind, Region.France, a), item(kind, Region.France, b)), "$a and $b")
        }
        // « Prends un parapluie, ___ » takes both of these in Québec.
        for ((a, b) in listOf("il pleut des cordes" to "il mouille", "d'accord" to "c'est correct")) {
            assertTrue(PhraseDrill.clashes(item(PhraseKind.Expressions, Region.Quebec, a), item(PhraseKind.Expressions, Region.Quebec, b)), "$a and $b")
        }
        // Losing one's temper and letting one's hair down are good wrong choices for each other.
        assertFalse(PhraseDrill.clashes(item(PhraseKind.Expressions, Region.Quebec, "péter un câble"), item(PhraseKind.Expressions, Region.Quebec, "lâcher son fou")))
        // Neighbours of one phrase are not each other's: « sinon » can still be wrong for « d'ailleurs ».
        assertFalse(PhraseDrill.clashes(item(PhraseKind.LinkingWords, Region.France, "sinon"), item(PhraseKind.LinkingWords, Region.France, "d'ailleurs")))
    }

    @Test
    fun linkingWordsHaveTheRightJobs() {
        fun functions(term: String) = items(PhraseKind.LinkingWords, Region.France).first { it.term == term }.functions
        assertEquals(setOf(LinkFunction.Choice), functions("ou bien"))
        assertEquals(setOf(LinkFunction.Choice), functions("soit… soit…"))
        assertEquals(setOf(LinkFunction.Rephrasing), functions("par exemple"))
        assertEquals(setOf(LinkFunction.Consequence), functions("c'est pour ça que"))
        assertTrue(LinkFunction.Time in functions("alors que"))
        // « depuis que » is about time only; English "since" has the cause sense, which is « puisque ».
        assertEquals(setOf(LinkFunction.Time), functions("depuis que"))
        // Its own note says it gives a last reason, so "gives a cause" is right too.
        assertTrue(LinkFunction.Cause in functions("après tout"))
    }

    @Test
    fun theOtherRegionsPhrasesAreLeftOut() {
        val france = items(PhraseKind.Expressions, Region.France)
        assertTrue(france.none { it.id in setOf("c-est-poche", "se-faire-passer-un-sapin", "lache-pas", "en-masse", "qc-frette") })
        assertEquals("se faire rouler", france.single { it.id == "se-faire-rouler" }.term)
        assertEquals(listOf("c-est-dommage"), france.filter { it.term == "c'est dommage" }.map { it.id })
        val quebec = items(PhraseKind.Expressions, Region.Quebec)
        assertTrue(quebec.none { it.id in setOf("coup-de-bol", "fr-avoir-la-dalle", "etre-sous-l-eau") })
        assertTrue(quebec.map { it.id }.containsAll(listOf("se-faire-passer-un-sapin", "se-faire-rouler")), "« se faire rouler » is said in both")
        val shown = (france + quebec).filter { it.id.startsWith("qc-") || it.id.startsWith("fr-") }
        assertTrue(shown.all { item -> item.meanings.none { "in France" in it || "verlan" in it || "slang" in it } }, "notes stay out of meanings")
    }

    @Test
    fun constructionsTheMarkerMissesStillGetAGap() {
        val all = items(PhraseKind.Constructions, Region.France)
        fun gaps(id: String) = all.first { it.id == id }.examples.filter { it.hasGap }.map { it.missing }
        assertEquals(listOf("failli", "failli"), gaps("faillir"))
        assertEquals(listOf("ne bois jamais", "n'a jamais"), gaps("ne-jamais"))
        assertEquals(listOf("ne manquerai pas de", "Ne manquez pas de"), gaps("manquer-de"))
        assertEquals(listOf("n'ai pas pu m'empêcher de", "ne peut pas s'empêcher de"), gaps("ne-pas-pouvoir-s-empecher"))
        assertEquals(listOf("n'ai aucune"), gaps("ne-aucun"))
        assertEquals(emptyList(), gaps("si-imparfait-conditionnel"))
        // Across a comma, nothing would be left to read around the gap.
        assertEquals(emptyList(), gaps("plus-plus"))
        val gapped = all.count { item -> item.examples.any { it.hasGap } }
        assertTrue(gapped * 10 >= all.size * 9, "only $gapped of ${all.size} constructions have a gap")
    }

    @Test
    fun wrongChoicesOfTheSameShapeComeFirst() {
        val all = items(PhraseKind.LinkingWords, Region.France)
        val drill = PhraseDrill(all, setOf(PhraseExercise.Gap))
        val random = Random(3)
        val asked = all.filter { it.shape == PhraseShape.BeforeNoun && it.examples.any { e -> e.hasGap } }
        assertTrue(asked.size >= 5)
        for (item in asked) {
            val q = drill.question(item, PhraseExercise.Gap, random) ?: continue
            val shapes = q.choices.filter { it !in q.right }.map { c -> all.first { it.term == c }.shape }
            assertEquals(listOf(PhraseShape.BeforeNoun), shapes.distinct(), "$q")
        }
    }

    @Test
    fun aTypedGapTakesASynonymFromTheCard() {
        val item = PhraseItem("pour-peu-que", "pour peu que + subjonctif", listOf("provided"), Level.C1, others = setOf("pour autant que + subjonctif", "si jamais", "à condition que (+ subjonctif)"))
        val example = PhraseExample.at("Pour peu qu'il fasse beau, on ira à la plage.", "As long as the weather's decent, we'll go.", 0, 12)
        val drill = PhraseDrill(listOf(item), setOf(PhraseExercise.Gap), typeGaps = true)
        val q = drill.question(item.copy(examples = listOf(example)), PhraseExercise.Gap, Random(1))!!
        assertEquals("Pour peu qu'", example.missing)
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q, "pour peu qu'"))
        assertEquals(PhraseResult.AlsoRight, PhraseDrill.check(q, "pour autant qu'"))
        assertEquals(PhraseResult.AlsoRight, PhraseDrill.check(q, "à condition qu'"))
        // « a » is another word, the verb: wrong, as it is when studying.
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "a condition qu'"))
        assertEquals(PhraseResult.AlsoRight, PhraseDrill.check(q, "pour autant qu’"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "bien qu'"))
        // « si jamais » takes the indicative, so it can't replace « pour peu que » here.
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "si jamais"))
        // A conjugated phrase takes no synonym: they are listed in the infinitive.
        val marre = PhraseItem("marre", "en avoir marre (de)", listOf("to be fed up"), Level.B1, others = setOf("en avoir assez"))
        val fedUp = PhraseExample.at("J'en ai marre de ce bruit.", "I'm fed up with this noise.", 2, 13)
        val q2 = PhraseDrill(listOf(marre), setOf(PhraseExercise.Gap), typeGaps = true).question(marre.copy(examples = listOf(fedUp)), PhraseExercise.Gap, Random(1))!!
        assertEquals("en ai marre", fedUp.missing)
        assertEquals(emptySet(), q2.alsoRight)
    }

    @Test
    fun aTypedSynonymIsReadAsTheSentenceNeedsIt() {
        fun alsoRight(term: String, others: Set<String>, sentence: String, gap: String): Set<String> {
            val item = PhraseItem("x", term, listOf("x"), Level.B1, others = others)
            val start = sentence.indexOf(gap)
            val example = PhraseExample.at(sentence, "", start, start + gap.length)
            val drill = PhraseDrill(listOf(item), setOf(PhraseExercise.Gap), typeGaps = true)
            return drill.question(item.copy(examples = listOf(example)), PhraseExercise.Gap, Random(1))!!.alsoRight
        }
        // The indicative is no condition: « lorsque » takes it without saying so.
        assertEquals(setOf("lorsqu'"), alsoRight("au moment où", setOf("lorsque"), "Au moment où il est entré, on riait.", "Au moment où"))
        assertEquals(setOf("à défaut de"), alsoRight("faute de + nom / infinitif", setOf("à défaut de"), "Faute de temps, on annule.", "Faute de"))
        // The … at the end of a card only says that the sentence goes on.
        assertEquals(setOf("j'aimerais"), alsoRight("je voudrais…", setOf("j'aimerais…"), "Je voudrais un café.", "Je voudrais"))
        // « moi aussi » shares its card with « moi non plus » and says the opposite.
        assertEquals(setOf("moi itou"), alsoRight("moi aussi / moi non plus", setOf("moi aussi", "moi non plus", "moi itou"), "Tu pars ? Moi aussi.", "Moi aussi"))
        assertEquals(
            setOf("ceci dit", "malgré tout"),
            alsoRight("cela dit / ceci dit", setOf("cela dit", "ceci dit", "malgré tout"), "C'était lent. Cela dit, c'était bon.", "Cela dit"),
        )
        assertEquals(
            setOf("pour que"),
            alsoRight("afin de + infinitif / afin que + subjonctif", setOf("pour + infinitif", "pour que + subjonctif"), "Réponds afin que nous sachions.", "afin que"),
        )
        // Elided before a vowel, and right in full too.
        assertEquals(setOf("je te conseille d'"), alsoRight("tu devrais + infinitif", setOf("je te conseille de + infinitif"), "Tu devrais aller le voir.", "Tu devrais"))
        assertEquals(setOf("même s'"), alsoRight("bien que + indicatif", setOf("même si + indicatif"), "Bien qu'il pleut, on sort.", "Bien qu"))
        assertEquals(setOf("même si"), alsoRight("quand bien même", setOf("même si"), "Quand bien même on perdrait, on joue.", "Quand bien même"))
    }

    @Test
    fun aCardsNoteComesWithIt() {
        val linking = items(PhraseKind.LinkingWords, Region.France)
        assertTrue(linking.first { it.term == "au fait" }.note.orEmpty().contains("D'ailleurs"))
    }

    @Test
    fun whatItDoesShowsTheWordAtWork() {
        val item = items(PhraseKind.LinkingWords, Region.France).first { it.term == "c'est pour ça que" }
        val drill = PhraseDrill(items(PhraseKind.LinkingWords, Region.France), setOf(PhraseExercise.Function))
        val q = drill.question(item, PhraseExercise.Function, Random(1))!!
        assertTrue(q.example!!.hasGap)
    }

    @Test
    fun linkingWordsAndExpressionsTheMarkerMissesStillGetAGap() {
        fun gaps(all: List<PhraseItem>, id: String) = all.first { it.id == id }.examples.filter { it.hasGap }.map { it.missing }
        // The marker reads « bien qu' » and « quoique » as grammar words.
        val linking = items(PhraseKind.LinkingWords, Region.France)
        assertEquals(listOf("Bien qu'"), gaps(linking, "bien-que"))
        assertEquals(listOf("à moins qu'"), gaps(linking, "a-moins-que"))
        assertEquals(listOf("Quoiqu'", "Quoique"), gaps(linking, "quoique"))
        val france = items(PhraseKind.Expressions, Region.France)
        // The person of « à qqn » is a pronoun before the verb, so the gap stops at the verb.
        assertEquals(listOf("en veux", "en veux"), gaps(france, "en-vouloir-a"))
        assertEquals(listOf("t'en prends pas à"), gaps(items(PhraseKind.Constructions, Region.France), "s-en-prendre-a"))
        assertEquals(listOf("tirer les vers du nez"), gaps(france, "tirer-les-vers-du-nez"))
        // « tu / vous » is in most sentences without being the phrase.
        assertTrue(france.filter { it.term == "tu / vous" }.all { item -> item.examples.none { it.hasGap } })
        for (region in listOf(Region.France, Region.Quebec)) {
            val all = items(PhraseKind.Expressions, region)
            val gapped = all.count { item -> item.examples.any { it.hasGap } }
            assertTrue(gapped * 10 >= all.size * 9, "$region: only $gapped of ${all.size} expressions have a gap")
        }
    }

    @Test
    fun eachRegionIsAskedItsOwnPhrases() {
        val france = items(PhraseKind.Expressions, Region.France)
        val quebec = items(PhraseKind.Expressions, Region.Quebec)
        fun sentences(all: List<PhraseItem>, id: String) = all.first { it.id == id }.examples.map { it.fr to if (it.hasGap) it.missing else null }
        assertEquals(listOf("Désolée, je suis sous l'eau cette semaine." to "suis sous l'eau"), sentences(france, "etre-sous-l-eau"))
        assertEquals(listOf("Désolée, j'ai de la broue dans le toupet cette semaine." to "ai de la broue dans le toupet"), sentences(quebec, "de-la-broue-dans-le-toupet"))
        // « mon copain / ma copine » is found by either side.
        assertEquals(listOf("Je te présente ma copine, Julie." to "ma copine"), sentences(france, "tp-copain-copine"))
        val entries = (core + topics).associateBy { it.id }
        for ((region, all) in listOf(Region.France to france, Region.Quebec to quebec)) {
            for (item in all) {
                val entry = entries[item.id] ?: continue
                assertTrue(entry.region == Region.All || entry.region == region, "${item.term} is asked in $region")
                assertEquals(entry.term, item.term)
            }
        }
    }

    @Test
    fun aTypedGapLeavesOutSynonymsThatDoNotFitTheSentence() {
        val examples = (core + topics).flatMap { it.examples }.map { it.fr }.toSet()
        assertEquals(emptySet(), PhraseDrill.SYNONYM_MISFITS.keys - examples, "sentences that are no longer in the decks")
        // A misfit is compared with the synonyms as the cards write them, « sans parler de + nom », or with one half of « je t'invite / je vous invite ».
        val synonyms = listOf(Region.France, Region.Quebec).flatMap { region -> PhraseKind.entries.flatMap { items(it, region) } }
            .flatMap { item -> item.examples.map { it.fr to item.others + item.others.flatMap { other -> other.split(" / ") } } }.groupBy({ it.first }, { it.second }).mapValues { it.value.flatten().toSet() }
        val unmatched = PhraseDrill.SYNONYM_MISFITS.mapValues { (sentence, misfits) -> misfits - synonyms[sentence].orEmpty() }.filterValues { it.isNotEmpty() }
        assertEquals(emptyMap(), unmatched, "misfits that are no synonym on the sentence's card")
        fun alsoRight(kind: PhraseKind, region: Region, id: String, sentence: String): Set<String> {
            val all = items(kind, region)
            val item = all.first { it.id == id }
            val example = item.examples.first { it.fr == sentence }
            return PhraseDrill(all, setOf(PhraseExercise.Gap), typeGaps = true).question(item.copy(examples = listOf(example)), PhraseExercise.Gap, Random(1))!!.alsoRight
        }
        // « Je suis arrivé il existe deux jours » is not French.
        assertFalse("il existe" in alsoRight(PhraseKind.Constructions, Region.France, "il-y-a", "Je suis arrivé il y a deux jours."))
        assertFalse("bien que" in alsoRight(PhraseKind.LinkingWords, Region.France, "quoique", "C'était bien. Quoique… un peu long."))
        // The card writes it « à propos (de) ».
        assertEquals(setOf("à propos de"), alsoRight(PhraseKind.Constructions, Region.France, items(PhraseKind.Constructions, Region.France).first { it.term == "au sujet de" }.id, "Je vous appelle au sujet de l'appartement."))
        // A synonym with a tu and a vous form is two answers, where the sentence allows both.
        assertTrue(alsoRight(PhraseKind.Expressions, Region.France, "comment-ca-va", "Salut ! Comment ça va ?").containsAll(listOf("comment allez-vous ?", "comment vas-tu ?")))
        assertTrue("ne vous inquiétez pas" in alsoRight(PhraseKind.Expressions, Region.France, "ne-t-en-fais-pas", "Ne t'en fais pas, on va trouver une solution."))
        val sorry = alsoRight(PhraseKind.Expressions, Region.France, "je-suis-desole", "Je suis désolé, je ne voulais pas te vexer.")
        assertTrue("excuse-moi" in sorry && "excusez-moi" !in sorry)
        assertFalse("je pense que non" in alsoRight(PhraseKind.Expressions, Region.France, "je-crois-que-oui", "— La poste est ouverte ? — Je crois que oui."))
        assertEquals(setOf("en plus"), alsoRight(PhraseKind.LinkingWords, Region.France, "sans-compter-que", "On ne peut pas partir maintenant, sans compter qu'il pleut à verse."))
        assertFalse("je veux" in alsoRight(PhraseKind.Expressions, Region.France, "je-voudrais", "Je voudrais une baguette, s'il vous plaît."))
        assertEquals(setOf("plein de", "des tonnes de"), alsoRight(PhraseKind.Constructions, Region.France, "un-max-de", "T'inquiète, on a un max de temps."))
        assertEquals(emptySet(), alsoRight(PhraseKind.Expressions, Region.Quebec, "en-masse", "Inquiète-toi pas, on a du temps en masse."))
        // « Arrête de se tâter » needs « te ».
        assertEquals(emptySet(), alsoRight(PhraseKind.Expressions, Region.Quebec, "niaiser-avec-la-puck", "Arrête de niaiser avec la puck et décide-toi !"))
        assertEquals(setOf("chercher la petite bête"), alsoRight(PhraseKind.Expressions, Region.Quebec, "couper-les-cheveux-en-quatre", "Arrête de couper les cheveux en quatre, ton texte est très bon."))
        // Québec's « anyway » is not offered to France as another right answer, and still is to Québec.
        val sentence = "De toute façon, il est trop tard."
        assertEquals(setOf("de toutes façons", "en tout cas", "quoi qu'il en soit", "de toute manière"), alsoRight(PhraseKind.LinkingWords, Region.France, "de-toute-facon", sentence))
        assertTrue("anyway" in alsoRight(PhraseKind.LinkingWords, Region.Quebec, "de-toute-facon", sentence))
    }

    @Test
    fun aQuestionDoesNotQuoteThePhraseItAsksFor() {
        val all = items(PhraseKind.LinkingWords, Region.France)
        val drill = PhraseDrill(all, PhraseExercise.entries.toSet())
        val wholesale = all.first { it.term == "en gros" }
        assertTrue("(acheter, vendre …)" in wholesale.asked, wholesale.asked)
        assertTrue("(acheter, vendre en gros)" in wholesale.meaning)
        val q = drill.question(wholesale, PhraseExercise.Meaning, Random(1))!!
        assertTrue(q.choices.none { "en gros" in it })
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q, wholesale.asked))
    }

    /** Linking words of one family mostly do the same job, which once left « en effet » with a single wrong choice. */
    @Test
    fun aRoundOnAFamilyHasFourChoicesInEveryQuestion() {
        for (region in listOf(Region.France, Region.Quebec)) for (kind in PhraseKind.entries) {
            val all = items(kind, region)
            for (family in PhraseFamily.entries.filter { f -> all.any { f in it.families } }) for (level in Level.entries) {
                val drill = PhrasePool(all, setOf(level), family).drill(setOf(PhraseExercise.InFrench), typeGaps = false)
                val short = drill.round(20, Random(1)).filter { it.choices.distinct().size != PhraseDrill.CHOICES }
                assertEquals(emptyList(), short.map { it.item.term to it.choices }, "$family at $level")
            }
        }
    }

    @Test
    fun aTypedGapIsRightWithoutAnAdverbTheSentenceAdds() {
        val item = PhraseItem("valoir-le-coup", "valoir le coup", listOf("to be worth it"), Level.B1)
        val example = PhraseExample.at("Le musée vaut vraiment le coup.", "The museum is really worth it.", 9, 30)
        assertEquals("vaut vraiment le coup", example.missing)
        val q = PhraseDrill(listOf(item), setOf(PhraseExercise.Gap), typeGaps = true).question(item.copy(examples = listOf(example)), PhraseExercise.Gap, Random(1))!!
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q, "vaut vraiment le coup"))
        assertEquals(PhraseResult.Correct, PhraseDrill.check(q, "vaut le coup"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "vraiment le coup"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "vaut vraiment"))
    }

    @Test
    fun wordsThatOnlyLookLikeVerbsAreNotSortedWithThem() {
        val expressions = items(PhraseKind.Expressions, Region.France)
        for (term in listOf("bonsoir", "fier comme un paon", "genre (tic de langage)", "en chair et en os")) {
            assertEquals(PhraseShape.Other, expressions.first { it.term == term }.shape, term)
        }
        assertEquals(PhraseShape.Verb, items(PhraseKind.Constructions, Region.France).first { it.term == "bien s'entendre avec" }.shape)
        assertEquals(PhraseShape.Other, items(PhraseKind.Constructions, Region.France).first { it.term == "ne… guère" }.shape)
        val linking = items(PhraseKind.LinkingWords, Region.France)
        assertEquals(PhraseShape.Clause, linking.first { it.term == "même si" }.shape)
        assertEquals(PhraseShape.Clause, linking.first { it.term == "à l'heure où" }.shape)
        assertEquals(PhraseShape.Joiner, linking.first { it.term == "ou bien" }.shape)
        assertEquals(PhraseShape.Joiner, linking.first { it.term == "or" }.shape)
        assertEquals(PhraseShape.Adverb, linking.first { it.term == "puis" }.shape)
    }

    @Test
    fun aTypedGapTakesOeForTheLigatureAndAnyApostrophe() {
        val item = PhraseItem("oeil", "se mettre le doigt dans l'œil", listOf("to be kidding oneself"), Level.B2)
        val example = PhraseExample.at("Tu te mets le doigt dans l'œil.", "You're kidding yourself.", 6, 30)
        val q = PhraseQuestion(item, PhraseExercise.Gap, example, emptyList(), setOf(example.missing))
        assertEquals("mets le doigt dans l'œil", example.missing)
        assertEquals(PhraseResult.AccentSlip, PhraseDrill.check(q, "mets le doigt dans l'oeil", strictAccents = true))
        for (typed in listOf("mets le doigt dans l‘œil", "mets le doigt dans lʼœil", "mets le doigt dans l' œil", "mets le doigt dans l'\u0153il", "mets\u00A0le\u2009doigt dans l'œil")) {
            assertEquals(PhraseResult.Correct, PhraseDrill.check(q, typed), "for « $typed »")
        }
    }

    @Test
    fun aTypedGapThatOpensTheSentenceTakesACapitalAWithoutItsAccent() {
        val item = PhraseItem("avis", "à mon avis", listOf("in my opinion"), Level.A2)
        val example = PhraseExample.at("À mon avis, tu as raison.", "In my opinion, you're right.", 0, 10)
        val q = PhraseQuestion(item, PhraseExercise.Gap, example, emptyList(), setOf(example.missing))
        assertEquals(PhraseResult.AccentSlip, PhraseDrill.check(q, "A mon avis"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "a mon avis"))
        assertEquals(PhraseResult.Wrong, PhraseDrill.check(q, "A mon avis", strictAccents = true))
    }
}
