package nl.giejay.mediaslider.view

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl

private const val MIN_BUFFER_MS = 10_000
private const val MAX_BUFFER_MS = 300_000
private const val BUFFER_FOR_PLAYBACK_MS = 4_000

/** The other half stays free for the rest of the app, and to give the garbage collector room. */
private const val HEAP_SHARE = 2

/**
 * Loads more of a video ahead than usual, so large original files keep playing on a slow network.
 *
 * ExoPlayer keeps its buffer on the Java heap, which is much smaller than the memory of the device.
 * A buffer that fills the heap makes the video stutter and ends in an `OutOfMemoryError` (#241), so
 * the limit is a share of [maxHeapBytes] and also applies while less than [MIN_BUFFER_MS] is loaded.
 */
@OptIn(UnstableApi::class)
internal fun largeVideoLoadControl(maxHeapBytes: Long = Runtime.getRuntime().maxMemory()): DefaultLoadControl =
    DefaultLoadControl.Builder()
        .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, BUFFER_FOR_PLAYBACK_MS, BUFFER_FOR_PLAYBACK_MS)
        .setTargetBufferBytes((maxHeapBytes / HEAP_SHARE).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()
