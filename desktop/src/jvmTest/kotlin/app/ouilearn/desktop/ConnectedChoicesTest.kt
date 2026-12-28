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
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.choiceNameRoom
import app.ouilearn.ui.components.sharedLabelSize
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_practice
import app.ouilearn.ui.res.sayit_tab_reading
import app.ouilearn.ui.res.study_mode_all
import app.ouilearn.ui.res.study_mode_new_short
import app.ouilearn.ui.res.today_due
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.theme.ouiLearnTypography
import java.util.Locale
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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
                    val learn = listOf(Res.string.sayit_tab_lessons, Res.string.sayit_tab_reading, Res.string.sayit_tab_practice).map { stringResource(it) }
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

    /** Tens of thousands of cards on a small phone with the largest text: a count never breaks in the middle or is cut off. */
    @Test
    fun aLongCountStaysOnOneLine() {
        for ((width, scale) in listOf(288.dp to 2f, 328.dp to 1.5f, 328.dp to 1f)) runComposeUiTest {
            val icon = ImageVector.Builder("mark", 18.dp, 18.dp, 18f, 18f).build()
            val counts = listOf("23,691", "4,912", "28,603")
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.width(width)) {
                        ConnectedChoices(
                            choices = listOf(ConnectedChoice("Words", icon, 23_691), ConnectedChoice("Expressions", icon, 4_912), ConnectedChoice("Everything", icon, 28_603)),
                            selected = 0,
                            onSelect = {},
                        )
                    }
                }
            }
            val drawn = counts.map { count ->
                val layouts = mutableListOf<TextLayoutResult>()
                onNode(hasText(count), useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
                layouts.single()
            }
            drawn.forEachIndexed { i, it ->
                assertEquals(1, it.lineCount, "${counts[i]} at $width, text $scale")
                assertTrue(it.multiParagraph.maxIntrinsicWidth <= it.layoutInput.constraints.maxWidth, "${counts[i]} is cut off at $width, text $scale")
            }
            assertEquals(1, drawn.map { it.layoutInput.style.fontSize }.distinct().size, "one size at $width, text $scale")
        }
    }

    /** Until the counts are known, a bar stands in each one's place. The names, the icon, and the buttons stay where they are when counts come in or get shorter. */
    @Test
    fun aCountToComeHoldsItsPlace() {
        val names = listOf("All", "Words", "Expressions")
        for ((width, scale) in listOf(288.dp to 2f, 328.dp to 1.3f, 328.dp to 1f)) runComposeUiTest {
            val icon = ImageVector.Builder("mark", 18.dp, 18.dp, 18f, 18f).path(fill = SolidColor(Color.Black)) { moveTo(0f, 0f); lineTo(18f, 0f); lineTo(18f, 18f); lineTo(0f, 18f); close() }.build()
            var counts by mutableStateOf<List<Int>?>(null)
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.width(width)) {
                        ConnectedChoices(
                            choices = names.mapIndexed { i, name -> ConnectedChoice(name, icon, counts?.get(i)) },
                            selected = 0,
                            onSelect = {},
                            widestCount = 88_888,
                        )
                    }
                }
            }
            fun places() = names.map { onNode(hasText(it), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
            fun buttons() = onAllNodes(isSelectable()).fetchSemanticsNodes().map { it.boundsInRoot }
            fun iconEdge(): Int {
                val chosen = buttons().first()
                val drawn = onRoot().captureToImage().toPixelMap()
                val y = chosen.center.y.toInt()
                return (8 until chosen.right.toInt()).first { drawn[it, y] != drawn[7, y] }
            }
            val before = places()
            val buttonsBefore = buttons()
            val iconBefore = if (width == 328.dp) iconEdge() else null
            val drawn = onRoot().captureToImage().toPixelMap()
            before.zip(buttonsBefore).forEachIndexed { i, (name, button) ->
                val x = name.center.x.toInt()
                val face = drawn[x, button.bottom.toInt() - 4]
                val marked = (name.bottom.toInt() until button.bottom.toInt() - 4).filter { drawn[x, it] != face }
                assertTrue(marked.isNotEmpty(), "${names[i]} stands over an empty line at $width, text $scale")
                val above = name.top - button.top
                val below = button.bottom - marked.last()
                assertTrue(abs(above - below) <= 8f * scale, "${names[i]}: $above above and $below below at $width, text $scale")
            }
            for (known in listOf(listOf(28_603, 23_691, 4_912), listOf(3, 2, 1), listOf(0, 0, 0))) {
                counts = known
                waitForIdle()
                before.zip(places()).forEachIndexed { i, (old, new) ->
                    // Centring rounds to a whole pixel.
                    assertTrue(old.top == new.top && abs(old.left - new.left) <= 1f, "${names[i]} moved from $old to $new with $known at $width, text $scale")
                }
                assertEquals(buttonsBefore, buttons(), "the buttons with $known at $width, text $scale")
                iconBefore?.let { assertEquals(it, iconEdge(), "the icon with $known, text $scale") }
            }
        }
    }

    /** The spring takes the button left behind a little under its width before it settles. « Expressions » broke in two there for a moment. */
    @Test
    fun noNameBreaksWhileTheChoiceMoves() {
        val groups = listOf(
            listOf("All", "Words", "Expressions"),
            listOf("Leçons", "Lecture", "S’entraîner"),
            listOf("Tout", "À revoir", "Nouvelles"),
            listOf("Week", "Month", "Year", "So far"),
        )
        for (names in groups) for ((width, scale) in listOf(328.dp to 1f, 328.dp to 1.3f, 361.dp to 1.5f, 396.dp to 2f)) runComposeUiTest {
            val icon = ImageVector.Builder("mark", 18.dp, 18.dp, 18f, 18f).build()
            var selected by mutableStateOf(names.lastIndex)
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2.625f, scale)) {
                    OuiLearnTheme(Settings()) {
                        CompositionLocalProvider(LocalAnimations provides true) {
                            Box(Modifier.requiredWidth(width)) { ConnectedChoices(names.map { ConnectedChoice(it, icon) }, selected, onSelect = {}) }
                        }
                    }
                }
            }
            fun lines() = names.map { name ->
                val layouts = mutableListOf<TextLayoutResult>()
                onNode(hasText(name), useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
                layouts.single().lineCount
            }
            fun chosenWidth() = onAllNodes(isSelectable()).fetchSemanticsNodes()[selected].boundsInRoot.width
            val atRest = lines()
            for (next in listOf(0, names.lastIndex, 1)) {
                selected = next
                val widths = HashSet<Float>()
                repeat(40) { frame ->
                    mainClock.advanceTimeByFrame()
                    widths += chosenWidth()
                    assertEquals(atRest, lines(), "$names to ${names[next]}, frame $frame, at $width, text $scale")
                }
                if (names.first() == "All" && scale == 1f) assertTrue(widths.size > 5, "the button widens in steps")
            }
        }
    }
}
