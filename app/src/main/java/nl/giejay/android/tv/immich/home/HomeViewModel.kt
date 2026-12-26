package nl.giejay.android.tv.immich.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.settings.observeAppearanceSettings
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.API_KEY_ID
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NAV_POSITION
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ENABLED
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.SHOW_HOME_OVERVIEW
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L

private data class HomeContentState(
    val snapshot: HomeSnapshot = HomeSnapshot(),
    val selectedDestinationId: String = HOME_OVERVIEW_ID,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val sessionRevoked: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: HomeRepository,
    private val preferences: AppPreferences,
    private val layoutStore: HomeLayoutStore,
) : ViewModel() {

    private val initialShowHome = preferences.get(SHOW_HOME_OVERVIEW)
    private val initialDestinations = buildDestinations(layoutStore.load(), initialShowHome)
    private val initialSelectedId = defaultDestinationId(initialDestinations)

    private val contentState = MutableStateFlow(
        HomeContentState(
            selectedDestinationId = initialSelectedId,
            isLoading = initialShowHome,
        ),
    )
    private var loadJob: Job? = null
    private var loadedSections: Set<HomeSection> = emptySet()

    val uiState: StateFlow<HomeUiState> = combine(
        observeAppearanceSettings(preferences, layoutStore),
        contentState,
        observeScreensaverTileConfig(preferences),
        preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
    ) { appearance, content, screensaver, loadEdited ->
        val destinations = buildDestinations(appearance.layout, appearance.showHomeOverview)
        val selectedId = if (destinations.any { it.id == content.selectedDestinationId }) {
            content.selectedDestinationId
        } else {
            defaultDestinationId(destinations)
        }
        HomeUiState(
            themeId = appearance.themeId,
            accent = appearance.accent,
            navPosition = appearance.navPosition,
            destinations = destinations,
            selectedDestinationId = selectedId,
            sections = buildHomeSections(
                layout = appearance.layout,
                snapshot = content.snapshot,
                hostName = preferences.hostName,
                loadEdited = loadEdited,
                screensaver = screensaver,
            ),
            isLoading = content.isLoading,
            errorMessage = content.errorMessage,
            sessionRevoked = content.sessionRevoked,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = HomeUiState(
            themeId = preferences.get(APP_THEME),
            accent = preferences.get(ACCENT_COLOR),
            navPosition = preferences.get(NAV_POSITION),
            destinations = initialDestinations,
            selectedDestinationId = initialSelectedId,
            isLoading = initialShowHome,
        ),
    )

    init {
        if (initialShowHome) {
            refresh()
        }
        viewModelScope.launch {
            combine(
                preferences.observe(SHOW_HOME_OVERVIEW),
                layoutStore.observe(),
                observeScreensaverTileConfig(preferences),
            ) { showHome, layout, screensaver ->
                if (showHome) requiredSections(layout, screensaver) else emptySet()
            }.distinctUntilChanged().collect { required ->
                if ((required - loadedSections).isNotEmpty()) {
                    refresh(required)
                }
            }
        }
    }

    fun selectDestination(id: String) {
        contentState.value = contentState.value.copy(selectedDestinationId = id)
    }

    fun refresh(sections: Set<HomeSection> = currentRequiredSections()) {
        loadJob?.cancel()
        loadedSections = sections
        // Capture the credentials this load runs with: a 401 arriving after the user
        // re-signed-in must not clear the new credentials.
        val apiKeyAtLoad = preferences.get(API_KEY)
        contentState.value = contentState.value.copy(isLoading = true, errorMessage = null, sessionRevoked = false)
        loadJob = viewModelScope.launch {
            repository.loadHomeSnapshot(sections).collect { result ->
                result.fold(
                    ifLeft = { error ->
                        loadedSections = emptySet()
                        val revoked = ApiUtil.errorStatusCode(error) == ApiUtil.STATUS_UNAUTHORIZED &&
                            preferences.get(API_KEY) == apiKeyAtLoad
                        if (revoked) {
                            // Stored key was revoked server-side: drop it (host is kept
                            // for the manual-entry prefill) and let the UI return to the
                            // sign-in chooser instead of showing a broken Home.
                            preferences.save(API_KEY, "")
                            preferences.save(API_KEY_ID, "")
                        }
                        contentState.value = contentState.value.copy(
                            isLoading = false,
                            errorMessage = error,
                            sessionRevoked = revoked,
                        )
                    },
                    ifRight = { snapshot ->
                        contentState.value = contentState.value.copy(
                            snapshot = snapshot,
                            isLoading = false,
                            errorMessage = null,
                        )
                    },
                )
            }
        }
    }

    private fun currentRequiredSections(): Set<HomeSection> = requiredSections(
        layout = layoutStore.load(),
        screensaver = ScreensaverTileConfig(
            type = preferences.get(SCREENSAVER_TYPE),
            albums = preferences.get(SCREENSAVER_ALBUMS),
        ),
    )

    fun assetsForMemory(memoryId: String): List<Asset> =
        contentState.value.snapshot.memories
            .firstOrNull { it.id == memoryId }
            ?.assets
            .orEmpty()

    fun firstMemory(): Memory? =
        contentState.value.snapshot.memories.firstOrNull { it.assets.isNotEmpty() }

    fun recentAssets(): List<Asset> = contentState.value.snapshot.recentAssets

    fun toggleScreensaver() {
        preferences.save(SCREENSAVER_ENABLED, !preferences.get(SCREENSAVER_ENABLED))
    }
}

private fun requiredSections(
    layout: List<HomeSectionSetting>,
    screensaver: ScreensaverTileConfig,
): Set<HomeSection> {
    val visible = layout
        .filter { it.visible || !it.section.canHide }
        .mapTo(mutableSetOf()) { it.section }
    // The Settings tile uses screensaver album covers for its backdrop when in Albums mode.
    if (screensaver.type == ScreenSaverType.ALBUMS && screensaver.albums.isNotEmpty()) {
        visible += HomeSection.ALBUMS
    }
    return visible
}

private fun observeScreensaverTileConfig(preferences: AppPreferences): Flow<ScreensaverTileConfig> =
    combine(
        preferences.observe(SCREENSAVER_INTERVAL),
        preferences.observe(SCREENSAVER_ENABLED),
        preferences.observe(SCREENSAVER_TYPE),
        preferences.observe(SCREENSAVER_ALBUMS),
    ) { intervalSec, enabled, type, albums ->
        ScreensaverTileConfig(
            intervalSec = intervalSec,
            enabled = enabled,
            type = type,
            albums = albums,
        )
    }

/**
 * The screen the app opens on: Home when it is shown, otherwise the first screen in the menu.
 * Search and Settings are poor screens to start on, so they are only used when nothing else is left.
 */
internal fun defaultDestinationId(destinations: List<NavDestination>): String {
    val ids = destinations.map { it.id }
    val lastResorts = listOf(HomeSection.SEARCH.name, HomeSection.SETTINGS.name)
    return when {
        HOME_OVERVIEW_ID in ids -> HOME_OVERVIEW_ID
        else -> ids.firstOrNull { it !in lastResorts }
            ?: lastResorts.firstOrNull { it in ids }
            ?: HOME_OVERVIEW_ID
    }
}

private fun buildDestinations(
    layout: List<HomeSectionSetting>,
    showHomeOverview: Boolean = true,
): List<NavDestination> {
    val visibleSections = layout
        .filter { (it.visible || !it.section.canHide) && it.section.isNavDestination }
        .map { NavDestination(id = it.section.name, titleRes = it.section.titleRes) }
    val withSettings = if (visibleSections.any { it.id == HomeSection.SETTINGS.name }) {
        visibleSections
    } else {
        visibleSections + NavDestination(id = HomeSection.SETTINGS.name, titleRes = HomeSection.SETTINGS.titleRes)
    }
    return if (showHomeOverview) {
        listOf(NavDestination(id = HOME_OVERVIEW_ID, titleRes = R.string.home_overview)) + withSettings
    } else {
        withSettings
    }
}
