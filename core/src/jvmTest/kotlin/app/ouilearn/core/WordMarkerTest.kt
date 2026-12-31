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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.otherForms
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.ALSO_WRITTEN
import app.ouilearn.core.text.Expressions
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.GrammarWord
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.NOT_CONJUGATED
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.TAP_EXCEPTIONS
import app.ouilearn.core.text.TapException
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

class WordMarkerTest {
    private val small = WordMarker(
        listOf(
            MarkWord("tout", "tout", "all", Level.A1, "adverbe"),
            MarkWord("tout-a-fait", "tout à fait", "absolutely", Level.A2),
            MarkWord("ecole", "école", "school", Level.A1),
            MarkWord("aimer", "aimer", "to like", Level.A1, "verbe"),
            MarkWord("finir", "finir", "to finish", Level.A1, "verbe"),
            MarkWord("journal", "journal", "newspaper", Level.A2, "nom"),
            MarkWord("lever", "se lever", "to get up", Level.A1, "verbe"),
            MarkWord("aujourdhui", "aujourd'hui", "today", Level.A1),
            MarkWord("bien", "bien", "well", Level.A1),
            MarkWord("sur", "sûr", "sure", Level.A1),
            MarkWord("bien-sur", "bien sûr", "of course", Level.A1),
        ),
    )

    private fun found(text: String) = small.marks(text).map { text.substring(it.start, it.end) to it.word.id }

    @Test
    fun aWordOfManyPartsIsRead() {
        assertEquals(listOf("tout" to "tout"), found("ha" + "-ha".repeat(6_000) + " tout"))
    }

    @Test
    fun aLeftOutApostropheIsPutBack() {
        for ((typed, written) in listOf(
            "lecole" to "l'ecole", "Jaime lécole" to "j'aime l'école", "daujourdhui" to null, "l'école" to null, "tout" to null, "my" to null, "man" to null,
        )) {
            assertEquals(written, small.withApostrophes(typed), typed)
        }
    }

    @Test
    fun longestExpressionWins() {
        assertEquals(listOf("tout à fait" to "tout-a-fait"), found("C'est tout à fait ça."))
        assertEquals(listOf("Tout" to "tout"), found("Tout va bien ?").take(1))
    }

    @Test
    fun expressionsDoNotCrossPunctuation() {
        assertEquals(listOf("bien" to "bien", "Sûr" to "sur"), found("Très bien. Sûr ?"))
        assertEquals(listOf("bien sûr" to "bien-sur"), found("Oui, bien sûr."))
    }

    @Test
    fun elisionsArticlesAndApostrophes() {
        assertEquals(listOf("école" to "ecole"), found("Je vais à l'école."))
        assertEquals(listOf("aujourd’hui" to "aujourdhui"), found("aujourd’hui"))
        assertEquals(listOf("me lever" to "lever"), found("Je vais me lever."))
    }

    @Test
    fun franceAndQuebecSpacingFindTheSameWords() {
        val raw = "« Tu vas bien ? Bien sûr ! Tout à fait ; aujourd'hui : l'école. »"
        val expected = listOf("bien", "bien-sur", "tout-a-fait", "aujourdhui", "ecole")
        for (region in Region.entries) {
            val text = Punctuation.display(raw, region)
            assertEquals(expected, small.marks(text).map { it.word.id }, "$region: $text")
        }
    }

    @Test
    fun typographicApostrophesOpenTheSameCards() {
        val marker = bundledMarker()
        val deckDir = deckDir()
        val lines = Lessons.parse(File(deckDir, "lessons.json").readText()).lessons.flatMap { l -> l.examples.map { it.fr } } +
            Reading.parse(File(deckDir, "reading.json").readText()).texts.flatMap { t -> t.paragraphs.map { it.fr } }
        assertTrue(lines.count { '\'' in it } > 500)
        fun taps(text: String) = marker.tappable(text).map { Triple(it.start, it.end, it.word?.id) }
        for (line in lines) {
            if ('\'' in line) assertEquals(taps(line), taps(Punctuation.typographic(line)), line)
        }
    }

    @Test
    fun cardNotationIsReadLikeADictionary() {
        val marker = WordMarker(
            listOf(
                MarkWord("flemme", "avoir la flemme (de + infinitif)", "can't be bothered", Level.B1),
                MarkWord("prie", "je vous en prie / je t'en prie", "you're welcome", Level.A2),
                MarkWord("fusil", "être en (beau) fusil", "to be furious", Level.B2),
                MarkWord("tu-vous", "tu / vous", "you", Level.A1),
                MarkWord("faillir", "faillir + infinitif", "to almost do", Level.B2),
                MarkWord("enchante", "enchanté(e)", "pleased to meet you", Level.A1),
                MarkWord("autant", "(ne…) pas pour autant", "not for all that", Level.B2),
            ),
        )
        fun ids(text: String) = marker.marks(text).map { it.word.id }
        assertEquals(listOf("flemme"), ids("Ce soir, je vais avoir la flemme."))
        assertEquals(listOf("prie"), ids("Merci ! — Je t'en prie."))
        assertEquals(listOf("fusil"), ids("Il va être en beau fusil."))
        assertEquals(listOf("enchante"), ids("Enchantée !"))
        assertEquals(listOf("autant"), ids("Il n'a pas pour autant changé d'avis."))
        // Splitting or trimming a card never leaves a lone everyday word behind.
        assertEquals(emptyList(), ids("Tu viens, ou vous partez ? J'ai failli tomber."))
    }

    @Test
    fun regionalWordsNeverTakeAnEverydaySpelling() {
        val marker = WordMarker(
            listOf(
                MarkWord("lx-blond-adj", "blond", "fair, blond", Level.A2, "adjectif"),
                MarkWord("blonde-qc", "blonde", "girlfriend", Level.A2, "nom", regional = true),
                MarkWord("chum-qc", "chum", "boyfriend", Level.A2, "nom", regional = true),
            ),
        )
        assertEquals(listOf("lx-blond-adj", "chum-qc"), marker.marks("Elle est blonde. Mon chum arrive.").map { it.word.id })
    }

    @Test
    fun regularForms() {
        assertEquals(listOf("aime" to "aimer"), found("J'aime ça."))
        assertEquals(listOf("finissent" to "finir"), found("Ils finissent."))
        assertEquals(listOf("journaux" to "journal"), found("Les journaux"))
        assertEquals(listOf("Écoles" to "ecole"), found("Écoles"))
    }

    @Test
    fun commonWordsAreNotMistakenForRareNouns() {
        val marker = WordMarker(
            listOf(
                MarkWord("est", "est", "east", Level.A1),
                MarkWord("son", "son", "sound", Level.A2),
                MarkWord("ete", "été", "summer", Level.A2),
                MarkWord("livre", "livre", "book", Level.A2),
            ),
        )
        fun ids(text: String) = marker.marks(text).map { it.word.id }
        assertEquals(listOf("livre"), ids("Il est dans son livre."))
        assertEquals(listOf("est"), ids("Le vent vient de l'est."))
        assertEquals(listOf("son"), ids("Baisse le son, s'il te plaît."))
        assertEquals(emptyList(), ids("J'ai été malade."))
        assertEquals(listOf("ete"), ids("Cet été, on part."))
    }

    @Test
    fun articlesOnlyComeOffWholeWords() {
        val marker = WordMarker(
            listOf(
                MarkWord("seau", "seau", "bucket", Level.B2, "nom"),
                MarkWord("lame", "lame", "blade", Level.B1, "nom"),
                MarkWord("mai", "mai", "May", Level.B1, "nom"),
                MarkWord("parc", "parc", "park", Level.A2, "nom"),
            ),
        )
        assertEquals(emptyList(), marker.marks("Je vais au parc parce que mais tu me vois").map { it.word.id }.filter { it != "parc" })
    }

    @Test
    fun keepFilters() {
        val hard = small.marks("C'est tout à fait ça, aujourd'hui.") { it.level >= Level.A2 }
        assertEquals(listOf("tout-a-fait"), hard.map { it.word.id })
    }

    @Test
    fun grammarWordsAndUnknownWordsCanBeTapped() {
        val marker = WordMarker(
            listOf(MarkWord("habiter", "habiter", "to live", Level.A1, "verbe")),
            grammar = GrammarWords.markWords(
                listOf(
                    GrammarWord("à", "to, at"),
                    GrammarWord("je", "I", listOf("j'")),
                    GrammarWord("parce que", "because", listOf("parce qu'")),
                    GrammarWord("vous", "you"),
                ),
            ),
        )
        fun words(text: String) = marker.tappable(text).map { text.substring(it.start, it.end) to it.word?.term }
        assertEquals(
            listOf("Marie" to null, "habite" to "habiter", "à" to "à", "Montréal" to null),
            words("Marie habite à Montréal."),
        )
        // An elided word takes its apostrophe, and a grammar expression is one word to tap.
        assertEquals(listOf("J'" to "je", "habite" to "habiter", "parce qu'" to "parce que", "il" to null), words("J'habite parce qu'il…"))
        // A hyphenated word nobody knows as a whole is split; the « t » added for sound goes with the verb.
        assertEquals(listOf("habite-t" to "habiter", "vous" to "vous"), words("habite-t-vous"))
        // Grammar words are never deck words.
        assertEquals(listOf("habiter"), marker.marks("J'habite à Paris.").map { it.word.id })
    }

