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

package app.ouilearn.ui.routine

import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.LastActivity
import app.ouilearn.data.routineKind
import app.ouilearn.ui.ConjugationRoute
import app.ouilearn.ui.GenderDrillRoute
import app.ouilearn.ui.GenderRoute
import app.ouilearn.ui.LessonRoute
import app.ouilearn.ui.MistakeRoute
import app.ouilearn.ui.MistakesRoute
import app.ouilearn.ui.PhraseRoute
import app.ouilearn.ui.ReadingRoute
import app.ouilearn.ui.SituationRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.TopicsRoute
import app.ouilearn.ui.activityOf
import app.ouilearn.ui.phrases.title
import kotlin.test.assertEquals
import org.junit.Test

class ActivityTest {
    @Test
    fun everythingButTheCardsHasAnIconAndANameOfItsOwn() {
        val shown = RoutineKind.entries.associateWith { it.activity }
        assertEquals(setOf(RoutineKind.Reviews, RoutineKind.NewWords), shown.filterValues { it.icon == null }.keys)
        assertEquals(RoutineKind.entries.size, shown.values.map { it.counted }.distinct().size)
        // One lesson or text is found where all of them are.
        val kinds = shown.filterKeys { !it.named }
        assertEquals(kinds.size, kinds.values.map { it.title }.distinct().size)
        assertEquals(kinds.size, kinds.values.map { it.place }.distinct().size)
    }

    @Test
    fun aPhraseTrainerOpensItsOwnPage() {
        for (kind in PhraseKind.entries) {
            assertEquals(PhraseRoute(kind.name), kind.routineKind.activity.place)
            assertEquals(kind.title, kind.routineKind.activity.title)
        }
    }

    @Test
    fun continueFollowsWhatIsPractised() {
        val followed = listOf(
            GenderRoute to LastActivity(ActivityKind.Gender),
            GenderDrillRoute(infinite = true) to LastActivity(ActivityKind.Gender, "infinite"),
            GenderDrillRoute(infinite = false) to LastActivity(ActivityKind.Gender, "round"),
            GenderDrillRoute(infinite = false, endingsMode = true) to LastActivity(ActivityKind.Gender, "endings"),
            ConjugationRoute("present") to LastActivity(ActivityKind.Conjugation),
            PhraseRoute("Constructions", "some-id") to LastActivity(ActivityKind.Phrases, "Constructions"),
            PhraseRoute("unknown") to LastActivity(ActivityKind.Phrases, "Expressions"),
            MistakeRoute("m") to LastActivity(ActivityKind.Mistake, "m"),
            TopicsRoute to LastActivity(ActivityKind.Topic),
            LessonRoute("l") to LastActivity(ActivityKind.Lesson, "l"),
            SituationRoute("s") to LastActivity(ActivityKind.Situation, "s"),
            ReadingRoute("r") to LastActivity(ActivityKind.Reading, "r"),
            ReadingRoute("r", paragraph = 3) to null,
            StudyRoute("food") to null,
            MistakesRoute to null,
        )
        for ((route, last) in followed) assertEquals(last, activityOf(route), "$route")
    }
}
