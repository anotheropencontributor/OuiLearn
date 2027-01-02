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

package app.ouilearn.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.core.answer.otherSpelling
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.AlternativeTarget
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.text.Inflection
import app.ouilearn.data.Settings
import app.ouilearn.data.WordBeside
import app.ouilearn.data.WordsNamed
import app.ouilearn.ui.entry.WordsBeside
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.alternative_for
import app.ouilearn.ui.res.explicit_hidden
import app.ouilearn.ui.res.explicit_hidden_france
import app.ouilearn.ui.res.explicit_hidden_quebec
import app.ouilearn.ui.res.explicit_meaning
import app.ouilearn.ui.res.explicit_open_setting
import app.ouilearn.ui.res.forms_also_written
import app.ouilearn.ui.res.forms_before_vowel
import app.ouilearn.ui.res.forms_feminine
import app.ouilearn.ui.res.forms_invariable
import app.ouilearn.ui.res.forms_past
import app.ouilearn.ui.res.forms_plural
import app.ouilearn.ui.res.gender_feminine
import app.ouilearn.ui.res.gender_masculine
import app.ouilearn.ui.res.meaning_also
import app.ouilearn.ui.res.section_examples
import app.ouilearn.ui.res.section_mixed_up
import app.ouilearn.ui.res.section_my_note
import app.ouilearn.ui.res.section_notes
import app.ouilearn.ui.res.section_opposites
import app.ouilearn.ui.res.section_other_ways
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.HeadwordStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.SentenceStyle
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * The word as large as it fits, with what reads it aloud and its tags. Where it [titlesPage], a screen reader can go to it as a heading.
 * A word that has half of the screen to itself is [larger].
 */
@Composable
fun Headword(entry: Entry, settings: Settings, onSpeak: (String) -> Unit, modifier: Modifier = Modifier, own: Boolean = false, new: Boolean = false, titlesPage: Boolean = false, larger: Boolean = false) =
    Headword(entry.headwordFor(settings), settings, onSpeak, modifier, if (entry.type == EntryType.Sentence) SentenceStyle else HeadwordStyle, titlesPage, larger && entry.type != EntryType.Sentence) {
        EntryTags(entry, settings, own, new)
    }

/** The same for a [term] without a card, with its own [tags]. */
@Composable
fun Headword(term: String, settings: Settings, onSpeak: (String) -> Unit, modifier: Modifier = Modifier, base: TextStyle = HeadwordStyle, titlesPage: Boolean = false, larger: Boolean = false, tags: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val usual = base.copy(
            fontFamily = LocalCardFont.current,
            fontSize = base.fontSize * settings.cardTextScale,
            lineHeight = base.lineHeight * settings.cardTextScale,
        )
        val shown = fr(term)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val gap = if (larger) LARGER_WORD_GAP else WORD_GAP
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // A short expression like "à l'improviste" reads better a little smaller on one line than
            // broken in two. Long ones still wrap at full size rather than shrinking out of reach.
            val full = if (larger) usual.largerInHalf(shown, maxWidth) else usual
            // The word stands in the middle, so on one line it leaves the button's width free on both sides.
            val whole = constraints.maxWidth
            val speaker = with(density) { SPEAKER_WIDTH.roundToPx() }
            val room = (whole - speaker * 2).coerceAtLeast(0)
            val style = remember(shown, full, room, whole, measurer) {
                fun wide(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1, softWrap = false).size.width
                val beside = room >= wide(shown, full) * MIN_HEADWORD_SHRINK
                // Where the button can't stand beside one line, it goes under it.
                val single = beside || whole - speaker >= wide(shown, full) * MIN_HEADWORD_SHRINK
                // On more lines, its longest word still has to fit on one: at the largest sizes « groupe » broke before its last letter.
                val parts = if (single) listOf(shown) else shown.split(' ')
                val most = if (beside) room else whole
                var scale = parts.maxOf { wide(it, full) }.let { if (it > most && most > 0) most.toFloat() / it else 1f }
                fun sized() = if (scale < 1f) full.copy(fontSize = full.fontSize * scale, lineHeight = full.lineHeight * scale) else full
                // Letters don't narrow evenly with their size on every screen. A pixel too wide, and « heureux/heureuse » lost all that follows its slash.
                while (scale < 1f && scale > MIN_SCALE && parts.any { wide(it, sized()) > most }) scale -= 0.01f
                sized()
            }
            WordAndSpeaker(shown, style, onSpeak = { onSpeak(term) }, gap = gap) {
                Text(
                    text = saidInFrench(shown),
                    style = style,
                    textAlign = TextAlign.Center,
                    modifier = if (titlesPage) Modifier.semantics { heading() } else Modifier,
                )
            }
        }
        Spacer(Modifier.height(gap))
        tags()
    }
}

