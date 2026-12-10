package nl.giejay.android.tv.immich.shared.jxl

import android.graphics.Bitmap
import com.awxkee.jxlcoder.JxlCoder
import com.awxkee.jxlcoder.JxlResizeFilter
import com.awxkee.jxlcoder.PreferredColorConfig
import com.awxkee.jxlcoder.ScaleMode
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.ResourceDecoder
import com.bumptech.glide.load.engine.Resource
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapResource
import com.bumptech.glide.load.resource.bitmap.Downsampler
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.util.ByteBufferUtil
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer

private const val BYTE_MASK = 0xFF
private val CODESTREAM_SIGNATURE = byteArrayOf(0xFF.toByte(), 0x0A)
private val CONTAINER_SIGNATURE = byteArrayOf(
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
)

/**
 * Decodes JPEG XL images (both bare codestreams and ISOBMFF containers) for Glide via `jxl-coder`.
 */
internal class JxlBitmapDecoder(
    private val bitmapPool: BitmapPool,
    private val decodeNative: (ByteBuffer, Int, Int, PreferredColorConfig) -> Bitmap = ::decodeWithJxlCoder,
) : ResourceDecoder<ByteBuffer, Bitmap> {

    override fun handles(source: ByteBuffer, options: Options): Boolean {
        val probe = source.duplicate()
        return hasJxlSignature { if (probe.hasRemaining()) probe.get().toInt() and BYTE_MASK else -1 }
    }

    @Suppress("TooGenericExceptionCaught")
    override fun decode(source: ByteBuffer, width: Int, height: Int, options: Options): Resource<Bitmap>? {
        val targetWidth = if (width == Target.SIZE_ORIGINAL || width <= 0) -1 else width
        val targetHeight = if (height == Target.SIZE_ORIGINAL || height <= 0) -1 else height
        val colorConfig = if (options[Downsampler.DECODE_FORMAT] === DecodeFormat.PREFER_RGB_565) {
            PreferredColorConfig.RGB_565
        } else {
            // Software bitmap ensures Glide transformations and Compose Bitmap.copy() always work.
            PreferredColorConfig.DEFAULT
        }
        val slice = source.slice()
        val direct = if (slice.isDirect && slice.remaining() == slice.capacity()) {
            slice
        } else {
            ByteBuffer.allocateDirect(slice.remaining()).apply {
                put(slice)
                flip()
            }
        }
        val bitmap = try {
            decodeNative(direct, targetWidth, targetHeight, colorConfig)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // jxl-coder's JNI layer raises java.lang.Exception directly on malformed/OOM inputs.
            throw IOException("Failed to decode JPEG XL image", e)
        }
        return BitmapResource.obtain(bitmap, bitmapPool)
    }

    /** Rewindable stream decoder delegating buffered JXL payloads to [JxlBitmapDecoder]. */
    class Stream(private val buffers: JxlBitmapDecoder) : ResourceDecoder<InputStream, Bitmap> {
        override fun handles(source: InputStream, options: Options): Boolean {
            if (!source.markSupported()) return false
            source.mark(CONTAINER_SIGNATURE.size)
            return try {
                hasJxlSignature(source::read)
            } finally {
                source.reset()
            }
        }

        override fun decode(source: InputStream, width: Int, height: Int, options: Options): Resource<Bitmap>? =
            buffers.decode(ByteBufferUtil.fromStream(source), width, height, options)
    }
}

private fun decodeWithJxlCoder(
    directBuffer: ByteBuffer,
    width: Int,
    height: Int,
    colorConfig: PreferredColorConfig,
): Bitmap = JxlCoder.decodeSampled(
    byteArray = directBuffer,
    width = width,
    height = height,
    preferredColorConfig = colorConfig,
    scaleMode = ScaleMode.FIT,
    jxlResizeFilter = JxlResizeFilter.CATMULL_ROM,
)

private inline fun hasJxlSignature(nextByte: () -> Int): Boolean {
    val b0 = nextByte()
    val b1 = nextByte()
    val matchesCodestream = b0 == (CODESTREAM_SIGNATURE[0].toInt() and BYTE_MASK) &&
        b1 == (CODESTREAM_SIGNATURE[1].toInt() and BYTE_MASK)
    val matchesContainerPrefix = b0 == (CONTAINER_SIGNATURE[0].toInt() and BYTE_MASK) &&
        b1 == (CONTAINER_SIGNATURE[1].toInt() and BYTE_MASK)
    return when {
        b0 < 0 || b1 < 0 -> false
        matchesCodestream -> true
        !matchesContainerPrefix -> false
        else -> (2 until CONTAINER_SIGNATURE.size).all { idx ->
            nextByte() == (CONTAINER_SIGNATURE[idx].toInt() and BYTE_MASK)
        }
    }
}
