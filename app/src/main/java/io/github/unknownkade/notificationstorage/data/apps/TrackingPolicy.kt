package io.github.unknownkade.notificationstorage.data.apps

/** Decides whether an app's notifications are saved, from its type and its own setting. */
object TrackingPolicy {

    /** [appOverride] is the app's own choice, or null to follow its type. */
    fun isTracked(
        category: AppCategory,
        trackedCategories: Set<AppCategory>,
        appOverride: Boolean?,
    ): Boolean = appOverride ?: (category in trackedCategories)

    /**
     * The app setting to store when the user switches an app to [tracked]: null (follow the
     * type) when that is what the type already does, so the app keeps following later changes.
     */
    fun overrideFor(
        tracked: Boolean,
        category: AppCategory,
        trackedCategories: Set<AppCategory>,
    ): Boolean? = if (tracked == (category in trackedCategories)) null else tracked
}
