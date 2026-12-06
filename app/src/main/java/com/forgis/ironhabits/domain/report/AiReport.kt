package com.forgis.ironhabits.domain.report

import com.forgis.ironhabits.domain.counter.Counter
import com.forgis.ironhabits.domain.counter.CounterAttempt
import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseDaySnapshot
import com.forgis.ironhabits.domain.impulse.ImpulseHabit
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.domain.impulse.ImpulseScoreLevel
import com.forgis.ironhabits.domain.routine.DayRequirement
import com.forgis.ironhabits.domain.routine.DayStatus
import com.forgis.ironhabits.domain.routine.Routine
import com.forgis.ironhabits.domain.routine.RoutineHistory
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

enum class ReportRange(val days: Int) { LAST_30(30), LAST_90(90) }

enum class Trend { IMPROVING, DECLINING, STABLE }

/**
 * Structured summary of the last N **closed** logical days, designed to be pasted into an LLM.
 * Today is excluded on purpose: an open day would read as a failure.
 */
data class AiReport(
    val generatedOn: LocalDate,
    val from: LocalDate,
    val to: LocalDate,
    val days: Int,
    val graceDays: Int,
    val impulses: List<ImpulseReport>,
    val routines: List<RoutineReport>,
    val weekdays: List<WeekdayReport>,
    val counters: List<CounterReport>,
)

data class ImpulseReport(
    val name: String,
    val polarity: ImpulsePolarity,
    /** Score entering the period (end of the day before [AiReport.from]). */
    val startScore: Double,
    val endScore: Double,
    val trend: Trend,
    val minScore: Double,
    val maxScore: Double,
    val positiveTaps: Int,
    val negativeTaps: Int,
    val activeDays: Int,
    /** Share of closed days in the period that ended green or better; `null` without data. */
    val greenShare: Double?,
) {
    val change: Double get() = endScore - startScore
}

data class BrokenStreak(val date: LocalDate, val length: Int, val status: DayStatus)

data class RoutineReport(
    val routine: Routine,
    val requiredDays: Int,
    val completed: Int,
    val partial: Int,
    val failed: Int,
    /** Completed / required days; `null` if nothing was required in the period. */
    val completionRate: Double?,
    val currentStreak: Int,
    val bestStreak: Int,
    val brokenStreaks: List<BrokenStreak>,
)

data class WeekdayReport(
    val day: DayOfWeek,
    val requiredDays: Int,
    val completed: Int,
    val completionRate: Double?,
    /** Average of (`+` taps − `−` taps) across all impulse habits on this weekday. */
    val averageNetTaps: Double,
)

data class CounterReport(
    val name: String,
    val resettable: Boolean,
    val currentDays: Long,
    val recordDays: Long,
    val resetsInPeriod: Int,
)

object AiReportBuilder {

    /** A score change below this magnitude (one step from neutral) is reported as stable. */
    const val TREND_THRESHOLD = 1.0

    /** Only streaks at least this long are worth reporting when they break. */
    const val MIN_BROKEN_STREAK = 3

    fun build(
        today: LocalDate,
        range: ReportRange,
        now: Instant,
        habits: List<ImpulseHabit>,
        /** Closed-day snapshots per habit, ascending; may start before the period. */
        snapshots: Map<Long, List<ImpulseDaySnapshot>>,
        counts: Map<Long, Map<LocalDate, DailyImpulseCount>>,
        history: RoutineHistory,
        counters: List<Counter>,
        attempts: Map<Long, List<CounterAttempt>>,
        graceDays: Set<LocalDate>,
    ): AiReport {
        val from = today.minusDays(range.days.toLong())
        val to = today.minusDays(1)
        val period = from..to
        return AiReport(
            generatedOn = today,
            from = from,
            to = to,
            days = range.days,
            graceDays = graceDays.count { it in period },
            impulses = habits.filter { it.createdOn <= to }.map { habit ->
                impulse(habit, snapshots[habit.id].orEmpty(), counts[habit.id].orEmpty(), period)
            },
            routines = history.timelines.filter { it.routine.startDate <= to }.map { timeline ->
                val inPeriod = timeline.days.filter { it.date in period }
                val required = inPeriod.filter { it.requirement == DayRequirement.REQUIRED }
                val completed = required.count { it.status == DayStatus.COMPLETED }
                RoutineReport(
                    routine = timeline.routine,
                    requiredDays = required.size,
                    completed = completed,
                    partial = required.count { it.status == DayStatus.PARTIAL },
                    failed = required.count { it.status == DayStatus.FAILED },
                    completionRate = if (required.isEmpty()) null else completed.toDouble() / required.size,
                    currentStreak = timeline.streaks.current,
                    bestStreak = timeline.streaks.best,
                    brokenStreaks = brokenStreaks(timeline.days.map { it.date to it.status }, period),
                )
            },
            weekdays = weekdays(history, counts, period),
            counters = counters.map { counter ->
                val current = Duration.between(counter.startedAt, now).coerceAtLeast(Duration.ZERO)
                val record = maxOf(counter.bestDurationMillis, current.toMillis())
                val periodStart = now.minus(Duration.ofDays(range.days.toLong()))
                CounterReport(
                    name = counter.name,
                    resettable = counter.resettable,
                    currentDays = current.toDays(),
                    recordDays = Duration.ofMillis(record).toDays(),
                    resetsInPeriod = attempts[counter.id].orEmpty().count { it.end > periodStart },
                )
            },
        )
    }

