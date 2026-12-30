package nl.giejay.android.tv.immich.overlay

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_OVERLAY_LAYOUT
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_USES_SLIDER_OVERLAY
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_OVERLAY_LAYOUT
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayTextColor
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.TextBrightness
import nl.giejay.mediaslider.overlay.TextScale
import org.junit.Test

class OverlayEditorViewModelTest {

    @Test
    fun initializeLoadsLayoutAndIsIdempotent() {
        val customLayout = OverlayLayout(
            zones = mapOf(
                OverlayZone.BOTTOM_LEFT to listOf(OverlayField(MetaDataType.CITY, FieldSize.LARGE)),
            ),
        )
        val prefs = FakeAppPreferences(
            mapOf(SLIDER_OVERLAY_LAYOUT.key() to customLayout),
        )
        val viewModel = OverlayEditorViewModel(prefs)

        viewModel.initialize(MetaDataScreen.VIEWER)
        assertThat(viewModel.uiState.value.screen).isEqualTo(MetaDataScreen.VIEWER)
        assertThat(viewModel.uiState.value.layout).isEqualTo(customLayout)

        viewModel.onAction(OverlayEditorAction.SelectZone(OverlayZone.TOP_LEFT))
        // Re-calling initialize (e.g. on view recreation) must preserve current editor selection.
        viewModel.initialize(MetaDataScreen.SCREENSAVER)
        assertThat(viewModel.uiState.value.screen).isEqualTo(MetaDataScreen.VIEWER)
        assertThat(viewModel.uiState.value.selectedZone).isEqualTo(OverlayZone.TOP_LEFT)
    }

    @Test
    fun addMoveResizeAndRemovePersistToPreferences() {
        val prefs = FakeAppPreferences(
            mapOf(SLIDER_OVERLAY_LAYOUT.key() to OverlayLayout()),
        )
        val viewModel = OverlayEditorViewModel(prefs)
        viewModel.initialize(MetaDataScreen.VIEWER)

        viewModel.onAction(OverlayEditorAction.SelectZone(OverlayZone.BOTTOM_LEFT))
        viewModel.onAction(OverlayEditorAction.AddField(MetaDataType.CITY))
        viewModel.onAction(OverlayEditorAction.AddField(MetaDataType.DATE))

        assertThat(viewModel.uiState.value.fieldsInSelectedZone).containsExactly(
            OverlayField(MetaDataType.CITY, FieldSize.MEDIUM),
            OverlayField(MetaDataType.DATE, FieldSize.MEDIUM),
        ).inOrder()
        assertThat(viewModel.uiState.value.availableFieldTypes).doesNotContain(MetaDataType.CITY)

        // Move DATE up (index 1 -> 0) and ignore out-of-bounds moves.
        val date = OverlayField(MetaDataType.DATE)
        viewModel.onAction(OverlayEditorAction.MoveField(date, -1))
        viewModel.onAction(OverlayEditorAction.MoveField(date, -1))
        assertThat(viewModel.uiState.value.fieldsInSelectedZone.map { it.type })
            .containsExactly(MetaDataType.DATE, MetaDataType.CITY).inOrder()

        viewModel.onAction(OverlayEditorAction.UpdateField(OverlayField(MetaDataType.CITY, FieldSize.SMALL)))
        viewModel.onAction(OverlayEditorAction.RemoveField(date))
        assertThat(viewModel.uiState.value.fieldsInSelectedZone)
            .containsExactly(OverlayField(MetaDataType.CITY, FieldSize.SMALL))
        assertThat(prefs.get(SLIDER_OVERLAY_LAYOUT)).isEqualTo(viewModel.uiState.value.layout)
    }

