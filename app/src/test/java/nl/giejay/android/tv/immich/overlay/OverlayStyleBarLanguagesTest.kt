package nl.giejay.android.tv.immich.overlay

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
    fun everyVisibilityOptionFitsOnOneLine() {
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

        val always = heightOf(R.string.overlay_visibility_always)
        listOf(R.string.overlay_visibility_on_pause, R.string.overlay_visibility_never).forEach {
            assertWithMessage("height of \"${text(it)}\"").that(heightOf(it)).isLessThan(always * TWO_LINES)
        }
    }

    private fun heightOf(@StringRes option: Int): Float {
        val node = composeRule.onNodeWithText(text(option), useUnmergedTree = true).assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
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
