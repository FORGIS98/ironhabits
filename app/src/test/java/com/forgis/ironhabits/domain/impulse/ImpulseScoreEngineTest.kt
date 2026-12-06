package com.forgis.ironhabits.domain.impulse

import com.forgis.ironhabits.domain.impulse.ImpulseDirection.NEGATIVE
import com.forgis.ironhabits.domain.impulse.ImpulseDirection.POSITIVE
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine.INITIAL_SCORE
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine.MAX_SCORE
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine.MIN_SCORE
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel.BRIGHT_BLUE
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel.DARK_RED
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel.GREEN
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel.LIGHT_BLUE
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel.ORANGE
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel.RED
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel.YELLOW
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

private const val EPS = 1e-3

private val CREATED = LocalDate.of(2026, 11, 1)

private fun habit(polarity: ImpulsePolarity, createdOn: LocalDate = CREATED) =
    ImpulseHabit(1, "h", null, polarity, createdOn, 0)

/** A tap on [day] at [hour]:00 UTC. */
private fun tap(direction: ImpulseDirection, day: LocalDate = CREATED, hour: Int = 12): ImpulseTap =
    ImpulseTap(direction, day.atTime(hour, 0).toInstant(ZoneOffset.UTC))

private fun steps(direction: ImpulseDirection, n: Int, from: Double = INITIAL_SCORE): Double =
    (1..n).fold(from) { s, _ -> ImpulseScoreEngine.step(s, direction) }

private fun level(score: Double) = ImpulseScoreLevel.of(score)

class ImpulseScoreEngineTest {

    @Nested
    inner class Formula {
        @Test
        fun `a step is 0,9747 to the power of the current score`() {
            assertEquals(1.0, ImpulseScoreEngine.stepSize(0.0))
            assertEquals(0.5797, ImpulseScoreEngine.stepSize(MAX_SCORE), 1e-3)
            assertEquals(3.3578, ImpulseScoreEngine.stepSize(MIN_SCORE), 1e-3)
            assertEquals(5.0 + Math.pow(0.9747, 5.0), ImpulseScoreEngine.step(5.0, POSITIVE), 1e-12)
            assertEquals(-5.0 - Math.pow(0.9747, -5.0), ImpulseScoreEngine.step(-5.0, NEGATIVE), 1e-12)
        }

        @Test
        fun `steps are clamped to the score range`() {
            assertEquals(MAX_SCORE, ImpulseScoreEngine.step(21.0, POSITIVE))
            assertEquals(MIN_SCORE, ImpulseScoreEngine.step(-46.0, NEGATIVE))
            assertEquals(MAX_SCORE, ImpulseScoreEngine.step(MAX_SCORE, POSITIVE))
            assertEquals(MIN_SCORE, ImpulseScoreEngine.step(MIN_SCORE, NEGATIVE))
        }

        @Test
        fun `taps are applied in order`() {
            val plusThenMinus = ImpulseScoreEngine.applyTaps(0.0, listOf(tap(POSITIVE, hour = 9), tap(NEGATIVE, hour = 10)))
            val minusThenPlus = ImpulseScoreEngine.applyTaps(0.0, listOf(tap(NEGATIVE, hour = 9), tap(POSITIVE, hour = 10)))
            assertEquals(ImpulseScoreEngine.step(1.0, NEGATIVE), plusThenMinus)
            assertEquals(ImpulseScoreEngine.step(-1.0, POSITIVE), minusThenPlus)
            assertNotEquals(plusThenMinus, minusThenPlus, "The formula is not linear")
        }
    }

    @Nested
    inner class Levels {
        @Test
        fun `boundaries are contiguous with -1 orange and +1 green`() {
            assertEquals(DARK_RED, level(MIN_SCORE))
            assertEquals(DARK_RED, level(-20.0001))
            assertEquals(RED, level(-20.0))
            assertEquals(RED, level(-10.0001))
            assertEquals(ORANGE, level(-10.0))
            assertEquals(ORANGE, level(-1.0))
            assertEquals(YELLOW, level(-0.9999))
            assertEquals(YELLOW, level(0.0))
            assertEquals(YELLOW, level(0.9999))
            assertEquals(GREEN, level(1.0))
            assertEquals(GREEN, level(4.9999))
            assertEquals(LIGHT_BLUE, level(5.0))
            assertEquals(LIGHT_BLUE, level(9.9999))
            assertEquals(BRIGHT_BLUE, level(10.0))
            assertEquals(BRIGHT_BLUE, level(MAX_SCORE))
        }

        @Test
        fun `levels are ordered worst to best`() {
            val scores = generateSequence(MIN_SCORE) { it + 0.01 }.takeWhile { it <= MAX_SCORE }.toList()
            assertTrue(scores.map(::level).zipWithNext().all { (a, b) -> a <= b })
            assertEquals(ImpulseScoreLevel.entries.toSet(), scores.map(::level).toSet())
        }
    }

