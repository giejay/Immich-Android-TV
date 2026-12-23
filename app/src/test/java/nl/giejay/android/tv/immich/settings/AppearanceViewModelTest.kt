package nl.giejay.android.tv.immich.settings

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.home.HomeLayoutDefaults
import nl.giejay.android.tv.immich.home.HomeLayoutStore
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NAV_POSITION
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.SHOW_HOME_OVERVIEW
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppearanceViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private fun createViewModel(
        prefs: FakeAppPreferences = FakeAppPreferences(),
    ): Pair<AppearanceViewModel, FakeAppPreferences> {
        val store = HomeLayoutStore(preferences = prefs, titleFor = { it.name })
        return AppearanceViewModel(prefs, store) to prefs
    }

    @Test
    fun savesThemeAccentAndNavPositionChanges() = runTest {
        val (viewModel, prefs) = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.onAction(AppearanceAction.SelectTheme(ThemeId.AMBIENT))
        viewModel.onAction(AppearanceAction.SelectAccent(AccentPreset.ROSE))
        viewModel.onAction(AppearanceAction.SelectNavPosition(NavPosition.TOP))

        assertThat(prefs.get(APP_THEME)).isEqualTo(ThemeId.AMBIENT)
        assertThat(prefs.get(ACCENT_COLOR)).isEqualTo(AccentPreset.ROSE)
        assertThat(prefs.get(NAV_POSITION)).isEqualTo(NavPosition.TOP)
        assertThat(viewModel.uiState.value.themeId).isEqualTo(ThemeId.AMBIENT)
        assertThat(viewModel.uiState.value.navPosition).isEqualTo(NavPosition.TOP)
    }

    @Test
    fun bentoWithTheIndigoAccentIsTheDefault() = runTest {
        val (viewModel, _) = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.themeId).isEqualTo(ThemeId.BENTO)
        assertThat(viewModel.uiState.value.accent).isEqualTo(AccentPreset.INDIGO)
    }

    @Test
    fun togglesAndReordersHomeSectionsWithoutHidingSettings() = runTest {
        val (viewModel, _) = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.onAction(AppearanceAction.ToggleSection(HomeSection.PARTNERS))
        viewModel.onAction(AppearanceAction.ToggleSection(HomeSection.SETTINGS))

        val afterToggle = viewModel.uiState.value.sections
        assertThat(afterToggle.first { it.section == HomeSection.PARTNERS }.visible).isFalse()
        assertThat(afterToggle.first { it.section == HomeSection.SETTINGS }.visible).isTrue()

        val initialAlbumsIndex = afterToggle.indexOfFirst { it.section == HomeSection.ALBUMS }
        viewModel.onAction(AppearanceAction.MoveSectionUp(HomeSection.ALBUMS))

        val movedIndex = viewModel.uiState.value.sections.indexOfFirst { it.section == HomeSection.ALBUMS }
        assertThat(movedIndex).isEqualTo(initialAlbumsIndex - 1)
    }

    @Test
    fun resetsHomeLayoutToDefaults() = runTest {
        val (viewModel, _) = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.onAction(AppearanceAction.ToggleSection(HomeSection.RANDOM))
        viewModel.onAction(AppearanceAction.MoveSectionDown(HomeSection.TIMELINE))
        viewModel.onAction(AppearanceAction.ResetHomeLayout)

        assertThat(viewModel.uiState.value.sections).isEqualTo(HomeLayoutDefaults.defaultLayout())
    }

    @Test
    fun togglesHomeOverviewAndResetsItWithHomeLayout() = runTest {
        val (viewModel, prefs) = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.showHomeOverview).isTrue()

        viewModel.onAction(AppearanceAction.ToggleHomeOverview)

        assertThat(prefs.get(SHOW_HOME_OVERVIEW)).isFalse()
        assertThat(viewModel.uiState.value.showHomeOverview).isFalse()

        viewModel.onAction(AppearanceAction.ResetHomeLayout)

        assertThat(prefs.get(SHOW_HOME_OVERVIEW)).isTrue()
        assertThat(viewModel.uiState.value.showHomeOverview).isTrue()
    }
}
