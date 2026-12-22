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

package app.ouilearn.ui.entry

import app.ouilearn.core.srs.CardState
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ComesBackTest {
    private fun card(direction: Direction, due: Long, flag: Flag = Flag.None) = CardEntity("mot", direction, CardState.Review, due = due, flag = flag)

    @Test
    fun theFirstCardStudyWillAskSaysWhen() {
        val cards = listOf(card(Direction.Recognition, 5), card(Direction.Production, 3), CardEntity("mot", Direction.Listening))
        assertEquals(3, comesBack(cards, Settings(directions = StudyDirections.Both)))
        assertEquals(5, comesBack(cards, Settings(directions = StudyDirections.FrenchToEnglish)), "a direction no longer studied")
        assertNull(comesBack(listOf(card(Direction.Listening, 1)), Settings(listeningCards = false)))
    }

    @Test
    fun aWordTheLearnerKnowsComesBackOnlyWhenThoseAreReviewed() {
        val cards = listOf(card(Direction.Recognition, 5, Flag.Mastered))
        assertEquals(5, comesBack(cards, Settings(reviewMastered = true)))
        assertNull(comesBack(cards, Settings(reviewMastered = false)))
    }
}
