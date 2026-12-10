package nl.giejay.android.tv.immich.settings

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.settings.prefs.PrefRow
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ANIMATE_ASSET_SLIDE
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INCLUDE_VIDEOS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_METADATA_CUSTOMIZER
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ONLY_USE_THUMBNAILS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ZOOM_EFFECT
import nl.giejay.android.tv.immich.shared.prefs.ScreensaverPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.SlideshowTransition
import nl.giejay.android.tv.immich.shared.prefs.ViewPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ViewSlideshowEffectsPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ViewSlideshowPrefScreen
import org.junit.Rule
import org.junit.Test

class SettingsHubViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private val prefs = FakeAppPreferences()
    private val viewModel = SettingsHubViewModel(prefs)
    private val state get() = viewModel.uiState.value

    private fun rowsOf() = state.sections.flatMap { it.rows }

    @Test
    fun startsOnAppearanceWithoutPrefTree() {
        assertThat(state.selected).isEqualTo(SettingsCategory.APPEARANCE)
        assertThat(state.screenStack).isEmpty()
        assertThat(state.sections).isEmpty()
    }

    @Test
    fun selectingPrefCategoryShowsItsRootScreen() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SCREENSAVER))

        assertThat(state.selected).isEqualTo(SettingsCategory.SCREENSAVER)
        assertThat(state.screenStack).containsExactly(ScreensaverPrefScreen)
        assertThat(rowsOf()).isNotEmpty()
        assertThat(state.focusRequest).isNull()
    }

    @Test
    fun launchCategoriesNeverBecomeSelected() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.DONATE))
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SERVER))
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.OVERLAY))

        assertThat(state.selected).isEqualTo(SettingsCategory.APPEARANCE)
    }

    @Test
    fun openingLinksDrillsDownAndBackReturnsFocusToTheLinkThatOpenedIt() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.VIEW))
        viewModel.onAction(SettingsHubAction.OpenLink("view_slideshow"))
        viewModel.onAction(SettingsHubAction.OpenLink("view_slideshow_effects"))

        assertThat(state.screenStack)
            .containsExactly(ViewPrefScreen, ViewSlideshowPrefScreen, ViewSlideshowEffectsPrefScreen).inOrder()
        assertThat(state.focusRequest?.key).isNull()
        assertThat(state.handlesBack).isTrue()

        viewModel.onAction(SettingsHubAction.Back)
        assertThat(state.currentScreen).isEqualTo(ViewSlideshowPrefScreen)
        assertThat(state.focusRequest?.key).isEqualTo("view_slideshow_effects")

        viewModel.onAction(SettingsHubAction.Back)
        assertThat(state.currentScreen).isEqualTo(ViewPrefScreen)
        assertThat(state.focusRequest?.key).isEqualTo("view_slideshow")
        assertThat(state.handlesBack).isFalse()
    }

    @Test
    fun switchingCategoryResetsTheDrillDown() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.VIEW))
        viewModel.onAction(SettingsHubAction.OpenLink("view_general"))
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.DEBUG))
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.VIEW))

        assertThat(state.screenStack).containsExactly(ViewPrefScreen)
    }

    @Test
    fun expandingAChoiceFocusesTheSelectedOptionAndChoosingSavesAndFocusesTheRow() {
        val key = SCREENSAVER_TYPE.key()
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SCREENSAVER))

        viewModel.onAction(SettingsHubAction.ToggleChoice(key))
        assertThat(state.expandedKey).isEqualTo(key)
        assertThat(state.focusRequest?.key).isEqualTo(choiceOptionKey(key, ScreenSaverType.RECENT.name))

        viewModel.onAction(SettingsHubAction.SelectChoice(key, ScreenSaverType.ALBUMS.name))
        assertThat(prefs.get(SCREENSAVER_TYPE)).isEqualTo(ScreenSaverType.ALBUMS)
        assertThat(state.expandedKey).isNull()
        assertThat(state.focusRequest?.key).isEqualTo(key)
        val row = rowsOf().single { it.key == key } as PrefRow.Choice
        assertThat(row.selectedValue).isEqualTo(ScreenSaverType.ALBUMS.name)
    }

    @Test
    fun backClosesAnExpandedChoiceBeforeLeavingTheScreen() {
        val key = SCREENSAVER_TYPE.key()
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SCREENSAVER))
        viewModel.onAction(SettingsHubAction.ToggleChoice(key))

        viewModel.onAction(SettingsHubAction.Back)

        assertThat(state.expandedKey).isNull()
        assertThat(state.screenStack).containsExactly(ScreensaverPrefScreen)
        assertThat(state.focusRequest?.key).isEqualTo(key)
    }

    @Test
    fun repeatedFocusRequestsForTheSameKeyAreDistinct() {
        val key = SCREENSAVER_TYPE.key()
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SCREENSAVER))
        viewModel.onAction(SettingsHubAction.ToggleChoice(key))
        viewModel.onAction(SettingsHubAction.ToggleChoice(key))
        val first = state.focusRequest
        viewModel.onAction(SettingsHubAction.ToggleChoice(key))
        viewModel.onAction(SettingsHubAction.ToggleChoice(key))

        assertThat(state.focusRequest?.key).isEqualTo(first?.key)
        assertThat(state.focusRequest).isNotEqualTo(first)
    }

    @Test
    fun togglesBooleansAndClampsSteppers() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SCREENSAVER))
        viewModel.onAction(SettingsHubAction.Toggle(SCREENSAVER_INCLUDE_VIDEOS.key()))
        assertThat(prefs.get(SCREENSAVER_INCLUDE_VIDEOS)).isTrue()

        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.VIEW))
        viewModel.onAction(SettingsHubAction.OpenLink("view_slideshow"))
        viewModel.onAction(SettingsHubAction.OpenLink("view_slideshow_effects"))
        repeat(50) { viewModel.onAction(SettingsHubAction.Step(SLIDER_ZOOM_EFFECT.key(), 1)) }
        assertThat(prefs.get(SLIDER_ZOOM_EFFECT)).isEqualTo(100)
        viewModel.onAction(SettingsHubAction.Step(SLIDER_ZOOM_EFFECT.key(), -1))
        assertThat(prefs.get(SLIDER_ZOOM_EFFECT)).isEqualTo(95)
    }

    @Test
    fun refreshPicksUpValuesChangedElsewhere() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SCREENSAVER))
        prefs.save(SCREENSAVER_INCLUDE_VIDEOS, true)

        viewModel.onAction(SettingsHubAction.Refresh)

        val row = rowsOf().single { it.key == SCREENSAVER_INCLUDE_VIDEOS.key() } as PrefRow.Toggle
        assertThat(row.checked).isTrue()
    }

    @Test
    fun slideshowPaneShowsTheCoreRowsAndKeepsDisplayAndEffectsAsLinks() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.VIEW))
        viewModel.onAction(SettingsHubAction.OpenLink("view_slideshow"))

        val keys = rowsOf().map { it.key }
        assertThat(keys).containsAtLeast(
            SLIDER_INTERVAL.key(),
            SLIDER_MERGE_PORTRAIT_PHOTOS.key(),
            SLIDER_ONLY_USE_THUMBNAILS.key(),
            SLIDER_METADATA_CUSTOMIZER.key(),
            "view_slideshow_display",
            "view_slideshow_effects",
        )
        assertThat(rowsOf().filterIsInstance<PrefRow.Link>().map { it.key })
            .containsExactly("view_slideshow_display", "view_slideshow_effects")
            .inOrder()
    }

    @Test
    fun slideshowTransitionPresetWritesTheSlideAndZoomPrefs() {
        viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.VIEW))
        viewModel.onAction(SettingsHubAction.OpenLink("view_slideshow"))
        assertThat(state.slideshowTransition).isEqualTo(SlideshowTransition.SLIDE)

        viewModel.onAction(SettingsHubAction.SetSlideshowTransition(SlideshowTransition.KEN_BURNS))
        assertThat(prefs.get(SCREENSAVER_ANIMATE_ASSET_SLIDE)).isFalse()
        assertThat(prefs.get(SLIDER_ZOOM_EFFECT)).isEqualTo(SlideshowTransition.KEN_BURNS_ZOOM_PERCENT)
        assertThat(state.slideshowTransition).isEqualTo(SlideshowTransition.KEN_BURNS)

        viewModel.onAction(SettingsHubAction.SetSlideshowTransition(SlideshowTransition.FADE))
        assertThat(prefs.get(SLIDER_ZOOM_EFFECT)).isEqualTo(0)
        assertThat(state.slideshowTransition).isEqualTo(SlideshowTransition.FADE)

        viewModel.onAction(SettingsHubAction.SetSlideshowTransition(SlideshowTransition.SLIDE))
        assertThat(prefs.get(SCREENSAVER_ANIMATE_ASSET_SLIDE)).isTrue()
        assertThat(prefs.get(SLIDER_ZOOM_EFFECT)).isEqualTo(0)
        assertThat(state.slideshowTransition).isEqualTo(SlideshowTransition.SLIDE)
    }
}
