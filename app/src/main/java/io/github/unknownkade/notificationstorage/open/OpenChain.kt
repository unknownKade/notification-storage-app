package io.github.unknownkade.notificationstorage.open

import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import io.github.unknownkade.notificationstorage.data.db.OpenStrategy

/** One step of the tap-to-open chain. Returns true if it opened something. */
fun interface OpenStep {
    fun tryOpen(entry: NotificationEntity): Boolean
}

/**
 * Tries each step in order and stops at the first that works (spec section 3).
 * Returns the strategy that worked, or null if every step failed.
 */
class OpenChain(private val steps: List<Pair<OpenStrategy, OpenStep>>) {
    fun open(entry: NotificationEntity): OpenStrategy? =
        steps.firstOrNull { (_, step) -> step.tryOpen(entry) }?.first
}
