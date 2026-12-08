package io.github.unknownkade.notificationstorage.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class AppRuleDao {
    @Query("SELECT * FROM app_rules WHERE packageName = :packageName")
    abstract suspend fun get(packageName: String): AppRuleEntity?

    @Query("SELECT * FROM app_rules")
    abstract fun observeAll(): Flow<List<AppRuleEntity>>

    @Upsert
    abstract suspend fun upsert(rule: AppRuleEntity)

    /** Sets the app's tracking override (null follows its type), keeping its other rules. */
    @Transaction
    open suspend fun setTracked(packageName: String, tracked: Boolean?) {
        val existing = get(packageName)
        upsert(existing?.copy(tracked = tracked) ?: AppRuleEntity(packageName, tracked = tracked))
    }

    /** Sets the app's clear-from-shade override (null follows its type), keeping its other rules. */
    @Transaction
    open suspend fun setClearFromShade(packageName: String, clear: Boolean?) {
        val existing = get(packageName)
        upsert(existing?.copy(clearFromShade = clear) ?: AppRuleEntity(packageName, clearFromShade = clear))
    }
}
