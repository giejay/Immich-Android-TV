package nl.giejay.android.tv.immich.slider

import android.app.Activity
import android.view.View
import android.view.WindowInsets
import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.view.MediaSliderView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
class SliderFullScreenTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    @Test
    fun `the slideshow hides the system bars until it is closed`() {
        assertThat(requestedBars()).isEqualTo(WindowInsets.Type.systemBars())

        activity.setContentView(MediaSliderView(activity))
        ShadowLooper.idleMainLooper()
        assertThat(requestedBars()).isEqualTo(0)

        activity.setContentView(View(activity))
        ShadowLooper.idleMainLooper()
        assertThat(requestedBars()).isEqualTo(WindowInsets.Type.systemBars())
    }

    /** The system bars the window asks for. Android only tells an app which bars are really there. */
    private fun requestedBars(): Int {
        val controller = activity.window.decorView.windowInsetsController
        val requested: Int = ReflectionHelpers.callInstanceMethod(controller, "getRequestedVisibleTypes")
        return requested and WindowInsets.Type.systemBars()
    }
}
