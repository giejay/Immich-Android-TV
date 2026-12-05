package nl.giejay.android.tv.immich.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class PhotoSearchScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun submitsSelectedModeAndShowsEmptyResults() {
        var state by mutableStateOf(PhotoSearchUiState())
        var submitted: PhotoSearchMode? = null
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(
                    state = state,
                    onEdit = { update -> state = state.copy(filters = update(state.filters)) },
                    onSubmit = {
                        submitted = state.filters.mode
                        state = state.copy(searched = true)
                    },
                    onClear = {},
                    onMore = {},
                    onAsset = {},
                )
            }
        }

        composeRule.onNodeWithText("Search type").performClick()
        composeRule.onNodeWithText("OCR").performClick()
        composeRule.onNodeWithText("OCR").assertIsDisplayed()
        composeRule.onNodeWithText("Search").performClick()

        composeRule.onNodeWithText("No matching photos or videos.").assertIsDisplayed()
        assertThat(submitted).isEqualTo(PhotoSearchMode.OCR)
    }
}
