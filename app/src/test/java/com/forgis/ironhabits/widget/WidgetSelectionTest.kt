package com.forgis.ironhabits.widget

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class WidgetSelectionTest {
    private val all = listOf(1L, 2L, 3L, 4L, 5L)

    @Test
    fun `encode and decode`() {
        assertEquals("3,1", WidgetSelection.encode(listOf(3, 1)))
        assertEquals(listOf(3L, 1L), WidgetSelection.decode("3, 1,x,"))
        assertEquals(emptyList<Long>(), WidgetSelection.decode(null))
    }

    @Test
    fun `selection keeps list order and falls back to the first items`() {
        assertEquals(listOf(2L, 4L), WidgetSelection.resolve(all, listOf(4, 2), default = 3) { it })
        assertEquals(listOf(1L, 2L, 3L), WidgetSelection.resolve(all, emptyList(), default = 3) { it })
        assertEquals(listOf(1L, 2L, 3L), WidgetSelection.resolve(all, listOf(99), default = 3) { it }, "Deleted items")
    }

    @Test
    fun `elapsed days`() {
        val start = Instant.parse("2026-11-01T10:00:00Z")
        assertEquals(0, CounterWidget.elapsedDays(start, start.plus(Duration.ofHours(23))))
        assertEquals(23, CounterWidget.elapsedDays(start, start.plus(Duration.ofDays(23)).plusSeconds(5)))
        assertEquals(0, CounterWidget.elapsedDays(start, start.minusSeconds(60)), "Start in the future")
    }
}
