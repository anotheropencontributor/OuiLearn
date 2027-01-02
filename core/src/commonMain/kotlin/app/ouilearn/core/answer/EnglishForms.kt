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

package app.ouilearn.core.answer

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.english.EnglishSpelling

/** The ways to write one English answer that make no difference on a given card. */
internal class EnglishForms(entry: Entry) {
    private val phrase = entry.type != EntryType.Word && entry.type != EntryType.Sentence
    private val several = entry.type != EntryType.Word

    /** « Il est temps de + infinitif » is "it's time", "it's time to", or "it's time to do". */
    private val beforeVerb = phrase && "infinitif" in entry.term

    /** « C'est » and « ça » are each "it's", "that's", and "this is". */
    private val pointing = several && POINTING.containsMatchIn(entry.term.lowercase())

    /**
     * [text], in lower case and without its punctuation, under the spellings that count as the same:
     * regional words, contractions, "everybody" for "everyone", "red as" for "as red as", and words
     * written together, apart, or with a hyphen.
     */
    fun keys(text: String): Set<String> {
        val spelled = EnglishSpelling.canonical(text)
        // "Flat mate" and "flatmate" are alike only while "flat" isn't yet an "apartment".
        return setOf(spelled, EnglishSpelling.sameRegion(spelled)).flatMap { EnglishSpelling.spelledOut(it) + it }.mapTo(mutableSetOf()) { reading ->
            var words = reading.replace('-', ' ')
            for ((written, same) in SAME) words = words.replace(written, same)
            if (several) for ((written, same) in SAME_IN_A_PHRASE) words = words.replace(written, same)
            if (pointing) words = words.replace(THAT_IS, "it is ")
            joined(EnglishSpelling.stripLead(words.replace(SPACES, " ").trim()))
        }
    }

    /**
     * Whether [typed] is [accepted] but for the small word a construction or an expression ends in:
     * "to decide" for "to decide to", "to like to" for "to like doing". Both in lower case, without
     * their punctuation. "To be sure" or "in order" alone would be another meaning or none.
     */
    fun sameButForTheEnd(typed: String, accepted: String): Boolean {
        if (!phrase) return false
        val a = splitEnd(typed, ADDED_END)
        val b = splitEnd(accepted, DROPPED_END)
        if (a == null && b == null) return false
        if (a != null && b != null) {
            if (!alike(a.first, b.first)) return false
            // "To love to" is "to love doing", but "to stop to" isn't "to stop doing", nor "the point of" "the point that".
            return a.second.startsWith("to") == b.second.startsWith("to") ||
                (a.second != "that" && b.second in VERB_ENDS && a.first.substringAfterLast(' ') !in TWO_WAYS)
        }
        if (b != null) return alike(typed, b.first)
        // "In addition" isn't "in addition to": only a verb takes a "to" its card doesn't have.
        val another = a!!.second.startsWith("to") && a.first.substringAfterLast(' ') in TWO_WAYS || a.second in VERB_ENDS - "doing" && !beforeVerb && !accepted.startsWith("to ")
        return !another && alike(a.first, accepted)
    }

    private fun alike(a: String, b: String) = keys(a).let { found -> keys(b).any { it in found } }

    private fun splitEnd(text: String, ends: Regex): Pair<String, String>? {
        val end = ends.find(text) ?: return null
        val rest = text.substring(0, end.range.first)
        val bare = rest.removePrefix("to ")
        val whole = when {
            bare in ENDS_AS_ITS_OWN -> true
            // "Because" is not "because of", nor "in case" "in case of".
            end.value.endsWith(" of") || end.value.endsWith(" for") -> bare != rest || rest.startsWith("what's the ")
            else -> ' ' in rest
        }
        return if (whole && bare !in UNFINISHED && bare.substringAfterLast(' ') !in UNFINISHED_END) rest to end.value.trim() else null
    }

    /**
     * Whether [typed] is the right word in another form: the other number ("dogs" for "dog",
     * "child" for "children", "kids" for "child"), or a verb's -ing form for its infinitive.
     */
    fun otherForm(typed: String, accepted: String): Boolean {
        val a = EnglishSpelling.stripLead(EnglishSpelling.canonical(typed)).split(' ')
        val b = EnglishSpelling.stripLead(EnglishSpelling.canonical(accepted)).split(' ')
        if (a.size != b.size) return false
        val changed = a.indices.filter { a[it] != b[it] }
        val i = changed.singleOrNull() ?: return false
        // "Glass" is no form of "glasses" (« lunettes »).
        val number = b[i] !in OTHER_WORD_IN_PLURAL && singulars(a[i]).any { it in singulars(b[i]) || (a.size == 1 && EnglishSpelling.sameAnswer(it, b[i])) }
        return number || (i == 0 && accepted.startsWith("to ") && a[0] in ingForms(b[0]))
    }