    @Nested
    inner class PositiveProgression {
        @Test
        fun `first tap leaves yellow for green at exactly 1`() {
            assertEquals(YELLOW, level(INITIAL_SCORE))
            assertEquals(1.0, steps(POSITIVE, 1))
            assertEquals(GREEN, level(steps(POSITIVE, 1)))
        }

        @Test
        fun `six taps reach light blue`() {
            assertEquals(GREEN, level(steps(POSITIVE, 5)))
            assertEquals(5.644, steps(POSITIVE, 6), EPS)
            assertEquals(LIGHT_BLUE, level(steps(POSITIVE, 6)))
        }

        @Test
        fun `twelve taps reach bright blue`() {
            assertEquals(LIGHT_BLUE, level(steps(POSITIVE, 11)))
            assertEquals(10.567, steps(POSITIVE, 12), EPS)
            assertEquals(BRIGHT_BLUE, level(steps(POSITIVE, 12)))
        }

        @Test
        fun `saturates at the ceiling`() {
            val scores = (1..60).runningFold(0.0) { s, _ -> ImpulseScoreEngine.step(s, POSITIVE) }
            assertTrue(scores.zipWithNext().all { (a, b) -> b >= a })
            assertTrue(scores.all { it <= MAX_SCORE })
            assertEquals(MAX_SCORE, scores.last())
        }
    }

    @Nested
    inner class NegativeRegression {
        @Test
        fun `first tap leaves yellow for orange at exactly -1`() {
            assertEquals(-1.0, steps(NEGATIVE, 1))
            assertEquals(ORANGE, level(steps(NEGATIVE, 1)))
        }

        @Test
        fun `nine taps reach red`() {
            assertEquals(ORANGE, level(steps(NEGATIVE, 8)))
            assertEquals(-10.066, steps(NEGATIVE, 9), EPS)
            assertEquals(RED, level(steps(NEGATIVE, 9)))
        }

        @Test
        fun `sixteen taps reach dark red`() {
            assertEquals(RED, level(steps(NEGATIVE, 15)))
            assertEquals(-20.160, steps(NEGATIVE, 16), EPS)
            assertEquals(DARK_RED, level(steps(NEGATIVE, 16)))
        }

        @Test
        fun `saturates at the floor`() {
            val scores = (1..40).runningFold(0.0) { s, _ -> ImpulseScoreEngine.step(s, NEGATIVE) }
            assertTrue(scores.zipWithNext().all { (a, b) -> b <= a })
            assertTrue(scores.all { it >= MIN_SCORE })
            assertEquals(MIN_SCORE, scores.last())
        }
    }

    /**
     * Undo deletes the tap and the score is recomputed from the remaining taps, which reproduces the
     * previous value bit for bit (exact `assertEquals`, no tolerance).
     */
    @Nested
    inner class Undo {
        private val today = CREATED.plusDays(10)
        private val h = habit(ImpulsePolarity.BIDIRECTIONAL)
        private val lastClosed = ImpulseDaySnapshot(today.minusDays(1), 0, 0, 3.7)

        @Test
        fun `stepping back with the inverse tap would drift`() {
            val plusMinus = ImpulseScoreEngine.step(ImpulseScoreEngine.step(3.7, POSITIVE), NEGATIVE)
            assertNotEquals(3.7, plusMinus)
        }

        @Test
        fun `undoing the last tap restores the exact previous score`() {
            val taps = mutableListOf<ImpulseTap>()
            val history = mutableListOf(ImpulseScoreEngine.currentScore(h, today, lastClosed, taps))
            listOf(POSITIVE, POSITIVE, NEGATIVE, POSITIVE, NEGATIVE, NEGATIVE, POSITIVE).forEachIndexed { i, d ->
                taps += tap(d, today, hour = 8 + i)
                history += ImpulseScoreEngine.currentScore(h, today, lastClosed, taps)
            }
            while (taps.isNotEmpty()) {
                taps.removeAt(taps.lastIndex)
                history.removeAt(history.lastIndex)
                assertEquals(history.last(), ImpulseScoreEngine.currentScore(h, today, lastClosed, taps))
            }
            assertEquals(3.7, ImpulseScoreEngine.currentScore(h, today, lastClosed, taps))
        }

        @Test
        fun `undoing the only tap of the day restores the idle close as well`() {
            val positiveOnly = habit(ImpulsePolarity.POSITIVE_ONLY)
            val idle = ImpulseScoreEngine.closeDay(3.7, emptyList(), positiveOnly.polarity, skipIdleStep = false)
            val active = ImpulseScoreEngine.closeDay(3.7, listOf(tap(POSITIVE, today)), positiveOnly.polarity, skipIdleStep = false)
            assertEquals(ImpulseScoreEngine.step(3.7, POSITIVE), active, "Active day: no penalty on close")
            // After the undo the day has no taps again, so it closes with the penalty, exactly.
            assertEquals(ImpulseScoreEngine.step(3.7, NEGATIVE), idle)
        }
    }

