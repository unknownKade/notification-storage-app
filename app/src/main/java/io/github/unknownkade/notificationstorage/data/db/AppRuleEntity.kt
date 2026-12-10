package io.github.unknownkade.notificationstorage.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Per-app capture rules (spec section 4). */
@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    /**
     * Whether this app's notifications are saved: true or false overrides the app's type
     * (see [io.github.unknownkade.notificationstorage.data.apps.AppCategory]); null follows it.
     */
    val tracked: Boolean? = null,
    /** Overrides the global "ignore ongoing" setting for this app when not null. */
    val ignoreOngoing: Boolean? = null,
    val keywordRulesJson: String? = null,
    /**
     * Whether this app's saved notifications are cleared from the notification shade: true or
     * false overrides the app's type; null follows it. Only used while that setting is on.
     */
    val clearFromShade: Boolean? = null,
)
