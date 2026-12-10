package nl.giejay.android.tv.immich.slider

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.fragment.app.FragmentActivity
import androidx.media3.common.PlaybackException
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.zeuskartik.mediaslider.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.mediaslider.adapter.ScreenSlidePagerAdapter
import nl.giejay.mediaslider.config.ImageConfig
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.view.ExoPlayerListener
import nl.giejay.mediaslider.view.TouchImageView
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class ScreenSlidePagerAdapterTest {

    @get:Rule
    val server = MockWebServer()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.init(context)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fallsBackToPreviewAndHidesProgressBarWhenOriginalFailsToDecode() = runBlocking {
        val pngStream = ByteArrayOutputStream()
        Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
            compress(Bitmap.CompressFormat.PNG, 100, pngStream)
        }
        val pngBytes = pngStream.toByteArray()

        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val container = FrameLayout(activity)
        activity.setContentView(container)
        val requestedPaths = CopyOnWriteArrayList<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestedPaths += request.path.orEmpty()
                return when (request.path) {
                    "/original" -> MockResponse().setResponseCode(500)
                    "/preview" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "image/png")
                        .setBody(Buffer().write(pngBytes))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        val item = SliderItemViewHolder(
            SliderItem(
                id = "asset-1",
                url = server.url("/original").toString(),
                type = SliderItemType.IMAGE,
                orientation = 1,
                metaData = emptyMap(),
                thumbnailUrl = server.url("/preview").toString(),
                isPanorama = false,
            ),
        )
        val adapter = ScreenSlidePagerAdapter(
            context = activity,
            items = listOf(item),
            config = MediaSliderConfiguration(image = ImageConfig(isOnlyUseThumbnails = false)),
            currentIndex = { 0 },
            exoPlayerListener = object : ExoPlayerListener {
                override fun onPlaybackStateChanged(playbackState: Int) = Unit
                override fun onIsPlayingChanged(isPlaying: Boolean) = Unit
                override fun onPlayerError(error: PlaybackException) = Unit
            },
        )

        val view = adapter.instantiateItem(container, 0) as View
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val imageView = view.findViewById<TouchImageView>(R.id.mBigImage)
        val progressBar = view.findViewById<ProgressBar>(R.id.mProgressBar)

        withTimeout(5_000L) {
            while (progressBar.visibility != View.GONE || imageView.drawable == null) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                delay(25L)
            }
        }

        assertThat(requestedPaths).containsAtLeast("/original", "/preview")
        assertThat(imageView.drawable).isNotNull()
        assertThat(progressBar.visibility).isEqualTo(View.GONE)
    }
}
