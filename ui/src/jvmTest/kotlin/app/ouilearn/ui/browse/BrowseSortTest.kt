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

package app.ouilearn.ui.browse

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.WordsRoute
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Searching lists the best matches first, an order the learner picks holds while they search, and
 * the verb forms are those of verbs only.
 */
class BrowseSortTest {
    @get:Rule
    val main = MainThread()

    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var deck: DeckRepository

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }

    /** The app's own grammar words and word forms, which Browse searches along with the cards. */
    private object SourceAssets : AssetLoader {
        private val root = listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }

        override fun read(path: String): String = File(root, path).readText()
    }

    @Before
    fun setUp() = runBlocking {
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        // Made-up words, so no grammar word or form of a real one gets in among them.
        val entries = listOf(
            Entry(id = "w1", type = EntryType.Word, level = Level.A1, term = "abrimbal", en = listOf("first thing")),
            Entry(id = "w2", type = EntryType.Word, level = Level.A1, term = "brimbalet", en = listOf("second thing")),
            Entry(id = "w3", type = EntryType.Word, level = Level.B2, term = "brimbal", en = listOf("third thing")),
            Entry(id = "v1", type = EntryType.Word, level = Level.A1, term = "glomber", en = listOf("to glomb"), pos = "verbe"),
            Entry(id = "a1", type = EntryType.Word, level = Level.A1, term = "glombier", en = listOf("glombish"), pos = "adjectif"),
            // « pâte » and « pastis » for a search for "pasta": the synonym « pastaga » starts with it.
            Entry(id = "z1", type = EntryType.Word, level = Level.C2, term = "zorpis", en = listOf("zorpis (a drink)"), synonyms = listOf(Alternative("zorpaga"))),
            Entry(id = "z2", type = EntryType.Word, level = Level.A2, term = "zorpe", en = listOf("(les zorpes) zorpa, noodles", "dough")),
            Entry(id = "z3", type = EntryType.Word, level = Level.A1, term = "zornouille", en = listOf("noodle (string of zorpa)")),
            Entry(id = "z4", type = EntryType.Word, level = Level.A1, term = "zorpanter", en = listOf("to zorpa"), pos = "verbe"),
            // Without accents « à zorpa » reads "a zorpa", which is no meaning "zorpa".
            Entry(id = "z5", type = EntryType.Word, level = Level.C1, term = "zorbu", en = listOf("skint"), synonyms = listOf(Alternative("à zorpa"))),
            // « pâte » and « pâté »: the same letters, other accents.
            Entry(id = "c1", type = EntryType.Word, level = Level.A1, term = "plâte", en = listOf("first glimp")),
            // « en + participe présent » is a pattern, not the word « en », and « ne… guère » is the grammar word « ne... guère ».
            Entry(id = "g1", type = EntryType.Word, level = Level.A1, term = "gralou", en = listOf("nothing (but the best)")),
            Entry(id = "g2", type = EntryType.Construction, level = Level.B1, term = "en + participe présent (gérondif)", en = listOf("while (doing)")),
            Entry(id = "g3", type = EntryType.Construction, level = Level.C1, term = "ne… guère", en = listOf("hardly")),
            Entry(id = "c2", type = EntryType.Word, level = Level.B1, term = "plâté", en = listOf("second glimp")),
            // The word for "well" and "very", one for "but" that few learners need, and one with "come on" among its meanings.
            Entry(id = "g4", type = EntryType.Word, level = Level.A1, term = "bilu", en = listOf("well")),
            Entry(id = "g5", type = EntryType.Word, level = Level.C1, term = "hormu", en = listOf("but")),
            Entry(id = "g6", type = EntryType.Word, level = Level.B2, term = "trusque", en = listOf("very")),
            Entry(id = "g7", type = EntryType.Expression, level = Level.B2, term = "zutalou", en = listOf("come on there, no way")),
            Entry(id = "e1", type = EntryType.Expression, level = Level.A1, term = "faire zigou", en = listOf("to zigou"), tags = listOf(PhraseFamily.Animals.tag, PhraseFamily.Feelings.tag)),
            Entry(id = "e2", type = EntryType.Construction, level = Level.B1, term = "zigou de + infinitif", en = listOf("zigou to"), tags = listOf(PhraseFamily.MustAndShould.tag)),
            Entry(id = "e3", type = EntryType.Connector, level = Level.B1, term = "zigou donc", en = listOf("zigou then")),
            Entry(id = "e5", type = EntryType.Expression, level = Level.B1, term = "zagou ma foi", en = listOf("zagou indeed"), tags = listOf(PhraseFamily.Feelings.tag)),
            Entry(id = "a1", type = EntryType.Word, level = Level.C2, term = "vrazon", en = listOf("microanimal")),
            Entry(id = "e4", type = EntryType.Word, level = Level.A1, term = "zigou", en = listOf("zigou")),
            // « brouter » is listed and « baiser » isn't; « merde » is vulgar in itself.
            Entry(id = "x1", type = EntryType.Word, level = Level.B1, term = "vroupter", en = listOf("to crunt"), explicit = listOf("(vulgar) to squibble")),
            Entry(id = "x2", type = EntryType.Word, level = Level.B1, term = "vrouser", en = listOf("to snorl"), explicit = listOf("to squibble hard"), unlisted = true),
            Entry(id = "x3", type = EntryType.Word, level = Level.B1, term = "vroude", en = listOf("squibbler"), unlisted = true),
            // « monte », goes up, and the crude « monté »; « bâtard », which has no such neighbour; and « troublé »
            // beside a crude word that means "trouble".
            Entry(id = "x4", type = EntryType.Word, level = Level.B1, term = "vrimpe", en = listOf("rise")),
            Entry(id = "x5", type = EntryType.Word, level = Level.B1, term = "vrimpé", en = listOf("snorbled", "vrumble"), unlisted = true),
            Entry(id = "x7", type = EntryType.Word, level = Level.B1, term = "vrumblé", en = listOf("murky")),
            Entry(id = "f1", type = EntryType.Word, level = Level.C1, term = "trobuyer", en = listOf("to buy"), pos = "verbe"),
            Entry(id = "f2", type = EntryType.Word, level = Level.A1, term = "tropiler", en = listOf("to take", "to buy"), pos = "verbe"),
            Entry(id = "f3", type = EntryType.Word, level = Level.A1, term = "troboute", en = listOf("boughten bread")),
            Entry(id = "lx-soif-noun", type = EntryType.Word, level = Level.A1, term = "soif", en = listOf("thirst"), pos = "nom"),
            Entry(id = "f4", type = EntryType.Word, level = Level.A1, term = "tromour", en = listOf("love")),
            Entry(id = "f5", type = EntryType.Sentence, level = Level.A1, term = "Tu trozailles ?", en = listOf("What’s your trozail?")),
            Entry(id = "f6", type = EntryType.Word, level = Level.A1, term = "trovoir", en = listOf("to own", "to be (a certain age)"), pos = "verbe"),
            Entry(id = "f7", type = EntryType.Word, level = Level.C1, term = "amtrozi", en = listOf("companion")),
            Entry(id = "x6", type = EntryType.Word, level = Level.B1, term = "vrômpe", en = listOf("glorbled"), unlisted = true),
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        deck = DeckRepository(db, settings, ContentRepository(SourceAssets))
    }

    @After
    fun tearDown() = runBlocking {
        main.stopModels()
        db.close()
    }

    private fun browse(test: suspend BrowseViewModel.() -> Unit) = runBlocking(Dispatchers.Main) {
        main.model(BrowseViewModel(deck, MutableStateFlow(true), settings, NoSpeech, StudyRepository(db))).test()
    }

    /** The test words in the order of the list made for the filter now set. */
    private suspend fun BrowseViewModel.shown(): List<String> = withTimeout(30_000) {
        val now = filter.value
        results.filterNotNull().first { it.filter == now }.items
            .filterIsInstance<BrowseItem.Entry>()
            .map { it.browseRow.row.term }
            .filter { "brimbal" in it }
    }

    /**
     * The terms in the order of the list made for the filter and the strict accents now set, of the
     * words for which [keep] is true.
     */
    private suspend fun BrowseViewModel.shownTerms(keep: (String) -> Boolean): List<String> = withTimeout(30_000) {
        val now = filter.value
        // A list made before the accented texts were read would be one without strict accents.
        val strict = this@BrowseSortTest.settings.settings.first().strictAccentsSearch
        results.filterNotNull().first { it.filter == now && it.strictAccents == strict }.items
            .filterIsInstance<BrowseItem.Entry>()
            .map { it.browseRow.row.term }
            .filter(keep)
    }

    @Test
    fun anUnlistedWordIsNotListedForAnOrdinaryOneWithOtherAccents() = browse {
        for ((typed, terms) in listOf(
            "vrimpe" to setOf("vrimpe"), "vrimpé" to setOf("vrimpé", "vrimpe"), "snorbled" to setOf("vrimpé"),
            "vrumble" to setOf("vrimpé", "vrumblé"), "vrumblé" to setOf("vrumblé"),
            "vrompe" to setOf("vrômpe"), "vrômpe" to setOf("vrômpe"),
        )) {
            query(typed)
            assertEquals(typed, terms, shownTerms { it.startsWith("vr") }.toSet())
        }
    }

    @Test
    fun aWholeMeaningComesBeforeAWordThatOnlyStartsWithTheQuery() = browse {
        query("zorpa")
        assertEquals(listOf("zorpe", "zorpanter", "zorpis", "zornouille", "zorbu"), shownTerms { it.startsWith("zor") })
        query("Zorpa")
        assertEquals("zorpe", shownTerms { it.startsWith("zor") }.first())
        query("to zorpa")
        assertEquals("zorpanter", shownTerms { it.startsWith("zor") }.first())
    }

    /** "Bought" is « acheter » before « prendre », which can also be "to buy", and before a word that only starts like it. */
    @Test
    fun anotherEnglishFormFindsTheWord() = browse {
        query("bought")
        assertEquals(listOf("trobuyer", "tropiler", "troboute"), shownTerms { it.startsWith("tro") })
    }

    /** "Am" may be the start of a word, so it comes before a verb that is only "to be" further down. */
    @Test
    fun aShortFormLeadsToTheWordsItStarts() = browse {
        query("am")
        assertEquals("amtrozi", shownTerms { it == "amtrozi" || it == "trovoir" }.first())
    }

    /** « J'ai soif » is no card of its own: the page of « soif » has it, and its row says so. */
    @Test
    fun aWholeSayingFindsTheSentence() = browse {
        query("I'm thirsty")
        val first = items().first() as BrowseItem.Entry
        assertEquals("soif" to "j'ai soif", first.browseRow.row.term to first.browseRow.said)
        query("thirst")
        assertTrue(items().all { (it as? BrowseItem.Entry)?.browseRow?.said == null })
        // A sentence of a lesson is listed only for the whole of it, in these words or others.
        query("what is your trozail")
        assertEquals("Tu trozailles ?", items().first().displayTerm)
        query("what is your")
        assertTrue(items().none { it.displayTerm == "Tu trozailles ?" })
    }

    @Test
    fun theAccentsTypedPickTheWord() = browse {
        query("plâté")
        assertEquals(listOf("plâté", "plâte"), shownTerms { it.startsWith("pl") })
        query("plâte")
        assertEquals(listOf("plâte", "plâté"), shownTerms { it.startsWith("pl") })
        // Without accents, both are the word typed and keep their usual order, by level.
        query("plate")
        assertEquals(listOf("plâte", "plâté"), shownTerms { it.startsWith("pl") })
    }

    @Test
    fun strictAccentsFindAWordOnlyWithTheAccentsTyped() = browse {
        setStrictAccents(true)
        withTimeout(30_000) { this@BrowseSortTest.settings.settings.first { it.strictAccentsSearch } }
        query("plâté")
        assertEquals(listOf("plâté"), shownTerms { it.startsWith("pl") })
        query("plate")
        assertEquals(emptyList<String>(), shownTerms { it.startsWith("pl") })
        query("glimp")
        assertEquals(listOf("plâte", "plâté"), shownTerms { it.startsWith("pl") })

        // A setting, not a filter: Clear all leaves it on.
        clearFilters()
        query("plate")
        assertEquals(emptyList<String>(), shownTerms { it.startsWith("pl") })

        setStrictAccents(false)
        withTimeout(30_000) { this@BrowseSortTest.settings.settings.first { !it.strictAccentsSearch } }
        query("plat")
        assertEquals(listOf("plâte", "plâté"), shownTerms { it.startsWith("pl") })
    }

    /** The families of the expressions, with counts that follow the search and the other filters but not the family picked. */
    @Test
    fun expressionsCanBeListedByFamily() = browse {
        val animals = FamilyChoice(PhraseFamily.Animals)
        val feelings = FamilyChoice(PhraseFamily.Feelings)
        suspend fun listed() = withTimeout(20_000) { results.filterNotNull().first { it.filter == filter.value } }
        fun BrowseResults.ids() = items.map { it.key }.toSet()

        assertEquals(emptyMap<FamilyChoice, Int>(), listed().families)
        part(ListPart.Expressions)
        assertEquals(mapOf(animals to 1, feelings to 2, FamilyChoice(PhraseFamily.MustAndShould) to 1), listed().families)
        family(feelings)
        assertEquals(setOf("e1", "e5"), listed().ids())
        assertEquals(mapOf(animals to 1, feelings to 2, FamilyChoice(PhraseFamily.MustAndShould) to 1), listed().families)
        assertTrue(filter.value.narrowed)
        level(Level.A1)
        assertEquals(setOf("e1"), listed().ids())
        assertEquals(mapOf(animals to 1, feelings to 1), listed().families)

        // The kind that has these families keeps the choice, and the others and the words drop it.
        kind(EntryType.Expression)
        assertEquals(feelings, filter.value.family)
        kind(EntryType.Connector)
        assertNull(filter.value.family)
        kind(null)
        family(animals)
        part(ListPart.Words)
        assertNull(filter.value.family)
        part(ListPart.Expressions)
        family(animals)
        clearFilters()
        assertNull(filter.value.family)
    }

    /** The grammar words among the constructions, such as « ne… que », are in no family. */
    @Test
    fun aFamilyOfConstructionsHasOnlyItsCards() = browse {
        part(ListPart.Expressions)
        kind(EntryType.Construction)
        assertTrue(items().any { it is BrowseItem.Grammar })
        family(FamilyChoice(PhraseFamily.MustAndShould))
        assertEquals(listOf("e2"), items().map { it.key })
    }

    /** A learner's own expressions have no family, and the filter still leads to them. */
    @Test
    fun ownExpressionsAreAChoiceOfTheirOwn() = browse {
        val own = this@BrowseSortTest.deck.own.save(Entry(id = "", type = EntryType.Expression, level = Level.B1, term = "à la mienne", en = listOf("my way")))
        part(ListPart.Expressions)
        family(FamilyChoice.own)
        val listed = withTimeout(20_000) { results.filterNotNull().first { it.filter == filter.value && it.items.isNotEmpty() } }
        assertEquals(listOf("à la mienne"), listed.items.map { it.displayTerm })
        assertEquals(1, listed.families[FamilyChoice.own])
    }

    /** The tags that are everyday words stay out of the search: "time" isn't after everything said about time. */
    @Test
    fun aSearchFindsOnlyTheFamiliesNamedForIt() = browse {
        query("animal idioms")
        assertTrue("e1" in items().map { it.key })
        query("feelings")
        assertTrue("e1" !in items().map { it.key })
    }

    /** « faire zigou » is an animal idiom, and goes after every card that has "animal" in it, however hidden. */
    @Test
    fun aFamilyGoesAfterTheWordsSearchedFor() = browse {
        query("animal")
        assertEquals(listOf("a1", "e1"), items().map { it.key })
    }

    private suspend fun BrowseViewModel.items(): List<BrowseItem> = withTimeout(20_000) {
        val now = filter.value
        results.filterNotNull().first { it.filter == now }.items
    }

    /** Grammar words aren't cards, but one that means what is typed comes before the cards that only hold it. */
    @Test
    fun aGrammarWordIsFoundByItsMeaning() = browse {
        for ((typed, word) in listOf("but" to "mais", "with" to "avec", "because" to "parce que", "and" to "et")) {
            query(typed)
            assertEquals(typed, word, items().first { it is BrowseItem.Entry || (it as BrowseItem.Grammar).word.gloss.startsWith(typed) }.displayTerm)
        }
        // « On » is a grammar word itself, and comes first.
        query("on")
        val on = items().map { it.displayTerm }
        assertEquals("on", on.first())
        assertTrue("sur" in on)
        query("dès que")
        assertEquals("dès que", items().first().displayTerm)
    }

    /** « Bah » and « ben » are "well" too, and « tout » is "very" after "all": the everyday word for it stays first. */
    @Test
    fun aGrammarWordGoesByItsFirstMeaningAndAfterTheCardsOfItsLevel() = browse {
        suspend fun order(typed: String, vararg words: String): List<String> {
            query(typed)
            return items().map { it.displayTerm }.filter { it in words }
        }
        assertEquals(listOf("bilu", "bah"), order("well", "bah", "bilu"))
        assertEquals(listOf("mais", "sauf", "hormu"), order("but", "hormu", "sauf", "mais"))
        assertEquals(listOf("trusque", "tout"), order("very", "tout", "trusque"))
        assertEquals(listOf("parce que", "car"), order("because", "car", "parce que"))
        assertEquals(listOf("vous", "te"), order("you", "te", "vous"))
        // "On" is « on » as well, but no part of what was meant.
        assertEquals(listOf("zutalou", "on"), order("come on", "on", "zutalou"))
    }

    @Test
    fun aGrammarWordIsLeftOutOnlyForACardOfTheSameWord() = browse {
        val terms = items().map { it.displayTerm }
        assertTrue("en" in terms)
        assertEquals(listOf("ne… guère"), terms.filter { "guère" in it })
    }

    @Test
    fun explicitMeaningsAreFoundOnlyWhileTheyAreShown() = browse {
        suspend fun found() = shownTerms { it.startsWith("vrou") }
        query("squib")
        assertEquals(emptyList<String>(), found())
        query("vrou")
        assertEquals(listOf("vroupter"), found())
        query("")
        assertEquals(listOf("vroupter"), found())

        showExplicit(true)
        // A few letters are enough, in English and in French, but not for a word that is vulgar in itself.
        query("squib")
        eventually(listOf("vroupter", "vrouser")) { found() }
        val rows = results.value!!.items.filterIsInstance<BrowseItem.Entry>().map { it.browseRow }
        assertEquals(listOf("to crunt; (vulgar) to squibble", "to snorl; to squibble hard"), rows.map { it.gloss })
        query("vrou")
        assertEquals(listOf("vroupter", "vrouser"), found())
        assertEquals("to crunt", results.value!!.items.filterIsInstance<BrowseItem.Entry>().first().browseRow.gloss)
        // The list itself still leaves out what isn't searched for.
        query("")
        assertEquals(listOf("vroupter"), found())

        setStrictAccents(true)
        withTimeout(20_000) { this@BrowseSortTest.settings.settings.first { it.strictAccentsSearch } }
        query("squibble h")
        eventually(listOf("vrouser")) { found() }

        showExplicit(false)
        query("squib")
        eventually(emptyList()) { found() }
    }

    private suspend fun showExplicit(on: Boolean) = settings.update { it.copy(showExplicit = on) }

    /** The list follows a setting a moment after it is changed. */
    private suspend fun eventually(expected: List<String>, found: suspend () -> List<String>) = withTimeout(20_000) {
        while (found() != expected) delay(20)
    }

    @Test
    fun withNothingTypedTheListIsAToZ() = browse {
        assertEquals(BrowseSort.Alphabetical, filter.value.shownSort)
        assertEquals(listOf("abrimbal", "brimbal", "brimbalet"), shown())
    }

    @Test
    fun searchingPutsTheWordItselfFirst() = browse {
        query("brimbal")
        assertEquals(BrowseSort.BestMatch, filter.value.shownSort)
        assertEquals("brimbal", shown().first())
    }

    @Test
    fun aToZPickedWhileSearchingIsKept() = browse {
        query("brimbal")
        sort(BrowseSort.Alphabetical)
        assertEquals(listOf("abrimbal", "brimbal", "brimbalet"), shown())

        query("brimba")
        assertEquals(BrowseSort.Alphabetical, filter.value.shownSort)
        assertEquals(listOf("abrimbal", "brimbal", "brimbalet"), shown())
    }

    @Test
    fun levelPickedBeforeSearchingIsKept() = browse {
        sort(BrowseSort.Level)
        query("brimbal")
        assertEquals(listOf("abrimbal", "brimbalet", "brimbal"), shown())
    }

    @Test
    fun bestMatchCanBePickedAgain() = browse {
        query("brimbal")
        sort(BrowseSort.Level)
        sort(BrowseSort.BestMatch)
        assertNull(filter.value.sort)
        assertEquals("brimbal", shown().first())
    }

    @Test
    fun clearingTheFiltersGoesBackToTheUsualOrder() = browse {
        sort(BrowseSort.Level)
        clearFilters()
        assertNull(filter.value.sort)
        query("brimbal")
        assertEquals(BrowseSort.BestMatch, filter.value.shownSort)
    }

    /** The words of the learner's level come as they promise, most common first, and stay on their level. */
    @Test
    fun theWordsOfALevelKeepTheirLevelAndTheirOrder() = runBlocking(Dispatchers.Main) {
        val start = wordsStart(WordsRoute(byLevel = true), Settings(startLevel = Level.C1))!!
        val vm = main.model(BrowseViewModel(deck, MutableStateFlow(true), settings, NoSpeech, StudyRepository(db), start))
        assertEquals(0, vm.filter.value.activeCount)
        assertFalse(vm.filter.value.canReset)
        vm.query("hormu")
        assertEquals(BrowseSort.BestMatch, vm.filter.value.shownSort)
        vm.query("")
        assertEquals(BrowseSort.Common, vm.filter.value.shownSort)
        vm.status(Status.New)
        assertEquals(1, vm.filter.value.activeCount)
        vm.clearFilters()
        assertEquals(start, vm.filter.value)
        vm.clearFilters(everyLevel = true)
        assertEquals(emptySet<Level>(), vm.filter.value.levels)
    }

    /** « rendez vous » for « rendez-vous », « aujourdhui » for « aujourd'hui », and the row says nothing about a form. */
    @Test
    fun aWordIsFoundWithoutItsHyphenOrItsApostrophe() = browse {
        for (term in listOf("vronde-zou", "vrujourd'hui")) this@BrowseSortTest.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = term, en = listOf(term.reversed())))
        for ((typed, term) in listOf(
            "vronde zou" to "vronde-zou", "vrondezou" to "vronde-zou",
            "vrujourdhui" to "vrujourd'hui", "vrujourd hui" to "vrujourd'hui", "vrujourd’hui" to "vrujourd'hui",
        )) {
            query(typed)
            val row = withTimeout(20_000) {
                results.filterNotNull().first { it.filter == filter.value && it.items.isNotEmpty() }
            }.items.first() as BrowseItem.Entry
            assertEquals(typed, term, row.browseRow.row.term)
            assertNull(typed, row.browseRow.matchedForm)
        }
        query("jusqua")
        assertEquals("jusque", items().first().displayTerm)
    }

    /** The forms of a card made while the list is open: « vrazonnerons » finds the new « vrazonner ». */
    @Test
    fun anOwnCardMadeWhileTheListIsOpenIsFoundByItsForms() = browse {
        query("vrazonnerons")
        assertEquals(emptyList<BrowseItem>(), items())
        this@BrowseSortTest.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "vrazonner", en = listOf("to microanimate"), pos = "verbe"))
        val found = withTimeout(20_000) { results.filterNotNull().first { it.items.isNotEmpty() } }
        assertEquals(listOf("vrazonner"), found.items.map { it.displayTerm })
    }

    @Test
    fun verbFormsComeFromVerbsOnly() = browse {
        // The learner's own cards have no part of speech, so their forms are still listed.
        deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "glombiner", en = listOf("to glombine")))
        toggleVerbForms()
        query("glomb")
        val now = filter.value
        val forms = withTimeout(30_000) {
            results.filterNotNull().first { it.filter == now && it.items.any { item -> item is BrowseItem.VerbForm } }.items
        }.filterIsInstance<BrowseItem.VerbForm>()
        assertEquals(setOf("glomber", "glombiner"), forms.map { it.infinitive }.toSet())
        assertTrue(forms.any { it.form == "glombons" })
    }

    /** The first search of a new page doesn't say that nothing is found before it has read what else the cards take. */
    @Test
    fun aFirstSearchFoundOnlyByAnotherAnswerIsNeverEmpty() = browse {
        this@BrowseSortTest.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "vrazonnette", en = listOf("microhouse"), accept = listOf("snorgledome")))
        val vm = main.model(BrowseViewModel(this@BrowseSortTest.deck, MutableStateFlow(true), this@BrowseSortTest.settings, NoSpeech, StudyRepository(db), BrowseFilter(query = "snorgledome")))
        val first = withTimeout(20_000) { vm.results.filterNotNull().first() }
        assertEquals(listOf("vrazonnette"), first.items.map { it.displayTerm })
        vm.query("snorgledomo")
        assertEquals(emptyList<BrowseItem>(), withTimeout(20_000) { vm.results.filterNotNull().first { it.filter.query == "snorgledomo" } }.items)
    }

    @Test
    fun aVerbWithSeIsListedByItsFormsWithoutIt() = browse {
        deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B2, term = "se glapucher", en = listOf("to hide")))
        deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B2, term = "s'églapucher", en = listOf("to flee")))
        toggleVerbForms()
        query("glapuch")
        val now = filter.value
        val forms = withTimeout(30_000) {
            results.filterNotNull().first { it.filter == now && it.items.any { item -> item is BrowseItem.VerbForm } }.items
        }.filterIsInstance<BrowseItem.VerbForm>().map { it.form }
        assertTrue(forms.toString(), forms.containsAll(listOf("glapuche", "glapuchons", "églapuche", "églapuchons")))
        assertTrue(forms.toString(), forms.none { '-' in it || '’' in it || "glapucher" == it })
    }

    @Test
    fun aToZPickedWithNothingTypedLeavesSearchesOnBestMatch() {
        val picked = BrowseFilter().sortedBy(BrowseSort.Alphabetical)
        assertNull(picked.sort)
        assertEquals(BrowseSort.BestMatch, picked.copy(query = "maison").shownSort)
    }

    @Test
    fun bestMatchNeedsSomethingToMatch() {
        val searched = BrowseFilter(query = "maison").sortedBy(BrowseSort.Level)
        assertEquals(BrowseSort.Level, searched.copy(query = "").shownSort)
        assertEquals(BrowseSort.Alphabetical, BrowseFilter(query = "   ", sort = BrowseSort.BestMatch).shownSort)
    }

    /** A search that finds nothing offers a card of the learner's own, unless a filter may be hiding the word. */
    @Test
    fun verbFormsLeaveNoCardOut() {
        assertFalse(BrowseFilter(query = "zzqqxx", includeVerbForms = true).leavesOut)
        assertTrue(BrowseFilter(includeVerbForms = true).canReset)
        assertTrue(BrowseFilter(customOnly = true, includeVerbForms = true).leavesOut)
        assertTrue(BrowseFilter(levels = setOf(Level.A2), includeVerbForms = true).leavesOut)
    }

    @Test
    fun expressionsAndWordsAreTwoPartsOfOneList() = browse {
        val zigou = { it: String -> "zigou" in it }
        query("zigou")
        val all = shownTerms(zigou)
        assertEquals(4, all.size)
        part(ListPart.Expressions)
        assertEquals(setOf("faire zigou", "zigou de + infinitif", "zigou donc"), shownTerms(zigou).toSet())
        part(ListPart.Words)
        assertEquals(listOf("zigou"), shownTerms(zigou))
        // The counts say what each part holds, whichever is open, and add up to the whole.
        val now = filter.value
        val counts = withTimeout(20_000) { results.filterNotNull().first { it.filter == now } }.counts
        assertEquals(PartCounts(words = 1, expressions = 3), counts)
    }

    @Test
    fun oneKindOfExpressionCanBeListedAndClearingKeepsThePart() = browse {
        val zigou = { it: String -> "zigou" in it }
        query("zigou")
        part(ListPart.Expressions)
        kind(EntryType.Connector)
        assertEquals(listOf("zigou donc"), shownTerms(zigou))
        // A second press on the part already open changes nothing.
        part(ListPart.Expressions)
        assertEquals(EntryType.Connector, filter.value.kind)
        level(Level.A1)
        clearFilters()
        assertEquals(ListPart.Expressions, filter.value.part)
        // The kind is for expressions alone, so words aren't held back by it.
        kind(EntryType.Construction)
        part(ListPart.Words)
        assertEquals(listOf("zigou"), shownTerms(zigou))
    }

    /** Browse's home counts the words of a group with a query of its own; its list must show as many. */
    @Test
    fun aGroupOnBrowsesHomeOpensTheWordsItCounts() = runBlocking(Dispatchers.Main) {
        val now = 1_750_000_000_000L
        val study = StudyRepository(db)
        val plain = settings.settings.first()
        for ((id, flag) in listOf("w1" to Flag.Mastered, "w2" to Flag.Shaky, "w3" to Flag.Shaky, "v1" to Flag.Ignored)) study.setFlag(id, flag, plain, now)
        for ((id, rating) in listOf("z1" to Rating.Good, "z2" to Rating.Easy, "z3" to Rating.Easy)) study.grade(study.cards(id).first(), rating, plain, 1_000, now)
        deck.own.save(Entry(id = DeckRepository.endingRuleId("ombe"), type = EntryType.Word, level = Level.A1, term = "-ombe", en = listOf("feminine")))
        val counts = StatsRepository(db, settings).wordCounts().first()
        assertEquals(listOf(1, 3, 2, 1), WordGroup.entries.map { it.count(counts) })
        for (group in WordGroup.entries) {
            val vm = main.model(BrowseViewModel(deck, MutableStateFlow(true), settings, NoSpeech, study, wordsStart(WordsRoute(show = group.name), null)!!))
            val items = withTimeout(30_000) { vm.results.filterNotNull().first() }.items
            assertEquals(group.name, group.count(counts), items.size)
        }
    }

    @Test
    fun theWordListStartsOnWhatWasAskedFor() {
        assertEquals(BrowseFilter(), wordsStart(WordsRoute(), null))
        assertEquals(BrowseFilter(query = "chat"), wordsStart(WordsRoute(query = "chat"), null))
        assertNull(wordsStart(WordsRoute(byLevel = true), null))
        val byLevel = wordsStart(WordsRoute(byLevel = true), Settings(startLevel = Level.B1))!!
        assertEquals(setOf(Level.B1), byLevel.levels)
        assertEquals(BrowseSort.Common, byLevel.shownSort)
        assertEquals(BrowseFilter(), wordsStart(WordsRoute(show = "Unheard"), null))
        assertEquals(BrowseFilter(query = "chat", part = ListPart.Expressions), wordsStart(WordsRoute(query = "chat", part = "Expressions"), null))
        assertEquals(BrowseFilter(levels = setOf(Level.A2)), wordsStart(WordsRoute(level = "A2"), null))
        assertEquals(
            BrowseFilter(part = ListPart.Expressions, family = FamilyChoice(PhraseFamily.Animals)),
            wordsStart(WordsRoute(part = "Expressions", family = "Animals"), null),
        )
        assertEquals(BrowseFilter(), wordsStart(WordsRoute(family = "Animals"), null))
        val started = wordsStart(WordsRoute(level = "A2", started = true), null)!!
        assertEquals(setOf(Status.Learning, Status.Known, Status.Shaky, Status.Mastered), started.statuses)
    }
}
