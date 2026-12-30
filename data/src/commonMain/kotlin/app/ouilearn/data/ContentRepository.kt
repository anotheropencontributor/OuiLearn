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

import app.ouilearn.core.answer.WordDifferences
import app.ouilearn.core.deck.DeckFile
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.deck.SituationList
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.gender.GenderFile
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.LessonFile
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.MistakeFile
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.placement.VocabularyCheck
import app.ouilearn.core.placement.VocabularyCheckFile
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.places.PlacesFile
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.reading.Culture
import app.ouilearn.core.reading.JokeFile
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingFile
import app.ouilearn.core.smallwords.SmallWords
import app.ouilearn.core.whichtense.WhichTense
import app.ouilearn.core.text.Homophones
import app.ouilearn.core.text.WordForms
import kotlin.concurrent.Volatile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * The content that ships with the app and never changes on the device: lessons, grammar points, texts,
 * situations, common mistakes, the Le or la rules, topics, word forms and the record of renamed IDs.
 * Each file is read once, in the chosen English spelling, and kept. The learner's cards and notes are
 * in [DeckRepository], which reads from the database.
 */
class ContentRepository(private val assets: AssetLoader) {

    /** The deck files listed in `deck/index.json`, for installing them into the database. */
    fun bundledDecks(): List<DeckFile> = DeckParser.parseIndex(assets.read(INDEX_ASSET))

    fun deckJson(file: DeckFile): String = assets.read("deck/${file.file}")

    /** A content file with the text under [keys] in the chosen English spelling ([Spelling]). */
    private fun englishAsset(path: String, keys: Set<String>) = EnglishSpelling.convertJson(assets.read(path), keys, Spelling.variant)

    /** `deck/grammar.json` in the chosen English spelling, for the word finder. */
    fun grammarJson(): String = englishAsset(GRAMMAR_ASSET, GRAMMAR_KEYS)

    @Volatile
    private var idCache: IdChanges? = null

    /** Where content IDs that left the app went, from `deck/ids.json`; see [IdUpdater]. */
    suspend fun idChanges(): IdChanges = idCache ?: withContext(Dispatchers.IO) {
        IdChanges.parse(assets.read(IDS_ASSET)).also { idCache = it }
    }

    @Volatile
    private var situationCache: SituationList? = null

    suspend fun situationList(): SituationList = situationCache ?: withContext(Dispatchers.IO) {
        DeckParser.parseSituationList(englishAsset(SITUATIONS_ASSET, SITUATION_KEYS)).also { situationCache = it }
    }

    suspend fun situations(): List<Situation> = situationList().situations

    @Volatile
    private var mistakeCache: MistakeFile? = null

    suspend fun mistakes(): MistakeFile = mistakeCache ?: withContext(Dispatchers.IO) {
        Mistakes.parse(englishAsset(MISTAKES_ASSET, MISTAKE_KEYS)).also { mistakeCache = it }
    }

    @Volatile
    private var differenceCache: WordDifferences? = null

    /** What tells easily mixed up words apart. */
    suspend fun wordDifferences(): WordDifferences = differenceCache ?: withContext(Dispatchers.IO) {
        WordDifferences.parse(englishAsset(DIFFERENCES_ASSET, DIFFERENCE_KEYS)).also { differenceCache = it }
    }

    /** The words of Check your vocabulary in setup. Read each time: it is used once. */
    suspend fun vocabularyCheck(): VocabularyCheckFile = withContext(Dispatchers.IO) {
        VocabularyCheck.parse(assets.read(VOCABULARY_CHECK_ASSET))
    }

    @Volatile
    private var lessonCache: LessonFile? = null

    suspend fun lessons(): LessonFile = lessonCache ?: withContext(Dispatchers.IO) {
        Lessons.parse(englishAsset(LESSONS_ASSET, LESSON_KEYS)).also { lessonCache = it }
    }

    @Volatile
    private var pointCache: GrammarPoints? = null

    suspend fun grammarPoints(): GrammarPoints = pointCache ?: withContext(Dispatchers.IO) {
        GrammarPoints.parse(englishAsset(POINTS_ASSET, POINT_KEYS)).also { pointCache = it }
    }

    @Volatile
    private var readingCache: ReadingFile? = null

    suspend fun reading(): ReadingFile = readingCache ?: withContext(Dispatchers.IO) {
        Reading.parse(englishAsset(READING_ASSET, READING_KEYS)).also { readingCache = it }
    }

    @Volatile
    private var jokeCache: JokeFile? = null

    suspend fun jokes(): JokeFile = jokeCache ?: withContext(Dispatchers.IO) {
        Culture.parseJokes(englishAsset(JOKES_ASSET, JOKE_KEYS)).also { jokeCache = it }
    }

    @Volatile
    private var genderCache: GenderFile? = null