/** The headword as shown and spoken, with its feminine: a noun with its article when [Settings.showArticles] is on. */
fun Entry.headwordFor(settings: Settings): String {
    val term = shownTerm()
    return if (settings.showArticles) Articles.withArticle(this) ?: term else term
}

/** [headwordFor] in a list that has no tag for the gender: « de l'eau (f.) ». It isn't for the voice. */
fun Entry.listedFor(settings: Settings): String {
    val term = shownTerm()
    return if (settings.showArticles) Articles.inList(this) ?: term else term
}

/** The smallest a headword shrinks to stay on one line, as a share of its size. */
private const val MIN_HEADWORD_SHRINK = 0.72f

/** Where looking for a smaller size that fits stops, on a page with next to no room. */
private const val MIN_SCALE = 0.1f

@Composable
private fun EntryTags(entry: Entry, settings: Settings, own: Boolean, new: Boolean) = TagRow {
    CardTags(new, entry.level, entry.region, entry.registerShown(settings), entry.gender, entry.pos, own = own)
}

/**
 * The tags under a word in the middle of the page. Where they need more than one line, the lines are about as
 * long as each other. A screen reader reads them in one go.
 */
@Composable
fun TagRow(tags: @Composable () -> Unit) {
    Layout(tags, Modifier.semantics(mergeDescendants = true) {}) { measurables, constraints ->
        val gap = 6.dp.roundToPx()
        val drawn = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        fun lines(room: Int) = buildList<List<Placeable>> {
            for (tag in drawn) {
                val line = lastOrNull()
                if (line != null && line.sumOf { it.width + gap } + tag.width <= room) set(lastIndex, line + tag) else add(listOf(tag))
            }
        }
        fun List<Placeable>.wide() = sumOf { it.width } + gap * (size - 1)
        val least = lines(constraints.maxWidth).size
        val lines = lines(narrowest(constraints.maxWidth, drawn.maxOfOrNull { it.width } ?: 0) { lines(it).size <= least })
        val width = lines.maxOfOrNull { it.wide() } ?: 0
        val heights = lines.map { line -> line.maxOf { it.height } }
        layout(width, heights.sum() + gap * (lines.size - 1).coerceAtLeast(0)) {
            var y = 0
            lines.forEachIndexed { n, line ->
                var x = (width - line.wide()) / 2
                for (tag in line) {
                    tag.placeRelative(x, y)
                    x += tag.width + gap
                }
                y += heights[n] + gap
            }
        }
    }
}

/** The register a tag names: none for an ordinary word, or where the learner has turned registers off. */
fun Entry.registerShown(settings: Settings): Register? = register.takeIf { settings.showRegister && it != Register.Neutral }

