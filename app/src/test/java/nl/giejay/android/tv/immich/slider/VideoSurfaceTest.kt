package nl.giejay.android.tv.immich.slider

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.view.VideoSurface
import nl.giejay.mediaslider.view.initialVideoSurface
import nl.giejay.mediaslider.view.videoSurface
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoSurfaceTest {

    @Test
    fun drawsUprightVerticalVideoOnSurfaceView() {
        val tracks = Tracks(listOf(videoTrack(width = 720, height = 1280, rotationDegrees = 0)))

        assertThat(tracks.videoSurface(surfaceViewFailed = false)).isEqualTo(VideoSurface.SURFACE_VIEW)
    }

    @Test
    fun drawsVideoWithRotationFlagOnTextureView() {
        val tracks = Tracks(listOf(audioTrack(), videoTrack(width = 1920, height = 1080, rotationDegrees = 90)))

        assertThat(tracks.videoSurface(surfaceViewFailed = false)).isEqualTo(VideoSurface.TEXTURE_VIEW)
    }

    @Test
    fun ignoresRotationOfVideoTrackThatIsNotSelected() {
        val tracks = Tracks(
            listOf(
                videoTrack(width = 1920, height = 1080, rotationDegrees = 90, selected = false),
                videoTrack(width = 1920, height = 1080, rotationDegrees = 0),
            ),
        )

        assertThat(tracks.videoSurface(surfaceViewFailed = false)).isEqualTo(VideoSurface.SURFACE_VIEW)
    }

    @Test
    fun retriesOnTextureViewAfterSurfaceViewFailed() {
        val tracks = Tracks(listOf(videoTrack(width = 1920, height = 1080, rotationDegrees = 0)))

        assertThat(tracks.videoSurface(surfaceViewFailed = true)).isEqualTo(VideoSurface.TEXTURE_VIEW)
    }

    @Test
    fun startsUprightVideoOnSurfaceViewBeforeReadingTheStream() {
        assertThat(initialVideoSurface(orientation = 1, surfaceViewFailed = false)).isEqualTo(VideoSurface.SURFACE_VIEW)
    }

    @Test
    fun waitsForTheStreamWhenTheVideoMayBeRotated() {
        assertThat(initialVideoSurface(orientation = 6, surfaceViewFailed = false)).isNull()
    }

    @Test
    fun startsOnTextureViewAfterSurfaceViewFailed() {
        assertThat(initialVideoSurface(orientation = 1, surfaceViewFailed = true)).isEqualTo(VideoSurface.TEXTURE_VIEW)
    }

    private fun videoTrack(width: Int, height: Int, rotationDegrees: Int, selected: Boolean = true) = group(
        Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_H264)
            .setWidth(width)
            .setHeight(height)
            .setRotationDegrees(rotationDegrees)
            .build(),
        selected,
    )

    private fun audioTrack() = group(Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).build(), selected = true)

    private fun group(format: Format, selected: Boolean) = Tracks.Group(
        TrackGroup(format),
        /* adaptiveSupported = */ false,
        intArrayOf(C.FORMAT_HANDLED),
        booleanArrayOf(selected),
    )
}