    private fun impulse(
        habit: ImpulseHabit,
        snapshots: List<ImpulseDaySnapshot>,
        counts: Map<LocalDate, DailyImpulseCount>,
        period: ClosedRange<LocalDate>,
    ): ImpulseReport {
        val start = snapshots.lastOrNull { it.date < period.start }?.score ?: ImpulseScoreEngine.INITIAL_SCORE
        val inPeriod = snapshots.filter { it.date in period }
        val end = inPeriod.lastOrNull()?.score ?: start
        val change = end - start
        val periodCounts = counts.filterKeys { it in period }.values
        return ImpulseReport(
            name = habit.name,
            polarity = habit.polarity,
            startScore = start,
            endScore = end,
            trend = when {
                change >= TREND_THRESHOLD -> Trend.IMPROVING
                change <= -TREND_THRESHOLD -> Trend.DECLINING
                else -> Trend.STABLE
            },
            minScore = inPeriod.minOfOrNull { it.score } ?: start,
            maxScore = inPeriod.maxOfOrNull { it.score } ?: start,
            positiveTaps = periodCounts.sumOf { it.positive },
            negativeTaps = periodCounts.sumOf { it.negative },
            activeDays = periodCounts.count { it.hasActivity },
            greenShare = if (inPeriod.isEmpty()) null else inPeriod.count { ImpulseScoreLevel.of(it.score) >= ImpulseScoreLevel.GREEN }.toDouble() / inPeriod.size,
        )
    }

    /**
     * Streak breaks inside [period], with the length of the streak that was lost. Uses the same
     * rules as the streak counter, so streaks started before the period are measured in full.
     */
    internal fun brokenStreaks(days: List<Pair<LocalDate, DayStatus>>, period: ClosedRange<LocalDate>): List<BrokenStreak> {
        val result = mutableListOf<BrokenStreak>()
        var run = 0
        for ((date, status) in days) {
            when (status) {
                DayStatus.COMPLETED -> run++
                DayStatus.PARTIAL, DayStatus.FAILED -> {
                    if (run >= MIN_BROKEN_STREAK && date in period) result += BrokenStreak(date, run, status)
                    run = 0
                }
                DayStatus.PENDING, DayStatus.NOT_APPLICABLE -> Unit
            }
        }
        return result
    }

    private fun weekdays(
        history: RoutineHistory,
        counts: Map<Long, Map<LocalDate, DailyImpulseCount>>,
        period: ClosedRange<LocalDate>,
    ): List<WeekdayReport> {
        val dates = generateSequence(period.start) { it.plusDays(1) }.takeWhile { it <= period.endInclusive }.toList()
        val required = history.timelines.flatMap { t -> t.days.filter { it.date in period && it.requirement == DayRequirement.REQUIRED } }
        return DayOfWeek.entries.map { day ->
            val req = required.filter { it.date.dayOfWeek == day }
            val completed = req.count { it.status == DayStatus.COMPLETED }
            val sameDay = dates.filter { it.dayOfWeek == day }
            val net = sameDay.sumOf { date -> counts.values.sumOf { perDay -> perDay[date]?.let { it.positive - it.negative } ?: 0 } }
            WeekdayReport(
                day = day,
                requiredDays = req.size,
                completed = completed,
                completionRate = if (req.isEmpty()) null else completed.toDouble() / req.size,
                averageNetTaps = if (sameDay.isEmpty()) 0.0 else net.toDouble() / sameDay.size,
            )
        }
    }
}
