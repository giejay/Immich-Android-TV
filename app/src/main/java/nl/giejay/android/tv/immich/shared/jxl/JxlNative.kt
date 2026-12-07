package nl.giejay.android.tv.immich.shared.jxl

import android.graphics.Bitmap
import androidx.annotation.Keep
import java.nio.ByteBuffer

@Keep
internal object JxlNative {
    init {
        System.loadLibrary("immich_tv_jxl")
    }

    @JvmStatic
    external fun decode(encoded: ByteBuffer, width: Int, height: Int): Bitmap?

    // JNI owns the premultiplied RGBA buffer until this call returns.
    @JvmStatic
    private fun copyToBitmap(width: Int, height: Int, pixels: ByteBuffer): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            copyPixelsFromBuffer(pixels)
        }
}
