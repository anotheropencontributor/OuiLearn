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

package app.ouilearn.core.text

/** A whole number typed in figures, with its French: 4, « 1 000 », "1,000", and the ordinals « 1er », « 2e », and "3rd". */
class Figures private constructor(private val value: Long, private val ending: String) {
    private val ordinal = ending.isNotEmpty()

    /** The number written out: « quarante-sept », « un million », « deuxième ». */
    val written: String = (if (ordinal) ordinal(value) else cardinal(value)).let { if (!ordinal && value in ROUND) "un $it" else it }

    /** The IDs of the number's own cards, the closest first. Most numbers have none, and so may one listed here. */
    val cards: List<String> = if (ordinal) ordinalCards(value) else cardinalCards(value)

    /** The cards of the same number the other way: « quatrième » for « quatre », and « quatre » for « quatrième ». */
    val otherWay: List<String> = if (ordinal) cardinalCards(value) else ordinalCards(value)

    /** The IDs of the cards the number is made of, as it is said: « quarante » and « sept » for 47. */
    val parts: List<String> = partsOf(value).map(::cardOf).distinct()

    /** Its last group of figures, however it is written. Few texts have it, and a pattern takes longer to try. */
    private val lastFigures = value.toString().takeLast(3)

    private val plain = Regex("(?<![\\p{L}0-9.,-])${grouped(value)}$ending(?![\\p{L}0-9]|[.,-][0-9])")

    /** Whether [text] has this number in figures by itself: 4 is in "size 4", and not in « 49.3 » or "14". */
    fun isIn(text: String): Boolean = lastFigures in text && plain.containsMatchIn(text)

