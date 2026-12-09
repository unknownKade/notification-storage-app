package io.github.unknownkade.notificationstorage.feedback

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import io.github.unknownkade.notificationstorage.BuildConfig

/**
 * Where "Send feedback" emails go: the FEEDBACK_EMAIL repository variable, baked in at build time.
 * Empty in local builds, where the email opens with no recipient.
 */
val FEEDBACK_EMAIL: String = BuildConfig.FEEDBACK_EMAIL

private const val GMAIL_PACKAGE = "com.google.android.gm"

/** What the user is sending feedback about, filled into the email. */
data class FeedbackInfo(
    val versionName: String,
    val versionCode: Long,
    val deviceModel: String,
    val androidRelease: String,
    val sdkInt: Int,
)

/** The email's subject, such as "Notification Storage feedback (0.2.0, build 42)". */
fun feedbackSubject(info: FeedbackInfo): String =
    "Notification Storage feedback (${info.versionName}, build ${info.versionCode})"

/** A short body with the version and build, leaving room above for the user's message. */
fun feedbackBody(info: FeedbackInfo): String = buildString {
    append("\n\n\n")
    append("---\n")
    append("App version: ${info.versionName} (build ${info.versionCode})\n")
    append("Device: ${info.deviceModel}, Android ${info.androidRelease} (API ${info.sdkInt})\n")
}

/** A mailto: link carrying the recipient, subject and body. */
fun feedbackMailto(to: String, subject: String, body: String): String =
    "mailto:${Uri.encode(to, "@")}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"

/** The installed app's version and this device, read at the time of sending. */
fun currentFeedbackInfo(context: Context): FeedbackInfo {
    val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
    return FeedbackInfo(
        versionName = pkg.versionName.orEmpty(),
        versionCode = pkg.longVersionCode,
        deviceModel = listOf(Build.MANUFACTURER, Build.MODEL).joinToString(" "),
        androidRelease = Build.VERSION.RELEASE,
        sdkInt = Build.VERSION.SDK_INT,
    )
}

/**
 * Opens a prefilled feedback email: in Gmail when it's installed, otherwise in whichever email
 * app handles mailto: links. Shows a toast when there's no email app at all.
 */
fun sendFeedback(context: Context) {
    val info = currentFeedbackInfo(context)
    val subject = feedbackSubject(info)
    val body = feedbackBody(info)
    fun intent(pkg: String?) = Intent(Intent.ACTION_SENDTO, Uri.parse(feedbackMailto(FEEDBACK_EMAIL, subject, body))).apply {
        // Some email apps read the extras instead of the mailto: query, so set both.
        if (FEEDBACK_EMAIL.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        if (pkg != null) setPackage(pkg)
    }
    // Trying the launch, rather than resolving first, avoids needing a <queries> manifest entry.
    for (candidate in listOf(intent(GMAIL_PACKAGE), intent(null))) {
        try {
            context.startActivity(candidate)
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next one.
        }
    }
    val where = if (FEEDBACK_EMAIL.isNotEmpty()) " Send feedback to $FEEDBACK_EMAIL" else ""
    Toast.makeText(context, "No email app found.$where", Toast.LENGTH_LONG).show()
}
