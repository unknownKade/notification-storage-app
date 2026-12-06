package io.github.unknownkade.notificationstorage

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.unknownkade.notificationstorage.data.HistoryCleaner
import javax.inject.Inject

@HiltAndroidApp
class NotificationStorageApp : Application() {

    @Inject lateinit var cleaner: HistoryCleaner

    override fun onCreate() {
        super.onCreate()
        cleaner.applyRetentionIfDue()
    }
}
