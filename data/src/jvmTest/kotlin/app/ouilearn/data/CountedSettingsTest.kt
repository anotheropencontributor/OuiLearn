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

import app.ouilearn.core.routine.Routine
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.lang.reflect.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

/** Which settings bring the counts of cards and progress again, and which leave them alone. */
class CountedSettingsTest {
    private lateinit var db: OuiDatabase
    private val settings = SettingsRepository(testSettingsStore())
    private val scope = CoroutineScope(SupervisorJob() + Watched)

    @Before
    fun setUp() {
        db = memoryDatabase()
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    /** Any value but [value], of the same type. */
    private fun other(value: Any?, type: Class<*>): Any = when {
        value is Boolean -> !value
        value is Int -> value + 1
        value is Long -> value + 1
        value is Float -> value + 0.25f
        value is String -> value + "x"
        value is Enum<*> -> value.declaringJavaClass.enumConstants.first { it != value }
        value is Set<*> -> value + "x"
        value is List<*> -> value + "x"
        value is Map<*, *> -> value + ("x" to "x")
        value is Routine -> value.copy(enabled = !value.enabled)
        type == String::class.java -> "x"
        type == java.lang.Integer::class.java -> 1
        type == java.lang.Long::class.java -> 1L
        type == java.lang.Float::class.java -> 1.2f
        type == java.lang.Boolean::class.java -> true
        else -> error("No other value for $type")
    }

    /**
     * A setting that counts go by must bring them again, so each one that doesn't is named here. A new
     * setting does until it is left out in [Settings.counted], and belongs in this list only when no count reads it.
     */
    @Test
    fun onlyLookSoundAndTouchAreLeftOut() {
        val left = Settings::class.java.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.filter { field ->
            field.isAccessible = true
            val changed = Settings()
            val before = field.get(changed)
            field.set(changed, other(before, field.type))
            assertNotEquals(field.name, Settings(), changed)
            val counted = changed.counted()
            if (counted != Settings()) assertEquals("${field.name} is kept as it is", changed, counted)
            counted == Settings()
        }
        assertEquals(
            setOf(
                "reportButtons", "wideLayout", "railSide", "followFold", "hideTabsOnScroll", "smallTabs", "keyHints", "tabsFollowTextSize", "learnSection", "studyOverviewFolded", "cultureOpen",
                "autoplay", "voiceAccent", "computerVoice", "speechRate", "textRate", "slowerAtFirst", "cardTextScale", "theme", "dynamicColor", "palette", "pureBlack", "highContrast",
                "uiTextScale", "cardFont", "animations", "animationSpeed", "celebrations", "haptics", "soundEffects", "soundVolume",
                "swipeGestures", "keepScreenOn", "updateReminder",
            ),
            left.mapTo(HashSet()) { it.name },
        )
    }

    @Test
    fun aNewLookBringsNoCountAgainAndANewGoalDoes() = runBlocking {
        val stats = StatsRepository(db, settings, Watched)
        val goals = ArrayList<Int>()
        val counted = ArrayList<Settings>()
        scope.launch { stats.overview().collect { goals += it.dailyGoal } }
        scope.launch { settings.counted.collect { counted += it } }
        Watched.quiet()
        assertEquals(listOf(25), goals.distinct())
        val shown = goals.size

        settings.update { it.copy(haptics = false, theme = ThemeMode.Dark, uiTextScale = 1.2f) }
        Watched.quiet()
        assertEquals(shown, goals.size)
        assertEquals(1, counted.size)
        assertEquals("the screens still have it", ThemeMode.Dark, settings.current().theme)

        settings.update { it.copy(dailyGoal = 40) }
        Watched.quiet()
        assertEquals(40, goals.last())
        assertEquals(2, counted.size)
    }

    /** The cards of a backup are put in while its settings wait, so its start and its end each bring the counts again. */
    @Test
    fun aRestoreBringsTheCountsAgain() = runBlocking {
        settings.update { it.copy(dailyGoal = 40) }
        var seen = 0
        scope.launch { settings.counted.collect { seen++ } }
        Watched.quiet()
        assertEquals(1, seen)
        settings.prepareRestore(5, settings.export())
        Watched.quiet()
        assertEquals(2, seen)
        settings.finishRestore(null)
        Watched.quiet()
        assertEquals(3, seen)
    }

    /** What is read once for everyone who follows the settings is never an older value. */
    @Test
    fun everyoneSeesTheLastChange() = runBlocking {
        for (goal in 30..60) {
            settings.update { it.copy(dailyGoal = goal) }
            assertEquals(goal, settings.current().dailyGoal)
            assertEquals(goal, settings.counted.first().dailyGoal)
        }
        settings.reset()
        assertEquals(Settings(), settings.current())
    }

    /** A break is noted against the settings it was read with, which are those of another look than the learner's. */
    @Test
    fun aBreakIsNotedWhateverTheLook() = runBlocking {
        val now = nowMillis()
        val day = 86_400_000L
        val words = 1..60
        db.cards().upsertAll(
            words.map {
                CardEntity(
                    "w$it", Direction.Recognition, CardState.Review, stability = 5.0, difficulty = 5.0, reps = 3, due = now - 10 * day,
                    lastReview = now - 20 * day, introducedAt = now - 60 * day,
                )
            },
        )
        db.entries().upsert(words.map { EntryEntity("w$it", "core", "Word", "A1", "mot$it", "word", null, "All", null, "", "{}", false, 0) })
        db.reviews().insert(ReviewEntity(entryId = "w1", direction = Direction.Recognition, reviewedAt = now - 9 * day, rating = 3, stateBefore = CardState.Review, intervalMinutes = 1, durationMs = 1))
        settings.update { it.copy(onboarded = true, dailyGoal = 10, palette = Palette.entries.last(), animations = false) }
        BreakTracker(StudyRepository(db), settings, scope)
        val noted = withTimeout(30_000) { settings.settings.first { it.afterBreak != null } }
        assertEquals(now - 9 * day, noted.afterBreak)
        assertEquals("and the look stays", Palette.entries.last() to false, noted.palette to noted.animations)
    }
}
