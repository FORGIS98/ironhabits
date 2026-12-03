package com.forgis.ironhabits.domain.impulse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

private const val EPS = 1e-9
private val IDLE = DailyImpulseCount.EMPTY

class EmaEngineTest {

    @Nested
    inner class Signal {
        @Test
        fun `activity signal is tanh of half the net taps`() {
            assertEquals(tanh(0.5), EmaEngine.activitySignal(DailyImpulseCount(1, 0)), EPS)
            assertEquals(tanh(-1.0), EmaEngine.activitySignal(DailyImpulseCount(0, 2)), EPS)
            assertEquals(0.0, EmaEngine.activitySignal(DailyImpulseCount(3, 3)), EPS)
        }

        @Test
        fun `activity signal is bounded`() {
            val s = EmaEngine.activitySignal(DailyImpulseCount(500, 0))
            assertTrue(s <= 1.0 && s > 0.999)
        }

        @Test
        fun `inactivity signal depends on polarity`() {
            assertEquals(0.0, EmaEngine.inactivitySignal(ImpulsePolarity.BIDIRECTIONAL))
            assertEquals(-0.6, EmaEngine.inactivitySignal(ImpulsePolarity.POSITIVE_ONLY))
            assertEquals(0.6, EmaEngine.inactivitySignal(ImpulsePolarity.NEGATIVE_ONLY))
        }
    }

    @Nested
    inner class Decay {
        @Test
        fun `single positive tap from neutral`() {
            val s = EmaEngine.closeDay(0.0, DailyImpulseCount(1, 0), ImpulsePolarity.BIDIRECTIONAL, false)
            assertEquals(0.25 * tanh(0.5), s, EPS)
        }

        @Test
        fun `bidirectional inactivity decays geometrically toward neutral`() {
            var s = 0.8
            repeat(3) { s = EmaEngine.closeDay(s, IDLE, ImpulsePolarity.BIDIRECTIONAL, false) }
            assertEquals(0.8 * 0.75.pow(3), s, EPS)
        }

        @Test
        fun `positive-only inactivity drifts toward red and converges to -0_6`() {
            var s = 0.0
            s = EmaEngine.closeDay(s, IDLE, ImpulsePolarity.POSITIVE_ONLY, false)
            assertEquals(-0.15, s, EPS)
            s = EmaEngine.closeDay(s, IDLE, ImpulsePolarity.POSITIVE_ONLY, false)
            assertEquals(-0.2625, s, EPS)
            repeat(200) { s = EmaEngine.closeDay(s, IDLE, ImpulsePolarity.POSITIVE_ONLY, false) }
            assertEquals(-0.6, s, 1e-6)
        }

        @Test
        fun `negative-only abstinence drifts toward green`() {
            var s = -0.5
            repeat(10) { s = EmaEngine.closeDay(s, IDLE, ImpulsePolarity.NEGATIVE_ONLY, false) }
            // Closed form: S_n = 0.6 + (S_0 - 0.6) * 0.75^n
            assertEquals(0.6 + (-0.5 - 0.6) * 0.75.pow(10), s, EPS)
            assertTrue(s > 0)
        }

        @Test
        fun `score never leaves -1_1 even with extreme activity`() {
            var s = 0.0
            repeat(1000) { s = EmaEngine.closeDay(s, DailyImpulseCount(1000, 0), ImpulsePolarity.BIDIRECTIONAL, false) }
            assertTrue(s <= 1.0)
            repeat(1000) { s = EmaEngine.closeDay(s, DailyImpulseCount(0, 1000), ImpulsePolarity.BIDIRECTIONAL, false) }
            assertTrue(s >= -1.0)
        }

        @Test
        fun `three good days recover green after a bad week`() {
            var s = 0.0
            repeat(7) { s = EmaEngine.closeDay(s, IDLE, ImpulsePolarity.POSITIVE_ONLY, false) }
            assertTrue(s < -0.5, "A full idle week should be deep red, was $s")
            repeat(3) { s = EmaEngine.closeDay(s, DailyImpulseCount(4, 0), ImpulsePolarity.POSITIVE_ONLY, false) }
            assertTrue(s > 0.0, "Three strong days should be back above neutral, was $s")
        }
    }

