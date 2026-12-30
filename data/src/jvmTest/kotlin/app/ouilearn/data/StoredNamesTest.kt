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

import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The database, settings and backups store these names, so learners' data depends on them: a
 * renamed constant would make saved progress unreadable. To change one, keep reading the old name
 * and convert it in a migration (docs/DATA.md). The shared names are pinned in core's StoredNamesTest.
 */
class StoredNamesTest {
    @Test
    fun preferenceStores() = assertEquals(
        listOf("triage", "conjugation_practice", "phrase_practice", "last_activity", "reading_positions", "gender_practice", "small_words_practice", "which_tense_practice", "waiting_texts", "told", "asked_questions", "update_reminder", "looked_up", "form_drafts"),
        listOf(AppData.TRIAGE, AppData.CONJUGATION, AppData.PHRASES, AppData.LAST_ACTIVITY, AppData.READING_POSITIONS, AppData.GENDER, AppData.SMALL_WORDS, AppData.WHICH_TENSE, AppData.WAITING_TEXTS, AppData.TOLD, AppData.ASKED_QUESTIONS, AppData.UPDATE_REMINDER, AppData.LOOKED_UP, AppData.FORM_DRAFTS),
    )

    @Test
    fun readingPositionsKeys() = assertEquals(listOf("positions", "days"), listOf(ReadingPositions.KEY, ReadingPositions.KEY_DAYS))

    @Test
    fun updateReminderKeys() =
        assertEquals(listOf("version", "since", "said"), listOf(UpdateReminder.KEY_VERSION, UpdateReminder.KEY_SINCE, UpdateReminder.KEY_SAID))

    @Test
    fun waitingTexts() {
        assertEquals("texts", WaitingTexts.KEY)
        assertEquals(listOf("Message", "Note", "LookUp"), SharedKind.entries.map { it.name })
        assertEquals("""[{"kind":"LookUp","text":"chat"}]""", Json.encodeToString(listOf(WaitingText(SharedKind.LookUp, "chat"))))
    }

    @Test
    fun lookUps() {
        assertEquals("words", LookUps.KEY)
        assertEquals(listOf("None", "Week", "UntilCleared"), LookUpsKept.entries.map { it.name })
        assertEquals(listOf("Card", "Grammar", "Glossary"), LookedUpKind.entries.map { it.name })
        assertEquals(
            """[{"kind":"Card","word":"chat","at":1},{"kind":"Glossary","word":"point","gloss":"not at all","at":2}]""",
            Json.encodeToString(listOf(LookedUp(LookedUpKind.Card, "chat", at = 1), LookedUp(LookedUpKind.Glossary, "point", "not at all", 2))),
        )
    }

    @Test
    fun drafts() {
        assertEquals("drafts", FormDrafts.KEY)
        assertEquals(listOf("Card", "Text", "List", "Routine"), FormKind.entries.map { it.name })
        assertEquals(
            """{"id":"1","kind":"Card","of":"custom:1","given":"chat","name":"chat","fields":{"term":"chat"},"base":{"term":"chats"},"changedAt":2,"left":true}""",
            Json.encodeToString(FormDraft("1", FormKind.Card, "custom:1", "chat", "chat", mapOf("term" to "chat"), mapOf("term" to "chats"), 2, left = true)),
        )
    }

    @Test
    fun lastActivityKeys() = assertEquals(
        listOf("kind", "target", "day", "chosen_kind", "chosen_target", "chosen_day", "known_in_texts"),
        listOf(
            LastActivityStore.KEY_KIND, LastActivityStore.KEY_TARGET, LastActivityStore.KEY_DAY,
            LastActivityStore.KEY_CHOSEN_KIND, LastActivityStore.KEY_CHOSEN_TARGET, LastActivityStore.KEY_CHOSEN_DAY,
            LastActivityStore.KEY_KNOWN,
        ),
    )

    @Test
    fun directions() {
        assertEquals(listOf("Recognition", "Production", "Listening"), Direction.entries.map { it.name })
        assertEquals(listOf("fr_en", "en_fr", "audio_fr"), Direction.entries.map { it.key })
    }

    @Test
    fun flags() = assertEquals(listOf("None", "Shaky", "Mastered", "Ignored"), Flag.entries.map { it.name })

    @Test
    fun sortingChoices() = assertEquals(listOf("Learn", "Unsure", "Familiar", "Ignore"), Sort.entries.map { it.name })

    @Test
    fun trainers() {
        assertEquals(listOf("Conjugation", "Gender", "SmallWords", "Expressions", "Constructions", "LinkingWords", "Mistakes", "WhichTense"), Trainer.entries.map { it.name })
        assertEquals(listOf("Infinite", "Round", "Endings"), GenderPractice.entries.map { it.name })
        assertEquals("Conjugation=8/10@20444;Gender=17/20@20440", TrainerResults.encode(mapOf(Trainer.Gender to TrainerResult(17, 20, 20440), Trainer.Conjugation to TrainerResult(8, 10, 20444))))
    }

    @Test
    fun settingChoices() {
        assertEquals(listOf("Both", "FrenchToEnglish", "EnglishToFrench"), StudyDirections.entries.map { it.name })
        assertEquals(listOf("Flip", "Type"), AnswerMode.entries.map { it.name })
        assertEquals(listOf("Never", "WhenShown", "AfterReveal"), Autoplay.entries.map { it.name })
        assertEquals(listOf("FollowRegion", "France", "Quebec"), VoiceAccent.entries.map { it.name })
        assertEquals(listOf("System", "Light", "Dark"), ThemeMode.entries.map { it.name })
        assertEquals(listOf("ByLevel", "ByFrequency", "Random"), NewCardOrder.entries.map { it.name })
        assertEquals(listOf("Serif", "Sans"), CardFont.entries.map { it.name })
        assertEquals(listOf("Quick", "Normal", "Relaxed"), AnimationSpeed.entries.map { it.name })
        assertEquals(
            listOf("Classic", "Lavender", "Maple", "Riviera", "Pistachio", "Raspberry", "CafeAuLait", "Sunflower", "Tricolore"),
            Palette.entries.map { it.name },
        )
    }

    @Test
    fun activityCounts() {
        assertEquals(
            listOf("gender_right", "mistake_drills", "situation_drills", "conjugation_right", "expressions_right", "constructions_right", "linking_right", "small_words_right", "which_tense_right"),
            ActivityProgress.toCounts(ActivityProgress.State()).keys.toList(),
        )
        assertEquals("goal_checked", ActivityProgress.GOAL_CHECKED)
        assertEquals("rest_checked", ActivityProgress.REST_CHECKED)
        assertEquals("cards_split", ActivityProgress.CARDS_SPLIT)
        assertEquals("asks_raised", ActivityProgress.ASKS_RAISED)
        assertEquals("small_words_known", ActivityProgress.SMALL_WORDS_KNOWN)
        assertEquals("pairs_split", ActivityProgress.PAIRS_SPLIT)
        assertEquals("restored", ActivityProgress.RESTORED)
    }

    @Test
    fun lastActivities() = assertEquals(
        listOf("Gender", "Topic", "Lesson", "Reading", "Conjugation", "Situation", "Mistake", "Phrases", "SmallWords", "WhichTense"),
        ActivityKind.entries.map { it.name },
    )
}
