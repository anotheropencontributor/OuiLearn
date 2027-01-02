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

package app.ouilearn.data

import androidx.room.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.CardPrompt
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.AlternativeTarget
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.LinkedNoun
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What the deck keeps between screens, and when it works it out again. */
class DeckRepositoryTest {
    private lateinit var db: OuiDatabase
    private lateinit var deck: DeckRepository
    private val settings = Settings(levels = Level.entries.toSet())

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
        val entries = listOf(
            Entry(id = "parler", type = EntryType.Word, level = Level.A1, term = "parler", en = listOf("to speak"), pos = "verbe"),
            Entry(id = "finir", type = EntryType.Word, level = Level.A2, term = "finir", en = listOf("to finish"), pos = "verbe"),
            Entry(id = "maison", type = EntryType.Word, level = Level.A1, term = "maison", en = listOf("house"), pos = "nom"),
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun browseRowsSumUpEachWordsCards() = runBlocking {
        val more = listOf(
            Entry(id = "zut", type = EntryType.Word, level = Level.A1, term = "zut", en = listOf("damn"), unlisted = true),
            Entry(id = "Abri", type = EntryType.Word, level = Level.A1, term = "abri", en = listOf("shelter"), rank = 50),
            Entry(id = "abri", type = EntryType.Word, level = Level.A1, term = "Abri", en = listOf("Shelter"), rank = 50),
        )
        DeckInstaller(db).install(Deck(id = "extra", version = 1, name = "Extra", license = "CC BY-SA 4.0", entries = more))
        val study = StudyRepository(db)
        study.setFlag("finir", Flag.Mastered, settings)
        study.prioritise("maison")
        val speak = db.cards().forEntry("parler")
        db.cards().upsert(speak.first().copy(state = CardState.Learning, due = 1, lastReview = 1, reps = 1))
        db.cards().upsert(speak.last().copy(flag = Flag.Shaky))
        // A row with no cards at all, as the learner's own word could be for a moment.
        db.cards().deleteFor(listOf("zut"))

        val rows = db.entries().observeRows().first()
        assertEquals(listOf("Abri", "abri", "maison", "parler", "zut", "finir"), rows.map { it.id })
        val byId = rows.associateBy { it.id }
        with(byId.getValue("parler")) {
            assertEquals(1, flagRank)
            assertEquals(1, newCards)
            assertEquals(0, learnedCards)
            assertEquals(2, totalCards)
            assertEquals(0, priority)
        }
        assertEquals(2, byId.getValue("finir").flagRank)
        assertEquals(ASKED, byId.getValue("maison").priority)
        assertEquals(2, byId.getValue("maison").newCards)
        with(byId.getValue("zut")) {
            assertTrue(unlisted)
            assertEquals(listOf(0, 0, 0, 0, 0), listOf(flagRank, newCards, learnedCards, totalCards, priority))
        }
        assertEquals(false, byId.getValue("parler").unlisted)
    }

    @Test
    fun anotherWayToSayItIsAWordOfTheSameKind() = runBlocking {
        val words = listOf(
            Entry(id = "boire", type = EntryType.Word, level = Level.A1, term = "boire", en = listOf("to drink"), pos = "verbe"),
            Entry(id = "boisson", type = EntryType.Word, level = Level.A1, term = "boisson", en = listOf("drink"), pos = "nom", gender = Gender.Feminine),
            Entry(id = "breuvage", type = EntryType.Word, level = Level.B2, term = "breuvage", en = listOf("drink, beverage"), pos = "nom", gender = Gender.Masculine),
            Entry(id = "pouvoir", type = EntryType.Word, level = Level.A1, term = "pouvoir", en = listOf("can, to be able to"), pos = "verbe"),
            Entry(id = "canette", type = EntryType.Word, level = Level.B1, term = "canette", en = listOf("can"), pos = "nom", gender = Gender.Feminine),
            Entry(id = "gentil", type = EntryType.Word, level = Level.A1, term = "gentil", en = listOf("kind, sweet"), pos = "adjectif"),
            Entry(id = "aimable", type = EntryType.Word, level = Level.A2, term = "aimable", en = listOf("kind"), pos = "adjectif"),
            Entry(id = "genre", type = EntryType.Word, level = Level.A2, term = "genre", en = listOf("kind, sort"), pos = "nom", gender = Gender.Masculine),
            Entry(id = "influencer", type = EntryType.Word, level = Level.B2, term = "influencer", en = listOf("influence"), pos = "verbe"),
            Entry(id = "influer", type = EntryType.Word, level = Level.C1, term = "influer", en = listOf("to influence"), pos = "verbe"),
            Entry(id = "influence", type = EntryType.Word, level = Level.B1, term = "influence", en = listOf("influence"), pos = "nom", gender = Gender.Feminine),
            Entry(id = "tomber-amoureux", type = EntryType.Expression, level = Level.B1, term = "tomber amoureux", en = listOf("to fall in love")),
            Entry(id = "s-eprendre", type = EntryType.Word, level = Level.C1, term = "s'éprendre", en = listOf("to fall in love"), pos = "verbe pronominal"),
            Entry(id = "chassis", type = EntryType.Word, level = Level.C1, term = "châssis", en = listOf("chassis, frame", "(Québec, informal) window"), pos = "nom", gender = Gender.Masculine),
            Entry(id = "piastre", type = EntryType.Word, level = Level.B2, term = "piastre", en = listOf("(Québec, informal) dollar, buck"), pos = "nom", gender = Gender.Feminine),
            Entry(id = "suivre", type = EntryType.Word, level = Level.A1, term = "suivre", en = listOf("to follow", "to take (a course)"), pos = "verbe", antonyms = listOf(Alternative("mener"))),
            Entry(id = "mener", type = EntryType.Word, level = Level.B1, term = "mener", en = listOf("to take, to lead"), pos = "verbe"),
            Entry(id = "la", type = EntryType.Word, level = Level.A1, term = "là", en = listOf("there", "here"), pos = "adverbe"),
            Entry(id = "ci", type = EntryType.Word, level = Level.A2, term = "ci", en = listOf("here"), pos = "adverbe", antonyms = listOf(Alternative("là"))),
            Entry(id = "depecher", type = EntryType.Word, level = Level.A2, term = "dépêcher", en = listOf("(se dépêcher) to hurry", "to dispatch"), pos = "verbe"),
            Entry(id = "hater", type = EntryType.Word, level = Level.C1, term = "hâter", en = listOf("to hasten", "(se hâter) to hurry"), pos = "verbe"),
            Entry(id = "user-1", type = EntryType.Word, level = Level.A1, term = "bibine", en = listOf("drink")),
        )
        val fresh = memoryDatabase()
        try {
            DeckInstaller(fresh).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = words))
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            suspend fun alsoRight(id: String): Set<String> = repo.answers.sameMeaning(words.first { it.id == id }).toSet()
            // "drink" the noun and "to drink" the verb are not each other's answer.
            assertEquals(setOf("breuvage", "bibine"), alsoRight("boisson"))
            assertEquals(setOf("bibine"), alsoRight("boire"))
            assertEquals(setOf("boisson", "bibine"), alsoRight("breuvage"))
            // A verb is a verb whatever its first meaning starts with.
            assertEquals(emptySet<String>(), alsoRight("pouvoir"))
            assertEquals(emptySet<String>(), alsoRight("canette"))
            assertEquals(setOf("influer"), alsoRight("influencer"))
            assertEquals(emptySet<String>(), alsoRight("influence"))
            // « Dépêcher » is taught as « se dépêcher », while « se hâter » comes second on its card.
            assertEquals(setOf("dépêcher"), alsoRight("hater"))
            assertEquals(emptySet<String>(), alsoRight("depecher"))
            // Opposites can share an English word.
            assertEquals(emptySet<String>(), alsoRight("suivre"))
            assertEquals("only the other card lists it", emptySet<String>(), alsoRight("la"))
            suspend fun opposites(id: String) = repo.answers.opposites(words.first { it.id == id }).map { it.id }
            assertEquals(listOf("mener"), opposites("suivre"))
            assertEquals(listOf("la"), opposites("ci"))
            assertEquals(emptyList<String>(), opposites("la"))
            // "kind" the adjective and "kind" the noun.
            assertEquals(setOf("aimable"), alsoRight("gentil"))
            assertEquals(emptySet<String>(), alsoRight("genre"))
            // An expression that is a verb takes a verb.
            assertEquals(setOf("s'éprendre"), alsoRight("tomber-amoureux"))
            // Two cards with the same label, "(Québec, informal)", don't mean the same.
            assertEquals(emptySet<String>(), alsoRight("chassis"))
            // The learner's own card doesn't say what kind of word it is, so it takes and gives any.
            assertEquals(setOf("boisson", "breuvage", "boire"), alsoRight("user-1"))
        } finally {
            fresh.close()
        }
    }

    @Test
    fun aWordTypedForAnotherSaysWhatItMeans() = runBlocking {
        fun word(id: String, term: String, vararg en: String, pos: String = "nom", gender: Gender? = null) =
            Entry(id = id, type = EntryType.Word, level = Level.A1, term = term, en = en.toList(), pos = pos, gender = gender)
        val fois = word("lx-fois-noun", "fois", "time (occasion)", gender = Gender.Feminine)
        val bon = word("lx-bon-adj", "bon", "good", pos = "adjectif")
        val remember = word("lx-souvenir-verb", "se souvenir", "to remember", pos = "verbe")
        val borrow = word("lx-emprunter-verb", "emprunter", "to borrow", pos = "verbe")
        val know = word("lx-connaitre-verb", "connaître", "to know (a person, a place)", pos = "verbe")
        val pupil = word("lx-eleve-noun", "élève", "pupil, student", gender = Gender.Both)
        val bring = word("lx-apporter-verb", "apporter", "to bring (something)", pos = "verbe")
        val words = listOf(
            fois, bon, remember, borrow, pupil, bring,
            word("lx-etudiant-noun", "étudiant", "student", gender = Gender.Masculine).copy(feminine = listOf("étudiante")),
            word("lx-emporter-verb", "emporter", "to take", pos = "verbe"),
            word("lx-preter-verb", "prêter", "to lend", pos = "verbe"),
            word("lx-savoir-verb", "savoir", "to know (a fact)", pos = "verbe"),
            know,
            word("lx-rappeler-verb", "rappeler", "to call back", pos = "verbe"),
            word("lx-temps-noun", "temps", "time", "weather", "tense", gender = Gender.Masculine),
            word("lx-bien-noun", "bien", "good", "property", gender = Gender.Masculine),
            word("lx-bien-adv", "bien", "well", pos = "adverbe"),
            word("lx-poisson-noun", "poisson", "fish", gender = Gender.Masculine),
            word("lx-etre-verb", "être", "to be", pos = "verbe"),
            word("lx-situation-noun", "situation", "situation", gender = Gender.Feminine),
            word("lx-coeur-noun", "cœur", "heart", gender = Gender.Masculine),
            word("lx-crier-verb", "crier", "to shout", pos = "verbe"),
            word("lx-ecrier-verb", "s'écrier", "to exclaim", pos = "verbe"),
        )
        val fresh = memoryDatabase()
        try {
            DeckInstaller(fresh).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = words))
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            assertEquals(listOf("temps"), repo.answers.mixedUp(fois))
            assertEquals(listOf("savoir"), repo.answers.mixedUp(know))
            // « prêter » is no near miss for "to borrow", though the line that tells them apart shows.
            assertEquals(emptyList<String>(), repo.answers.mixedUp(borrow))
            assertTrue(repo.answers.typedWord("prêter", borrow)!!.difference!!.contains("to lend"))
            val time = repo.answers.typedWord("le temps", fois)!!
            assertEquals("temps" to listOf("time", "weather"), time.term to time.meanings)
            assertTrue(time.difference!!.contains("trois fois"))
            // The words it is taken for, then a mistake about it, and nothing for most words.
            val mixed = repo.answers.pitfall(fois) as Pitfall.MixedUp
            assertTrue("trois fois" in mixed.text)
            assertEquals(listOf("lx-temps-noun"), mixed.others.map { it.id })
            assertEquals("rester", (repo.answers.pitfall(word("lx-rester-verb", "rester", "to stay", pos = "verbe")) as Pitfall.Common).mistake.id)
            assertEquals("chez", (repo.answers.pitfall(word("user-1", "chez", "at the home of", pos = "préposition")) as Pitfall.Common).mistake.id)
            assertEquals(null, repo.answers.pitfall(word("lx-poisson-noun", "poisson", "fish")))
            // Both « bien » are good; the one learners mix up with « bon » is the adverb.
            assertEquals(listOf("well"), repo.answers.typedWord("bien", bon)!!.meanings)
            // « se rappeler » is right for « se souvenir », though « rappeler » is to call back.
            assertTrue("se rappeler" in repo.answers.sameMeaning(remember) && "rappeler" !in repo.answers.mixedUp(remember))
            assertTrue(repo.answers.typedWord("se rappeler", remember)!!.difference!!.contains("call back"))
            // The feminine of a word in a line counts as the word does.
            assertEquals(listOf("étudiant", "étudiante"), repo.answers.mixedUp(pupil))
            // Another card's own word is no typo, so « emporter » for « apporter » is wrong.
            suspend fun check(typed: String, card: Entry) =
                AnswerChecker(formsOf = repo.answers.readingsOf(typed)).checkFrench(typed, card, Region.France, repo.answers.sameMeaning(card), repo.answers.mixedUp(card)).verdict
            assertEquals(Verdict.Close, check("une étudiante", pupil))
            assertEquals(Verdict.Wrong, check("emporter", bring))
            assertEquals(Verdict.Close, check("aporter", bring))
            // A verb said only with « se » is another word without it too.
            val (shout, exclaim) = words.takeLast(2)
            assertEquals(Verdict.Wrong, check("écrier", shout))
            assertEquals(Verdict.Close, check("écrier", exclaim))
            assertEquals(listOf("to exclaim"), repo.answers.typedWord("écrier", shout)!!.meanings)
            assertEquals(null, repo.answers.typedWord("écrier", exclaim))
            assertEquals("cœur", repo.answers.typedWord("le coeur", bon)!!.term)
            val fish = repo.answers.typedWord("les poissons", bon)!!
            assertEquals("poisson", fish.term)
            assertEquals(null, fish.difference)
            assertEquals("être", repo.answers.typedWord("étions", bon)!!.term)
            assertEquals(null, repo.answers.typedWord("bonne", bon))
            assertEquals(null, repo.answers.typedWord("la situation", bon))
            assertEquals(null, repo.answers.typedWord("bonx", bon))
        } finally {
            fresh.close()
        }
    }

    /** Two words with the same English and not the same thing: the card's brackets say which, so the other is a near miss. */
    @Test
    fun aWordForAnotherThingIsANearMiss() = runBlocking {
        val ids = setOf(
            "lx-donneur-noun", "lx-donateur-noun", "lx-gouttiere-noun", "lx-caniveau-noun", "lx-palme-noun", "lx-paume-noun",
            "lx-arene-noun", "qc-arena", "lx-temporal-adj", "lx-temporel-adj", "lx-boussole-noun", "lx-compas-noun",
        )
        val entries = listOf("frequency", "core").flatMap { DeckParser.parse(SourceAssets().read("deck/$it.json")).entries }.filter { it.id in ids }
        val cards = entries.associateBy { it.id }
        assertEquals(ids, cards.keys)
        DeckInstaller(db).install(Deck(id = "extra", version = 1, name = "Extra", license = "CC BY-SA 4.0", entries = entries))
        suspend fun check(typed: String, id: String): Verdict {
            val card = cards.getValue(id)
            return AnswerChecker(formsOf = deck.answers.readingsOf(typed))
                .checkFrench(typed, card, Region.France, deck.answers.sameMeaning(card, typed), deck.answers.mixedUp(card, typed)).verdict
        }
        val nearMisses = listOf(
            "donneur" to "lx-donateur-noun", "donateur" to "lx-donneur-noun", "gouttière" to "lx-caniveau-noun", "paume" to "lx-palme-noun",
            "arène" to "qc-arena", "temporal" to "lx-temporel-adj",
        )
        nearMisses.forEach { (typed, id) -> assertEquals("$typed for $id", Verdict.Close, check(typed, id)) }
        // Right for the English the card shows, if less usual.
        listOf("aréna" to "lx-arene-noun", "compas" to "lx-boussole-noun", "boussole" to "lx-compas-noun")
            .forEach { (typed, id) -> assertEquals("$typed for $id", Verdict.SameEnglish, check(typed, id)) }
        // "Donor" is still right for both.
        listOf("lx-donneur-noun", "lx-donateur-noun").forEach { assertEquals(Verdict.Correct, AnswerChecker().checkEnglish("donor", cards.getValue(it)).verdict) }
    }

    @Test
    fun aWordWithTheSameEnglishIsMarkedFairly() = runBlocking {
        val deck = DeckParser.parse(SourceAssets().read("deck/frequency.json"))
        val ids = listOf(
            "lx-billetterie-noun", "lx-guichet-noun", "lx-etoile-noun", "lx-star-noun", "lx-homme-noun",
            "lx-soudain-adv", "lx-subitement-adv", "lx-brusquement-adv", "lx-chercher-verb", "lx-rechercher-verb",
            "lx-mec-noun", "lx-amoureux-noun", "lx-gamin-noun", "lx-mioche-noun", "lx-chevreau-noun",
        )
        val cards = deck.entries.filter { it.id in ids }.associateBy { it.id }
        assertEquals(ids.toSet(), cards.keys)
        val fresh = memoryDatabase()
        try {
            DeckInstaller(fresh).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = cards.values.toList()))
            val answers = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets())).answers
            suspend fun check(typed: String, id: String) = cards.getValue(id).let { card ->
                AnswerChecker(formsOf = answers.readingsOf(typed)).checkFrench(typed, card, Region.France, answers.sameMeaning(card, typed), answers.mixedUp(card, typed)).verdict
            }
            // Both are a ticket office, so one for the other is a near miss, and the line says why.
            assertEquals(Verdict.Close, check("un guichet", "lx-billetterie-noun"))
            assertEquals(Verdict.Close, check("une billetterie", "lx-guichet-noun"))
            val line = answers.typedWord("un guichet", cards.getValue("lx-billetterie-noun"))!!.difference!!
            assertTrue("billetterie" in line && "guichet" in line)
            // Two words that say the same in any sentence are both right.
            assertEquals(Verdict.Alternative, check("subitement", "lx-soudain-adv"))
            assertEquals(Verdict.Close, check("brusquement", "lx-soudain-adv"))
            // « Rechercher » is only one way to look for something.
            assertEquals(Verdict.Close, check("rechercher", "lx-chercher-verb"))
            assertEquals(Verdict.SameEnglish, check("chercher", "lx-rechercher-verb"))
            // The bracket that names « mon mec » or says which kid is meant keeps the other words for it right.
            assertEquals(Verdict.SameEnglish, check("un amoureux", "lx-mec-noun"))
            assertEquals(Verdict.SameEnglish, check("un mioche", "lx-gamin-noun"))
            assertEquals(Verdict.Wrong, check("un chevreau", "lx-gamin-noun"))
            // The prompt says which star it means, and keeps the word itself back.
            assertEquals("star (in the sky)", CardPrompt.meanings(cards.getValue("lx-etoile-noun"), 2).first())
            assertEquals(listOf("man", "(l'…) mankind"), CardPrompt.meanings(cards.getValue("lx-homme-noun"), 2))
        } finally {
            fresh.close()
        }
    }

    /** With the words of the real decks, as the lines of differences.json mark them. */
    @Test
    fun aWordThatOnlySharesSomeEnglishIsANearMiss() = runBlocking {
        val close = mapOf(
            "lx-arrestation-noun" to listOf("arrêt"), "lx-boule-noun" to listOf("balle", "ballon"), "lx-cabane-noun" to listOf("cabine"),
            "lx-change-noun" to listOf("changement"), "lx-changement-noun" to listOf("change"), "lx-comptoir-noun" to listOf("guichet"),
            "lx-guichet-noun" to listOf("comptoir"), "lx-sonnette-noun" to listOf("cloche"), "lx-gacher-verb" to listOf("ruiner"),
            "lx-ruiner-verb" to listOf("gâcher"), "lx-porte-noun" to listOf("portière"), "lx-tarder-verb" to listOf("retarder"),
            "lx-retarder-verb" to listOf("tarder"), "lx-benevole-adj" to listOf("volontaire"), "lx-volontaire-adj" to listOf("bénévole"),
            "lx-hibou-noun" to listOf("chouette"), "lx-chouette-noun" to listOf("hibou"),
            "lx-scooter-noun" to listOf("trottinette"), "lx-trottinette-noun" to listOf("scooter"), "lx-discuter-verb" to listOf("disputer"),
            "lx-disputer-verb" to listOf("discuter"), "lx-doux-adj" to listOf("sucré"), "lx-sucre-adj" to listOf("doux"),
            "lx-fourchette-noun" to listOf("fourche"), "seculier" to listOf("séculaire"),
        )
        // The English on these cards is as right for the other word, if less usual.
        val right = mapOf(
            "lx-bise-noun" to listOf("bisou"), "lx-chanson-noun" to listOf("chant"), "lx-hauteur-noun" to listOf("taille"),
            "lx-pile-noun" to listOf("batterie"), "lx-loi-noun" to listOf("droit"), "lx-empecher-verb" to listOf("prévenir"),
            "lx-pouvoir-noun" to listOf("puissance"), "lx-deguisement-noun" to listOf("costume"),
        )
        val fresh = memoryDatabase()
        try {
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            repo.installBundledDecks()
            suspend fun verdicts(pairs: Map<String, List<String>>) = pairs.flatMap { (id, words) ->
                val card = repo.get(id)!!
                words.map { typed ->
                    val checker = AnswerChecker(formsOf = repo.answers.readingsOf(typed))
                    "$id: $typed" to checker.checkFrench(typed, card, Region.France, repo.answers.sameMeaning(card, typed), repo.answers.mixedUp(card, typed)).verdict
                }
            }
            assertEquals(emptyList<Any>(), verdicts(close).filter { it.second != Verdict.Close })
            assertEquals(emptyList<Any>(), verdicts(right).filter { it.second != Verdict.Alternative && it.second != Verdict.SameEnglish })
        } finally {
            fresh.close()
        }
    }

    @Test
    fun theSingularOfAPluralTitleIsStillItsWord() = runBlocking {
        fun noun(id: String, term: String, vararg en: String, gender: Gender) =
            Entry(id = id, type = EntryType.Word, level = Level.B1, term = term, en = en.toList(), pos = "nom", gender = gender)
        val waste = noun("lx-dechet-noun", "déchet", "waste", gender = Gender.Masculine).copy(synonyms = listOf(Alternative("ordures")))
        val scope = noun("lx-telescope-noun", "télescope", "telescope", gender = Gender.Masculine)
        val glasses = noun("lx-lunette-noun", "lunettes", "glasses", "(une lunette) telescope", gender = Gender.FemininePlural)
        val petticoat = noun("lx-jupon-noun", "jupon", "petticoat", gender = Gender.Masculine)
        val streamers = noun("lx-cotillon-noun", "cotillons", "party novelties", "(dated, un cotillon) petticoat", gender = Gender.MasculinePlural)
        val fresh = memoryDatabase()
        try {
            val sweet = noun("lx-bonbon-noun", "bonbon", "sweet", gender = Gender.Masculine)
            val sweets = noun("lx-sucrerie-noun", "sucreries", "sweets", gender = Gender.FemininePlural).copy(accept = listOf("sweet"))
            val words = listOf(waste, scope, glasses, petticoat, streamers, sweet, sweets, noun("lx-ordure-noun", "ordures", "rubbish", gender = Gender.FemininePlural))
            DeckInstaller(fresh).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = words))
            val answers = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets())).answers
            suspend fun check(typed: String, card: Entry) =
                AnswerChecker(formsOf = answers.readingsOf(typed)).checkFrench(typed, card, Region.France, answers.sameMeaning(card, typed), answers.mixedUp(card, typed)).verdict
            assertEquals(Verdict.Alternative, check("des ordures", waste))
            assertEquals(Verdict.SameEnglish, check("une ordure", waste))
            assertEquals(Verdict.SameEnglish, check("une lunette", scope))
            assertEquals(Verdict.Wrong, check("des lunettes", scope))
            // A label may come before the singular.
            assertEquals(Verdict.SameEnglish, check("un cotillon", petticoat))
            assertEquals(Verdict.Correct, check("les lunettes", glasses))
            // The card's own singular isn't another word with its meaning.
            assertEquals(Verdict.Close, check("sucrerie", sweets))
            assertEquals(Verdict.Close, check("lunette", glasses))
            assertEquals(Verdict.Close, check("un lunette", glasses))
            assertEquals(Verdict.SameEnglish, check("une sucrerie", sweet))
            assertEquals(Verdict.SameEnglish, check("un bonbon", sweets))
            assertEquals("lunettes", answers.typedWord("une lunette", waste)!!.term)
        } finally {
            fresh.close()
        }
    }

    /** With the real decks: a word whose English only looks the same is a near miss, and one that fits the English shown is right. */
    @Test
    fun wordsToldApartCountOnlyWhereTheirEnglishFits() = runBlocking {
        val close = mapOf(
            "lx-apparence-noun" to listOf("apparition"), "lx-immatriculation-noun" to listOf("inscription"),
            "lx-inscription-noun" to listOf("immatriculation"), "lx-malle-noun" to listOf("coffre"), "lx-morsure-noun" to listOf("piqûre", "bouchée"),
            "lx-piqure-noun" to listOf("morsure"), "lx-bouchee-noun" to listOf("morsure"), "lx-equilibre-noun" to listOf("balance"),
            "lx-cap-noun" to listOf("cape"), "lx-cape-noun" to listOf("cap"),
        )
        val right = mapOf(
            "lx-assassinat-noun" to listOf("meurtre"), "lx-cargaison-noun" to listOf("chargement"), "lx-verrou-noun" to listOf("serrure"),
            "lx-blouse-noun" to listOf("chemisier"), "lx-elargir-verb" to listOf("agrandir"), "lx-ordonnance-noun" to listOf("prescription"),
            "lx-mondial-adj" to listOf("global"), "tp-echeance" to listOf("délai"),
        )
        val fresh = memoryDatabase()
        try {
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            repo.installBundledDecks()
            suspend fun verdict(id: String, typed: String): Verdict {
                val card = repo.get(id)!!
                val answers = repo.answers
                return AnswerChecker(formsOf = answers.readingsOf(typed)).checkFrench(typed, card, Region.France, answers.sameMeaning(card, typed), answers.mixedUp(card, typed)).verdict
            }
            for ((id, words) in close) for (typed in words) assertEquals("$id: $typed", Verdict.Close, verdict(id, typed))
            for ((id, words) in right) for (typed in words) assertTrue("$id: $typed", verdict(id, typed) in setOf(Verdict.Alternative, Verdict.SameEnglish))
        } finally {
            fresh.close()
        }
    }

    @Test
    fun aWordSpelledLikeAnotherListedCardIsFound() = runBlocking {
        val words = listOf(
            Entry(id = "avoir-verb", type = EntryType.Word, level = Level.A1, term = "avoir", en = listOf("to have"), pos = "verbe"),
            Entry(id = "avoir-noun", type = EntryType.Word, level = Level.C1, term = "avoir", en = listOf("asset"), pos = "nom", gender = Gender.Masculine),
            Entry(id = "bitte-noun", type = EntryType.Word, level = Level.C2, term = "bitte", en = listOf("bollard"), pos = "nom", gender = Gender.Feminine),
            Entry(id = "bitte-other", type = EntryType.Word, level = Level.C2, term = "bitte", en = listOf("other"), pos = "nom", unlisted = true),
        )
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = words))
        val maison = deck.get("maison")!!
        // « bitte » has one listed card, so that card is alone; the unlisted one is spelled like it.
        assertEquals(setOf("avoir-verb", "avoir-noun", "bitte-other"), deck.answers.spelledLikeAnother(words + maison))
        assertEquals(emptySet<String>(), deck.answers.spelledLikeAnother(emptyList()))
    }

    @Test
    fun aWordSpelledLikeAGrammarWordIsFoundToo() = runBlocking {
        fun adverb(id: String, term: String, en: String) = Entry(id = id, type = EntryType.Word, level = Level.B2, term = term, en = listOf(en), pos = "adverbe")
        val tone = Entry(id = "ton", type = EntryType.Word, level = Level.B1, term = "ton", en = listOf("tone"), pos = "nom", gender = Gender.Masculine)
        val words = listOf(tone, adverb("avec", "avec", "with it, with them"), adverb("quand", "quand", "when (at what time)"))
        // « Quand » the card is « quand » the grammar word, so there is nothing to tell apart.
        assertEquals(setOf("ton", "avec"), deck.answers.spelledLikeAnother(words))
    }

    @Test
    fun aListedCardShowsItsWordInTheFirstExampleTheLearnerSees() = runBlocking {
        val maid = Entry(
            id = "maid", type = EntryType.Word, level = Level.C1, term = "bonne", en = listOf("maid"), pos = "nom", gender = Gender.Feminine, frontExample = true,
            examples = listOf(Example("Les bonnes du château parlaient au rez-de-chaussée !", "The maids were talking.", Region.France), Example("La bonne sert le thé.", "The maid serves the tea.")),
        )
        val shown = deck.answers.inContext(maid, Region.France, includeOther = false)!!
        assertEquals("Les bonnes du château parlaient au rez-de-chaussée !", shown.sentence)
        assertEquals(listOf(4..9), shown.places(shown.sentence))
        assertEquals("La bonne sert le thé.", deck.answers.inContext(maid, Region.Quebec, includeOther = false)!!.sentence)
        assertNull(deck.answers.inContext(maid.copy(frontExample = false), Region.France, includeOther = false))
        assertNull(deck.answers.inContext(maid.copy(examples = emptyList()), Region.France, includeOther = false))
        // A word with a hyphen is found whole, and in its parts.
        val tough = maid.copy(id = "tough", term = "rentre-dedans", examples = listOf(Example("Il est très rentre-dedans.", "He is very pushy.")))
        val pushy = deck.answers.inContext(tough, Region.France, includeOther = false)!!
        assertEquals(listOf(12..24), pushy.places(pushy.sentence))
    }

    /** forms.json is large, and the first card of a session would wait for it. */
    @Test
    fun aWordSpelledAsOnItsCardIsFoundInItsSentenceWithoutTheFormsOfEveryWord() = runBlocking {
        val read = mutableListOf<String>()
        val source = SourceAssets()
        val assets = object : AssetLoader {
            override fun read(path: String): String = source.read(path).also { read += path }
        }
        val answers = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(assets)).answers
        fun verb(vararg examples: Example) = Entry(id = "finir", type = EntryType.Word, level = Level.A2, term = "finir", en = listOf("to finish"), pos = "verbe", frontExample = true, examples = examples.toList())
        assertEquals(setOf("finir"), answers.inContext(verb(Example("Il faut finir.", "We have to finish.")), Region.France, includeOther = false)!!.forms)
        assertFalse(ContentRepository.FORMS_ASSET in read)
        // Real cards have the ids that forms.json names.
        val id = ContentRepository(source).wordForms().forms.getValue("finissons").first()
        assertEquals(setOf("finissons"), answers.inContext(verb(Example("Nous finissons.", "We finish.")).copy(id = id), Region.France, includeOther = false)!!.forms)
        assertTrue(ContentRepository.FORMS_ASSET in read)
    }

    @Test
    fun everyCardWithASentenceOnItsFrontHasItsWordInIt() = runBlocking {
        val assets = SourceAssets()
        val content = ContentRepository(assets)
        val listed = content.bundledDecks().flatMap { DeckParser.parse(content.deckJson(it)).entries }.filter { it.frontExample }
        assertTrue(listed.size > 250)
        for (region in listOf(Region.France, Region.Quebec)) {
            for (entry in listed) {
                val shown = deck.answers.inContext(entry, region, includeOther = true)
                assertTrue("${entry.id} doesn't have « ${entry.term} » in « ${shown?.sentence} »", shown != null && shown.places(shown.sentence).isNotEmpty())
            }
        }
    }

    @Test
    fun aListShowsAPersonNounWithItsFeminine() = runBlocking {
        val friend = Entry(
            id = "ami", type = EntryType.Word, level = Level.A1, term = "ami", en = listOf("friend"), pos = "nom",
            gender = Gender.Both, feminine = listOf("amie"),
        )
        val car = Entry(
            id = "char", type = EntryType.Word, level = Level.B1, term = "char", en = listOf("car"), pos = "nom", region = Region.Quebec,
            gender = Gender.Masculine, variants = listOf(Alternative("voiture", region = Region.France)),
        )
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = listOf(friend, car)))
        assertEquals("a word is itself whatever the region", mapOf("ami" to "ami / amie"), deck.shownTerms())
    }

    /** « Dîner » is asked, listed, and corrected by the meaning it has where the learner's French is spoken. */
    @Test
    fun theMeaningOfTheLearnersRegionComesFirstEverywhere() = runBlocking {
        val dinner = Entry(
            id = "diner", type = EntryType.Word, level = Level.A1, term = "dîner", en = listOf("(France) dinner", "(Québec) lunch"), pos = "nom",
            gender = Gender.Masculine,
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(dinner)))
        val settings = SettingsRepository(testSettingsStore())
        val deck = DeckRepository(db, settings, ContentRepository(SourceAssets()))
        for ((region, first) in listOf(Region.France to "(France) dinner", Region.Quebec to "(Québec) lunch", Region.France to "(France) dinner")) {
            settings.update { it.copy(region = region) }
            assertEquals(first, deck.get("diner")?.en?.first())
            assertEquals(first, deck.observe("diner").first()?.en?.first())
            assertEquals(first, deck.observeBrowseRows().first().single().gloss)
            assertEquals(first, deck.finder.wordMarker().word("diner")?.gloss)
        }
    }

    @Test
    fun aWordKnowsTheRegionalOnesThatNameItsCard() = runBlocking {
        fun word(id: String, region: Region = Region.All, unlisted: Boolean = false, vararg links: String) = Entry(
            id = id, type = EntryType.Word, level = Level.B1, term = "$id word", en = listOf(id), pos = "nom", gender = Gender.Masculine,
            region = region, register = Register.Informal, unlisted = unlisted, variants = links.map { Alternative("$it word", card = it) },
        )
        val entries = listOf(
            word("voiture"), word("char", Region.Quebec, links = arrayOf("voiture")), word("caisse", Region.France, links = arrayOf("voiture")),
            word("auto", links = arrayOf("voiture")), word("crude", Region.France, unlisted = true, links = arrayOf("voiture")),
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        val beside = deck.taughtBeside("voiture")
        assertEquals(setOf("char", "caisse"), beside.map { it.word.card }.toSet())
        assertEquals(Alternative("char word", Register.Informal, Region.Quebec, gender = Gender.Masculine, card = "char"), beside.single { it.word.card == "char" }.word)
        assertEquals(emptyList<WordBeside>(), deck.taughtBeside("char"))
    }

    /** « Être en (beau) fusil » is « être en pétard », which « pétard », a firecracker, isn't by itself. */
    @Test
    fun aRegionalWordSaysWhichWordingItStandsFor() = runBlocking {
        fun idiom(id: String, term: String, vararg names: Alternative, feminine: List<String> = emptyList()) = Entry(
            id = id, type = EntryType.Expression, level = Level.B1, term = term, en = listOf(id), feminine = feminine,
            region = if (names.isEmpty()) Region.All else Region.Quebec, variants = names.toList(),
        )
        val entries = listOf(
            idiom("petard", "pétard"), idiom("tomber", "tomber amoureux (de qqn)"), idiom("tong", "tong"), idiom("ami", "petit ami", feminine = listOf("petite amie")),
            idiom("copain", "mon copain / ma copine"), idiom("mal", "avoir du mal à + infinitif"), idiom("pote", "pote"),
            idiom("fusil", "être en (beau) fusil", Alternative("être en pétard", card = "petard")),
            idiom("amour", "tomber en amour", Alternative("tomber amoureux", card = "tomber")),
            idiom("gougounes", "gougounes", Alternative("tongs", card = "tong")),
            idiom("misere", "avoir de la misère", Alternative("avoir du mal", card = "mal")),
            idiom("blonde", "blonde", Alternative("petite amie", card = "ami"), Alternative("copine", card = "copain")),
            idiom("chum", "chum", Alternative("gars", card = "pote"), Alternative("pote", card = "pote", note = "For the friend sense.")),
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        suspend fun wording(id: String) = deck.taughtBeside(id).single().wording
        assertEquals("être en pétard", wording("petard"))
        assertEquals("copine", wording("copain"))
        assertEquals(listOf(null, null, null, null, null), listOf("tomber", "tong", "ami", "mal", "pote").map { wording(it) })
        assertEquals("For the friend sense.", deck.taughtBeside("pote").single().word.note)
    }

    @Test
    fun aSynonymAndAnOppositeOpenTheirCardsAndChangeNothingElse() = runBlocking {
        fun word(id: String, term: String, en: String, synonyms: List<String> = emptyList(), antonyms: List<String> = emptyList()) = Entry(
            id = id, type = EntryType.Word, level = Level.A1, term = term, en = listOf(en), pos = "adjectif",
            synonyms = synonyms.map { Alternative(it) }, antonyms = antonyms.map { Alternative(it) },
        )
        val happy = word("heureux", "heureux", "happy", synonyms = listOf("content", "ravi", "joyeux"), antonyms = listOf("triste"))
        val entries = listOf(happy, word("content", "content", "pleased"), word("triste", "triste", "sad"), word("${DeckRepository.CUSTOM_PREFIX}1", "joyeux", "mine"))
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = entries))
        assertEquals(
            "a learner's own card doesn't count",
            mapOf("content" to AlternativeTarget.Card("content"), "ravi" to AlternativeTarget.Words, "joyeux" to AlternativeTarget.Words, "triste" to AlternativeTarget.Card("triste")),
            deck.namedBeside(happy).targets,
        )
        assertEquals(WordsNamed(), deck.namedBeside(deck.get("triste")!!))
        // A link in the entry would hold « content » back on the day « heureux » starts.
        assertEquals(happy, deck.get("heureux"))
        assertEquals(emptyList<Alternative>(), deck.taughtBeside("content"))
    }

    @Test
    fun aNounNamedBesideAnotherHasTheArticleOfItsCard() = runBlocking {
        fun noun(id: String, term: String, gender: Gender, feminine: List<String> = emptyList(), region: Region = Region.All, variants: List<Alternative> = emptyList(), antonyms: List<Alternative> = emptyList()) =
            Entry(id = id, type = EntryType.Word, level = Level.A2, term = term, en = listOf(id), pos = "nom", gender = gender, feminine = feminine, region = region, variants = variants, antonyms = antonyms)
        val tall = noun("tall", "grand", Gender.Masculine, antonyms = listOf(Alternative("petit")))
        val entries = listOf(
            tall, noun("small", "petit", Gender.Both, feminine = listOf("petite")),
            Entry(id = "small-adj", type = EntryType.Word, level = Level.A1, term = "petit", en = listOf("small"), pos = "adjectif"),
            noun("car", "voiture", Gender.Feminine), noun("char", "char", Gender.Masculine, region = Region.Quebec, variants = listOf(Alternative("voiture", card = "car"))),
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        assertEquals(WordsNamed(mapOf("petit" to AlternativeTarget.Card("small")), mapOf("petit" to LinkedNoun("un petit / une petite"))), deck.namedBeside(tall))
        assertEquals("a card the deck names itself", mapOf("voiture" to LinkedNoun("une voiture")), deck.namedBeside(deck.get("char")!!).nouns)
        assertEquals("the regional word that points here", LinkedNoun("un char"), deck.taughtBeside("car").single().noun)
    }

    /** The noun « un brun » has no card, so « une brune » opens the adjective and still shows the noun. */
    @Test
    fun theOtherGenderOpensItsCardWithItsArticle() = runBlocking {
        val brunette = Entry(
            id = "brune", type = EntryType.Word, level = Level.B1, term = "brune", en = listOf("brunette"), pos = "nom", gender = Gender.Feminine,
            counterparts = listOf(Alternative("brun", gender = Gender.Masculine, card = "brun")),
        )
        val dark = Entry(id = "brun", type = EntryType.Word, level = Level.A1, term = "brun", en = listOf("dark-haired"), pos = "adjectif", feminine = listOf("brune"))
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(brunette, dark)))
        assertEquals(WordsNamed(mapOf("brun" to AlternativeTarget.Card("brun")), mapOf("brun" to LinkedNoun("un brun"))), deck.namedBeside(deck.get("brune")!!))
        assertEquals("it isn't another way to say it", emptyList<String>(), deck.answers.sameMeaning(brunette, "un brun"))
    }

    @Test
    fun aNounsCardIsTheOneOfItsGender() = runBlocking {
        val nouns = listOf(
            Entry(id = "tour", type = EntryType.Word, level = Level.A2, term = "tour", en = listOf("turn; tower"), pos = "nom", gender = Gender.Both),
            Entry(id = "moule", type = EntryType.Word, level = Level.B1, term = "moule", en = listOf("mould"), pos = "nom", gender = Gender.Masculine),
            Entry(id = "voile-f", type = EntryType.Word, level = Level.B1, term = "voile", en = listOf("sail"), pos = "nom", gender = Gender.Feminine),
            Entry(id = "voile-m", type = EntryType.Word, level = Level.B1, term = "voile", en = listOf("veil"), pos = "nom", gender = Gender.Masculine),
            Entry(id = "foutoir", type = EntryType.Word, level = Level.C1, term = "foutoir", en = listOf("mess"), pos = "nom", gender = Gender.Masculine, unlisted = true),
        )
        DeckInstaller(db).install(Deck(id = "extra", version = 1, name = "Extra", license = "CC BY-SA 4.0", entries = nouns))
        val own = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "moule", en = listOf("mussel"), pos = "nom", gender = Gender.Feminine))
        deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "voile", en = listOf("sail"), pos = "nom", gender = Gender.Feminine))

        val cards = deck.trainers.nounCards(listOf("tour", "moule", "voile", "foutoir", "maison"))
        assertEquals("tour", cards["tour" to NounGender.Masculine])
        assertEquals("tour", cards["tour" to NounGender.Feminine])
        assertEquals("moule", cards["moule" to NounGender.Masculine])
        assertEquals(own, cards["moule" to NounGender.Feminine])
        assertEquals("the deck's card comes before the learner's own", "voile-f", cards["voile" to NounGender.Feminine])
        assertEquals("voile-m", cards["voile" to NounGender.Masculine])
        assertEquals(emptySet<String>(), cards.keys.map { it.first }.filter { it == "foutoir" || it == "maison" }.toSet())
        assertEquals(mapOf(("voile" to NounGender.Feminine) to Level.B1, ("voile" to NounGender.Masculine) to Level.B1), deck.trainers.nounLevels(listOf("voile", "foutoir")))
    }

    /** What the brackets of a meaning say tells two words with the same English apart, and the typed word's own card counts too. */
    @Test
    fun theBracketsOfAMeaningTellWordsApart() = runBlocking {
        fun noun(term: String, vararg en: String, synonyms: List<String> = emptyList()) =
            Entry(id = "lx-$term", type = EntryType.Word, level = Level.A1, term = term, en = en.toList(), pos = "nom", gender = Gender.Masculine, synonyms = synonyms.map { Alternative(it) })
        val spring = noun("printemps", "spring (season)")
        val coil = noun("ressort", "spring (coil)", "resilience")
        val laboratory = noun("laboratoire", "laboratory")
        val beam = noun("faisceau", "beam (of light)")
        val shop = noun("magasin", "shop")
        val jack = noun("cric", "jack (for lifting a car)")
        val buddy = noun("chum", "buddy").copy(variants = listOf(Alternative("copain", card = "lx-copain")))
        val words = listOf(
            spring, coil, laboratory, beam, shop,
            noun("source", "source", "spring"), noun("poutre", "beam, girder"), noun("labo", "lab, laboratory", synonyms = listOf("laboratoire")),
            jack, noun("valet", "jack (in cards)"), noun("commerce", "trade", "shop, store"), noun("addition", "the bill, please"), noun("merci", "please"),
            buddy, noun("copain", "friend, boyfriend", synonyms = listOf("chum")), noun("épicerie", "grocery", "shop"),
            noun("perdant", "loose"), Entry(id = "lx-perdre", type = EntryType.Word, level = Level.A1, term = "perdre", en = listOf("to lose"), pos = "verbe"),
        )
        val fresh = memoryDatabase()
        try {
            DeckInstaller(fresh).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = words))
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            suspend fun check(typed: String, card: Entry) =
                AnswerChecker(formsOf = repo.answers.readingsOf(typed)).checkFrench(typed, card, Region.France, repo.answers.sameMeaning(card, typed), repo.answers.mixedUp(card, typed)).verdict
            assertEquals(Verdict.Wrong, check("le ressort", spring))
            assertEquals(Verdict.Wrong, check("le printemps", coil))
            assertEquals("a card isn't a car", Verdict.Wrong, check("le valet", jack))
            assertEquals("the card for « poutre » doesn't say which beam", Verdict.Close, check("la poutre", beam))
            // Only the later meaning of « commerce » is a shop, and only « labo » lists the other word.
            assertEquals(Verdict.SameEnglish, check("le commerce", shop))
            assertEquals(Verdict.SameEnglish, check("le labo", laboratory))
            assertEquals("without its accent too", Verdict.SameEnglish, check("une epicerie", shop))
            assertEquals("the card lists it", Verdict.Alternative, check("un copain", buddy))
            assertEquals("only the please is shared", emptyList<String>(), repo.answers.sameMeaning(words.first { it.term == "addition" }, "merci"))
            val isWord = repo.answers.isEnglishWord()
            assertTrue(isWord("trade") && !isWord("resilience"))
            assertTrue("a verb is typed with its to", isWord("loose") && isWord("to lose") && !isWord("to loose"))
        } finally {
            fresh.close()
        }
    }

    /** « Les clés sont-ils là ? » has the wrong pronoun, which only the noun's card can tell. */
    @Test
    fun aPronounInAQuestionTakesTheGenderOfItsNoun() = runBlocking {
        val fresh = memoryDatabase()
        try {
            val decks = ContentRepository(SourceAssets())
            // forms.json names the entries by these ids.
            fun noun(id: String, term: String, gender: Gender) =
                Entry(id = id, type = EntryType.Word, level = Level.A1, term = term, en = listOf("?"), gender = gender)
            val nouns = listOf(
                noun("lx-cle-noun", "clé", Gender.Feminine),
                noun("lx-enfant-noun", "enfant", Gender.Both),
                noun("lx-petit-noun", "petit", Gender.Masculine),
                noun("lx-avion-noun", "avion", Gender.Masculine),
            ) + Entry(id = "lx-petit-adj", type = EntryType.Word, level = Level.A1, term = "petit", en = listOf("small"), pos = "adjectif")
            DeckInstaller(fresh).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = nouns))
            val answers = DeckRepository(fresh, SettingsRepository(testSettingsStore()), decks).answers
            suspend fun check(typed: String, term: String) = AnswerChecker(genderOf = answers.gendersIn(typed))
                .checkFrench(typed, Entry(id = "s", type = EntryType.Sentence, level = Level.A1, term = term, en = listOf("?")), Region.France).verdict
            assertEquals(Verdict.Correct, check("Où mes clés sont-elles ?", "Où sont mes clés ?"))
            assertEquals(Verdict.Wrong, check("Où mes clés sont-ils ?", "Où sont mes clés ?"))
            assertEquals(Verdict.Correct, check("Où mes petites clés sont-elles ?", "Où sont mes petites clés ?"))
            assertEquals(Verdict.Wrong, check("L'avion est-elle parti ?", "L'avion est parti ?"))
            assertEquals("a noun of both genders", Verdict.Correct, check("Mes enfants dorment-ils ?", "Mes enfants dorment ?"))
        } finally {
            fresh.close()
        }
    }

    /** With the words of the real decks, which share English that no test would think of. */
    @Test
    fun anOppositeIsWrongOnBothCards() = runBlocking {
        val fresh = memoryDatabase()
        try {
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            repo.installBundledDecks()
            val words = repo.allEntries().filter { it.type != EntryType.Sentence && !it.unlisted }
            val byTerm = words.groupBy { it.term to it.pos }
            val pairs = words.flatMap { word ->
                word.antonyms.flatMap { opposite ->
                    val card = opposite.card?.let { repo.get(it) } ?: byTerm[opposite.term to word.pos]?.singleOrNull()
                    listOfNotNull(opposite.term to word, card?.let { word.term to it })
                }
            }.distinct()
            assertTrue("${pairs.size}", pairs.size > 1_000)
            val wrong = pairs.mapNotNull { (typed, card) ->
                val checker = AnswerChecker(formsOf = repo.answers.readingsOf(typed))
                val verdict = checker.checkFrench(typed, card, Region.France, repo.answers.sameMeaning(card, typed), repo.answers.mixedUp(card, typed)).verdict
                "${card.id}: « $typed » is $verdict".takeIf { verdict != Verdict.Wrong }
            }
            assertEquals(emptyList<String>(), wrong)
        } finally {
            fresh.close()
        }
    }

    /** The app adds the sentences of passed lessons only when this says the sentences deck came in. */
    @Test
    fun bundledDecksSayWhichOnesWereInstalled() = runBlocking {
        val fresh = memoryDatabase()
        try {
            val repo = DeckRepository(fresh, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
            val first = repo.installBundledDecks()
            assertTrue(first.toString(), DeckRepository.SENTENCES_DECK in first && "frequency" in first)
            assertEquals(emptyList<String>(), repo.installBundledDecks())
        } finally {
            fresh.close()
        }
    }

    @Test
    fun conjugationVerbsAreKeptUntilTheDecksChange() = runBlocking {
        val first = deck.trainers.conjugationVerbs(settings)
        assertEquals(setOf("parler", "finir"), first.map { it.infinitive }.toSet())
        // The verbs are decoded once; each call only picks the levels.
        assertSame(first.first(), deck.trainers.conjugationVerbs(settings).first())

        val a1 = deck.trainers.conjugationVerbs(settings.copy(levels = setOf(Level.A1)))
        assertEquals(listOf("parler"), a1.map { it.infinitive })
        assertSame(first.first { it.infinitive == "parler" }, a1.single())
        val every = deck.trainers.conjugationVerbs(settings.copy(levels = setOf(Level.C1)), allLevels = true)
        assertEquals(setOf("parler", "finir"), every.map { it.infinitive }.toSet())

        deck.invalidateCaches()
        val again = deck.trainers.conjugationVerbs(settings)
        assertNotSame(first.first(), again.first())
        assertEquals(first, again)
    }

    @Test
    fun conjugationVerbsMeanWhatTheLearnersRegionMeans() = runBlocking {
        val meal = listOf("to have lunch (France), to have breakfast (Québec)")
        deck.own.save(Entry(id = "", type = EntryType.Word, term = "déjeuner", en = meal, level = Level.A1, pos = "verbe"))
        deck.own.save(Entry(id = "", type = EntryType.Word, term = "luncher", en = listOf("to have lunch"), level = Level.A1, pos = "verbe"))
        val france = settings.copy(region = Region.France)
        val quebec = settings.copy(region = Region.Quebec)
        suspend fun gloss(s: Settings) = deck.trainers.conjugationVerbs(s).first { it.infinitive == "déjeuner" }.gloss
        assertEquals("to have lunch (France)", gloss(france))
        assertEquals("to have breakfast (Québec)", gloss(quebec))
        assertEquals(listOf("déjeuner"), deck.trainers.verbMeanings(france).sharing("to have lunch", "luncher"))
        assertEquals(emptyList<String>(), deck.trainers.verbMeanings(quebec).sharing("to have lunch", "luncher"))
    }

    @Test
    fun aTrainersPhrasesAreKeptUntilTheDecksChange() = runBlocking {
        fun phrase(type: EntryType, term: String, en: String) = Entry(id = term, type = type, level = Level.B1, term = term, en = listOf(en))
        suspend fun install(version: Int, vararg phrases: Entry) {
            DeckInstaller(db).install(Deck(id = "phrases", version = version, name = "Phrases", license = "CC BY-SA 4.0", entries = phrases.toList()))
            deck.invalidateCaches()
        }
        suspend fun terms(kind: PhraseKind) = deck.trainers.phraseItems(kind, Region.France).map { it.term }
        val bread = phrase(EntryType.Expression, "avoir du pain sur la planche", "to have a lot to do")
        val vain = phrase(EntryType.Construction, "avoir beau", "no matter how")
        install(1, bread, vain)
        val first = deck.trainers.phraseItems(PhraseKind.Expressions, Region.France)
        assertEquals(listOf(bread.term), first.map { it.term })
        assertEquals("each trainer has its own", listOf(vain.term), terms(PhraseKind.Constructions))
        assertSame(first, deck.trainers.phraseItems(PhraseKind.Expressions, Region.France))
        assertNotSame("so has each region", first, deck.trainers.phraseItems(PhraseKind.Expressions, Region.Quebec))

        install(2, bread, vain, phrase(EntryType.Idiom, "poser un lapin", "to stand someone up"))
        assertEquals(listOf(bread.term, "poser un lapin"), terms(PhraseKind.Expressions))
    }

    @Test
    fun wordFinderIsBuiltOnceForScreensOpenedTogether() = runBlocking {
        val markers = (1..4).map { async(Dispatchers.Default) { deck.finder.wordMarker() } }.awaitAll()
        markers.forEach { assertSame(markers.first(), it) }
        assertTrue(markers.first().lookup("parler").entries.any { it.id == "parler" })
    }

    @Test
    fun aWordsPageFindsTheTextsAndLessonsThatUseIt() = runBlocking {
        val marker = deck.finder.wordMarker()
        val texts = deck.finder.textUses()
        val reading = deck.content.reading().texts
        val lessons = deck.content.lessons().lessons
        val inTexts = reading.filter { t -> t.paragraphs.any { p -> marker.marks(p.fr).any { it.word.id == "maison" } } }.map { it.id }
        val inLessons = lessons.filter { l -> l.examples.any { e -> marker.marks(e.fr).any { it.word.id == "maison" } } }.map { it.id }
        assertTrue(inTexts.isNotEmpty() && inLessons.isNotEmpty())
        assertEquals(inTexts, texts.of("maison"))
        // A word card's page reads only the texts: the lessons are read once a grammar word's page asks.
        val lessonsRead = async(start = CoroutineStart.UNDISPATCHED) { deck.finder.lessonUses() }
        assertTrue(!lessonsRead.isCompleted)
        val inLessonUses = lessonsRead.await()
        assertEquals(inLessons, inLessonUses.of("maison"))
        // A grammar word's page lists them too.
        val de = marker.allGrammarWords().first { it.term == "de" }
        assertTrue(texts.of(de.id).isNotEmpty() && inLessonUses.of(de.id).isNotEmpty())
        assertSame(texts, deck.finder.textUses())
        assertSame(inLessonUses, deck.finder.lessonUses())
        deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "zorglub", en = listOf("gizmo")))
        assertNotSame(texts, deck.finder.textUses())
        assertNotSame(inLessonUses, deck.finder.lessonUses())
    }

    @Test
    fun smallWordsWithACardOfTheLearnersOwnAreKnown() = runBlocking {
        val words = listOf("parce que", "où", "mais")
        assertEquals(emptySet<String>(), deck.own.termsWithCard(words))
        deck.own.save(Entry(id = "", type = EntryType.Expression, level = Level.A1, term = "Parce que", en = listOf("because")))
        // The accent apart from its letter, as pasted from a PDF on a Mac.
        deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "ou\u0300", en = listOf("where")))
        assertEquals(setOf("parce que", "où"), deck.own.termsWithCard(words))
    }

    @Test
    fun aNewCardIsFoundByTheNextWordFinder() = runBlocking {
        val before = deck.finder.wordMarker()
        val id = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "zorglub", en = listOf("gizmo")))
        val after = deck.finder.wordMarker()
        assertNotSame(before, after)
        assertTrue(after.lookup("zorglub").entries.any { it.id == id })
        assertTrue(after.lookup("parler").entries.any { it.id == "parler" })
    }

    /** The page of a deleted card can still be saving the note typed on it. */
    @Test
    fun aNoteSavedAfterItsCardWasDeletedIsNotKept() = runBlocking {
        val id = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "zorglub", en = listOf("gizmo")))
        deck.saveNote(id, "from a comic")
        deck.saveNote("maison", "chez moi")
        assertEquals(mapOf(id to "from a comic", "maison" to "chez moi"), deck.notesFor(listOf(id, "maison")))

        deck.own.delete(id)
        deck.saveNote(id, "from a comic strip")
        assertEquals(listOf("maison"), db.notes().all().map { it.entryId })
    }

    /**
     * Strict accents in search decodes only the fields searched: it must give the same text as the
     * whole entry would, for every entry the app ships.
     */
    @Test
    fun theAccentedSearchTextReadsTheSameFieldsAsTheWholeEntry() {
        val content = ContentRepository(SourceAssets())
        var checked = 0
        for (file in content.bundledDecks()) {
            for (entry in DeckParser.parse(SourceAssets().read("deck/${file.file}")).entries) {
                val json = DeckParser.encodeEntry(entry)
                assertEquals(entry.id, SearchTexts.of(entry, accents = true), SearchTexts.accentedOf(json))
                checked++
            }
        }
        assertTrue(checked > 20_000)
    }

    /** The finder reads one field from the middle of each stored entry: it must be the entry's own, for every one there is. */
    @Test
    fun theWordFinderReadsThePartOfSpeechAsStored() = runBlocking {
        val shipped = ContentRepository(SourceAssets()).bundledDecks().flatMap { DeckParser.parse(SourceAssets().read("deck/${it.file}")).entries }
        val own = Entry(id = "own", type = EntryType.Word, level = Level.A1, term = "dire", en = listOf("he said \"pos\":\"x\""), pos = "n. m.")
        val entries = shipped.distinctBy { it.pos } + own + own.copy(id = "none", pos = null)
        db.entries().upsert(entries.map { it.toEntity("core", custom = false, now = 0) })
        val read = db.entries().markWords().associate { it.id to it.pos?.substringBefore('"') }
        for (e in entries) if (e.type != EntryType.Sentence) assertEquals(e.id, e.pos, read[e.id])
    }

    @Test
    fun anUnlistedWordIsNotFoundByItsSynonymsOrTags() {
        val word = Entry(id = "x", type = EntryType.Word, level = Level.B1, term = "vroude", en = listOf("squibbler"), synonyms = listOf(Alternative("zorglub")), tags = listOf("fréquence"))
        assertTrue(BrowseSearch("zorglub").isWhole(SearchTexts.of(word)))
        val unlisted = word.copy(unlisted = true)
        for (text in listOf(SearchTexts.of(unlisted), SearchTexts.accentedOf(DeckParser.encodeEntry(unlisted)))) {
            assertFalse(BrowseSearch("zorglub").matches(text))
            assertFalse(BrowseSearch("fréquence").matches(text))
            assertTrue(BrowseSearch("vroude").isWhole(text))
            assertTrue(BrowseSearch("squibbler").isWhole(text))
        }
        val sentence = Entry(
            id = "ls-x", type = EntryType.Sentence, level = Level.A1, term = "Tu veux du pain ?", en = listOf("Do you want some bread?"),
            synonyms = listOf(Alternative("Vous voulez du pain ?")), unlisted = true,
        )
        for (text in listOf(SearchTexts.of(sentence), SearchTexts.accentedOf(DeckParser.encodeEntry(sentence)))) {
            assertTrue(BrowseSearch("vous voulez du pain").matches(text))
        }
    }

    /**
     * A search typed while a card was being changed can still hold the texts read before the change:
     * the learner's own cards are kept only while they still match the card as stored.
     */
    @Test
    fun theAccentedTextOfAChangedCardIsNotKept() = runBlocking {
        val first = Entry(id = "", type = EntryType.Word, level = Level.B1, term = "zorglûb", en = listOf("what is it…?"))
        val id = deck.own.save(first)
        val before = deck.search.accented()
        val stored = deck.observeBrowseRows().first().first { it.id == id }.searchText
        assertEquals(SearchTexts.of(first, accents = true), before.of(id, stored))
        assertEquals(SearchTexts.of(deck.get("maison")!!, accents = true), before.of("maison", "anything"))

        val second = first.copy(id = id, en = listOf("gizmo"))
        deck.own.save(second)
        val changed = deck.observeBrowseRows().first().first { it.id == id }.searchText
        assertNull(before.of(id, changed))
        assertEquals(SearchTexts.of(second, accents = true), deck.search.accented().of(id, changed))
    }

    /** Text pasted from a PDF on a Mac has its accents apart from their letters. */
    @Test
    fun anOwnCardIsSavedWithItsAccentsJoined() = runBlocking {
        val id = deck.own.save(
            Entry(
                id = "", type = EntryType.Word, level = Level.B1, term = "e\u0301cureuil", en = listOf("squirrel"),
                examples = listOf(Example("L'e\u0301cureuil grimpe.", "The squirrel climbs.")), notes = "Vu a\u0300 Montre\u0301al",
            ),
        )
        val saved = deck.get(id)!!
        assertEquals("écureuil", saved.term)
        assertEquals("L'écureuil grimpe.", saved.examples.single().fr)
        assertEquals("Vu à Montréal", saved.notes)
        assertEquals(id, deck.own.idForTerm("écureuil"))
        assertEquals(id, deck.own.idForTerm("E\u0301cureuil "))
        assertTrue(deck.finder.wordMarker().lookup("écureuil").entries.any { it.id == id })
    }

    /**
     * The words that mean the same are read once and kept. A card saved while they are being read must
     * not leave the old list behind, or its French stays a wrong answer until another card is saved.
     */
    @Test
    fun aCardSavedWhileMeaningsAreReadStillCounts() = runBlocking {
        val read = CountDownLatch(1)
        val saved = CountDownLatch(1)
        val file = File(tempDir(), OuiDatabase.NAME)
        val slow = OuiDatabase.configure(Room.databaseBuilder<OuiDatabase>(file.absolutePath))
            .setDriver(PausingDriver("SELECT id, term, gloss, gender FROM entries") { read.countDown(); saved.await(10, TimeUnit.SECONDS) })
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val decks = DeckRepository(slow, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
        val finish = Entry(id = "finir", type = EntryType.Word, level = Level.A2, term = "finir", en = listOf("to finish"), pos = "verbe")
        DeckInstaller(slow).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(finish)))

        val card = async(Dispatchers.IO) { decks.answers.sameMeaning(finish) }
        assertTrue(withContext(Dispatchers.IO) { read.await(10, TimeUnit.SECONDS) })
        decks.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "zorgler", en = listOf("to finish")))
        saved.countDown()
        card.await()

        assertEquals(listOf("zorgler"), decks.answers.sameMeaning(finish))
        slow.close()
    }

    /** Pages ask on the main thread. With all the threads for longer work taken, a card that comes anyway was decoded there. */
    @Test
    fun noCardIsDecodedByTheThreadThatAsks() = runBlocking {
        val held = CountDownLatch(1)
        val busy = CountDownLatch(Runtime.getRuntime().availableProcessors().coerceAtLeast(2))
        val lanes = List(busy.count.toInt()) {
            launch(Dispatchers.Default) {
                busy.countDown()
                held.await(30, TimeUnit.SECONDS)
            }
        }
        busy.await(5, TimeUnit.SECONDS)
        val asked = listOf(async { deck.get("maison") }, async { deck.getAll(listOf("maison", "none"))["maison"] }, async { deck.observe("maison").first() })
        delay(300)
        val early = asked.count { it.isCompleted }
        held.countDown()
        lanes.joinAll()
        assertEquals(List(3) { "house" }, asked.awaitAll().map { it?.en?.single() })
        assertEquals("cards that came meanwhile", 0, early)
    }

    /** Calls [atEnd] once the first query that starts with [sql] has read its last row. */
    private class PausingDriver(
        private val sql: String,
        private val driver: SQLiteDriver = BundledSQLiteDriver(),
        private val atEnd: () -> Unit,
    ) : SQLiteDriver by driver {
        override fun open(fileName: String): SQLiteConnection {
            val connection = driver.open(fileName)
            return object : SQLiteConnection by connection {
                override fun prepare(sql: String): SQLiteStatement {
                    val statement = connection.prepare(sql)
                    if (!sql.startsWith(this@PausingDriver.sql)) return statement
                    return object : SQLiteStatement by statement {
                        override fun step(): Boolean = statement.step().also { if (!it) atEnd() }
                    }
                }
            }
        }
    }
}
