package com.forgis.ironhabits.domain.report

import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.grace.GraceDayRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.routine.ObserveRoutineHistoryUseCase
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Gathers everything the report needs from the repositories, then delegates to [AiReportBuilder]. */
class BuildAiReportUseCase @Inject constructor(
    private val impulses: ImpulseRepository,
    private val observeHistory: ObserveRoutineHistoryUseCase,
    private val counters: CounterRepository,
    private val graceDays: GraceDayRepository,
    private val rollover: ImpulseRolloverUseCase,
    private val dates: LogicalDateProvider,
) {
    suspend operator fun invoke(range: ReportRange): AiReport {
        rollover.closePendingDays()
        val today = dates.today()
        val from = today.minusDays(range.days.toLong())
        val to = today.minusDays(1)
        val habits = impulses.observeHabits().first()
        val counterList = counters.observeCounters().first()
        return AiReportBuilder.build(
            today = today,
            range = range,
            now = dates.now(),
            habits = habits,
            snapshots = habits.associate { it.id to impulses.observeSnapshotsSince(it.id, from.minusDays(1)).first() },
            counts = habits.associate { it.id to impulses.getDailyCounts(it.id, from, to) },
            history = observeHistory(today).first(),
            counters = counterList,
            attempts = counterList.associate { it.id to counters.observeAttempts(it.id).first() },
            graceDays = graceDays.getDatesBetween(from, to),
        )
    }
}
