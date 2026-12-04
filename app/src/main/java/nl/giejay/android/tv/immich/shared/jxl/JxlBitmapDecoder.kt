package nl.giejay.android.tv.immich.shared.jxl

import android.graphics.Bitmap
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.ResourceDecoder
import com.bumptech.glide.load.engine.Resource
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapResource
import com.bumptech.glide.util.ByteBufferUtil
import java.io.InputStream
import java.nio.ByteBuffer

internal class JxlBitmapDecoder(private val bitmapPool: BitmapPool) : ResourceDecoder<ByteBuffer, Bitmap> {
    override fun handles(source: ByteBuffer, options: Options): Boolean {
        val probe = source.duplicate()
        return hasJxlSignature { if (probe.hasRemaining()) probe.get().toUByte().toInt() else -1 }
    }

    override fun decode(source: ByteBuffer, width: Int, height: Int, options: Options): Resource<Bitmap>? {
        val encoded = source.slice()
        val direct = if (encoded.isDirect) encoded else ByteBuffer.allocateDirect(encoded.remaining()).apply {
            put(encoded)
            flip()
        }
        return BitmapResource.obtain(JxlNative.decode(direct, width, height), bitmapPool)
    }

    // Glide reads disk cache entries as ByteBuffers and network responses as rewindable streams.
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

    private companion object {
        val CODESTREAM_SIGNATURE = intArrayOf(0xff, 0x0a)
        val CONTAINER_SIGNATURE = intArrayOf(0, 0, 0, 12, 0x4a, 0x58, 0x4c, 0x20, 0x0d, 0x0a, 0x87, 0x0a)

        inline fun hasJxlSignature(read: () -> Int): Boolean = when (read()) {
            CODESTREAM_SIGNATURE[0] -> read() == CODESTREAM_SIGNATURE[1]
            CONTAINER_SIGNATURE[0] -> (1 until CONTAINER_SIGNATURE.size).all { read() == CONTAINER_SIGNATURE[it] }
            else -> false
        }
    }
}