    @Nested
    inner class IdleDays {
        private fun replayIdle(polarity: ImpulsePolarity, days: Long, seed: Double = INITIAL_SCORE): List<ImpulseDaySnapshot> {
            // Start the day after creation, so no day is a fresh start.
            val from = CREATED.plusDays(1)
            return ImpulseScoreEngine.replay(habit(polarity), from, from.plusDays(days - 1), seed, emptyMap(), emptySet())
        }

        @Test
        fun `bidirectional habits never move on their own`() {
            assertTrue(replayIdle(ImpulsePolarity.BIDIRECTIONAL, 60).all { it.score == INITIAL_SCORE })
            assertTrue(replayIdle(ImpulsePolarity.BIDIRECTIONAL, 60, seed = -12.34).all { it.score == -12.34 })
            assertTrue(replayIdle(ImpulsePolarity.BIDIRECTIONAL, 60, seed = 8.5).all { it.score == 8.5 })
        }

        @Test
        fun `positive-only habit left alone for two weeks falls into red, then dark red, then the floor`() {
            val scores = replayIdle(ImpulsePolarity.POSITIVE_ONLY, 40).map { it.score }
            assertEquals(-1.0, scores[0])
            assertEquals(ORANGE, level(scores[7]))
            assertEquals(RED, level(scores[8]), "Red after 9 idle days")
            assertEquals(-17.005, scores[13], EPS)
            assertEquals(RED, level(scores[13]), "Two weeks idle")
            assertEquals(DARK_RED, level(scores[15]), "Dark red after 16 idle days")
            assertEquals(MIN_SCORE, scores.last())
        }

        @Test
        fun `positive-only habit done every day climbs to bright blue with no penalty`() {
            val from = CREATED.plusDays(1)
            val taps = (0L until 12L).associate { from.plusDays(it) to listOf(tap(POSITIVE, from.plusDays(it))) }
            val scores = ImpulseScoreEngine.replay(habit(ImpulsePolarity.POSITIVE_ONLY), from, from.plusDays(11), 0.0, taps, emptySet())
                .map { it.score }
            assertEquals(steps(POSITIVE, 6), scores[5], 1e-12)
            assertEquals(LIGHT_BLUE, level(scores[5]))
            assertEquals(BRIGHT_BLUE, level(scores[11]))
        }

        @Test
        fun `negative-only habit climbs on clean days to light blue in 6 and bright blue in 12`() {
            val scores = replayIdle(ImpulsePolarity.NEGATIVE_ONLY, 60).map { it.score }
            assertEquals(1.0, scores[0])
            assertEquals(GREEN, level(scores[4]))
            assertEquals(5.644, scores[5], EPS)
            assertEquals(LIGHT_BLUE, level(scores[5]))
            assertEquals(10.567, scores[11], EPS)
            assertEquals(BRIGHT_BLUE, level(scores[11]))
            assertEquals(MAX_SCORE, scores.last())
        }

        @Test
        fun `a relapse pushes a negative-only habit down and earns no bonus that day`() {
            val from = CREATED.plusDays(1)
            val relapseDay = from.plusDays(6)
            val scores = ImpulseScoreEngine.replay(
                habit(ImpulsePolarity.NEGATIVE_ONLY), from, from.plusDays(7), 0.0,
                mapOf(relapseDay to listOf(tap(NEGATIVE, relapseDay))), emptySet(),
            ).map { it.score }
            assertEquals(ImpulseScoreEngine.step(scores[5], NEGATIVE), scores[6], 1e-12)
            assertEquals(ImpulseScoreEngine.step(scores[6], POSITIVE), scores[7], 1e-12, "Clean again the next day")
        }

        @Test
        fun `the open day gets no implicit step until it closes`() {
            val h = habit(ImpulsePolarity.POSITIVE_ONLY)
            val today = CREATED.plusDays(5)
            assertEquals(-3.0, ImpulseScoreEngine.currentScore(h, today, ImpulseDaySnapshot(today.minusDays(1), 0, 0, -3.0), emptyList()))
        }

        @Test
        fun `grace days and the creation day skip the implicit step but keep taps`() {
            val h = habit(ImpulsePolarity.POSITIVE_ONLY)
            val grace = CREATED.plusDays(2)
            val snaps = ImpulseScoreEngine.replay(
                h, CREATED, CREATED.plusDays(3), 0.0,
                mapOf(grace to listOf(tap(POSITIVE, grace))), setOf(grace),
            )
            assertEquals(0.0, snaps[0].score, "Idle creation day")
            assertEquals(-1.0, snaps[1].score)
            assertEquals(ImpulseScoreEngine.step(-1.0, POSITIVE), snaps[2].score, "Grace day: tap counts")
            assertEquals(ImpulseScoreEngine.step(snaps[2].score, NEGATIVE), snaps[3].score)

            val idleGrace = ImpulseScoreEngine.replay(h, CREATED.plusDays(1), CREATED.plusDays(1), -4.0, emptyMap(), setOf(CREATED.plusDays(1)))
            assertEquals(-4.0, idleGrace.single().score)
        }

        @Test
        fun `replay can resume from any snapshot`() {
            val h = habit(ImpulsePolarity.NEGATIVE_ONLY)
            val d = CREATED.plusDays(3)
            val taps = mapOf(d to listOf(tap(NEGATIVE, d, 9), tap(NEGATIVE, d, 21)))
            val full = ImpulseScoreEngine.replay(h, CREATED, CREATED.plusDays(19), 0.0, taps, emptySet())
            val resumed = ImpulseScoreEngine.replay(h, CREATED.plusDays(8), CREATED.plusDays(19), full[7].score, taps, emptySet())
            assertEquals(full.drop(8), resumed)
            assertEquals(2, full[3].negative)
        }
    }

