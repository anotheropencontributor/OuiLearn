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

package app.ouilearn.core

import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Fsrs
import app.ouilearn.core.srs.Memory
import app.ouilearn.core.srs.Rating
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Checks the scheduler against py-fsrs 6.3.4 with fuzz off. Each line of [REFERENCE] is one review:
 * sequence, desired retention, minutes since the previous review, rating, then the state, step,
 * stability, difficulty and due time (epoch ms) py-fsrs gave. Every sequence starts with a new card
 * at [START]. Reviews are whole days or minutes apart, since py-fsrs counts elapsed days in whole days.
 */
class FsrsReferenceTest {
    @Test
    fun matchesReferenceImplementation() {
        val rows = REFERENCE.trim().lines().map { it.trim().split(" ") }
        var sequence = -1
        var memory = Memory()
        var time = START
        var fsrs = Fsrs(enableFuzz = false)
        for (row in rows) {
            val id = row[0].toInt()
            if (id != sequence) {
                sequence = id
                memory = Memory()
                time = START
                fsrs = Fsrs(desiredRetention = row[1].toDouble(), enableFuzz = false)
            }
            time += row[2].toLong().minutes.inWholeMilliseconds
            val rating = Rating.entries.first { it.grade == row[3].toInt() }
            memory = fsrs.review(memory, rating, time).memory
            val where = "sequence $id, review at +${row[2]} min rated $rating"
            assertEquals(CardState.valueOf(row[4]), memory.state, where)
            assertEquals(row[5].toInt(), memory.step, where)
            assertClose(row[6].toDouble(), memory.stability, "stability, $where")
            assertClose(row[7].toDouble(), memory.difficulty, "difficulty, $where")
            assertEquals(row[8].toLong(), memory.due, "due, $where")
        }
    }

    @Test
    fun hardWithinADayNeverLowersStability() {
        val fsrs = Fsrs(enableFuzz = false)
        val first = fsrs.review(Memory(), Rating.Hard, START).memory
        val again = fsrs.review(first, Rating.Hard, START + 6.minutes.inWholeMilliseconds).memory
        assertTrue(again.stability >= first.stability, "${again.stability} < ${first.stability}")
        val review = Memory(state = CardState.Review, stability = 5.0, difficulty = 6.0, lastReview = START, due = START)
        val sameDay = fsrs.review(review, Rating.Hard, START + 60.minutes.inWholeMilliseconds).memory
        assertTrue(sameDay.stability >= 5.0, "${sameDay.stability}")
    }

    @Test
    fun fuzzCoversTheReferenceRange() {
        // Easy on a new card gives stability 8.2956, so 8 days before fuzz. py-fsrs fuzzes 8 days to 6..10.
        val seen = HashSet<Long>()
        val fsrs = Fsrs(random = Random(1))
        repeat(500) { seen += fsrs.review(Memory(), Rating.Easy, START).interval.inWholeDays }
        assertEquals((6L..10L).toSet(), seen)
    }

    private fun assertClose(expected: Double, actual: Double, message: String) =
        assertTrue(abs(expected - actual) <= 1e-9 * maxOf(1.0, abs(expected)), "$message: expected $expected, was $actual")

