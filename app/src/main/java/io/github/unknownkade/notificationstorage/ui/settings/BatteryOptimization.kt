package io.github.unknownkade.notificationstorage.ui.settings

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings

/**
 * Some phones (Samsung, Xiaomi and others) stop background apps aggressively, which can
 * disconnect the notification listener. An exemption from battery optimization helps.
 */
object BatteryOptimization {

    fun isExempt(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) ?: false

    /** Opens the system list where the user can set this app to "not optimized". */
    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
