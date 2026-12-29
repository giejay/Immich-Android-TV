package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import nl.giejay.android.tv.immich.ui.theme.PersonModel

private const val HOME_CARD_LIMIT = 15
private const val HOME_PEOPLE_LIMIT = 4
private const val RECENT_THUMBNAIL_COUNT = 3
private const val THUMBNAIL_FORMAT = "thumbnail"
private const val ON_THIS_DAY = "on_this_day"
private const val DEFAULT_SCREENSAVER_SEC = 10

internal data class ScreensaverTileConfig(
    val intervalSec: Int = DEFAULT_SCREENSAVER_SEC,
    val enabled: Boolean = true,
    val type: ScreenSaverType = ScreenSaverType.RECENT,
    val albums: Set<String> = emptySet(),
)

/** Builds the tile states for the home feed from the layout order and the loaded snapshot. */
internal fun buildHomeSections(
    layout: List<HomeSectionSetting>,
    snapshot: HomeSnapshot,
    hostName: String,
    loadEdited: Boolean,
    screensaver: ScreensaverTileConfig = ScreensaverTileConfig(),
): List<HomeSectionState> {
    val usedAssetIds = mutableSetOf<String>()
    snapshot.memories.firstOrNull()?.assets?.firstOrNull()?.id?.let(usedAssetIds::add)
    snapshot.recentAssets.take(RECENT_THUMBNAIL_COUNT).forEach { if (it.id.isNotBlank()) usedAssetIds.add(it.id) }
    snapshot.seasonalAssets.firstOrNull()?.id?.takeIf { it.isNotBlank() }?.let(usedAssetIds::add)

    val pool = (snapshot.recentAssets + snapshot.randomAssets + snapshot.seasonalAssets)
        .filter { it.id.isNotBlank() }

    return layout
        .filter { it.visible || !it.section.canHide }
        .mapNotNull { entry ->
            when (entry.section) {
                HomeSection.MEMORIES -> buildMemoriesSection(snapshot.memories, hostName, loadEdited)
                HomeSection.ALBUMS -> buildAlbumsSection(snapshot, hostName, loadEdited, usedAssetIds)
                HomeSection.PEOPLE -> buildPeopleSection(snapshot, hostName)
                HomeSection.RECENT -> buildRecentSection(snapshot.recentAssets, hostName, loadEdited)
                HomeSection.RANDOM -> buildRandomSection(snapshot, usedAssetIds, hostName, loadEdited)
                HomeSection.SEASONAL -> buildSeasonalSection(snapshot.seasonalAssets, hostName, loadEdited)
                HomeSection.FOLDERS -> buildFoldersSection(snapshot, pool, usedAssetIds, hostName, loadEdited)
                HomeSection.SETTINGS -> buildSettingsSection(
                    snapshot = snapshot,
                    pool = pool,
                    usedAssetIds = usedAssetIds,
                    hostName = hostName,
                    loadEdited = loadEdited,
                    screensaver = screensaver,
                )
                else -> HomeSectionState(
                    sectionId = entry.section.name,
                    titleRes = entry.section.titleRes,
                )
            }
        }
}

/** The photos of all memories in order; a photo can be in more than one, such as a birthday memory. */
internal fun List<Memory>.distinctAssets(): List<Asset> = flatMap { it.assets }.distinctBy { it.id }

private fun buildRandomSection(
    snapshot: HomeSnapshot,
    usedAssetIds: MutableSet<String>,
    hostName: String,
    loadEdited: Boolean,
): HomeSectionState {
    val asset = snapshot.randomAssets.firstOrNull { it.id !in usedAssetIds }
        ?: snapshot.randomAssets.firstOrNull()
    asset?.id?.let { usedAssetIds.add(it) }
    val card = asset?.let {
        MediaCardModel(
            id = it.id,
            title = it.originalFileName.orEmpty(),
            thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, it.id, THUMBNAIL_FORMAT, loadEdited),
        )
    }
    return HomeSectionState(
        sectionId = HomeSection.RANDOM.name,
        titleRes = HomeSection.RANDOM.titleRes,
        cards = listOfNotNull(card),
    )
}

private fun buildFoldersSection(
    snapshot: HomeSnapshot,
    pool: List<Asset>,
    usedAssetIds: MutableSet<String>,
    hostName: String,
    loadEdited: Boolean,
): HomeSectionState {
    val folderAssetId = pool.firstOrNull { it.id !in usedAssetIds }?.id ?: pool.firstOrNull()?.id
    folderAssetId?.let { usedAssetIds.add(it) }
    return HomeSectionState(
        sectionId = HomeSection.FOLDERS.name,
        titleRes = HomeSection.FOLDERS.titleRes,
        subtitle = snapshot.folderPaths.joinToString("\n").ifBlank { null },
        backdropUrl = ApiUtil.getThumbnailUrl(hostName, folderAssetId, THUMBNAIL_FORMAT, loadEdited),
    )
}