@Composable
fun EntryDetails(
    entry: Entry,
    settings: Settings,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    /** The meanings to show: all of them, unless some are on the screen already. */
    meanings: List<String> = entry.en,
    /** Under a word in the middle of the page, as on a study card, what it means is in the middle too. */
    centred: Boolean = false,
    /** Whether to say what tells the word apart from ones often mixed up with it. */
    differences: Boolean = true,
    /** Whether to show the forms that can't be guessed, which go with the meaning. */
    forms: Boolean = true,
    /** Opens the card of another word named here. */
    onOpenEntry: ((id: String, term: String) -> Unit)? = null,
    /** Opens the page of a grammar word named here, such as « donc ». */
    onOpenGrammar: ((term: String) -> Unit)? = null,
    /** Whether this is the word's own page, which also names the regional words that point to it and links the ones it is mixed up with. */
    ownPage: Boolean = onOpenEntry != null,
    /** What the word's page has already read, so that nothing is added to it once it is open. */
    beside: WordsBeside? = null,
    /** The same for a study card, read while the question is up. */
    named: WordsNamed? = beside?.named,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (forms || meanings.isNotEmpty()) EntryMeaning(entry, settings, Modifier.fillMaxWidth(), meanings, centred)

        if (!note.isNullOrBlank()) {
            Section(stringResource(Res.string.section_my_note)) {
                Text(note, style = MaterialTheme.typography.bodyMedium)
            }
        }

        entry.definition?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        }

        fun shown(alt: Alternative) = settings.showOtherRegion || alt.region == Region.All || alt.region == settings.region
        // The section says the gender, so no tag does. « une reine » is an opposite of « un roi » too, and stands here once.
        val counterparts = entry.counterparts.filter(::shown)
        val opposites = entry.antonyms.filter { shown(it) && counterparts.none { other -> other.term == it.term } }
        // « avoir la flemme » names « ne pas avoir le goût de »: on the page of « avoir le goût de » it is an opposite.
        val listedHere = entry.variants + entry.synonyms + entry.antonyms
        val taught = (if (ownPage) beside?.taught ?: regionalWords(entry) else emptyList()).filter { (link) -> shown(link) && listedHere.none { it.card == link.card } }
        // A synonym that only names the word gives way to the line that opens its card.
        val taughtTerms = taught.mapTo(HashSet()) { it.word.term }
        val words = named ?: wordsNamed(entry) ?: WordsNamed()
        val targets = if (onOpenEntry != null) words.targets else emptyMap()
        // The learner's own region first and the other last. Each word of one region has its label.
        val listed = (entry.variants + entry.synonyms).filter { shown(it) && it.term !in taughtTerms }.map { WordBeside(it, noun = words.nouns[it.term]) }
        val synonyms = (listed + taught).sortedBy {
            when (it.word.region) {
                settings.region -> 0
                Region.All -> 1
                else -> 2
            }
        }

        if (counterparts.isNotEmpty()) {
            Section(stringResource(if (entry.gender == Gender.Feminine) Res.string.gender_masculine else Res.string.gender_feminine)) {
                counterparts.forEach { AlternativeLine(WordBeside(it.copy(gender = null), noun = words.nouns[it.term]?.copy(gender = null)), settings, onSpeak, onOpenEntry, onOpenGrammar) }
            }
        }
        if (synonyms.isNotEmpty()) {
            Section(stringResource(Res.string.section_other_ways)) {
                synonyms.forEach { AlternativeLine(it, settings, onSpeak, onOpenEntry, onOpenGrammar, targets[it.word.term]) }
            }
        }
        if (opposites.isNotEmpty()) {
            Section(stringResource(Res.string.section_opposites)) {
                opposites.forEach { AlternativeLine(WordBeside(it, noun = words.nouns[it.term]), settings, onSpeak, onOpenEntry, onOpenGrammar, targets[it.term]) }
            }
        }

        val examples = entry.examplesFor(settings.region, settings.showOtherRegion)
        if (settings.showExamples && examples.isNotEmpty()) {
            Section(stringResource(Res.string.section_examples)) {
                examples.forEach { example ->
                    ExampleQuote(example, settings, onSpeak, Modifier.padding(top = 8.dp))
                }
            }
        }

        entry.notes?.let {
            Section(stringResource(Res.string.section_notes)) {
                NoteText(fr(it), MaterialTheme.typography.bodyMedium)
            }
        }

        if (differences) DifferencesSection(entry, onOpenEntry.takeIf { ownPage }, beside?.differences.orEmpty())
    }
}

