package nl.giejay.android.tv.immich.shared.jxl

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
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
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class JxlGlideTest {
    @get:Rule val server = MockWebServer()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var images: RequestManager

    @Before
    fun initializeViewerOnMainThread() {
        instrumentation.runOnMainSync { images = Glide.with(instrumentation.targetContext) }
    }

    @Test
    fun displaysJxlOriginalFromNetworkWithAlpha() {
        enqueueFixture("srgb_alpha.jxl")

        val bitmap = load("/api/assets/1/original", DiskCacheStrategy.NONE)

        assertEquals(2, bitmap.width)
        assertEquals(1, bitmap.height)
        assertEquals(Color.argb(128, 255, 0, 0), bitmap.getPixel(0, 0))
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
        assertTrue(abs(Color.red(pixel) - 210) <= 3)
        assertTrue(abs(Color.green(pixel) - 119) <= 3)
        assertTrue(abs(Color.blue(pixel) - 65) <= 3)
    }

    @Test
    fun toneMapsHdrJxlToSrgb() {
        enqueueFixture("pq_grays.jxl")
        val bitmap = load("/api/assets/3/original", DiskCacheStrategy.NONE)

        val levels = (0 until bitmap.width).map { Color.green(bitmap.getPixel(it, 0)) }
        assertTrue(levels.size >= 3)
        assertTrue(levels.zipWithNext().all { (a, b) -> a < b })
        assertTrue(levels[2] < 255)
    }

    @Test
    fun ordinaryPngStillLoadsThroughGlide() {
        val png = ByteArrayOutputStream()
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
            compress(Bitmap.CompressFormat.PNG, 100, png)
        }
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody(Buffer().write(png.toByteArray())))

        assertEquals(Color.GREEN, load("/api/assets/4/original", DiskCacheStrategy.NONE).getPixel(0, 0))
    }

    // Fixtures come from native/crates/codecs/tests in the pinned Immich release.
    private fun enqueueFixture(name: String) {
        val bytes = instrumentation.context.assets.open(name).use { it.readBytes() }
        server.enqueue(MockResponse().setHeader("Content-Type", "image/jxl").setBody(Buffer().write(bytes)))
    }

    private fun load(
        path: String,
        cache: DiskCacheStrategy,
        size: Int = Target.SIZE_ORIGINAL,
        cacheOnly: Boolean = false,
    ): Bitmap {
        val target = images.load(server.url(path).toString())
            .skipMemoryCache(true).diskCacheStrategy(cache).onlyRetrieveFromCache(cacheOnly)
            .dontTransform().submit(size, size)
        return try {
            val drawable = target.get(10, TimeUnit.SECONDS) as BitmapDrawable
            drawable.bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } finally {
            images.clear(target)
        }
    }
}
