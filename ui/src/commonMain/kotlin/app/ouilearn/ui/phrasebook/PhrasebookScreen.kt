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

package app.ouilearn.ui.phrasebook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RewardsButton
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.lessons.LessonsList
import app.ouilearn.ui.reading.ReadingList
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_practice
import app.ouilearn.ui.res.sayit_tab_reading
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhrasebookScreen(
    onSearch: () -> Unit,
    onOpen: (Any) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenReading: (String) -> Unit = {},
    onAddReading: () -> Unit = {},
    tab: Int = 0,
    onTab: (Int) -> Unit = {},
) {
    val stateHolder = rememberSaveableStateHolder()

    PageScaffold(
        modifier = Modifier
            // Swipes move between these three first (including on the header/tab bar); past either end they change the main tab.
            .sideSwipe(accepts = { (if (it == Swipe.Next) tab + 1 else tab - 1) in LearnSection.entries.indices }) {
                onTab(tab + if (it == Swipe.Next) 1 else -1)
            },
        topBar = {
            Column {
                ScreenBar(
                    stringResource(Res.string.nav_phrasebook),
                    actions = {
                        RewardsButton()
                        InfoButton(LearnSection.entries[tab].info)
                    },
                ) { barActions ->
                    TopAppBar(
                        title = { BarTitle(stringResource(Res.string.nav_phrasebook)) },
                        actions = barActions,
                    )
                }
                LearnSections(tab, onTab)
            }
        },
    ) { padding ->
        val animate = LocalAnimations.current
        val speed = LocalAnimationSpeed.current
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                if (animate) sideStep(targetState > initialState, speed) else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "learn tab",
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) { shown ->
            // Each list keeps its place and its level while another one is shown.
            stateHolder.SaveableStateProvider("learn-$shown") {
            when (LearnSection.entries[shown]) {
                LearnSection.Lessons -> LessonsList(onSearch, onOpen = onOpenLesson, contentPadding = listPadding(), modifier = Modifier.fillMaxSize())
                LearnSection.Reading -> ReadingList(onSearch, onOpen = onOpenReading, contentPadding = listPadding(), modifier = Modifier.fillMaxSize(), onAdd = onAddReading)
                LearnSection.Practice -> PracticeList(onOpen, onOpenLink, contentPadding = listPadding())
            }
            }
        }
    }
}

/** The Learn tab's own sections, in the order they are shown. [PhrasebookScreen]'s `tab` is the ordinal. */
enum class LearnSection(val label: StringResource, val icon: ImageVector, val info: FeatureInfo) {
    Lessons(Res.string.sayit_tab_lessons, Icons.Outlined.School, FeatureInfo.Lessons),
    Reading(Res.string.sayit_tab_reading, Icons.Outlined.AutoStories, FeatureInfo.Reading),
    Practice(Res.string.sayit_tab_practice, Icons.Outlined.FitnessCenter, FeatureInfo.Practice),
}

/** Learn's sections as a connected button group, read out as tabs. */
@Composable
private fun LearnSections(tab: Int, onTab: (Int) -> Unit) {
    ConnectedChoices(
        choices = LearnSection.entries.map { ConnectedChoice(stringResource(it.label), it.icon) },
        selected = tab,
        onSelect = onTab,
        everyIcon = true,
        padding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
    )
}

/** The Learn lists' padding, running on under the floating tabs on a phone. */
@Composable
private fun listPadding() = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = tabPageBottom(16.dp))
