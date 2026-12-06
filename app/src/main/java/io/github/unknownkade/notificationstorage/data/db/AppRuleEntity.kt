package io.github.unknownkade.notificationstorage.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Per-app capture rules (spec section 4). */
@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    @ColumnInfo(defaultValue = "0") val excluded: Boolean = false,
    /** Overrides the global "ignore ongoing" setting for this app when not null. */
    val ignoreOngoing: Boolean? = null,
    val keywordRulesJson: String? = null,
)
