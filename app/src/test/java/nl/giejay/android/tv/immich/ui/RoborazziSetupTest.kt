package nl.giejay.android.tv.immich.ui

import android.content.Context
import android.graphics.Color
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class RoborazziSetupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun capturesTvViewportScreenshotOnRobolectricNativeGraphics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            addView(
                TextView(context).apply {
                    text = "Immich TV"
                    setTextColor(Color.WHITE)
                },
            )
        }
        val outputFile = File(tempFolder.root, "smoke.png")

        container.captureRoboImage(outputFile)

        // Under plain `./gradlew test` Roborazzi only writes files when recording is enabled;
        // verify the native graphics pipeline executes without error and writes when recording.
        if (System.getProperty("roborazzi.test.record") == "true") {
            assertThat(outputFile.exists()).isTrue()
            assertThat(outputFile.length()).isGreaterThan(0L)
        }
    }
}
