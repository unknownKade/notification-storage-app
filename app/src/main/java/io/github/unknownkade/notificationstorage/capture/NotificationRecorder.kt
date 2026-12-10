package io.github.unknownkade.notificationstorage.capture

import android.content.Context
import android.service.notification.StatusBarNotification
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.unknownkade.notificationstorage.data.HistoryCleaner
import io.github.unknownkade.notificationstorage.data.apps.AppCategoryResolver
import io.github.unknownkade.notificationstorage.data.apps.ShadeClearPolicy
import io.github.unknownkade.notificationstorage.data.apps.TrackingPolicy
import io.github.unknownkade.notificationstorage.data.db.AppRuleDao
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettingsRepository
import io.github.unknownkade.notificationstorage.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Applies the capture rules to posted notifications and stores them.
 *
 * [enqueue] returns at once, so `onNotificationPosted` stays fast. The work runs one item at a
 * time off the main thread, which keeps dedupe correct when an app posts several updates of the
 * same notification in a burst.
 */
@Singleton
class NotificationRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val settings: CaptureSettingsRepository,
    private val parser: NotificationParser,
    private val iconStore: IconStore,
    private val notificationDao: NotificationDao,
    private val appRuleDao: AppRuleDao,
    private val categories: AppCategoryResolver,
    private val cleaner: HistoryCleaner,
    private val shadeClearer: ShadeClearer,
) {
    private val serial = Dispatchers.IO.limitedParallelism(1)

    fun enqueue(sbn: StatusBarNotification) {
        scope.launch(serial) {
            try {
                record(sbn)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to record ${sbn.key}", e)
            }
        }
    }

    /**
     * Runs the notifications showing now through capture again, so the ones already saved are
     * cleared from the shade. Call after the user turns clearing on for more notifications.
     */
    fun recheckShade() {
        scope.launch {
            // Give the cached settings a moment to pick up the change that was just saved.
            delay(SETTINGS_SETTLE_MS)
            shadeClearer.active().forEach(::enqueue)
        }
    }

    private suspend fun record(sbn: StatusBarNotification) {
        val current = settings.current()
        if (!current.captureEnabled) return
        if (sbn.packageName == context.packageName) return

        val rule = appRuleDao.get(sbn.packageName)
        val category = categories.categoryOf(sbn.packageName)
        if (!TrackingPolicy.isTracked(category, current.trackedCategories, rule?.tracked)) return
        val ignoreOngoing = rule?.ignoreOngoing ?: current.ignoreOngoing
        StatusFilter.skipReason(StatusSignals.from(sbn), ignoreOngoing)?.let { reason ->
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "Skipped ${sbn.key}: $reason")
            return
        }

        val captured = parser.parse(sbn)
        val latest = notificationDao.latestForKey(captured.sbnKey)
        val decision = DedupePolicy.decide(
            latestId = latest?.id,
            latestHash = latest?.contentHash,
            newHash = captured.contentHash,
            keepAllUpdates = current.keepAllUpdates,
        )
        // Saved now or already saved earlier (same content): either way it's in the history.
        val clear = current.clearFromShade &&
            ShadeClearPolicy.appliesTo(category, current.clearCategories, rule?.clearFromShade)
        if (decision == SaveDecision.Skip) {
            if (clear) shadeClearer.clearLater(sbn)
            return
        }

        val iconPath = captured.icon?.let { iconStore.save(it, iconName(captured)) }
        val entity = captured.toEntity(iconPath)
        when (decision) {
            SaveDecision.Insert -> notificationDao.insert(entity)
            is SaveDecision.Replace -> {
                // A new version is unread again (and back in the history if it was deleted), but stays
                // starred and in its folder.
                notificationDao.update(
                    entity.copy(
                        id = decision.id,
                        isFavorite = latest?.isFavorite ?: false,
                        folderId = latest?.folderId,
                    ),
                )
                if (latest?.iconPath != iconPath) iconStore.delete(latest?.iconPath)
            }
            SaveDecision.Skip -> Unit
        }
        if (clear) shadeClearer.clearLater(sbn)
        cleaner.applyRetentionIfDue()
    }

    private fun iconName(captured: CapturedNotification): String =
        ContentHash.of(captured.sbnKey, captured.postTime.toString(), captured.contentHash, null, null)
            .take(32)

    private fun CapturedNotification.toEntity(iconPath: String?) = NotificationEntity(
        sbnKey = sbnKey,
        packageName = packageName,
        appLabel = appLabel,
        title = title,
        text = text,
        bigText = bigText,
        subText = subText,
        messagesJson = messagesJson,
        postTime = postTime,
        channelId = channelId,
        category = category,
        rawExtrasJson = rawExtrasJson,
        iconPath = iconPath,
        contentHash = contentHash,
    )

    private companion object {
        const val TAG = "NotificationRecorder"
        const val SETTINGS_SETTLE_MS = 1_000L
    }
}
