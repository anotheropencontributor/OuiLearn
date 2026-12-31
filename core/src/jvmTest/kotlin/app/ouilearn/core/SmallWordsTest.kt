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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.near
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.SmallWords
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.smallwords.WordGroup
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SmallWordsTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }
    private val file = SmallWords.parse(File(dir, "small_words.json").readText())
    private val words = SmallWords(file, PlaceTrainer.parse(File(dir, "places.json").readText()).places)
    private val written = WordGroup.entries.filterNot { it.countries }

    private fun all(group: WordGroup) = words.pool(WordChoice(group), Level.C2)
    private fun levelOf(question: SmallWordQuestion) = when (question) {
        is SmallWordQuestion.OfCountry -> question.place.place.level
        is SmallWordQuestion.OfSentence -> question.row.level
        is SmallWordQuestion.ToOrder -> question.row.level
    }
    private fun gaps() = written.flatMap(::all).filterIsInstance<SmallWordQuestion.Gap>()
    private fun gap(sentence: String) = gaps().first { it.text == sentence }

    @Test
    fun everyGroupHasEnoughForTwoRoundsAtItsLevel() {
        assertEquals(file.questions.map { it.group }.toSet(), written.map { it.id }.toSet())
        for (group in written) assertTrue(words.pool(WordChoice(group), group.level).size >= 20, "${group.id}: ${words.pool(WordChoice(group), group.level).size}")
    }

    @Test
    fun everyQuestionCanBeAnsweredAndExplained() {
        for (group in written) for (question in all(group)) {
            val row = file.questions.first { it.fr == (question as? SmallWordQuestion.Gap)?.text || it.fr == question.sentence }
            val reason = assertNotNull(words.reason(row), row.fr)
            assertFalse('{' in reason.en + reason.fr, row.fr)
            when (question) {
                is SmallWordQuestion.Gap -> {
                    assertTrue(question.answer in question.choices, question.text)
                    assertTrue(question.choices.count(question::accepts) < question.choices.size, question.text)
                    assertFalse(Lessons.GAP in question.sentence || "  " in question.sentence, question.sentence)
                }
                is SmallWordQuestion.ToOrder -> {
                    val tiles = Lessons.tiles(question.exercise)
                    assertTrue(Lessons.checkTiles(question.exercise, tiles), question.sentence)
                    assertEquals(question.sentence.replace(Regex("\\s*[?!.…]+$"), ""), Lessons.joined(question.exercise, tiles))
                    assertFalse(question.row.extra in tiles, question.sentence)
                    assertTrue(tiles.all { it == it.lowercase() }, question.sentence)
                }
            }
        }
    }

    @Test
    fun everyHyphenIsATile() {
        fun tiles(sentence: String) = all(WordGroup.Order).filterIsInstance<SmallWordQuestion.ToOrder>().first { it.sentence == sentence }.exercise.let { Lessons.tiles(it) to it.extra }
        assertEquals(listOf("donne", "-", "le", "-", "moi", "tout", "de", "suite") to listOf("me"), tiles("Donne-le-moi tout de suite."))
        assertEquals(listOf("va", "-", "t'", "en", "tout", "de", "suite") to listOf("toi"), tiles("Va-t'en tout de suite !"))
        assertEquals(listOf("réponds", "-", "leur", "aujourd'hui") to listOf("les"), tiles("Réponds-leur aujourd'hui."))
        // One too many, for a command that has none.
        assertEquals(listOf("ne", "me", "le", "donne", "pas") to listOf("moi", "-"), tiles("Ne me le donne pas."))
    }

    /** « Demain, je vais lui parler » is as good as « Je vais lui parler demain ». */
    @Test
    fun anotherRightOrderCounts() {
        val orders = all(WordGroup.Order).filterIsInstance<SmallWordQuestion.ToOrder>()
        fun order(sentence: String) = orders.first { it.sentence == sentence }.exercise
        assertTrue(Lessons.checkTiles(order("Je vais lui parler demain."), listOf("demain", "je", "vais", "lui", "parler")))
        assertFalse(Lessons.checkTiles(order("Je vais lui parler demain."), listOf("demain", "je", "lui", "vais", "parler")))
        for (question in orders) for (other in question.row.also) {
            assertEquals(Lessons.tiles(question.exercise).sorted(), Lessons.tiles(question.exercise.copy(answer = other)).sorted(), other)
        }
        assertTrue(orders.count { it.row.also.isNotEmpty() } > 30)
        for (question in orders) repeat(50) { seed ->
            val shown = Lessons.shuffledTiles(question.exercise, Random(seed)).take(Lessons.tiles(question.exercise).size)
            assertFalse(Lessons.checkTiles(question.exercise, shown), question.sentence)
        }
    }

    @Test
    fun aWrongWordSaysWhatItIsFor() {
        fun about(sentence: String, word: String) = words.aboutPicked(gap(sentence), word)?.en
        assertEquals("« Lui » stands for « à » and one person: « parler à Paul », « je lui parle ».", about("Où est mon sac ? Je ne ___ trouve pas.", "lui"))
        assertTrue("« regarder » has nothing" in about("Ce film est super. Je ___ regarde souvent.", "lui").orEmpty())
        // Dans is about time in one of these and about places in the other.
        assertTrue("two hours" !in about("Elle habite ___ ville.", "dans").orEmpty() && "happen" in about("On va à Lyon ___ deux heures.", "dans").orEmpty())
        // An elided word has the note of the whole one.
        assertTrue(gaps().first { it.group == WordGroup.MeTeSe && "t'" in it.choices && it.answer == "s'" }.let { words.aboutPicked(it, "t'") }?.en.orEmpty().startsWith("« Te » is for « tu »"))
        val places = PlaceTrainer.parse(File(dir, "places.json").readText()).places
        for (going in listOf(true, false)) for (question in PlaceTrainer.round(places, Level.C2, going, 200, Random(1)).map(SmallWordQuestion::OfCountry)) {
            for (word in question.choices.filterNot(question::accepts)) assertNotNull(words.aboutPicked(question, word), "${question.text} $word")
        }
    }

    /** The note for the sentence comes before the one for what it is about, for its reason, for its answer, and for any question. */
    @Test
    fun theMostExactNoteIsShown() {
        fun about(sentence: String, word: String) = words.aboutPicked(gap(sentence), word)?.en.orEmpty()
        assertTrue("some salt is missing" in about("Cette sauce manque ___ sel.", "du"))
        assertTrue("for one you both know" in about("L'équipe manque ___ moyens.", "du"))
        assertTrue("remind" in about("Ton frère a téléphoné. Tu ___ rappelles ?", "lui"))
        assertTrue("« offrir quelque chose à quelqu'un »" in about("C'est l'anniversaire de Paul. Je ___ offre un livre.", "l'"))
        assertTrue("« En dix minutes »" in about("Mon avion part ___ dix minutes.", "en"))
        // What the reason says already isn't said twice, and a word that is right has nothing wrong with it.
        assertNull(words.aboutPicked(gap("On n'a pas fermé ___ hangar à clé."), "cet"))
        assertNull(words.aboutPicked(gap("Elle fait ___ tous les jours."), "cela"))
        val told = ArrayList<String>()
        for (question in gaps().filterIsInstance<SmallWordQuestion.OfSentence>()) for (word in question.choices.filterNot(question::accepts)) {
            val note = words.aboutPicked(question, word) ?: run { told += word; null } ?: continue
            assertTrue(listOf(note.en, note.fr).none { '{' in it || "«  »" in it || it.isBlank() }, "${question.text} $word: $note")
        }
        assertTrue(told.size < 10, "$told")
    }

    /** « Qui » alone isn't one of the choices, but it is wrong there, and the learner is told what it is for. */
    @Test
    fun aWordOutsideTheChoicesHasANoteToo() {
        val glitters = gap("Tout ___ brille n'est pas or.")
        assertEquals(DrillResult.Wrong, words.check(glitters, " Qui "))
        assertTrue(words.aboutTyped(glitters, " Qui ")!!.en.startsWith("Alone, « qui » stands for the noun just before it"))
        assertEquals(words.aboutTyped(glitters, "qui"), words.aboutAnswer(glitters, "qui"))
        assertTrue(words.aboutTyped(glitters, "Qu’est-ce que")!!.en.startsWith("« Qu'est-ce que » is for a direct question"))
        assertNull(words.aboutTyped(glitters, "bonjour"))
        assertNull(words.check(glitters, "bonjour"))
        // The note must not give the answer away.
        for (question in gaps().filter { it.group == WordGroup.CeQui }) for (typed in listOf("qui", "que", "dont", "quoi")) {
            assertFalse(Regex("\\b${question.answer}\\b") in words.aboutTyped(question, typed)!!.en, "${question.text} $typed")
        }
    }

    /** « Je mange le pain » is good French too, so nobody loses the point for it. */
    @Test
    fun aTypedWordThatCouldBeRightIsNotCounted() {
        assertNull(words.check(gap("Je mange ___ pain le matin."), "le"))
        assertNull(words.check(gap("Je n'ai pas ___ télé."), "La"))
        assertNull(words.check(gap("Voilà ___ me gêne."), "qui"))
        assertNull(words.check(gap("De ces trois hôtels, ___ est le moins cher ?"), "quel"))
        assertEquals(DrillResult.Wrong, words.check(gap("Je mange ___ pain le matin."), "la"))
        val open = gaps().filterIsInstance<SmallWordQuestion.OfSentence>().filter { it.row.open.isNotEmpty() }
        assertTrue(open.size > 150, "${open.size}")
        for (question in open) for (word in question.row.open) {
            assertTrue(word !in question.choices && words.aboutTyped(question, word) != null, "${question.text} $word")
            assertNull(words.check(question, word), "${question.text} $word")
        }
    }

    /** « Qu' » before a consonant is « que » without its e, so it is as wrong as that, and has its note. */
    @Test
    fun aWordWithoutItsVowelIsTheSameWord() {
        val subject = gap("C'est un ami ___ habite à Lyon.") as SmallWordQuestion.OfSentence
        val whole = subject.copy(row = subject.row.copy(choices = listOf("qui", "que", "dont", "où")))
        assertEquals("que", whole.choice("qu’"))
        assertEquals(DrillResult.Wrong, words.check(whole, "qu'"))
        assertEquals(words.aboutAnswer(whole, "que"), words.aboutAnswer(whole, "qu'"))
        assertEquals(DrillResult.Wrong, words.check(gap("Tout ___ brille n'est pas or."), "qu'"))
        // « L' » is « la » where that is the answer.
        val la = gaps().first { it.group == WordGroup.LeLui && it.answer == "la" && "le" in it.choices }
        assertEquals("la", la.choice("l'"))
        assertEquals(DrillResult.Wrong, words.check(la, "l'"))
    }

    /** A note on a typed word fits its sentence: « la » would lose its a, and « les conseiller » is right with nothing after it. */
    @Test
    fun aTypedOrPickedWordHasTheNoteOfItsSentence() {
        fun typed(sentence: String, word: String) = words.aboutTyped(gap(sentence), word)?.en.orEmpty()
        assertTrue("loses its a" in typed("J'adore ce livre. Je ___ ai lu deux fois.", "la"))
        assertTrue("loses its a" in typed("Ton père a besoin de toi. Va ___ aider.", "la"))
        assertTrue("which ones" in typed("Tu connais les conditions ? Non, ___ sont-elles ?", "lesquelles"))
        assertTrue("with nothing after it" in words.aboutPicked(gap("Mes parents détestent l'avion. Je ___ conseille le train."), "les")?.en.orEmpty())
        assertTrue("never follows a preposition" in typed("Il y a deux bus. Vous prenez ___ ?", "dont"))
        assertTrue("« penser à »" in typed("C'est un détail ___ je n'ai pas pensé.", "dont"))
        assertTrue("one too many" in typed("L'amie avec ___ je voyage est drôle.", "à qui"))
    }

    /** « Ou » and « a » are words too, so the note says which one was typed. « Le » for « l' » has the reason alone. */
    @Test
    fun aWordWithoutItsAccentHasANote() {
        fun about(question: SmallWordQuestion.Gap, typed: String) = words.aboutAnswer(question, typed)?.en
        val where = gaps().first { it.answer == "où" }
        assertTrue(about(where, " Ou ").orEmpty().startsWith("« Ou » is “or”"))
        assertNull(about(where, "où"))
        assertEquals(words.aboutPicked(where, "que")?.en, about(where, "que"))
        assertTrue(about(gaps().first { it.group == WordGroup.DansEn && it.answer == "à" }, "a").orEmpty().startsWith("« A » is a form of « avoir »"))
        assertNull(about(gaps().first { it.answer == "l'" }, "le"))
        // Only where the accent is what was missing: « à » and « où » aren't suggested where they would be wrong.
        assertNull(words.aboutTyped(gap("Mon avion part ___ dix minutes."), "a"))
        assertNull(words.aboutTyped(gap("C'est un ami ___ habite à Lyon."), "ou"))
    }

    /** « En tous cas » is right, and the learner reads that the other is more usual. */
    @Test
    fun aRarerSpellingIsRightAndSaidToBe() {
        val question = gap("En ___ cas, je t'appelle demain.") as SmallWordQuestion.OfSentence
        assertTrue(question.accepts("tous"))
        assertTrue("less usual" in words.reason(question.row)!!.en)
    }

    /** A learner who built « Allez-y » is told how it differs from « Allez-vous-en ». */
    @Test
    fun aWrongTileSaysWhatItWouldMean() {
        val orders = all(WordGroup.Order).filterIsInstance<SmallWordQuestion.ToOrder>()
        fun about(sentence: String) = words.aboutExtra(orders.first { it.sentence == sentence })?.en
        assertTrue(about("Allez-vous-en avant la nuit.").orEmpty().startsWith("With « y », it's « Allez-y », without « vous »"))
        // The sentence's own note, that of its reason, and that of the word.
        assertTrue("get used" in about("Ne vous en faites pas.").orEmpty())
        assertTrue(about("Je te le donne.").orEmpty().startsWith("« Lui » is for him or her"))
        assertTrue(about("Je n'en veux plus.").orEmpty().startsWith("« Y » stands for a place"))
        // « Va » for « vas » is what the reason is about.
        assertEquals(null, about("Vas-y tout de suite."))
    }

    /** « Donne le moi » has the letters of « Donne-le-moi », but it isn't the accents that are wrong. */
    @Test
    fun aSentenceWithTilesMissingIsWrong() {
        val exercise = all(WordGroup.Order).filterIsInstance<SmallWordQuestion.ToOrder>().first { it.sentence == "Donne-le-moi tout de suite." }.exercise
        val tiles = Lessons.tiles(exercise)
        for (short in listOf(tiles.take(1), tiles.dropLast(1), tiles - "-", tiles.filter { it != "-" })) {
            assertFalse(Lessons.checkTiles(exercise, short), "$short")
            assertFalse(Lessons.accentsOnly(exercise, Lessons.joined(exercise, short)), "$short")
        }
    }

    @Test
    fun theKeysTypeEveryAnswer() = assertEquals(listOf("à", "ç", "ù"), words.accents)

    @Test
    fun aSentenceIsPutTogetherWithItsWord() {
        assertEquals("Je veux dormir.", SmallWordQuestion.OfSentence(WordGroup.ADe, file.questions[0].copy(fr = "Je veux ___ dormir."), SmallWordQuestion.NO_WORD).sentence)
        assertTrue(gaps().filter { it.answer.endsWith("'") }.all { "${it.answer} " !in it.sentence })
        assertTrue(words.round(listOf(WordChoice(WordGroup.CountriesFrom)), Level.B2, 10, Random(1)).none { "’ " in it.sentence })
    }

    @Test
    fun aRoundIsSpreadOverItsGroups() {
        val choices = listOf(WordGroup.YEn, WordGroup.CeCet, WordGroup.CountriesIn).map(::WordChoice)
        repeat(100) { seed ->
            val round = words.round(choices, Level.A2, 10, Random(seed))
            assertEquals(10, round.map { it.key }.toSet().size)
            assertTrue(round.groupingBy { it.group }.eachCount().values.all { it in 3..4 }, "$round")
        }
        val everything = words.round(WordGroup.entries.map(::WordChoice), Level.C1, 10, Random(1))
        assertEquals(10, everything.map { it.group }.toSet().size)
        assertEquals(emptyList(), words.round(emptyList(), Level.B1, 10, Random(1)))
    }

    @Test
    fun everyAnswerOfAGroupGetsItsTurn() {
        repeat(50) { seed ->
            for (group in written - WordGroup.Order) {
                val round = words.round(listOf(WordChoice(group)), Level.C2, 10, Random(seed)).filterIsInstance<SmallWordQuestion.Gap>()
                val answers = all(group).filterIsInstance<SmallWordQuestion.Gap>().map { SmallWords.whole(it.answer) }.toSet()
                assertEquals(10, round.size)
                assertTrue(round.map { SmallWords.whole(it.answer) }.toSet().size >= minOf(answers.size, 10) - 1, "${group.id} ${round.map { it.sentence }}")
            }
        }
    }

    @Test
    fun theNextRoundAsksOtherQuestions() {
        for (group in WordGroup.entries) {
            val first = words.round(listOf(WordChoice(group)), Level.C2, 10, Random(1)).map { it.key }
            val next = words.round(listOf(WordChoice(group)), Level.C2, 10, Random(2), asked = first).map { it.key }
            assertTrue(next.none { it in first }, group.id)
        }
    }

    /** The groups go up to C1, so at C2 the hardest there is counts as the learner's level. */
    @Test
    fun theFirstRoundIsMostlyOfTheLevel() {
        for (level in Level.entries) {
            val choices = WordGroup.startingAt(level).map(::WordChoice)
            val levels = (1..50).flatMap { words.round(choices, level, 10, Random(it)) }.map(::levelOf)
            assertTrue(levels.count { it == minOf(level, Level.C1) } > levels.size * 0.6, "$level ${levels.groupingBy { it }.eachCount()}")
        }
    }

    @Test
    fun aGroupIsGoneThroughBeforeAQuestionComesAgain() {
        for (group in written) {
            val size = words.pool(WordChoice(group), Level.C1).size
            var asked = emptyList<String>()
            for (seed in 1..size / 20) {
                val round = words.round(listOf(WordChoice(group)), Level.C1, 10, Random(seed), asked).map { it.key }
                assertTrue(round.none { it in asked }, "${group.id} $seed")
                asked = asked + round
            }
        }
    }

    /** The common answer has the most questions, so it is all that would be left once the others have been asked. */
    @Test
    fun oneAnswerNeverFillsALaterRound() {
        fun answer(question: SmallWordQuestion) = if (question is SmallWordQuestion.Gap) SmallWords.whole(question.answer) else (question as SmallWordQuestion.ToOrder).row.reason
        for (group in written) for (level in Level.entries) {
            var asked = emptyList<String>()
            repeat(20) { at ->
                val round = words.round(listOf(WordChoice(group)), level, 10, Random(at), asked)
                assertEquals(10, round.map { it.key }.toSet().size, "${group.id} $level")
                assertTrue(round.groupingBy(::answer).eachCount().values.max() <= 5, "${group.id} $level round ${at + 1}: ${round.map(::answer)}")
                assertTrue(round.none { it.key in asked.takeLast(10) }, "${group.id} $level round ${at + 1} repeats the one before")
                val keys = round.map { it.key }
                asked = (asked - keys.toSet() + keys).takeLast(200)
            }
        }
    }

    /** « Je vais en Italie » gives away « Mon cousin vient d’Italie ». */
    @Test
    fun aCountryIsAskedOnceInARound() {
        repeat(100) { seed ->
            val round = words.round(listOf(WordChoice(WordGroup.CountriesIn), WordChoice(WordGroup.CountriesFrom)), Level.A1, 10, Random(seed))
            assertEquals(10, round.filterIsInstance<SmallWordQuestion.OfCountry>().map { it.place.place.id }.toSet().size)
        }
    }

    @Test
    fun aRoundKeepsToTheLevelButNeverLeavesAGroupEmpty() {
        val early = words.round(listOf(WordChoice(WordGroup.CeCet)), Level.A1, 10, Random(3))
        assertTrue(early.all { (it as SmallWordQuestion.OfSentence).row.level == Level.A1 })
        assertEquals(10, words.round(listOf(WordChoice(WordGroup.Lequel)), Level.A1, 10, Random(3)).size)
    }

    @Test
    fun aLessonsPartIsAllThatIsAsked() {
        val part = WordChoice.parse("qui-que/qui/que/où").single()
        val asked = words.pool(part, Level.C2).map { it as SmallWordQuestion.Gap }
        assertTrue(asked.isNotEmpty() && asked.all { SmallWords.whole(it.answer) in part.only && "dont" !in it.choices })
        val commands = words.pool(WordChoice.parse("order/command").single(), Level.C2)
        assertTrue(commands.isNotEmpty() && commands.all { (it as SmallWordQuestion.ToOrder).row.reason.startsWith("order:command") })
    }

    /** A part with one possible answer, or with too few questions for a round, would teach nothing. */
    @Test
    fun everyPartTheContentNamesHasEnoughToAsk() {
        val lessons = Lessons.parse(File(dir, "lessons.json").readText()).lessons.map { it.id to it.practice }
        val mistakes = Mistakes.parse(File(dir, "mistakes.json").readText()).mistakes.map { it.id to it.practice }
        val named = (lessons + mistakes).filter { it.second.smallWords.isNotEmpty() }
        assertTrue(named.isNotEmpty())
        for ((id, practice) in named) {
            assertEquals(practice.smallWords, practice.wordChoices.map { it.toString() }, id)
            for (choice in practice.wordChoices.filterNot { it.group.countries }) {
                val pool = words.pool(choice, choice.group.level)
                assertTrue(words.pool(choice, Level.C2).size >= 5, "$id $choice ${pool.size}")
                assertTrue(pool.filterIsInstance<SmallWordQuestion.Gap>().all { it.choices.size > 1 && it.answer in it.choices }, "$id $choice")
            }
        }
    }

    @Test
    fun choicesAreReadAsTheyAreWritten() {
        val text = "y-en,qui-que/qui/que/où,order/command"
        assertEquals(text, WordChoice.write(WordChoice.parse(text)))
        assertEquals(listOf(WordChoice(WordGroup.YEn)), WordChoice.parse("later-group/x, y-en"))
        assertEquals(emptyList(), WordChoice.parse(null))
        assertEquals(WordGroup.entries.size, WordGroup.entries.map { it.id }.toSet().size)
    }

    @Test
    fun aKeptRoundComesBackTheSame() {
        val choices = WordChoice.parse("qui-que/qui/que/où,order,countries-in,countries-from")
        val round = words.round(choices, Level.B1, 12, Random(5))
        assertEquals(round, words.questions(round.map { it.key }, choices))
        assertEquals(emptyList(), words.questions(listOf("", "y-en:Rien.", "later-group:x", "countries-in:france:Comes")))
    }

    @Test
    fun theFirstGroupsFollowTheLevel() {
        assertTrue(WordGroup.CountriesIn in WordGroup.upTo(Level.A1) && WordGroup.YEn !in WordGroup.upTo(Level.A1))
        for (level in Level.entries) {
            val first = WordGroup.startingAt(level)
            assertTrue(first.size == 4 && WordGroup.upTo(level).containsAll(first), "$level $first")
            assertEquals(first.sorted(), first.toList())
        }
        assertEquals(WordGroup.entries.toSet(), WordGroup.upTo(Level.C2))
        assertEquals(WordGroup.entries.sortedBy { it.level }, WordGroup.entries.toList())
    }

    @Test
    fun everyRightAnswerCanBeTyped() {
        for (question in gaps().filter { it.typable }) {
            for (right in listOf(question.answer) + question.also) {
                assertEquals(DrillResult.Correct, question.check(right), "${question.text} $right")
                assertEquals(DrillResult.Correct, question.check(" ${right.replace('\'', '’').uppercase()} "), "${question.text} $right")
            }
            for (wrong in question.choices.filterNot(question::accepts)) assertEquals(DrillResult.Wrong, question.check(wrong), "${question.text} $wrong")
            assertNull(words.check(question, "parce"), question.text)
        }
    }

    /** A phone's keyboard writes a curly apostrophe, and the note on the word picked has to be found all the same. */
    @Test
    fun aTypedWordIsFoundAmongTheChoices() {
        val question = gaps().first { "l'" in it.choices }
        assertEquals("l'", question.choice(" L’ "))
        assertNull(question.choice("bonjour"))
        // « Me » for « m' » is the word that was meant.
        assertEquals("m'", gaps().first { "m'" in it.choices }.choice("me"))
    }

    @Test
    fun aMissingAccentIsASlipUnlessItMakesAnotherWord() {
        val where = gaps().first { it.answer == "où" }
        assertEquals(DrillResult.Wrong, where.check("ou"))
        val that = gaps().first { it.answer == "ça" }
        assertEquals(DrillResult.AccentSlip, that.check("ca"))
        assertEquals(DrillResult.Wrong, that.check("ca", strictAccents = true))
    }

    @Test
    fun aSentenceForEachDay() {
        val days = (0L until 60).map { words.ofTheDay(Level.A2, 20_000 + it) }
        assertEquals(days, (0L until 60).map { words.ofTheDay(Level.A2, 20_000 + it) })
        assertTrue(days.toSet().size > 40 && days.all { it.single().group.level <= Level.A2 })
        (0L until 60).map { words.ofTheDay(Level.B2, 20_000 + it, count = 2) }.forEach { (first, second) ->
            assertEquals(first.group, second.group)
            if (first is SmallWordQuestion.Gap && second is SmallWordQuestion.Gap) assertTrue(first.answer != second.answer, first.sentence)
        }
    }

    /** A phone shows one sentence and a wide window two, and at B2 the second was often « du beurre ». */
    @Test
    fun theSentencesOfTheDayAreNearTheLevel() {
        fun levelOf(question: SmallWordQuestion) = when (question) {
            is SmallWordQuestion.OfSentence -> question.row.level
            is SmallWordQuestion.ToOrder -> question.row.level
            is SmallWordQuestion.OfCountry -> question.place.place.level
        }
        for (level in Level.entries) for (day in 20_000L until 20_365L) {
            for (question in words.ofTheDay(level, day, count = 2)) assertTrue(levelOf(question) in level.near, "$level: ${question.sentence}")
        }
    }
}
