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

package app.ouilearn.core.english

/**
 * English verbs and adjectives in their other forms, for a search: a card's meaning has the plain one,
 * "to go" for "went" and "big" for "bigger". [EnglishPlurals] has the nouns.
 */
object EnglishInflections {
    /**
     * The meanings [text] may be a form of, by its first word, so a verb brings what follows it along:
     * "went" gives "to go", "gave up" "to give up", and "I'm tired" "to be tired" and "tired". Lower case, with
     * straight apostrophes. Some of it isn't English ("bring" gives "to bre"), so compare it with whole meanings only.
     */
    fun meanings(text: String): List<String> {
        val opened = EnglishSayings.opened(text)
        val said = SUBJECT.replaceFirst(opened, "")
        val word = said.substringBefore(' ')
        val rest = said.substring(word.length)
        if (word in BE && said != text && rest.isNotEmpty()) return states(rest.trim(), ofIt = opened.startsWith("it "))
        // "I can" isn't "to can", and a card says "can".
        if (said != text && rest.isEmpty()) MODALS[word]?.let { return listOf(it) }
        val verbs = (IRREGULAR[word] ?: regular(word)).map { "to $it$rest" }
        val adjective = if (rest.isEmpty()) listOfNotNull(COMPARED[word]) else emptyList()
        // "I need" and "I'm tired", but not a word typed alone, which is a search for itself.
        val plain = if (said == text) emptyList() else listOf("to $said")
        return (verbs + adjective + plain).distinct()
    }

    /**
     * What stands after "I'm" or "it's": "tired" gives "to be tired" and "tired", "working" "to work" as well, and "a
     * teacher" "teacher". "It's late" says the time, so "to be late", which someone is, is left out [ofIt].
     */
    private fun states(state: String, ofIt: Boolean): List<String> {
        val word = state.substringBefore(' ')
        if (word in ARTICLES) return if (word == state) emptyList() else listOf(state, state.substringAfter(' '))
        val doing = if (word.endsWith("ing") && word !in DESCRIBING) regular(word).map { "to $it${state.substring(word.length)}" } else emptyList()
        return doing + (if (ofIt) emptyList() else listOf("to be $state")) + state
    }

    private fun regular(word: String): List<String> = when {
        word in NOT_FORMS || word.length < 4 -> emptyList()
        word.endsWith("ing") -> stems(word.dropLast(3)) + if (word.endsWith("ying")) listOf(word.dropLast(4) + "ie") else emptyList()
        word.endsWith("ied") -> listOf(word.dropLast(3) + "y", word.dropLast(1))
        word.endsWith("ed") -> stems(word.dropLast(2))
        word.endsWith("ies") -> listOf(word.dropLast(3) + "y", word.dropLast(1))
        word.endsWith("ss") || word.endsWith("us") || word.endsWith("is") || !word.endsWith("s") -> emptyList()
        word.endsWith("es") -> listOfNotNull(word.dropLast(1), word.dropLast(2).takeIf(EnglishPlurals::takesEs))
        else -> listOf(word.dropLast(1))
    }

    /** What a verb can be before "ed" or "ing": "walk", "lov(e)", "stop(p)". */
    private fun stems(start: String): List<String> {
        val doubled = start.length > 2 && start.last() == start[start.length - 2]
        return listOfNotNull(start, start + "e", start.dropLast(1).takeIf { doubled })
    }

    private val SUBJECT = Regex("^(?:i|you|he|she|it|we|they) (?=.)")

    private val BE = setOf("am", "is", "are", "was", "were", "be", "been", "being")

    private val MODALS = mapOf("can" to "can", "could" to "can", "must" to "must")

    private val ARTICLES = setOf("a", "an", "the")

    /** What describes someone or something rather than what they do: "it's interesting" is no search for "to interest". */
    private val DESCRIBING = setOf(
        "amazing", "amusing", "annoying", "appealing", "boring", "charming", "confusing", "convincing", "depressing", "disappointing",
        "discouraging", "disgusting", "disturbing", "embarrassing", "encouraging", "exciting", "exhausting", "fascinating", "frightening",
        "frustrating", "interesting", "irritating", "missing", "relaxing", "shocking", "starving", "stunning", "surprising", "terrifying",
        "tiring", "touching", "willing", "worrying",
    )

    /** "Seed" isn't the past of "to see", and the others are words of their own. */
    private val NOT_FORMS = setOf("seed", "news", "thanks", "besides", "always", "perhaps", "sometimes", "thing", "nothing")

