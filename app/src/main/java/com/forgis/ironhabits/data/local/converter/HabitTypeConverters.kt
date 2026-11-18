package com.forgis.ironhabits.data.local.converter

import androidx.room.TypeConverter
import com.forgis.ironhabits.data.local.entity.FrequencyType
import com.forgis.ironhabits.data.local.entity.HabitType
import java.time.LocalDate

class HabitTypeConverters {
    @TypeConverter
    fun localDateToString(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun stringToLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun habitTypeToString(value: HabitType?): String? = value?.name

    @TypeConverter
    fun stringToHabitType(value: String?): HabitType? = value?.let(HabitType::valueOf)

    @TypeConverter
    fun frequencyTypeToString(value: FrequencyType?): String? = value?.name

    @TypeConverter
    fun stringToFrequencyType(value: String?): FrequencyType? =
        value?.let(FrequencyType::valueOf)
}
