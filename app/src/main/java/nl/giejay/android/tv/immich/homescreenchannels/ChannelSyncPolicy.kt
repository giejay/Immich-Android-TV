package nl.giejay.android.tv.immich.homescreenchannels

internal const val FOREGROUND_SYNC_COOLDOWN_MS = 30L * 60L * 1000L

/** Avoid re-syncing on every foreground launch when a sync already ran recently. */
internal fun shouldSkipSync(
    force: Boolean,
    lastSyncedAtMs: Long,
    nowMs: Long,
    cooldownMs: Long = FOREGROUND_SYNC_COOLDOWN_MS,
): Boolean {
    if (force || lastSyncedAtMs <= 0L || nowMs < lastSyncedAtMs) {
        return false
    }
    return (nowMs - lastSyncedAtMs) < cooldownMs
}

/** Sync the default channel before it exists (to create it) or while the launcher displays it. */
internal fun shouldSyncDefaultChannelPrograms(
    existingChannelPresent: Boolean,
    existingChannelBrowsable: Boolean,
): Boolean = !existingChannelPresent || existingChannelBrowsable

/** Keep only selected album channels that already exist and are currently browsable. */
internal fun selectBrowsableAlbumChannels(
    selectedAlbumIds: Set<String>,
    existingChannelBrowsableByAlbumId: Map<String, Boolean>,
): Set<String> = selectedAlbumIds
    .filter { existingChannelBrowsableByAlbumId[it] == true }
    .toSet()