    private companion object {
        const val START = 1_700_000_000_000L

        const val REFERENCE = """
            0 0.9 0 3 Learning 1 2.3065 2.118103970459016 1700000600000
            0 0.9 10 3 Review 0 2.3065 2.111214235785395 1700173400000
            0 0.9 2880 3 Review 0 10.971048263078135 2.1043313908464483 1701123800000
            0 0.9 7200 3 Review 0 30.154823973125982 2.0974554287524403 1703197400000
            0 0.9 20160 3 Review 0 75.4340405023597 2.0905863426205262 1708295000000
            0 0.9 57600 3 Review 0 183.92966040842964 2.083724125574744 1721168600000
            1 0.9 0 1 Learning 0 0.212 6.4133 1700000060000
            1 0.9 1 1 Learning 0 0.08335671711031604 8.806304468856837 1700000120000
            1 0.9 1 3 Learning 1 0.10314065007785231 8.792726533684817 1700000720000
            1 0.9 10 3 Review 0 0.12584423732556518 8.77916217644797 1700087120000
            1 0.9 1440 2 Review 0 0.5186289409207634 9.174779330980423 1700173520000
            1 0.9 4320 4 Review 0 3.3967308177582667 8.884257407974093 1700605520000
            1 0.9 12960 1 Relearning 0 0.8296016380432398 9.618491366347548 1701124520000
            1 0.9 10 3 Review 0 0.8824602155144208 9.604101244278038 1701210920000
            1 0.9 5760 3 Review 0 2.525162321095006 9.589725512330597 1701729320000
            2 0.9 0 4 Review 0 8.2956 1.0 1700691200000
            2 0.9 11520 3 Review 0 38.90514998232684 1.0 1704060800000
            2 0.9 28800 2 Review 0 80.03185926910517 4.010608969296839 1709331200000
            2 0.9 43200 1 Relearning 0 3.202561611462366 8.016556265363716 1705011800000
            2 0.9 10 1 Relearning 0 1.0532061814236775 9.333283901139287 1705012400000
            2 0.9 10 3 Review 0 1.102856917270965 9.319178986534986 1705098800000
            2 0.9 2880 3 Review 0 2.5617667565563345 9.305088176845288 1705444400000
            3 0.9 0 2 Learning 0 1.2931 5.112170705601056 1700000330000
            3 0.9 6 2 Learning 0 1.2931 6.7404595108297 1700000690000
            3 0.9 10 3 Learning 1 1.3358997622047517 6.728947420615708 1700001560000
            3 0.9 4320 3 Review 0 6.2741632818645865 6.717446842491931 1700778560000
            3 0.9 0 3 Review 0 6.2741632818645865 6.705957764946278 1700778560000
            4 0.9 0 3 Learning 1 2.3065 2.118103970459016 1700000600000
            4 0.9 10 3 Review 0 2.3065 2.111214235785395 1700173400000
            4 0.9 1440 1 Relearning 0 0.5714134771596958 7.392238132342694 1700087600000
            4 0.9 10 2 Relearning 0 0.5714134771596958 8.254074519842886 1700088500000
            4 0.9 10 3 Review 0 0.6229171551771583 8.24104881461988 1700174600000
            4 0.9 1440 1 Relearning 0 0.2212717602047339 9.407073075530453 1700175200000
            4 0.9 10 3 Review 0 0.2567538794029277 9.39289437175176 1700261600000
            4 0.9 2880 2 Review 0 0.7677790886971402 9.58220336214338 1700434400000
            4 0.9 60 2 Review 0 0.7677790886971402 9.70787549176429 1700438000000
            4 0.9 4320 3 Review 0 2.0300368414464525 9.693395985569362 1700783600000
            5 0.9 0 4 Review 0 8.2956 1.0 1700691200000
            5 0.9 43200 3 Review 0 76.65210566119335 1.0 1709244800000
            5 0.9 288000 3 Review 0 444.31369301482835 1.0 1758233600000
            5 0.9 576000 4 Review 0 1949.159345161134 1.0 1922825600000
            5 0.9 2880000 3 Review 0 4976.952136263719 1.0 2357244800000
            5 0.9 7200000 4 Review 0 17177.96976759031 1.0 3843411200000
            6 0.8 0 3 Learning 1 2.3065 2.118103970459016 1700000600000
            6 0.8 10 3 Review 0 2.3065 2.111214235785395 1700691800000
            6 0.8 4320 3 Review 0 13.835840133660218 2.1043313908464483 1704234200000
            6 0.8 10080 2 Review 0 29.092136151986477 4.743715608383524 1709159000000
            6 0.8 21600 3 Review 0 62.75329192634804 4.734200262071979 1720131800000
            7 0.97 0 3 Learning 1 2.3065 2.118103970459016 1700000600000
            7 0.97 10 3 Review 0 2.3065 2.111214235785395 1700087000000
            7 0.97 1440 3 Review 0 7.319186097840142 2.1043313908464483 1700259800000
            7 0.97 4320 3 Review 0 19.846984845265304 2.0974554287524403 1700691800000
            7 0.97 8640 1 Relearning 0 1.8482134640211152 7.387715706030851 1700865200000
            7 0.97 10 3 Review 0 1.8650350300178802 7.375556359621658 1700951600000
        """
    }
}