private fun buildSettingsSection(
    snapshot: HomeSnapshot,
    pool: List<Asset>,
    usedAssetIds: MutableSet<String>,
    hostName: String,
    loadEdited: Boolean,
    screensaver: ScreensaverTileConfig,
): HomeSectionState {
    val isAlbumsMode = screensaver.type == ScreenSaverType.ALBUMS && screensaver.albums.isNotEmpty()
    val albumCoverIds = if (isAlbumsMode) {
        snapshot.albums
            .filter { it.id in screensaver.albums }
            .mapNotNull { it.albumThumbnailAssetId }
            .filter { it.isNotBlank() }
    } else {
        emptyList()
    }
    val screensaverAssetId = albumCoverIds.firstOrNull { it !in usedAssetIds }
        ?: albumCoverIds.firstOrNull()
        ?: pool.firstOrNull { it.id !in usedAssetIds }?.id
        ?: pool.firstOrNull()?.id
    screensaverAssetId?.let(usedAssetIds::add)
    return HomeSectionState(
        sectionId = HomeSection.SETTINGS.name,
        titleRes = HomeSection.SETTINGS.titleRes,
        subtitle = screensaver.intervalSec.toString(),
        enabled = screensaver.enabled,
        backdropUrl = ApiUtil.getThumbnailUrl(
            hostName,
            screensaverAssetId,
            THUMBNAIL_FORMAT,
            loadEdited,
        ),
    )
}

/** One card for all of today's memories together: Home plays them as one slideshow. */
private fun buildMemoriesSection(
    memories: List<Memory>,
    hostName: String,
    loadEdited: Boolean,
): HomeSectionState? {
    val shown = memories.filter { it.assets.isNotEmpty() }
    val firstMemory = shown.firstOrNull() ?: return null
    val firstAsset = firstMemory.assets.first()
    // The year of a birthday memory is the year of birth, not that of the photos.
    val years = yearRange(shown.filter { it.type == ON_THIS_DAY }.ifEmpty { shown }.map { it.data.year })
    val card = MediaCardModel(
        id = firstMemory.id,
        title = firstAsset.exifInfo?.city?.takeIf { shown.size == 1 } ?: years,
        subtitle = shown.distinctAssets().size.toString(),
        badge = years.takeIf { shown.size == 1 },
        thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, firstAsset.id, THUMBNAIL_FORMAT, loadEdited),
    )
    return HomeSectionState(
        sectionId = HomeSection.MEMORIES.name,
        titleRes = HomeSection.MEMORIES.titleRes,
        cards = listOf(card),
    )
}

private fun buildAlbumsSection(
    snapshot: HomeSnapshot,
    hostName: String,
    loadEdited: Boolean,
    usedAssetIds: MutableSet<String>,
): HomeSectionState {
    val cards = snapshot.albums.take(HOME_CARD_LIMIT).map { album ->
        MediaCardModel(
            id = album.id,
            title = album.albumName,
            badge = album.assetCount.toString(),
            thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, album.albumThumbnailAssetId, THUMBNAIL_FORMAT, loadEdited),
        )
    }
    val albumCoverId = snapshot.albums
        .mapNotNull { it.albumThumbnailAssetId }
        .firstOrNull { it.isNotBlank() && it !in usedAssetIds }
        ?: snapshot.albums.mapNotNull { it.albumThumbnailAssetId }.firstOrNull { it.isNotBlank() }
    albumCoverId?.let { usedAssetIds.add(it) }

    val backdropUrl = ApiUtil.getThumbnailUrl(hostName, albumCoverId, THUMBNAIL_FORMAT, loadEdited)

    return HomeSectionState(
        sectionId = HomeSection.ALBUMS.name,
        titleRes = HomeSection.ALBUMS.titleRes,
        subtitle = snapshot.albums.size.toString(),
        cards = cards,
        backdropUrl = backdropUrl,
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
            thumbnailUrl = ApiUtil.getPersonThumbnail(hostName, person.id.toString()),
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
    loadEdited: Boolean,
): HomeSectionState {
    val cards = assets.take(HOME_CARD_LIMIT).map { asset ->
        MediaCardModel(
            id = asset.id,
            title = asset.exifInfo?.city ?: asset.originalFileName.orEmpty(),
            subtitle = asset.exifInfo?.country,
            thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, asset.id, THUMBNAIL_FORMAT, loadEdited),
            isVideo = asset.type.equals("VIDEO", ignoreCase = true),
            isFavorite = asset.isFavorite,
        )
    }
    return HomeSectionState(
        sectionId = HomeSection.RECENT.name,
        titleRes = HomeSection.RECENT.titleRes,
        subtitle = assets.size.toString(),
        cards = cards,
        badgeCount = countWithinLastWeek(assets).takeIf { it > 0 },
    )
}

private fun buildSeasonalSection(
    assets: List<Asset>,
    hostName: String,
    loadEdited: Boolean,
): HomeSectionState {
    val card = assets.firstOrNull()?.let {
        MediaCardModel(
            id = it.id,
            title = it.originalFileName.orEmpty(),
            thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, it.id, THUMBNAIL_FORMAT, loadEdited),
        )
    }
    val span = seasonalSpan(assets)
    return HomeSectionState(
        sectionId = HomeSection.SEASONAL.name,
        titleRes = HomeSection.SEASONAL.titleRes,
        titleFormatRes = span?.let { R.string.seasonal_title },
        titleArgs = span?.let { listOf(it.month) }.orEmpty(),
        cards = listOfNotNull(card),
        subtitleRes = span?.let { R.string.seasonal_span },
        subtitleArgs = span?.let { listOf(it.month, it.years) }.orEmpty(),
    )
}

