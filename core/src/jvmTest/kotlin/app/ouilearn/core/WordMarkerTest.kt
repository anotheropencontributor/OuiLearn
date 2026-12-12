/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.text.GrammarWord
import app.ouilearn.core.text.GrammarWords
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.WordForms
import app.ouilearn.core.text.WordMarker
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
            val text = Punctuation.format(raw, region)
            assertEquals(expected, small.marks(text).map { it.word.id }, "$region: $text")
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
        // A hyphenated word nobody knows as a whole is split, without the « t » added for sound.
        assertEquals(listOf("habite" to "habiter", "vous" to "vous"), words("habite-t-vous"))
        // Grammar words are never deck words.
        assertEquals(listOf("habiter"), marker.marks("J'habite à Paris.").map { it.word.id })
    }

    @Test
    fun bundledFormsAndGrammarGiveTheRightMeaning() {
        val marker = bundledMarker()
        fun id(text: String, word: String): String? {
            val found = marker.tappable(text).firstOrNull { text.substring(it.start, it.end).trimEnd('\'', '’').equals(word, ignoreCase = true) }
            return found?.word?.id
        }
        assertEquals("lx-pas-adv", id("Je ne sais pas.", "pas"))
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
        assertEquals("lx-pleuvoir-verb", id("Je reste parce qu'il pleut.", "pleut"))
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
        assertEquals("lx-avoir-verb", id("Il n'y a point de hasard.", "a"))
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
    fun originalReadingGlossariesCoverRareWords() {
        val deckDir = deckDir()
        val baseWords = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries.map {
                MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All)
            }
        }
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val grammar = GrammarWords.markWords(GrammarWords.parse(File(deckDir, "grammar.json").readText()))
        val reading = Reading.parse(File(deckDir, "reading.json").readText()).texts.associateBy { it.id }

        fun resolvedIn(textId: String): Set<String> {
            val text = reading.getValue(textId)
            val glossary = text.glossary.map { MarkWord("glossary:${it.term}", it.term, it.en, Level.C2) }
            val marker = WordMarker(baseWords + glossary, forms, grammar)
            return text.paragraphs.flatMap { marker.tappable(it.fr) }
                .filter { it.word != null }
                .map { it.text }
                .toSet()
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

        // Every non-proper-noun word across all 29 reading texts must be covered by the decks + passage glossary.
        val properNouns = setOf(
            "amérique", "babylone", "blanquette", "canada", "candide", "carabas", "cendrillon",
            "chapdelaine", "charles", "combray", "cunégonde", "césar", "eldorado", "etienne",
            "europe", "françois", "français", "gordon", "harfleur", "horace", "ier", "ite",
            "jesrad", "léon", "léonie", "louise", "marc", "marchiennes", "maria", "martin",
            "maupassant", "missa", "moabdar", "montréal", "montsou", "méditerranée", "oromase",
            "pangloss", "paquette", "paris", "perrault", "proust", "péribonka", "quint", "québec",
            "renaude", "saint-laurent", "samuel", "seguin", "suède", "voltaire", "zadig", "étienne",
        )
        val uncovered = mutableListOf<String>()
        val deadGloss = mutableListOf<String>()
        for (text in reading.values) {
            val glossary = text.glossary.map { MarkWord("glossary:${it.term}", it.term, it.en, Level.C2) }
            val glossOnly = WordMarker(glossary, forms, emptyList())
            val matchedGlossIds = text.paragraphs.flatMap { glossOnly.marks(it.fr) }.map { it.word.id }.toSet()
            val joinedLower = (listOf(text.title) + text.paragraphs.map { it.fr })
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
            val marker = WordMarker(baseWords + glossary, forms, grammar)
            val allTokens = text.paragraphs.flatMap { marker.tappable(it.fr) }
            for (tok in allTokens) {
                if (tok.word == null) {
                    val lower = tok.text.lowercase()
                    if (lower !in properNouns && lower.length > 1) {
                        uncovered += "${text.id}: '${tok.text}'"
                    }
                }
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

    private fun bundledMarker(): WordMarker {
        val deckDir = deckDir()
        val words = listOf("core.json", "frequency.json").flatMap { name ->
            DeckParser.parse(File(deckDir, name).readText()).entries.map {
                MarkWord(it.id, it.term, it.en.firstOrNull().orEmpty(), it.level, it.pos, regional = it.region != Region.All)
            }
        }
        val forms = WordForms.parse(File(deckDir, "forms.json").readText())
        val grammar = GrammarWords.markWords(GrammarWords.parse(File(deckDir, "grammar.json").readText()))
        return WordMarker(words, forms, grammar)
    }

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
        assertTrue("envoyer" in marker.lookup("envoi").entries.map { it.term })
        assertTrue(marker.allGrammarWords().any { it.term == "à" })

        // A card spelled like a grammar word keeps the grammar meaning beside it: « neuf » is nine too.
        assertTrue(marker.lookup("neuf").grammar.any { "nine" in it.gloss })
    }
}
