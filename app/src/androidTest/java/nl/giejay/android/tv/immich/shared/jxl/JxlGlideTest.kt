package nl.giejay.android.tv.immich.shared.jxl

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestManager
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.target.Target
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class JxlGlideTest {
    @get:Rule
    val server = MockWebServer()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var images: RequestManager

    @Before
    fun initializeViewerOnMainThread() {
        instrumentation.runOnMainSync {
            images = Glide.with(instrumentation.targetContext)
        }
    }

    @Test
    fun displaysJxlOriginalFromNetworkWithAlpha() {
        enqueueFixture("srgb_alpha.jxl")

        val bitmap = load("/api/assets/1/original", DiskCacheStrategy.NONE)

        assertEquals(2, bitmap.width)
        assertEquals(1, bitmap.height)
        val left = bitmap.getPixel(0, 0)
        assertTrue(abs(Color.alpha(left) - 128) <= 2)
        assertTrue(abs(Color.red(left) - 255) <= 2)
        assertTrue(Color.green(left) <= 2)
        assertTrue(Color.blue(left) <= 2)
        assertEquals(Color.BLUE, bitmap.getPixel(1, 0))
    }

    @Test
    fun displaysResizedJxlContainerFromDiskCache() {
        enqueueFixture("jpeg_icc.jxl")
        val path = "/api/assets/2/thumbnail?size=preview"

        load(path, DiskCacheStrategy.DATA, size = 8)
        val bitmap = load(path, DiskCacheStrategy.DATA, size = 8, cacheOnly = true)

        assertEquals(1, server.requestCount)
        assertEquals(8, bitmap.width)
        assertEquals(8, bitmap.height)
        val pixel = bitmap.getPixel(0, 0)
        assertTrue(abs(Color.red(pixel) - 210) <= 5)
        assertTrue(abs(Color.green(pixel) - 119) <= 5)
        assertTrue(abs(Color.blue(pixel) - 65) <= 5)
    }

    @Test
    fun decodesHdrPqJxlWithMonotonicGrayscale() {
        enqueueFixture("pq_grays.jxl")
        val bitmap = load("/api/assets/3/original", DiskCacheStrategy.NONE)

        val levels = (0 until bitmap.width).map { x ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                bitmap.getColor(x, 0).green()
            } else {
                Color.green(bitmap.getPixel(x, 0)) / 255f
            }
        }
        assertTrue("Expected >= 3 pixels, got $levels", levels.size >= 3)
        assertTrue(
            "Expected strictly increasing levels for config=${bitmap.config}, cs=${bitmap.colorSpace}, got $levels",
            levels.zipWithNext().all { (a, b) -> a < b },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            assertEquals(ColorSpace.get(ColorSpace.Named.BT2020_PQ), bitmap.colorSpace)
        } else {
            assertTrue("Expected SDR tone-mapped levels, got $levels", levels[2] < 1f)
        }
    }

    @Test
    fun ordinaryPngStillLoadsThroughGlide() {
        val png = ByteArrayOutputStream()
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
            compress(Bitmap.CompressFormat.PNG, 100, png)
        }
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "image/png")
                .setBody(Buffer().write(png.toByteArray())),
        )

        assertEquals(Color.GREEN, load("/api/assets/4/original", DiskCacheStrategy.NONE).getPixel(0, 0))
    }

    private fun enqueueFixture(name: String) {
        val bytes = instrumentation.context.assets.open(name).use { it.readBytes() }
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "image/jxl")
                .setBody(Buffer().write(bytes)),
        )
    }

    private fun load(
        path: String,
        cache: DiskCacheStrategy,
        size: Int = Target.SIZE_ORIGINAL,
        cacheOnly: Boolean = false,
    ): Bitmap {
        val target = images.load(server.url(path).toString())
            .skipMemoryCache(true)
            .diskCacheStrategy(cache)
            .onlyRetrieveFromCache(cacheOnly)
            .dontTransform()
            .submit(size, size)
        return try {
            val drawable = target.get(10, TimeUnit.SECONDS) as BitmapDrawable
            val config = drawable.bitmap.config ?: Bitmap.Config.ARGB_8888
            drawable.bitmap.copy(config, false)
        } finally {
            images.clear(target)
        }
    }
}
