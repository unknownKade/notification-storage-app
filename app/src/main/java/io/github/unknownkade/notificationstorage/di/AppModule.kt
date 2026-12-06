package io.github.unknownkade.notificationstorage.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import io.github.unknownkade.notificationstorage.capture.NotificationListenerHook
import io.github.unknownkade.notificationstorage.data.db.ALL_MIGRATIONS
import io.github.unknownkade.notificationstorage.data.db.AppDatabase
import io.github.unknownkade.notificationstorage.data.db.AppRuleDao
import io.github.unknownkade.notificationstorage.data.db.DatabasePassphrase
import io.github.unknownkade.notificationstorage.data.db.FolderDao
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** A scope that lives as long as the process, for work that must outlive any screen. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(DatabasePassphrase.get(context))
        return Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.FILE_NAME)
            .openHelperFactory(factory)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
    }

    @Provides
    fun notificationDao(db: AppDatabase): NotificationDao = db.notificationDao()

    @Provides
    fun appRuleDao(db: AppDatabase): AppRuleDao = db.appRuleDao()

    @Provides
    fun folderDao(db: AppDatabase): FolderDao = db.folderDao()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}

/** Declares the hook set so it can be empty until a feature contributes to it. */
@Module
@InstallIn(SingletonComponent::class)
abstract class HookModule {
    @Multibinds
    abstract fun listenerHooks(): Set<NotificationListenerHook>
}
