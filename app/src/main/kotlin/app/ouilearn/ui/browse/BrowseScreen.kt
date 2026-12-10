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

package app.ouilearn.ui.browse

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.components.GenderTag
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class Status { New, Learning, Known, Shaky, Mastered, Ignored }

fun EntryRow.status(): Status = when (flagRank) {
    3 -> Status.Ignored
    2 -> Status.Mastered
    1 -> Status.Shaky
    else -> when {
        learningCards > 0 -> Status.Learning
        newCards == totalCards -> Status.New
        else -> Status.Known
    }
}

data class BrowseFilter(
    val query: String = "",
    val status: Status? = null,
    val level: Level? = null,
    val customOnly: Boolean = false,
)

/**
 * Matches the search box against an entry's search text (its term, meanings, variants, synonyms and
 * tags, each normalised and separated by " | "). A word looked up from another app often comes with
 * its article, « la maison » or « l'école », while nouns are stored without one, so the bare noun
 * is searched for too.
 */
class BrowseSearch(query: String) {
    private val full = AnswerChecker.normalize(query, accents = false)
    private val bare = ARTICLE.replaceFirst(full, "").ifBlank { full }

    val isEmpty get() = full.isEmpty()

    fun matches(searchText: String) = isEmpty || full in searchText || bare in searchText

    /** 0 for the entry itself, rising to 5 for a match somewhere inside a word. */
    fun rank(searchText: String): Int {
        val fields = searchText.split(" | ")
        val withArticle = rank(fields, full)
        return if (bare == full) withArticle else minOf(withArticle, rank(fields, bare) + 1)
    }

    private fun rank(fields: List<String>, q: String): Int = when {
        fields.first() == q -> 0
        fields.any { it == q } -> 1
        fields.first().startsWith(q) -> 2
        fields.any { it.startsWith(q) } -> 3
        fields.any { field -> field.split(' ', '\'', '-').any { it.startsWith(q) } } -> 4
        else -> 5
    }

    private companion object {
        val ARTICLE = Regex("^(?:le|la|les|un|une|des) +|^l'")
    }
}

class BrowseViewModel(container: AppContainer, initialQuery: String = "") : ViewModel() {
    val filter = MutableStateFlow(BrowseFilter(query = initialQuery))

    private val allRows = container.database.entries().observeRows()

    val hasCustom: StateFlow<Boolean> = allRows
        .map { rows -> rows.any { it.custom } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    // Shown as the card shows them: a learner in Québec sees « gaz », not « essence ».
    private val regionalTerms = container.settings.settings
        .map { it.region }
        .distinctUntilChanged()
        .map { region ->
            container.deckReady.first { it }
            container.deck.regionalTerms(region)
        }

    val rows: StateFlow<List<EntryRow>?> = combine(allRows, filter, regionalTerms) { rows, f, terms ->
        val search = BrowseSearch(f.query)
        val found = rows.filter { row ->
            search.matches(row.searchText) &&
                (!f.customOnly || row.custom) &&
                (f.status == null || row.status() == f.status) &&
                (f.level == null || row.level == f.level.name)
        }
        // Best matches first: the word itself, then words that start with the query. sortedBy is
        // stable, so each group keeps the usual order by level and frequency.
        val ordered = if (search.isEmpty) found else found.sortedBy { search.rank(it.searchText) }
        ordered.map { row -> terms[row.id]?.let { row.copy(term = it) } ?: row }
    }
        // Thousands of rows are filtered on every keystroke: keep that off the main thread.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun query(q: String) = filter.update { it.copy(query = q) }
    fun status(s: Status?) = filter.update { it.copy(status = if (it.status == s) null else s) }
    fun level(l: Level?) = filter.update { it.copy(level = if (it.level == l) null else l) }
    fun toggleCustom() = filter.update { it.copy(customOnly = !it.customOnly) }
}

/**
 * The Browse tab, or with [lookUp] set, the same list opened on its own to look up a word selected
 * or shared in another app (or from the launcher shortcut, with an empty [lookUp]). Back then
 * returns to where the learner came from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    onOpen: (String) -> Unit,
    onAdd: (String?) -> Unit,
    lookUp: String? = null,
    onBack: () -> Unit = {},
) {
    val vm = appViewModel { BrowseViewModel(it, lookUp.orEmpty()) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val hasCustom by vm.hasCustom.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val animate = LocalAnimations.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (lookUp == null) R.string.nav_browse else R.string.lookup_title)) },
                navigationIcon = {
                    if (lookUp != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd(null) }) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.action_add_card))
            }
        },
    ) { padding ->
        // The keyboard is up while searching (straight away from the Look up shortcut): keep the
        // end of the list above it, less the space the bars below already take.
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = vm::query,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { vm.query("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.settings_search_clear))
                        }
                    }
                },
                placeholder = { Text(stringResource(R.string.browse_search)) },
            )
            // Opened from the launcher shortcut: the keyboard comes up ready to type.
            if (lookUp == "") {
                LaunchedEffect(Unit) {
                    try {
                        focus.requestFocus()
                    } catch (_: IllegalStateException) {
                        // Not laid out yet: the learner can tap the field.
                    }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasCustom || filter.customOnly) {
                    item {
                        FilterChip(
                            selected = filter.customOnly,
                            onClick = vm::toggleCustom,
                            label = { Text(stringResource(R.string.browse_my_cards)) },
                        )
                    }
                }
                items(Status.entries) { s ->
                    FilterChip(
                        selected = filter.status == s,
                        onClick = { vm.status(s) },
                        label = { Text(statusLabel(s)) },
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Level.entries) { l ->
                    FilterChip(selected = filter.level == l, onClick = { vm.level(l) }, label = { Text(l.name) })
                }
            }
            val list = rows
            if (list != null && list.isEmpty()) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.browse_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val query = filter.query.trim()
                    // Nothing in the decks: offer to make it a card of the learner's own, already filled in.
                    if (query.isNotEmpty() && filter.status == null && filter.level == null && !filter.customOnly) {
                        OutlinedButton(onClick = { onAdd(query) }) {
                            Text(stringResource(R.string.browse_add_own, query))
                        }
                    }
                }
            }
            // Rows slide into place as the search narrows, at the learner's animation speed.
            val fade = animSpring<Float>(stiffness = Spring.StiffnessMediumLow)
            val move = animSpring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                items(list.orEmpty(), key = { it.id }) { row ->
                    Column(if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier) {
                        ListItem(
                            headlineContent = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fr(row.term))
                                    row.gender?.let { g -> Gender.entries.firstOrNull { it.name == g }?.let { GenderTag(it) } }
                                }
                            },
                            supportingContent = { Text(row.gloss, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(row.level, style = MaterialTheme.typography.labelMedium)
                                    val s = row.status()
                                    if (s != Status.New) {
                                        Tag(
                                            statusLabel(s),
                                            MaterialTheme.colorScheme.surfaceContainerHighest,
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.clickable { onOpen(row.id) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun statusLabel(status: Status) = stringResource(
    when (status) {
        Status.New -> R.string.status_new
        Status.Learning -> R.string.status_learning
        Status.Known -> R.string.status_known
        Status.Shaky -> R.string.status_shaky
        Status.Mastered -> R.string.status_mastered
        Status.Ignored -> R.string.status_ignored
    },
)
