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

import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.near
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.gender.Strength
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GenderTrainerTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }
    private val file = GenderTrainer.parse(File(dir, "gender.json").readText())
    private val entries = DeckParser.parseIndex(File(dir, "index.json").readText())
        .flatMap { DeckParser.parse(File(dir, it.file).readText()).entries }
    private val nouns = entries
        // « chanteur » is masculine, though its card also shows « chanteuse ».
        .map { if (it.feminine.isNotEmpty() && it.gender == Gender.Both) it.copy(gender = it.genderOf(it.term)) else it }
        .filter { it.type == EntryType.Word && (it.gender == Gender.Masculine || it.gender == Gender.Feminine) }

    private val f = NounGender.Feminine
    private val m = NounGender.Masculine

    @Test
    fun endingsPointToAGender() {
        assertEquals("ion", GenderTrainer.hint(file, "information", f)?.rule?.ending)
        assertEquals("ment", GenderTrainer.hint(file, "gouvernement", m)?.rule?.ending)
        assertEquals("ion", GenderTrainer.hint(file, "station-service", f)?.rule?.ending)
        assertNull(GenderTrainer.hint(file, "table", f))
    }

    @Test
    fun compoundsGoByTheNounThatDecides() {
        assertEquals("ée", GenderTrainer.hint(file, "arrière-pensée", f)?.rule?.ending)
        assertEquals("ille", GenderTrainer.hint(file, "belle-famille", f)?.rule?.ending)
        assertEquals("ence", GenderTrainer.hint(file, "non-violence", f)?.rule?.ending)
        assertEquals("ure", GenderTrainer.hint(file, "demi-heure", f)?.rule?.ending)
        assertNull(GenderTrainer.hint(file, "sage-femme", f))
        assertNull(GenderTrainer.hint(file, "mi-temps", f))
        assertNull(GenderTrainer.hint(file, "semi-remorque", m))
        assertEquals("in", GenderTrainer.hint(file, "main-d'œuvre", f)?.rule?.ending)
        assertTrue(GenderTrainer.isVerbCompound("porte-monnaie"))
        assertNull(GenderTrainer.hint(file, "lance-pierre", m))
        assertFalse(GenderTrainer.isVerbCompound("station-service"))
        assertFalse(GenderTrainer.isVerbCompound("porte"))
    }

    /** Le or la says a verb and a noun make a masculine noun; la garde-robe is the one it calls an exception. */
    @Test
    fun verbCompoundsInTheDecksAreMasculine() {
        val feminine = nouns.filter { GenderTrainer.isVerbCompound(it.term) && it.gender == Gender.Feminine }.map { it.term }.toSet()
        assertEquals(setOf("garde-robe"), feminine)
        assertTrue(nouns.count { GenderTrainer.isVerbCompound(it.term) } >= 50)
    }

    @Test
    fun nounsSpelledLikeAnotherWordAreAskedUnlessTheyNameAPerson() {
        val variable = variableAdjectives()
        fun asked(id: String) = GenderTrainer.asks(entries.first { it.id == id }, Region.France, variable)
        // Spelled like an adjective, a verb, or an adverb, but only one gender: la rose, le dîner, le bien.
        // Le plan and le feu name a thing, though plan and feu are adjectives with a feminine too.
        for (id in listOf("lx-rose-noun", "lx-vache-noun", "lx-fin-noun", "lx-diner-noun", "lx-bien-noun", "oasis", "icone", "lx-plan-noun", "lx-feu-noun", "lx-decollete-noun")) {
            assertTrue(asked(id), "$id should be asked")
        }
        // Un ouvrier, une ouvrière; un serveur, une serveuse: no single answer. Interview and sitcom take either
        // gender. Le peu and le tout are grammar words first, and la reum is verlan.
        for (id in listOf("lx-ouvrier-noun", "lx-blond-noun", "interview", "lx-peu-noun", "lx-tout-noun", "fr-reum", "lx-serveur-noun", "lx-temoin-noun",
            "lx-sitcom-noun")) {
            assertFalse(asked(id), "$id should not be asked")
        }
    }

    /** Every rule but -eur, whose note says what the meaning decides, holds on the nouns Le or la actually asks. */
    @Test
    fun rulesHoldOnTheAskedNouns() {
        val variable = variableAdjectives()
        for (region in listOf(Region.France, Region.Quebec)) {
            // A noun counts once, not again in each noun of several words it starts: la crème, la crème solaire.
            val nouns = entries.filter { !it.unlisted && GenderTrainer.asks(it, region, variable) }.distinctBy { it.term.substringBefore(' ') to it.gender }
            val byRule = nouns.mapNotNull { e ->
                val g = if (e.gender == Gender.Masculine) m else f
                GenderTrainer.hint(file, e.term, g)?.let { it.rule.ending to it.follows }
            }.groupBy({ it.first }, { it.second })
            for (rule in file.endings.filter { it.ending != "eur" }) {
                val follows = byRule[rule.ending].orEmpty()
                val share = follows.count { it }.toDouble() / follows.size
                val floor = if (rule.strength == Strength.Always) 0.97 else 0.85
                assertTrue(share >= floor, "$region: -${rule.ending} holds for ${"%.2f".format(share)} of ${follows.size} nouns, below $floor")
            }
        }
    }

    private fun variableAdjectives() = entries.filter { it.type == EntryType.Word && it.gender == null && it.feminine.isNotEmpty() }.map { it.term }.toSet()

    @Test
    fun exceptionsAreMarked() {
        val peau = GenderTrainer.hint(file, "peau", f)
        assertEquals("eau", peau?.rule?.ending)
        assertFalse(peau!!.follows)
        assertTrue(GenderTrainer.hint(file, "bateau", m)!!.follows)
    }

    /** Le or la shows an ending a day, and a rule for a handful of words isn't worth one. */
    @Test
    fun theEndingOfTheDayIsOneManyNounsHave() {
        val nouns = entries.filter { it.type == EntryType.Word && it.gender != null }.map { it.term }
        val count = nouns.groupingBy { noun -> file.byLength.firstOrNull { noun.endsWith(it.ending) }?.ending }.eachCount()
        val rare = GenderTrainer.COMMON_ENDINGS.filter { (count[it] ?: 0) < 50 }
        assertEquals(emptyList(), rare, "too few nouns have these endings")
    }

    private val levels: Map<Pair<String, NounGender>, Level> = nouns.reversed().associate { (it.term to if (it.gender == Gender.Masculine) m else f) to it.level }

    /** What Le or la shows on the days of a year, as someone at [level] sees it. */
    private fun year(level: Level, advanced: Boolean = level >= Level.C1) =
        (20_000L until 20_365L).mapNotNull { GenderTrainer.endingOfTheDay(file.withExceptions(advanced), it, level, levels) }

    @Test
    fun theEndingOfTheDaySuitsTheLevel() {
        for (level in Level.entries) {
            val days = year(level)
            assertEquals(365, days.size, "$level")
            assertTrue(days.map { it.rule.ending }.toSet().size >= 7, "$level repeats an ending within a week")
            for (day in days) {
                assertTrue(day.rule.ending in GenderTrainer.COMMON_ENDINGS)
                assertTrue(day.rule.exceptions.size in (if (level >= Level.B1) 2..6 else 1..6), "$level: ${day.rule}")
                for (x in day.rule.exceptions) assertTrue(levels[x.term to x.gender] in level.near, "$level: ${x.term}")
            }
        }
        val b2 = year(Level.B2).map { it.rule.ending }.toSet()
        // -elle and -ette look feminine and are, and one exception doesn't change that.
        assertTrue(listOf("elle", "ette", "ence", "ment", "eau").none { it in b2 }, "$b2")
        assertTrue(b2.containsAll(listOf("eur", "té", "age", "on")), "$b2")
        assertTrue(year(Level.A1).map { it.rule.ending }.toSet().containsAll(listOf("ion", "age", "eau")))
    }

    /** La famille and la ville say nothing new about -ille at B2, so the examples come from near the level as well. */
    @Test
    fun theExamplesOfTheEndingSuitTheLevel() {
        val adjectives = entries.filter { it.type == EntryType.Word && it.feminine.isNotEmpty() }.mapTo(HashSet()) { it.term }
        for (region in listOf(Region.France, Region.Quebec)) for (level in Level.entries) {
            val advanced = level >= Level.C1
            val shown = file.withExceptions(advanced)
            val follow = nouns.filter { GenderTrainer.asks(it, region, adjectives) && (advanced || it.level < Level.C1) }
                .sortedWith(compareBy({ it.rank ?: 999_999 }, { it.term }))
                .map { GenderQuestion(it.id, it.term, if (it.gender == Gender.Masculine) m else f, "", level = it.level) }
                .groupBy { q -> GenderTrainer.hint(shown, q.term, q.gender)?.takeIf { it.follows }?.rule?.ending.orEmpty() }
            val days = (20_000L until 20_365L).mapNotNull { GenderTrainer.endingOfTheDay(shown, it, level, levels, follow) }
            for (day in days) {
                val lesson = file.endings.first { it.ending == day.rule.ending }.examples
                assertEquals(3, day.rule.examples.distinct().size, "$level: ${day.rule}")
                if (level < Level.B1) {
                    assertEquals(lesson, day.rule.examples)
                } else {
                    val near = follow[day.rule.ending].orEmpty().filter { it.level in level.near }.map { it.term }.toSet()
                    assertTrue(day.rule.examples.all { it in near || (near.size < 3 && it in lesson) }, "$level: ${day.rule}")
                }
                for (word in day.rule.examples) assertEquals(day.rule.gender, GenderTrainer.hint(shown, word, day.rule.gender)?.takeIf { it.follows }?.rule?.gender)
            }
            if (level >= Level.B1) assertTrue(days.filter { it.rule.ending == "ion" }.map { it.rule.examples }.toSet().size > 1, "$level always has the same examples")
        }
    }

    @Test
    fun anEndingWithManyExceptionsShowsThemInTurn() {
        val days = year(Level.B2).filter { it.rule.ending == "eur" }
        val eur = file.endings.first { it.ending == "eur" }
        assertTrue(days.none { it.all })
        assertEquals(eur.exceptions.filter { levels[it.term to it.gender] in Level.B2.near }.toSet(), days.flatMap { it.rule.exceptions }.toSet())
        assertTrue(year(Level.B1).any { it.all })
    }

    /** A C2 learner who turned off the C1 and C2 exceptions still gets another ending each day of a week. */
    @Test
    fun withoutTheRarerExceptionsEasierOnesFillTheWeek() {
        val days = year(Level.C2, advanced = false)
        assertTrue(days.map { it.rule.ending }.toSet().size >= 7)
        assertTrue(days.flatMap { it.rule.exceptions }.none { it.advanced })
        assertNull(GenderTrainer.endingOfTheDay(file, 1, Level.B2, emptyMap()))
    }

    @Test
    fun endingsOnlyStartsWithThoseThatMislead() {
        for (level in Level.entries) {
            val order = GenderTrainer.inOrder(file, level, levels, Random(3))
            assertEquals(file.endings.map { it.ending }.toSet(), order.map { it.ending }.toSet())
            assertEquals(file.endings.size, order.size)
        }
        val b2 = GenderTrainer.inOrder(file, Level.B2, levels, Random(3)).map { it.ending }
        val misleading = year(Level.B2).map { it.rule.ending }.toSet()
        assertEquals(misleading, b2.take(misleading.size).toSet())
        assertTrue(b2.indexOf("elle") < b2.indexOf("esse"), "$b2")
        assertEquals(GenderTrainer.COMMON_ENDINGS.toSet(), GenderTrainer.inOrder(file, Level.A1, levels, Random(3)).take(GenderTrainer.COMMON_ENDINGS.size).map { it.ending }.toSet())
    }

    @Test
    fun articlesStayAudible() {
        assertEquals("la table", GenderTrainer.withArticle("table", f))
        assertEquals("le livre", GenderTrainer.withArticle("livre", m))
        assertEquals("un arbre", GenderTrainer.withArticle("arbre", m))
        assertEquals("une heure", GenderTrainer.withArticle("heure", f))
        // y doesn't take l': le yaourt, not l'yaourt.
        assertEquals("le yaourt", GenderTrainer.withArticle("yaourt", m))
        assertEquals("un œuf", GenderTrainer.withArticle("œuf", m))
    }

    /** The strengths promised in the lesson must hold on the words the app actually ships. */
    @Test
    fun rulesHoldOnTheBundledNouns() {
        // A noun counts once, not again in each noun of several words it starts: la crème, la crème sure.
        val byRule = nouns.distinctBy { it.term.substringBefore(' ') to it.gender }.mapNotNull { e ->
            val g = if (e.gender == Gender.Masculine) m else f
            GenderTrainer.hint(file, e.term, g)?.let { it.rule.ending to it.follows }
        }.groupBy({ it.first }, { it.second })
        for (rule in file.endings) {
            val follows = byRule[rule.ending].orEmpty()
            assertTrue(follows.size >= 5, "-${rule.ending} matches only ${follows.size} bundled nouns")
            val share = follows.count { it }.toDouble() / follows.size
            val floor = if (rule.strength == Strength.Always) 0.97 else 0.85
            assertTrue(share >= floor, "-${rule.ending} holds for ${"%.2f".format(share)} of ${follows.size} nouns, below $floor")
        }
    }

    @Test
    fun lessonContentIsConsistent() {
        val deckGender = nouns.associate { it.term to (if (it.gender == Gender.Masculine) m else f) }
        for (rule in file.endings) {
            for (example in rule.examples) {
                val hint = GenderTrainer.hint(file, example, rule.gender)
                assertEquals(rule.ending, hint?.rule?.ending, "$example is listed under -${rule.ending}")
                deckGender[example]?.let { assertEquals(rule.gender, it, "$example has another gender in the deck") }
            }
            for (x in rule.exceptions) {
                assertTrue(x.gender != rule.gender, "${x.term} is listed as an exception to -${rule.ending} but follows it")
                assertEquals(rule.ending, GenderTrainer.hint(file, x.term, x.gender)?.rule?.ending, "${x.term} is filed under the wrong ending")
                deckGender[x.term]?.let { assertEquals(x.gender, it, "${x.term} has another gender in the deck") }
                assertTrue(x.en.isNotBlank() && x.fr.isNotBlank(), "${x.term} needs both meanings")
            }
        }
        assertTrue(file.doubles.size >= 8)
    }

    @Test
    fun theEurRuleSaysWhatTheMeaningDecides() {
        // Counting alone misleads here: up to B1 the feminine nouns in -eur are nearly as many as the masculine.
        val eur = file.endings.first { it.ending == "eur" }
        val note = eur.note ?: error("-eur has no note")
        val deckGender = nouns.associate { it.term to (if (it.gender == Gender.Masculine) m else f) }
        for (text in listOf(note.en, note.fr)) {
            for ((article, term) in Regex("""\b(le|la) (\p{L}+eur)\b""").findAll(text).map { it.groupValues[1] to it.groupValues[2] }) {
                assertEquals(if (article == "le") m else f, deckGender.getValue(term), "$article $term in the note")
            }
            assertTrue("l’honneur" in text)
        }
        assertEquals(m, deckGender["honneur"])
        // la hauteur and the like are listed under -teur, which takes them first.
        val listed = (eur.exceptions + file.endings.first { it.ending == "teur" }.exceptions).map { it.term }
        val missing = nouns.filter { it.term.endsWith("eur") && it.gender == Gender.Feminine && it.level <= Level.B1 && ' ' !in it.term && !it.unlisted && !Articles.takesDefinite(it) }
            .map { it.term }.distinct() - listed.toSet()
        assertEquals(emptyList(), missing, "everyday feminine nouns in -eur that the lesson doesn't list")
    }

    @Test
    fun frenchCluesDoNotGiveTheGenderAway() {
        // The clue shows before the learner picks le or la, so it can't start with an article or
        // point at the word with « elle ».
        val giveaway = Regex("^(un|une|le|la|les|l['’])\\b|\\belles?\\b", RegexOption.IGNORE_CASE)
        val clues = file.endings.flatMap { rule -> rule.exceptions.map { it.term to it.fr } } +
            file.doubles.flatMap { listOf(it.term to it.masculine.fr, it.term to it.feminine.fr) }
        for ((term, clue) in clues) {
            assertFalse(giveaway.containsMatchIn(clue), "$term: the clue « $clue » hints at the gender")
        }
    }

    /** Exceptions at C1 and C2 carry their level, so a beginner's lesson and rounds leave them out. */
    @Test
    fun advancedExceptionsCarryTheirLevel() {
        val levels = nouns.groupBy { it.term }.mapValues { (_, cards) -> cards.minOf { it.level } }
        for (x in file.endings.flatMap { it.exceptions }) {
            val level = levels[x.term] ?: continue
            if (level >= Level.C1) assertEquals(level, x.level, "${x.term} is $level in the deck")
            else assertNull(x.level, "${x.term} is $level in the deck, so it is a common exception")
        }
        fun exceptions(advanced: Boolean) = GenderTrainer.specials(file.withExceptions(advanced), english = true)
            .filter { it.kind == GenderQuestion.Kind.Exception }.map { it.term }
        assertTrue("trampoline" in exceptions(advanced = true))
        assertFalse("trampoline" in exceptions(advanced = false))
        assertTrue("plage" in exceptions(advanced = false))
    }

    @Test
    fun aRoundMixesExceptionsDoublesAndMissedWords() {
        val pool = (1..500).map { GenderQuestion("w$it", "mot$it", if (it % 2 == 0) m else f, "word $it") }
        val missed = setOf("w400", "w401", "w402")
        val round = GenderTrainer.round(file, pool, missed, 20, Random(1))
        assertEquals(20, round.size)
        assertEquals(20, round.map { it.id }.toSet().size)
        assertTrue(missed.all { id -> round.any { it.id == id } })
        assertEquals(4, round.count { it.kind == GenderQuestion.Kind.Exception })
        assertEquals(2, round.count { it.kind == GenderQuestion.Kind.Double })
        assertTrue(GenderTrainer.round(file, emptyList(), emptySet(), 20, Random(1)).size in 1..20)
    }

    @Test
    fun aRoundAsksAWordThatIsAnExceptionAndADoubleOnlyAsOne() {
        repeat(300) { seed ->
            val round = GenderTrainer.round(file, emptyList(), emptySet(), 20, Random(seed))
            val exceptions = round.filter { it.kind == GenderQuestion.Kind.Exception }.map { it.term }.toSet()
            assertTrue(round.none { it.kind == GenderQuestion.Kind.Double && it.term in exceptions }, "seed $seed")
        }
    }

    @Test
    fun aRoundAsksOneSideOfAWordThatChangesMeaning() {
        val bothMissed = file.doubles.take(1).flatMap { listOf("d:${it.term}:m", "d:${it.term}:f") }.toSet()
        for (missed in listOf(emptySet(), bothMissed)) repeat(300) { seed ->
            val doubles = GenderTrainer.round(file, emptyList(), missed, 20, Random(seed)).filter { it.kind == GenderQuestion.Kind.Double }
            assertEquals(2, doubles.map { it.term }.distinct().size, "seed $seed: ${doubles.map { it.id }}")
            if (missed.isNotEmpty()) assertTrue(doubles.any { it.id in missed }, "seed $seed")
        }
    }

    @Test
    fun theMeaningAskedWithDoesNotSayTheGender() {
        fun asked(term: String, meaning: String, kind: GenderQuestion.Kind = GenderQuestion.Kind.Word) = GenderQuestion("x", term, m, meaning, kind).asked
        assertEquals("good", asked("bien", "(le bien) good"))
        assertEquals("ingot, bar", asked("lingot", "ingot, bar (un lingot d'or: a gold bar)"))
        assertEquals("after-effects, lasting damage", asked("séquelle", "(les séquelles) after-effects, lasting damage"))
        assertEquals("belt (of a machine)", asked("courroie", "belt (of a machine: courroie de transmission)"))
        assertEquals("the self, the ego", asked("moi", "the self, the ego (le moi)"))
        assertEquals("waste, rubbish (UK), garbage (US), refuse", asked("déchet", "(les déchets) waste, rubbish (UK), garbage (US), refuse"))
        assertEquals("(Québec) day care", asked("garderie", "(Québec) day care"))
        // An exception's meaning can be in French, and a double's has to tell the two apart.
        assertEquals("rivage (de la mer)", asked("plage", "rivage (de la mer)", GenderQuestion.Kind.Exception))
        assertEquals("sail (la voile)", asked("voile", "sail (la voile)", GenderQuestion.Kind.Double))
    }

    @Test
    fun aLevelWidensTheRoundBeyondTheMostFrequentWords() {
        val pool = (1..3000).map { GenderQuestion("w$it", "mot$it", m, "word $it", level = if (it <= 2000) Level.B1 else Level.C2) }
        fun index(q: GenderQuestion) = q.id.removePrefix("w").toIntOrNull()
        val narrow = GenderTrainer.round(file, pool, emptySet(), 20, Random(2)).mapNotNull(::index)
        assertTrue(narrow.all { it <= 200 }, "without a level, only the most frequent words: $narrow")
        val wide = GenderTrainer.round(file, pool, emptySet(), 20, Random(2), level = Level.A2).mapNotNull(::index)
        assertTrue(wide.any { it > 200 }, "with a level, less common words too: $wide")
        assertTrue(wide.all { it <= 2000 }, "but none above the next level: $wide")
    }

    @Test
    fun fromB1ARoundAsksFewEasyNouns() {
        val pool = nouns.map { GenderQuestion(it.id, it.term, if (it.gender == Gender.Masculine) m else f, "", level = it.level) }
        for (level in Level.entries) repeat(20) { seed ->
            val round = GenderTrainer.round(file.withExceptions(level >= Level.C1), pool.filter { it.level <= level }, emptySet(), 20, Random(seed), level = level, levels = levels)
            assertEquals(20, round.size, "$level")
            val reach = (if (level >= Level.B1) level.near.min() else Level.A1)..Level.entries[minOf(level.ordinal + 1, 5)]
            val words = round.filter { it.kind == GenderQuestion.Kind.Word }
            if (level >= Level.B1) assertTrue(words.count { it.level !in reach } <= 4, "$level: $words")
            val exceptions = round.filter { it.kind == GenderQuestion.Kind.Exception }
            assertEquals(4, exceptions.size)
            assertTrue(exceptions.count { levels.getValue(it.term to it.gender) !in reach } <= 1, "$level: $exceptions")
        }
    }

    @Test
    fun aMissedEasyNounComesBackAtAnyLevel() {
        val pool = nouns.map { GenderQuestion(it.id, it.term, if (it.gender == Gender.Masculine) m else f, "", level = it.level) }
        val easy = pool.first { it.level == Level.A1 && GenderTrainer.hint(file, it.term, it.gender)?.follows == true }.id
        val round = GenderTrainer.round(file, pool, setOf(easy, "x:main"), 20, Random(5), level = Level.C1, levels = levels).map { it.id }
        assertTrue(easy in round && "x:main" in round, "$round")
    }
}