    private fun singulars(word: String): Set<String> = buildSet {
        add(word)
        IRREGULAR_PLURALS[word]?.let(::add)
        if (word.length < 4 || word.endsWith("ss")) return@buildSet
        if (word.endsWith("s")) add(word.dropLast(1))
        if (word.endsWith("es")) add(word.dropLast(2))
        if (word.endsWith("ies")) add(word.dropLast(3) + "y")
        if (word.endsWith("ves")) {
            add(word.dropLast(3) + "f")
            add(word.dropLast(3) + "fe")
        }
    }

    private fun ingForms(verb: String): Set<String> = buildSet {
        add(verb + "ing")
        add(verb + verb.last() + "ing")
        if (verb.endsWith("e")) add(verb.dropLast(1) + "ing")
        if (verb.endsWith("ie")) add(verb.dropLast(2) + "ying")
    }

    companion object {
        /**
         * [text], in lower case, as the search looks up a whole answer: in one spelling, without its "to" or article,
         * and with "hair dryer" and "hair-dryer" written as "hairdryer".
         */
        fun searchKey(text: String): String =
            joined(EnglishSpelling.stripLead(EnglishSpelling.canonical(text).replace('-', ' ').replace(SPACES, " ").trim()))

        private fun joined(words: String): String {
            val apart = words.replace("'", "")
            val together = apart.replace(" ", "")
            // The spaces stay where the word written together is another word: "over time" isn't "overtime".
            return if (together in OTHER_WORD_TOGETHER) apart else together
        }

        private val SPACES = Regex("\\s+")
        private val POINTING = Regex("^(?:c'est|ce n'est|ça|cela|ceci|ce sont)(?!\\p{L}|-à-dire)")
        private val THAT_IS = Regex("^(?:that|this) is ")

        private val SAME = listOf(
            Regex("\\bcan not\\b") to "cannot",
            Regex("\\bevery ?body\\b") to "everyone",
            Regex("\\bany ?body\\b") to "anyone",
            Regex("\\bsomebody\\b") to "someone",
            Regex("\\bnobody\\b") to "no one",
            Regex("\\b(?:sth|smth)\\b") to "something",
            Regex("\\b(?:sb|smb)\\b") to "someone",
            Regex("\\btee ?shirt") to "t shirt",
            Regex("^to not\\b") to "not to",
            // "As red as a beetroot", or "red as a beetroot".
            Regex("^((?:to be )?)as (?=\\w+ as\\b)") to "$1",
        )
        private val SAME_IN_A_PHRASE = listOf(
            // "I must" and "I have to" are one, but "you must not" isn't "you don't have to".
            Regex("\\b(have|has) got\\b") to "$1",
            Regex("(?<!not )\\b(?:have|has) to\\b") to "must",
            Regex("\\b(say|says|said|think|know|hope|sure|afraid|believe|find) that\\b(?=.)") to "$1",
        )

        /** What the words together make, where it is another word than the two apart. */
        private val OTHER_WORD_TOGETHER = setOf(
            "overtime", "beat", "mayor", "dragon", "reform", "already", "altogether", "maybe", "apart", "ahead", "sometime",
            "sometimes", "nowhere", "roundabout", "into", "onto", "away", "alone", "along", "allowed", "notable", "together",
        )

        private val DROPPED_END = Regex(" (?:to do|to|that|doing|do|of|for)$")
        /** "To look for" isn't "to look", so "of" and "for" aren't let off when the card doesn't have them. */
        private val ADDED_END = Regex(" (?:to do|to|that|doing|do)$")
        private val VERB_ENDS = setOf("to do", "to", "doing", "do")
        private val ENDS_AS_ITS_OWN = setOf("a lot", "watch out", "lots", "loads", "plenty", "provided", "supposing", "assuming")
        private val UNFINISHED_END = setOf(
            "to", "of", "in", "on", "by", "from", "at", "with", "so", "as", "but", "not", "and", "a", "the", "is", "has", "just",
            "only", "usually", "sometimes", "nearly", "almost", "without", "while", "before", "after", "how", "up", "for", "nevertheless", "than", "quarter",
        )
        private val UNFINISHED = setOf(
            "have", "be", "do", "go", "get", "mean", "come", "happen", "be used", "get used", "be about", "be going", "settle", "make",
            "keep", "go on", "pass", "think", "be sure", "be sick", "be called", "be able", "in order", "having said", "so much", "you have",
            "you need", "i have", "end up", "get back", "look", "be made", "be meant", "speak ill", "make light", "the fact", "for all",
            "such a", "be capable", "be part", "be short", "it's easy", "have got", "in addition", "in contrast", "just like", "fall", "resort", "be good",
            "be born", "be there", "have a lot", "have plenty", "have enough", "have too much", "have something", "have things", "have everything",
        )
        private val TWO_WAYS = setOf("stop", "remember", "forget", "quit")

        private val OTHER_WORD_IN_PLURAL = setOf("glasses", "customs", "goods", "means", "news")
        private val IRREGULAR_PLURALS = mapOf(
            "men" to "man", "women" to "woman", "children" to "child", "people" to "person", "feet" to "foot", "teeth" to "tooth",
            "mice" to "mouse", "geese" to "goose", "oxen" to "ox", "lice" to "louse",
        )
    }
}