    @Test
    fun numbersOpenTheirCardsAndUnStaysTheArticle() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? {
            val found = marker.tappable(text).filter { text.substring(it.start, it.end).equals(word, ignoreCase = true) }
            return found.lastOrNull()?.word?.id
        }
        assertEquals("deux", id("Deux cafés, s'il vous plaît.", "Deux"))
        assertEquals("neuf-nine", id("Ma fille a neuf ans.", "neuf"))
        assertEquals("lx-neuf-adj", id("Il a un vélo neuf.", "neuf"))
        assertEquals("neuf-nine", id("Lisez le chapitre neuf.", "neuf"))
        assertEquals("lx-neuf-adj", id("Sa voiture est toute neuve, son vélo tout neuf.", "neuf"))
        assertEquals("lx-neuf-adj", id("Un appartement flambant neuf.", "neuf"))
        assertEquals("lx-neuf-adj", id("Rien de neuf ici.", "neuf"))
        assertEquals("neuf-nine", id("Rendez-vous à neuf heures.", "neuf"))
        assertEquals("neuf-nine", id("En tout neuf personnes sont venues.", "neuf"))
        assertEquals("cent-hundred", id("Deux cents personnes sont venues.", "cents"))
        assertEquals("vingt", id("Elle a quatre-vingts ans, pas vingt.", "vingt"))
        assertEquals("mille-thousand", id("Deux mille personnes ont signé.", "mille"))
        // « un » and « une » are the article, except after a number and « et ».
        assertEquals("grammar:un", id("Il a un frère.", "un"))
        assertEquals("grammar:une", id("Il est une heure.", "une"))
        assertEquals("un-one", id("Elle a vingt et un ans.", "un"))
        assertEquals("un-one", id("Il y a trente et une pages.", "une"))
        assertEquals("un-one", id("Les Mille et Une Nuits.", "Une"))
        assertEquals("un-one", id("Les Cent et Une Nuits.", "Une"))
        assertEquals("grammar:un", id("Lui et un ami.", "un"))
    }

    @Test
    fun aNounOpensItsCardAfterTheArticleItIsShownWith() {
        val marker = bundledMarker()
        fun ids(text: String) = marker.tappable(text).mapNotNull { it.word?.id }
        assertTrue("lx-eau-noun" in ids("Je voudrais de l'eau, s'il vous plaît."))
        assertTrue("lx-beurre-noun" in ids("Il reste du beurre."))
        assertTrue("lx-laine-noun" in ids("C'est de la laine."))
        assertTrue("lx-informatique-noun" in ids("Elle étudie l'informatique."))
    }

    @Test
    fun bundledFormsAndGrammarGiveTheRightMeaning() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? {
            val found = marker.tappable(text).firstOrNull { text.substring(it.start, it.end).trimEnd('\'', '’').equals(word, ignoreCase = true) }
            return found?.word?.id
        }
        assertEquals("lx-pas-adv", id("Je ne mange pas.", "pas"))
        assertEquals("lx-pas-noun", id("Il a fait un pas en avant.", "pas"))
        assertEquals("lx-etre-verb", id("Je suis ici.", "suis"))
        assertEquals("lx-aller-verb", id("Je suis allé au marché.", "suis allé"))
        assertEquals("lx-envoyer-verb", id("Oromase t'a envoyé.", "a envoyé"))
        assertEquals("lx-souvenir-verb", id("Souviens-toi de ce pêcheur.", "Souviens-toi"))
        assertEquals("lx-souvenir-verb", id("Il se souvient de tout.", "se souvient"))
        assertEquals("grammar:se", id("Il se croyait sage.", "se"))
        assertEquals("lx-croire-verb", id("Il se croyait sage.", "croyait"))
        assertEquals("independamment-de", id("Indépendamment de toute discrimination.", "Indépendamment de"))
        assertEquals("lx-aller-verb", id("Il va pleuvoir.", "va"))
        assertEquals("lx-etre-verb", id("J'ai été malade.", "ai été"))
        assertEquals("lx-ete-noun", id("Cet été, on part.", "été"))
        assertEquals("lx-porter-verb", id("Il porte un manteau.", "porte"))
        assertEquals("lx-porte-noun", id("Ferme la porte.", "porte"))
        assertEquals("lx-porter-verb", id("Je la porte.", "porte"))
        assertEquals("lx-etre-verb", id("Il est dans son livre.", "est"))
        assertEquals("grammar:son", id("Il est dans son livre.", "son"))
        assertEquals("grammar:dans", id("Il est dans son livre.", "dans"))
        assertEquals("lx-bon-adj", id("C'est une bonne idée.", "bonne"))
        assertEquals("lx-bon-adj", id("Choisis la bonne date.", "bonne"))
        assertEquals("lx-bonne-noun", id("Elle renvoya la bonne.", "bonne"))
        assertEquals("le-la-somme", id("Il pensait à la somme qu'elle demandait.", "somme"))
        assertEquals("lx-parfait-adj", id("C'est parfait.", "parfait"))
        assertEquals("lx-suivant-adj", id("Il partit l'été suivant.", "suivant"))
        assertEquals("lx-savoir-verb", id("Vous le saurez demain.", "saurez"))
        assertEquals("lx-princesse-noun", id("La princesse dort.", "princesse"))
        assertEquals("lx-veuve-noun", id("Une veuve vivait seule.", "veuve"))
        assertEquals("lx-nouveau-adj", id("Il a une nouvelle voiture.", "nouvelle"))
        assertEquals("lx-nouvelle-noun", id("Les nouvelles sont bonnes.", "nouvelles"))
        assertEquals("lx-nouvelle-noun", id("J'ai appris la nouvelle hier.", "nouvelle"))
        assertEquals("le-la-poste", id("La banque est en face de la poste.", "poste"))
        assertEquals("lx-pouvoir-noun", id("L'armée a pris le pouvoir.", "pouvoir"))
        assertEquals("lx-mal-noun", id("Le mal est fait.", "mal"))
        assertEquals("tp-avoir-mal-a", id("J'ai mal à la tête.", "ai mal à"))
        assertEquals("pas-mal", id("Ce n'est pas mal du tout.", "pas mal"))
        assertEquals("lx-meme-adj", id("Au même moment, elle est entrée.", "même"))
        assertEquals("lx-passe-noun", id("Il pense au passé.", "passé"))
        assertEquals("lx-aider-verb", id("Elle aide tout le monde.", "aide"))
        assertEquals("lx-pouvoir-verb", id("Je ne puis troubler sa boisson.", "puis"))
        assertEquals("lx-fermer-verb", id("Le magasin ferme à 17 h.", "ferme"))
        assertEquals("lx-ferme-noun", id("Elle vendit la ferme.", "ferme"))
        assertEquals("lx-etre-verb", id("Quel est ton numéro ?", "est"))
        assertEquals("lx-est-noun", id("Ils voyagent vers l'est.", "est"))
        assertEquals("lx-partir-verb", id("Elle est partie à huit heures.", "partie"))
        assertEquals("lx-arriver-verb", id("La tortue était déjà arrivée.", "arrivée"))
        assertEquals("lx-juste-adv", id("C'est juste une tache.", "juste"))
        assertEquals("lx-droit-adj", id("Il lui a pris le bras droit.", "droit"))
        assertEquals(null, id("J'habite à Paris.", "Paris"))
        assertEquals("lx-pari-noun", id("Ils ont fait des paris.", "paris"))
        assertEquals(null, id("Elle est allée voir Mme Forestier.", "Forestier"))
        assertEquals("grammar:son", id("Il parle de son livre.", "son"))
        assertEquals("lx-son-noun", id("Baisse le son, s'il te plaît.", "son"))
        assertEquals("grammar:pendant", id("Il a dormi pendant deux heures.", "pendant"))
        assertEquals("grammar:personne", id("Il n'y a personne.", "personne"))
        assertEquals("lx-personne-noun", id("C'est une personne gentille.", "personne"))
        assertEquals("lx-oeil-noun", id("Elle a les yeux bleus.", "yeux"))
        assertEquals("lx-beau-adj", id("Elle est belle.", "belle"))
        assertEquals("lx-pouvoir-verb", id("Pouvez-vous m'aider ?", "pouvez"))
        assertEquals("grammar:me", id("Pouvez-vous m'aider ?", "m"))
        assertEquals("grammar:parce que", id("Je reste parce qu'il pleut.", "parce qu"))
        assertEquals("il-pleut", id("Je reste parce qu'il pleut.", "il pleut"))
        assertEquals("grammar:de", id("Merci d'être venu.", "d"))
        // The two halves of a negation are one meaning, and the verb between them keeps its own.
        assertEquals("grammar:ne... que", id("L'homme n'est qu'un roseau.", "n"))
        assertEquals("lx-etre-verb", id("L'homme n'est qu'un roseau.", "est"))
        assertEquals("grammar:ne... que", id("L'homme n'est qu'un roseau.", "qu"))
        assertEquals("grammar:ne... que", id("Il n'allait que rarement en ville.", "n"))
        assertEquals("lx-aller-verb", id("Il n'allait que rarement en ville.", "allait"))
        assertEquals("grammar:ne... que", id("Il n'allait que rarement en ville.", "que"))
        assertEquals("grammar:ne... guère", id("La vérité ne perce guère jusqu'aux hommes.", "guère"))
        assertEquals("grammar:ne... point", id("Il n'y a point de hasard.", "point"))
        assertEquals("il-y-a", id("Il n'y a point de hasard.", "y a"))
        assertEquals("grammar:ne... plus", id("Je ne veux plus partir.", "ne"))
        assertEquals("lx-vouloir-verb", id("Je ne veux plus partir.", "veux"))
        // A negation that is an expression of its own stays one unit; any other verb keeps its own meaning.
        assertEquals("n-avoir-qu-a", id("Tu n'as qu'à venir demain.", "n'as qu'à"))
        assertEquals("n-avoir-qu-a", id("Il n'avait qu'à faire attention.", "n'avait qu'à"))
        assertEquals("ne-faire-que", id("Il ne fait que dormir.", "ne fait que"))
        assertEquals("ce-n-est-que", id("Ce n'est qu'à minuit qu'il est rentré.", "Ce n'est qu"))
        assertEquals("il-n-y-a-que", id("Il n'y a que toi qui comprends.", "Il n'y a que"))
        assertEquals("il-n-y-a-qu-a", id("Il n'y a qu'à demander.", "Il n'y a qu'à"))
        // The same expressions in another tense, while a plain « il n'avait que » stays ne… que around avoir.
        assertEquals("il-n-y-a-que", id("Il n'y avait que toi.", "Il n'y avait que"))
        assertEquals("il-n-y-a-qu-a", id("Il n'y aura qu'à attendre.", "Il n'y aura qu'à"))
        assertEquals("ce-n-est-que", id("Ce n'était qu'un rêve.", "Ce n'était qu"))
        assertEquals("lx-avoir-verb", id("Il n'avait que dix ans.", "avait"))
        assertEquals("grammar:ne... plus que", id("Elle ne mange plus que des légumes.", "plus"))
        assertEquals("grammar:ne... plus que", id("Elle ne mange plus que des légumes.", "que"))
        assertEquals("lx-manger-verb", id("Elle ne mange plus que des légumes.", "mange"))
        assertEquals("grammar:parce que", id("Il reste parce qu'il pleut.", "parce qu"))
        assertEquals("grammar:afin de", id("Elle étudie afin d'apprendre.", "afin d"))
        assertEquals("grammar:venir de", id("Il vient de partir.", "vient de"))
        assertEquals("grammar:être en train de", id("Je suis en train de lire.", "suis en train de"))
        assertEquals("il-y-a", id("Il y a du soleil.", "il y a"))
        assertEquals("grammar:il y avait", id("Il y avait du soleil.", "il y avait"))
        assertEquals("avoir-beau", id("Il a eu beau essayer.", "a eu beau"))
        assertEquals("se-rendre-compte", id("Je me rends compte d'une erreur.", "me rends compte d"))
        // A grammar word after avoir is not a participle agreeing in the plural: « plus » is not « plu ».
        assertEquals("lx-avoir-verb", id("J'ai plus de temps que toi.", "ai"))
        assertEquals("lx-manger-verb", id("La pomme, il l'a mangée.", "a mangée"))
        // « au plus » (at most) is not the superlative « au plus jeune ».
        assertEquals("lx-jeune-adj", id("Il donna un chat au plus jeune.", "jeune"))
        // The context rules leave these alone: a comparative, an object pronoun before an infinitive,
        // an adjective before a name or a noun, an adjective after « être ».
        assertEquals("lx-plus-adv", id("C'est la plus belle.", "plus"))
        assertEquals("lx-avoir-verb", id("Il pensait l'avoir mérité.", "avoir"))
        assertEquals("lx-manger-verb", id("Il cueille une pomme pour la manger.", "manger"))
        assertEquals("lx-dire-verb", id("Il veut le dire.", "dire"))
        assertEquals("lx-avoir-verb", id("Elle me l'offrait après l'avoir trempé.", "avoir"))
        assertEquals("lx-lever-noun", id("Il attendait un froid moins vif après le lever de la lune.", "lever"))
        assertEquals("lx-rose-noun", id("Je voudrais que la rose Fût encore au rosier.", "rose"))
        assertEquals("lx-voisin-noun", id("Ma voisine est bavarde.", "voisine"))
        assertEquals("lx-mieux-adv", id("Le bon sens est la chose du monde la mieux partagée.", "mieux"))
        assertEquals("lx-juste-adj", id("La juste et glorieuse révolution.", "juste"))
        assertEquals("lx-pouvoir-noun", id("Comment a-t-il aucun pouvoir sur vous ?", "pouvoir"))
        assertEquals("lx-vieux-adj", id("Un de ces vieux coupés noctambules.", "vieux"))
        assertEquals("lx-present-adj", id("La présente loi entre en vigueur.", "présente"))
        assertEquals("le-la-poste", id("Pourquoi voulez-vous ce poste ?", "poste"))
        assertEquals("le-la-livre", id("C'est le meilleur livre que j'aie lu.", "livre"))
        assertEquals("lx-lit-noun", id("Il lui a donné un bon lit.", "lit"))
        assertEquals("lx-etre-verb", id("Le premier est content.", "est"))
        assertEquals("lx-remarquer-verb", id("Il est parti sans que personne ne le remarque.", "remarque"))
        assertEquals("lx-reporter-verb", id("On pourrait éventuellement reporter la réunion.", "reporter"))
        assertEquals("lx-souper-verb", id("Mon chum vient souper ce soir.", "souper"))
        assertEquals("lx-public-adj", id("Il surexcitait l'esprit public.", "public"))
        assertEquals("lx-politique-adj", id("Le but de toute association politique.", "politique"))
        assertEquals("lx-francais-adj", id("Elle parle français et anglais.", "français"))
        assertEquals("orbite", id("Le satellite est en orbite basse.", "orbite"))
        assertEquals("grammar:lui", id("Ne le lui dis pas.", "lui"))
        assertEquals("lx-fatigue-adj", id("Il était tellement fatigué qu'il s'est endormi.", "fatigué"))
        assertEquals("lx-saint-noun", id("Une cause plus sainte à défendre.", "sainte"))
        assertEquals("lx-bien-adv", id("Ça vous va très bien.", "bien"))
        assertEquals("lx-fort-adv", id("Ne parlez pas trop fort.", "fort"))
        assertEquals("grammar:se", id("Il s'est fâché sans raison.", "s"))
        assertEquals("lx-tenir-verb", id("Pourvu que je tienne jusqu'à l'aube.", "tienne"))
        assertEquals("lx-bon-adj", id("Il lui a donné un bon lit.", "bon"))
        assertEquals("lx-incroyable-adj", id("Il a appris une nouvelle incroyable.", "incroyable"))
        assertEquals("lx-etre-verb", id("Ma robe encore en est toute embaumée.", "est"))
        assertEquals("lx-parler-verb", id("Il faut en parler.", "parler"))
        assertEquals("lx-rester-verb", id("Il en reste deux.", "reste"))
        assertEquals("lx-calme-adj", id("Il faut qu'il soit calme.", "calme"))
        assertEquals("lx-anglais-noun", id("Je suis anglais.", "anglais"))
        assertEquals("lx-petit-adj", id("Le petit Frantz arrive.", "petit"))
        assertEquals("lx-petit-adj", id("Il fait un petit somme.", "petit"))
        assertEquals("le-la-somme", id("Il fait un petit somme.", "somme"))
        assertEquals("lx-droit-noun", id("Par le même droit, il parle.", "droit"))
        assertEquals("en-bas", id("Il habite en bas.", "en bas"))
        assertEquals("lx-partir-verb", id("Elle est partie hier.", "partie"))
        assertEquals("lx-faire-verb", id("Ils ont été faits ici.", "faits"))
        assertEquals("d-une-part-d-autre-part", id("D'une part, c'est cher ; d'autre part, c'est loin.", "d'autre part"))
    }

    @Test
    fun aNounNotAConjugatedVerbAfterDeANumberOrAnAdjective() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        assertEquals("lx-bois-noun", id("Une petite église de bois.", "bois"))
        assertEquals("lx-boire-verb", id("Je bois de l'eau.", "bois"))
        assertEquals("grammar:son", id("Il fait venir ses enfants près de son lit.", "son"))
        assertEquals("le-la-livre", id("J'ai acheté trois livres.", "livres"))
        assertEquals("le-la-livre", id("J'ai autant de livres que toi.", "livres"))
        assertEquals("lx-livrer-verb", id("On vous livre demain.", "livre"))
        assertEquals("marche-walk", id("Une heure de marche tous les matins.", "marche"))
        assertEquals("lx-marcher-verb", id("Elle marche vite.", "marche"))
        assertEquals("passe-pass", id("Il a fait une belle passe.", "passe"))
        assertEquals("lx-ecrit-noun", id("Il n'y a que les petits hommes qui redoutent les petits écrits.", "écrits"))
        assertEquals("lx-casser-verb", id("Il n'a rien de cassé.", "cassé"))
        assertEquals("lx-partir-verb", id("Elle a envie de partir.", "partir"))
        // The new cards beside the word that had their id's spelling: « marché », « bête » the animal.
        assertEquals("le-la-critique", id("La décision a entraîné de nombreuses critiques.", "critiques"))
        assertEquals("critique-critical", id("La situation est critique.", "critique"))
        assertEquals("lx-critiquer-verb", id("Il critique tout.", "critique"))
        assertEquals("bete-stupid", id("Que tu es bête !", "bête"))
        assertEquals("lx-bete-noun", id("La pauvre bête avait faim.", "bête"))
        assertEquals("cote-coast", id("Nous avons passé l'été sur la côte.", "côte"))
        assertEquals("tache-stain", id("Il y a une tache sur ta chemise.", "tache"))
        // « mal » after avoir is pain unless a participle follows; « ne pas » comes before an infinitive.
        assertEquals("lx-mal-adv", id("J'ai mal dormi cette nuit.", "mal"))
        assertEquals("lx-mal-noun", id("J'ai mal.", "mal"))
        assertEquals("lx-avoir-verb", id("Je m'en veux de ne pas l'avoir aidé.", "avoir"))
        assertEquals("lx-vivre-verb", id("Je vis à Montréal depuis deux ans.", "vis"))
    }

    @Test
    fun aVerbAfterItsSubjectWhenAnObjectFollows() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        assertEquals("lx-critiquer-verb", id("Le journal critique le gouvernement.", "critique"))
        assertEquals("critique-critical", id("Il faut garder l'esprit critique.", "critique"))
        assertEquals("critique-critical", id("Une situation critique pour le pays.", "critique"))
        assertEquals("lx-desservir-verb", id("Ce train dessert les grandes villes de la région.", "dessert"))
        assertEquals("lx-calme-adj", id("C'est une rue calme la nuit.", "calme"))
        // « l'un » is a pronoun, so the word after it is not its noun.
        assertEquals("lx-passer-verb", id("L'un passe, l'autre reste.", "passe"))
        assertEquals("lx-mal-noun", id("C'est un moindre mal.", "mal"))
    }

    /** As a Mac sends them from the name of a file, and some keyboards as they are typed. */
    @Test
    fun anAccentApartFromItsLetterFindsTheSameWords() {
        val marker = bundledMarker()
        val apart = "\u0301"
        for ((typed, whole) in listOf("e${apart}te$apart" to "été", "a\u0300 co\u0302te$apart" to "à côté", "se le\u0300ve" to "se lève")) {
            val found = marker.lookup(typed)
            assertTrue(found.entries.isNotEmpty(), whole)
            assertEquals(marker.lookup(whole).entries.map { it.id }, found.entries.map { it.id }, whole)
        }
    }

    @Test
    fun aFormNoListGivesIsWorkedOut() {
        val marker = bundledMarker(topics = true)
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        // Literary forms in the reading texts that Lexique's film subtitles don't have.
        for ((form, verb) in listOf(
            "égarèrent" to "lx-egarer-verb", "confiât" to "lx-confier-verb", "empêchât" to "lx-empecher-verb", "excusât" to "lx-excuser-verb",
            "habituât" to "lx-habituer-verb", "jouât" to "lx-jouer-verb", "savonna" to "lx-savonner-verb", "rhabilla" to "lx-rhabiller-verb",
            "peigna" to "lx-peigner-verb", "poudra" to "lx-poudrer-verb", "mandai" to "lx-mander-verb", "accommodions" to "lx-accommoder-verb",
            "dénouait" to "lx-denouer-verb", "flanquaient" to "lx-flanquer-verb", "perlaient" to "lx-perler-verb", "ridait" to "lx-rider-verb",
            "méritassiez" to "lx-meriter-verb", "rendîtes" to "lx-rendre-verb", "envolâmes" to "lx-envoler-verb", "souvînt" to "lx-souvenir-verb",
            "entre-tuèrent" to "lx-entretuer-verb",
        )) {
            assertEquals(verb, marker.tappable(form).single().word?.id, form)
            assertEquals(listOf(verb), marker.lookup(form).whole.map { it.id }, form)
        }
        // Search finds them typed without accents, and from their first letters.
        assertEquals(listOf("lx-egarer-verb"), marker.lookup("egarerent").whole.map { it.id })
        assertEquals(listOf("lx-rendre-verb"), marker.lookup("rendites").whole.map { it.id })
        assertTrue("lx-amputer-verb" in marker.lookup("amputass").entries.map { it.id })
        // The regular plural or feminine of a word the lists give.
        assertEquals("lx-acabit-noun", id("Des gens de tous acabits.", "acabits"))
        assertEquals("lx-poete-noun", id("Deux poétesses.", "poétesses"))
        assertEquals("lx-cotele-adj", id("Une veste côtelée.", "côtelée"))
        assertEquals("lx-nietzscheen-adj", id("Des idées nietzschéennes.", "nietzschéennes"))
        // A verb form after the card spelled the same.
        assertEquals("lx-visa-noun", id("Il me faut un visa.", "visa"))
        assertEquals(listOf("lx-minerai-noun", "lx-miner-verb"), marker.lookup("minerai").whole.map { it.id })
        // Words the decks don't have, a foreign word, and a name inside a sentence.
        assertEquals(null, id("On a commandé des tapas.", "tapas"))
        assertEquals(null, id("Les frimas de l'hiver.", "frimas"))
        assertEquals(null, id("I love chocolate.", "chocolate"))
        assertEquals("lx-cerner-verb", id("Les gendarmes cernèrent la maison.", "cernèrent"))
        assertEquals(null, id("Le village de Cernèrent est loin.", "Cernèrent"))
        assertEquals("lx-cerner-verb", id("Cernèrent-ils la maison ?", "Cernèrent"))
    }

    @Test
    fun everyLookAlikeIsStillAFormOfAVerb() {
        val deckDir = deckDir()
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val made = listOf("core.json", "frequency.json", "topics.json")
            .flatMap { DeckParser.parse(File(deckDir, it).readText()).entries }
            .filter { it.pos.orEmpty().startsWith("verb") }
            .flatMapTo(HashSet()) { FrenchConjugator.wordForms(it.term) }
        for (word in NOT_CONJUGATED) {
            assertTrue(word in made, "$word: no verb of the decks makes it; remove it")
            assertTrue(word !in forms.forms, "$word: forms.json lists it now; remove it")
        }
    }

    @Test
    fun aVerbAfterQuiAndVitBeforeAPlace() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        assertEquals("lx-clocher-verb", id("Il y a quelque chose qui cloche.", "cloche"))
        assertEquals("lx-cloche-noun", id("On entend une cloche.", "cloche"))
        assertEquals("lx-garder-verb", id("L'histoire d'une famille qui garde un secret.", "garde"))
        assertEquals("lx-compter-verb", id("Le bonheur est ce qui compte vraiment.", "compte"))
        assertEquals("lx-vivre-verb", id("Il vit à Paris.", "vit"))
        assertEquals("lx-vivre-verb", id("C'est mon cousin qui vit au Canada.", "vit"))
        assertEquals("lx-vivre-verb", id("Quoiqu'il soit riche, il vit simplement.", "vit"))
        assertEquals("lx-voir-verb", id("Il vit un corbeau bien embarrassé.", "vit"))
        assertEquals("lx-voir-verb", id("Quand elle vit sa bague, elle fut bien étonnée.", "vit"))
        // What was seen comes after the place, or an object stands before « vit ».
        for (seen in listOf(
            "Il vit là une occasion.", "Il vit en elle une amie.", "Il vit encore une fois la mer.", "Il vit dans ses yeux une grande peur.",
            "Il vit au loin une lumière.", "Il s'arrêta et vit à ses pieds un chien.", "Il le vit en rêve.", "Elle nous vit dans le jardin.",
            "Elle se retourna et vit dans l'ombre deux oreilles courtes.", "Il vit encore la mer.",
        )) assertEquals("lx-voir-verb", id(seen, "vit"), seen)
        for (lives in listOf(
            "Elle vit à Paris avec une amie.", "Il vit à Lyon trois mois par an.", "Il vit à Paris depuis un an.", "Elle vit encore chez ses parents.",
            "Il vit ici le jour et travaille la nuit.", "Il vit en France la semaine.", "Tout flatteur vit aux dépens de celui qui l'écoute.",
            "Il vit seul à la campagne.", "Elle vit dans une maison où il y a un jardin.",
            "Je sais où elle vit.", "Où vit ton frère ?", "La tortue vit longtemps.", "Elle vit avec une amie.", "Elle vit avec simplicité.",
            "Elle vit avec passion chaque instant.", "Il vit avec courage sa maladie.",
        )) assertEquals("lx-vivre-verb", id(lives, "vit"), lives)
        for (saw in listOf("Elle vit avec horreur que la porte était ouverte.", "Il vit avec surprise son frère entrer.", "Il vit très bien que tout était fini.")) {
            assertEquals("lx-voir-verb", id(saw, "vit"), saw)
        }
        assertEquals("lx-avoir-verb", id("Il nie l'avoir vu.", "avoir"))
        assertEquals("lx-drole-adj", id("C'est un drôle de truc.", "drôle"))
        assertEquals("lx-revoir-verb", id("Il revit son père à la gare.", "revit"))
        assertEquals("lx-suer-verb", id("Il sue à grosses gouttes.", "sue"))
    }

    @Test
    fun aParticipleBeforeParIsTheVerb() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        assertEquals("lx-animer-verb", id("La tragédie languit si elle n'est animée par les passions.", "animée"))
        assertEquals("lx-eclairer-verb", id("Des salles éclairées par de hautes torchères de bronze.", "éclairées"))
        assertEquals("lx-anime-adj", id("Une conversation animée.", "animée"))
        assertEquals("lx-fatigue-adj", id("Je suis fatigué.", "fatigué"))
        // The noun is the first reading of these.
        assertEquals("lx-ecrire-verb", id("Des livres écrits par des femmes.", "écrits"))
        assertEquals("lx-conduire-verb", id("Des enfants conduits par leur mère.", "conduits"))
        assertEquals("lx-ecrit-noun", id("Il classe ses écrits par ordre de date.", "écrits"))
        assertEquals("lx-contenir-verb", id("Les mots contenus dans ce texte sont simples.", "contenus"))
        assertEquals("lx-recu-noun", id("J'ai deux reçus dans mon sac.", "reçus"))
        assertEquals("lx-gorgee-noun", id("Je bois une seconde gorgée.", "gorgée"))
        assertEquals("lx-second-adj", id("Donne-moi une seconde chance.", "seconde"))
        assertEquals("lx-seconde-noun", id("Attends une seconde.", "seconde"))
        assertEquals("lx-seconde-noun", id("Chaque seconde compte.", "seconde"))
        assertEquals("lx-durer-verb", id("Un match de football dure 90 minutes.", "dure"))
        assertEquals("lx-durer-verb", id("Le voyage dure deux heures.", "dure"))
        for (long in listOf("une heure", "des heures", "moins d'une heure", "un peu plus de 90 minutes", "trois ou quatre jours", "longtemps", "plus longtemps que prévu", "de longues heures", "au moins deux heures", "jusqu'à midi")) {
            assertEquals("lx-durer-verb", id("La fête dure $long.", "dure"), long)
            assertEquals("lx-durer-verb", id("Les fêtes durent $long.", "durent"), long)
        }
        assertEquals("lx-durer-verb", id("Combien de temps dure le film ?", "dure"))
        for (had in listOf("partir", "un jour quitter la ville", "attendre une heure", "longtemps se taire")) {
            assertEquals("lx-devoir-verb", id("Ils durent $had.", "durent"), had)
        }
        assertEquals("lx-durer-verb", id("Les cours durent deux heures pour finir à midi.", "durent"))
        for (hard in listOf("Une épreuve dure en temps de guerre.", "Une journée dure et une nuit blanche.", "Une terre dure en hiver.")) {
            assertEquals("lx-dur-adj", id(hard, "dure"), hard)
        }
        for (hard in listOf("est dure.", "est dure depuis son départ.", "est plus dure depuis deux ans.", "était dure tout le temps.")) {
            assertEquals("lx-dur-adj", id("La vie $hard", "dure"), hard)
        }
        assertEquals("lx-douter-verb", id("J'en doute.", "doute"))
        assertEquals("lx-charger-verb", id("Elle s'en charge.", "charge"))
        assertEquals("lx-voiture-noun", id("Viens avec nous en voiture.", "voiture"))
        assertEquals("lx-charge-noun", id("Je pars avec elle en charge des bagages.", "charge"))
        assertEquals("lx-ordinaire-noun", id("D'ordinaire, il arrive tôt.", "ordinaire"))
        assertEquals("lx-ordinaire-adj", id("Il n'y a rien d'ordinaire ici.", "ordinaire"))
        assertEquals("lx-ordinaire-adj", id("C'est quelque chose d'ordinaire.", "ordinaire"))
        assertEquals("lx-ordinaire-adj", id("Il n'y a rien que d'ordinaire dans tout cela.", "ordinaire"))
        assertEquals("lx-ordinaire-noun", id("Il est plus gai que d'ordinaire.", "ordinaire"))
        assertEquals("lx-tacher-verb", id("Tâche d'être à l'heure.", "tâche"))
        assertEquals("lx-tacher-verb", id("Tâche de dormir un peu.", "tâche"))
        assertEquals("lx-tache-noun", id("La tâche d'être mère n'est pas facile.", "tâche"))
        assertEquals("lx-degenerer-verb", id("La discussion a vite dégénéré.", "dégénéré"))
        assertEquals("lx-tourner-verb", id("Elle reste là, la tête tournée du côté de la montagne.", "tournée"))
    }

    @Test
    fun aParticipleThatIsAlsoAnAdjectiveOffersBoth() {
        val marker = bundledMarker()
        fun ids(text: String, word: String): Pair<String?, String?> =
            marker.tappable(text).let { words -> words.firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) } ?: error("$text ${words.map { it.text }}") }
                .let { it.word?.id to it.other?.id }
        val adjective = "lx-deplace-adj" to "lx-deplacer-verb"
        assertEquals(adjective, ids("Ce commentaire est déplacé.", "déplacé"))
        assertEquals(adjective, ids("Une remarque déplacée.", "déplacée"))
        assertEquals(adjective, ids("Le vase est déplacé.", "déplacé"))
        assertEquals("lx-fatigue-adj" to "lx-fatiguer-verb", ids("Je suis fatigué.", "fatigué"))
        // The sentence leaves no doubt here.
        assertEquals("lx-deplacer-verb" to null, ids("J'ai vite déplacé le vase.", "déplacé"))
        assertEquals("lx-deplacer-verb" to null, ids("Le vase a été déplacé hier.", "déplacé"))
        assertEquals("lx-deplacer-verb" to null, ids("Il s'est déplacé.", "déplacé"))
        assertEquals("lx-animer-verb" to null, ids("Elle est animée par les passions.", "animée"))
        assertEquals("lx-ecrire-verb" to null, ids("Le professeur écrit une phrase au tableau.", "écrit"))
        assertNull(ids("Elle est partie.", "partie").second)
        assertNull(ids("Une grande maison.", "grande").second)
        assertNull(ids("Il est calme.", "calme").second)
    }

    @Test
    fun aParticipleAfterEteIsTheVerbWhereTheAdjectiveMeansSomethingElse() {
        val marker = bundledMarker()
        fun word(text: String, form: String): String? = marker.tappable(text).first { it.text == form }.word?.id
        // Raised, borrowed, founded, treated, removed, and hit, not high, stilted, justified, well-groomed, secluded, and moved.
        assertEquals("lx-elever-verb", word("Elle a été élevée à la campagne.", "élevée"))
        assertEquals("lx-emprunter-verb", word("Le livre a été emprunté hier.", "emprunté"))
        assertEquals("lx-fonder-verb", word("La ville a été fondée en 1608.", "fondée"))
        assertEquals("lx-soigner-verb", word("Il a été soigné à l'hôpital.", "soigné"))
        assertEquals("lx-retirer-verb", word("La tumeur a été retirée hier.", "retirée"))
        assertEquals("lx-toucher-verb", word("La ville a été touchée hier.", "touchée"))
        // The adjective without « été », and where both mean the same.
        assertEquals("lx-eleve-adj", word("Le prix est élevé.", "élevé"))
        assertEquals("lx-blesse-adj", word("Il a été blessé hier.", "blessé"))
        assertEquals("lx-anime-adj", word("Le débat a été animé.", "animé"))
        assertEquals("lx-animer-verb", word("Le débat a été animé par une journaliste.", "animé"))
    }

    @Test
    fun aWordInAntAfterEnOrBeforeItsObjectIsTheVerb() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        assertEquals("lx-imposer-verb", id("Le régime s'est fait très impopulaire en imposant le vin.", "imposant"))
        assertEquals("lx-etouffer-verb", id("Il conserve à son maître, étouffant ses soupirs, une fidélité constante.", "étouffant"))
        assertEquals("lx-vivre-verb", id("En vivant à Lyon pendant deux ans.", "vivant"))
        assertEquals("lx-courir-verb", id("Elle est tombée, et je suis parti en courant.", "courant"))
        assertEquals("lx-courant-noun", id("La tempête a provoqué des coupures de courant.", "courant"))
        assertEquals("lx-imposant-adj", id("C'est un bâtiment imposant.", "imposant"))
        assertEquals("lx-etouffant-adj", id("Il fait un temps étouffant.", "étouffant"))
        assertEquals("lx-vivant-adj", id("Il est encore vivant.", "vivant"))
        assertEquals("lx-barbant-adj", id("C'est vrai que c'est barbant la rhéologie.", "barbant"))
        // « les » is the object of « attend », so « brillant » has no object of its own.
        assertEquals("lx-brillant-adj", id("Un étudiant brillant les attend.", "brillant"))
        assertEquals("lx-claquer-verb", id("Il est sorti, claquant la porte.", "claquant"))
    }

    @Test
    fun eachRegionsWordOpensItsOwnCard() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        assertEquals("week-end", id("Le week-end, je dors.", "week-end"))
        assertEquals("fin-de-semaine", id("En fin de semaine, je dors.", "fin de semaine"))
        assertEquals("cellulaire", id("J'ai oublié mon cell à la maison.", "cell"))
        // The 1990 reform's spelling, with no hyphen.
        assertEquals("week-end", id("Un weekend calme.", "weekend"))
        assertEquals("week-end", id("Les weekends sont courts.", "weekends"))
        assertEquals("lx-pique-nique-noun", id("On fait un piquenique dimanche.", "piquenique"))
        assertEquals("lx-connaitre-verb", id("Je voudrais connaitre la réponse.", "connaitre"))
        assertEquals("lx-oignon-noun", id("Une soupe aux ognons.", "ognons"))
        assertEquals("lx-evenement-noun", id("C'est un grand évènement.", "évènement"))
        assertEquals("lx-ile-noun", id("Une ile au milieu du lac.", "ile"))
        // Fogg's servant is not a master key.
        assertEquals(null, id("Le lendemain, Passepartout est allé voir le pasteur.", "Passepartout"))
        assertEquals("lx-passe-partout-noun", id("Il ouvre avec un passepartout.", "passepartout"))
        // One card for both spellings, whichever it has as its word.
        assertEquals("lx-baseball-noun", id("Il joue au base-ball.", "base-ball"))
        assertEquals("lx-basket-ball-noun", id("Elle regarde un match de basketball.", "basketball"))
        assertEquals("lx-plateforme-noun", id("Le train part de cette plate-forme.", "plate-forme"))
        assertEquals("lx-extraterrestre-noun", id("Il croit aux extra-terrestres.", "extra-terrestres"))
        assertEquals("lx-chariot-noun", id("Elle pousse un charriot.", "charriot"))
        assertEquals("lx-entretuer-verb", id("Ils s'entre-tuent.", "s'entre-tuent"))
        assertEquals("lx-entretuer-verb", id("Ils vont s'entre-tuer.", "s'entre-tuer"))
    }

    @Test
    fun aGlossaryTermIsMatchedToItsWordOnlyAsADictionaryForm() {
        val marker = bundledMarker()
        assertEquals("lx-repartir-verb", marker.dictionaryWord("repartir")?.id)
        assertEquals("lx-faner-verb", marker.dictionaryWord("se faner")?.id)
        assertEquals("lx-aviser-verb", marker.dictionaryWord("s'aviser de")?.id)
        assertEquals("lx-convenir-verb", marker.dictionaryWord("convenir de")?.id)
        assertEquals("lx-embaumer-verb", marker.dictionaryWord("embaumé")?.id)
        assertEquals("lx-fleau-noun", marker.dictionaryWord("fléau")?.id)
        // A form copied from the text is not a dictionary form, and a phrase or a grammar word is no single word.
        assertEquals(null, marker.dictionaryWord("fût"))
        assertEquals(null, marker.dictionaryWord("eûtes"))
        assertEquals(null, marker.dictionaryWord("trouvai"))
        assertEquals(null, marker.dictionaryWord("avoir part à"))
        assertEquals(null, marker.dictionaryWord("que"))
    }

    @Test
    fun everyTapExceptionIsNeededAndWorks() {
        val plain = bundledMarker()
        val plainRules = bundledMarker(exceptions = emptyList())
        // The app's marker has the topic cards too, and some exceptions open one.
        val withTopics = bundledMarker(topics = true)
        val withTopicsRules = bundledMarker(exceptions = emptyList(), topics = true)
        for (e in TAP_EXCEPTIONS) {
            val topic = e.card.startsWith("tp-")
            val marker = if (topic) withTopics else plain
            val rulesOnly = if (topic) withTopicsRules else plainRules
            assertTrue(e.example.lowercase().contains(e.phrase.replace("[", "").replace("]", "").lowercase()), "${e.phrase}: not in its example")
            assertTrue(e.why.isNotBlank(), "${e.phrase}: says no why")
            fun idIn(m: WordMarker) = m.marks(e.example).firstOrNull { e.example.substring(it.start, it.end).equals(e.word, ignoreCase = true) && phraseAt(e, it.start) }?.word?.id
            assertEquals(e.card, idIn(marker), "${e.phrase}: the example doesn't open ${e.card}")
            assertTrue(idIn(rulesOnly) != e.card, "${e.phrase}: the rules already open ${e.card}; remove the exception")
        }
    }

    private fun phraseAt(e: TapException, start: Int): Boolean =
        e.example.lowercase().indexOf(e.phrase.replace("[", "").replace("]", "").lowercase()).let { it >= 0 && start >= it }

    @Test
    fun expressionsOnlyMatchWhereTheyMeanIt() {
        val marker = bundledMarker()
        fun ids(text: String) = marker.marks(text).map { text.substring(it.start, it.end).lowercase() to it.word.id }
        assertTrue(("de plus" to "de-plus") in ids("De plus, il n'est pas cher."))
        assertTrue(ids("Il n'y a rien de plus humiliant.").none { it.second == "de-plus" })
        assertTrue(ids("C'est la dernière fois que je vous fais la classe.").none { it.second == "une-fois-que" })
        assertTrue(ids("Une fois que tu as fini, appelle-moi.").any { it.second == "une-fois-que" })
        assertTrue(ids("Je préfère partir tôt, quitte à attendre à l'aéroport.").none { it.second == "s-attendre-a" })
        assertTrue(ids("Il m'a demandé si j'étais libre.").none { it.second == "se-demander-si" })
        assertTrue(ids("Je me demandais si tu viendrais.").any { it.second == "se-demander-si" })
        assertTrue(ids("Il travaillait à mettre au net les comptes.").none { it.second == "se-mettre-a" })
        assertTrue(ids("Elle se mit à rire.").any { it.second == "se-mettre-a" })
        assertTrue(ids("Je ne pense pas que ce soit possible.").none { it.second == "que-ce-soit" })
        assertTrue(ids("Que ce soit en train ou en avion, c'est long.").any { it.second == "que-ce-soit" })
        assertTrue(("écœurante" to "lx-ecoeurant-adj") in ids("Ce mélange a une odeur écœurante."))
        assertTrue(ids("Je te tiens au courant.").none { it.second == "tenir-a" })
        assertTrue(ids("Quel rapport peut-il avoir à ma situation ?").none { it.second == "avoir-a-infinitif" })
        assertTrue(ids("En allant à la poste, j'ai vu Paul.").none { it.second == "s-en-aller" })
    }

    /** Constructions made of small words, which stand next to each other in plenty of other sentences. */
    @Test
    fun constructionsOnlyMatchWhereTheyMeanIt() {
        val marker = bundledMarker()
        val used = listOf(
            "etre-a-infinitif" to "Ce travail peut être à refaire.",
            "venir-a-infinitif" to "L'argent pourrait venir à manquer.",
            "penser-a-infinitif" to "Il faut penser à ne pas oublier les clés.",
            "demander-de" to "Il faut lui demander de le faire.",
            "ca-fait-que-duree" to "Ça fait trois ans que j'habite ici.",
            "un-tel-que" to "Il y avait un tel bruit que personne ne dormait.",
            "que-de" to "Que de monde !",
            "que-ne" to "Que ne le disiez-vous plus tôt !",
            "et-si-imparfait" to "Et si on allait au cinéma ?",
            "des-plus" to "L'accueil a été des plus chaleureux.",
            "n-etait" to "N'était son accent, on le croirait d'ici.",
            "pour-avoir-participe" to "Il a été puni pour avoir menti.",
            "c-est-a-qui" to "C'est à qui criera le plus fort.",
            "se-passer-de" to "Je peux me passer de voiture.",
            "se-faire-a" to "Elle s'est faite à cette idée.",
            "le-meme-que" to "Le même jour que toi.",
            "que-de" to "Mon Dieu, que de souvenirs !",
            "que-ne" to "Ah ! que ne peut-on revenir en arrière ?",
            "des-plus" to "Ce fut une soirée des plus réussies.",
            "des-plus" to "Ce repas n'est pas des plus légers.",
            "se-passer-de" to "Ça se passe de commentaires.",
            "s-en-vouloir-de" to "Tu t'en veux d'avoir crié ?",
            "s-en-vouloir-de" to "Nous nous en voulons de l'avoir cru.",
            "se-servir-de" to "Nous nous servons de cet outil.",
            "se-servir-de" to "Vous vous êtes servis de la voiture ?",
            "se-servir-de" to "Il est venu nous parler sans se servir de ses notes.",
            "il-reste" to "Il reste du pain.",
            "il-reste" to "Il reste encore deux jours.",
            "il-reste" to "Il reste 3 places.",
            "il-faut-infinitif" to "Il faut vraiment partir.",
            "il-appartient-a" to "Il appartient au juge de décider.",
            "il-incombe-a" to "Il incombe à l'employeur de le prouver.",
            "le-fait-de" to "Le fait que tu sois là m'aide.",
            "faire-en-sorte-que" to "Fais en sorte d'arriver à l'heure.",
            "etre-content-de" to "Elle est contente de te voir.",
            "etre-content-de" to "Elles sont contentes que tu viennes.",
            "etre-oblige-de" to "Nous avons été obligés de partir.",
            "etre-cense" to "Elle est censée travailler.",
            "fort-de" to "Forts de cette victoire, ils avancent.",
            "comme-si" to "Il parle comme s'il savait tout.",
            "se-demander-si" to "Je me demande s'ils viennent.",
            "il-faut-que" to "Il fallait qu'elle parte.",
            "il-faut-que" to "Faut-il que je vienne ?",
            "il-est-temps-de" to "Il était grand temps d'agir.",
            "il-s-agit-de" to "Il s'agissait d'une erreur.",
            "il-suffit-de" to "Il suffirait d'un mot.",
            "ce-n-est-que" to "Ce ne fut qu'un cri.",
            "il-n-y-a-que" to "Il n'y aura que des légumes.",
            "ca-fait-que-duree" to "Ça faisait dix ans qu'il vivait là.",
            "ce-n-est-pas-la-peine" to "C'est pas la peine de crier.",
            "encore-faut-il" to "Encore fallait-il le savoir.",
            "c-est-a-qui" to "C'était à qui arriverait le premier.",
            "c-est-a-toi-de" to "C'est à vous de choisir.",
            "il-m-arrive-de" to "Il lui arrivait de pleurer.",
            "il-me-tarde-de" to "Il nous tarde de vous voir.",
            "il-incombe-a" to "Il vous incombe de répondre.",
            "il-ne-reste-plus-qu-a" to "Il ne me reste plus qu'à signer.",
            "a-ta-place" to "À votre place, j'appellerais un médecin.",
            "tu-devrais" to "Vous devriez dormir.",
            "tu-ferais-mieux-de" to "Il ferait mieux de se taire.",
            "passer-son-temps-a" to "On a passé notre temps à attendre.",
            "quel-que-soit" to "Quelles que soient vos raisons, venez.",
            "le-premier-a" to "Elle a été la première à me féliciter.",
            "pour-avoir-participe" to "Il est mort pour avoir trop bu.",
            "pour-avoir-participe" to "Elle s'excuse pour être arrivée en retard.",
            "que-ne" to "Que n'ai-je écouté vos conseils !",
            "vivement" to "Vivement qu'on parte !",
            "manquer-de" to "Ne manquez pas de visiter le vieux port.",
            "ne-pas-tarder-a" to "Elle n'a pas tardé à comprendre.",
            "ne-pas-savoir-quoi" to "Je sais pas quoi dire.",
            "ne-pas-cesser-de" to "Elle n'a cessé de pleurer.",
            "ne-pas-pouvoir-s-empecher" to "Je n'ai jamais pu m'empêcher de rire.",
            "empecher-de" to "Tu ne peux pas m'empêcher de partir.",
            "en-etre-reduit-a" to "Elle en est réduite à mendier.",
            "en-venir-a" to "J'en suis venu à le croire.",
            "en-profiter-pour" to "On en a profité pour voir des amis.",
            "etre-a-infinitif" to "Ce dossier est à rendre lundi.",
            "avoir-a-infinitif" to "J'ai à vous parler.",
            "venir-a-infinitif" to "S'il venait à pleuvoir, on annulerait.",
            "tenir-a" to "Je tiens à vous remercier.",
            "tenir-a" to "Elle tient à toi.",
            "servir-de" to "Cette boîte me sert de table de nuit.",
            "se-voir-infinitif" to "Il s'est vu refuser l'entrée.",
            "se-laisser-infinitif" to "Elle se laisse convaincre.",
            "se-faire-infinitif" to "Je me suis fait livrer une pizza.",
            "avoir-besoin-de" to "Avez-vous besoin d'aide ?",
            "avoir-l-intention-de" to "As-tu l'intention de rester ?",
            "vouloir-que" to "Que voulez-vous que je fasse ?",
            "se-depecher-de" to "Dépêchons-nous de partir.",
            "se-servir-de" to "Servez-vous de vos mains.",
            "des-plus" to "Il s'est montré des plus aimables.",
            "se-rendre-compte" to "Vous vous rendez compte ?",
            "le-fait-de" to "Le fait que Napoléon ait perdu change tout.",
            "il-est-temps-de" to "Il est temps que Paul vienne.",
            "ne-faire-que" to "Il n'a fait que pleurer.",
            "finir-par" to "Tu vas finir par te faire mal.",
            "faute-de" to "Le magasin a fermé faute de clients.",
            "quelque-chose-de" to "Je n'ai rien vu, quelque chose d'ordinaire.",
            "il-reste" to "Il restera deux places.",
            "hors-de-question" to "C'est hors de question !",
            "hors-de-question" to "Il était hors de question de partir.",
            "pas-question" to "Pas question !",
            "pas-question-de" to "Pas question de partir !",
            "rien-a-faire" to "J'ai tout essayé, rien à faire.",
            "ou-est" to "Dis-moi où est la gare.",
            "plutot-que" to "Je prends le train plutôt que la voiture.",
            "vu-que" to "On rentre, vu qu'il pleut.",
            "fr-trop-bien" to "C'était trop bien !",
            "attention-a" to "Fais bien attention à toi.",
            "bonne-journee" to "Je vous souhaite une bonne journée.",
            "etre-sur-de" to "Je suis très sûr de moi.",
            "d-habitude" to "Comme d'habitude, il est en retard.",
            "tout-le-temps" to "J'ai tout le temps faim.",
            "on-y-va" to "Allez, on y va !",
            "ca-suffit" to "Ça suffit comme ça !",
            "tomber-amoureux" to "Elle est tombée amoureuse de lui.",
            "tomber-malade" to "Ils sont tombés malades en vacances.",
            "faire-confiance" to "Fais-moi confiance, tout ira bien.",
            "coup-de-main" to "Donne-moi un coup de main.",
            "se-calmer-le-pompon" to "Calmez-vous le pompon !",
            "s-en-mordre-les-doigts" to "Elle s'en est mordu les doigts.",
        )
        val lookalikes = listOf(
            "etre-a-infinitif" to listOf("Il doit être au bout de la rue.", "Elle veut être à Paris.", "Il doit être à Lyon pour travailler.", "C'est à toi.", "Il est à Alger.", "Je suis à 28 par heure.", "C'est à partir de lundi.", "C'est à partir d'ici que ça monte.", "C'est à dire que je viens."),
            "venir-a-infinitif" to listOf("Il faut venir au point de rendez-vous.", "Tu peux venir à midi.", "Il veut venir à Paris voir sa mère.", "Elle vient à Montréal."),
            "penser-a-infinitif" to listOf("Elle aime penser à Paul.", "Il faut penser au lendemain.", "Elle doit penser à Paul avant de partir."),
            "demander-de" to listOf("Je vais demander des nouvelles."),
            "ca-fait-que-duree" to listOf("Ça fait trois euros.", "Ça fait plaisir de voir que tu vas mieux.", "Ça fait partie des choses que j'aime."),
            "un-tel-que" to listOf("Je n'ai jamais vu un tel homme.", "Un tel succès, je pense que personne n'y croyait.", "Une telle maison n'est qu'un rêve."),
            "que-de" to listOf("Il a moins d'amis que de livres.", "Il y a plus de clients que de places !", "Que des mensonges !", "Que de l'eau, merci."),
            "et-si-imparfait" to listOf("Et si tu viens, on sera cinq.", "Et si tu viens, tu manges avec nous ?"),
            "des-plus" to listOf("C'est une des plus grandes villes du pays.", "Voici une liste des plus grandes villes."),
            "n-etait" to listOf("Il n'était pas là.", "Ce livre, je crois, n'était pas cher."),
            "pour-avoir-participe" to listOf("Il travaille pour avoir du temps libre."),
            "c-est-a-qui" to listOf("C'est à qui ?", "C'est à qui le tour ?"),
            "se-passer-de" to listOf("Voilà ce qui se passe d'habitude.", "Nous passons de bonnes vacances.", "L'action se passe de nos jours.", "Passez-vous de bonnes vacances ?", "Tout se passe de travers."),
            "que-ne" to listOf("Il est plus fort que ne le croyait son père !", "Que n'importe qui puisse entrer, c'est grave."),
            "s-en-vouloir-de" to listOf("Elle m'en veut d'avoir oublié.", "Je t'en veux de m'avoir menti."),
            "se-servir-de" to listOf("Cette boîte me sert de table.", "Nous servons des repas chauds.", "Ce canapé nous sert de lit."),
            "se-demander-si" to listOf("Vous me demandez si c'est vrai."),
            "il-reste" to listOf("Il reste calme.", "Il reste chez nous.", "Il reste le plus fort.", "Il restera quinze jours chez nous.", "Il resta 4 semaines à Rome."),
            "il-faut-infinitif" to listOf("Il faut absolument que tu viennes."),
            "il-appartient-a" to listOf("Ce livre est vieux, il appartient à mon frère."),
            "le-fait-de" to listOf("C'est le fait du hasard.", "Elle le fait que pour l'argent."),
            "le-temps-de" to listOf("Le temps de cuisson est de vingt minutes."),
            "sauf-a" to listOf("C'est ouvert tous les jours, sauf à Noël."),
            "avoir-tout-pour" to listOf("Il a tout pour lui."),
            "changer-de" to listOf("Il va changer des pneus.", "Je dois changer de la monnaie."),
            "manquer-de-nom" to listOf("Il ne faut pas manquer des cours.", "Elle ne peut manquer de venir."),
            "quelque-chose-de" to listOf("Rapportez-moi quelque chose de vos voyages."),
            "si-seulement" to listOf("Je viendrai si seulement tu m'invites."),
            "en-avoir-pour" to listOf("J'en ai pour toi aussi.", "Il en a pour les enfants."),
            "se-faire-a" to listOf("Le paiement, ça se fait à la caisse.", "Il se fait à manger."),
            "on-ne-peut-plus" to listOf("On ne peut plus entrer.", "On ne peut plus rien faire."),
            "ce-n-est-pas-que" to listOf("Ce n'est pas que pour toi."),
            "servir-de" to listOf("Je vais servir des fruits.", "Il sert de la soupe.", "Il sert d'abord les enfants."),
            "se-mettre-a" to listOf("Elle se met à l'aise."),
            "avoir-a-infinitif" to listOf("Il a à peine mangé."),
            "tenir-a" to listOf("Il tient à la main un livre.", "Je le tiens à distance.", "Il faut tenir à jour le registre."),
            "ne-pas-pouvoir-s-empecher" to listOf("Tu ne peux pas m'empêcher de partir."),
            "se-voir-infinitif" to listOf("Je suis content de te voir.", "Il me voit partir."),
            "se-faire-infinitif" to listOf("Il se fait tard.", "Ne me fais pas attendre."),
            "vouloir-que" to listOf("Ne veut-il que du pain ?"),
            "ne-faire-que" to listOf("Ils ne sont faits que pour ça.", "L'incendie n'a fait que des dégâts matériels.", "Tu ne fais que des bêtises."),
            "faute-de" to listOf("C'est une faute de frappe.", "Il a fait une grosse faute d'orthographe."),
            "de-peur-que" to listOf("Il y a eu plus de peur que de mal."),
            "trouver-que" to listOf("Il se trouve que je le connais."),
            "bien-que" to listOf("Il faut bien que je mange.", "C'est très bien que tu viennes.", "J'espère bien que tu viendras."),
            "vivement" to listOf("Je souhaite vivement que tu viennes."),
            "finir-par" to listOf("On va finir par un café."),
            "en-etre-a" to listOf("Il en est au moins sûr.", "Il s'en fut à toute bride.", "Tout en étant à l'origine du projet, elle se tait."),
            "il-y-a" to listOf("Il y a pensé toute la nuit.", "Il n'y a pas pensé.", "Il n'y a plus que nous."),
            "il-y-a-et" to listOf("Il y avait du monde."),
            "pas-question-de" to listOf("Ce n'est pas question de goût."),
            "s-attendre-a" to listOf("Attendez-vous à la gare ?"),
            "rien-a-faire" to listOf("Tu n'auras presque rien à faire."),
            "ou-est" to listOf("La ville où est la gare est grande."),
            "plutot-que" to listOf("Je crois plutôt que tu as tort."),
            "vu-que" to listOf("On n'a jamais vu qu'elle."),
            "fr-trop-bien" to listOf("Elle est trop bien élevée."),
            "attention-a" to listOf("Il dort sans prêter attention à ces bruits."),
            "bonne-journee" to listOf("Ce fut une bonne journée."),
            "bonne-nuit" to listOf("Après une bonne nuit, je suis frais."),
            "etre-sur-de" to listOf("L'avion est très sûr.", "Les rues seraient plus sûres."),
            "d-habitude" to listOf("C'est une question d'habitude.", "Il veut changer d'habitude."),
            "tout-le-temps" to listOf("Il regrettait tout le temps perdu.", "Tu as tout le temps."),
            "on-y-va" to listOf("On y va en voiture.", "Quand on y va, il pleut."),
            "ca-suffit" to listOf("Ça suffit pour deux."),
        )
        assertTrue(bundledMarker(topics = true).marks("Elle fait ses courses le samedi.").any { it.word.id == "tp-faire-les-courses" })
        for ((id, text) in used) assertTrue(marker.marks(text).any { it.word.id == id }, "$id isn't found in « $text »")
        for ((id, texts) in lookalikes) for (text in texts) assertTrue(marker.marks(text).none { it.word.id == id }, "$id is found in « $text »")
    }

    /** « pas », « plus », « très », and a few more words can stand inside an expression, and keep their own cards there. */
    @Test
    fun anExpressionIsReadAroundTheWordsInsideIt() {
        val marker = bundledMarker()
        fun opened(text: String) = marker.tappable(text).joinToString(" ") { "${text.substring(it.start, it.end)}=${it.word?.id}" }
        fun assertOpens(text: String, expected: String) = assertTrue(expected in opened(text), "« $text »: ${opened(text)}")

        assertOpens("Je n'ai pas besoin de toi.", "n'=grammar:ne ai=avoir-besoin-de pas=lx-pas-adv besoin de=avoir-besoin-de")
        assertOpens("J'ai très envie de dormir.", "ai=avoir-envie-de très=lx-tres-adv envie de=avoir-envie-de")
        assertOpens("Je n'ai plus besoin de rien.", "n'=grammar:ne... plus ai=avoir-besoin-de plus=grammar:ne... plus besoin de=avoir-besoin-de")
        assertOpens("Il ne faut pas que tu partes.", "Il=il-faut-que ne=grammar:ne faut=il-faut-que pas=lx-pas-adv que=il-faut-que")
        assertOpens("Je ne veux plus que tu viennes.", "ne=grammar:ne... plus veux=vouloir-que plus=grammar:ne... plus que=vouloir-que")
        assertOpens("Il n'y a plus de lait.", "Il=il-y-a n'=grammar:ne... plus y a=il-y-a plus=grammar:ne... plus")
        assertOpens("Il ne reste plus de pain.", "Il=il-reste ne=grammar:ne... plus reste=il-reste plus=grammar:ne... plus")
        assertOpens("Je n'ai pas du tout envie de sortir.", "ai=avoir-envie-de pas=lx-pas-adv")
        assertOpens("Je n'ai pas du tout envie de sortir.", "tout=pas-du-tout envie de=avoir-envie-de")
        assertOpens("N'as-tu pas besoin d'aide ?", "as-tu=avoir-besoin-de pas=lx-pas-adv besoin d'=avoir-besoin-de")
        assertOpens("Elle n'avait jamais eu très peur de lui.", "avait=avoir-peur-de jamais=lx-jamais-adv eu=avoir-peur-de très=lx-tres-adv peur de=avoir-peur-de")
        assertOpens("Je ne me suis pas rendu compte de l'heure.", "me suis=se-rendre-compte pas=lx-pas-adv rendu compte de=se-rendre-compte")
        assertOpens("Ce n'est pas à toi de décider.", "Ce=c-est-a-toi-de n'=grammar:ne est=c-est-a-toi-de pas=lx-pas-adv à toi de=c-est-a-toi-de")

        // A trainer's gap takes the expression whole, with what stands inside it.
        val mark = marker.marks("J'ai très envie d'un café.").single { it.word.id == "avoir-envie-de" }
        assertEquals("ai très envie d", "J'ai très envie d'un café.".substring(mark.start, mark.end).trimEnd('\''))

        // The same words, where leaving one out would make another phrase of them.
        val apart = listOf(
            "ne-faire-que" to "Je ne fais pas que travailler.",
            "vouloir-que" to "Elle ne veut plus que dormir.",
            "vouloir-que" to "Je ne veux pas que du pain.",
            "il-faut-que" to "Il ne faut que deux heures.",
            "il-faut-que" to "Il ne faut plus que deux jours.",
            "il-reste" to "Il ne reste plus que toi.",
            "il-reste" to "Il ne reste pas chez nous.",
            "servir-de" to "Il ne sert pas de vin.",
            "se-passer-de" to "Il ne se passe pas de jour sans qu'il appelle.",
            "etre-a-infinitif" to "Elle n'est pas à Paris.",
            "grammar:venir de" to "Il ne vient pas de Paris.",
            "grammar:le long de" to "C'est l'os le plus long du corps.",
        )
        for ((id, text) in apart) assertTrue(marker.tappable(text).none { it.word?.id == id }, "$id is found in « $text »")
        for (text in listOf("du tout", "du tout du tout", "pas", "il ne", "ne plus", "très très très")) marker.tappable(text)
    }

    /** Lines of everyday French where a rule of the finder applies, each beside one where the same words mean something else. */
    @Test
    fun everydayLinesOpenTheExpressionTheyMean() {
        val marker = bundledMarker(topics = true)
        fun opened(text: String) = marker.tappable(text).joinToString(" ", prefix = " ", postfix = " ") { "${text.substring(it.start, it.end)}=${it.word?.id}" }
        val found = listOf(
            "J'ai encore faim." to "ai=j-ai-faim encore=lx-encore-adv faim=j-ai-faim",
            "Il est souvent en retard." to "est=etre-en-retard souvent=lx-souvent-adv en retard=etre-en-retard",
            "Es-tu sûr ?" to "Es-tu sûr=etre-sur-de",
            "Avez-vous faim ?" to "Avez-vous faim=j-ai-faim",
            "Vous avez soif ?" to "avez soif=avoir-soif",
            "Tu as froid ?" to "as froid=avoir-froid",
            "J'ai eu très chaud." to "ai eu=avoir-chaud très=lx-tres-adv chaud=avoir-chaud",
            "Il fait trop froid." to "Il fait=il-fait-froid trop=lx-trop-adv froid=il-fait-froid",
            "Elle est de mauvaise humeur." to "est de mauvaise humeur=de-mauvaise-humeur",
            "Débranche-le." to "Débranche=lx-debrancher-verb",
            "C'est une amie anglaise." to "anglaise=lx-anglais-noun",
            "A-t-elle raison ?" to "A-t-elle raison=avoir-raison",
            "Tu m'en veux ?" to "m'=grammar:me en veux=en-vouloir-a",
            "Il va m'en vouloir." to "m'=grammar:me en vouloir=en-vouloir-a",
            "Je lui en ai voulu." to "lui=grammar:lui en ai voulu=en-vouloir-a",
            "J'en veux à mon frère." to "en veux à=en-vouloir-a",
            "Il me casse les pieds." to "casse les pieds=casser-les-pieds",
            "Il s'en prend à son frère." to "s'en prend à=s-en-prendre-a",
            "Elle m'a posé un lapin." to "a posé un lapin=poser-un-lapin",
            "Il fait confiance à son frère." to "fait confiance à=faire-confiance",
            "Je suis tombé amoureux de Paris." to "suis tombé amoureux de=tomber-amoureux",
            "En ce qui me concerne, je reste." to "En ce qui me concerne=en-ce-qui-concerne",
            "Il me faut du pain." to "Il me faut=il-faut-infinitif",
            "Il te suffit de demander." to "Il te suffit de=il-suffit-de",
            "Les arbres sont en fleurs." to "en fleurs=en-fleur",
            "C'est perdre son temps." to "perdre son temps=perdre-son-temps",
            "Je donne ma langue au chat." to "donne ma langue au chat=donner-sa-langue-au-chat",
            "Ne perds pas ton temps." to "perds=perdre-son-temps pas=lx-pas-adv ton temps=perdre-son-temps",
            "Les enfants font leur lit." to "font leur lit=faire-son-lit",
            "Vous faites vos devoirs." to "faites vos devoirs=faire-ses-devoirs",
            "Elle a fait mon lit." to "a fait=lx-faire-verb",
            "Elles viennent toutes les deux." to "toutes les deux=tous-les-deux",
            "Elle va faire mon lit." to "faire=lx-faire-verb",
            "Peux-tu faire mon lit ?" to "faire=lx-faire-verb",
            "Ma sœur va faire mon lit." to "faire=lx-faire-verb",
            "Il va falloir retrousser nos manches." to "retrousser nos manches=retrousser-ses-manches",
            "Il est temps de faire nos valises." to "faire nos valises=faire-sa-valise",
            "Il m'aide à faire mes devoirs." to "faire mes devoirs=faire-ses-devoirs",
            "Je vous promets de faire mon lit." to "faire mon lit=faire-son-lit",
            "Pense à faire ton lit." to "faire ton lit=faire-son-lit",
            "Il vient tous les deux ou trois jours." to "deux=deux ou=grammar:ou trois=trois jours=lx-jour-noun",
            "Ils partent tous les deux à trois heures." to "tous les deux=tous-les-deux",
            "Ils vont tous les deux à Paris." to "tous les deux=tous-les-deux",
            "Qu'est-ce que tu fais semblant de lire ?" to "fais semblant=faire-semblant",
            "Il me regarde de haut en bas." to "de haut en bas=de-haut-en-bas",
            "Il m'a fait un tour." to "tour=le-la-tour",
            "Des tripes à la mode de Caen." to "mode=le-la-mode",
            "Une grande école primaire." to "grande=lx-grand-adj",
            "C'était un bon retour." to "bon=lx-bon-adj retour=lx-retour-noun",
            "Allez, bon retour !" to "bon retour=bon-retour",
            "Il joue au go." to "go=lx-go-noun",
            "Il est venu tout de go." to "tout de go=tout-de-go",
            "Il dort à poil." to "à poil=a-poil",
            "Un chien à poil long." to "à=grammar:à poil=lx-poil-noun",
            "À la rigueur, prends le mien." to "À la rigueur=a-la-rigueur",
            "On se prépare à la rigueur de l'hiver." to "rigueur=lx-rigueur-noun",
            "Il a gagné de justesse." to "de justesse=de-justesse",
            "Son jeu manque de justesse." to "justesse=lx-justesse-noun",
            "On est restés en rade." to "en rade=fr-en-rade",
            "Le bateau est en rade de Brest." to "rade=lx-rade-noun",
            "Elle fait du boudin dans son coin." to "fait du boudin=faire-du-boudin",
            "Il fait du boudin noir." to "boudin=lx-boudin-noun",
            "Je prends mon pied quand je danse." to "prends mon pied=prendre-son-pied",
            "Il a pris son pied gauche dans le tapis." to "pied=lx-pied-noun",
            "Ça fait un bail !" to "Ça fait un bail=ca-fait-un-bail",
            "Ça fait un bail de trois ans." to "bail=lx-bail-noun",
            "C'est pas tes oignons !" to "C'est pas tes oignons=pas-tes-oignons",
            "C'est pas mes oignons." to "C'est pas mes oignons=pas-tes-oignons",
            "Ce n'est pas vos oignons." to "Ce n'est pas vos oignons=pas-tes-oignons",
            "Il s'est pris un râteau." to "s'est pris un râteau=fr-prendre-un-rateau",
            "Prends un râteau pour les feuilles." to "râteau=lx-rateau-noun",
            "Il prend un râteau, une pelle et un seau." to "râteau=lx-rateau-noun",
            "Prends une gamelle pour le chien." to "gamelle=lx-gamelle-noun",
            "La lanterne rouge du championnat." to "La lanterne rouge=la-lanterne-rouge",
            "La lanterne rouge éclaire la rue." to "lanterne=lx-lanterne-noun",
            "Elle est mal barrée." to "est mal barrée=etre-mal-barre",
            "La route est barrée." to "barrée=lx-barre-adj",
            "Il met un bémol à la clé." to "bémol=lx-bemol-noun",
            "Prenez la tangente au cercle." to "tangente=lx-tangente-noun",
            "C'est du nougat, cet exercice !" to "C'est du nougat=fr-c-est-du-nougat",
            "Goûte, c'est du nougat." to "nougat=lx-nougat-noun",
            "Il a l'étoffe d'un chef." to "a l'étoffe d'=avoir-l-etoffe-de",
            "Elle a l'étoffe de sa robe." to "étoffe=lx-etoffe-noun",
            "Il est à la traîne." to "à la traîne=a-la-traine",
            "Il pêche à la traîne." to "traîne=lx-traine-noun",
            "Une trombe d'eau." to "trombe=lx-trombe-noun",
            "Stop, on arrête tout !" to "Stop=stop",
            "Il s'est arrêté au stop." to "stop=lx-stop-noun",
            "Au feu, les pompiers !" to "Au feu=au-feu",
            "Au feu, tournez à gauche." to "feu=lx-feu-noun",
            "Salut, à ce soir !" to "à ce soir=a-ce-soir",
            "La réunion est reportée à ce soir." to "ce soir=ce-soir",
            "Du calme, les enfants !" to "Du calme=du-calme",
            "Je veux du calme." to "calme=lx-calme-adj",
            "Il viendra, bien entendu." to "bien entendu=bien-entendu",
            "J'ai bien entendu le bruit." to "bien=lx-bien-adv",
            "Son intérêt personnel bien entendu." to "bien=lx-bien-adv",
            "Tu parles !" to "Tu parles=tu-parles",
            "Tu parles trop." to "Tu=grammar:tu",
            "Je parle, tu parles, il parle." to "tu=grammar:tu",
            "Jamais de la vie !" to "Jamais de la vie=jamais-de-la-vie",
            "On ne parle jamais de la vie en prison." to "jamais=lx-jamais-adv",
            "Un chat à poil blanc." to "à=grammar:à poil=lx-poil-noun",
            "Elle vend du gibier à poil." to "poil=lx-poil-noun",
            "Il tient à la rigueur scientifique." to "rigueur=lx-rigueur-noun",
            "Face à la rigueur budgétaire, ils ont cédé." to "rigueur=lx-rigueur-noun",
            "C'est une question de justesse." to "justesse=lx-justesse-noun",
            "Le navire mouille en rade." to "rade=lx-rade-noun",
            "C'est râpé, on ne partira pas." to "C'est râpé=c-est-rape",
            "Le tissu, c'est râpé aux coudes." to "râpé=lx-rape-adj",
            "C'est de l'hébreu pour moi." to "C'est de l'hébreu=c-est-de-l-hebreu",
            "C'est de l'hébreu ancien." to "hébreu=lx-hebreu-noun",
            "Bon débarras !" to "Bon débarras=bon-debarras",
            "Il y a un bon débarras à la cave." to "débarras=lx-debarras-noun",
            "C'est le pompon !" to "C'est le pompon=c-est-le-pompon",
            "C'est le pompon rouge qui me plaît." to "pompon=lx-pompon-noun",
            "Tu as la patate dans la main." to "patate=lx-patate-noun",
            "J'ai la patate au réveil." to "ai la patate=fr-avoir-la-patate",
            "Des cercles vicieux." to "cercles vicieux=cercle-vicieux",
            "Des brebis galeuses." to "brebis galeuses=brebis-galeuse",
            "Il a eu le coup de foudre pour elle." to "a eu le coup de foudre=coup-de-foudre",
            "C'est le coup de foudre." to "coup de foudre=coup-de-foudre-noun",
            "Ce sont des plats faits maison." to "faits maison=fait-maison",
            "Une tarte faite maison." to "faite maison=fait-maison",
            "Les Suisses votent dimanche." to "Suisses=lx-suisse-adj",
            "Le Suisse a gagné la course." to "Suisse=lx-suisse-adj",
            "LA SUISSE" to "SUISSE=suisse-pays",
            "Mon voisin est Suisse." to "Suisse=lx-suisse-adj",
            "La rivière Saint-Jean." to "Saint=lx-saint-noun Jean=null",
            "On fait un feu à la Saint-Jean." to "Saint-Jean=saint-jean",
            "Il admire Toussaint Louverture." to "Toussaint=null",
            "A priori, oui." to "A priori=a-priori",
            "C'est à priori possible." to "à priori=a-priori",
            "Il vient tous les deux jours." to "les=grammar:les deux=deux jours=lx-jour-noun",
            "On fait un tour au marché ?" to "fait un tour=faire-un-tour au=grammar:au marché=lx-marche-noun",
            "Mets ton téléphone en mode avion." to "en=grammar:en mode avion=mode-avion",
            "Je me couche tôt en semaine." to "en semaine=en-semaine",
            "Ça change de semaine en semaine." to "semaine=lx-semaine-noun en=grammar:en semaine=lx-semaine-noun",
            "Elle a fait une grande école." to "grande école=fr-grande-ecole",
            "Il entre à la grande école." to "grande=lx-grand-adj école=lx-ecole-noun",
            "Il fait un tour de magie." to "tour=le-la-tour de=grammar:de magie=lx-magie-noun",
            "C'est tout, merci." to "C'est tout=c-est-tout",
            "C'est tout petit." to "petit=lx-petit-adj",
            "Où vas-tu ?" to "Où vas-tu=ou-vas-tu",
            "Où vas-tu dormir ?" to "Où=grammar:où vas=lx-aller-verb tu=grammar:tu dormir=lx-dormir-verb",
            "Qui est-ce ?" to "Qui est-ce=qui-est-ce",
            "Ce soir, on reste à la maison." to "Ce soir=ce-soir on=grammar:on reste=lx-rester-verb à la maison=a-la-maison",
            "Il est à la maison de retraite." to "maison de retraite=maison-de-retraite",
            "J'ai fait un drôle de rêve." to "drôle=lx-drole-adj de=grammar:de rêve=lx-reve-noun",
            "Ils ont une maison de rêve." to "maison=lx-maison-noun de rêve=de-reve",
            "Je l'ai dit bien des fois." to "bien=lx-bien-adv des=grammar:des fois=lx-fois-noun",
            "Des fois, je m'ennuie." to "Des fois=des-fois",
            "On la reçut comme une petite reine." to "petite=lx-petit-adj reine=lx-reine-noun",
            "Il aime la petite reine." to "petite reine=petite-reine",
            "Vous habitez une ancienne ferme ?" to "ancienne=lx-ancien-adj ferme=lx-ferme-noun",
            "Les anciens connaissent la maison." to "anciens=ancien-noun connaissent=lx-connaitre-verb",
            "La Suisse vend des montres suisses." to "Suisse=suisse-pays vend=lx-vendre-verb des=grammar:des montres=lx-montre-noun suisses=lx-suisse-adj",
            "Une montre suisse." to "suisse=lx-suisse-adj",
            "Elle a épousé un Suisse." to "Suisse=lx-suisse-adj",
            "On part au Japon." to "Japon=japon",
            "Ma cousine habite à la Grenade." to "Grenade=grenade",
            "J'ai mangé une grenade." to "grenade=lx-grenade-noun",
            "Mon cousin vient du Chili." to "Chili=chili",
            "On mange un chili." to "chili=lx-chili-noun",
            "Mon cousin vient de Guinée." to "Guinée=guinee",
            "Ma cousine habite au Bénin." to "Bénin=benin",
            "Ma cousine habite en Équateur." to "Équateur=equateur",
            "Il a traversé l'équateur." to "équateur=lx-equateur-noun",
            "Ma cousine habite à Cuba." to "Cuba=cuba",
            "Ma cousine habite à la Dominique." to "Dominique=dominique",
            "Ma cousine habite en Dominique." to "Dominique=dominique",
            "Dominique arrive demain." to "Dominique=null",
            "Ma cousine habite à l'île Maurice." to "Maurice=maurice",
            "Je l'ai dit à Maurice." to "Maurice=null",
            "Ma cousine est sénégalaise." to "sénégalaise=senegalais",
            "Ma cousine est bahamienne." to "bahamienne=bahamien",
            "Ma cousine habite en République démocratique du Congo." to "République démocratique du Congo=republique-democratique-du-congo",
            "La page a été mise à jour." to "mise à jour=tp-mettre-a-jour",
            "Il n'y a eu que trois survivants." to "n'=grammar:ne... que",
            "Il a peur de nouveau." to "a peur=avoir-peur-de de nouveau=de-nouveau",
            "T'es sûr ?" to "es sûr=etre-sur-de",
            "Où est Paris ?" to "Où est=ou-est",
            "Les villes ainsi que les villages." to "ainsi que=grammar:ainsi que",
            "On rentre, vu qu'il pleut." to "vu qu'=vu-que",
            "Le train plutôt que la voiture." to "plutôt que=plutot-que",
            "Elle parle tout le temps de toi." to "tout le temps=tout-le-temps",
            "Merci ! De rien." to "De rien=de-rien",
            "À plus !" to "À plus=tp-a-plus",
            "Tant qu'il pleut, je reste." to "Tant qu'=tant-que",
            "Lâche pas !" to "Lâche pas=lache-pas",
            "Lâchez pas, vous êtes presque rendus !" to "Lâchez pas=lache-pas",
            "Pour finir, on a mangé un dessert." to "Pour finir=pour-finir",
            "Au fait, tu viens ?" to "Au fait=au-fait",
            "Au pire, on prendra un taxi." to "Au pire=au-pire",
            "À la limite, je peux venir." to "À la limite=a-la-limite",
            "Je suis brûlé." to "suis brûlé=tp-etre-brule",
            "C'est chaud !" to "C'est chaud=tp-c-est-chaud",
            "Bon appétit !" to "Bon appétit=bon-appetit",
            "La page est régulièrement mise à jour." to "mise à jour=tp-mettre-a-jour",
            "Les listes n'ont pas encore été mises à jour." to "mises à jour=tp-mettre-a-jour",
            "Une fois mise à jour, la page s'ouvre." to "mise à jour=tp-mettre-a-jour",
            "Il faut installer la dernière mise à jour." to "mise à jour=tp-mise-a-jour",
            "Elle nous en veut encore." to "nous=grammar:nous en veut=en-vouloir-a",
            "Ne nous en voulez pas." to "nous=grammar:nous en voulez=en-vouloir-a",
            "Les voisins nous en veulent." to "nous=grammar:nous en veulent=en-vouloir-a",
            "Je ne vous en veux pas." to "vous=grammar:vous en veux=en-vouloir-a",
            "Tu ne peux pas m'en vouloir." to "m'=grammar:me en vouloir=en-vouloir-a",
            "M'en veux-tu ?" to "M'=grammar:me en veux-tu=en-vouloir-a",
            "À qui en veux-tu ?" to "en veux-tu=en-vouloir-a",
            "Te rends-tu compte ?" to "Te rends-tu compte=se-rendre-compte",
            "Vous rendez-vous compte de cela ?" to "Vous rendez-vous compte de=se-rendre-compte",
            "S'en va-t-il ?" to "S'en va-t-il=s-en-aller",
            "Où vous rendez-vous ?" to "rendez=lx-rendre-verb vous=grammar:vous",
            "J'ai un rendez-vous." to "rendez-vous=lx-rendez-vous-noun",
            "Y a-t-il du pain ?" to "Y a-t-il=il-y-a",
            "De quoi s'agit-il ?" to "s'agit-il=il-s-agit-de",
            "Il y a tellement de monde." to "Il y a=il-y-a tellement=lx-tellement-adv",
            "On a tout le temps des problèmes." to "tout le temps=tout-le-temps",
            "Je ne pars pas tant que ça dure." to "tant que=tant-que",
            "Tant que ça te plaît, continue." to "Tant que=tant-que",
            "Bon, à plus dans le bus." to "à plus=tp-a-plus",
            "Lâche pas la patate !" to "Lâche pas=lache-pas",
            "Es-tu brûlé ?" to "Es-tu brûlé=tp-etre-brule",
            "Tu vas être brûlé." to "être brûlé=tp-etre-brule",
            "Je ne sais pas où est Marie." to "où est=ou-est",
            "Je tiens à mes amis." to "tiens à=tenir-a",
            "J'ai beau essayer, rien ne marche." to "ai beau=avoir-beau",
            "Ça me casse les pieds de devoir attendre." to "casse les pieds=casser-les-pieds",
            "Il casse les pieds de tout le monde." to "casse les pieds=casser-les-pieds",
            "Nous tenons à vous remercier." to "tenons à=tenir-a",
            "Vous tenez à votre voiture." to "tenez à=tenir-a",
            "Et vous, vous êtes sûr de venir ?" to "êtes sûr de=etre-sur-de",
            "Nous, nous sommes brûlés ce soir." to "sommes brûlés=tp-etre-brule",
            "Il y a de nouveau du bruit." to "de nouveau=de-nouveau",
            "Je crois qu'il y a de nouveau un problème." to "de nouveau=de-nouveau",
            "Personne ne vous en veut." to "vous=grammar:vous en veut=en-vouloir-a",
            "Ceux qui nous en veulent sont jaloux." to "nous=grammar:nous en veulent=en-vouloir-a",
            "Il ne faut pas m'en vouloir." to "m'=grammar:me en vouloir=en-vouloir-a",
            "Je suis désolé. Arrête de m'en vouloir." to "m'=grammar:me en vouloir=en-vouloir-a",
            "Ta sœur va t'en vouloir." to "t'=grammar:te en vouloir=en-vouloir-a",
            "Comment ça va au fait ?" to "au fait=au-fait",
            "On attendra au pire dix minutes." to "au pire=au-pire",
            "Ça coûte au pire 20 euros." to "au pire=au-pire",
            "Il y en a tout le temps." to "tout le temps=tout-le-temps",
            "Tant que ça l'amuse, laisse-le faire." to "Tant que=tant-que",
        )
        for ((text, expected) in found) assertTrue(" $expected " in opened(text), "« $text »: ${opened(text)}")
        val apart = listOf(
            "beaucoup-de" to "Il a beaucoup plus de temps.",
            "bien-que" to "Il est bien plus que ça.",
            "autant-de-que" to "D'autant plus de travail que prévu.",
            "il-y-a" to "Il n'y a eu que trois survivants.",
            "etre-voue-a" to "Elle s'est vouée à son travail.",
            "tp-etre-brule" to "Tu t'es brûlé.",
            "tp-etre-brule" to "Le rôti est brûlé.",
            "il-reste" to "Il restera pas plus de quatre jours.",
            "en-etre-a" to "En été à Paris, il fait chaud.",
            "tenir-a" to "Il faut s'en tenir à la loi.",
            "ou-est" to "Où est né Victor Hugo ?",
            "grammar:ainsi que" to "Ce n'est pas ainsi que ça marche.",
            "vu-que" to "Avez-vous vu que la porte est ouverte ?",
            "vu-que" to "À peine l'avait-il vu que la porte s'ouvrit.",
            "plutot-que" to "C'est plutôt que j'ai peur.",
            "tout-le-temps" to "Prends tout le temps de réfléchir.",
            "de-rien" to "Elle ne se souvient de rien.",
            "tp-a-plus" to "Il est à plus de cent mètres.",
            "tant-que" to "En tant qu'ami, je te le dis.",
            "tant-que" to "Pas tant que ça.",
            "lache-pas" to "Il ne me lâche pas.",
            "pour-finir" to "Il a une heure pour finir le livre.",
            "pour-finir" to "Elle a travaillé comme une forcenée pour finir à temps.",
            "au-fait" to "Il est au fait des dangers.",
            "au-pire" to "Prépare-toi au pire.",
            "a-la-limite" to "Il habite à la limite de la ville.",
            "tp-c-est-chaud" to "Ne touche pas, c'est chaud !",
            "bon-appetit" to "J'ai bon appétit.",
            "de-suite" to "Et ainsi de suite.",
            "en-vouloir-a" to "T'en veux un ?",
            "en-vouloir-a" to "Du pain ? J'en veux.",
            "en-vouloir-a" to "Je m'en veux.",
            "en-vouloir-a" to "Je vais m'en vouloir.",
            "en-vouloir-a" to "Il ne faut pas t'en vouloir.",
            "grammar:ne... plus" to "Il ne faut pas plus de sel.",
            "etre-voue-a" to "Nous nous sommes voués à cette tâche.",
            "tp-etre-brule" to "Vous vous êtes brûlés ?",
            "tp-etre-brule" to "Le document doit être brûlé.",
            "en-vouloir-a" to "Nous n'en voulons pas.",
            "en-vouloir-a" to "Vous en voulez ?",
            "en-vouloir-a" to "En veux-tu encore ?",
            "en-vouloir-a" to "T'en veux-tu ?",
            "en-vouloir-a" to "Il a tort de s'en vouloir.",
            "en-etre-a" to "Elle en fut à la fois inquiète et réjouie.",
            "casser-les-pieds" to "Il a cassé les pieds de la chaise.",
            "avoir-beau" to "On n'a jamais eu plus beau temps.",
            "avoir-beau" to "Elle a beau jeu.",
            "bien-que" to "Il n'y a bien que lui pour le croire.",
            "de-nouveau" to "Rien de nouveau ?",
            "grammar:ainsi que" to "Ce n'est qu'ainsi que tu réussiras.",
            "grammar:ainsi que" to "C'est à peu près ainsi que tout a commencé.",
            "vu-que" to "Il a très vite vu que c'était faux.",
            "vu-que" to "Elle a tout de suite vu que ça n'allait pas.",
            "tout-le-temps" to "Tu as tout le temps du monde.",
            "tout-le-temps" to "Pendant tout le temps de la guerre, il s'est caché.",
            "de-rien" to "Ils parlent de tout et de rien.",
            "tp-a-plus" to "Il n'est pas prêt à plus.",
            "tant-que" to "Tu l'aimes tant que ça ?",
            "tant-que" to "J'en ai tant que je m'y perds.",
            "tant-que" to "Tant que faire se peut.",
            "au-fait" to "Venons-en au fait.",
            "au-fait" to "Vous voilà au fait.",
            "au-pire" to "Il est arrivé au pire moment.",
            "au-pire" to "Il faut se préparer au pire et espérer.",
            "tenir-a" to "Je tiens à votre disposition les documents.",
            "tenir-a" to "Nous nous tenons à vos côtés.",
            "tenir-a" to "Vous nous tenez à l'œil.",
            "casser-les-pieds" to "Il a cassé les pieds du lit.",
            "de-nouveau" to "Qu'est-ce qu'il y a de nouveau ?",
            "de-nouveau" to "Qu'y a-t-il de nouveau ?",
            "de-nouveau" to "Voilà ce qu'il y a de nouveau dans cette version.",
            "de-nouveau" to "J'ai rencontré quelqu'un de nouveau.",
            "en-vouloir-a" to "Certains d'entre nous en veulent plus.",
            "en-vouloir-a" to "Vous allez vous en vouloir.",
            "en-vouloir-a" to "Je n'arrête pas de m'en vouloir.",
            "au-fait" to "Il faut en venir au fait.",
            "au-pire" to "Il faut s'attendre au pire.",
            "tout-le-temps" to "On a tout le temps.",
            "tant-que" to "Tu travailles tant que ça en ce moment ?",
            "tant-que" to "Ça coûte tant que ça maintenant ?",
            "tant-que" to "Tu voyages tant que ça l'été ?",
        )
        val ids = listOf("core.json", "frequency.json", "topics.json").flatMap { DeckParser.parse(File(deckDir(), it).readText()).entries }.mapTo(HashSet()) { it.id }
        for ((id, text) in apart) {
            assertTrue(id in ids || id.startsWith("grammar:"), "no card is called $id")
            assertTrue(marker.tappable(text).none { it.word?.id == id }, "$id is found in « $text »: ${opened(text)}")
        }
    }

    /** The plurals and singulars of words of several words, but only of a card with no article: « le chat » is no expression. */
    @Test
    fun aNounOfSeveralWordsIsFoundInItsOtherForms() {
        fun card(id: String, term: String) = MarkWord(id, term, id, Level.A2, "nom")
        val marker = WordMarker(
            listOf(card("pomme", "pomme de terre"), card("photo", "appareil photo"), card("reseau", "réseaux sociaux"), card("pneu", "pneu d'hiver"), card("chat", "le chat")),
        )
        fun marks(text: String) = marker.marks(text).map { text.substring(it.start, it.end) to it.word.id }
        assertEquals(listOf("pommes de terre" to "pomme"), marks("des pommes de terre"))
        assertEquals(listOf("appareils photo" to "photo"), marks("des appareils photo"))
        assertEquals(listOf("réseau social" to "reseau"), marks("un réseau social"))
        assertEquals(listOf("pneus d'hiver" to "pneu"), marks("des pneus d'hiver"))
        assertEquals(listOf("chats" to "chat"), marks("les chats"))
    }

    /** The finder's rules name their card by its term, so a card that is reworded must not leave its rule behind. */
    @Test
    fun everyRuleOfTheFinderNamesACard() {
        val deckDir = deckDir()
        val terms = listOf("core.json", "frequency.json", "topics.json").flatMap { DeckParser.parse(File(deckDir, it).readText()).entries }.mapTo(HashSet()) { it.term }
        terms += GrammarWords.parse(File(deckDir, "grammar.json").readText()).map { it.term }
        for (term in Expressions.RULED_TERMS + ALSO_WRITTEN.keys) assertTrue(term in terms, "no card is called « $term »")
    }

    /** How long the processor works on [block]. Other tests that run at the same time can make it wait much longer. */
    private fun computing(block: () -> Unit): Duration {
        val thread = ManagementFactory.getThreadMXBean()
        val before = thread.currentThreadCpuTime
        block()
        return (thread.currentThreadCpuTime - before).nanoseconds
    }

    /** A long text with no full stop must not be read to its end again at every « et si » or « un tel ». */
    @Test
    fun aLongTextWithoutFullStopsIsReadQuickly() {
        val marker = bundledMarker()
        val phrases = listOf(
            "et si que de que ne le même ça fait un tel ", "le même ", "et si\u200b", "il reste 5 ", "avez-vous de ", "je ne peux pas m'empêcher de ",
            "il ne faut pas plus ", "ai pas du tout très ", "n'ai plus besoin ",
        )
        marker.marks(phrases.joinToString("").repeat(20))
        for (phrase in phrases) {
            val text = phrase.repeat(100_000 / phrase.length)
            val took = computing { marker.marks(text) }
            assertTrue(took < 10.seconds, "« $phrase »: $took")
        }
    }

    /** A pasted line with no spaces, only marks, or one word over and over is read in a moment too. */
    @Test
    fun oddTextsAreReadQuickly() {
        val marker = bundledMarker()
        for (part in listOf("ainsi", "i", "aussi-", "a-t-", "l'", "’", "…", ", ", "« » ", "\n", "😀", "e\u0301", "pas ", "plus ", "il vit très ", "à peine ", "en vouloir ")) {
            val text = part.repeat(50_000 / part.length)
            val took = computing { marker.tappable(text) }
            assertTrue(took < 10.seconds, "« $part »: $took")
        }
    }

    @Test
    fun goldOldNegationSiMonsieurAndOtherLookalikes() {
        val marker = bundledMarker(topics = true)
        fun id(text: String, word: String, nth: Int = 0): String? =
            marker.marks(text).filter { text.substring(it.start, it.end).equals(word, ignoreCase = true) }.getOrNull(nth)?.word?.id
        // « or »: gold after de, en and an article; the linking word at the start of a clause.
        assertEquals("or-metal", id("Des cheveux d'or.", "or"))
        assertEquals("or-metal", id("Une bague en or.", "or"))
        assertEquals("or-metal", id("L'or est un métal.", "or"))
        assertEquals("or", id("Or, tu n'as pas d'intelligence.", "or"))
        // « point »: the old negation, not a dot.
        assertEquals("lx-point-adv", id("N'est-il point là ?", "point"))
        assertEquals("lx-point-adv", id("Pour elle, point de fonctions dans l'Église.", "point"))
        assertEquals("lx-point-adv", id("Point du tout, Madame.", "point"))
        assertEquals("lx-point-adv", id("Je viens pour ne vous point ennuyer.", "point"))
        assertEquals("lx-point-noun", id("Passons au point suivant.", "point"))
        assertEquals("lx-point-noun", id("Je comprends ton point de vue, à ce point.", "point"))
        // « bien que » is « although » only where it starts a clause.
        assertTrue(marker.marks("Je sais bien que tu as raison.").none { it.word.id == "bien-que" })
        assertTrue(marker.marks("Il parle aussi bien que toi.").none { it.word.id == "bien-que" })
        assertTrue(marker.marks("Bien que tu aies raison, je pars.").any { it.word.id == "bien-que" })
        // « l'a », « s'il », « M. », « pas le dire », « le même » with no « que ».
        assertEquals("lx-avoir-verb", id("La porte, qui l'a ouverte ?", "a"))
        assertEquals("lx-si-adv", id("S'il pleut, on reste.", "s"))
        assertEquals("lx-monsieur-noun", id("M. Martin est là.", "m"))
        assertEquals("lx-dire-verb", id("Il ne peut pas le dire.", "dire"))
        assertTrue(marker.marks("C'est le même mot.").none { it.word.id == "le-meme-que" })
        assertTrue(marker.marks("C'est le même que le mien.").any { it.word.id == "le-meme-que" })
        assertEquals("lx-beau-adj", id("C'est un bel homme.", "bel"))
        assertEquals("nouvel-an", id("Joyeux Nouvel An !", "nouvel an"))
        assertEquals("lx-avouer-verb", id("J'avoue qu'il ne me semble pas fait pour ça.", "avoue"))
        assertTrue(marker.marks("— Il fait trop chaud ici. — J'avoue.").any { it.word.id == "tp-j-avoue" })
    }

    @Test
    fun participlesAfterEtreLettersAndFeminines() {
        val marker = bundledMarker(topics = true)
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        // A participle after « être » with an adjective card of its own is that adjective.
        assertEquals("lx-fatigue-adj", id("Je suis fatigué.", "fatigué"))
        assertEquals("lx-occupe-adj", id("La place est occupée.", "occupée"))
        assertEquals("lx-blesse-adj", id("Il a été blessé hier.", "blessé"))
        // Compound tenses, reflexive verbs, passives with « par » and adjectives of another sense keep the verb.
        assertEquals("lx-partir-verb", id("Elle est partie.", "partie"))
        assertEquals("lx-mourir-verb", id("Je ne sais pas quand il est mort.", "mort"))
        assertEquals("lx-blesser-verb", id("Il s'est blessé.", "blessé"))
        assertEquals("lx-blesser-verb", id("Il a été blessé par un chien.", "blessé"))
        assertEquals("lx-vendre-verb", id("La maison a été vendue.", "vendue"))
        // « quelqu'un a » is the verb; a capital letter on its own is a letter; « M. de » is monsieur.
        assertEquals("lx-avoir-verb", id("Quelqu'un a une question ?", "a"))
        assertEquals(null, id("Vous l'avez en taille M ?", "m"))
        assertEquals(null, id("Ça s'écrit avec deux L.", "l"))
        assertEquals("lx-monsieur-noun", id("M. de Lauzun épouse dimanche.", "m"))
        assertEquals("lx-monsieur-noun", id("M. et Mme Loisel.", "m"))
        // « résolu » after « être » is solved, the verb; resolute is the adjective's sense, which « à » or « de » after it shows.
        assertEquals("lx-resoudre-verb", id("Le problème est résolu.", "résolu"))
        assertEquals("lx-resolu-adj", id("Soyez résolus de ne servir plus, et vous voilà libres.", "résolus"))
        assertEquals("lx-resolu-adj", id("Je suis résolu à partir.", "résolu"))
        assertEquals("lx-eloigne-adj", id("Il y a un prince, qui n'est pas éloigné d'ici.", "éloigné"))
        assertEquals("lx-eloigner-verb", id("Il a été éloigné de ses fonctions.", "éloigné"))
    }

    @Test
    fun aParticipleUsedAsAnAdjectiveOpensTheAdjective() {
        val marker = bundledMarker(topics = true)
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        // After « être », also where the participle is first a noun (« surprise », « armées ») or past a negation.
        assertEquals("lx-surpris-adj", id("Je ne suis pas surprise qu'il y ait une grève.", "surprise"))
        assertEquals("lx-arme-adj", id("Les pattes de cet animal sont armées de griffes.", "armées"))
        assertEquals("lx-convaincu-adj", id("Elle n'était point convaincue.", "convaincue"))
        assertEquals("lx-fini-adj", id("Ce n'est pas bientôt fini ce boucan !", "fini"))
        assertEquals("lx-peuple-adj", id("La région est très peu peuplée.", "peuplée"))
        // After « rester », « demeurer », « sembler » too.
        assertEquals("lx-etonne-adj", id("Il resta étonné devant ce malheur.", "étonné"))
        assertEquals("lx-fatigue-adj", id("Elle semble fatiguée.", "fatiguée"))
        // A form in -ant, or one that is no participle, can't be the verb right after « être ».
        assertEquals("lx-partant-adj", id("Bonne idée, je suis partant.", "partant"))
        assertEquals("tp-venere", id("Elle était vénère qu'on arrive en retard.", "vénère"))
        assertEquals("lx-foutu-adj", id("Mon ordi est foutu.", "foutu"))
        // Right after its noun.
        assertEquals("lx-battu-adj", id("C'est un homme battu.", "battu"))
        assertEquals("lx-pensant-adj", id("L'homme n'est qu'un roseau, mais c'est un roseau pensant.", "pensant"))
        assertEquals("lx-fatigue-adj", id("Tu as l'air fatigué.", "fatigué"))
        assertEquals("lx-disparu-adj", id("On a retrouvé l'enfant disparu.", "disparu"))
        // The verb: compound tenses, who does it or what it governs after it, and a present that looks the same.
        assertEquals("lx-partir-verb", id("Elle est partie hier.", "partie"))
        assertEquals("lx-ecrire-verb", id("Les livres écrits par des femmes.", "écrits"))
        assertEquals("lx-passer-verb", id("Essaie de limiter le temps passé sur ton téléphone.", "passé"))
        assertEquals("lx-aller-verb", id("Les prix, dans une fourchette allant de 96 % à 77 %.", "allant"))
        assertEquals("lx-oublier-verb", id("Personne n'a sans doute oublié.", "oublié"))
        assertEquals("lx-faire-verb", id("Le loup fait des signes.", "fait"))
        assertEquals("lx-cuire-verb", id("Le repas cuit.", "cuit"))
        assertEquals("lx-faire-verb", id("Il était bien aise d'avoir fait venir son maître.", "fait"))
        assertEquals("grammar:hélas", id("Hélas, il est parti.", "hélas"))
        assertEquals("grammar:la plupart", marker.tappable("La plupart des gens.").firstOrNull()?.word?.id)
        // A feminine that Lexique files under no card opens the card that shows it.
        assertEquals("lx-auteur-noun", id("Une autrice québécoise.", "autrice"))
        assertEquals("lx-mou-adj", id("Une pâte molle.", "molle"))
    }

    @Test
    fun aPluralAndItsSingularOpenTheirOwnCards() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? = marker.marks(text).firstOrNull { text.substring(it.start, it.end) == word }?.word?.id
        assertEquals("vacance-poste", id("Une vacance de poste est à pourvoir.", "vacance"))
        assertEquals("lx-vacance-noun", id("Les vacances sont finies.", "vacances"))
        assertEquals("toilette-soins", id("Le chat fait sa toilette.", "toilette"))
        assertEquals("lx-toilette-noun", id("Les toilettes sont occupées.", "toilettes"))
        // Québec says « la toilette » for the toilet.
        for (text in listOf("Où est la toilette ?", "C'est où la toilette ?", "Je peux aller à la toilette ?", "Je vais à la toilette.")) assertEquals("lx-toilette-noun", id(text, "toilette"), text)
        assertEquals("pate-a-cuire", id("Étale la pâte.", "pâte"))
        assertEquals("lx-pate-noun", id("Des pâtes au fromage.", "pâtes"))
        assertEquals("lunette-astronomique", id("Il observe la lune avec une lunette.", "lunette"))
        assertEquals("lx-lunette-noun", id("J'ai perdu mes lunettes.", "lunettes"))
        assertEquals("ciseau-outil", id("Il prend un ciseau.", "ciseau"))
        assertEquals("lx-ciseau-noun", id("Une paire de ciseaux.", "ciseaux"))
        assertEquals("habit-tenue", id("Le chef d'orchestre porte l'habit.", "habit"))
        assertEquals("lx-habit-noun", id("Ses habits sont sales.", "habits"))
    }

    @Test
    fun aParticipleOnItsOwnOrJoinedToAnAdjectiveOpensTheAdjective() {
        val marker = bundledMarker(topics = true)
        fun id(text: String, word: String): String? =
            marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(word, ignoreCase = true) }?.word?.id
        // Between commas, before a colon or a question mark, or before « que ».
        assertEquals("lx-desole-adj", id("Désolée, je suis en retard.", "Désolée"))
        assertEquals("lx-ravi-adj", id("Il tomba mort, et le corbeau, ravi, vint se percher sur un arbre.", "ravi"))
        assertEquals("lx-perdu-adj", id("Perdu : petit chien noir et blanc.", "Perdu"))
        assertEquals("lx-attache-adj", id("« Attaché ? Tu ne vas donc pas où tu veux ?", "Attaché"))
        assertEquals("lx-ravi-adj", id("Le roi lui-même, ravi qu'on ait humilié le cardinal, les reçoit.", "ravi"))
        assertEquals("lx-resolu-adj", id("Avenant, tout résolu de mourir, tira son épée.", "résolu"))
        // A list of verbs after an auxiliary keeps the verb.
        assertEquals("lx-corrompre-verb", id("Il les a trompés, corrompu, ruinés.", "corrompu"))
        // Joined by « et » to an adjective, also after « être ».
        assertEquals("lx-poli-adj", id("La cadette était douce et polie, comme son père.", "polie"))
        assertEquals("lx-satisfait-adj", id("Ils vécurent longtemps, tous deux heureux et satisfaits.", "satisfaits"))
        // After « sentir », « fort », « être » or « étant » not conjugated, and past « tous » or « du tout ».
        assertEquals("lx-perdu-adj", id("Blanquette se sentit perdue.", "perdue"))
        assertEquals("lx-fait-adj", id("Elle se sentait faite pour cela.", "faite"))
        assertEquals("lx-etonne-adj", id("Elle s'arrêta fort étonnée.", "étonnée"))
        assertEquals("lx-fatigue-adj", id("Tout en étant fatiguée, elle a fini son travail.", "fatiguée"))
        assertEquals("lx-fache-adj", id("Je ne suis pas du tout fâché.", "fâché"))
        assertEquals("lx-attache-adj", id("Tu es peut-être attachée de trop court.", "attachée"))
        // Compared to something, a form in -ant is the adjective; after « en » and a pronoun, the verb.
        assertEquals("lx-ignorant-adj", id("Bête comme un âne, ignorant comme un âne.", "ignorant"))
        assertEquals("lx-prendre-verb", id("Ses mains tremblaient en la prenant.", "prenant"))
        // The verb after « avoir », a reflexive « être », « être » not conjugated, or a question with « nous ».
        assertEquals("lx-elever-verb", id("Agnella l'a élevée avec Ourson.", "élevée"))
        assertEquals("lx-instruire-verb", id("Elles ne se sont instruites que fort tard.", "instruites"))
        assertEquals("lx-arriver-verb", id("Après être arrivée, elle a appelé.", "arrivée"))
        assertEquals("lx-sortir-verb", id("À peine étions-nous sorties qu'il s'est mis à pleuvoir.", "sorties"))
        assertEquals("lx-aller-verb", id("À la mer s'en sont toutes allées.", "allées"))
        assertEquals("lx-articuler-verb", id("Vous n'en eussiez pas articulé le quart.", "articulé"))
        // With an object after it, after « être » too.
        assertEquals("lx-surnommer-verb", id("Le ministère est surnommé le Quai d'Orsay.", "surnommé"))
        // « découvert » is not also a present, so after its noun it is the adjective.
        assertEquals("lx-decouvert-adj", id("Vous êtes devant moi à visage découvert.", "découvert"))
    }

    @Test
    fun theWordsAroundAWordPickItsMeaning() {
        val marker = bundledMarker()
        fun id(text: String, word: String, nth: Int = 0): String? =
            marker.tappable(text).filter { text.substring(it.start, it.end).equals(word, ignoreCase = true) }.getOrNull(nth)?.word?.id
        // « même » after its noun or a stressed pronoun is the adjective; « pas même » and « même les » the adverb.
        assertEquals("lx-meme-adj", id("Le soir même, il est parti.", "même"))
        assertEquals("lx-meme-adj", id("La vertu même a besoin de limites.", "même"))
        assertEquals("lx-meme-adj", id("Tu as coupé tes cheveux toi-même ?", "même"))
        assertEquals("lx-meme-adj", id("N'apprenons qu'à mourir à nous même.", "même"))
        assertEquals("lx-meme-adv", id("Il ne m'a pas même regardé.", "même"))
        assertEquals("lx-meme-adv", id("Il travaille tous les jours, même le dimanche.", "même"))
        // « peu »: a little after « un » or « petit », otherwise little.
        assertEquals("lx-peu-noun", id("Je parle un peu français.", "peu"))
        assertEquals("un-petit-peu", id("Un tout petit peu trop sucré.", "petit peu"))
        assertEquals("lx-peu-adv", id("Il avait très peu d'argent.", "peu"))
        assertEquals("lx-peu-adv", id("Peu après, la chèvre était dans la montagne.", "Peu"))
        assertEquals("lx-particulier-adj", id("Un tour un peu particulier.", "particulier"))
        // Before a pronoun joined by a hyphen, the verb.
        assertEquals("lx-aider-verb", id("Puisque tu es là, aide-moi.", "aide"))
        assertEquals("lx-figurer-verb", id("Figure-toi que j'ai gagné au loto !", "Figure"))
        assertEquals("lx-preter-verb", id("Prête-moi ta plume.", "Prête"))
        assertEquals("lx-pouvoir-verb", id("Où puis-je prendre une bague ?", "puis"))
        assertEquals("lx-visiter-verb", marker.tappable("Ce monument, quand le visite-t-on ?").first { it.text.startsWith("visite") }.word?.id)
        // « entre » before a place, « cesse » before « de », « droit » after « avoir ».
        assertEquals("lx-entrer-verb", id("Mon fils entre au collège en septembre.", "entre"))
        assertEquals("grammar:entre", id("Il hésite entre les deux.", "entre"))
        assertEquals("lx-cesser-verb", id("Faible mortel ! cesse de disputer.", "cesse"))
        assertEquals("lx-droit-noun", id("Tous les Citoyens ont droit de concourir.", "droit"))
        // An infinitive after a preposition with no determiner, an order first in a sentence, a verb joined to a verb.
        assertEquals("lx-souper-verb", id("Il se coucha sans souper.", "souper"))
        assertEquals("lx-diner-verb", id("Le renard a invité la cigogne à dîner.", "dîner"))
        assertEquals("lx-diner-noun", id("Le dîner est prêt.", "dîner"))
        assertEquals("lx-couper-verb", id("Coupe les tomates.", "Coupe"))
        assertEquals("lx-tonner-verb", id("La calomnie éclate et tonne.", "tonne"))
        // « mi- » and « lèse- » are prefixes.
        assertEquals(null, id("Un crime de lèse-humanité.", "lèse"))
        // « venir de » and « même si » only where they are the grammar point, « ne… plus » far from its « ne ».
        assertEquals("grammar:venir de", id("Je viens de rentrer.", "viens de"))
        assertEquals("lx-venir-verb", id("Ce mot vient d'une racine latine.", "vient"))
        assertEquals("grammar:même si", id("Même s'il pleut, on sort.", "Même s'"))
        assertEquals("lx-meme-adv", id("Il est parti sans savoir même s'il reviendrait.", "même"))
        assertEquals("grammar:ainsi que", id("Les villes ainsi que les villages.", "ainsi que"))
        assertEquals("lx-ainsi-adv", id("C'est ainsi que tout commence.", "ainsi"))
        assertEquals("grammar:ne... plus", id("On n'a plus de lait et plus de pain.", "plus", 1))
        assertEquals("grammar:ne... plus", id("Cela ne doit donc plus nous étonner.", "plus"))
        // « fort », « haut », « bas », « droit »: how something is, or how it is done.
        assertEquals("lx-fort-adj", id("Il est devenu trop fort.", "fort"))
        assertEquals("lx-fort-adv", id("Il est fort tard.", "fort"))
        assertEquals("lx-fort-adv", id("Parle plus fort !", "fort"))
        assertEquals("lx-haut-adv", id("Elle parlait haut.", "haut"))
        assertEquals("lx-bas-adv", id("Elle a parlé bas de peur qu'on ne l'entende.", "bas"))
        assertEquals("lx-droit-adv", id("Il a marché droit vers le narrateur.", "droit"))
        assertEquals("lx-inquiet-adj", id("Elle revenait inquiète de tout.", "inquiète"))
        assertEquals("lx-inquieter-verb", id("Le bruit inquiète l'école.", "inquiète"))
        assertEquals("lx-dejeuner-verb", id("Elle est partie déjeuner.", "déjeuner"))
        assertEquals("lx-ecouter-verb", id("C'est celui qui l'écoute.", "écoute"))
        assertEquals("lx-faute-noun", id("À qui la faute ?", "faute"))
        assertEquals(null, id("Jean de La Fontaine a écrit des fables.", "Fontaine"))
    }

    @Test
    fun aFormOfTwoVerbsOpensTheOneMeant() {
        val marker = bundledMarker()
        fun verb(text: String, form: String): String? = marker.tappable(text).first { it.text.endsWith(form) }.word?.id
        for (text in listOf(
            "Le film m'a plu.", "Ça ne m'a pas plu.", "Ce spectacle m'a énormément plu.", "Le film a plu à tout le monde.", "L'idée a plu.",
            "Il nous a plu de venir.", "Ils se sont plu ici.", "Est-ce que ça t'a plu ?",
        )) assertEquals("lx-plaire-verb", verb(text, "plu"), text)
        for (text in listOf("Il a plu toute la nuit.", "Il a beaucoup plu cette semaine.", "Il n'a pas plu depuis un mois.", "A-t-il plu hier ?", "Il a plu à Québec.", "Il y a plu.")) {
            assertEquals("lx-pleuvoir-verb", verb(text, "plu"), text)
        }
        assertEquals("lx-pleuvoir-verb", verb("Il plut toute la nuit.", "plut"))
        assertEquals("lx-plaire-verb", verb("Il plut à tout le monde.", "plut"))
        assertEquals("lx-fondre-verb", verb("La neige fondait au soleil.", "fondait"))
        assertEquals("lx-fondre-verb", verb("Les glaces fondent vite.", "fondent"))
        assertEquals("lx-fonder-verb", verb("Ils fondent une association.", "fondent"))
        assertEquals("lx-fonder-verb", verb("Les espoirs se fondaient sur lui.", "fondaient"))
        // After an auxiliary, the verb that has the form as its participle.
        assertEquals("lx-taire-verb", verb("Elle s'est tue.", "tue"))
        assertEquals("lx-meprendre-verb", verb("Elle s'est méprise sur lui.", "méprise"))
        assertEquals("lx-teindre-verb", verb("Elle s'est teinte en blonde.", "teinte"))
        assertEquals("lx-peindre-verb", verb("Il peignait des paysages.", "peignait"))
        assertEquals("lx-voir-verb", verb("Ils virent un loup.", "virent"))
    }

    @Test
    fun theDottedCapitalOfATurkishKeyboardIsAnI() {
        val marker = bundledMarker()
        assertEquals(listOf(null), marker.tappable("İ").map { it.word })
        assertEquals("grammar:il", marker.tappable("İl").single().word?.id)
        val text = "Je pars pour İzmir-là"
        for (word in marker.tappable(text)) assertTrue(word.end <= text.length, "$word")
        assertEquals(listOf(null), marker.tappable("À İ").drop(1).map { it.word })
    }

    @Test
    fun aWordTypedWithoutItsAccentOrLigatureIsFound() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? = marker.tappable(text).firstOrNull { text.substring(it.start, it.end) == word }?.word?.id
        assertEquals("lx-soeur-noun", id("Ma soeur dort.", "soeur"))
        assertEquals("lx-oeuf-noun", id("Des oeufs et du pain.", "oeufs"))
        assertEquals("lx-ecole-noun", id("Ecole fermée.", "Ecole"))
        assertEquals("lx-etat-noun", id("Pour l'Etat, tout va bien.", "Etat"))
        assertEquals("ca-marche", id("Ca marche.", "Ca marche"))
        assertEquals("a-demain", id("A demain !", "A demain"))
        assertEquals("grammar:à", id("A Paris, on mange bien.", "A"))
        assertEquals("grammar:à", id("A 8 heures, je pars.", "A"))
        // « A mangé trop vite » leaves out its subject; an initial and a company's sales stay as they are.
        assertEquals("lx-manger-verb", id("A mangé trop vite.", "A mangé"))
        assertEquals(null, id("Le CA de la société.", "CA"))
        assertEquals(null, id("Ô mon Dieu", "Ô"))
        // Only at the start of a sentence, and only with a capital: a lower-case « a » is « avoir ».
        assertEquals("lx-avoir-verb", id("Il a une ecole.", "a"))
        assertEquals(null, id("Il a une ecole.", "ecole"))
    }

    @Test
    fun aFeminineWrittenBesideItsWordIsOneWordWithIt() {
        val marker = bundledMarker()
        for (word in listOf("étudiant·e·s", "étudiant•e•s", "étudiant.e.s", "étudiant-e-s", "étudiant(e)s")) {
            val text = "Les $word arrivent."
            assertEquals(listOf("Les", word, "arrivent"), marker.tappable(text).map { text.substring(it.start, it.end) })
            assertEquals("lx-etudiant-noun", marker.tappable(text)[1].word?.id, word)
        }
        assertEquals("grammar:tous", marker.tappable("Tou·te·s ensemble.").first().word?.id)
        assertEquals("je-suis-desole", marker.tappable("Je suis désolé(e).").single().word?.id)
        // A full stop without its space, and an order.
        assertEquals(listOf("il", "est venu", "les", "autres"), marker.tappable("Il est venu.Les autres.").map { it.text })
        assertEquals(listOf("prends", "les"), marker.tappable("Prends-les !").map { it.text })
    }

    @Test
    fun anExpressionWithACommaOrAnObjectBeforeItsInfinitiveOpensAsOne() {
        val marker = bundledMarker()
        fun id(text: String, words: String): String? = marker.tappable(text).firstOrNull { it.text == words }?.word?.id
        assertEquals("l-addition", id("L'addition, s'il vous plaît.", "l addition s il vous plaît"))
        assertEquals("ca-va-bien", id("Ça va bien, merci. Et vous ?", "ça va bien merci"))
        assertEquals("quand-le-chat-n-est-pas-la", id("Quand le chat n'est pas là, les souris dansent.", "quand le chat n est pas là les souris dansent"))
        // Only a card written with the comma crosses one.
        assertTrue(marker.tappable("Oui, merci.").none { ' ' in it.text })
        assertEquals("quitte-a", id("Je vais lui dire, quitte à le vexer.", "quitte à"))
        assertEquals("n-avoir-qu-a", id("Vous n'avez qu'à le vouloir.", "n avez qu à"))
        assertEquals(null, id("Il est quitte à la fin du mois.", "quitte à"))
        // « se mettre à genoux » is « à genoux », « de même que » is « just as », « tout-à-fait » the old spelling.
        assertEquals("a-genoux", id("Il vint se mettre à genoux devant lui.", "à genoux"))
        assertEquals("de-meme", id("J'étais triste de même qu'aujourd'hui.", "de même"))
        assertEquals("tout-a-fait", id("Un ordre tout-à-fait religieux.", "tout-à-fait"))
    }

    @Test
    fun aWordFiledUnderAnotherOpensItsOwnCard() {
        val marker = bundledMarker()
        fun ids(word: String) = marker.lookup(word).entries.map { it.id }
        // Lexique files a few infinitives under a second verb: « passer » under prendre, « engraisser » under entrer only.
        assertEquals(listOf("lx-passer-verb"), ids("passer"))
        assertEquals(listOf("lx-engraisser-verb"), ids("engraisser"))
        assertEquals(listOf("lx-presenter-verb"), ids("présenter"))
        assertEquals(listOf("lx-rester-verb"), ids("restent"))
        // Compounds were filed under the verb they start with, a feminine under the masculine of the pair.
        assertEquals(listOf("lx-porte-bonheur-noun"), ids("porte-bonheurs"))
        assertEquals(listOf("lx-belle-mere-noun"), ids("belles-mères"))
        assertEquals(listOf("lx-belle-mere-noun"), ids("belle-mère"))
        assertTrue("lx-beau-frere-noun" !in ids("belle-sœur"))
        val withTopics = bundledMarker(topics = true)
        assertEquals(listOf("tp-belle-soeur"), withTopics.lookup("belle-sœur").entries.map { it.id })
        assertEquals(listOf("tp-belle-soeur"), withTopics.lookup("belles-sœurs").entries.map { it.id })
        assertEquals(listOf("tp-grand-maman"), withTopics.lookup("grand-mamans").entries.map { it.id })
        assertEquals("lx-salvateur-adj", ids("salvatrice").first())
    }

    @Test
    fun aCardWrittenWithACapitalOpensFromEitherSpelling() {
        val marker = bundledMarker()
        assertEquals(listOf("lx-noel-noun"), marker.lookup("noël").entries.map { it.id })
        val text = "Qu'est-ce que vous faites pour Noël ?"
        assertEquals("lx-noel-noun", marker.tappable(text).single { text.substring(it.start, it.end) == "Noël" }.word?.id)
    }

    @Test
    fun grammarWordsSpelledLikeNounsOpenTheRightCard() {
        val marker = bundledMarker()
        fun id(text: String, word: String, nth: Int = 0): String? =
            marker.tappable(text).filter { text.substring(it.start, it.end).equals(word, ignoreCase = true) }.getOrNull(nth)?.word?.id
        // « car »: the coach after « en » or an article, « because » joining two clauses.
        assertEquals("lx-car-noun", id("Les élèves vont à l'école en car.", "car"))
        assertEquals("lx-car-noun", id("Il va rater le car.", "car"))
        assertEquals("grammar:car", id("Je reste, car il pleut.", "car"))
        // « été »: summer after « en » or a determiner, the participle after an auxiliary.
        assertEquals("lx-ete-noun", id("Il fait chaud en été.", "été"))
        assertEquals("lx-ete-noun", id("C'était un beau soir d'été.", "été"))
        assertEquals("lx-ete-noun", id("Cet été, je pars.", "été"))
        assertTrue(marker.marks("Il a été malade.").any { it.word.id == "lx-etre-verb" })
        // « sous »: coins after a number, « under » otherwise.
        assertEquals("lx-sou-noun", id("Il faisait de la copie à cinq sous la page.", "sous"))
        assertEquals("grammar:sous", id("Le chat dort sous la table.", "sous"))
        // « son », « ton »: a noun when no noun follows the possessive.
        assertEquals("lx-ton-noun", id("Il change de ton.", "ton"))
        assertEquals("grammar:ton", id("Ton frère est là.", "ton"))
        assertEquals("lx-son-noun", id("Le son du piano est agréable.", "son"))
        // « du tout » after a negative is « at all »; « un tout petit peu » is very.
        assertEquals("pas-du-tout", id("Ce n'est pas mal du tout.", "tout"))
        assertEquals("pas-du-tout", id("Je n'avais plus faim du tout.", "tout"))
        assertTrue(marker.marks("Tu as faim ? Pas du tout.").any { it.word.id == "pas-du-tout" })
        assertEquals("lx-tout-noun", id("La valeur du tout dépasse celle des parties.", "tout"))
        assertEquals("grammar:tout", id("Un tout petit peu trop sucré.", "tout"))
        // A preposition after « d'elle » stays a preposition; an infinitive after a pronoun stays a verb.
        assertEquals("grammar:devant", id("Il s'est moqué d'elle devant tout le monde.", "devant"))
        assertEquals("lx-aider-verb", id("Il est venu pour nous aider.", "aider"))
        // An infinitive after a determiner and its adjective is the noun.
        assertEquals("lx-pouvoir-noun", id("C'est le premier pouvoir.", "pouvoir"))
        assertEquals("lx-pouvoir-verb", id("Il veut pouvoir partir.", "pouvoir"))
        assertEquals("lx-pouvoir-verb", id("Afin de pouvoir partir.", "pouvoir"))
        // « mi- » is a prefix, not the note E.
        assertTrue(marker.marks("Le courage est à mi-chemin.").none { it.word.id == "lx-mi-noun" })
    }

    @Test
    fun conjugatedVerbalExpressionsMatchAsOneUnit() {
        val marker = bundledMarker()
        fun marks(text: String) = marker.marks(text).map { text.substring(it.start, it.end) to it.word.id }
        assertTrue(("ai beau" to "avoir-beau") in marks("J'ai beau essayer."))
        assertTrue(("en ai marre de" to "en-avoir-marre") in marks("J'en ai marre de ce bruit."))
        assertTrue(("en ai marre" to "en-avoir-marre") in marks("J'en ai marre !"))
        assertTrue(("me rends compte de" to "se-rendre-compte") in marks("Je me rends compte de mon erreur."))
        assertTrue(("s'y prend" to "s-y-prendre") in marks("Il s'y prend très bien."))
        assertTrue(("m'y prends" to "s-y-prendre") in marks("Je m'y prends autrement."))
        assertTrue(("a la flemme" to "avoir-la-flemme") in marks("Elle a la flemme ce soir."))
        assertTrue(("es dans la lune" to "etre-dans-la-lune") in marks("Tu es dans la lune."))
        assertTrue(("fait la grasse matinée" to "grasse-matinee") in marks("On fait la grasse matinée dimanche."))
        assertTrue(("se mit à" to "se-mettre-a") in marks("Chacun se mit à exercer ses talents."))
        assertTrue(("s'est mis à" to "se-mettre-a") in marks("Il s'est mis à pleuvoir."))
    }

    @Test
    fun idiomsInReadingsMatchAsOneUnit() {
        val marker = bundledMarker()
        fun marks(text: String) = marker.marks(text).map { text.substring(it.start, it.end) to it.word.id }
        // Cendrillon: tapping « baguette » should explain the wave of the wand, not the bread.
        marks("D'un coup de baguette, elle a transformé la citrouille.").let { assertTrue(("D'un coup de baguette" to "coup-de-baguette") in it, "$it") }
        marks("Peu à peu, le filet s'ouvre.").let { assertTrue(("Peu à peu" to "peu-a-peu") in it, "$it") }
        marks("Longtemps, je me suis couché de bonne heure.").let { assertTrue(("de bonne heure" to "de-bonne-heure") in it, "$it") }
        marks("Elle tient le coup.").let { assertTrue(("tient le coup" to "tenir-le-coup") in it, "$it") }
        marks("Il a une faim de loup.").let { assertTrue(("a une faim de loup" to "faim-de-loup") in it, "$it") }
        marks("Tu peux me donner un coup de main ?").let { assertTrue(("donner un coup de main" to "coup-de-main") in it, "$it") }
    }

    @Test
    fun theTAddedForSoundIsTappedWithItsVerb() {
        val marker = bundledMarker()
        fun parts(text: String) = marker.tappable(text).map { text.substring(it.start, it.end) to it.word?.id }
        val asked = parts("Où habite-t-elle ?")
        assertTrue(asked.any { it.first == "habite-t" && it.second == "lx-habiter-verb" }, "$asked")
        assertTrue(asked.any { it.first == "elle" }, "$asked")
        val said = parts("leur a-t-il dit.")
        assertTrue(said.any { it.first == "a-t" && it.second == "lx-avoir-verb" }, "$said")
        // A trainer's gap ends there too.
        val gap = marker.marks("leur a-t-il dit.").single { it.word.id == "lx-avoir-verb" }
        assertEquals("a-t", "leur a-t-il dit.".substring(gap.start, gap.end))
    }

    @Test
    fun expressionsEndingInDeOrAMatchTheirContractions() {
        val marker = bundledMarker()
        fun marks(text: String) = marker.marks(text).map { text.substring(it.start, it.end) to it.word.id }
        marks("Elle a peur des chiens.").let { assertTrue(("a peur des" to "avoir-peur-de") in it, "$it") }
        marks("Attention aux voitures !").let { assertTrue(("Attention aux" to "attention-a") in it, "$it") }
        marks("Le loyer est cher, sans parler des charges.").let { assertTrue(("sans parler des" to "sans-parler-de") in it, "$it") }
    }

    /** Each expression in a reading text opens its own card when tapped, as one phrase. */
    @Test
    fun readingExpressionsOpenTheirCards() {
        val marker = bundledMarker()
        val texts = Reading.parse(File(deckDir(), "reading.json").readText()).texts.associateBy { it.id }
        val expected = mapOf(
            "corbeau-renard-simple" to listOf("a faim" to "j-ai-faim", "suis sûr" to "etre-sur-de", "Attention aux" to "attention-a", "La prochaine fois" to "la-prochaine-fois"),
            "cigale-fourmi-simple" to listOf("Il fait chaud" to "il-fait-chaud", "tous les jours" to "tous-les-jours", "Il fait froid" to "il-fait-froid", "ai faim" to "j-ai-faim"),
            "lion-rat-simple" to listOf("s'en va" to "s-en-aller", "plus tard" to "plus-tard"),
            "chaperon-rouge-simple" to listOf("n'importe qui" to "n-importe-qui"),
            "lievre-tortue-simple" to listOf("était sûr de" to "etre-sur-de", "avait le temps" to "avoir-le-temps", "Trop tard" to "trop-tard", "Rien ne sert de" to "rien-ne-sert-de", "partir à point" to "partir-a-point"),
            "rat-ville-champs-simple" to listOf("ont eu peur" to "avoir-peur-de", "Mieux vaut" to "mieux-vaut"),
            "chat-botte-simple" to listOf("Pendant ce temps" to "pendant-ce-temps"),
            "chevre-seguin-simple" to listOf("s'habituerait à" to "s-habituer-a", "au début" to "au-debut", "Rien à faire" to "rien-a-faire", "folle de joie" to "fou-de-joie", "Au lever du jour" to "au-lever-du-jour"),
            "loup-agneau-simple" to listOf("à la recherche d'" to "a-la-recherche-de", "as dit du mal de" to "dire-du-mal-de", "sans autre forme de procès" to "sans-autre-forme-de-proces", "La raison du plus fort est toujours la meilleure" to "raison-du-plus-fort"),
            "chene-roseau-simple" to listOf("a tenu bon" to "tenir-bon"),
            "cendrillon-simple" to listOf("en pleurs" to "en-pleurs"),
            "cigale-fourmi" to listOf("crier famine" to "crier-famine", "Nuit et jour" to "nuit-et-jour"),
            "corbeau-renard" to listOf("à peu près" to "a-peu-pres", "Sans mentir" to "sans-mentir", "aux dépens de" to "aux-depens-de", "sans doute" to "sans-doute", "honteux et confus" to "honteux-et-confus"),
            "demain-des-laube" to listOf("dès l'aube" to "des-l-aube", "au loin" to "au-loin", "en fleur" to "en-fleur"),
            "il-pleure" to listOf("Par terre" to "par-terre", "sans raison" to "sans-raison"),
            "vingt-mille-lieues" to listOf("sans doute" to "sans-doute", "Sans parler des" to "sans-parler-de", "au plus haut point" to "au-plus-haut-point", "depuis quelque temps" to "depuis-quelque-temps"),
            "candide-jardin" to listOf("à la vérité" to "a-la-verite", "eut soin du" to "avoir-soin-de", "le meilleur des mondes possibles" to "le-meilleur-des-mondes", "à grands coups de" to "a-grands-coups-de", "pour l'amour de" to "pour-l-amour-de", "à pied" to "a-pied", "il faut cultiver notre jardin" to "cultiver-notre-jardin"),
            "les-miserables-preface" to listOf("en pleine" to "en-plein"),
            "charte-canadienne" to listOf("dans le cadre d'" to "dans-le-cadre-de", "y compris" to "y-compris", "a droit à" to "avoir-droit-a", "porté atteinte à" to "porter-atteinte-a", "en conformité avec" to "en-conformite-avec", "ont droit à" to "avoir-droit-a"),
            "dormeur-du-val" to listOf("tête nue" to "tete-nue", "fait un somme" to "faire-un-somme"),
            "albatros" to listOf("se rit de" to "se-rire-de"),
            "maria-chapdelaine" to listOf("de suite" to "de-suite"),
            "germinal-ouverture" to listOf("à carreaux" to "a-carreaux"),
        )
        val missing = expected.flatMap { (id, phrases) ->
            val marks = texts.getValue(id).paragraphs.flatMap { p -> marker.marks(p.fr).map { p.fr.substring(it.start, it.end).trimEnd('\'', '’') to it.word.id } }
            phrases.filter { (phrase, card) -> phrase.trimEnd('\'') to card !in marks }.map { "$id: $it" }
        }
        assertTrue(missing.isEmpty(), "Not found as one phrase:\n${missing.joinToString("\n")}")
    }

    @Test
    fun anEverydayPhraseOpensItsCardOnlyWhereItIsOne() {
        val marker = bundledMarker()
        fun opened(text: String) = marker.tappable(text).mapNotNull { it.word?.id }
        val phrases = listOf(
            Triple("je-ne-sais-pas", "Je ne sais pas comment faire.", "Je ne sais pas mentir."),
            Triple("ne-quittez-pas", "Ne quittez pas, je vous la passe.", "Ne quittez pas la salle."),
            Triple("ne-quittez-pas", "Ne quittez pas s'il vous plaît.", "Ne quittez pas s'il pleut."),
            Triple("ne-quittez-pas", "Ne quitte pas, je te la passe.", "Il ne quitte pas."),
            Triple("comment-allez-vous", "Salut Paul, comment vas-tu ?", "Comment vas-tu faire ?"),
            Triple("comment-allez-vous", "Comment vas-tu en ce moment ?", "Comment vas-tu en ville ?"),
            Triple("ca-te-dit", "Un café, ça vous dit ?", "Ça vous dit quelque chose ?"),
            Triple("ca-me-dit-quelque-chose", "Ça te dit quelque chose ?", "Ça te dit de venir ?"),
            Triple("appelez-la-police", "Vite, appelle la police !", "Mon voisin appelle la police."),
            Triple("excusez-moi", "Excusez-moi pour le dérangement.", "Elle s'est excusée."),
            Triple("excusez-moi", "Excuse-moi, tu as l'heure ?", "Il faut excuser son retard."),
            Triple("c-est-beau", "Non, c'est beau, j'ai fini.", "C'est beau, la neige, le soir !"),
            Triple("c-est-beau", "OK, c'est beau.", "Oui, c'est beau, la mer."),
            Triple("etre-dans-le-champ", "Tu es dans le champ.", "Les vaches sont dans le champ."),
            Triple("etre-dans-le-champ", "Là, vous êtes vraiment dans le champ.", "Vous êtes dans le champ de la caméra."),
            Triple("en-tant-que", "Je te parle en tant qu'ami.", "J'en ai tant que je m'y perds."),
            Triple("d-ailleurs", "Elle vient, d'ailleurs.", "Pour qui vient d'ailleurs, c'est difficile."),
            Triple("d-ailleurs", "Il vient d'ailleurs de partir.", "Ses parents venaient d'ailleurs."),
            Triple("au-secours", "Au secours ! Il ne sait pas nager !", "Le chevalier vola au secours de la reine."),
            Triple("comme-tu-veux", "Fais comme tu veux.", "Comme tu veux partir, partons."),
            Triple("ca-me-va", "Samedi, ça me va.", "Ça me va droit au cœur."),
            Triple("ca-ne-fait-rien", "Ça ne fait rien, j'en ai un autre.", "Ça ne fait rien contre la douleur."),
            Triple("bien-se-passer", "Tout va bien se passer.", "On peut bien se passer de lui."),
            Triple("se-faire-mal", "Il s'est fait mal au dos.", "Il s'est fait mal voir."),
            Triple("bonne-soiree", "Passez une bonne soirée !", "J'ai passé une bonne soirée."),
            Triple("bon-week-end", "Je te souhaite un bon week-end.", "Tu as eu un bon week-end ?"),
            Triple("bonne-fin-de-semaine", "Bonne fin de semaine, à lundi !", "C'était une bonne fin de semaine."),
            Triple("tiens-tenez", "Tiens, il neige !", "Tiens la porte, il neige !"),
            Triple("tiens-tenez", "Ah, tenez ! Voilà vos clés.", "Vous tenez ? Je lâche."),
            Triple("vas-y", "Allez, vas-y, raconte !", "Vas-y en train."),
            Triple("vas-y", "— Je peux ? — Allez-y.", "Allez-y doucement."),
            Triple("bravo", "Oh, bravo à tous !", "Un grand bravo aux organisateurs."),
            Triple("pardon", "Pardon, je descends ici.", "Il a demandé pardon à son frère."),
            Triple("attention", "Attention, ça glisse !", "Fais bien attention !"),
            Triple("coucou", "Coucou les amis !", "On entend un coucou dans la forêt."),
            Triple("bravo", "Eh bien bravo !", "C'est bien un bravo."),
            Triple("mince", "Mince, j'ai raté mon bus !", "Il est grand, mince, brun."),
            Triple("mince", "Oh mince, je suis en retard.", "Elle est grande, mince, brune."),
            Triple("mince", "Mince, belle surprise !", "Mince, grande et élégante, elle entra."),
            Triple("mince", "Mince alors !", "3 mince, 2 gras."),
            Triple("sante", "Levons nos verres : santé !", "À ta santé !"),
            Triple("allez", "Allez, courage !", "Vous allez, je crois, trop vite."),
            Triple("allez", "Allez les Bleus !", "Allez les voir !"),
            Triple("allez", "Allez hop, on y va !", "Allez le chercher."),
            Triple("voyons", "Mais voyons, c'est évident !", "Nous nous voyons, mais rarement."),
            Triple("allons-y", "Il est tard, allons-y !", "Allons-y à pied."),
            Triple("vive", "Vive l'été !", "Elle est vive, la petite."),
            Triple("vive", "Vive nous !", "Vive et drôle, elle plaît à tous."),
            Triple("vive", "Vive Noël !", "Il faut qu'elle vive la ville."),
            Triple("vive", "Que vive la République !", "Il faut que vive la mémoire."),
            Triple("la-vache", "Oh la vache, c'est cher !", "La vache, le cochon et la poule."),
            Triple("la-vache", "Deux cents euros ? La vache !", "La vache mange de l'herbe."),
            Triple("la-vache", "La vache, c'est cher !", "La vache, c'est un animal calme."),
            Triple("la-vache", "Oh la vache, elle a raison.", "La vache, elle dort debout."),
            Triple("la-vache", "La vache, qui a fait ça ?", "La vache, qui dormait, se leva."),
            Triple("mon-dieu", "Mon Dieu, tu m'as fait peur !", "Il a prié mon Dieu."),
            Triple("mon-dieu", "Mon Dieu que c'est beau !", "Je prie mon Dieu que tu viennes."),
            Triple("mon-dieu", "Mon Dieu, comme il a grandi !", "Je n'ai que mon Dieu."),
            Triple("mon-dieu", "Oh mon Dieu comme il a grandi !", "Il est comme mon Dieu."),
            Triple("ca-alors", "Ça alors ! Toi ici !", "Il a fait ça alors qu'il était malade."),
            Triple("ca-alors", "Eh bien ça alors !", "Il aime ça alors ?"),
            Triple("c-est-pas-vrai", "Non, c'est pas vrai !", "C'est pas vrai que je mens."),
            Triple("c-est-pas-vrai", "C'est pas vrai ça !", "C'est pas vrai ça que tu dis."),
            Triple("qc-voyons-donc", "Mais voyons donc !", "Voyons donc ce qu'il dit."),
            Triple("dis-donc", "Dites donc, vous !", "Dis donc à ta sœur de venir."),
            Triple("dis-donc", "Dis donc toi !", "Dis donc toi-même la vérité."),
            Triple("dis-donc", "Eh bien dis donc !", "Tu me dis donc !"),
            Triple("dis-donc", "C'est cher dis donc.", "Je le dis donc."),
            Triple("quel-dommage", "Quel dommage que tu partes !", "Quel dommage a-t-il causé ?"),
            Triple("quel-dommage", "Quel dommage pour lui !", "Quel dommage est couvert ?"),
            Triple("a-table", "À table, les enfants !", "On est quatre à table."),
            Triple("a-table", "Allez, à table !", "À table, on parle peu."),
            Triple("pas-mal", "Il est pas mal, ton dessin.", "Il y a pas mal de monde."),
            Triple("pas-mal", "Pas mal du tout !", "Je n'ai pas mal."),
            Triple("pas-mal", "C'est pas mal.", "Je m'en fiche pas mal."),
            Triple("a-la-tienne", "Santé ! — À la vôtre !", "Je préfère ma voiture à la tienne."),
            Triple("a-la-prochaine", "Merci, à la prochaine !", "On descend à la prochaine station."),
            Triple("a-l-aide", "Il appelle à l'aide.", "Il mange à l'aide d'une cuillère."),
            Triple("au-voleur", "Elle a crié au voleur.", "Le juge parle au voleur."),
            Triple("bien-joue", "Ah, bien joué !", "Il a bien joué son rôle."),
            Triple("bien-joue", "Ouais bien joué !", "Tu as bien joué."),
            Triple("et-alors", "— Il est riche. — Et alors ?", "Et alors il est parti."),
            Triple("et-alors", "Et alors ?", "Et alors…"),
            Triple("pas-de-souci", "Pas de souci, je m'en occupe.", "Ne te fais pas de souci."),
            Triple("pas-de-souci", "Ok pas de souci.", "Il n'a pas de souci."),
            Triple("ne-t-inquiete-pas", "Mais ne vous inquiétez pas !", "Ça ne t'inquiète pas ?"),
            Triple("ne-t-inquiete-pas", "T'inquiète pas !", "Ça t'inquiète pas ?"),
            Triple("ne-t-inquiete-pas", "Vous inquiétez pas !", "Vous vous inquiétez pas ?"),
            Triple("fr-t-inquiete", "T'inquiète, ça va aller.", "Est-ce que ça t'inquiète ?"),
            Triple("ca-va-aller", "T'inquiète, ça va aller.", "Ça va aller mieux demain."),
            Triple("c-est-ca", "Oui, c'est ça.", "C'est ça le problème."),
            Triple("c-est-ca", "C'est ça !", "C'est ça, la vie."),
            Triple("bonne-annee", "Je vous souhaite une bonne année.", "C'était une bonne année."),
            Triple("bonne-annee", "Bonne année !", "Quelle bonne année !"),
            Triple("bon-apres-midi", "Bonne après-midi !", "C'était une bonne après-midi."),
            Triple("bonne-route", "Vous partez ? Bonne route !", "Ce n'est pas la bonne route."),
            Triple("bonne-route", "Faites bonne route !", "Tu as fait bonne route ?"),
            Triple("allo", "Allô ? C'est Marie.", "Ah ! C'est Marie."),
            Triple("je-t-aime", "Je t'aime, papa.", "Je t'aime bien, mais on n'est qu'amis."),
            Triple("ca-va", "Salut, ça va ?", "Ça va, merci."),
            Triple("ca-va", "Tu es tout pâle. Ça va ?", "Ça va prendre combien de temps ?"),
            Triple("et-toi", "Et toi, tu viens ?", "Il est assis entre elle et toi ?"),
            Triple("et-toi", "Ça va bien, merci. Et vous ?", "Et vous partez déjà ?"),
            Triple("toi-aussi", "Merci, vous aussi !", "Je l'ai fait pour vous aussi bien que pour moi."),
            Triple("qu-est-ce-qu-il-y-a", "Qu'est-ce qu'il y a encore ?", "Qu'est-ce qu'il y a dans ce sac ?"),
            Triple("qu-est-ce-qui-se-passe", "Qu'est-ce qui se passe ici ?", "Qu'est-ce qui se passe si je clique ?"),
            Triple("qu-est-ce-que-c-est", "Qu'est-ce que c'est que ce bruit ?", "Qu'est-ce que c'est beau !"),
            Triple("je-dois-y-aller", "Il est tard, je dois y aller.", "Je dois y aller en train."),
            Triple("j-arrive", "Oui, j'arrive !", "Quand j'arrive, il dort."),
            Triple("j-arrive", "J'arrive, ne partez pas !", "J'arrive à Lyon demain."),
            Triple("j-arrive", "Je ferme la porte et j'arrive.", "J'arrive 5 minutes avant toi."),
            Triple("depeche-toi", "Alors dépêchez-vous !", "Dépêche-toi de manger."),
            Triple("tais-toi", "Tais-toi, j'écoute !", "Tais-toi une minute."),
            Triple("asseyez-vous", "Entrez, asseyez-vous.", "Assieds-toi sur ce tabouret."),
            Triple("bonnes-vacances", "Bonnes vacances à tous !", "On a passé de bonnes vacances."),
            Triple("etre-allergique-a", "Mon frère est allergique aux chats.", "Mon frère est allergique."),
        )
        for ((card, meant, not) in phrases) {
            assertTrue(card in opened(meant), "$meant doesn't open $card")
            assertTrue(card !in opened(not), "$not opens $card")
        }
        // Looked up on its own, a word is the verb.
        assertEquals(listOf("lx-tenir-verb"), opened("tiens"))
        assertEquals("lx-tenir-verb", marker.singleWords("Tiens, il neige !").first().word?.id)
    }

    @Test
    fun originalReadingGlossariesCoverRareWords() {
        val deckDir = deckDir()
        val baseWords = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries.map {
                MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All, otherForms = it.variants.otherForms)
            }
        }
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val grammar = GrammarWords.markWords(GrammarWords.parse(File(deckDir, "grammar.json").readText()))
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts.associateBy { it.id }

        val decks = WordMarker(baseWords, forms, grammar)
        fun glossaryOf(text: ReadingText) =
            WordMarker(text.glossary.map { MarkWord("glossary:${it.term}", it.term, it.en, Level.C2) }, forms, emptyList())

        /** The words of [passage], and whether the decks or the text's own [glossary] know each. */
        fun words(passage: String, glossary: WordMarker): List<Pair<String, Boolean>> {
            val own = glossary.marks(passage)
            return decks.tappable(passage).map { word ->
                word.text to (word.word != null || own.any { it.start < word.end && word.start < it.end })
            }
        }

        fun resolvedIn(textId: String): Set<String> {
            val text = reading.getValue(textId)
            val glossary = glossaryOf(text)
            return text.paragraphs.flatMap { words(it.fr, glossary) }.filter { it.second }.map { it.first }.toSet()
        }

        val corbeau = resolvedIn("corbeau-renard")
        assertTrue("phénix" in corbeau, "phénix should be resolved in corbeau-renard")
        assertTrue("perché" in corbeau, "perché should be resolved in corbeau-renard")

        val cigale = resolvedIn("cigale-fourmi")
        for (w in listOf("cigale", "dépourvue", "prêteuse", "emprunteuse")) {
            assertTrue(w in cigale, "$w should be resolved in cigale-fourmi")
        }

        val albatros = resolvedIn("albatros")
        for (w in listOf("albatros", "piteusement", "ailé", "mime", "infirme", "exilé", "nuées")) {
            assertTrue(w in albatros, "$w should be resolved in albatros")
        }

        val parure = resolvedIn("la-parure")
        for (w in listOf("parée", "déclassée", "caste", "finesse", "native", "souplesse")) {
            assertTrue(w in parure, "$w should be resolved in la-parure")
        }

        assertTrue("rivalité" in resolvedIn("combray"))
        assertTrue("ô" in resolvedIn("il-pleure"))

        // Every non-proper-noun word across all the reading texts must be covered by the decks + passage glossary.
        val properNouns = setOf(
            "agnella", "alluye", "alsace", "amérique", "angleterre", "angéline", "antoine", "aouda", "apollo", "aramis",
            "aristophane", "aristote", "arsène", "artagnan", "athos", "aubain", "avenant", "babylone", "baptiste", "bartholo", "basile",
            "beaumanoir", "benali", "berlin", "bertrand", "billot", "blanquette", "bologne", "bombay", "bordeaux", "boston",
            "bouchard", "bretagne", "brébeuf", "cabriole", "cadichon", "calcutta", "californie", "camille", "canada", "candide", "carabas", "cendrillon",
            "chagny", "chapdelaine", "charles", "charmant", "chartres", "christine", "claire", "clam", "clèves", "colbert",
            "colin", "combourg", "combray", "coulanges", "créquy", "cunégonde", "césar", "daaé", "delmas", "descartes", "didier", "digne", "dijon", "dombes",
            "dreyfus", "drôlette", "duguesclin", "eldorado", "emilie", "enzo", "erik", "etienne", "eugène", "europe", "f", "fanchon",
            "fix", "florence", "florine", "fogg", "fontaine", "forestier", "france", "francisco", "franklin", "frantz", "français",
            "françois", "félicité", "félix", "gabriel", "gabrielle", "gagnon", "galifron", "ganimard", "gaspé", "gaston", "gatineau", "geffosses",
            "georges", "gilles", "gordon", "grenoble", "gringoire", "haddad", "hallier", "hamel", "harfleur", "hauterive", "henri", "hong", "horace", "hubert", "hugo",
            "ier", "ii", "iii", "inde", "inès", "ite", "iv", "ix", "jean", "jeanne", "jefferson", "jesrad", "joe",
            "josiane", "josée", "julien", "jupiter", "karim", "kong", "lac-saint-jean", "laigle", "latulipe", "lauzun", "laval", "lavaltrie",
            "lavoie", "lefèvre", "lemoine", "lille", "locke", "loisel", "londres", "lorraine", "lou", "louis", "louise", "louvre", "lucas", "lupin", "lyon",
            "léa", "léon", "léonie", "madrid", "maillard", "maintenon", "malo", "malvina", "marc", "marchiennes", "maria", "marie",
            "marseillaise", "martin", "martine", "mathilde", "maude", "maupassant", "mcgill", "melaine", "mercier", "micromégas", "mignone",
            "mireille", "missa", "mme", "moabdar", "montboissier", "montbrun", "montpensier", "montréal", "montsou", "morel", "myriel",
            "méditerranée", "nadia", "nadège", "nanterre", "nantes", "nelly", "new", "nicolas", "nora", "nouvelle-orléans", "noémie", "o", "orléans", "oromase", "palais-royal", "pangloss",
            "paquette", "paris", "passepartout", "paty", "paul", "perrault", "perrette", "perrin", "phileas", "pierre", "pierrot",
            "pilou", "porthos", "proust", "provence", "péribonka", "quimper", "quint", "québec", "r", "rageuse", "ramponneau",
            "raoul", "renart", "renaude", "retz", "rohan", "rome", "rose", "rosette", "roussel", "roux", "rozaine",
            "saint-laurent", "samira", "samuel", "san", "sandrine", "sarre", "saturne", "seguin", "seine", "sido", "simon", "sirius",
            "socrate", "solène", "sophie", "soussio", "suède", "suez", "thierry", "thomas", "toucques", "tours", "truitonne", "tréville", "underdown", "v",
            "valbrune", "valjean", "vallière", "vasselot", "vi", "victor", "vidal", "vii", "viii", "violette", "voltaire", "washington", "x", "xavier", "xi", "xiv", "xv",
            "yasmine", "yokohama", "york", "zadig", "ève", "élodie", "élysées", "émile", "états-unis", "étienne",
            // In the texts about culture.
            "agecanonix", "agnan", "alceste", "alice", "annie", "arthur", "astérix", "cléo", "damien", "emma", "exupéry", "geoffroy", "hana", "idéfix",
            "julie", "kate", "lauzon", "lucky", "luke", "léo", "megan", "michel", "mozart", "mélanie", "napoléon", "obélix", "omar", "rimouski", "rossi",
            "saguenay", "tino", "tintin", "tom", "tremblay", "william", "zoé",
        )
        val uncovered = mutableListOf<String>()
        val deadGloss = mutableListOf<String>()
        for (text in reading.values) {
            val glossary = glossaryOf(text)
            // Footnotes (a modern spelling, a translation of a regional line) are tappable too.
            val passages = text.paragraphs.flatMap { listOfNotNull(it.fr, it.footnote) }
            val matchedGlossIds = passages.flatMap { glossary.marks(it) }.map { it.word.id }.toSet()
            val joinedLower = (listOf(text.title) + passages)
                .joinToString("\n").lowercase().replace('’', '\'')
            for (g in text.glossary) {
                val gid = "glossary:${g.term}"
                if (gid !in matchedGlossIds) {
                    val words = g.term.lowercase().replace('’', '\'')
                        .replace(Regex("\\([^)]*\\)"), "")
                        .replace("…", " ")
                        .replace("...", " ")
                        .split(Regex("\\s+"))
                        .filter { it.length >= 3 && it !in setOf("dans", "avec", "pour", "faire", "avoir", "être", "sans", "plus", "tout", "pas", "son", "une", "des", "les") }
                    val stemFound = words.isNotEmpty() && words.any { w -> w.take(minOf(w.length, 3)) in joinedLower }
                    if (!stemFound) {
                        deadGloss += "${text.id}: '${g.term}'"
                    }
                }
            }
            // Found by reading the list under the text, not by a tap: « exécration » in « avoir en exécration ».
            val listed = text.glossary.flatMap { it.term.lowercase().split(' ') }.toSet()
            for ((word, known) in passages.flatMap { words(it, glossary) }) {
                val lower = word.lowercase()
                if (!known && lower.length > 1 && lower !in properNouns && lower !in listed) uncovered += "${text.id}: '$word'"
            }
        }
        assertTrue(deadGloss.isEmpty(), "Unused reading glossary terms (${deadGloss.size}):\n${deadGloss.joinToString("\n")}")
        assertTrue(uncovered.isEmpty(), "Uncovered reading words (${uncovered.size}):\n${uncovered.distinct().joinToString("\n")}")
    }

    @Test
    fun almostEveryWordInTheLessonsAndStoriesMeansSomething() {
        val marker = bundledMarker()
        val deckDir = deckDir()
        val lessons = Lessons.parse(File(deckDir, "lessons.json").readText()).lessons
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts
        val texts = lessons.flatMap { l -> l.examples.map { it.fr } } +
            reading.filter { it.kind == ReadingKind.Retold }.flatMap { t -> t.paragraphs.map { it.fr } }
        val words = texts.flatMap { marker.tappable(it) }
        val unknown = words.filter { it.word == null }
        val share = 1.0 - unknown.size.toDouble() / words.size
        assertTrue(
            share > 0.975,
            "only ${(share * 1000).toInt() / 10.0}% of ${words.size} words have a meaning; unknown: " +
                unknown.groupingBy { it.text }.eachCount().entries.sortedByDescending { it.value }.take(40),
        )
    }

    private fun deckDir(): File = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "lessons.json").isFile }

    /** « Bienvenue » answers « merci » in Québec, and « t'sé » is « tsé » with another spelling. */
    @Test
    fun aReplyToThanksAndTheOtherSpellingOfTseOpenTheirCards() {
        val marker = bundledMarker()
        fun opens(text: String, surface: String) = marker.tappable(text).filter { text.substring(it.start, it.end) == surface }.map { it.word?.id }
        for (reply in listOf("— Merci ! — Bienvenue !", "Merci beaucoup. Bienvenue !", "Merci, madame.\n– Bienvenue.")) {
            assertEquals(listOf("bienvenue-qc"), opens(reply, "Bienvenue"), reply)
        }
        for (welcome in listOf("Bienvenue !", "Merci. Bienvenue à bord !", "Merci et bienvenue !", "Bonjour ! Bienvenue !")) {
            val word = if ("Bienvenue" in welcome) "Bienvenue" else "bienvenue"
            assertTrue(opens(welcome, word).single() != "bienvenue-qc", welcome)
        }
        assertEquals(listOf("qc-tse"), opens("C'est long, t'sé.", "t'sé"))
        assertEquals(listOf("qc-tse"), opens("C'est long, t’sé.", "t’sé"))
        assertEquals(listOf("qc-tse"), opens("C'est long, tsé.", "tsé"))
    }

    private fun bundledMarker(exceptions: List<TapException> = TAP_EXCEPTIONS, topics: Boolean = false): WordMarker {
        val deckDir = deckDir()
        val words = (listOf("core.json", "frequency.json") + if (topics) listOf("topics.json") else emptyList()).flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries.map {
                MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All, feminine = it.feminine, otherForms = it.variants.otherForms)
            }
        }
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val grammar = GrammarWords.markWords(GrammarWords.parse(File(deckDir, "grammar.json").readText()))
        return WordMarker(words, forms, grammar, exceptions)
    }

    @Test
    fun whatIsPointedAtIsANoun() {
        val marker = bundledMarker(topics = true)
        fun id(text: String, word: String) = marker.tappable(text).firstOrNull { text.substring(it.start, it.end) == word }?.word?.id
        for ((text, word, card) in listOf(
            Triple("Ce livre-là est vieux.", "livre", "le-la-livre"),
            Triple("Ce vieux livre-là.", "livre", "le-la-livre"),
            Triple("Cet été-là, il faisait chaud.", "été", "lx-ete-noun"),
            Triple("Cette porte-ci est fermée.", "porte", "lx-porte-noun"),
            Triple("Ce son-là est joli.", "son", "lx-son-noun"),
            Triple("Cette nouvelle-là est bonne.", "nouvelle", "lx-nouvelle-noun"),
            Triple("Ce jour-là, il pleuvait.", "jour", "lx-jour-noun"),
            Triple("Je suis-là.", "suis", "lx-etre-verb"),
        )) assertEquals(card, id(text, word), text)
    }

    @Test
    fun anOrderToLeaveIsOneExpression() {
        val marker = bundledMarker(topics = true)
        for ((text, words) in listOf("Va-t'en !" to "Va-t'en", "Va-t’en vite !" to "Va-t’en", "Allez-vous-en !" to "Allez-vous-en", "Allons-nous-en." to "Allons-nous-en")) {
            val first = marker.tappable(text).first()
            assertEquals(words, text.substring(first.start, first.end))
            assertEquals("s-en-aller", first.word?.id, text)
        }
        for ((text, words) in listOf("Ne t'en va pas !" to "t'en va", "Ne vous en allez pas." to "vous en allez", "Ne nous en allons pas déjà." to "nous en allons")) {
            val leave = marker.tappable(text)[1]
            assertEquals(words, text.substring(leave.start, leave.end))
            assertEquals("s-en-aller", leave.word?.id, text)
        }
        assertEquals("lx-aller-verb", marker.tappable("Va-t-il partir ?").first().word?.id)
        assertEquals(listOf("Va-t", "en"), marker.singleWords("Va-t'en !").map { "Va-t'en !".substring(it.start, it.end) })
    }

    @Test
    fun aPlaceOpensItsCardAndTheWordSpelledLikeItItsOwn() {
        val marker = bundledMarker(topics = true)
        fun id(text: String, word: String) = marker.tappable(text).firstOrNull { text.substring(it.start, it.end) == word }?.word?.id
        val opened = listOf(
            Triple("J'habite à Paris.", "Paris", "tp-paris"),
            Triple("Ils ont fait des paris.", "paris", "lx-pari-noun"),
            Triple("Un aller simple pour Bordeaux.", "Bordeaux", "tp-bordeaux"),
            Triple("Un pull bordeaux.", "bordeaux", "lx-bordeaux-adj"),
            Triple("Il traverse la Manche.", "Manche", "tp-la-manche"),
            Triple("La manche est trop longue.", "manche", "le-la-manche"),
            Triple("On habite en Champagne.", "Champagne", "tp-champagne"),
            Triple("On boit du champagne.", "champagne", "lx-champagne-noun"),
            Triple("On habite en Bourgogne.", "Bourgogne", "tp-bourgogne"),
            Triple("On a bu un bourgogne.", "bourgogne", "lx-bourgogne-noun"),
            Triple("Bourgogne ou bordeaux ?", "Bourgogne", "lx-bourgogne-noun"),
            Triple("Ils sont partis en Corse.", "Corse", "tp-corse"),
            Triple("Mon voisin est corse.", "corse", "corse"),
            // The « Le » of the name is in « au » and « du », but a haven keeps its card.
            Triple("Je vais au Havre.", "Havre", "tp-le-havre"),
            Triple("Elle vient du Havre.", "Havre", "tp-le-havre"),
            Triple("Le Havre est un port.", "Le Havre", "tp-le-havre"),
            Triple("Le havre est calme.", "havre", "lx-havre-noun"),
            Triple("Elle va à La Réunion.", "La Réunion", "tp-la-reunion"),
            Triple("La réunion commence.", "réunion", "lx-reunion-noun"),
            Triple("Il habite à La Rochelle.", "La Rochelle", "tp-la-rochelle"),
            Triple("Ils habitent au Lac-Saint-Jean.", "Lac-Saint-Jean", "tp-lac-saint-jean"),
            Triple("La Côte d’Azur est en France.", "Côte d’Azur", "tp-cote-d-azur"),
            Triple("Le pont traverse le Saint-Laurent.", "Saint-Laurent", "tp-saint-laurent"),
            Triple("Un Corse m'a répondu.", "Corse", "corse"),
            Triple("Champagne pour tout le monde !", "Champagne", "lx-champagne-noun"),
            Triple("La Champagne est une région.", "Champagne", "tp-champagne"),
            Triple("Manche longue ou courte ?", "Manche", "le-la-manche"),
            Triple("Nice est une ville.", "Nice", "tp-nice"),
            Triple("C'est nice !", "nice", null),
            // A town with the name of the river. « Laurent » isn't « laurer ».
            Triple("Elle habite à Saint-Laurent.", "Saint-Laurent", null),
            Triple("Elle habite à Saint-Laurent.", "Laurent", null),
            Triple("Elle habite à Laval.", "Laval", "tp-laval"),
            // The university and the streets have the name of a person.
            Triple("L'université Laval est à Québec.", "Laval", null),
            Triple("Elle étudie à l’Université Laval.", "Laval", null),
            Triple("L'université de Laval.", "Laval", "tp-laval"),
            Triple("Le magasin est rue Sherbrooke.", "Sherbrooke", null),
            Triple("La rue de Paris.", "Paris", "tp-paris"),
            // Someone with the name of a town.
            Triple("M. Laval est arrivé.", "Laval", null),
            Triple("M. Champagne est arrivé.", "Champagne", null),
            Triple("Mme Paris est arrivée.", "Paris", null),
            Triple("Pierre Laval est arrivé.", "Laval", null),
            // The wine and the person, though a learner gives them a capital.
            Triple("On boit du Champagne.", "Champagne", "lx-champagne-noun"),
            Triple("On a ouvert une bouteille de Champagne.", "Champagne", "lx-champagne-noun"),
            Triple("Un vin de Champagne.", "Champagne", "tp-champagne"),
            Triple("Je préfère le Bordeaux.", "Bordeaux", "lx-bordeaux-noun"),
            Triple("Il vient de Bourgogne.", "Bourgogne", "tp-bourgogne"),
            Triple("Ce Corse est drôle.", "Corse", "corse"),
            Triple("Un café corse.", "corse", "corse"),
            Triple("Le chef corse la sauce.", "corse", "lx-corser-verb"),
            // Longer names.
            Triple("Elle vit en Grande-Bretagne.", "Bretagne", null),
            Triple("La Nouvelle-Écosse.", "Nouvelle-Écosse", null),
            Triple("La Nouvelle-France.", "Nouvelle-France", null),
            Triple("Le Nouveau-Brunswick.", "Nouveau-Brunswick", null),
            Triple("La Nouvelle-Zélande.", "Nouvelle-Zélande", "nouvelle-zelande"),
            Triple("On chante la Marseillaise.", "Marseillaise", null),
            Triple("Une Marseillaise chante.", "Marseillaise", "tp-marseillais"),
            Triple("La cuisine marseillaise.", "marseillaise", "tp-marseillais"),
            Triple("Elle vit en Champagne-Ardenne.", "Champagne", "tp-champagne"),
            Triple("Elle vit en Corse-du-Sud.", "Corse", "tp-corse"),
            Triple("Une demi-manche.", "manche", "le-la-manche"),
            Triple("Un rocher percé par la mer.", "rocher", "lx-rocher-noun"),
            Triple("Elle vit en Colombie-Britannique.", "Colombie", null),
            Triple("Elle vit en Colombie.", "Colombie", "colombie"),
            // An island, and the note.
            Triple("On va à l'île de Ré.", "Ré", null),
            Triple("Le ré est faux.", "ré", "lx-re-noun"),
            Triple("On voit le rocher Percé.", "rocher Percé", "tp-rocher-perce"),
            Triple("Elle habite à Percé.", "Percé", null),
            Triple("Les monts blancs de neige.", "monts", "lx-mont-noun"),
            // Written another way, or typed with no capital.
            Triple("J'habite à paris.", "paris", "tp-paris"),
            Triple("J'habite à nice.", "nice", "tp-nice"),
            Triple("Les bords de la seine.", "seine", "tp-seine"),
            Triple("Un t-shirt à manche longue.", "manche", "le-la-manche"),
            Triple("Les îles de la Madeleine.", "îles de la Madeleine", "tp-iles-de-la-madeleine"),
            Triple("Le mont Saint-Michel est beau.", "mont Saint-Michel", "tp-mont-saint-michel"),
            Triple("Le St-Laurent est large.", "St-Laurent", "tp-saint-laurent"),
            Triple("Sur les Champs-Elysées.", "Champs-Elysées", "tp-champs-elysees"),
            Triple("Sur les Champs Élysées.", "Champs Élysées", "tp-champs-elysees"),
            Triple("Elle habite à St-Malo.", "St-Malo", "tp-saint-malo"),
            Triple("Le Mont Saint Michel est beau.", "Mont Saint Michel", "tp-mont-saint-michel"),
            // Other titles and first names, and what only looks like them.
            Triple("Le Dr Laval est arrivé.", "Laval", null),
            Triple("Dr. Laval est arrivé.", "Laval", null),
            Triple("Le professeur Laval est arrivé.", "Laval", null),
            Triple("Me Laval est arrivé.", "Laval", null),
            Triple("Sophie Champagne est arrivée.", "Champagne", null),
            Triple("Claude Champagne était compositeur.", "Champagne", null),
            Triple("François-Philippe Champagne est arrivé.", "Champagne", null),
            Triple("Avec Sophie, Paris est belle.", "Paris", "tp-paris"),
            Triple("DR Congo", "Congo", "congo"),
            // More wines, and the city after « venir de ».
            Triple("Un vieux Bordeaux.", "Bordeaux", "lx-bordeaux-noun"),
            Triple("Le vieux Bordeaux.", "Bordeaux", "tp-bordeaux"),
            Triple("Du bon Champagne.", "Champagne", "lx-champagne-noun"),
            Triple("Mon Champagne préféré.", "Champagne", "lx-champagne-noun"),
            Triple("Deux Champagne, s'il vous plaît.", "Champagne", "lx-champagne-noun"),
            Triple("Un peu de Bordeaux.", "Bordeaux", "lx-bordeaux-noun"),
            Triple("Je ne viens pas de Bordeaux.", "Bordeaux", "tp-bordeaux"),
            // « Corse » after an adjective or a verb, and « corser » with its object.
            Triple("Un chant traditionnel corse.", "corse", "corse"),
            Triple("Il parle corse.", "corse", "corse"),
            Triple("La loi corse du 13 mai.", "corse", "corse"),
            Triple("Le fromage corse le plus connu.", "corse", "corse"),
            Triple("L'affaire se corse.", "corse", "lx-corser-verb"),
            Triple("La sauce corse le plat.", "corse", "lx-corser-verb"),
            Triple("Un Paris populaire.", "Paris", "tp-paris"),
            Triple("Elle est Argentine.", "Argentine", "lx-argentin-adj"),
            Triple("Dijon (Bourgogne)", "Bourgogne", "tp-bourgogne"),
            Triple("La Nouvelle-Bretagne.", "Bretagne", null),
            Triple("Le vignoble de Lavaux.", "Lavaux", null),
            // All in capitals.
            Triple("LA RÉUNION COMMENCE.", "RÉUNION", "lx-reunion-noun"),
            Triple("L'ÎLE DE LA RÉUNION.", "LA RÉUNION", "tp-la-reunion"),
            Triple("LA PREMIÈRE MANCHE.", "MANCHE", "le-la-manche"),
            Triple("UN MAGNUM DE CHAMPAGNE.", "CHAMPAGNE", "lx-champagne-noun"),
            Triple("ELLE VIT EN CHAMPAGNE.", "CHAMPAGNE", "tp-champagne"),
            Triple("ELLE VIT À PARIS.", "PARIS", "tp-paris"),
        )
        assertEquals(opened, opened.map { (text, word, _) -> Triple(text, word, id(text, word)) })
    }

    /** « À coup de » and « à coups de » are one card, whichever a text has. */
    @Test
    fun aPhraseWrittenAnotherWayOpensTheSameCard() {
        val marker = bundledMarker(topics = true)
        fun opened(text: String) = marker.tappable(text).mapNotNull { it.word?.id }
        val sentences = mapOf(
            "Il a réussi à coup de millions." to "a-coups-de",
            "Il a cassé le mur à coups de marteau." to "a-coups-de",
            "De toutes façons, il est trop tard." to "de-toute-facon",
            "En tous cas, moi, je serai là." to "en-tout-cas",
            "Il pleure à tous moments." to "a-tout-moment",
            "Elle a tenu bon contre vent et marée." to "contre-vents-et-marees",
            "La presse tire à boulet rouge sur le gouvernement." to "tirer-a-boulets-rouges",
            "Elle est sortie sur la pointe du pied." to "sur-la-pointe-des-pieds",
            "Elle doit le connaître sur le bout du doigt." to "sur-le-bout-des-doigts",
            "J'ai perdu mon porte-clé." to "porte-cles",
            "La salle de bain est libre." to "tp-salle-de-bains",
        )
        for ((text, card) in sentences) assertTrue(card in opened(text), "$text: ${opened(text)}")
        assertTrue("a-coups-de" !in opened("Tout à coup, de gros nuages sont arrivés."))
        assertTrue("a-coups-de" !in opened("Il a reçu un coup de bâton."))
    }

    @Test
    fun aNounOfSeveralWordsOpensItsCardAndEachWordAloneItsOwn() {
        val marker = bundledMarker(topics = true)
        fun opened(text: String) = marker.marks(text).associate { text.substring(it.start, it.end) to it.word.id }

        val together = mapOf(
            "Il épluche des pommes de terre." to ("pommes de terre" to "tp-pomme-de-terre"),
            "J'ai des maux de tête." to ("maux de tête" to "tp-mal-de-tete"),
            "Les animaux de compagnie sont interdits." to ("animaux de compagnie" to "tp-animal-de-compagnie"),
            "Il y a deux centres commerciaux." to ("centres commerciaux" to "tp-centre-commercial"),
            "Ils vendent des appareils photo." to ("appareils photo" to "tp-appareil-photo"),
            "Elle porte des boucles d'oreilles." to ("boucles d'oreilles" to "tp-boucle-d-oreille"),
            "Ce sont des femmes d'affaires." to ("femmes d'affaires" to "tp-homme-d-affaires"),
            "Il a une petite amie." to ("petite amie" to "tp-petit-ami"),
            "Mes grands-parents arrivent." to ("grands-parents" to "tp-grands-parents"),
            "C'est un nouveau réseau social." to ("réseau social" to "tp-reseaux-sociaux"),
            "Il reste un petit pois." to ("petit pois" to "tp-petits-pois"),
            "La salle de bain est libre." to ("salle de bain" to "tp-salle-de-bains"),
            "L'agence de voyage est fermée." to ("agence de voyage" to "tp-agence-de-voyages"),
            "On va au centre d'achat." to ("centre d'achat" to "tp-centre-d-achats"),
            "J'aime le beurre de cacahuètes." to ("beurre de cacahuètes" to "tp-beurre-de-cacahuete"),
        )
        for ((text, expected) in together) assertEquals(expected.second, opened(text)[expected.first], text)

        val apart = opened("Une pomme est tombée par terre, dans la salle, sur le sac et la machine.")
        assertEquals("lx-pomme-noun", apart["pomme"])
        assertEquals("lx-salle-noun", apart["salle"])
        assertEquals("lx-sac-noun", apart["sac"])
        assertEquals("lx-machine-noun", apart["machine"])
        assertTrue(marker.tappable("Je l'ai vu quelque part.").any { it.word?.id == "grammar:quelque part" })
    }

    @Test
    fun aHeroineIsNoDrug() {
        val marker = bundledMarker()
        fun opened(text: String) = marker.tappable(text).first { text.substring(it.start, it.end).lowercase().startsWith("héroïne") }.word?.id
        for (text in listOf("Non, c'est son héroïne.", "L'héroïne déplace les objets par télékinésie.", "C'est l'héroïne du film.", "Les héroïnes du roman sont sœurs.")) {
            assertEquals("lx-heros-noun", opened(text), text)
        }
        for (text in listOf("Il a arrêté l'héroïne il y a dix ans.", "Il est accro à l'héroïne.", "La police a trouvé dix kilos d'héroïne.", "l'héroïne")) {
            assertEquals("heroine-drug", opened(text), text)
        }
    }

    @Test
    fun theMenuLeavesOtherCardsToTheirOwnPage() {
        val marker = bundledMarker(topics = true)
        fun opened(text: String, form: String) = marker.tappable(text).firstOrNull { text.substring(it.start, it.end) == form }?.word?.id

        assertEquals("tp-carte-d-identite", opened("La carte d'identité est là.", "carte d'identité"))
        assertEquals("tp-carte-postale", opened("J'ai reçu la carte postale.", "carte postale"))
        assertEquals("tp-carte-de-credit", opened("Où est la carte de crédit ?", "carte de crédit"))
        assertEquals("tp-carte-bancaire", opened("La carte bancaire ne marche pas.", "carte bancaire"))
        assertEquals("fr-carte-bleue", opened("Je paie avec la carte bleue.", "carte bleue"))
        assertEquals("tp-carte-vitale", opened("N'oublie pas la carte Vitale.", "carte Vitale"))
        assertEquals("tp-carte-menu", opened("On peut voir la carte ?", "la carte"))
        assertEquals("tp-carte-menu", opened("On peut voir la carte du restaurant ?", "la carte"))
        assertEquals("tp-carte-menu", opened("Voici la carte du jour.", "la carte"))
        for (map in listOf("La carte du monde est au mur.", "Regarde la carte du métro.", "Où est la carte mémoire ?", "J'ai oublié la carte routière.")) {
            assertEquals("lx-carte-noun", opened(map, "carte"), map)
        }
        assertEquals("tp-carte-menu", opened("Je regarde le menu de la semaine.", "le menu"))
    }

    @Test
    fun aSetPhraseLeavesTheSameWordsSaidPlainlyAlone() {
        val marker = bundledMarker(topics = true)
        fun opened(text: String, form: String) = marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(form, ignoreCase = true) }?.word?.id

        assertEquals("et-comment", opened("Tu viens ? Et comment !", "et comment"))
        assertEquals("lx-comment-adv", opened("Et comment fait-on ?", "comment"))
        assertEquals("a-l-avenir", opened("À l'avenir, préviens-moi.", "à l'avenir"))
        assertEquals("lx-avenir-noun", opened("Il pense à l'avenir.", "avenir"))
        assertEquals("lx-avenir-noun", opened("On réfléchit à l'avenir de la ville.", "avenir"))
        assertEquals("du-reste", opened("Du reste, il pleut.", "du reste"))
        assertEquals("lx-reste-noun", opened("Je m'occupe du reste.", "reste"))
        assertEquals("a-part", opened("À part ça, tout va bien.", "à part"))
        assertNull(opened("C'est un membre à part entière.", "à part"))
        assertEquals("c-est-bon", opened("Non, c'est bon, merci.", "c'est bon"))
        assertEquals("lx-bon-adj", opened("C'est bon signe.", "bon"))
        assertEquals("donner-le-jour", opened("Elle a donné le jour à deux filles.", "a donné le jour à"))
        assertEquals("lx-jour-noun", opened("Il a donné le jour et l'heure.", "jour"))
        assertEquals("faire-tache", opened("Cette tour fait tache.", "fait tache"))
        assertEquals("tache-stain", opened("L'idée a fait tache d'huile.", "tache"))
        assertEquals("fr-avoir-les-boules", opened("J'ai les boules.", "ai les boules"))
        assertEquals("lx-boule-noun", opened("Il a les boules de pétanque.", "boules"))
        assertEquals("a-croquer", opened("Elle est à croquer.", "à croquer"))
    }

    @Test
    fun aSpellingFromAMessageOrOfTheReformOpensItsCard() {
        val marker = bundledMarker(topics = true)
        fun opens(id: String, text: String) = assertTrue(marker.tappable(text).any { it.word?.id == id }, text)

        opens("s-il-vous-plait", "Un café, s'il te plait.")
        opens("bon-week-end", "Bon weekend !")
        opens("tp-boite-de-nuit", "La boite de nuit est fermée.")
        opens("lx-etre-verb", "Chuis fatigué.")
        opens("lx-minute-noun", "J'arrive dans 10 min.")
        opens("tp-deg", "C'est deg.")
        opens("tp-covid", "Le Covid-19 a tout changé.")
        opens("grammar:quoi", "C'est koi ?")
    }

    /** « J'en ai ma claque », « elle est sur ses gardes » and « je suis sur mes gardes », « c'est plus fort qu'elle ». */
    @Test
    fun aSetPhraseOpensForEveryPerson() {
        val marker = bundledMarker(topics = true)
        fun opens(id: String, text: String) = assertTrue(marker.tappable(text).any { it.word?.id == id }, text)

        for (text in listOf("J'en ai ma claque !", "Tu en as ta claque ?", "Il en a eu sa claque de ce travail.", "On en a notre claque.")) opens("en-avoir-sa-claque", text)
        for (text in listOf("Je suis sur mes gardes.", "Elle est sur ses gardes.", "Soyez sur vos gardes.")) opens("etre-sur-ses-gardes", text)
        opens("qc-etre-sur-son-trente-six", "J'étais sur mon trente-six.")
        opens("faire-ses-delices-de", "Les journaux font leurs délices de cette affaire.")
        opens("c-est-plus-fort-que-moi", "Il ment, c'est plus fort que lui.")
        opens("c-est-plus-fort-que-moi", "Elle rit, c'est plus fort qu'elle.")
        opens("ca-n-a-pas-de-sens", "Cela n'a aucun sens.")
        opens("fr-dur-de-la-feuille", "Elle est dure de la feuille.")
    }

    @Test
    fun aRegionalExpressionLeavesTheSameWordsSaidPlainlyAlone() {
        val marker = bundledMarker(topics = true)
        fun opened(text: String, form: String) = marker.tappable(text).firstOrNull { text.substring(it.start, it.end).equals(form, ignoreCase = true) }?.word?.id

        assertEquals("qc-mets-en", opened("Tu as aimé ça ? Mets-en !", "mets-en"))
        assertEquals("qc-mets-en", opened("mets-en", "mets-en"))
        assertEquals("lx-mettre-verb", opened("Mets-en deux dans le sac.", "mets"))

        for (text in listOf("cinq à sept", "On se retrouve au cinq à sept vendredi ?", "Lors du cinq à sept, on a ri.")) {
            assertEquals("qc-cinq-a-sept", opened(text, "cinq à sept"), text)
        }
        for (text in listOf("C'est ouvert de cinq à sept.", "Il dort de cinq à sept heures par nuit.", "On sera cinq à sept personnes.")) {
            assertEquals("sept", opened(text, "sept"), text)
        }

        assertEquals("fr-petite-souris", opened("La petite souris est passée.", "petite souris"))
        assertEquals("lx-souris-noun", opened("Une petite souris grise dort.", "souris"))

        assertEquals("qc-argent-comptant", opened("Payez en argent comptant.", "argent comptant"))
        assertEquals("lx-argent-noun", opened("Il a pris ça pour argent comptant.", "argent"))

        assertEquals("fr-carte-grise", opened("Où est la carte grise ?", "carte grise"))

        assertEquals("nid-de-poule", opened("Il y a des nids-de-poule.", "nids-de-poule"))
        assertEquals("qc-borne-fontaine", opened("Il y a des bornes-fontaines.", "bornes-fontaines"))
    }

    @Test
    fun setPhrasesOfOrdinaryWordsOpenOnlyWhereTheyAreMeant() {
        val marker = bundledMarker(topics = true)
        fun opens(card: String, phrase: String, vararg texts: String) = texts.forEach { text ->
            val tap = marker.tappable(text).firstOrNull { text.substring(it.start, it.end) == phrase }
            assertEquals(card, tap?.word?.id, text)
        }
        fun leaves(card: String, vararg texts: String) = texts.forEach { text ->
            assertEquals(emptyList(), marker.tappable(text).filter { it.word?.id == card }, text)
        }

        opens("sur-ce", "Sur ce", "Sur ce, je vous laisse.", "Sur ce je vous laisse.")
        leaves("sur-ce", "Assieds-toi sur ce tabouret.", "On n'est pas d'accord sur ce qu'il faut faire.")
        opens("a-l-endroit", "à l'endroit", "Remets ton pull à l'endroit.")
        leaves("a-l-endroit", "Il est resté à l'endroit où il est tombé.", "On se retrouve à l'endroit prévu.")
        opens("a-l-instant", "à l'instant", "Il sort à l'instant.")
        leaves("a-l-instant", "Il est arrivé à l'instant où je partais.", "À l'instant même où il sort, il pleut.")
        opens("a-l-ancienne", "à l'ancienne", "On vend du pain à l'ancienne.")
        leaves("a-l-ancienne", "Rendez-vous à l'ancienne gare.", "La nouvelle école ressemble à l'ancienne.")
        opens("a-la-carte", "à la carte", "On peut manger à la carte.")
        leaves("a-la-carte", "Regardez à la carte du restaurant.", "Il a droit à la carte bancaire.")
        opens("a-vendre", "à vendre", "La maison est à vendre.", "Il a un vélo à vendre.")
        leaves("a-vendre", "Il songe à vendre sa maison.", "Elle passe son temps à vendre des fleurs.")
        opens("a-louer", "à louer", "C'est à louer.")
        leaves("a-louer", "On pense à louer une voiture.")
        opens("ca-arrive", "ça arrive", "Ne t'en fais pas, ça arrive.", "Ça ne fait rien, ça arrive à tout le monde.")
        leaves("ca-arrive", "Il faut que ça arrive vite.", "Ça arrive demain par la poste.")
        opens("de-dos", "de dos", "Je l'ai vu de dos.")
        leaves("de-dos", "J'ai mal de dos.")
        leaves("de-profil", "Elle a changé sa photo de profil.")
        opens("autre-chose", "autre chose", "Vous voulez autre chose ?")
        opens("autre-chose", "autre chose", "Parlons d'autre chose.")
        leaves("autre-chose", "C'est une autre chose à faire.")
        leaves("de-retour", "J'ai perdu mon billet de retour.")
        leaves("en-liquide", "La glace se transforme en liquide.")
        leaves("demander-en-mariage", "Il a fait sa demande en mariage.")
        leaves("entre-nous", "L'un d'entre nous doit rester.")
        opens("a-temps", "à temps", "Il est arrivé à temps.")
        leaves("a-temps", "Elle travaille à temps plein.")
        leaves("dans-tous-les-sens", "Il est grand dans tous les sens du terme.")
        leaves("sur-le-moment", "Elle insiste sur le moment où il est parti.")
        leaves("pour-commencer", "Il est trop tard pour commencer le travail.")
        leaves("d-un-seul-coup", "Il l'a tué d'un seul coup d'épée.")
        leaves("avant-tout", "Elle est arrivée avant tout le monde.")
        leaves("du-moins", "Ils sont rangés du moins cher au plus cher.")
        leaves("sans-faute", "Une dictée sans faute d'orthographe.")
        leaves("a-l-arret", "On se retrouve à l'arrêt de bus.")
        leaves("en-ordre", "Rangez les noms en ordre alphabétique.")
        leaves("mettre-en-garde", "La police l'a mis en garde à vue.")
        opens("le-plus-souvent", "le plus souvent", "Il vient le plus souvent à pied.")
        leaves("le-plus-souvent", "Tu devrais m'appeler plus souvent.")
        opens("l-autre-jour", "l'autre jour", "Je l'ai croisé l'autre jour.")
        leaves("l-autre-jour", "On se verra un autre jour.")
        leaves("de-passage", "J'ai reçu un avis de passage.")
        opens("au-soleil", "au soleil", "Le chat dort au soleil.")
        leaves("au-soleil", "On a dîné au soleil couchant.")
        opens("au-cours-de", "au cours de", "Il a plu au cours de la nuit.")
        leaves("au-cours-de", "Je n'ai rien compris au cours de physique.")
        opens("en-fin-de", "en fin de", "Il passe en fin de journée.")
        leaves("avant-tout", "Demandez un devis avant tout achat.")
        opens("comme-ca", "comme ça", "Laisse comme ça.")
        leaves("comme-ca", "Comme ça fait longtemps !")
        leaves("a-la-une", "À la une, à la deux, à la trois !")
        opens("de-retour", "de retour", "Elle est de retour en France.")
        leaves("de-retour", "Il n'y aura pas de retour en arrière.")
        opens("par-la", "par là", "Passe par là.")
        leaves("par-la", "Il y a des fleurs par-ci, par-là.")
        opens("bon-sens", "bon sens", "Elle a du bon sens.")
        leaves("bon-sens", "Il a un bon sens de l'humour.", "Tourne-le dans le bon sens.")
        opens("du-moins", "du moins", "Il est parti, du moins je crois.")
        leaves("du-moins", "Il y a du plus et du moins.")
        opens("sortir-avec", "sortir avec", "Il lui a demandé de sortir avec lui.")
        leaves("sortir-avec", "Je sors avec des copains ce soir.", "C'est une sortie avec l'école.")
        opens("jeu-d-enfant", "jeu d'enfant", "C'est un jeu d'enfant.")
        leaves("jeu-d-enfant", "Ce sont des jeux d'enfants.")
        opens("pour-commencer", "Pour commencer", "Pour commencer, une soupe.", "Attendez. Pour commencer, une question.", "Pour commencer je voudrais vous remercier.")
        opens("pour-commencer", "pour commencer", "Qu'est-ce que vous prenez pour commencer ?")
        leaves("pour-commencer", "Il est trop tard pour commencer.", "Tu es prêt pour commencer ?")
        opens("avant-tout", "avant tout", "C'est avant tout affaire de goût.")
        opens("comme-ca", "Comme ça", "Comme ça nous serons prêts.", "Comme ça vous saurez tout.")
        leaves("comme-ca", "Fais comme ça te plaît.", "Comme ça nous arrange.")
        opens("par-erreur", "par erreur", "J'ai pris par erreur des gants.")
        leaves("par-erreur", "Il l'a fait par erreur de jugement.")
        opens("sans-probleme", "sans problème", "On passe sans problème du français à l'anglais.")
        opens("maintenant-que", "maintenant que", "Tout va mieux maintenant que tu es là.")
        leaves("maintenant-que", "C'est maintenant que ça commence.")
        opens("a-l-arret", "à l'arrêt", "Le train est à l'arrêt.")
        leaves("a-l-arret", "Tourne à gauche à l'arrêt.", "Descendez à l'arrêt prochain.")
        opens("a-la-perfection", "à la perfection", "Elle danse à la perfection.")
        leaves("a-la-perfection", "Ces exercices servent à la perfection de l'esprit.")
        leaves("en-jeu", "Il l'a adapté en jeu vidéo.")
        leaves("a-l-occasion", "On se voit à l'occasion de la fête.")
        opens("loin-de-la", "loin de là", "Il n'est pas bête, loin de là.")
        leaves("loin-de-la", "Il habite loin de là.")
        opens("fr-pas-de-bol", "pas de bol", "Le bus est parti, pas de bol !", "C'est vraiment dommage, pas de bol.")
        leaves("fr-pas-de-bol", "Il n'y a pas de bol dans le placard.")
        leaves("fr-pas-de-veine", "On ne voit pas de veine sur ce marbre.")
        opens("surtout-que", "surtout que", "Je rentre, surtout que je suis fatigué.")
        leaves("surtout-que", "Je veux surtout que tu viennes.")
        opens("voir-rouge", "a vu rouge", "Il a vu rouge.")
        leaves("voir-rouge", "Un voyant rouge s'allume.")
        opens("prendre-part", "prends part", "Je prends part à la course.")
        leaves("prendre-part", "Le train que je prends part à midi.")
        opens("passer-pour", "passer pour", "Je ne veux pas passer pour un idiot.")
        leaves("passer-pour", "Il va passer pour prendre son livre.")
        opens("vouloir-dire", "veut dire", "Que veut dire ce mot ?", "Son silence veut dire non.")
        opens("vouloir-dire", "voudrait dire", "Ça voudrait dire qu'il a menti.")
        leaves("vouloir-dire", "Je voudrais dire un mot.", "Vous partez et voulez dire au revoir.")
        opens("qc-pour-vrai", "pour vrai", "As-tu gagné pour vrai ?")
        leaves("qc-pour-vrai", "Elle tient ce récit pour vrai.")
        opens("s-en-faire", "s'en fait", "Elle s'en fait pour ses enfants.")
        leaves("s-en-faire", "Le journal s'en fait l'écho.")
        leaves("si-besoin", "Pourquoi as-tu si besoin de repos ?")
        opens("sur-le-coup", "Sur le coup", "Sur le coup, je n'ai rien compris.")
        leaves("sur-le-coup", "On se retrouve sur le coup de midi.", "Il a crié sur le coup de la colère.")
        opens("fr-prendre-un-rateau", "prendre un râteau", "prendre un râteau")
        leaves("fr-prendre-un-rateau", "Il prend un râteau et ratisse l'allée.", "Il a pris un râteau dans l'abri.")
        opens("fr-prendre-une-gamelle", "ai pris une gamelle", "J'ai pris une gamelle dans l'escalier.", "J'ai pris une gamelle et je me suis relevé.")
        leaves("fr-prendre-une-gamelle", "Prends une gamelle, on part camper.", "Le soldat prit une gamelle et une cuillère.", "J'ai pris une gamelle dans le placard.")
        opens("fr-prendre-la-tangente", "ont pris la tangente", "Ils ont pris la tangente à la sortie de l'école.", "Ils ont pris la tangente en douce.")
        leaves("fr-prendre-la-tangente", "Prenez la tangente à la courbe.")
        opens("etre-mal-barre", "mal barrés", "On est plutôt mal barrés.")
        opens("etre-mal-barre", "mal barré", "Ça a l'air mal barré.")
        leaves("etre-mal-barre", "La porte est mal barrée avec cette planche.", "On a mal barré la porte.")
        leaves("la-lanterne-rouge", "Une lanterne rouge pend devant la porte.", "La lanterne rouge du restaurant attire l'œil.")
        opens("mettre-un-bemol", "mettre un petit bémol", "Il faut mettre un petit bémol.")
        opens("pendre-la-cremaillere", "pendent leur crémaillère", "Ils pendent leur crémaillère samedi.")
        leaves("a-la-traine", "Il est allé pêcher le thon à la traîne.")
        opens("stop", "stop", "Il a crié stop.", "Dites stop quand il y en a assez.")
        leaves("stop", "Tourne au stop.", "Il fait du stop.")
        opens("au-feu", "Au feu", "Au feu les pompiers !")
        leaves("au-feu", "Au feu, la première à droite !")
        opens("a-ce-soir", "à ce soir", "Je te dis à ce soir.")
        opens("du-calme", "Du calme", "Du calme les gars !")
        opens("bien-entendu", "bien entendu", "Il y a bien entendu des exceptions.", "Il n'a bien entendu rien dit.", "Elle a bien entendu raison.")
        leaves("bien-entendu", "Tu as bien entendu ?", "Je l'ai bien entendu chanter.")
        opens("tu-parles", "tu parles", "Oh tu parles !")
        leaves("tu-parles", "Tu parles, moi je travaille.")
        opens("jamais-de-la-vie", "jamais de la vie", "Je n'irai jamais de la vie.")
        leaves("jamais-de-la-vie", "Il ne se plaint jamais de la vie.", "On ne se lasse jamais de la vie à la campagne.")
    }

    @Test
    fun everySeveralWordNounOpensFromItsPluralInItsNote() {
        val marker = bundledMarker(topics = true)
        val plural = Regex("Plural: des ([^.,]+)[.,]")
        val entries = DeckParser.parse(File(deckDir(), "topics.json").readText()).entries.filter { ' ' in it.term && it.pos == "nom" }
        val noted = entries.mapNotNull { entry -> plural.find(entry.notes.orEmpty())?.let { entry to it.groupValues[1] } }
        assertTrue(noted.size > 40)
        for ((entry, form) in noted) assertEquals(entry.id, marker.marks("Voici des $form.").last().word.id, form)
    }

    @Test
    fun aLookupWithoutSuggestionsFindsTheSameReadings() {
        val marker = bundledMarker()
        val terms = Reading.parse(File(deckDir(), "reading.json").readText()).texts.flatMap { t -> t.glossary.map { it.term } }
        assertTrue(terms.size > 500)
        for (term in terms) {
            val full = marker.lookup(term)
            if (full.partial.isEmpty()) assertEquals(full, marker.lookup(term, suggestions = false), term)
        }
        assertTrue(marker.lookup("aboi").entries.any { it.term == "aboyer" })
        assertTrue(marker.lookup("aboi", suggestions = false).entries.isEmpty())
    }

    @Test
    fun aLookupWithoutSuggestionsLeavesTheSearchIndexUnbuilt() {
        val marker = bundledMarker()
        marker.lookup("aboi", suggestions = false)
        marker.lookup("fût", suggestions = false)
        val sorted = field(marker, "sortedFormKeys") as Lazy<*>
        assertTrue(!sorted.isInitialized())
        // The spellings both indexes are made from stay until the second one is built.
        assertTrue(field(marker, "foldedSpellings") != null)
    }

    @Test
    fun theSpellingsListGoesOnceBothSearchIndexesAreBuilt() {
        val marker = bundledMarker()
        val before = listOf("aboi", "voudr", "fut", "eleve", "du").map { marker.lookup(it) }
        marker.prepareLookup()
        assertEquals(null, field(marker, "foldedSpellings"))
        assertEquals(before, listOf("aboi", "voudr", "fut", "eleve", "du").map { marker.lookup(it) })
        assertTrue(marker.lookup("aboi").entries.any { it.term == "aboyer" })
    }

    private fun field(marker: WordMarker, name: String): Any? = privateField(privateField(marker, "lookup")!!, name)

    private fun privateField(owner: Any, name: String): Any? =
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner)

    @Test
    fun bundledLessonsFindDeckWords() {
        val deckDir = generateSequence(File("").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/main/assets/deck") }
            .first { File(it, "lessons.json").isFile }
        val words = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries.map { MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos) }
        }
        val marker = WordMarker(words)
        val lessons = Lessons.parse(File(deckDir, "lessons.json").readText()).lessons
        val lines = lessons.flatMap { l -> l.examples.map { it.fr } }
        val withWords = lines.count { marker.marks(it).isNotEmpty() }
        assertTrue(withWords > lines.size * 0.95, "only $withWords of ${lines.size} lines matched any word")
        // A lesson's own word list should mostly be found in its sentences.
        val ids = lessons.flatMap { l -> l.examples.flatMap { marker.marks(it.fr).map { m -> m.word.id } } }.toSet()
        val listed = lessons.flatMap { it.words }.toSet()
        val share = listed.count { it in ids }.toDouble() / listed.size
        assertTrue(share > 0.6, "only ${(share * 100).toInt()}% of lesson words are found in their sentences")
    }

    @Test
    fun aFewLettersOfAWordAreOnlyAPartialMatch() {
        // Browse shows a swear word only to someone searching for it. « put » and « mer » are the start
        // of « putain » and « merdique », not a search for them, so the lookup marks those as partial.
        val marker = bundledMarker()
        for ((query, id) in listOf("put" to "lx-putain-noun", "putai" to "lx-putain-noun", "mer" to "lx-merdique-adj", "merdi" to "lx-merdique-adj")) {
            val found = marker.lookup(query)
            if (found.entries.any { it.id == id }) assertTrue(id in found.partial, "« $query » lists $id as a whole match")
        }
        assertTrue("lx-putain-noun" !in marker.lookup("putain").partial)
        assertTrue("lx-chier-verb" !in marker.lookup("chiait").partial)
        assertTrue(marker.lookup("chiait").entries.any { it.id == "lx-chier-verb" })
    }

    @Test
    fun aWholeWordIsNeverTakenForTheStartOfAnother() {
        // « est » is être (and the east), never estimer or estampiller because their forms start with
        // « est »; « amour » is not s'amouracher. Every word in the deck is checked, since a word page
        // lists the verbs its spelling is a form of.
        val marker = bundledMarker()
        val wrong = ArrayList<String>()
        for (name in listOf("core.json", "frequency.json")) {
            for (e in DeckParser.parse(File(deckDir(), name).readText()).entries) {
                // « enchanté(e) » is two spellings in one card, not a search.
                if (' ' in e.term.trim() || '(' in e.term) continue
                val found = marker.lookup(e.term)
                if (found.partial.isNotEmpty()) wrong += "« ${e.term} » -> ${found.partial.take(3)}"
                if (found.entries.none { it.id == e.id }) wrong += "« ${e.term} » doesn't find ${e.id}"
            }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} words match by their start only:\n" + wrong.take(20).joinToString("\n"))
        val est = marker.lookup("est").whole.map { it.term }
        assertTrue("être" in est && "estimer" !in est && "estampiller" !in est, "est: $est")
        assertTrue(marker.lookup("amour").whole.none { it.term == "s'amouracher" })
        // A few letters that are no word by themselves still find the verb whose form they start.
        assertTrue(marker.lookup("aboi").entries.any { it.term == "aboyer" })
    }

    @Test
    fun lookupWithStrictAccentsFindsAWordOnlyWithTheAccentsTyped() {
        val marker = bundledMarker()
        assertEquals("être", marker.lookup("était", strictAccents = true).entries.firstOrNull()?.term)
        assertTrue(marker.lookup("etait", strictAccents = true).entries.none { it.term == "être" })
        assertTrue(marker.lookup("ecrit", strictAccents = true).entries.none { it.term == "écrire" })
        assertEquals(listOf("être", "suivre"), marker.lookup("suis", strictAccents = true).entries.map { it.term }.take(2))
        // The start of a form, for a query that is no word by itself, keeps its accents too.
        assertTrue(marker.lookup("abo", strictAccents = true).entries.any { it.term == "aboyer" })
        assertTrue(marker.lookup("eclaira", strictAccents = true).entries.none { it.term == "éclairer" })
        // Spellings of the 1990 reform are still found.
        assertEquals("connaître", marker.lookup("connait", strictAccents = true).entries.firstOrNull()?.term)
        assertTrue(marker.lookup("boites", strictAccents = true).entries.any { it.term == "boîte" })
        // « oe » for « œ » leaves no accent out.
        assertEquals("œuf", marker.lookup("oeufs", strictAccents = true).entries.firstOrNull()?.term)
        assertTrue(marker.lookup("mes soeurs", strictAccents = true).entries.any { it.term == "sœur" })
        assertTrue(marker.lookup("oeu", strictAccents = true).entries.any { it.term == "œuf" })
    }

    @Test
    fun lookupResolvesConjugatedVerbsPhrasesAndGrammarWords() {
        val marker = bundledMarker()

        // Basic conjugated forms, including single-letter « a » -> « avoir » first.
        assertEquals("avoir", marker.lookup("a").entries.firstOrNull()?.term)
        assertEquals("avoir", marker.lookup("ont").entries.firstOrNull()?.term)
        assertEquals("avoir", marker.lookup("eu").entries.firstOrNull()?.term)
        assertEquals(listOf("être", "suivre"), marker.lookup("suis").entries.map { it.term }.take(2))
        assertEquals("faire", marker.lookup("faisait").entries.firstOrNull()?.term)
        assertEquals("aller", marker.lookup("vont").entries.firstOrNull()?.term)
        assertEquals("prendre", marker.lookup("pris").entries.firstOrNull()?.term)

        // Accent-insensitive fallback for conjugated forms.
        assertEquals("être", marker.lookup("etait").entries.firstOrNull()?.term)
        assertEquals("aller", marker.lookup("alle").entries.firstOrNull()?.term)
        assertEquals("écrire", marker.lookup("ecrit").entries.firstOrNull()?.term)

        // Irregular nouns and adjectives.
        assertEquals("œil", marker.lookup("yeux").entries.firstOrNull()?.term)
        assertEquals("beau", marker.lookup("belles").entries.firstOrNull()?.term)

        // Elisions, hyphenated inversions, and multi-word phrases shared from another app.
        assertEquals("avoir", marker.lookup("j'ai").entries.firstOrNull()?.term)
        assertEquals("avoir", marker.lookup("il a").entries.firstOrNull()?.term)
        assertTrue("aller" in marker.lookup("elle est allée").entries.map { it.term })
        assertEquals("pouvoir", marker.lookup("pouvez-vous").entries.firstOrNull()?.term)
        assertTrue("avoir beau + infinitif" in marker.lookup("j'ai beau").entries.map { it.term })

        // Grammar words resolve cleanly too, and accented « à » does not falsely fold to « avoir ».
        assertEquals("du", marker.lookup("du").grammar.firstOrNull()?.term)
        assertEquals("dont", marker.lookup("dont").grammar.firstOrNull()?.term)
        assertEquals("à", marker.lookup("à").grammar.firstOrNull()?.term)
        assertTrue(marker.lookup("à").entries.isEmpty())
        assertEquals("être", marker.lookup("etes-vous").entries.firstOrNull()?.term)

        // Prefix search on stem-changing and irregular conjugated forms.
        assertTrue("aboyer" in marker.lookup("aboi").entries.map { it.term })
        assertTrue("vouloir" in marker.lookup("voudr").entries.map { it.term })
        assertTrue("acheter" in marker.lookup("achèt").entries.map { it.term })
        // « envoi » is a word of its own (a sending), so it isn't taken for the start of « envoie ».
        assertTrue("envoyer" !in marker.lookup("envoi").entries.map { it.term })
        assertTrue("envoyer" in marker.lookup("envoie").entries.map { it.term })
        assertTrue(marker.allGrammarWords().any { it.term == "à" })

        // A number spelled like another card is found beside it: « neuf » is nine and new.
        assertEquals(listOf("neuf-nine", "lx-neuf-adj"), marker.lookup("neuf").entries.map { it.id }.filter { "neuf" in it })
        assertTrue(marker.lookup("neuf").grammar.isEmpty())
    }
}
