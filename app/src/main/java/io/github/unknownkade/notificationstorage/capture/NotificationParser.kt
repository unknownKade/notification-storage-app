package io.github.unknownkade.notificationstorage.capture

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

/** The fields read from one posted notification, before it is stored. */
data class CapturedNotification(
    val sbnKey: String,
    val packageName: String,
    val appLabel: String,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val messagesJson: String?,
    val postTime: Long,
    val channelId: String?,
    val category: String?,
    val rawExtrasJson: String,
    val contentHash: String,
    /**
     * The notification's own picture (its large icon, such as a contact photo), or null. The
     * small status icon isn't kept: the card shows the app's launcher icon instead.
     */
    val icon: Icon?,
)

@Singleton
class NotificationParser @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val labels = ConcurrentHashMap<String, String>()

    fun parse(sbn: StatusBarNotification): CapturedNotification {
        val notification = sbn.notification
        val extras = notification.extras

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.joinToString("\n")
                ?.takeIf { it.isNotEmpty() }
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: bigText
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val messagesJson = messagesJson(notification)

        return CapturedNotification(
            sbnKey = sbn.key,
            packageName = sbn.packageName,
            appLabel = appLabel(sbn.packageName),
            title = title,
            text = text,
            bigText = bigText,
            subText = subText,
            messagesJson = messagesJson,
            postTime = sbn.postTime,
            channelId = notification.channelId,
            category = notification.category,
            rawExtrasJson = ExtrasJson.toJson(extras),
            contentHash = ContentHash.of(title, text, bigText, subText, messagesJson),
            icon = notification.getLargeIcon(),
        )
    }

    private fun messagesJson(notification: Notification): String? {
        val style = try {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        } catch (e: RuntimeException) {
            null
        } ?: return null
        val array = JSONArray()
        for (message in style.messages) {
            array.put(
                JSONObject()
                    .put("sender", message.person?.name?.toString() ?: JSONObject.NULL)
                    .put("text", message.text?.toString() ?: JSONObject.NULL)
                    .put("timestamp", message.timestamp),
            )
        }
        return array.toString()
    }

    private fun appLabel(packageName: String): String = labels.getOrPut(packageName) {
        try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            pm.getApplicationLabel(info).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
