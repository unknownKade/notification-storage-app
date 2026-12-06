package io.github.unknownkade.notificationstorage.open

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import io.github.unknownkade.notificationstorage.data.db.OpenStrategy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs the tap-to-open chain for a saved entry. Milestone 1 has steps 1 (live PendingIntent)
 * and 4 (launch the app); steps 2 (adapters) and 3 (URL extraction) slot in between later.
 *
 * Call [open] while our activity is on screen: the PendingIntent is sent with
 * `MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE`, which lends our launch privilege only
 * while we're visible.
 */
@Singleton
class NotificationOpener @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cache: LivePendingIntentCache,
    private val dao: NotificationDao,
) {
    private val chain = OpenChain(
        listOf(
            OpenStrategy.LIVE_PENDING_INTENT to OpenStep(::sendLivePendingIntent),
            OpenStrategy.LAUNCH_APP to OpenStep(::launchApp),
        ),
    )

    /** Opens [entry], saves the strategy that worked, and returns it (null if nothing worked). */
    suspend fun open(entry: NotificationEntity): OpenStrategy? {
        val strategy = chain.open(entry)
        if (strategy != null) {
            dao.updateOpenStrategy(entry.id, strategy)
            dao.setRead(entry.id, true)
        }
        return strategy
    }

    /** Whether step 1 is available for [entry] right now. */
    fun hasLiveIntent(entry: NotificationEntity): Boolean = cache.contains(entry.sbnKey)

    private fun sendLivePendingIntent(entry: NotificationEntity): Boolean {
        val intent = cache.get(entry.sbnKey) ?: return false
        val options = ActivityOptions.makeBasic().apply {
            pendingIntentBackgroundActivityStartMode =
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        }
        return try {
            intent.send(options.toBundle())
            true
        } catch (e: PendingIntent.CanceledException) {
            // The app cancelled it. It will never work again, so forget it.
            cache.remove(entry.sbnKey)
            false
        } catch (e: Exception) {
            Log.w(TAG, "Sending the live PendingIntent for ${entry.packageName} failed", e)
            false
        }
    }

    private fun launchApp(entry: NotificationEntity): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(entry.packageName)
            ?: return false
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Launching ${entry.packageName} was refused", e)
            false
        }
    }

    private companion object {
        const val TAG = "NotificationOpener"
    }
}
