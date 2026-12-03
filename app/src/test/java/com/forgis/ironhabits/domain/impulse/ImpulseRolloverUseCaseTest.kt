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
        val counts = HashMap<LocalDate, DailyImpulseCount>()
        val snapshots = sortedMapOf<LocalDate, ImpulseDaySnapshot>()
        var writes = 0

        override fun observeHabits(): Flow<List<ImpulseHabit>> = emptyFlow()
        override suspend fun getHabits() = listOf(habit)
        override suspend fun getHabit(id: Long) = habit.takeIf { it.id == id }
        override suspend fun create(draft: ImpulseHabitDraft) = error("unused")
        override suspend fun update(id: Long, draft: ImpulseHabitDraft) = error("unused")
        override suspend fun delete(id: Long) = error("unused")
        override suspend fun recordTap(habitId: Long, direction: ImpulseDirection) = error("unused")
        override suspend fun undoLastTap(habitId: Long, direction: ImpulseDirection) = error("unused")
        override fun observeCountsBetween(from: LocalDate, to: LocalDate): Flow<Map<Long, Map<LocalDate, DailyImpulseCount>>> = emptyFlow()
        override suspend fun getDailyCounts(habitId: Long, from: LocalDate, to: LocalDate) = counts.filterKeys { it in from..to }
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

    private fun setup(polarity: ImpulsePolarity, today: LocalDate, grace: Set<LocalDate> = emptySet()): Triple<FakeImpulses, Clock, ImpulseRolloverUseCase> {
        val repo = FakeImpulses(ImpulseHabit(1, "h", null, polarity, created, 0))
        val clock = Clock(today)
        graceRepo.dates = grace
        return Triple(repo, clock, ImpulseRolloverUseCase(repo, graceRepo, LogicalDateProvider(clock, Midnight)))
    }

    @Test
    fun `closes every missing day up to yesterday`() = runTest {
        val (repo, _, useCase) = setup(ImpulsePolarity.POSITIVE_ONLY, today = created.plusDays(5))
        repo.counts[created.plusDays(1)] = DailyImpulseCount(2, 0)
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
        val full = EmaEngine.replay(ImpulsePolarity.POSITIVE_ONLY, created, created.plusDays(4), 0.0, emptyMap(), emptySet(), created)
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
        repo.counts[created.plusDays(1)] = DailyImpulseCount(3, 0)
        useCase.closePendingDays()
        val untouched = repo.snapshots.headMap(created.plusDays(4)).toMap()

        val grace = created.plusDays(4)
        graceRepo.dates = setOf(grace)
        useCase.rebuildFrom(grace)

        val full = EmaEngine.replay(
            ImpulsePolarity.POSITIVE_ONLY, created, today.minusDays(1), 0.0, repo.counts, setOf(grace), created,
        )
        assertEquals(full.map { it.date to it.score }, repo.snapshots.values.map { it.date to it.score })
        assertEquals(untouched, repo.snapshots.headMap(created.plusDays(4)))
        assertEquals(repo.snapshots.getValue(created.plusDays(3)).score, repo.snapshots.getValue(grace).score, 1e-12)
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
