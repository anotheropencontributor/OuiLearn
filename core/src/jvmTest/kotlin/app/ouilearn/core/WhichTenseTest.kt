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
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.practice.Round
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbConjugation
import app.ouilearn.core.text.VerbForm
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.StoryTense
import app.ouilearn.core.whichtense.TenseChoice
import app.ouilearn.core.whichtense.TenseGap
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.core.whichtense.hintIn
import app.ouilearn.core.whichtense.TenseQuestion
import app.ouilearn.core.whichtense.TypedTense
import app.ouilearn.core.whichtense.WhichTense
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WhichTenseTest {
    private val dir = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { it.isDirectory }
    private val file = WhichTense.parse(File(dir, "which_tense.json").readText())
    private val tenses = WhichTense(file)
    private val everyLevel = Level.entries.toSet()

    private fun gaps() = file.questions.flatMap { story -> tenses.questions(story.gaps.indices.map { "${story.id}:$it" }) }.filterIsInstance<TenseQuestion.InStory>()
    private fun gap(key: String) = assertIs<TenseQuestion.InStory>(tenses.questions(listOf(key)).single())

    /** One gap by the verb and the usual answer, so that the tests don't depend on the numbers of the stories. */
    private fun gap(verb: String, answer: String) = gaps().first { it.gap.infinitive == verb && it.answer.form == answer }

    @Test
    fun eachLevelHasEnoughQuestions() {
        val sizes = Level.entries.associateWith { level -> file.questions.filter { it.level == level }.sumOf { it.size } }
        val least = mapOf(Level.A1 to 100, Level.A2 to 200, Level.B1 to 350, Level.B2 to 450, Level.C1 to 200, Level.C2 to 100)
        for ((level, count) in least) assertTrue(sizes.getValue(level) >= count, "$level: ${sizes[level]}")
        assertEquals(TenseGroup.entries.map { it.id }.toSet(), file.questions.map { it.group }.toSet())
        for (group in TenseGroup.entries) assertTrue(tenses.stories(group, setOf(group.level)).sumOf { it.size } >= 20, group.id)
    }

    @Test
    fun everyAnswerIsExplained() {
        for (question in gaps()) {
            val gap = question.gap
            assertNotNull(tenses.reason(gap), question.key)
            if (gap.hint != null) assertFalse('{' in assertNotNull(tenses.hint(gap), question.key).let { it.en + it.fr }, question.key)
            for (choice in gap.choices) assertEquals(choice != question.answer, tenses.note(choice) != null, "${question.key}: ${choice.form}")
            assertTrue(gap.choices.any { !question.accepts(it) }, question.key)
        }
        for (story in file.questions.filter { it.which.isNotEmpty() }) assertEquals(story.which.size, story.which.map { it.en }.toSet().size, story.id)
    }

    /** What stands in a gap beside the verb: pronouns, a negative, and the adverbs that go between the two parts of a tense. */
    private val besideVerb = setOf(
        "je", "j’", "tu", "il", "elle", "on", "ce", "c’", "ç’", "à", "nous", "vous", "ils", "elles", "que", "qu’", "ne", "n’", "pas", "plus", "jamais", "rien", "personne",
        "me", "m’", "te", "t’", "se", "s’", "le", "la", "l’", "les", "lui", "leur", "y", "en",
        "déjà", "bien", "toujours", "encore", "peut-être", "tout", "d’", "de", "enfin", "vraiment", "presque", "sans", "doute", "sûrement", "probablement", "même", "aussitôt",
    )

    private fun words(form: String): List<String> = form.lowercase().replace(Regex("-(t-)?(?=il|elle|on)"), " ").replace("’", "’ ").split(' ', '\u00A0').filter { it.isNotEmpty() && it !in besideVerb }

    /** The simple tense of the auxiliary in each compound one. */
    private val auxiliaryTense = mapOf(
        VerbTense.PasseCompose to VerbTense.Present, VerbTense.PlusQueParfait to VerbTense.Imparfait, VerbTense.FuturAnterieur to VerbTense.FuturSimple,
        VerbTense.ConditionnelPasse to VerbTense.Conditionnel, VerbTense.PasseAnterieur to VerbTense.PasseSimple, VerbTense.SubjonctifPasse to VerbTense.Subjonctif,
        VerbTense.SubjonctifPlusQueParfait to VerbTense.SubjonctifImparfait,
    )

    /** The lines of [table] in [tense] that [form] can be, by the participle in any gender and number. */
    private fun persons(table: VerbConjugation, tense: VerbTense, form: String): Set<Int> {
        val participles = FrenchConjugator.agreedParticiples(table.pastParticiple)
        fun plain(words: List<String>) = words.map { if (words.size > 1 && it in participles) participles.first() else it }
        val lines = table.tenses[tense].orEmpty().map { it.form }
        // « J’ai passé » beside « je suis passé ».
        val others = if (table.otherAuxiliary == null) emptyList() else listOf("avoir", "être").map { auxiliary ->
            FrenchConjugator.conjugate(auxiliary)?.tenses?.get(auxiliaryTense[tense]).orEmpty().map { "${it.form} ${table.pastParticiple}" }
        }
        return (listOf(lines) + others).flatMapTo(HashSet()) { all -> all.indices.filter { all[it].isNotEmpty() && plain(words(all[it])) == plain(words(form)) } }
    }

    /** Which persons [choice] of [gap] can be, or null for an infinitif, which has none. */
    private fun persons(gap: TenseGap, choice: TenseChoice): Set<Int>? {
        val infinitive = if (choice.tense == StoryTense.PasseComposeAvoir) gap.infinitive.removePrefix("se ").removePrefix("s’") else gap.infinitive
        val table = assertNotNull(FrenchConjugator.conjugate(infinitive), infinitive)
        val verb = choice.tense.verb
        if (verb == null) {
            val expected = if (choice.tense == StoryTense.Infinitif) infinitive else assertNotNull(table.otherForms[VerbForm.InfinitifPasse])
            val participles = FrenchConjugator.agreedParticiples(table.pastParticiple)
            fun plain(text: String) = words(text).map { if (it in participles) participles.first() else it }
            assertEquals(plain(expected), plain(choice.form), infinitive)
            return null
        }
        return persons(table, verb, choice.form.removeSuffix(" compte"))
    }

    @Test
    fun everyFormIsTheOneOfItsTense() {
        val wrong = ArrayList<String>()
        for (question in gaps()) {
            val gap = question.gap
            // A choice that has the wrong auxiliary is there to be told from the right one, so the table can't have it.
            val checked = gap.choices.filter { it == question.answer || it.tense != StoryTense.PasseComposeAvoir && it.tense != StoryTense.PasseComposeEtre }
            val persons = checked.mapNotNull { choice ->
                val found = try { persons(gap, choice) } catch (e: AssertionError) { wrong += "${question.key}: ${choice.form}: ${e.message}"; null }
                if (found?.isEmpty() == true) wrong += "${question.key}: « ${choice.form} » isn't ${choice.tense} of ${gap.infinitive}"
                found?.takeIf { it.isNotEmpty() }
            }
            // The same person in every tense.
            if (persons.isNotEmpty() && persons.reduce { a, b -> a intersect b }.isEmpty()) wrong += "${question.key}: ${checked.map { it.form }} aren't all for one person"
            if (gap.subject.isNotEmpty() && persons.any { 0 !in it }) wrong += "${question.key}: ${checked.map { it.form }} aren't all for je"
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun everyChoiceReadsWellInItsStory() {
        val vowel = "[aeiouyàâéèêëîïôûœ]"
        val whole = Regex("(?<![\\p{L}’-])(je|me|te|se|ne|de|que|le|la|jusque|lorsque|puisque|si(?= ils?\\b)) (?=$vowel|h(?!aut|uit|éros|âte|onte|ors|asard|amac|angar|omard|ockey|ibou|érisson|andball))(?!oui|onz|un[e ]? à|y[aeo])", RegexOption.IGNORE_CASE)
        val elided = Regex("(?<!\\p{L})(j|m|t|s|n|d|l|qu)’(?!$vowel|h)", RegexOption.IGNORE_CASE)
        val wrong = ArrayList<String>()
        for (question in gaps()) for (choice in question.gap.choices) {
            val text = question.with(choice.form)
            assertFalse(Lessons.GAP in text || "  " in text, text)
            // Only what is around the gap, since the rest is the same every time.
            for (match in whole.findAll(text) + elided.findAll(text)) wrong += "${question.key}: ${text.substring(match.range.first, minOf(text.length, match.range.last + 12))}"
        }
        assertEquals("", wrong.distinct().joinToString("\n"))
    }

    @Test
    fun aHintIsInItsStory() {
        for (question in gaps()) {
            val hint = question.gap.hint ?: continue
            val text = question.with(question.answer.form).lowercase().replace('\u00A0', ' ')
            assertTrue(hint in text || hint.removeSuffix("e") + "’" in text, "${question.key}: $hint")
        }
    }

    @Test
    fun aStoryIsAskedToItsEnd() {
        for (level in Level.entries) repeat(40) { seed ->
            val groups = TenseGroup.startingAt(level)
            val round = tenses.round(groups, level, 10, Random(seed)).map { it.question }
            assertTrue(round.size in 9..14, "$level: ${round.size}")
            assertEquals(round.size, round.map { it.key }.toSet().size)
            for ((_, asked) in round.groupBy { it.story }) assertEquals(asked.first().story.size, asked.size)
            assertTrue(round.all { it.group in groups && it.story.level <= maxOf(level, it.group.level) })
        }
    }

    @Test
    fun seenStoriesWaitForTheOthers() {
        var asked = emptyList<String>()
        val group = listOf(TenseGroup.ImparfaitPasseCompose)
        val all = tenses.stories(group.single(), setOf(Level.A1, Level.A2)).map { it.id }.toSet()
        while (asked.size < all.size) {
            assertFalse(tenses.hasAskedAll(group, Level.A2, asked))
            val round = tenses.round(group, Level.A2, 10, Random(asked.size), asked).map { it.question.story.id }.distinct()
            // The last round fills up with the ones seen longest ago.
            assertEquals(minOf(round.size, all.size - asked.size), round.count { it !in asked })
            asked = asked - round.toSet() + round
        }
        assertTrue(tenses.hasAskedAll(group, Level.A2, asked))
    }

    @Test
    fun whatWasMissedComesBackMoreOften() {
        val groups = TenseGroup.startingAt(Level.B1)
        fun times(missed: Double) = (0 until 300).count { seed ->
            tenses.round(groups, Level.B1, 10, Random(seed), misses = mapOf(TenseGroup.Si to missed)).any { it.question.group == TenseGroup.Si }
        }
        assertTrue(times(1.0) > times(0.0) * 1.3, "${times(1.0)} and ${times(0.0)}")
    }

    @Test
    fun someStoriesAreFromTheLevelBeside() {
        val rounds = List(300) { seed -> tenses.round(TenseGroup.startingAt(Level.B1), Level.B1, 10, Random(seed), mix = true) }
        val aside = rounds.count { round -> round.any { it.aside != null } }
        assertTrue(aside in 30..130, "$aside")
        for (question in rounds.flatten()) assertEquals(question.aside, LevelMix.aside(question.question.story.level, Level.B1)?.takeIf { question.aside != null })
        assertTrue(rounds.flatten().any { it.aside?.harder == true } && rounds.flatten().any { it.aside?.harder == false })
    }

    /** As in the other trainers: nothing easier comes without its mark, also once every story of the level was asked. */
    @Test
    fun theRestOfAMixedRoundIsOfTheLevel() {
        for (level in listOf(Level.B1, Level.B2)) {
            var asked = emptyList<String>()
            repeat(80) { n ->
                val done = tenses.hasAskedAll(TenseGroup.startingAt(level), level, asked)
                val round = tenses.round(TenseGroup.startingAt(level), level, 10, Random(n), asked, mix = true, done = done)
                assertTrue(round.all { it.question.story.level == level || it.aside != null })
                assertTrue(round.size in 9..14, "$level: ${round.size}")
                val ids = round.map { it.question.story.id }.distinct()
                assertEquals(round.size, round.map { it.question.key }.distinct().size)
                asked = asked - ids.toSet() + ids
            }
            assertTrue(tenses.hasAskedAll(TenseGroup.startingAt(level), level, asked))
        }
    }

    @Test
    fun aHarderStoryDoesNotFollowAMiss() {
        // Three stories, of two, two, and three questions, with the second a harder one.
        val story = { at: Int -> listOf(0, 0, 1, 1, 2, 2, 2)[at] }
        val harder = setOf(2, 3)
        fun toTheSecond(right: Boolean) = Round(7).answer(true).next(harder, story).answer(right).next(harder, story)
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), toTheSecond(true).order)
        assertEquals(listOf(0, 1, 4, 5, 6, 2, 3), toTheSecond(false).order)
        // A miss within the harder story doesn't break it off.
        assertEquals(3, toTheSecond(true).answer(false).next(harder, story).current)
    }

    @Test
    fun theUsualAnswersAreRightWhenTyped() {
        for (question in gaps()) for (choice in question.gap.choices) {
            val typed = question.check(choice.form)
            if (question.accepts(choice)) assertEquals(TypedTense.Right(choice, slip = false), typed, question.key)
            else assertEquals(TypedTense.OtherTense(choice), typed, question.key)
        }
    }

    @Test
    fun aTypedAnswerSaysWhatWentWrong() {
        val question = gap("arriver", "Je viens d’arriver")
        assertEquals(TypedTense.Right(question.answer, slip = false), question.check("je viens d'arriver"))
        assertEquals(TypedTense.Right(question.answer, slip = false), question.check("Viens d’arriver"))
        assertEquals(TypedTense.WrongForm(question.answer), question.check("je vien d'arriver"))
        assertEquals(TypedTense.NotAmong(VerbTense.PasseSimple), question.check("arrivai"))
        assertIs<TypedTense.OtherTense>(question.check("vais arriver"))
        assertEquals(TypedTense.Wrong, question.check("banane"))
        assertEquals(TypedTense.Wrong, question.check(" "))
    }

    @Test
    fun theSubjectCanBeTypedAgain() {
        val pronouns = setOf("tu", "il", "elle", "on", "nous", "vous", "ils", "elles")
        var tried = 0
        for (question in gaps()) {
            val before = question.pieces[question.at].trimEnd().split(' ', '\u00A0').last()
            if (before.lowercase() !in pronouns) continue
            assertEquals(TypedTense.Right(question.answer, slip = false), question.check("$before ${question.answer.form}"), question.key)
            tried++
        }
        assertTrue(tried > 300, "$tried")
    }

    @Test
    fun aFormOfAnotherPersonOrTenseIsNamedRight() {
        val question = gap("pleuvoir", "va pleuvoir")
        assertEquals(TypedTense.Wrong, question.check("pleuvoir"))
        assertEquals(TypedTense.Wrong, question.check("plu"))
        val speaks = gap("parler", "parle")
        assertEquals(TypedTense.WrongForm(speaks.answer), speaks.check("parles"))
        assertEquals(TypedTense.WrongForm(speaks.answer), speaks.check("parlons"))
        assertEquals(TypedTense.WrongForm(speaks.answer), speaks.check("parlle"))
        assertEquals(TypedTense.NotAmong(VerbTense.FuturSimple), speaks.check("parlera"))
        assertEquals(TypedTense.NotAmong(VerbTense.FuturSimple), speaks.check("parleras"))
        // The participle isn't the présent with an accent too many.
        assertEquals(TypedTense.Wrong, speaks.check("parlé"))
        val went = gaps().first { q -> q.gap.infinitive == "regarder" && q.answer.tense == StoryTense.Present && q.choices.any { it.tense == StoryTense.PasseCompose } }
        assertEquals(StoryTense.PasseCompose, assertIs<TypedTense.OtherTense>(went.check("ont regardé")).choice.tense)
    }

    @Test
    fun aRoundIsKeptByItsKeys() {
        val round = tenses.round(TenseGroup.entries, Level.C1, 10, Random(4)).map { it.question }
        assertEquals(round, tenses.questions(round.map { it.key }))
        assertEquals(emptyList(), tenses.questions(listOf("nothing:1", "passe-recent-a1-01:99", "passe-recent-a1-01")))
    }

    @Test
    fun theSentenceOfAGapIsTheOneItIsIn() {
        for (question in gaps()) {
            val sentence = question.sentence(question.answer.form)
            assertTrue(question.answer.form in sentence && sentence in question.with(question.answer.form), "${question.key}: $sentence")
            assertTrue(sentence.first().isUpperCase() || sentence.first() in "«—" || "»" in question.with("").substringBefore(sentence.take(8)), "${question.key}: $sentence")
        }
    }

    @Test
    fun theLevelChoosesTheContrasts() {
        for (level in Level.entries) {
            val groups = TenseGroup.startingAt(level)
            assertTrue(groups.isNotEmpty() && groups.all { it.level <= level }, "$level")
            assertFalse(TenseGroup.ConditionnelPasse in groups || TenseGroup.SubjonctifPasse in groups)
            assertNotNull(tenses.ofTheDay(level, 20_000))
        }
        assertEquals(listOf(TenseGroup.Si, TenseGroup.Depuis), TenseGroup.parse("si,unknown, depuis"))
        assertNull(TenseGroup.of("unknown"))
    }

    @Test
    fun thePageThatComparesThemHasEveryVerbOfItsStory() {
        val compare = tenses.compare
        assertEquals(0, compare.fr.count { it == '*' } % 2)
        val verbs = Regex("\\*([^*]+)\\*").findAll(compare.fr).map { it.groupValues[1].lowercase() }.toList()
        val drawn = compare.rows.filter { it.shape != null }
        assertEquals(verbs.size, drawn.size)
        for (row in drawn) assertTrue(verbs.any { row.fr.contains(it) }, row.fr)
    }

    @Test
    fun everyHintIsFoundInItsStory() {
        val lost = file.questions.flatMap { story -> story.gaps.indices.map { TenseQuestion.InStory(TenseGroup.of(story.group)!!, story, it) } }.filter { question ->
            val word = question.gap.hint ?: return@filter false
            hintIn(question.with(question.answer.form), word, near = question.pieces.take(question.at + 1).sumOf { it.length }) == null
        }
        assertEquals(emptyList(), lost.map { it.key + ": " + it.gap.hint })
        assertEquals(20..23, hintIn("Sans elle, il reste sans rien, sans elle.", "sans", near = 24))
        assertEquals("quoiqu’", "Il sort quoiqu’il pleuve.".substring(hintIn("Il sort quoiqu’il pleuve.", "quoique", near = 20)!!))
    }
}
