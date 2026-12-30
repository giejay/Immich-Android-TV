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
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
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
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayTextColor
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.TextBrightness
import nl.giejay.mediaslider.overlay.TextScale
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

        composeRule.onNodeWithTag("overlay_zone_TOP_LEFT").performClick()
        composeRule.onNodeWithTag("overlay_add_field_row").performClick()
        composeRule.onNodeWithText("Camera Model").performClick()

        assertThat(recordedActions).containsExactly(
            OverlayEditorAction.SelectZone(OverlayZone.TOP_LEFT),
            OverlayEditorAction.AddField(MetaDataType.CAMERA),
        ).inOrder()

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_overlay_editor.png"))
    }

    @Test
    fun theHeaderOffersTheScreensaverReuseToggleWhileEditingTheSlideshowLayout() {
        val recordedActions = mutableListOf<OverlayEditorAction>()
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(
                    state = OverlayEditorUiState(screen = MetaDataScreen.VIEWER),
                    onAction = { recordedActions.add(it) },
                )
            }
        }

        composeRule.onNodeWithTag("overlay_screensaver_reuse").assertIsDisplayed().performClick()

        assertThat(recordedActions)
            .containsExactly(OverlayEditorAction.SetScreensaverUsesSliderOverlay(true))
    }

    private fun mutableLayoutState(): OverlayEditorUiState = OverlayEditorUiState(
        screen = MetaDataScreen.VIEWER,
        layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.BOTTOM_LEFT to listOf(
                    OverlayField(MetaDataType.DATE),
                    OverlayField(MetaDataType.CITY),
                ),
            ),
        ),
        selectedZone = OverlayZone.BOTTOM_LEFT,
    )

    @Test
    fun longPressEntersReorderModeAndDirectionDownMovesTheField() {
        val actions = mutableListOf<OverlayEditorAction>()
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(state = mutableLayoutState(), onAction = { actions.add(it) })
            }
        }

        val dateRow = composeRule.onNodeWithTag("overlay_field_DATE")
        dateRow.performSemanticsAction(SemanticsActions.RequestFocus)
        dateRow.assertIsFocused()
        composeRule.onNodeWithText("Up / Down to move · OK to drop").assertIsNotDisplayed()

        dateRow.performTouchInput { longClick() }
        composeRule.onNodeWithText("Up / Down to move · OK to drop").assertIsDisplayed()

        dateRow.performKeyInput { pressKey(Key.DirectionDown) }

        assertThat(actions).containsExactly(OverlayEditorAction.MoveField(OverlayField(MetaDataType.DATE), 1))
    }

    @Test
    fun shortPressOpensAPanelWithTheStyleOfTheField() {
        val actions = mutableListOf<OverlayEditorAction>()
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(state = mutableLayoutState(), onAction = { actions.add(it) })
            }
        }

        composeRule.onNodeWithTag("overlay_field_DATE").performClick()
        composeRule.onNodeWithTag("overlay_field_actions_DATE").assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_field_size_MEDIUM").assertIsSelected()
        composeRule.onNodeWithTag("overlay_field_size_LARGE").performClick()
        composeRule.onNodeWithContentDescription("Default").assertIsSelected()
        composeRule.onNodeWithContentDescription("Pale yellow").performClick()
        composeRule.onNodeWithText("Bold").assertIsSelected().performClick()
        composeRule.onNodeWithTag("overlay_field_shadow").assertIsSelected().performClick()
        composeRule.onNodeWithText("Remove").performClick()

        val date = OverlayField(MetaDataType.DATE)
        assertThat(actions).containsExactly(
            OverlayEditorAction.UpdateField(date.copy(size = FieldSize.LARGE)),
            OverlayEditorAction.UpdateField(date.copy(color = OverlayTextColor.PALE_YELLOW)),
            OverlayEditorAction.UpdateField(date.copy(bold = false)),
            OverlayEditorAction.UpdateField(date.copy(shadow = false)),
            OverlayEditorAction.RemoveField(date),
        ).inOrder()
    }

    @Test
    fun spacerHasAHeightAndNoTextStyle() {
        val actions = mutableListOf<OverlayEditorAction>()
        val spacer = OverlayField(MetaDataType.SPACER, number = 1)
        val fields = listOf(
            OverlayField(MetaDataType.CLOCK),
            spacer,
            OverlayField(MetaDataType.ALBUM_NAME, color = OverlayTextColor.PALE_YELLOW),
        )
        val state = OverlayEditorUiState(layout = OverlayLayout(zones = mapOf(OverlayZone.BOTTOM_RIGHT to fields)))
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(state = state, onAction = { actions.add(it) })
            }
        }

        composeRule.onNodeWithText("2 fields · top to bottom").assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_preview_spacer", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_field_SPACER_1").performClick()
        composeRule.onNodeWithTag("overlay_field_bold").assertDoesNotExist()
        composeRule.onNodeWithText("Extra large").performClick()

        assertThat(actions)
            .containsExactly(OverlayEditorAction.UpdateField(spacer.copy(size = FieldSize.HEADLINE)))
    }

    @Test
    fun dpadReachesEveryRowOfThePanel() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(state = mutableLayoutState(), onAction = {})
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("overlay_field_DATE").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }

        listOf("overlay_field_size_", "overlay_field_color_").forEach { row ->
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            assertThat(focusedTag()).startsWith(row)
        }
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        assertThat(focusedTag()).isAnyOf("overlay_field_bold", "overlay_field_shadow", "overlay_field_remove")
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        assertThat(focusedTag()).isEqualTo("overlay_field_CITY")
    }

    private fun focusedTag(): String =
        composeRule.onNode(isFocused()).fetchSemanticsNode().config[SemanticsProperties.TestTag]

    @Test
    fun textScaleAndBrightnessOfferIndependentLayoutChoices() {
        val actions = mutableListOf<OverlayEditorAction>()
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(state = mutableLayoutState(), onAction = { actions.add(it) })
            }
        }

        composeRule.onNodeWithText("XL").performClick()
        composeRule.onNodeWithText("100%").assertIsSelected()
        composeRule.onNodeWithText("80%").performClick()
        composeRule.onNodeWithText("60%").performClick()

        assertThat(actions).containsExactly(
            OverlayEditorAction.SetTextScale(TextScale.XL),
            OverlayEditorAction.SetTextBrightness(TextBrightness.SOFT),
            OverlayEditorAction.SetTextBrightness(TextBrightness.DIM),
        ).inOrder()
    }

    @Test
    fun switchingZonesClearsActiveReorderState() {
        val state = androidx.compose.runtime.mutableStateOf(mutableLayoutState())
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(state = state.value, onAction = {})
            }
        }

        val firstField = "overlay_field_${MetaDataType.DATE.name}"
        composeRule.onNodeWithTag(firstField).performTouchInput { longClick() }
        composeRule.onNodeWithText("Up / Down to move · OK to drop").assertIsDisplayed()

        state.value = state.value.copy(selectedZone = OverlayZone.TOP_LEFT)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Up / Down to move · OK to drop").assertIsNotDisplayed()
    }

    @Test
    fun selectingBottomCenterZoneDisplaysEditingLabel() {
        val state = OverlayEditorUiState(
            screen = MetaDataScreen.VIEWER,
            selectedZone = OverlayZone.BOTTOM_CENTER,
        )
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                OverlayEditorScreen(state = state, onAction = {})
            }
        }

        composeRule.onNodeWithTag("overlay_zone_BOTTOM_CENTER").assertIsDisplayed()
        composeRule.onNodeWithText("Bottom center · editing").assertIsDisplayed()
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
