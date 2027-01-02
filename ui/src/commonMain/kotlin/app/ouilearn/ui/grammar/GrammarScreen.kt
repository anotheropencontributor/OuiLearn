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

package app.ouilearn.ui.grammar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.ui.components.BesideListWidth
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.ListBesidePage
import app.ouilearn.ui.components.OpenRowStaysInView
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TabPageList
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.compare_tenses_line
import app.ouilearn.ui.res.compare_tenses_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** Every point of grammar in groups, all levels on one page, with the one open beside them on a wide window ([pane]). */
@Composable
fun GrammarScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onCompare: () -> Unit, pane: @Composable (String) -> Unit) {
    val content = appContainer().content
    val points by produceState<GrammarPoints?>(null) { value = content.grammarPoints() }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    ComeInWith(ready = points != null)
    PageScaffold(topBar = { BackBar(stringResource(Res.string.grammar_title), onBack) { InfoButton(FeatureInfo.Grammar) } }) { padding ->
        val all = points ?: return@PageScaffold StillReading(padding)
        // The first point opens beside the list, so that half of the window is never empty.
        val open = shown ?: all.byGroup().first().second.first().id
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            ListBesidePage(open, { PageColumn(BesideListWidth) { pane(it) } }) { beside ->
                PointList(all, open.takeIf { beside }, onCompare) { if (beside) shown = it else onOpen(it) }
            }
        }
    }
}

@Composable
private fun PointList(points: GrammarPoints, open: String?, onCompare: () -> Unit, onOpen: (String) -> Unit) {
    val french = frenchUi()
    val list = rememberLazyListState()
    ScrollToTopOnReselect(list)
    OpenRowStaysInView(list, open)
    TabPageList(
        state = list,
        contentPadding = PaddingValues(start = Spacing.l - PLACE_INSET, end = Spacing.l - PLACE_INSET, bottom = tabPageBottom(Spacing.xl)),
    ) {
        points.byGroup().forEachIndexed { i, (group, inGroup) ->
            item(key = "g:${group.id}") {
                GroupHeading(
                    fr(group.title(french)),
                    Modifier.padding(start = PLACE_INSET, end = PLACE_INSET, top = if (i == 0) Spacing.s else Spacing.xl, bottom = Spacing.xs),
                )
            }
            // The page that has all the tenses side by side comes before the points on each of them.
            if (group.id == TENSES) {
                item(key = "compare") {
                    PlaceRow(null, stringResource(Res.string.compare_tenses_title), stringResource(Res.string.compare_tenses_line), onCompare, frenchLine = true)
                    PlaceDivider()
                }
            }
            itemsIndexed(inGroup, key = { _, it -> it.id }) { n, point ->
                if (n > 0) PlaceDivider()
                PlaceRow(null, point.title(french), point.line(french), { onOpen(point.id) }, open = point.id == open)
            }
        }
    }
}

/** The group of points that the comparison goes with. */
private const val TENSES = "tenses"
