package com.forgis.ironhabits.domain.impulse

import com.forgis.ironhabits.domain.grace.GraceDay
import com.forgis.ironhabits.domain.grace.GraceDayRepository
import com.forgis.ironhabits.domain.time.DayStartSource
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.domain.time.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class ImpulseRolloverUseCaseTest {

    private val created = LocalDate.of(2026, 11, 20)

    private class Clock(var date: LocalDate) : TimeSource {
        override fun now(): Instant = date.atTime(12, 0).toInstant(ZoneOffset.UTC)
        override fun zone(): ZoneId = ZoneOffset.UTC
    }

    private object Midnight : DayStartSource {
        override val dayStart: StateFlow<LocalTime> = MutableStateFlow(LocalTime.MIDNIGHT)
    }

    private class Grace(var dates: Set<LocalDate> = emptySet()) : GraceDayRepository {
        override fun observeDates(): Flow<Set<LocalDate>> = emptyFlow()
        override fun observeAll(): Flow<List<GraceDay>> = emptyFlow()
        override suspend fun getDatesBetween(from: LocalDate, to: LocalDate) = dates.filterTo(HashSet()) { it in from..to }
        override suspend fun add(day: GraceDay) { dates = dates + day.date }
        override suspend fun remove(date: LocalDate) { dates = dates - date }
    }

    /** In-memory repository: only what the use case touches is meaningful. */
    private class FakeImpulses(var habit: ImpulseHabit) : ImpulseRepository {
        val taps = HashMap<LocalDate, List<ImpulseTap>>()
        val snapshots = sortedMapOf<LocalDate, ImpulseDaySnapshot>()
        var writes = 0

        override fun observeHabits(): Flow<List<ImpulseHabit>> = emptyFlow()
        override suspend fun getHabits() = listOf(habit)
        override suspend fun getHabit(id: Long) = habit.takeIf { it.id == id }
        override suspend fun create(draft: ImpulseHabitDraft) = error("unused")
        override suspend fun update(id: Long, draft: ImpulseHabitDraft) = error("unused")
        override suspend fun delete(id: Long) = error("unused")
        override suspend fun reorder(ids: List<Long>) = error("unused")
        override suspend fun recordTap(habitId: Long, direction: ImpulseDirection) = error("unused")
        override suspend fun undoLastTap(habitId: Long, direction: ImpulseDirection) = error("unused")
        override fun observeCountsBetween(from: LocalDate, to: LocalDate): Flow<Map<Long, Map<LocalDate, DailyImpulseCount>>> = emptyFlow()
        override suspend fun getDailyCounts(habitId: Long, from: LocalDate, to: LocalDate) =
            taps.filterKeys { it in from..to }.mapValues { DailyImpulseCount.of(it.value) }
        override suspend fun resetScore(habitId: Long) = error("unused")
        override fun observeTapsOn(date: LocalDate): Flow<Map<Long, List<ImpulseTap>>> = emptyFlow()
        override suspend fun getTaps(habitId: Long, from: LocalDate, to: LocalDate) = taps.filterKeys { it in from..to }
        override fun observeLatestSnapshots(): Flow<Map<Long, ImpulseDaySnapshot>> = emptyFlow()
        override suspend fun getLatestSnapshot(habitId: Long) = snapshots.values.lastOrNull()
        override suspend fun getSnapshotBefore(habitId: Long, date: LocalDate) =
            snapshots.values.lastOrNull { it.date < date }
        override fun observeSnapshotsSince(habitId: Long, from: LocalDate): Flow<List<ImpulseDaySnapshot>> = emptyFlow()
        override suspend fun replaceSnapshotsFrom(habitId: Long, from: LocalDate, snapshots: List<ImpulseDaySnapshot>) {
            writes++
            this.snapshots.keys.removeAll { it >= from }
            snapshots.forEach { this.snapshots[it.date] = it }
        }
    }

    private val graceRepo = Grace()

    private fun plusTaps(day: LocalDate, n: Int) = List(n) { i ->
        ImpulseTap(ImpulseDirection.POSITIVE, day.atTime(9 + i, 0).toInstant(ZoneOffset.UTC))
    }

    private fun setup(polarity: ImpulsePolarity, today: LocalDate, grace: Set<LocalDate> = emptySet()): Triple<FakeImpulses, Clock, ImpulseRolloverUseCase> {
        val repo = FakeImpulses(ImpulseHabit(1, "h", null, polarity, created, 0))
        val clock = Clock(today)
        graceRepo.dates = grace
        return Triple(repo, clock, ImpulseRolloverUseCase(repo, graceRepo, LogicalDateProvider(clock, Midnight)))
    }

    @Test
    fun `closes every missing day up to yesterday`() = runTest {
        val (repo, _, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = created.plusDays(5))
        repo.taps[created.plusDays(1)] = plusTaps(created.plusDays(1), 2)
        useCase.closePendingDays()
        assertEquals((0L..4L).map { created.plusDays(it) }, repo.snapshots.keys.toList())
        assertEquals(0.0, repo.snapshots.getValue(created).score, 1e-9, "Idle creation day frozen")
    }

    @Test
    fun `is idempotent and incremental`() = runTest {
        val (repo, clock, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = created.plusDays(3))
        useCase.closePendingDays()
        val before = repo.snapshots.toMap()
        useCase.closePendingDays()
        assertEquals(1, repo.writes, "Second run on the same day writes nothing")

        clock.date = created.plusDays(5)
        useCase.closePendingDays()
        assertEquals(before, repo.snapshots.headMap(created.plusDays(3)))
        assertEquals(created.plusDays(4), repo.snapshots.lastKey())
        // Continues the chain: same result as a full replay.
        val full = ImpulseScoreEngine.replay(repo.habit, created, created.plusDays(4), 0.0, emptyMap(), emptySet())
        assertEquals(full.last().score, repo.snapshots.getValue(created.plusDays(4)).score, 1e-12)
    }

    @Test
    fun `grace days freeze the score`() = runTest {
        val grace = setOf(created.plusDays(2))
        val (repo, _, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = created.plusDays(4), grace = grace)
        useCase.closePendingDays()
        assertEquals(repo.snapshots.getValue(created.plusDays(1)).score, repo.snapshots.getValue(created.plusDays(2)).score, 1e-12)
    }

    @Test
    fun `rebuild recomputes history with the new polarity`() = runTest {
        val (repo, _, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = created.plusDays(6))
        useCase.closePendingDays()
        assertTrue(repo.snapshots.values.last().score < 0)

        repo.habit = repo.habit.copy(polarity = ImpulsePolarity.NEGATIVE_ONLY)
        useCase.rebuild(1)
        assertTrue(repo.snapshots.values.last().score > 0, "Abstinence now rewards idle days")
        assertEquals(6, repo.snapshots.size)
    }

    @Test
    fun `rebuildFrom after adding a past grace day equals a full replay and keeps earlier days`() = runTest {
        val today = created.plusDays(8)
        val (repo, _, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = today)
        repo.taps[created.plusDays(1)] = plusTaps(created.plusDays(1), 3)
        useCase.closePendingDays()
        val untouched = repo.snapshots.headMap(created.plusDays(4)).toMap()

        val grace = created.plusDays(4)
        graceRepo.dates = setOf(grace)
        useCase.rebuildFrom(grace)

        val full = ImpulseScoreEngine.replay(repo.habit, created, today.minusDays(1), 0.0, repo.taps, setOf(grace))
        assertEquals(full.map { it.date to it.score }, repo.snapshots.values.map { it.date to it.score })
        assertEquals(untouched, repo.snapshots.headMap(created.plusDays(4)))
        assertEquals(repo.snapshots.getValue(created.plusDays(3)).score, repo.snapshots.getValue(grace).score, 1e-12)
    }

    @Test
    fun `catches up two weeks of missed days in one run`() = runTest {
        val (repo, clock, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = created.plusDays(1))
        useCase.closePendingDays()
        clock.date = created.plusDays(15) // app not opened for two weeks
        useCase.closePendingDays()
        assertEquals(15, repo.snapshots.size)
        assertEquals(-17.005, repo.snapshots.values.last().score, 1e-3, "14 idle days after the frozen creation day")
        assertEquals(ImpulseScoreLevel.RED, ImpulseScoreLevel.of(repo.snapshots.values.last().score))
    }

    @Test
    fun `bidirectional habits keep their score however many days pass`() = runTest {
        val (repo, _, useCase) = setup(ImpulsePolarity.BIDIRECTIONAL, today = created.plusDays(30))
        repo.taps[created.plusDays(2)] = plusTaps(created.plusDays(2), 6)
        useCase.closePendingDays()
        val afterTaps = repo.snapshots.getValue(created.plusDays(2)).score
        assertEquals(5.644, afterTaps, 1e-3)
        assertTrue(repo.snapshots.tailMap(created.plusDays(2)).values.all { it.score == afterTaps })
    }

    @Test
    fun `rebuild after a reset leaves the pre-reset history untouched`() = runTest {
        val today = created.plusDays(10)
        val (repo, _, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = today)
        useCase.closePendingDays()
        val before = repo.snapshots.toMap()

        val resetOn = created.plusDays(6)
        repo.habit = repo.habit.copy(
            polarity = ImpulsePolarity.NEGATIVE_ONLY,
            scoreResetAt = resetOn.atTime(8, 0).toInstant(ZoneOffset.UTC),
            scoreResetOn = resetOn,
        )
        useCase.rebuild(1)
        assertEquals(before.filterKeys { it < resetOn }, repo.snapshots.headMap(resetOn))
        assertEquals(0.0, repo.snapshots.getValue(resetOn).score, "Reset day closes neutral")
        assertEquals(1.0, repo.snapshots.getValue(resetOn.plusDays(1)).score, "First clean day after the reset")
    }

    @Test
    fun `rebuildFrom today or later writes nothing`() = runTest {
        val today = created.plusDays(3)
        val (repo, _, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = today)
        useCase.closePendingDays()
        val writes = repo.writes
        useCase.rebuildFrom(today)
        assertEquals(writes, repo.writes)
    }
}
