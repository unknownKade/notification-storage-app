package io.github.unknownkade.notificationstorage.data.apps

/**
 * App types for the "which notifications are tracked" setting. Each type can be turned off as
 * a whole, and each app can override its type.
 */
enum class AppCategory(
    val label: String,
    val description: String,
    /** Whether the type is tracked until the user changes it. */
    val trackedByDefault: Boolean = true,
) {
    MESSAGING("Messaging & calls", "Chat, SMS, phone and video call apps"),
    EMAIL("Email", "Mail apps"),
    SOCIAL("Social", "Social networks and communities"),
    SHOPPING("Shopping", "Stores, marketplaces and delivery"),

    /** Off by default: the spec's sensitive-app exclusions (banking, authenticators, passwords). */
    FINANCE(
        "Finance & security",
        "Banking, payments, authenticators and password managers",
        trackedByDefault = false,
    ),
    NEWS("News", "News and reading apps"),
    GAMES("Games", "Games"),
    MEDIA("Media", "Music, video, podcasts and photos"),
    PRODUCTIVITY("Productivity", "Calendar, notes, files and work tools"),
    TRAVEL("Travel & maps", "Maps, rides, transit and travel"),
    SYSTEM("System", "Android and preinstalled system apps"),
    OTHER("Other", "Apps that don't fit another type"),
    ;

    companion object {
        /** The types tracked when the user hasn't changed any. */
        val defaultTracked: Set<AppCategory> = entries.filter { it.trackedByDefault }.toSet()

        /**
         * The tracked types, given the names of the types the user switched away from their
         * default. Storing only the changes lets a type added later start at its own default.
         */
        fun tracked(toggledNames: Set<String>): Set<AppCategory> =
            entries.filter { it.trackedByDefault != (it.name in toggledNames) }.toSet()
    }
}
