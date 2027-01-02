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
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Level
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import app.ouilearn.ui.search.SearchViewModel
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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

/** What learners type, searched among the app's own cards. */
class BundledSearchTest {
    @get:Rule
    val main = MainThread()

    private lateinit var db: OuiDatabase
    private lateinit var prefs: SettingsRepository
    private lateinit var deck: DeckRepository

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }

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
        prefs = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        deck = DeckRepository(db, prefs, ContentRepository(SourceAssets))
        deck.installBundledDecks()
        // A search made before these are read is made again with them.
        val _ = deck.search.answers()
    }

    @After
    fun tearDown() = runBlocking {
        main.stopModels()
        db.close()
    }

    private fun search(test: suspend BrowseViewModel.() -> Unit) = runBlocking(Dispatchers.Main) {
        main.model(BrowseViewModel(deck, MutableStateFlow(true), prefs, NoSpeech, StudyRepository(db))).test()
    }

    private suspend fun BrowseViewModel.results(typed: String): BrowseResults {
        query(typed)
        return withTimeout(30_000) { results.filterNotNull().first { it.filter == filter.value } }
    }

    private suspend fun BrowseViewModel.found(typed: String): List<String> = results(typed).items.map { it.displayTerm }

    @Test
    fun theLearnersOwnFrenchComesFirst() {
        // A page for each region: one that is open makes its list again a moment after the region changes.
        fun studying(region: Region, test: suspend BrowseViewModel.() -> Unit) {
            runBlocking { prefs.update { it.copy(region = region) } }
            search(test)
        }
        studying(Region.Quebec) {
            assertEquals("déjeuner", found("breakfast").first())
            assertEquals("dépanneur", found("corner store").first())
            assertEquals("dépanneur", found("convenience store").first())
            assertEquals("souper", found("dinner").first())
        }
        studying(Region.France) {
            assertEquals("petit-déjeuner", found("breakfast").first())
            assertEquals("dîner", found("dinner").first())
        }
    }

    /** The page of the search puts the point of grammar before the words that only have its letters. */
    @Test
    fun theNameOfAPointOfGrammarComesBeforeWordsWithItsLetters() = search {
        val page = main.model(SearchViewModel(results, ContentRepository(SourceAssets), deck, prefs, flowOf(emptyList()), flowOf(emptyList())))
        suspend fun pointFirst(typed: String): Boolean {
            query(typed)
            return withTimeout(30_000) { page.state.filterNotNull().first { it.query == typed } }.pointsFirst
        }
        for (typed in listOf("plus-que-parfait", "plus que parfait", "pluperfect", "if clauses", "reported speech", "questions")) assertTrue(typed, pointFirst(typed))
        for (typed in listOf("if", "si", "when", "as soon as", "condition", "feelings", "colours", "countries", "sentiments", "villes", "connaitre")) assertFalse(typed, pointFirst(typed))
    }

    @Test
    fun figuresFindTheCardOfTheNumber() = search {
        for ((typed, terms) in listOf(
            // « Lieue » is a league, "of about 4 km".
            "4" to listOf("quatre", "quatrième", "lieue"), "0" to listOf("zéro"), "70" to listOf("soixante-dix"), "80" to listOf("quatre-vingts"),
            "1 000" to listOf("mille", "millième"), "1000" to listOf("mille", "millième"), "2e" to listOf("deuxième", "second", "deux"),
            "2nd" to listOf("deuxième", "second", "deux"), "3rd" to listOf("troisième", "trois"),
        )) {
            assertEquals(typed, terms, found(typed).map { it.substringBefore(" / ") })
            assertNull(typed, results(typed).number)
        }
        assertEquals("premier", found("1er").first().substringBefore(" / "))
        assertEquals("cent", found("100").first())
        assertEquals("49.3", found("49.3").first())
    }

    @Test
    fun aNumberWithoutACardFindsTheOnesItIsMadeOf() = search {
        assertEquals(listOf("quarante", "sept"), found("47"))
        assertEquals("quarante-sept", results("47").number)
        assertEquals("quatorzième", found("14e").first())
        assertEquals("trente-cinquième", results("35e").number)
        assertEquals(listOf("mille", "sept", "cent", "quatre-vingts", "neuf"), found("1789").take(5))
    }

    @Test
    fun anotherEnglishNameFindsTheCard() = search {
        for (typed in listOf("hairdryer", "hair dryer", "hair-dryer", "blow dryer")) assertEquals(typed, "sèche-cheveux", found(typed).first())
        assertEquals("collègue", found("co-worker").first())
        // What the card shows comes before what it only takes as an answer.
        val shown = found("corner shop")
        assertTrue(shown.indexOf("dépanneur") in 0..<shown.indexOf("épicerie"))
    }

    @Test
    fun aCountryComesBeforeTheVerbSpelledLikeItsEnglish() = search {
        // « Il china » and « il usa ».
        assertEquals("Chine", found("china").first())
        assertEquals("États-Unis", found("usa").first())
        assertEquals("dinde", found("turkey").first())
    }

    /** « House » is the music and « book » a model's portfolio, while the English words are among the first anyone looks up. */
    @Test
    fun anEverydayWordComesBeforeARareOneSpelledLikeItsEnglish() = search {
        for ((typed, term) in listOf("house" to "maison", "book" to "livre", "neck" to "cou", "river" to "rivière", "hand" to "main")) {
            val shown = found(typed)
            assertEquals(typed, term, shown.first())
            assertTrue(typed, shown.indexOf(typed) in 1..4)
        }
        // A rare verb with that form stays behind the word itself.
        for ((typed, verb) in listOf("bride" to "brider", "ride" to "rider", "toque" to "toquer")) {
            val shown = found(typed)
            assertTrue("$typed: ${shown.take(5)}", shown.indexOf(typed) in 1..<shown.indexOf(verb))
        }
        // With its article it is French, and so is one that isn't rare.
        assertEquals("house", found("la house").first())
        assertEquals("pain", found("pain").first())
        assertEquals("large", found("large").first())
    }

    @Test
    fun saintCanBeShort() = search {
        for (typed in listOf("st laurent", "St-Laurent", "st. laurent", "st. lawrence")) assertEquals(typed, "Saint-Laurent", found(typed).first())
        assertEquals("Lac-Saint-Jean", found("lac st jean").first())
        assertEquals("Mont-Saint-Michel", found("mont st michel").first())
    }

    @Test
    fun anAnswerWithToIsFoundAsItIsWritten() = search {
        for ((typed, term) in listOf("to no avail" to "en vain", "to end with" to "pour finir", "to your health" to "santé !", "to imprint" to "empreindre", "copter" to "hélico")) {
            assertEquals(typed, term, found(typed).first())
        }
    }

    @Test
    fun aWordOfEnglishComesBeforeOneWithOtherAccents() = search {
        assertEquals("poil", found("hair").first())
        assertEquals("chauve-souris", found("bat").first { it != "battre" })
        assertTrue(found("hair").run { indexOf("haïr") > indexOf("cheveu") })
        assertTrue(found("have").run { indexOf("hâve") > indexOf("avoir") })
        // The verb typed is the French and the English at once.
        assertTrue(found("invite").run { first() == "inviter" && indexOf("invité / invitée") < 5 })
        // « Café » is what "cafe" is short of an accent.
        assertEquals("café", found("cafe").first())
        assertEquals("été", found("ete").first())
    }

    @Test
    fun aSingularFindsTheCardWithItsPluralFirst() = search {
        val typed = listOf(
            "menotte" to "menottes", "sape" to "sapes", "retombée" to "retombées", "un épinard" to "épinards", "environ" to "environ",
        )
        for ((singular, first) in typed) assertEquals(singular, first, found(singular).first())
    }

    /** « Une vacance » is a vacancy and « les vacances » are holidays: each search has its own card first and the other close by. */
    @Test
    fun aSingularWithItsOwnCardComesBeforeThePlural() = search {
        val pairs = listOf(
            "une vacance" to "les vacances", "la toilette" to "les toilettes", "la pâte" to "des pâtes",
            "une lunette" to "des lunettes", "un ciseau" to "des ciseaux", "un habit" to "des habits",
        )
        for ((singular, plural) in pairs) {
            val (one, many) = listOf(singular, plural).map { it.substringAfter(' ') }
            for (typed in listOf(singular, one)) assertEquals(typed, one, found(typed).first())
            for (typed in listOf(plural, many)) assertEquals(typed, many, found(typed).first())
            assertTrue(one, found(one).indexOf(many) in 1..2)
        }
        for ((typed, first) in listOf("vacancy" to "vacance", "holidays" to "vacances", "toilet" to "toilettes", "chisel" to "ciseau", "scissors" to "ciseaux")) {
            assertEquals(typed, first, found(typed).first())
        }
    }

    @Test
    fun theAccentsTypedCount() = search {
        for ((typed, first) in listOf("fermé" to "fermé", "porté" to "porter", "gâché" to "gâcher", "pâté" to "pâté", "pate" to "pâtes")) {
            assertEquals(typed, first, found(typed).first().substringBefore(" / "))
        }
        assertTrue("ferme" in found("fermé"))
        // With an article too.
        for ((typed, first) in listOf("la pâte" to "pâte", "un pâté" to "pâté", "la côte" to "côte", "le côté" to "côté")) {
            assertEquals(typed, first, found(typed).first())
        }
    }

    @Test
    fun aCardWithTheWholePhraseComesBeforeItsWords() = search {
        for ((typed, first) in listOf("sac de couchage" to "couchage", "planche à voile" to "planche", "étoile filante" to "filant")) {
            assertEquals(typed, first, found(typed).first().substringBefore(" / "))
        }
    }

    @Test
    fun anApostropheMayBeLeftOut() = search {
        for ((typed, first) in listOf(
            "sil vous plait" to "s'il vous plaît", "jaime" to "aimer", "jhabite" to "habiter", "lhomme" to "homme", "daccord" to "d'accord",
            "lecole" to "école", "aujourdhui" to "aujourd'hui", "sand" to "sable", "dare" to "oser", "mail" to "mail",
        )) {
            assertEquals(typed, first, found(typed).first().substringBefore(" / "))
        }
    }

    @Test
    fun aWordBeingTypedIsNotReadWithAnApostrophe() = search {
        for ((typed, word) in listOf("maît" to "maître", "mélan" to "mélanger", "souf" to "souffrir", "nego" to "négocier", "mami" to "mamie")) {
            assertEquals(typed, word, found(typed).first().substringBefore(" / "))
        }
        assertEquals("avoir", found("jai").first())
        for (typed in listOf("to p", "to f", "to g")) assertFalse(typed, found(typed).first() in listOf("haut", "fa", "gramme"))
    }

    @Test
    fun aWordBeingTypedAfterAnotherIsNotReadWithAnApostrophe() = search {
        for ((typed, word) in listOf("le maît" to "maître", "un mélan" to "mélanger", "la souf" to "souffrir", "un cont" to "continuer", "je ne sai" to "je ne sais pas", "soie denta" to "soie dentaire")) {
            assertTrue(typed, word in found(typed).take(2).map { it.substringBefore(" / ") })
        }
        for ((typed, word) in listOf("dans lair" to "air", "il maime" to "aimer", "je nai pas" to "avoir", "chez lami" to "ami")) {
            assertTrue(typed, word in found(typed).map { it.substringBefore(" / ") })
        }
    }

    @Test
    fun frenchApartIsNotOneEnglishWord() = search {
        // Not "end", "set", "came", "DA", "serein", or "tired".
        for ((typed, word) in listOf("en d" to "finir", "se t" to "mettre", "ca me" to "drogue", "d'a" to "procureur", "se rein" to "calme", "tire d" to "fatigué")) {
            assertFalse(typed, found(typed).first().substringBefore(" / ") == word)
        }
        // On the way to "to pay", "to make", and "to forget".
        for ((typed, word) in listOf("to pa" to "papa", "to ma" to "maman", "to for" to "pour")) {
            assertFalse(typed, found(typed).first().startsWith(word))
        }
        assertEquals("sèche-cheveux", found("hair dryer").first())
        assertTrue("collègue" in found("co worker"))
    }

    @Test
    fun aWordWithItsArticleOrSubjectComesFirst() = search {
        for ((typed, word) in listOf("la petite" to "petit", "la connais" to "connaître", "il a" to "avoir", "je vo" to "je voudrais…", "à b" to "à bientôt")) {
            assertEquals(typed, word, found(typed).first().substringBefore(" / "))
        }
    }

    /** Its card is listed once, in the place the grammar word had. */
    @Test
    fun aSmallWordIsFoundByItsCard() = search {
        for ((typed, word) in listOf("je" to "je", "avec" to "avec", "with" to "avec", "because" to "parce que", "ma" to "mon", "quels" to "quel", "on" to "on", "where" to "où", "sous" to "sous", "tu" to "tu", "ton" to "ton")) {
            assertEquals(typed, word, found(typed).first().substringBefore(" / "))
        }
        assertEquals(1, found("chez").count { it == "chez" })
        assertTrue("je" in found("je mange"))
    }

    @Test
    fun aFrenchWordThatIsEnglishTooComesFirst() = search {
        for ((typed, word) in listOf("series" to "série", "naive" to "naïf", "genie" to "génie", "scene" to "scène", "consequences" to "conséquence", "bee" to "abeille")) {
            assertEquals(typed, word, found(typed).first().substringBefore(" / "))
        }
    }

    @Test
    fun theEnglishArticleIsNoTea() = search {
        assertFalse("thé" in found("where is the toilet"))
        assertFalse("thé" in found("on the left"))
        assertEquals("thé", found("un the").first())
    }

    @Test
    fun aLessonsSentenceIsLeftOutForACardThatSaysIt() = search {
        assertEquals(listOf("santé !"), found("santé").filter { it.startsWith("santé !", ignoreCase = true) })
    }

    @Test
    fun anotherSpellingOrAPluralFindsTheCard() = search {
        for ((typed, term) in listOf(
            "covid" to "COVID", "Covid-19" to "COVID", "coronavirus" to "COVID", "la covid" to "COVID", "pcq" to "pcq", "deg" to "dég",
            "koi" to "quoi", "chuis" to "être", "min" to "minute", "10 min" to "minute", "flashcards" to "fiche", "index cards" to "fiche",
        )) {
            assertEquals(typed, term, found(typed).first().substringBefore(" / "))
        }
        // What a card shows still comes before what another only takes as an answer.
        assertEquals("professeur", found("teachers").first().substringBefore(" / "))
        assertTrue("mince" in found("min"))
        assertEquals("allons-y !", found("let's").first())
    }

    @Test
    fun aNounIsFoundWithTheArticleItIsShownWith() = search {
        for ((typed, term) in listOf(
            "de l'eau" to "eau", "l'eau" to "eau", "du beurre" to "beurre", "de la laine" to "laine", "la santé" to "santé",
            "l'informatique" to "informatique", "le sida" to "sida", "une eau" to "eau",
        )) {
            assertEquals(typed, term, found(typed).first())
        }
        // The phrases that have it with its article come next.
        for ((typed, phrase) in listOf("de la chance" to "avoir de la chance", "du tout" to "pas du tout", "du mal" to "avoir du mal à + infinitif", "du jour" to "plat du jour")) {
            assertTrue("$typed: ${found(typed).take(8)}", phrase in found(typed).take(8))
        }
        // A phrase that starts with one of them is still itself.
        for (typed in listOf("du coup", "du jour au lendemain")) {
            assertTrue("$typed: ${found(typed).take(3)}", found(typed).first().startsWith(typed))
        }
    }

    @Test
    fun oneOrTwoLettersOnlyStartAWord() = search {
        assertFalse("chat" in found("a"))
        assertTrue("avoir" in found("a"))
        assertFalse("jour" in found("or"))
        assertTrue("achat" in found("cha"))
    }

    @Test
    fun theSmallWordsOfAnEnglishPhraseAreNotFrench() = search {
        for (typed in listOf("a cup of tea", "a bottle of wine", "as soon as the")) assertFalse(typed, "avoir" in found(typed))
        assertFalse("hâve" in found("to have a laugh"))
        assertTrue("me" in found("from me"))
        // « On a invité » and « il a hérité », on their way.
        for (typed in listOf("on a in", "il a her", "il a", "tu as mangé", "a été mangé")) assertTrue(typed, found(typed).any { it == "avoir" || it == "manger" })
    }

    @Test
    fun anEnglishSentenceHasNoFrenchInIt() = search {
        for (typed in listOf("i'm hungry", "i'm tired")) assertFalse(typed, "me" in found(typed))
        for (typed in listOf("i don't know", "i don't understand")) assertFalse(typed, "don" in found(typed))
        assertFalse("are" in found("how are you"))
        assertFalse("do" in found("do you speak English"))
        assertEquals("pouvoir", found("i can").first())
        assertEquals("devoir", found("i must").first())
        assertEquals("don", found("don").first())
    }

    @Test
    fun aReflexiveVerbComesBeforeItsExpressions() = search {
        for ((typed, verb) in listOf("se lever" to "lever", "s'habiller" to "habiller", "se tromper" to "tromper", "se depecher" to "dépêcher", "m'inquiéter" to "inquiéter")) {
            assertEquals(typed, verb, found(typed).first())
        }
        // The ones with a card of their own keep their place.
        assertEquals("se moquer", found("se moquer de").first())
        assertEquals("se souvenir", found("se souvenir de").first())
        assertEquals("se rendre compte de / que", found("se rendre compte").first())
        assertEquals("se servir de", found("se servir de").first())
    }

    @Test
    fun aSearchThatFindsNothingHasTheNearestWords() = search {
        val slips = listOf(
            "bonjur" to "bonjour", "beacoup" to "beaucoup", "ajourd'hui" to "aujourd'hui", "oridnateur" to "ordinateur", "apartement" to "appartement",
            "fenêtere" to "fenêtre", "parlre" to "parler", "tommorow" to "demain", "becuase" to "parce que",
        )
        for ((typed, term) in slips) {
            val results = results(typed)
            assertTrue(typed, results.items.isEmpty())
            assertEquals(typed, term, results.near.first().displayTerm)
            assertTrue(typed, results.near.size <= 3 && results.near.distinctBy { it.displayTerm } == results.near)
        }
        // None beside words that are found, for a few letters, or for what is no word at all.
        for (typed in listOf("bonjour", "zzz", "qwrtpsdfgh")) assertEquals(typed, emptyList<BrowseItem>(), results(typed).near)
        // A level may be what left the word out.
        onlyLevel(Level.C2)
        assertEquals(emptyList<BrowseItem>(), results("bonjur").near)
    }

    /** The card of a small word has its first meaning only, and the word's own page has every use. */
    @Test
    fun anotherUseOfASmallWordFindsIt() = search {
        for ((typed, term) in listOf("which" to "qui", "when" to "où", "yourself" to "vous", "out of" to "sur", "each other" to "nous")) {
            val word = results(typed).items.filterIsInstance<BrowseItem.Grammar>().map { it.word.term }
            assertTrue("« $term » for $typed among $word", term in word)
        }
        // Listed once where its card is.
        for (typed in listOf("where", "avec", "whom", "qui")) {
            val small = results(typed).items.filterIsInstance<BrowseItem.Grammar>().map { it.word.card }
            assertTrue("$typed: $small", small.none { it in setOf("mot-ou-where", "mot-avec", "mot-qui") })
        }
        assertTrue(results("").items.none { it is BrowseItem.Grammar && it.word.card != null })
    }
}
