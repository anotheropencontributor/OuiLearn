/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.mistakes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.ouilearn.R
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.mistakes.MistakeFile
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont

@Composable
internal fun mistakeFile(): MistakeFile? {
    val container = appContainer()
    val file by produceState<MistakeFile?>(null) { value = container.deck.mistakes() }
    return file
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        actions = actions,
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
    )
}

@Composable
fun MistakesScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onPractiseMix: () -> Unit, onGender: () -> Unit) {
    val file = mistakeFile()
    Scaffold(
        topBar = {
            BackBar(stringResource(R.string.mistakes_title), onBack) {
                app.ouilearn.ui.components.RewardsButton()
                InfoButton(FeatureInfo.Mistakes)
            }
        },
    ) { padding ->
        val data = file ?: return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        stringResource(R.string.mistakes_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onPractiseMix, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.mistakes_practise_mix))
                    }
                    Spacer(Modifier.height(8.dp))
                    // Gender is the most common mistake of all, so its trainer is one tap away here too.
                    OutlinedButton(onClick = onGender, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.gender_title))
                    }
                }
            }
            data.categories.forEach { category ->
                item(key = "c-${category.id}") {
                    Text(
                        category.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
                    )
                }
                items(data.mistakes.filter { it.category == category.id }, key = { it.id }) { m ->
                    MistakeRow(m) { onOpen(m.id) }
                }
            }
        }
    }
}

@Composable
private fun MistakeRow(m: Mistake, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(m.title, style = MaterialTheme.typography.bodyLarge)
            Text(m.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Text(m.level.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MistakeScreen(id: String, onBack: () -> Unit, onPractise: (String) -> Unit, onOpenLesson: (String) -> Unit = {}) {
    val file = mistakeFile()
    val m = file?.mistakes?.firstOrNull { it.id == id }
    val container = appContainer()
    val lessons by produceState(emptyList<Lesson>(), id) { value = container.deck.lessons().lessons.filter { id in it.mistakes } }
    val french = frenchUi()
    Scaffold(topBar = { BackBar("", onBack) }) { padding ->
        if (m == null) return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(m.title, style = MaterialTheme.typography.headlineSmall)
            val show: @Composable (String) -> String = { if (m.verbatim) it else fr(it) }
            Text(show(m.explanation), style = MaterialTheme.typography.bodyLarge)
            if (m.examples.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                m.examples.forEach { ex ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Marked(show(ex.wrong), right = false)
                        Marked(show(ex.right), right = true)
                        Text(
                            ex.en,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 28.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(onClick = { onPractise(m.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(androidx.compose.ui.res.pluralStringResource(R.plurals.mistakes_practise_this, m.drills.size, m.drills.size))
            }
            RelatedLinks(
                stringResource(R.string.links_lessons),
                lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) },
                { onOpenLesson(it.id) },
                Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Marked(text: String, right: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (right) Icons.Outlined.Check else Icons.Outlined.Close,
            contentDescription = stringResource(if (right) R.string.mistakes_right else R.string.mistakes_wrong),
            tint = if (right) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text,
            style = ExampleStyle.copy(
                fontFamily = LocalCardFont.current,
                textDecoration = if (right) null else TextDecoration.LineThrough,
            ),
            color = if (right) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
