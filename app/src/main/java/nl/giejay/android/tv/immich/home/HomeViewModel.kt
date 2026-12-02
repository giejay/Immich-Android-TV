package nl.giejay.android.tv.immich.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NAV_POSITION
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INTERVAL
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L
private const val HOME_CARD_LIMIT = 15
private const val HOME_PEOPLE_LIMIT = 4
private const val RANDOM_BACKDROP_OFFSET = 1
private const val SEASONAL_BACKDROP_OFFSET = 2

private data class AppearanceSettings(
    val themeId: ThemeId,
    val accent: AccentPreset,
    val navPosition: NavPosition,
    val layout: List<HomeSectionSetting>,
)

private data class HomeContentState(
    val snapshot: HomeSnapshot = HomeSnapshot(),
    val selectedDestinationId: String = HOME_OVERVIEW_ID,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: HomeRepository,
    private val preferences: AppPreferences,
    layoutStore: HomeLayoutStore,
) : ViewModel() {

    private val contentState = MutableStateFlow(HomeContentState())

    private val appearanceFlow: Flow<AppearanceSettings> = combine(
        preferences.observe(APP_THEME),
        preferences.observe(ACCENT_COLOR),
        preferences.observe(NAV_POSITION),
        layoutStore.observe(),
    ) { themeId, accent, navPosition, layout ->
        AppearanceSettings(themeId, accent, navPosition, layout)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        appearanceFlow,
        contentState,
    ) { appearance, content ->
        val destinations = buildDestinations(appearance.layout)
        val selectedId = if (destinations.any { it.id == content.selectedDestinationId }) {
            content.selectedDestinationId
        } else {
            HOME_OVERVIEW_ID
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
                screensaverIntervalSec = preferences.get(SCREENSAVER_INTERVAL),
            ),
            clockLabel = formatHeaderClock(),
            isLoading = content.isLoading,
            errorMessage = content.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = HomeUiState(
            themeId = preferences.get(APP_THEME),
            accent = preferences.get(ACCENT_COLOR),
            navPosition = preferences.get(NAV_POSITION),
            destinations = buildDestinations(HomeLayoutDefaults.defaultLayout()),
        ),
    )

    init {
        refresh()
    }

    fun selectDestination(id: String) {
        contentState.value = contentState.value.copy(selectedDestinationId = id)
    }

    fun refresh() {
        contentState.value = contentState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            repository.loadHomeSnapshot().fold(
                ifLeft = { error ->
                    contentState.value = contentState.value.copy(
                        isLoading = false,
                        errorMessage = error,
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

    fun assetsForMemory(memoryId: String): List<Asset> =
        contentState.value.snapshot.memories
            .firstOrNull { it.id == memoryId }
            ?.assets
            .orEmpty()

    fun firstMemory(): Memory? =
        contentState.value.snapshot.memories.firstOrNull { it.assets.isNotEmpty() }

    fun recentAssets(): List<Asset> = contentState.value.snapshot.recentAssets
}

private fun formatHeaderClock(): String {
    val now = LocalDateTime.now()
    val formatter = DateTimeFormatter.ofPattern("HH:mm · EEE d MMM", Locale.getDefault())
    return now.format(formatter)
}

private fun buildDestinations(layout: List<HomeSectionSetting>): List<NavDestination> {
    val visibleSections = layout
        .filter { (it.visible || !it.section.canHide) && it.section.isNavDestination }
        .map { NavDestination(id = it.section.name, titleRes = it.section.titleRes) }
    val withSettings = if (visibleSections.any { it.id == HomeSection.SETTINGS.name }) {
        visibleSections
    } else {
        visibleSections + NavDestination(id = HomeSection.SETTINGS.name, titleRes = HomeSection.SETTINGS.titleRes)
    }
    return listOf(NavDestination(id = HOME_OVERVIEW_ID, titleRes = R.string.home_overview)) + withSettings
}

private fun buildHomeSections(
    layout: List<HomeSectionSetting>,
    snapshot: HomeSnapshot,
    hostName: String,
    screensaverIntervalSec: Int,
): List<HomeSectionState> =
    layout
        .filter { it.visible || !it.section.canHide }
        .mapNotNull { entry ->
            when (entry.section) {
                HomeSection.MEMORIES -> buildMemoriesSection(snapshot.memories, hostName)
                HomeSection.ALBUMS -> buildAlbumsSection(snapshot, hostName)
                HomeSection.PEOPLE -> buildPeopleSection(snapshot, hostName)
                HomeSection.RECENT -> buildRecentSection(snapshot.recentAssets, hostName)
                HomeSection.RANDOM -> buildBackdropSection(
                    HomeSection.RANDOM,
                    snapshot.recentAssets.getOrNull(RANDOM_BACKDROP_OFFSET),
                    hostName,
                )
                HomeSection.SEASONAL -> buildBackdropSection(
                    HomeSection.SEASONAL,
                    snapshot.recentAssets.getOrNull(SEASONAL_BACKDROP_OFFSET) ?: snapshot.recentAssets.firstOrNull(),
                    hostName,
                )
                HomeSection.FOLDERS -> HomeSectionState(
                    sectionId = HomeSection.FOLDERS.name,
                    titleRes = HomeSection.FOLDERS.titleRes,
                    subtitle = snapshot.folderPaths.joinToString("\n").ifBlank { null },
                )
                HomeSection.SETTINGS -> HomeSectionState(
                    sectionId = HomeSection.SETTINGS.name,
                    titleRes = HomeSection.SETTINGS.titleRes,
                    subtitle = screensaverIntervalSec.toString(),
                )
                else -> HomeSectionState(
                    sectionId = entry.section.name,
                    titleRes = entry.section.titleRes,
                )
            }
        }

private fun buildMemoriesSection(
    memories: List<Memory>,
    hostName: String,
): HomeSectionState? {
    val cards = memories
        .filter { it.assets.isNotEmpty() }
        .map { memory ->
            val firstAsset = memory.assets.first()
            val placeTitle = firstAsset.exifInfo?.city ?: memory.data.year.toString()
            MediaCardModel(
                id = memory.id,
                title = placeTitle,
                subtitle = memory.assets.size.toString(),
                badge = memory.data.year.toString(),
                thumbnailUrl = assetThumbnailUrl(hostName, firstAsset.id),
            )
        }
    if (cards.isEmpty()) return null
    return HomeSectionState(
        sectionId = HomeSection.MEMORIES.name,
        titleRes = HomeSection.MEMORIES.titleRes,
        cards = cards,
    )
}

private fun buildAlbumsSection(
    snapshot: HomeSnapshot,
    hostName: String,
): HomeSectionState {
    val cards = snapshot.albums.take(HOME_CARD_LIMIT).map { album ->
        MediaCardModel(
            id = album.id,
            title = album.albumName,
            badge = album.assetCount.toString(),
            thumbnailUrl = assetThumbnailUrl(hostName, album.albumThumbnailAssetId),
        )
    }
    return HomeSectionState(
        sectionId = HomeSection.ALBUMS.name,
        titleRes = HomeSection.ALBUMS.titleRes,
        subtitle = snapshot.albums.size.toString(),
        cards = cards,
    )
}

private fun buildPeopleSection(
    snapshot: HomeSnapshot,
    hostName: String,
): HomeSectionState {
    val people = snapshot.people.take(HOME_PEOPLE_LIMIT).map { person ->
        PersonModel(
            id = person.id.toString(),
            name = person.name.orEmpty(),
            thumbnailUrl = personThumbnailUrl(hostName, person.id.toString()),
        )
    }
    return HomeSectionState(
        sectionId = HomeSection.PEOPLE.name,
        titleRes = HomeSection.PEOPLE.titleRes,
        subtitle = snapshot.people.size.toString(),
        people = people,
    )
}

private fun buildRecentSection(
    assets: List<Asset>,
    hostName: String,
): HomeSectionState {
    val cards = assets.take(HOME_CARD_LIMIT).map { asset ->
        MediaCardModel(
            id = asset.id,
            title = asset.exifInfo?.city ?: asset.originalFileName.orEmpty(),
            subtitle = asset.exifInfo?.country,
            thumbnailUrl = assetThumbnailUrl(hostName, asset.id),
            isVideo = asset.type.equals("VIDEO", ignoreCase = true),
            isFavorite = asset.isFavorite,
        )
    }
    return HomeSectionState(
        sectionId = HomeSection.RECENT.name,
        titleRes = HomeSection.RECENT.titleRes,
        subtitle = assets.size.toString(),
        cards = cards,
    )
}

private fun buildBackdropSection(
    section: HomeSection,
    asset: Asset?,
    hostName: String,
): HomeSectionState {
    val card = asset?.let {
        MediaCardModel(
            id = it.id,
            title = it.originalFileName.orEmpty(),
            thumbnailUrl = assetThumbnailUrl(hostName, it.id),
        )
    }
    return HomeSectionState(
        sectionId = section.name,
        titleRes = section.titleRes,
        cards = listOfNotNull(card),
    )
}

private fun assetThumbnailUrl(hostName: String, assetId: String?): String? {
    if (hostName.isBlank() || assetId.isNullOrBlank()) return null
    return "${hostName.lowercase()}/api/assets/$assetId/thumbnail?size=thumbnail&edited=false"
}

private fun personThumbnailUrl(hostName: String, personId: String): String? {
    if (hostName.isBlank()) return null
    return "${hostName.lowercase()}/api/people/$personId/thumbnail"
}
