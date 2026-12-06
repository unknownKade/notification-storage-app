package io.github.unknownkade.notificationstorage.capture

/** What to do with a newly posted notification, given the latest stored row for its key. */
sealed interface SaveDecision {
    /** Same content as what is already stored. */
    data object Skip : SaveDecision

    data object Insert : SaveDecision

    /** Overwrite the stored row with this id (keep-latest mode). */
    data class Replace(val id: Long) : SaveDecision
}

object DedupePolicy {
    /**
     * Apps update the same notification over and over. Rows are keyed on `sbn.key` plus a
     * content hash: an identical update is skipped, and a changed one replaces the stored row
     * unless [keepAllUpdates] is on.
     */
    fun decide(
        latestId: Long?,
        latestHash: String?,
        newHash: String,
        keepAllUpdates: Boolean,
    ): SaveDecision = when {
        latestId == null -> SaveDecision.Insert
        latestHash == newHash -> SaveDecision.Skip
        keepAllUpdates -> SaveDecision.Insert
        else -> SaveDecision.Replace(latestId)
    }
}