    companion object {
        private const val MILLION = 1_000_000L
        private const val MILLIARD = 1_000_000_000L
        private val ROUND = setOf(MILLION, MILLIARD)

        /** Between groups of three figures: a space, no-break or not, or an English comma. */
        private const val SPACE = "[ \u00a0\u202f,]"

        private val TYPED = Regex("(0|[1-9][0-9]{0,2}(?:$SPACE[0-9]{3}){1,3}|[1-9][0-9]{0,11})(er|re|ère|ere|e|è|ème|eme|ième|ieme|d|de|nd|nde|st|rd|th)?")

        private val UNITS = listOf(
            "zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze", "treize",
            "quatorze", "quinze", "seize", "dix-sept", "dix-huit", "dix-neuf",
        )
        private val TENS = mapOf(2 to "vingt", 3 to "trente", 4 to "quarante", 5 to "cinquante", 6 to "soixante")

        /** The number [query] is, if it is nothing else: "49.3", "5G", « 2D », and a phone number are none. */
        fun typed(query: String): Figures? {
            val text = query.trim()
            val match = TYPED.matchEntire(text.lowercase()) ?: return null
            val value = match.groupValues[1].filter { it.isDigit() }.toLong()
            val ending = match.groupValues[2]
            val fits = when (ending) {
                "" -> true
                "er", "re", "ère", "ere" -> value == 1L
                // « 2d » is « second », and "22nd" English.
                "d", "de" -> value == 2L && !text.endsWith('D')
                else -> value > 0
            }
            return if (fits) Figures(value, ending) else null
        }

        private val THOUSANDS = Regex("(?<=[0-9])(?=(?:[0-9]{3})+$)")

        /** The ordinals whose cards aren't from the word list, so that their IDs are the words alone. */
        private val HAND_WRITTEN = setOf(14L, 15L, 30L, 40L, 50L)

        /** [value] as a pattern, with or without a space between thousands. */
        private fun grouped(value: Long): String = value.toString().replace(THOUSANDS, "$SPACE?")

        /** The names of the cards that aren't their IDs, because the word has another card. */
        private val OTHER_IDS = mapOf(
            "zéro" to "lx-zero-noun", "un" to "un-one", "neuf" to "neuf-nine", "cent" to "cent-hundred", "mille" to "mille-thousand",
        )

        private fun cardOf(word: String): String = OTHER_IDS[word] ?: word

        private fun cardinalCards(n: Long): List<String> = listOf(cardOf(cardinal(n)))

        private fun ordinalCards(n: Long): List<String> = when (n) {
            0L -> emptyList()
            // As in « la première rue » and « le premier du mois ».
            1L -> listOf("lx-premier-adj", "lx-premier-noun")
            // « Second » is the other word for « deuxième ».
            2L -> listOf("lx-deuxieme-adj", "lx-second-adj")
            10L -> listOf("lx-dixieme-noun")
            in HAND_WRITTEN -> listOf(ordinal(n).replace('è', 'e'))
            else -> listOf("lx-${ordinal(n).replace('è', 'e')}-adj")
        }

        /** The words of the cards that [n] is said with, in order. */
        private fun partsOf(n: Long): List<String> = when {
            n >= MILLIARD -> partsOf(n / MILLIARD) + "milliard" + rest(n % MILLIARD)
            n >= MILLION -> partsOf(n / MILLION) + "million" + rest(n % MILLION)
            n >= 1000 -> (if (n < 2000) emptyList() else partsOf(n / 1000)) + "mille" + rest(n % 1000)
            n >= 100 -> (if (n < 200) emptyList() else partsOf(n / 100)) + "cent" + rest(n % 100)
            n < 20 -> listOf(UNITS[n.toInt()])
            else -> {
                // « Soixante-dix-sept » is « soixante-dix » and « sept », while « soixante-douze » is « soixante » and « douze ».
                val tens = if (n in 70..76 || n in 90..96) n / 10 - 1 else n / 10
                val ten = if (n % 10 == 0L) n else tens * 10
                listOf(below100(ten.toInt(), last = true)) + rest(n - ten)
            }
        }

        private fun rest(n: Long): List<String> = if (n == 0L) emptyList() else partsOf(n)

        /** The words from hundreds down. [last] is off before « mille », where « cent » and « vingt » take no « s ». */
        private fun below1000(n: Int, last: Boolean): String {
            val hundreds = n / 100
            val rest = n % 100
            val cent = when {
                hundreds == 0 -> null
                hundreds == 1 -> "cent"
                rest == 0 && last -> "${UNITS[hundreds]} cents"
                else -> "${UNITS[hundreds]} cent"
            }
            return listOfNotNull(cent, if (rest == 0 && hundreds > 0) null else below100(rest, last)).joinToString(" ")
        }

        private fun below100(n: Int, last: Boolean): String = when {
            n < 20 -> UNITS[n]
            n == 80 -> if (last) "quatre-vingts" else "quatre-vingt"
            n > 80 -> "quatre-vingt-${UNITS[n - 80]}"
            else -> {
                // Seventy goes on from sixty: « soixante-dix », « soixante et onze ».
                val ten = minOf(n / 10, 6)
                val unit = n - ten * 10
                val name = TENS.getValue(ten)
                when (unit) {
                    0 -> name
                    1, 11 -> "$name et ${UNITS[unit]}"
                    else -> "$name-${UNITS[unit]}"
                }
            }
        }

        private fun cardinal(n: Long): String {
            if (n in ROUND) return if (n == MILLION) "million" else "milliard"
            if (n < 1000) return below1000(n.toInt(), last = true)
            fun many(count: Long, name: String): String? = when (count) {
                0L -> null
                1L -> "un $name"
                else -> "${below1000(count.toInt(), last = true)} ${name}s"
            }
            val thousands = (n % MILLION / 1000).toInt()
            return listOfNotNull(
                many(n / MILLIARD, "milliard"),
                many(n % MILLIARD / MILLION, "million"),
                when (thousands) {
                    0 -> null
                    1 -> "mille"
                    else -> "${below1000(thousands, last = false)} mille"
                },
                (n % 1000).toInt().takeIf { it > 0 }?.let { below1000(it, last = true) },
            ).joinToString(" ")
        }

        private fun ordinal(n: Long): String {
            if (n == 1L) return "premier"
            val cardinal = cardinal(n)
            val stem = when {
                cardinal.endsWith("cinq") -> "${cardinal}u"
                cardinal.endsWith("neuf") -> cardinal.dropLast(1) + "v"
                cardinal.endsWith("cents") || cardinal.endsWith("vingts") || cardinal.endsWith("ions") || cardinal.endsWith("iards") -> cardinal.dropLast(1)
                else -> cardinal.removeSuffix("e")
            }
            return "${stem}ième"
        }
    }
}
