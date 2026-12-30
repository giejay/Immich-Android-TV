package nl.giejay.android.tv.immich.screensaver

import android.app.Activity
import android.view.View
import android.widget.TextView
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.mediaslider.view.MediaSliderView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class ScreenSaverErrorViewTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    @Test
    fun `the picture and text keep moving and stay on the screen`() {
        val view = ScreenSaverErrorView(activity, Random(seed = 1))
        activity.setContentView(view)
        view.setMessage(R.string.no_assets_for_screensaver)
        ShadowLooper.idleMainLooper()

        val spots = List(5) {
            val content = view.getChildAt(0)
            assertThat(content.x).isAtLeast(0f)
            assertThat(content.y).isAtLeast(0f)
            assertThat(content.x + content.width).isAtMost(view.width.toFloat())
            assertThat(content.y + content.height).isAtMost(view.height.toFloat())
            ShadowLooper.idleMainLooper(
                ScreenSaverErrorView.MOVE_INTERVAL_MILLIS + 2 * ScreenSaverErrorView.FADE_MILLIS,
                TimeUnit.MILLISECONDS,
            )
            content.x to content.y
        }

        assertThat(spots.distinct()).hasSize(5)
        view.captureRoboImage(File("src/test/screenshots/screensaver_error.png"))
    }

    @Test
    fun `the error covers the slider until there are photos`() {
        val slider = MediaSliderView(activity)
        activity.setContentView(slider)

        slider.showScreenSaverError(R.string.could_not_load_assets)
        slider.showScreenSaverError(R.string.no_assets_for_screensaver)
        ShadowLooper.idleMainLooper()

        val error = slider.findViewById<View>(R.id.screensaver_error)
        assertThat(error.width).isEqualTo(slider.width)
        assertThat(error.height).isEqualTo(slider.height)
        assertThat(error.findViewById<TextView>(R.id.screensaver_error_message).text.toString())
            .isEqualTo(activity.getString(R.string.no_assets_for_screensaver))

        slider.hideScreenSaverError()
        assertThat(slider.findViewById<View>(R.id.screensaver_error)).isNull()
    }
}
