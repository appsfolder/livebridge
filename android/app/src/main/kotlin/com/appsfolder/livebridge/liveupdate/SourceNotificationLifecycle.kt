package com.appsfolder.livebridge.liveupdate

/** Worker-thread owned. Tracks keys only; never retains notification images/content. */
internal class SourceNotificationLifecycle {
    private val observed = mutableSetOf<String>()
    private val intentionallyRemoved = mutableSetOf<String>()

    /**
     * Records a fresh post for [key].
     * Returns true if [key] had been intentionally removed (so this post is a brand new
     * notification after cancellation rather than a poll of an already-active one).
     */
    fun posted(key: String): Boolean {
        observed.add(key)
        return intentionallyRemoved.remove(key)
    }

    fun retainMirrorAfterRemoval(key: String) {
        observed.add(key)
        intentionallyRemoved.add(key)
    }

    fun removed(key: String): Boolean {
        if (key in intentionallyRemoved) return false
        observed.remove(key)
        return true
    }

    /** Call only with a successful, complete snapshot. */
    fun reconcile(activeKeys: Set<String>, retainedMirrorKeys: Set<String>): Set<String> {
        intentionallyRemoved.retainAll(retainedMirrorKeys)
        val missing = observed - activeKeys - intentionallyRemoved
        observed.removeAll(missing)
        observed.addAll(activeKeys)
        return missing
    }

    fun cancelRetention(key: String) { intentionallyRemoved.remove(key) }
}

/**
 * Decides whether a mirrored source notification should be snoozed vs cancelled when hiding
 * duplicates. Clearable, non-ongoing, non-progress notifications (including messaging apps
 * with Reply / Mark as read actions) MUST be cancelled — snoozing them causes Android's
 * SnoozeHelper to silently swallow all future notifications posted with the same key/ID.
 */
internal object OriginalDismissStrategy {
    fun shouldSnoozeInsteadOfCancel(
        isOngoing: Boolean,
        isClearable: Boolean,
        isProgressDedup: Boolean,
        progressMax: Int,
        progressIndeterminate: Boolean
    ): Boolean {
        return isOngoing ||
            !isClearable ||
            isProgressDedup ||
            progressMax > 0 ||
            progressIndeterminate
    }
}
