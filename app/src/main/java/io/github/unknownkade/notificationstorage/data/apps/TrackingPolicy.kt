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

    /**
     * The stored entries whose app is tracked right now. Turning an app or type off hides its
     * stored entries straight away without deleting them; turning it back on shows them again.
     * [overrides] holds each app's own choice; apps not in it follow their type.
     */
    fun <T> visibleOnly(
        entries: List<T>,
        packageOf: (T) -> String,
        categoryOf: (String) -> AppCategory,
        trackedCategories: Set<AppCategory>,
        overrides: Map<String, Boolean>,
    ): List<T> {
        val byPackage = HashMap<String, Boolean>()
        return entries.filter { entry ->
            val pkg = packageOf(entry)
            byPackage.getOrPut(pkg) { isTracked(categoryOf(pkg), trackedCategories, overrides[pkg]) }
        }
    }
}
