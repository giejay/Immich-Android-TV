package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.components.TvToggleRow
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.OverlayZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class OverlayEditorScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun overlayEditorRendersBentoAndDispatchesZoneAndFieldActions() {
        val recordedActions = mutableListOf<OverlayEditorAction>()
        val initialState = OverlayEditorUiState(
            screen = MetaDataScreen.VIEWER,
            layout = OverlayLayoutMigration.defaultViewerLayout(),
            selectedZone = OverlayZone.BOTTOM_RIGHT,
        )

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(
                    state = initialState,
                    onAction = { recordedActions.add(it) },
                )
            }
        }

        composeRule.onNodeWithText("Photo Overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Slideshow").assertIsDisplayed()
        composeRule.onNodeWithText("Screensaver").assertIsDisplayed()

        composeRule.onNodeWithText("Top left").performClick()
        composeRule.onNodeWithText("+ Camera Model").performClick()

        assertThat(recordedActions).containsExactly(
            OverlayEditorAction.SelectZone(OverlayZone.TOP_LEFT),
            OverlayEditorAction.AddField(MetaDataType.CAMERA),
        ).inOrder()

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_overlay_editor.png"))
    }

    @Test
    fun bentoBaseComponentsRenderAndMatchRoborazziBaseline() {
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                BentoComponentsShowcase()
            }
        }

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_components.png"))
    }
}

@Composable
private fun BentoComponentsShowcase() {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            ImmichTheme.components.NavItem(
                item = NavDestination(id = "albums", titleRes = R.string.albums),
                selected = true,
                onClick = {},
            )
            ImmichTheme.components.NavItem(
                item = NavDestination(id = "people", titleRes = R.string.people, badge = "12"),
                selected = false,
                onClick = {},
            )
            TvChip(label = "Selected", selected = true, onClick = {})
            TvPillButton(label = "Action", emphasized = true, onClick = {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            ImmichTheme.components.MediaCard(
                model = MediaCardModel(
                    id = "album-1",
                    title = "Summer in Italy",
                    subtitle = "24 photos",
                    badge = "24",
                ),
                onClick = {},
                modifier = Modifier.width(240.dp),
            )
            ImmichTheme.components.MediaCard(
                model = MediaCardModel(
                    id = "asset-2",
                    title = "Amalfi Sunset",
                    subtitle = "Positano",
                    selected = true,
                ),
                onClick = {},
                modifier = Modifier.width(240.dp),
            )
            ImmichTheme.components.PersonAvatar(
                model = PersonModel(id = "p1", name = "Alice"),
                onClick = {},
            )
        }
        TvToggleRow(
            title = "Use slideshow overlay",
            summary = "Reuse the slideshow overlay layout in the screensaver",
            checked = true,
            onToggle = {},
        )
    }
}
