package nl.giejay.android.tv.immich.overlay

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertWithMessage
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.overlay.OverlayZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.text.NumberFormat

/** The style options have longer names in most languages, and all of them must stay readable. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class OverlayStyleBarLanguagesTest(private val language: String) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    init {
        RuntimeEnvironment.setQualifiers("+$language")
    }

    @Test
    fun everyOptionFitsOnOneLine() {
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(
                    state = OverlayEditorUiState(
                        screen = MetaDataScreen.VIEWER,
                        layout = OverlayLayoutMigration.defaultViewerLayout(),
                        selectedZone = OverlayZone.BOTTOM_RIGHT,
                    ),
                    onAction = {},
                )
            }
        }

        val scale = boundsOf(R.string.overlay_scale_label)
        val brightness = boundsOf(R.string.overlay_brightness_label)
        assertWithMessage("brightness row").that(brightness.top).isEqualTo(scale.top)
        assertWithMessage("brightness column").that(brightness.left)
            .isEqualTo(boundsOf(R.string.overlay_visibility_label).left)

        val percent = NumberFormat.getPercentInstance(composeRule.activity.resources.configuration.locales[0])
        listOf(0.6, 0.8, 1.0).forEach {
            composeRule.onNodeWithText(percent.format(it)).assertIsDisplayed()
        }
        val always = heightOf(R.string.overlay_visibility_always)
        listOf(R.string.overlay_visibility_on_pause, R.string.overlay_visibility_never).forEach {
            assertWithMessage("height of \"${text(it)}\"").that(heightOf(it)).isLessThan(always * TWO_LINES)
        }

        composeRule.onNodeWithTag("overlay_field_CITY").performClick()
        val panel = composeRule.onNodeWithTag("overlay_field_actions_CITY").getUnclippedBoundsInRoot()
        listOf("size_HEADLINE", "color_MINT", "shadow", "remove").forEach {
            val option = composeRule.onNodeWithTag("overlay_field_$it").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertWithMessage("right side of $it").that(option.right).isAtMost(panel.right)
        }
    }

    private fun boundsOf(@StringRes option: Int) =
        composeRule.onNodeWithText(text(option), useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()

    private fun heightOf(@StringRes option: Int): Float {
        val bounds = boundsOf(option)
        assertWithMessage("width of \"${text(option)}\"").that((bounds.right - bounds.left) > 0.dp).isTrue()
        return (bounds.bottom - bounds.top).value
    }

    private fun text(@StringRes id: Int) = composeRule.activity.getString(id)

    companion object {
        /** The selected option is bold, so heights differ slightly; a second line nearly doubles them. */
        private const val TWO_LINES = 1.5f

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages() = listOf("en", "cs", "de", "es", "fr", "ru", "zh-rCN")
    }
}
