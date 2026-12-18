package nl.giejay.android.tv.immich.shared

import java.io.File

private const val BYTES_PER_MB = 1024L * 1024L

// Glide keeps the cache at or below its limit; the journal and in-flight entries add a little on top.
private const val SLACK_BYTES = 8 * BYTES_PER_MB

/** Disk budget for Glide's image cache; never below 1 MB so a bad stored value cannot disable caching. */
internal fun imageCacheBytes(megabytes: Int): Long = megabytes.coerceAtLeast(1) * BYTES_PER_MB

/**
 * Deletes the whole cache directory when it holds more than [limitBytes], so lowering the setting
 * frees the space right away. Glide's disk cache only trims itself while writing new entries, which
 * leaves a previously larger cache on disk. Must run before Glide opens the directory.
 */
internal fun discardCacheOverLimit(directory: File, limitBytes: Long): Boolean {
    val size = directory.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    return size > limitBytes + SLACK_BYTES && directory.deleteRecursively()
}