/** An example of a word: a bar in the accent colour beside the French and its translation. */
@Composable
internal fun ExampleQuote(example: Example, settings: Settings, onSpeak: (String) -> Unit, modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.Top, modifier = modifier) {
        Column(
            Modifier
                .weight(1f)
                .drawBehind { drawRect(bar, size = Size(3.dp.toPx(), size.height)) }
                .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FrenchText(
                fr(example.fr),
                ExampleStyle.copy(
                    fontFamily = LocalCardFont.current,
                    fontSize = ExampleStyle.fontSize * settings.cardTextScale,
                    lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
                ),
                answered = true,
            )
            Text(
                en(example.en),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (example.region != Region.All) RegionTag(example.region, Modifier.padding(top = 4.dp))
        }
        IconButton(onClick = { onSpeak(example.fr) }, modifier = Modifier.pastEnd(SMALL_ICON_INSET)) {
            Icon(
                Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = stringResource(Res.string.action_listen),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * What the word means, and under it the forms that can't be guessed from the headword. [onExplicitSetting] opens
 * the setting that shows its explicit meanings, null where leaving the page would end something.
 */
@Composable
fun EntryMeaning(
    entry: Entry,
    settings: Settings,
    modifier: Modifier = Modifier,
    meanings: List<String> = entry.en,
    centred: Boolean = false,
    /** Whether to show a passé composé that can't be guessed. A verb's page has it in the conjugations. */
    past: Boolean = true,
    onExplicitSetting: (() -> Unit)? = null,
    /** The forms that can't be guessed, where the page has read them. */
    inflection: Inflection? = null,
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        val align = if (centred) TextAlign.Center else TextAlign.Start
        if (meanings.isNotEmpty()) {
            val listed = meanings.joinToString("; ") { en(it) }
            // The card asked with the others. One left over would read as the whole answer.
            val all = if (meanings.size < entry.en.size) stringResource(Res.string.meaning_also, listed) else listed
            val style = MaterialTheme.typography.titleLarge
            Text(all, style = style, textAlign = align, modifier = Modifier.asTallAsLetters(all, style, balanced = centred))
        }
        ExplicitPart(entry, settings, align, onExplicitSetting)
        FormsLine(entry, settings, align, past, inflection)
    }
}

/** The explicit meanings of [entry] where the learner wants them, or else the notice of a word that needs one. */
@Composable
internal fun ExplicitPart(entry: Entry, settings: Settings, align: TextAlign, onOpenSetting: (() -> Unit)? = null) {
    if (settings.showExplicit) {
        ExplicitMeanings(entry.explicit, align)
    } else if (entry.explicitWarning) {
        ExplicitWarning(entry.explicitRegion, align, onOpenSetting)
    }
}

/** The explicit [meanings] of a word, on a line apart from its everyday ones. Nothing when it has none. */
@Composable
internal fun ExplicitMeanings(meanings: List<String>, align: TextAlign = TextAlign.Start) {
    if (meanings.isEmpty()) return
    Text(
        stringResource(Res.string.explicit_meaning, meanings.joinToString("; ") { en(it) }),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
    )
}

/** Says that a word can be vulgar without saying how, for someone who might use it unawares. */
@Composable
private fun ExplicitWarning(region: Region, align: TextAlign, onOpenSetting: (() -> Unit)?) {
    val text = stringResource(
        when (region) {
            Region.All -> Res.string.explicit_hidden
            Region.France -> Res.string.explicit_hidden_france
            Region.Quebec -> Res.string.explicit_hidden_quebec
        },
    )
    val style = MaterialTheme.typography.bodyMedium
    val colour = MaterialTheme.colorScheme.onSurfaceVariant
    if (onOpenSetting == null) {
        Text(text, style = style, color = colour, textAlign = align)
        return
    }
    Row(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.explicit_open_setting), onClick = onOpenSetting)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = style, color = colour, textAlign = align, modifier = Modifier.weight(1f, fill = false))
        Chevron()
    }
}

/** The regional words that have this one for the other region: « un char » on « une voiture ». */
@Composable
private fun regionalWords(entry: Entry): List<WordBeside> {
    val deck = appContainer().deck
    val words by produceState(emptyList<WordBeside>(), entry.id) { value = deck.taughtBeside(entry.id) }
    return words
}

/** What the word's synonyms and opposites open and how they are shown, null until it is read. */
@Composable
fun wordsNamed(entry: Entry): WordsNamed? {
    val deck = appContainer().deck
    val read by produceState<Pair<Entry, WordsNamed>?>(null, entry) { value = entry to deck.namedBeside(entry) }
    return read?.takeIf { it.first == entry }?.second
}

/**
 * What tells the word apart from the ones learners mix up with it: « savoir » and « connaître ». On the word's own page the
 * others open. It starts with those [read] already: coming back to the page, a place near its end is lost if they come later.
 */
@Composable
private fun DifferencesSection(entry: Entry, onOpenEntry: ((id: String, term: String) -> Unit)?, read: List<Pair<String, List<Entry>>>) {
    val deck = appContainer().deck
    val differences by produceState(read, entry.id) { value = deck.answers.differences(entry) }
    if (differences.isEmpty()) return
    Section(stringResource(Res.string.section_mixed_up)) {
        // A card can have four of them, which would read as one paragraph if the gap didn't grow with the text.
        Column(verticalArrangement = Arrangement.spacedBy(with(LocalDensity.current) { 8.sp.toDp() })) {
            differences.forEach { (text, others) ->
                Text(quotesInFrench(fr(text)), style = MaterialTheme.typography.bodyMedium)
                if (onOpenEntry != null) LinkChips(others.map { AppLink(LinkKind.Word, it.id, it.term) }) { onOpenEntry(it.id, it.label) }
            }
        }
    }
}

