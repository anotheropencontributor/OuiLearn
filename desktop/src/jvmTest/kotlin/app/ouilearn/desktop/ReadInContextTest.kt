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

package app.ouilearn.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.StudyDirections
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class ReadInContextTest {
    @Test
    fun aWordThatIsUnclearAloneHasItsSentenceUntilTheAnswerShowsIt() = withDesktopApp({
        pastSetup(it).copy(autoplay = Autoplay.Never, directions = StudyDirections.FrenchToEnglish, answerMode = AnswerMode.Flip)
    }) { app ->
        runBlocking { app.container.study.prioritise("lx-avec-adv") }
        runDesktopComposeUiTest(width = 412, height = 760) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            waitUntil(timeoutMillis = 60_000) { onAllNodes(hasText("Il a pris mon parapluie et il est parti avec.")).fetchSemanticsNodes().size == 1 }
            onNode(hasText("Read it in context")).assertExists()
            onNode(hasText("He took my umbrella", substring = true)).assertDoesNotExist()
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Spacebar) }
            waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("He took my umbrella", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            // The sentence closes as the answer opens.
            waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("Read it in context")).fetchSemanticsNodes().isEmpty() }
        }
    }
}
