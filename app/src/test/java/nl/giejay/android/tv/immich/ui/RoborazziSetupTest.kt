package nl.giejay.android.tv.immich.ui

import android.app.Activity
import android.graphics.Color
import android.widget.FrameLayout
import android.widget.TextView
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class RoborazziSetupTest {

    @Test
    fun capturesTvViewportScreenshotOnRobolectricNativeGraphics() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val container = FrameLayout(activity).apply {
            setBackgroundColor(Color.BLACK)
            addView(
                TextView(activity).apply {
                    text = "Immich TV"
                    setTextColor(Color.WHITE)
                },
            )
        }
        activity.setContentView(container)
        val outputFile = File("src/test/screenshots/roborazzi_smoke.png")

        container.captureRoboImage(outputFile)

        // Under plain `./gradlew test` Roborazzi only writes files when recording is enabled;
        // verify the native graphics pipeline executes without error and writes when recording.
        if (System.getProperty("roborazzi.test.record") == "true") {
            assertThat(outputFile.exists()).isTrue()
            assertThat(outputFile.length()).isGreaterThan(0L)
        }
    }
}
