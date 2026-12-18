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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.choiceNameRoom
import app.ouilearn.ui.components.sharedLabelSize
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_reading
import app.ouilearn.ui.res.sayit_tab_situations
import app.ouilearn.ui.res.study_mode_all
import app.ouilearn.ui.res.study_mode_new_short
import app.ouilearn.ui.res.today_due
import app.ouilearn.ui.theme.ouiLearnTypography
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.stringResource

/**
 * The connected button group of Learn's sections and the study modes: on a phone the names keep the
 * size of every other button's, the study modes are radio buttons that say their count, and an
 * empty mode can't be chosen.
 */
@OptIn(ExperimentalTestApi::class)
class ConnectedChoicesTest {
    private val before = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(before)

    @Test
    fun namesKeepTheButtonSizeOnAPhone() {
        for (language in listOf("en-GB", "fr-FR", "fr-CA")) {
            Locale.setDefault(Locale.forLanguageTag(language))
            runComposeUiTest {
                var sizes = emptyMap<String, Pair<TextUnit, TextUnit>>()
                setContent {
                    val style = ouiLearnTypography().labelLarge
                    // A 360 dp phone, less the group's 16 dp on each side.
                    val room = choiceNameRoom(328.dp, 3)
                    val study = listOf(Res.string.study_mode_all, Res.string.today_due, Res.string.study_mode_new_short).map { stringResource(it) }
                    val learn = listOf(Res.string.sayit_tab_reading, Res.string.sayit_tab_lessons, Res.string.sayit_tab_situations).map { stringResource(it) }
                    sizes = mapOf(
                        "study" to (sharedLabelSize(study, room, style) to style.fontSize),
                        "learn" to (sharedLabelSize(learn, room, style) to style.fontSize),
                    )
                }
                runOnIdle {
                    sizes.forEach { (group, size) -> assertEquals(size.second, size.first, "$group names in $language") }
                }
            }
        }
    }

    @Test
    fun studyModesAreRadioButtonsThatSayTheirCount() = runComposeUiTest {
        val picked = mutableListOf<Int>()
        val icon = ImageVector.Builder("mark", 18.dp, 18.dp, 18f, 18f).build()
        setContent {
            Box(Modifier.width(360.dp)) {
                ConnectedChoices(
                    choices = listOf(
                        ConnectedChoice("All", icon, 12),
                        ConnectedChoice("To review", icon, 0, enabled = false),
                        ConnectedChoice("New", icon, 12),
                    ),
                    selected = 0,
                    onSelect = { picked += it },
                    role = Role.RadioButton,
                )
            }
        }
        onNodeWithContentDescription("All 12")
            .assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertHeightIsAtLeast(48.dp)
        onNodeWithContentDescription("To review 0").assertIsNotEnabled().performClick()
        onNodeWithContentDescription("New 12").assertIsNotSelected().performClick()
        runOnIdle { assertEquals(listOf(2), picked) }
    }
}
