package io.github.unknownkade.notificationstorage.data.apps

/**
 * Decides whether an app's saved notifications are cleared from the notification shade, from
 * its type and its own setting. Works like [TrackingPolicy], on a separate set of types.
 */
object ShadeClearPolicy {

    /** [appOverride] is the app's own choice, or null to follow its type. */
    fun appliesTo(
        category: AppCategory,
        clearCategories: Set<AppCategory>,
        appOverride: Boolean?,
    ): Boolean = appOverride ?: (category in clearCategories)

    /** The app setting to store when the user switches an app to [clear]; null when its type already does that. */
    fun overrideFor(
        clear: Boolean,
        category: AppCategory,
        clearCategories: Set<AppCategory>,
    ): Boolean? = if (clear == (category in clearCategories)) null else clear
}