    @Nested
    inner class Reset {
        private val resetDay = CREATED.plusDays(10)
        private val resetAt = resetDay.atTime(15, 0).toInstant(ZoneOffset.UTC)
        private val h = habit(ImpulsePolarity.POSITIVE_ONLY).copy(scoreResetAt = resetAt, scoreResetOn = resetDay)

        @Test
        fun `reset day starts neutral and ignores earlier taps`() {
            val taps = listOf(tap(POSITIVE, resetDay, 9), tap(POSITIVE, resetDay, 16))
            val yesterday = ImpulseDaySnapshot(resetDay.minusDays(1), 0, 0, -30.0)
            assertEquals(1.0, ImpulseScoreEngine.currentScore(h, resetDay, yesterday, taps))
            assertEquals(INITIAL_SCORE, ImpulseScoreEngine.currentScore(h, resetDay, yesterday, taps.take(1)))
        }

        @Test
        fun `idle reset day closes neutral, then the usual rules resume`() {
            val snaps = ImpulseScoreEngine.replay(
                h, resetDay.minusDays(1), resetDay.plusDays(1), -30.0,
                mapOf(resetDay to listOf(tap(POSITIVE, resetDay, 9))), emptySet(),
            )
            assertEquals(ImpulseScoreEngine.step(-30.0, NEGATIVE), snaps[0].score, "Before the reset nothing changes")
            assertEquals(INITIAL_SCORE, snaps[1].score, "Pre-reset tap does not count; no penalty on the reset day")
            assertEquals(0, snaps[1].positive)
            assertEquals(-1.0, snaps[2].score)
        }

        @Test
        fun `snapshots older than the reset are not used as seed`() {
            val stale = ImpulseDaySnapshot(resetDay.minusDays(1), 0, 0, -30.0)
            assertEquals(INITIAL_SCORE, ImpulseScoreEngine.currentScore(h, resetDay.plusDays(2), stale, emptyList()))
            assertEquals(resetDay, ImpulseScoreEngine.scoringStart(h))
        }
    }

    @Test
    fun `pending rollover range`() {
        val today = LocalDate.of(2026, 11, 10)
        assertEquals(CREATED..today.minusDays(1), ImpulseScoreEngine.pendingRolloverRange(CREATED, null, today))
        assertEquals(
            LocalDate.of(2026, 11, 8)..today.minusDays(1),
            ImpulseScoreEngine.pendingRolloverRange(CREATED, LocalDate.of(2026, 11, 7), today),
        )
        assertNull(ImpulseScoreEngine.pendingRolloverRange(CREATED, today.minusDays(1), today))
        assertNull(ImpulseScoreEngine.pendingRolloverRange(today, null, today), "Created today: nothing closed yet")
    }
}