    suspend fun genderFile(): GenderFile = genderCache ?: withContext(Dispatchers.IO) {
        GenderTrainer.parse(englishAsset(GENDER_ASSET, GENDER_KEYS)).also { genderCache = it }
    }

    @Volatile
    private var placesCache: PlacesFile? = null

    /** deck/places.json: the only English in it is names, which every spelling writes alike. */
    suspend fun places(): PlacesFile = placesCache ?: withContext(Dispatchers.IO) {
        PlaceTrainer.parse(assets.read(PLACES_ASSET)).also { placesCache = it }
    }

    @Volatile
    private var smallWordsCache: SmallWords? = null

    suspend fun smallWords(): SmallWords = smallWordsCache ?: withContext(Dispatchers.IO) {
        SmallWords(SmallWords.parse(englishAsset(SMALL_WORDS_ASSET, SMALL_WORD_KEYS)), places().places).also { smallWordsCache = it }
    }

    @Volatile
    private var whichTenseCache: WhichTense? = null

    suspend fun whichTense(): WhichTense = whichTenseCache ?: withContext(Dispatchers.IO) {
        WhichTense(WhichTense.parse(englishAsset(WHICH_TENSE_ASSET, WHICH_TENSE_KEYS))).also { whichTenseCache = it }
    }

    @Volatile
    private var topicCache: List<Topic>? = null

    suspend fun topics(): List<Topic> = topicCache ?: withContext(Dispatchers.IO) {
        DeckParser.parse(englishAsset(TOPICS_ASSET, TOPIC_KEYS)).topics.also { topicCache = it }
    }

    /**
     * The inflected forms of `deck/forms.json`, a large file that only changes with the app, so it is
     * read once even when the word finder is built again after a new card. It holds no English.
     */
    @Volatile
    private var formsCache: WordForms? = null

    suspend fun wordForms(): WordForms = formsCache ?: withContext(Dispatchers.IO) {
        WordForms.parse(assets.read(FORMS_ASSET)).also { formsCache = it }
    }

    @Volatile
    private var homophonesCache: Homophones? = null

    /** deck/homophones.json, read once: it holds no English and only changes with the app. */
    suspend fun homophones(): Homophones = homophonesCache ?: withContext(Dispatchers.IO) {
        Homophones.parse(assets.read(HOMOPHONES_ASSET)).also { homophonesCache = it }
    }

    /** Drops every file converted to the old English spelling, after the learner picked another. */
    fun spellingChanged() {
        situationCache = null
        mistakeCache = null
        differenceCache = null
        lessonCache = null
        pointCache = null
        readingCache = null
        jokeCache = null
        genderCache = null
        smallWordsCache = null
        whichTenseCache = null
        topicCache = null
    }

    companion object {
        const val INDEX_ASSET = "deck/index.json"
        const val SITUATIONS_ASSET = "deck/situations.json"
        const val TOPICS_ASSET = "deck/topics.json"
        const val MISTAKES_ASSET = "deck/mistakes.json"
        const val DIFFERENCES_ASSET = "deck/differences.json"
        const val GENDER_ASSET = "deck/gender.json"
        const val PLACES_ASSET = "deck/places.json"
        const val SMALL_WORDS_ASSET = "deck/small_words.json"
        const val WHICH_TENSE_ASSET = "deck/which_tense.json"
        const val LESSONS_ASSET = "deck/lessons.json"
        const val POINTS_ASSET = "deck/points.json"
        const val READING_ASSET = "deck/reading.json"
        const val JOKES_ASSET = "deck/jokes.json"
        const val IDS_ASSET = "deck/ids.json"
        const val FORMS_ASSET = "deck/forms.json"
        const val GRAMMAR_ASSET = "deck/grammar.json"
        const val VOCABULARY_CHECK_ASSET = "deck/vocabulary_check.json"
        const val HOMOPHONES_ASSET = "deck/homophones.json"

        // The English text in each content file, converted to the chosen spelling. Keys that hold
        // French, or French mixed with English (a mistake's prompt), are left out.
        private val LESSON_KEYS = setOf("title", "goal", "tip", "en", "note", "text", "why", "line_en")
        private val POINT_KEYS = setOf("title", "name_en", "hint")
        private val READING_KEYS = setOf("title_en", "note", "hook", "en")
        private val WHICH_TENSE_KEYS = setOf("en", "english")
        private val JOKE_KEYS = setOf("ask_en", "answer_en", "why")
        private val SITUATION_KEYS = setOf("title", "prompt")
        private val MISTAKE_KEYS = setOf("title", "summary", "explanation", "en", "why")
        private val DIFFERENCE_KEYS = setOf("text")
        private val GENDER_KEYS = setOf("en")
        private val GRAMMAR_KEYS = setOf("en", "note")
        private val SMALL_WORD_KEYS = setOf("en")
        private val TOPIC_KEYS = setOf("en", "notes", "note", "title", "summary")
    }
}
