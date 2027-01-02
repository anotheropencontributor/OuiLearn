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

import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.notes.keptNoteId
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.reading.CultureGroup
import app.ouilearn.core.reading.JokeKind
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.today.TodayTile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.KSerializer

/**
 * These names are stored: the database and settings keep the Kotlin names, deck files and backups
 * the names in quotes. Learners' data depends on them, so renaming one would make saved progress
 * unreadable. To change one, keep reading the old name and convert it in a migration (docs/DATA.md).
 * The app's own stored names are pinned in its `StoredNamesTest`.
 */
class StoredNamesTest {
    private fun KSerializer<*>.serialNames() = (0 until descriptor.elementsCount).map(descriptor::getElementName)

    @Test
    fun cardStates() = assertEquals(listOf("New", "Learning", "Review", "Relearning"), CardState.entries.map { it.name })

    @Test
    fun ratingsAreGradedOneToFour() = assertEquals(listOf(1, 2, 3, 4), Rating.entries.map { it.grade })

    @Test
    fun levels() {
        assertEquals(listOf("A1", "A2", "B1", "B2", "C1", "C2"), Level.entries.map { it.name })
        assertEquals(listOf("A1", "A2", "B1", "B2", "C1", "C2"), Level.serializer().serialNames())
    }

    @Test
    fun entryTypes() {
        assertEquals(listOf("Word", "Expression", "Construction", "Idiom", "Connector", "Sentence"), EntryType.entries.map { it.name })
        assertEquals(listOf("word", "expression", "construction", "idiom", "connector", "sentence"), EntryType.serializer().serialNames())
    }

    @Test
    fun regions() {
        assertEquals(listOf("All", "France", "Quebec"), Region.entries.map { it.name })
        assertEquals(listOf("all", "fr", "qc"), Region.serializer().serialNames())
    }

    @Test
    fun genders() {
        assertEquals(listOf("Masculine", "Feminine", "Both", "MasculinePlural", "FemininePlural"), Gender.entries.map { it.name })
        assertEquals(listOf("m", "f", "mf", "mpl", "fpl"), Gender.serializer().serialNames())
    }

    @Test
    fun routineItems() = assertEquals(
        listOf("Reviews", "NewWords", "LeOuLa", "Conjugation", "Expressions", "Constructions", "LinkingWords", "SmallWords", "WhichTense", "Lessons", "Readings", "Culture", "Mistakes", "Situations", "Topic", "NamedLesson", "NamedText"),
        RoutineKind.entries.map { it.name },
    )

    @Test
    fun phraseTrainers() {
        assertEquals(listOf("Expressions", "Constructions", "LinkingWords"), PhraseKind.entries.map { it.name })
        assertEquals(listOf("Meaning", "InFrench", "Gap", "Function"), PhraseExercise.entries.map { it.name })
    }

    @Test
    fun registers() {
        assertEquals(listOf("Formal", "Neutral", "Informal", "Slang", "Vulgar", "Literary", "Technical"), Register.entries.map { it.name })
        assertEquals(
            listOf("soutenu", "courant", "familier", "populaire", "vulgaire", "littéraire", "technique"),
            Register.serializer().serialNames(),
        )
    }

    /** Free notes and their links keep these names in the database and in backups. */
    @Test
    fun notes() {
        assertEquals(listOf("Written", "Kept", "Pasted", "Text", "Course"), NoteKind.entries.map { it.name })
        assertEquals(listOf("Lesson", "Reading", "Situation", "Mistake", "Entry", "Tense", "Ending", "GrammarWord"), NoteLinkKind.entries.map { it.name })
        assertEquals("note-", FREE_NOTE_PREFIX)
        assertEquals("note-kept-b82c8d2e45a985d8574186eab0843a0a", keptNoteId(NoteLinkKind.Lesson, "a1-cafe", "Un café, s’il vous plaît."))
    }

    /** The tiles on Today are kept by name in the settings and in backups. */
    @Test
    fun todayTiles() = assertEquals(
        listOf(
            "Gender", "Conjugation", "Expressions", "Constructions", "LinkingWords", "Mistakes", "EasierWords", "Topics", "Notes", "ShortText",
            "Listening", "SituationDrill", "Culture", "SmallWords", "WhichTense",
        ),
        TodayTile.entries.map { it.name },
    )

    /** The groups of texts about culture and the kinds of jokes have these names in the content. */
    @Test
    fun culture() {
        assertEquals(listOf("life", "classics"), CultureGroup.serializer().serialNames())
        assertEquals(listOf("joke", "twister"), JokeKind.serializer().serialNames())
    }

    /** Long-term goals are kept by name in the routine setting and in backups. */
    @Test
    fun routineGoals() = assertEquals(
        listOf("CardsLearned", "StreakDays", "Lessons", "Readings", "Reviews", "RoutineDays", "WordsKnown"),
        GoalKind.entries.map { it.name },
    )

    /** Cards carry these tags, in the decks and in backups of cards the learner has saved. */
    @Test
    fun phraseFamilies() = assertEquals(
        listOf(
            "animal idioms", "body idioms", "food idioms", "weather and colour idioms", "clothes idioms", "object idioms", "number idioms",
            "coup de", "greetings", "reactions", "feelings", "love and quarrels", "looks and character", "talking and lies",
            "effort and trouble", "health and sleep", "time phrases", "work and money", "daily life", "news and society",
            "adverb phrases", "proverbs", "formal phrases", "everyday idioms",
            "must and should", "can and may", "wanting and feeling", "trying and habits", "making things happen", "time and stages",
            "if and although", "cause and result", "comparing", "no and only", "opinion and doubt", "stress and questions", "everyday basics",
        ),
        PhraseFamily.entries.map { it.tag },
    )

    /** The practice screens keep their last choices by these names, so renaming one would forget them. */
    @Test
    fun practiceChoices() {
        assertEquals(listOf("Conjugate", "Translate"), ConjugationMode.entries.map { it.name })
        assertEquals(listOf("ToEnglish", "ToFrench", "Both"), TranslationDirection.entries.map { it.name })
        assertEquals(
            listOf(
                "Present", "PasseCompose", "Imparfait", "FuturProche", "FuturSimple", "PlusQueParfait", "Conditionnel",
                "ConditionnelPasse", "FuturAnterieur", "Subjonctif", "SubjonctifPasse", "Imperatif", "PasseRecent", "PasseSimple",
                "PasseAnterieur",
                "SubjonctifImparfait",
                "SubjonctifPlusQueParfait",
            ),
            VerbTense.entries.map { it.name },
        )
    }
}