    /** A verb, then the forms that no rule gives. The ones like the verb itself (put, cut) are left out. */
    private val IRREGULAR: Map<String, List<String>> = listOf(
        "arise arose arisen", "awake awoke awoken", "be am is are was were been", "bear bore borne", "beat beaten", "become became",
        "begin began begun", "bend bent", "bind bound", "bite bit bitten", "bleed bled", "blow blew blown", "break broke broken",
        "breed bred", "bring brought", "build built", "burn burnt", "buy bought", "catch caught", "choose chose chosen", "cling clung",
        "come came", "creep crept", "deal dealt", "dig dug", "do does did done", "draw drew drawn", "dream dreamt",
        "drink drank drunk", "drive drove driven", "eat ate eaten", "fall fell fallen", "feed fed", "feel felt", "fight fought",
        "find found", "flee fled", "fly flew flown", "forbid forbade forbidden", "foresee foresaw foreseen", "forget forgot forgotten",
        "forgive forgave forgiven", "freeze froze frozen", "get got gotten", "give gave given", "go goes went gone", "grind ground",
        "grow grew grown", "hang hung", "have has had", "hear heard", "hide hid hidden", "hold held", "keep kept", "kneel knelt",
        "know knew known", "lay laid", "lead led", "lean leant", "leap leapt", "learn learnt", "leave left", "lend lent",
        "light lit", "lose lost", "make made", "mean meant", "meet met", "mislead misled", "mistake mistook mistaken",
        "misunderstand misunderstood", "overcome overcame", "overhear overheard", "oversleep overslept",
        "overtake overtook overtaken", "pay paid", "prove proven", "rebuild rebuilt", "redo redid redone", "repay repaid",
        "rewrite rewrote rewritten", "ride rode ridden", "ring rang rung", "rise rose risen", "run ran", "say said",
        "see saw seen", "seek sought", "sell sold", "send sent", "sew sewn", "shake shook shaken", "shine shone", "shoot shot",
        "show shown", "shrink shrank shrunk", "sing sang sung", "sink sank sunk", "sit sat", "sleep slept", "slide slid",
        "smell smelt", "sow sown", "speak spoke spoken", "speed sped", "spell spelt", "spend spent", "spill spilt", "spin spun",
        "spit spat", "spoil spoilt", "spring sprang sprung", "stand stood", "steal stole stolen", "stick stuck", "sting stung",
        "stink stank stunk", "strike struck", "strive strove striven", "swear swore sworn", "sweep swept", "swell swollen",
        "swim swam swum", "swing swung", "take took taken", "teach taught", "tear tore torn", "tell told", "think thought",
        "throw threw thrown", "tread trod trodden", "undergo underwent undergone", "understand understood", "undertake undertook undertaken",
        "undo undid undone", "wake woke woken", "wear wore worn", "weave wove woven", "weep wept", "win won", "wind wound",
        "withdraw withdrew withdrawn", "withhold withheld", "withstand withstood", "wring wrung", "write wrote written",
    ).flatMap { line -> line.split(' ').let { verb -> verb.drop(1).map { it to verb.first() } } }.groupBy({ it.first }, { it.second })

    /**
     * "Bigger" and "biggest" for the common adjectives, which a list has to name: "corner" isn't more
     * "corn", nor "number" more "numb". "Better" and "worse" have cards of their own.
     */
    private val COMPARED: Map<String, String> = listOf(
        "angry", "big", "brave", "bright", "busy", "calm", "cheap", "clean", "clear", "clever", "close", "cold", "cool", "crazy",
        "cute", "dark", "deep", "dirty", "dry", "early", "easy", "fair", "fast", "fat", "friendly", "full", "funny", "great",
        "happy", "hard", "healthy", "heavy", "high", "hot", "hungry", "kind", "large", "late", "lazy", "light", "long", "loud",
        "low", "lucky", "mad", "narrow", "near", "new", "nice", "noisy", "old", "pale", "poor", "pretty", "proud", "quick", "quiet",
        "rare", "rich", "rough", "sad", "safe", "scary", "sharp", "short", "simple", "slim", "slow", "small", "smart", "smooth",
        "soft", "strange", "strong", "sweet", "tall", "thick", "thin", "tight", "tiny", "tough", "ugly", "warm", "weak", "wet",
        "wide", "wild", "wise", "young",
    ).flatMap { plain ->
        val start = when {
            plain.endsWith("e") -> plain.dropLast(1)
            plain.endsWith("y") && plain[plain.length - 2] !in VOWELS -> plain.dropLast(1) + "i"
            plain.length <= 4 && plain[plain.length - 2] in VOWELS && plain[plain.length - 3] !in VOWELS && plain.last() !in "wy" -> plain + plain.last()
            else -> plain
        }
        listOf("${start}er" to plain, "${start}est" to plain)
    }.toMap()

    private const val VOWELS = "aeiou"
}
