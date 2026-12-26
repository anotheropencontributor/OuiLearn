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

/** Whole sentences in English, for a search: "what is your name" for a card that has "What's your name?". */
object EnglishSayings {
    /** What is said in French, « j'ai soif », and the [card] whose page has it. */
    data class Said(val french: String, val card: String)

    /** The sayings whose French is no card of its own, but an example on the card of its main word. */
    fun said(text: String): Said? = bare(opened(text)).firstNotNullOfOrNull { SAID[it] }

    /**
     * [text] as a card may write it, without [text] itself: with its short forms opened ("I am") and closed
     * ("I'm"), and in the words the cards use for the same thing. Lower case, with straight apostrophes. The
     * cards hold them whole, so compare them with whole meanings only.
     */
    fun wordings(text: String): List<String> {
        if (' ' !in text) return emptyList()
        val open = opened(text)
        val bare = bare(open)
        return (listOf(open) + bare + listOfNotNull(bare.firstNotNullOfOrNull { SAME[it] }))
            .flatMap { listOfNotNull(it, closed(it).takeIf { short -> ' ' in short }) }.distinct() - text
    }

    /** [open] without its commas, then without "please" as well: "No, thank you", "Sit down, please". */
    private fun bare(open: String): List<String> = open.replace(",", "").let { listOf(it, it.removeSuffix(" please")) }.distinct()

    /** "What's" and "don't" in full, also typed without the apostrophe where that is no other word. */
    internal fun opened(text: String): String =
        if (' ' !in text && '\'' !in text) text else text.split(' ').joinToString(" ") { word ->
            OPENED[word] ?: ENDINGS.firstOrNull { (short, _) -> word.endsWith(short) && word.length > short.length }
                ?.let { (short, full) -> if (short == "'s" && word.dropLast(2) !in BEFORE_IS) word else word.dropLast(short.length) + full }
            ?: word
        }

    private fun closed(open: String): String = CLOSED.fold(open) { text, (full, short) -> text.replace(full, short) }

    private val OPENED = mapOf(
        "can't" to "cannot", "won't" to "will not", "im" to "i am", "ive" to "i have", "whats" to "what is", "wheres" to "where is",
        "hows" to "how is", "thats" to "that is", "dont" to "do not", "doesnt" to "does not", "didnt" to "did not", "isnt" to "is not",
        "cant" to "cannot", "youre" to "you are",
    )
    private val ENDINGS = listOf("n't" to " not", "'m" to " am", "'re" to " are", "'ve" to " have", "'ll" to " will", "'d" to " would", "'s" to " is")

    /** After other words "'s" is mostly an owner: "Victoria's". */
    private val BEFORE_IS = setOf("it", "he", "she", "that", "there", "here", "what", "where", "who", "how", "when", "everything")

    private val CLOSED = listOf(
        "\\bcannot\\b" to "can't", "\\bwill not\\b" to "won't", "\\b(do|does|did|is|are|was|were|would|could|should|have|has) not\\b" to "$1n't",
        "\\bi am\\b" to "i'm", "\\b(you|we|they) are\\b" to "$1're", "\\b(it|he|she|that|there|here|what|where|who|how) is\\b" to "$1's",
        "\\b(i|you|he|she|we|they) will\\b" to "$1'll", "\\b(i|you|he|she|we|they) would\\b" to "$1'd",
    ).map { (full, short) -> Regex(full) to short }

    /** What a card says, opened, and the other ways to say it that learners type. */
    internal val SAME: Map<String, String> = mapOf(
        "how much is it" to "how much does it cost|how much is this|how much is that|how much does this cost|how much does that cost",
        "what does that mean" to "what does it mean|what does this mean",
        "how are you" to "how are you doing|how have you been",
        "could you repeat that, please" to "can you repeat|can you repeat that|can you repeat that please|can you repeat please|could you repeat|" +
            "could you repeat that|could you repeat that please|could you repeat please|can you say that again|could you say that again|please repeat",
        "can you speak more slowly" to "can you speak slower|can you speak slowly|could you speak more slowly|could you speak slower|please speak slowly|" +
            "please speak more slowly|speak more slowly|speak slowly|can you slow down",
        "how do you spell that" to "how do you spell it|how do you spell this|how is it spelled",
        "how is it pronounced" to "how do you pronounce it|how do you pronounce this|how do you pronounce that",
        "do you take cards" to "do you accept cards|can i pay by card|can i pay with a card",
        "the bill, please" to "the bill please|can i have the bill|can i have the bill please|could i have the bill|could i have the bill please",
        "the check, please" to "the check please|can i have the check|can i have the check please|could i have the check|could i have the check please",
        "just a moment" to "just a minute|one moment|one moment please|wait a minute|wait a moment",
        "it is a pity" to "that is a pity|what a pity|it is a shame|what a shame",
        "merry christmas and happy holidays" to "merry christmas|happy christmas|happy holidays",
        "nice to meet you" to "pleased to meet you|good to meet you",
        "are you joking" to "are you kidding",
        "you are joking" to "you are kidding",
        "good morning" to "good afternoon",
        "i do not mind" to "i do not care",
        "to be afraid of" to "i am afraid|i am scared|i am frightened",
        "to look forward" to "i am excited",
        "thank you very much" to "thanks very much|many thanks",
        "where are the toilets" to "where is the toilet|where is the restroom|where is the washroom|where is the loo",
        "what day is it" to "what day is it today",
        "can you help me" to "could you help me|can you help me please|help me please",
        "i have to go" to "i must go|i need to go|i have to leave|i must be going",
        "have fun" to "have a good time",
        "sorry i am late" to "i am sorry i am late|sorry for being late",
        "are you ok" to "are you okay|are you all right|are you alright",
        "i will be right back" to "be right back|i will be back in a minute",
        "i am joking" to "just kidding|i am just kidding|i am just joking|only joking",
        "it is my treat" to "my treat|this is on me",
        "you too" to "same to you",
    ).flatMap { (card, others) -> others.split('|').map { it to card } }.toMap()

    /** By what is typed in English, opened. A test checks that the page of the card has the French. */
    internal val SAID: Map<String, Said> = listOf(
        Said("je n'ai plus faim", "lx-rassasie-adj") to "i am full",
        Said("j'ai soif", "lx-soif-noun") to "i am thirsty",
        Said("je m'ennuie", "lx-ennuyer-verb") to "i am bored",
        Said("j'ai besoin d'aide", "lx-aide-noun") to "i need help",
        Said("il pleut", "lx-pleuvoir-verb") to "it is raining",
        Said("il neige", "lx-neiger-verb") to "it is snowing",
        Said("attends-moi !", "lx-attendre-verb") to "wait for me",
        Said("ne bouge pas !", "lx-bouger-verb") to "do not move",
        Said("laisse-moi tranquille", "laisser-tranquille") to "leave me alone",
    ).flatMap { (said, typed) -> typed.split('|').map { it to said } }.toMap()
}