/** The forms that can't be guessed from the headword: « belle », « yeux », « il est né ». */
@Composable
private fun FormsLine(entry: Entry, settings: Settings, align: TextAlign, past: Boolean, read: Inflection?) {
    val deck = appContainer().deck
    val inflection by produceState(read, entry.id) { value = deck.answers.inflection(entry) }
    // The word as the 1990 spelling reform writes it, or as it was written before: « weekend », « boite ».
    val otherSpelling = remember(entry.id) { entry.otherSpelling() }
    val forms = inflection
    val parts = buildList {
        // « l'anglais » has its article in the headword, and no room there for the adjective's « anglaise ».
        if (entry.hasFeminineAsAdjective && settings.showArticles) add(stringResource(Res.string.forms_feminine, entry.feminine.joinToString(", ")))
        if (forms != null) {
            // A card with its feminine in the headword (« vieux/vieille ») doesn't repeat it here.
            if (forms.feminine.isNotEmpty() && entry.feminine.isEmpty()) add(stringResource(Res.string.forms_feminine, forms.feminine.joinToString(", ")))
            if (forms.invariable) add(stringResource(Res.string.forms_invariable))
            if (forms.plural.isNotEmpty()) add(stringResource(Res.string.forms_plural, forms.plural.joinToString(", ")))
            forms.beforeVowel?.let { add(stringResource(Res.string.forms_before_vowel, it)) }
            forms.pastTense?.takeIf { past }?.let { add(stringResource(Res.string.forms_past, it)) }
        }
        otherSpelling?.let { add(stringResource(Res.string.forms_also_written, fr(it))) }
    }
    if (parts.isEmpty()) return
    Text(
        parts.joinToString(" · "),
        textAlign = align,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

/** The room beside a 20 dp icon in its button. The button stands that much further out, so that the icon is in line with the page's edge. */
private val SMALL_ICON_INSET = 14.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlternativeLine(
    named: WordBeside,
    settings: Settings,
    onSpeak: (String) -> Unit,
    onOpenEntry: ((id: String, term: String) -> Unit)?,
    onOpenGrammar: ((term: String) -> Unit)?,
    /** What a tap opens, unless the word names its card itself. */
    target: AlternativeTarget? = null,
) {
    val alt = named.word
    val noun = named.noun?.takeIf { settings.showArticles }
    val said = noun?.text ?: alt.term
    val presses = remember { MutableInteractionSource() }
    val card = alt.card ?: (target as? AlternativeTarget.Card)?.id
    val onOpen: (() -> Unit)? = when {
        card != null -> onOpenEntry?.let { { it(card, alt.term) } }
        target is AlternativeTarget.Grammar -> onOpenGrammar?.let { { it(target.term) } }
        else -> null
    }
    val open = if (onOpen == null) {
        Modifier
    } else {
        Modifier.heightIn(min = 48.dp)
            .clickable(presses, LocalIndication.current, onClickLabel = stringResource(Res.string.action_open_entry), role = Role.Button, onClick = onOpen)
    }
    val style = ExampleStyle.copy(
        fontFamily = LocalCardFont.current,
        fontSize = ExampleStyle.fontSize * settings.cardTextScale,
        lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
    )
    Row(open, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (target == AlternativeTarget.Words) FrenchPhrase(fr(said), style) else WholeText(saidInFrench(fr(said)), style)
                CardTags(region = alt.region, register = alt.register.takeIf { settings.showRegister && it != Register.Neutral }, gender = alt.gender ?: noun?.gender)
            }
            named.wording?.let {
                Text(stringResource(Res.string.alternative_for, fr(it)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            alt.note?.let {
                Text(quotesInFrench(fr(it)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onOpen != null) Chevron(Modifier.padding(start = 8.dp), presses = presses)
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = { onSpeak(said) }, modifier = Modifier.pastEnd(SMALL_ICON_INSET)) {
            Icon(
                Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = stringResource(Res.string.action_listen),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
