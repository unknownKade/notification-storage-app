package io.github.unknownkade.notificationstorage.open

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.unknownkade.notificationstorage.capture.NotificationListenerHook

@Module
@InstallIn(SingletonComponent::class)
abstract class OpenModule {
    /** Lets the listener service fill the live PendingIntent cache. */
    @Binds
    @IntoSet
    abstract fun livePendingIntentCache(cache: LivePendingIntentCache): NotificationListenerHook
}