    @Nested
    inner class GraceDays {
        @Test
        fun `idle grace day freezes the score for every polarity`() {
            ImpulsePolarity.entries.forEach { polarity ->
                assertEquals(-0.42, EmaEngine.closeDay(-0.42, IDLE, polarity, isFrozenIfIdle = true), EPS)
            }
        }

        @Test
        fun `activity on a grace day is still applied`() {
            val s = EmaEngine.closeDay(0.0, DailyImpulseCount(2, 0), ImpulsePolarity.POSITIVE_ONLY, isFrozenIfIdle = true)
            assertEquals(0.25 * tanh(1.0), s, EPS)
        }
    }

    @Nested
    inner class Live {
        @Test
        fun `idle open day previews the previous score with no premature penalty`() {
            assertEquals(0.3, EmaEngine.liveScore(0.3, IDLE), EPS)
        }

        @Test
        fun `open day with taps previews the update`() {
            assertEquals(0.25 * tanh(-0.5) + 0.75 * 0.3, EmaEngine.liveScore(0.3, DailyImpulseCount(0, 1)), EPS)
        }
    }

    @Nested
    inner class Replay {
        private val created = LocalDate.of(2026, 11, 1)

        @Test
        fun `replay equals iterative closeDay and freezes the idle creation day`() {
            val counts = mapOf(
                created.plusDays(2) to DailyImpulseCount(3, 0),
                created.plusDays(5) to DailyImpulseCount(0, 1),
            )
            val grace = setOf(created.plusDays(4))
            val snapshots = EmaEngine.replay(
                polarity = ImpulsePolarity.POSITIVE_ONLY,
                from = created,
                toInclusive = created.plusDays(6),
                initialScore = EmaEngine.INITIAL_SCORE,
                counts = counts,
                graceDays = grace,
                createdOn = created,
            )

            assertEquals(7, snapshots.size)
            assertEquals(0.0, snapshots[0].score, EPS, "Idle creation day is frozen")

            var expected = 0.0
            snapshots.drop(1).forEach { snap ->
                val c = counts[snap.date] ?: IDLE
                expected = EmaEngine.closeDay(expected, c, ImpulsePolarity.POSITIVE_ONLY, snap.date in grace)
                assertEquals(expected, snap.score, EPS, "score on ${snap.date}")
                assertEquals(c.positive, snap.positive)
                assertEquals(c.negative, snap.negative)
            }
            assertEquals(snapshots[3].score, snapshots[4].score, EPS, "Grace day is frozen")
        }

        @Test
        fun `replay can resume from a stored snapshot`() {
            val full = EmaEngine.replay(
                ImpulsePolarity.BIDIRECTIONAL, created, created.plusDays(9), 0.0,
                mapOf(created.plusDays(1) to DailyImpulseCount(5, 0)), emptySet(), created,
            )
            val resumed = EmaEngine.replay(
                ImpulsePolarity.BIDIRECTIONAL, created.plusDays(5), created.plusDays(9),
                full[4].score, emptyMap(), emptySet(), created,
            )
            assertEquals(5, resumed.size)
            assertTrue(full.drop(5).zip(resumed).all { (a, b) -> a.date == b.date && abs(a.score - b.score) < EPS })
        }

        @Test
        fun `pending rollover range covers closed days without snapshot`() {
            val today = LocalDate.of(2026, 11, 10)
            assertEquals(created..today.minusDays(1), EmaEngine.pendingRolloverRange(created, null, today))
            assertEquals(
                LocalDate.of(2026, 11, 8)..LocalDate.of(2026, 11, 9),
                EmaEngine.pendingRolloverRange(created, LocalDate.of(2026, 11, 7), today),
            )
            assertNull(EmaEngine.pendingRolloverRange(created, today.minusDays(1), today))
            assertNull(EmaEngine.pendingRolloverRange(today, null, today), "Created today: nothing closed yet")
        }
    }
}
