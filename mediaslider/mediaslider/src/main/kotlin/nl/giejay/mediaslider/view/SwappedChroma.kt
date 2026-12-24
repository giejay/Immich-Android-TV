package nl.giejay.mediaslider.view

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.TextureView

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

/**
 * Corrects the colours of a video drawn on this view, for devices whose GPU reads decoded video with
 * its two chroma (colour difference) planes swapped, which turns a blue sky orange (#358). Seen on the
 * Fire TV Stick 4K Max. The app can't detect the fault, so the viewer turns the correction on.
 */
fun TextureView.correctSwappedChroma() {
    setLayerPaint(Paint().apply { colorFilter = ColorMatrixColorFilter(SWAP_CHROMA) })
}
