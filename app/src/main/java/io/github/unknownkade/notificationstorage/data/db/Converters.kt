package io.github.unknownkade.notificationstorage.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun openStrategyToString(value: OpenStrategy?): String? = value?.name

    @TypeConverter
    fun stringToOpenStrategy(value: String?): OpenStrategy? =
        value?.let { name -> OpenStrategy.entries.firstOrNull { it.name == name } }
}
