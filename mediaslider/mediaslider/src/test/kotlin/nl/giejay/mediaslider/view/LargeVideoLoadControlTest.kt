package nl.giejay.mediaslider.view

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import androidx.media3.exoplayer.source.TrackGroupArray
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LargeVideoLoadControlTest {
    @Test
    fun `loading stops at half of the memory the app may use`() {
        val loadControl = startedLoadControl(maxHeapBytes = 32 * MB)

        loadControl.load(15 * MB)
        assertThat(loadControl.shouldContinueLoading(state())).isTrue()

        loadControl.load(MB)
        assertThat(loadControl.shouldContinueLoading(state())).isFalse()
    }

    @Test
    fun `playback starts when the buffer is full with only a few seconds loaded`() {
        val loadControl = startedLoadControl(maxHeapBytes = 32 * MB)

        loadControl.load(MB)
        assertThat(loadControl.shouldStartPlayback(state())).isFalse()

        loadControl.load(15 * MB)
        assertThat(loadControl.shouldStartPlayback(state())).isTrue()
    }

    private fun startedLoadControl(maxHeapBytes: Long) = largeVideoLoadControl(maxHeapBytes).apply {
        onPrepared(PLAYER)
        onTracksSelected(state(), TrackGroupArray.EMPTY, emptyArray())
    }

    private fun DefaultLoadControl.load(bytes: Long) {
        val allocator = getAllocator(PLAYER)
        repeat((bytes / allocator.individualAllocationLength).toInt()) { allocator.allocate() }
    }

    /** A video of such a high bitrate that the buffer holds only three seconds of it. */
    private fun state() = LoadControl.Parameters(
        PLAYER,
        VIDEO,
        MediaPeriodId(VIDEO.getUidOfPeriod(0)),
        0L,
        3 * C.MICROS_PER_SECOND,
        1f,
        true,
        false,
        C.TIME_UNSET,
        C.TIME_UNSET,
    )

    private companion object {
        const val MB = 1024L * 1024
        val PLAYER: PlayerId = PlayerId.UNSET
        val VIDEO = SinglePeriodTimeline(60 * C.MICROS_PER_SECOND, true, false, false, null, MediaItem.EMPTY)
    }
}
