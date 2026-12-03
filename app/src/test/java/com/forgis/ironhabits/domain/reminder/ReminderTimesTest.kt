package com.forgis.ironhabits.domain.reminder

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private val MADRID = ZoneId.of("Europe/Madrid")
private fun at(text: String): ZonedDateTime = LocalDateTime.parse(text).atZone(MADRID)
private val EVERY_DAY = DayOfWeek.entries.toSet()

class ReminderTimesTest {

    @Test
    fun `later today when the time has not passed yet`() {
        // 2026-12-02 is a Wednesday.
        assertEquals(at("2026-12-02T21:00"), ReminderTimes.nextTrigger(at("2026-12-02T10:00"), LocalTime.of(21, 0), EVERY_DAY))
    }

    @Test
    fun `exactly at the time moves to the next occurrence`() {
        assertEquals(at("2026-12-03T21:00"), ReminderTimes.nextTrigger(at("2026-12-02T21:00"), LocalTime.of(21, 0), EVERY_DAY))
    }

    @Test
    fun `skips days that are not selected and wraps the week`() {
        val days = setOf(MONDAY, WEDNESDAY)
        assertEquals(at("2026-12-07T08:00"), ReminderTimes.nextTrigger(at("2026-12-02T09:00"), LocalTime.of(8, 0), days))
        assertEquals(at("2026-12-06T08:00"), ReminderTimes.nextTrigger(at("2026-12-02T09:00"), LocalTime.of(8, 0), setOf(SUNDAY)))
    }

    @Test
    fun `same weekday next week when today's slot already passed`() {
        assertEquals(at("2026-12-09T08:00"), ReminderTimes.nextTrigger(at("2026-12-02T09:00"), LocalTime.of(8, 0), setOf(WEDNESDAY)))
    }

    @Test
    fun `nonexistent time in the spring-forward gap is shifted by the gap`() {
        // 2026-03-29 02:30 does not exist in Madrid (02:00 -> 03:00).
        val next = ReminderTimes.nextTrigger(at("2026-03-29T00:00"), LocalTime.of(2, 30), EVERY_DAY)!!
        assertEquals(LocalDateTime.parse("2026-03-29T03:30"), next.toLocalDateTime())
    }

    @Test
    fun `no days means no trigger`() {
        assertNull(ReminderTimes.nextTrigger(at("2026-12-02T09:00"), LocalTime.NOON, emptySet()))
    }
}
