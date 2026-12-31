package com.mystock.app.data.db

import androidx.room.TypeConverter

/** Registered Room TypeConverters for list-valued auxiliary fields. */
class Converters {
    @TypeConverter
    fun fromStringList(value: String?): List<String> =
        if (value.isNullOrBlank()) emptyList() else value.split("|").filter { it.isNotEmpty() }

    @TypeConverter
    fun toStringList(value: List<String>): String = value.joinToString("|")
}
