package io.github.unknownkade.notificationstorage.ui.onboarding

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.github.unknownkade.notificationstorage.capture.NotificationCaptureService

/**
 * Notification access can't be requested with a runtime permission prompt: the user has to
 * turn it on in Settings.
 */
object NotificationAccess {

    fun isGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Opens this app's own notification access page, or the full list if that page is missing. */
    fun openSettings(context: Context) {
        val component = ComponentName(context, NotificationCaptureService::class.java)
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        val intent = if (detail.resolveActivity(context.packageManager) != null) detail else list
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * For a sideloaded install, Android greys out notification access until the user picks
     * "Allow restricted settings" from this app's App info menu.
     */
    fun openAppInfo(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
