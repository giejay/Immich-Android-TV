package nl.giejay.android.tv.immich.shared.jxl

import android.graphics.Bitmap
import com.awxkee.jxlcoder.PreferredColorConfig
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPoolAdapter
import com.bumptech.glide.load.resource.bitmap.Downsampler
import com.bumptech.glide.request.target.Target
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer

@RunWith(RobolectricTestRunner::class)
class JxlBitmapDecoderTest {

    private val options = Options()
    private val bitmapPool = BitmapPoolAdapter()

    private fun codestreamBytes(): ByteArray = byteArrayOf(0xFF.toByte(), 0x0A, 0x12, 0x34)

    private fun containerBytes(): ByteArray = byteArrayOf(
        0x00,
        0x00,
        0x00,
        0x0C,
        0x4A,
        0x58,
        0x4C,
        0x20,
        0x0D,
        0x0A,
        0x87.toByte(),
        0x0A,
        0x00,
        0x00,
    )

    @Test
    fun handlesCodestreamAndContainerWithoutConsumingByteBuffer() {
        val decoder = JxlBitmapDecoder(bitmapPool) { _, _, _, _ ->
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }

        val codestream = ByteBuffer.wrap(codestreamBytes())
        codestream.position(0)
        assertThat(decoder.handles(codestream, options)).isTrue()
        assertThat(codestream.position()).isEqualTo(0)

        val twoByteCodestream = ByteBuffer.wrap(byteArrayOf(0xFF.toByte(), 0x0A))
        assertThat(decoder.handles(twoByteCodestream, options)).isTrue()

        val container = ByteBuffer.wrap(containerBytes())
        assertThat(decoder.handles(container, options)).isTrue()
        assertThat(container.position()).isEqualTo(0)
    }

    @Test
    fun rejectsNonJxlAndShortBuffers() {
        val decoder = JxlBitmapDecoder(bitmapPool) { _, _, _, _ ->
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }

        assertThat(decoder.handles(ByteBuffer.allocate(0), options)).isFalse()
        assertThat(decoder.handles(ByteBuffer.wrap(byteArrayOf(0xFF.toByte())), options)).isFalse()
        assertThat(decoder.handles(ByteBuffer.wrap(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)), options)).isFalse()
        assertThat(decoder.handles(ByteBuffer.wrap(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())), options))
            .isFalse()
        assertThat(decoder.handles(ByteBuffer.wrap(containerBytes().copyOfRange(0, 11)), options)).isFalse()
    }

    @Test
    fun streamDecoderRewindsMarkableStreamsAndRejectsNonMarkableStreams() {
        val bufferDecoder = JxlBitmapDecoder(bitmapPool) { _, _, _, _ ->
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }
        val streamDecoder = JxlBitmapDecoder.Stream(bufferDecoder)

        val stream = ByteArrayInputStream(containerBytes())
        assertThat(streamDecoder.handles(stream, options)).isTrue()
        assertThat(stream.available()).isEqualTo(containerBytes().size)

        val nonMarkable = object : InputStream() {
            override fun read(): Int = -1
            override fun markSupported(): Boolean = false
        }
        assertThat(streamDecoder.handles(nonMarkable, options)).isFalse()
    }

    @Test
    fun decodeMapsDimensionsFormatAndCopiesNonDirectOrSlicedBuffers() {
        var capturedWidth = 0
        var capturedHeight = 0
        var capturedConfig: PreferredColorConfig? = null
        var capturedDirect = false
        var capturedRemaining = 0
        var capturedCapacity = 0

        val decoder = JxlBitmapDecoder(bitmapPool) { buffer, w, h, config ->
            capturedWidth = w
            capturedHeight = h
            capturedConfig = config
            capturedDirect = buffer.isDirect
            capturedRemaining = buffer.remaining()
            capturedCapacity = buffer.capacity()
            Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888)
        }

        val backingDirect = ByteBuffer.allocateDirect(8).apply {
            put(byteArrayOf(1, 2))
            put(codestreamBytes())
            limit(6)
            position(2)
        }
        val resource = decoder.decode(backingDirect, Target.SIZE_ORIGINAL, 720, options)!!

        assertThat(resource.get().width).isEqualTo(4)
        assertThat(capturedWidth).isEqualTo(-1)
        assertThat(capturedHeight).isEqualTo(720)
        assertThat(capturedConfig).isEqualTo(PreferredColorConfig.DEFAULT)
        assertThat(capturedDirect).isTrue()
        assertThat(capturedRemaining).isEqualTo(4)
        assertThat(capturedCapacity).isEqualTo(4)

        val rgb565Options = Options().set(Downsampler.DECODE_FORMAT, DecodeFormat.PREFER_RGB_565)
        decoder.decode(ByteBuffer.wrap(codestreamBytes()), 320, 240, rgb565Options)
        assertThat(capturedWidth).isEqualTo(320)
        assertThat(capturedHeight).isEqualTo(240)
        assertThat(capturedConfig).isEqualTo(PreferredColorConfig.RGB_565)
    }

    @Test
    fun decodeWrapsNativeExceptionsAsIoException() {
        val decoder = JxlBitmapDecoder(bitmapPool) { _, _, _, _ ->
            throw IllegalStateException("corrupt jxl")
        }

        val thrown = assertThrows(IOException::class.java) {
            decoder.decode(ByteBuffer.wrap(codestreamBytes()), 100, 100, options)
        }
        assertThat(thrown).hasMessageThat().contains("JPEG XL")
    }
}
