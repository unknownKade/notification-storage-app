package io.github.unknownkade.notificationstorage.data.apps

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Looks up an installed app's type, cached in memory so the capture path stays fast. */
@Singleton
class AppCategoryResolver @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val packageManager = context.packageManager
    private val cache = ConcurrentHashMap<String, AppCategory>()

    fun categoryOf(packageName: String): AppCategory =
        cache.getOrPut(packageName) { resolve(packageName) }

    private fun resolve(packageName: String): AppCategory {
        val info = try {
            packageManager.getApplicationInfo(packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
        return AppCategoryClassifier.classify(
            packageName = packageName,
            declaredCategory = info?.category ?: ApplicationInfo.CATEGORY_UNDEFINED,
            isSystemApp = info != null && (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
        )
    }
}
