package nl.giejay.mediaslider.view

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Build
import android.view.TextureView

/**
 * Models whose GPU reads decoded video with its two chroma (colour difference) planes swapped, which
 * turns a blue sky orange (#358). They also ignore the rotation flag on a `SurfaceView`, so rotated
 * videos can't avoid the GPU there.
 *
 * Only list a model after a report: other TVs with a chip of the same maker show the right colours.
 */
private val MODELS_WITH_SWAPPED_CHROMA = setOf(
    "AFTKA", // Fire TV Stick 4K Max (1st generation)
)

/**
 * Swaps the chroma planes back. This is RGB to YCbCr, exchange Cb and Cr, and back to RGB as one
 * matrix, for BT.709, the standard for HD video. Exchanging red and blue instead would leave green wrong.
 */
private val SWAP_CHROMA = ColorMatrix(
    floatArrayOf(
        0.0322f, 0.1082f, 0.8596f, 0f, 0f,
        0.1726f, 0.9807f, -0.1533f, 0f, 0f,
        1.1404f, -0.1275f, -0.0129f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

/** Corrects the colours of a video drawn on this view on the models that need it. */
fun TextureView.correctSwappedChroma() {
    if (Build.MODEL !in MODELS_WITH_SWAPPED_CHROMA) return
    setLayerPaint(Paint().apply { colorFilter = ColorMatrixColorFilter(SWAP_CHROMA) })
}
