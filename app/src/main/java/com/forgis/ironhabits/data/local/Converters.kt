package com.forgis.ironhabits.data.local

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate

/**
 * Storage conventions:
 * - [LocalDate] (logical dates) → `INTEGER` epoch day: compact, sortable, range-query friendly.
 * - [Instant] (physical timestamps) → `INTEGER` epoch milliseconds (UTC).
 * Enums are stored by name (Room default), which keeps JSON backups human-readable.
 */
class Converters {
    @TypeConverter
    fun localDateToEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun instantToEpochMillis(instant: Instant?): Long? = instant?.toEpochMilli()

    @TypeConverter
    fun epochMillisToInstant(millis: Long?): Instant? = millis?.let(Instant::ofEpochMilli)
}