    @Test
    fun spacersCanBeAddedMoreThanOnceAndChangedOnTheirOwn() {
        val prefs = FakeAppPreferences(mapOf(SLIDER_OVERLAY_LAYOUT.key() to OverlayLayout()))
        val viewModel = OverlayEditorViewModel(prefs)
        viewModel.initialize(MetaDataScreen.VIEWER)
        viewModel.onAction(OverlayEditorAction.SelectZone(OverlayZone.TOP_LEFT))
        viewModel.onAction(OverlayEditorAction.AddField(MetaDataType.SPACER))
        viewModel.onAction(OverlayEditorAction.SelectZone(OverlayZone.BOTTOM_LEFT))
        viewModel.onAction(OverlayEditorAction.AddField(MetaDataType.CITY))
        viewModel.onAction(OverlayEditorAction.AddField(MetaDataType.SPACER))
        viewModel.onAction(OverlayEditorAction.AddField(MetaDataType.SPACER))

        val (city, second, third) = viewModel.uiState.value.fieldsInSelectedZone
        assertThat(viewModel.uiState.value.availableFieldTypes).contains(MetaDataType.SPACER)
        viewModel.onAction(OverlayEditorAction.UpdateField(third.copy(size = FieldSize.LARGE)))
        viewModel.onAction(OverlayEditorAction.MoveField(third, -2))
        assertThat(viewModel.uiState.value.fieldsInSelectedZone)
            .containsExactly(third.copy(size = FieldSize.LARGE), city, second).inOrder()

        viewModel.onAction(OverlayEditorAction.RemoveField(second))
        val saved = prefs.get(SLIDER_OVERLAY_LAYOUT)
        assertThat(saved.fieldsIn(OverlayZone.BOTTOM_LEFT))
            .containsExactly(third.copy(size = FieldSize.LARGE), city).inOrder()
        assertThat(saved.fieldsIn(OverlayZone.TOP_LEFT)).hasSize(1)
    }

    @Test
    fun styleFollowsTheFieldWhileBrightnessAppliesToItsLayout() {
        val prefs = FakeAppPreferences()
        val viewModel = OverlayEditorViewModel(prefs)
        viewModel.initialize(MetaDataScreen.SCREENSAVER)
        val original = viewModel.uiState.value.fieldsInSelectedZone
        val clock = original.first()
        val styled = clock.copy(
            size = FieldSize.SMALL,
            bold = false,
            color = OverlayTextColor.PALE_YELLOW,
            shadow = false,
        )

        viewModel.onAction(OverlayEditorAction.SetTextBrightness(TextBrightness.DIM))
        viewModel.onAction(OverlayEditorAction.UpdateField(styled))
        viewModel.onAction(OverlayEditorAction.MoveField(clock, 1))

        val saved = prefs.get(SCREENSAVER_OVERLAY_LAYOUT)
        assertThat(saved.textBrightness).isEqualTo(TextBrightness.DIM)
        val fields = saved.fieldsIn(OverlayZone.BOTTOM_RIGHT)
        assertThat(fields[1]).isEqualTo(styled)
        assertThat(fields - styled).isEqualTo(original.drop(1))
        assertThat(prefs.get(SLIDER_OVERLAY_LAYOUT)).isEqualTo(OverlayLayoutMigration.defaultViewerLayout())

        viewModel.onAction(OverlayEditorAction.ResetToDefaults)
        assertThat(prefs.get(SCREENSAVER_OVERLAY_LAYOUT)).isEqualTo(OverlayLayoutMigration.defaultScreensaverLayout())
    }

    @Test
    fun styleOptionsScreensaverReuseAndResetPersistCorrectly() {
        val prefs = FakeAppPreferences()
        val viewModel = OverlayEditorViewModel(prefs)
        viewModel.initialize(MetaDataScreen.SCREENSAVER)

        viewModel.onAction(OverlayEditorAction.SetTextScale(TextScale.L))
        viewModel.onAction(OverlayEditorAction.SetReadability(Readability.GLASS))
        viewModel.onAction(OverlayEditorAction.SetVisibility(OverlayVisibility.ON_PAUSE))
        viewModel.onAction(OverlayEditorAction.SetScreensaverUsesSliderOverlay(true))

        val saved = prefs.get(SCREENSAVER_OVERLAY_LAYOUT)
        assertThat(saved.textScale).isEqualTo(TextScale.L)
        assertThat(saved.readability).isEqualTo(Readability.GLASS)
        assertThat(saved.visibility).isEqualTo(OverlayVisibility.ON_PAUSE)
        assertThat(prefs.get(SCREENSAVER_USES_SLIDER_OVERLAY)).isTrue()

        viewModel.onAction(OverlayEditorAction.ResetToDefaults)
        assertThat(prefs.get(SCREENSAVER_OVERLAY_LAYOUT))
            .isEqualTo(OverlayLayoutMigration.defaultScreensaverLayout())

        // Switching to VIEWER loads viewer prefs independently.
        viewModel.onAction(OverlayEditorAction.SelectScreen(MetaDataScreen.VIEWER))
        assertThat(viewModel.uiState.value.screen).isEqualTo(MetaDataScreen.VIEWER)
        assertThat(viewModel.uiState.value.layout).isEqualTo(prefs.get(SLIDER_OVERLAY_LAYOUT))
    }
}
