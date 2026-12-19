package nl.giejay.android.tv.immich.home

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.R

const val HOME_OVERVIEW_ID = "HOME"

@Serializable
enum class HomeSection(
    @StringRes val titleRes: Int,
    val canHide: Boolean = true,
    val isNavDestination: Boolean = true,
) {
    MEMORIES(R.string.memories, isNavDestination = false),
    SEARCH(R.string.photo_search),
    TIMELINE(R.string.timeline),
    ALBUMS(R.string.albums),
    PEOPLE(R.string.people),
    RECENT(R.string.recent),
    PHOTOS(R.string.photos),
    RANDOM(R.string.random),
    SEASONAL(R.string.seasonal),
    FOLDERS(R.string.folders),
    PARTNERS(R.string.partners),
    SETTINGS(R.string.settings, canHide = false),
}

@Serializable
data class HomeSectionSetting(
    val section: HomeSection,
    val visible: Boolean = true,
)

@Serializable
data class HomeLayoutConfig(
    val sections: List<HomeSectionSetting> = HomeLayoutDefaults.defaultLayout(),
    val migratedFromLegacy: Boolean = false,
)

object HomeLayoutDefaults {
    fun defaultLayout(): List<HomeSectionSetting> =
        HomeSection.entries.map { HomeSectionSetting(section = it, visible = true) }
}
