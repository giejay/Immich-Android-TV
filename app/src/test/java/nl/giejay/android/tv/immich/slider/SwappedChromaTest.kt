package nl.giejay.android.tv.immich.slider

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.TextureView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import nl.giejay.mediaslider.view.correctSwappedChroma
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBuild
import org.robolectric.util.ReflectionHelpers
import kotlin.math.abs

private const val AFFECTED_MODEL = "AFTKA"
private const val MAX_ROUNDING_DIFFERENCE = 2

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwappedChromaTest {

    @Test
    fun restoresTheColoursOnAnAffectedModel() {
        ShadowBuild.setModel(AFFECTED_MODEL)
        val paint = requireNotNull(textureViewPaint())

        // What a swap of the chroma planes makes of each colour, and the colour it started as.
        assertDraws(paint, shown = Color.rgb(200, 132, 92), expected = Color.rgb(100, 150, 210))
        assertDraws(paint, shown = Color.rgb(82, 163, 221), expected = Color.rgb(210, 140, 70))
        assertDraws(paint, shown = Color.rgb(40, 40, 40), expected = Color.rgb(40, 40, 40))
        assertDraws(paint, shown = Color.WHITE, expected = Color.WHITE)
    }

    @Test
    fun leavesTheColoursAloneOnOtherModels() {
        ShadowBuild.setModel("BRAVIA 4K VH2")

        assertThat(textureViewPaint()?.colorFilter).isNull()
    }

    private fun textureViewPaint(): Paint? {
        val textureView = TextureView(ApplicationProvider.getApplicationContext())
        textureView.correctSwappedChroma()
        return ReflectionHelpers.getField(textureView, "mLayerPaint")
    }

    private fun assertDraws(paint: Paint, shown: Int, expected: Int) {
        val video = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { eraseColor(shown) }
        val screen = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        Canvas(screen).drawBitmap(video, 0f, 0f, paint)

        val actual = screen.getPixel(0, 0)
        val difference = listOf(Color::red, Color::green, Color::blue).maxOf { abs(it(actual) - it(expected)) }
        assertWithMessage("%s instead of %s", Integer.toHexString(actual), Integer.toHexString(expected))
            .that(difference).isAtMost(MAX_ROUNDING_DIFFERENCE)
    }
}
