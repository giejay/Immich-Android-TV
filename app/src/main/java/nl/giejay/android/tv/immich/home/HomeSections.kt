package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.time.temporal.ChronoUnit

private const val HOME_CARD_LIMIT = 15
private const val HOME_PEOPLE_LIMIT = 4
private const val THUMBNAIL_FORMAT = "thumbnail"
private const val RECENT_WEEK_DAYS = 7L

/** Builds the tile states for the home feed from the layout order and the loaded snapshot. */
internal fun buildHomeSections(
    layout: List<HomeSectionSetting>,
    snapshot: HomeSnapshot,
    hostName: String,
    loadEdited: Boolean,
    screensaverIntervalSec: Int,
    screensaverEnabled: Boolean,
): List<HomeSectionState> {
    val usedAssetIds = mutableSetOf<String>()
    snapshot.memories.firstOrNull()?.assets?.firstOrNull()?.id?.let { usedAssetIds.add(it) }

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
                    screensaverIntervalSec = screensaverIntervalSec,
                    screensaverEnabled = screensaverEnabled,
                )
                else -> HomeSectionState(
                    sectionId = entry.section.name,
                    titleRes = entry.section.titleRes,
                )
            }
        }
}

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
    screensaverIntervalSec: Int,
    screensaverEnabled: Boolean,
): HomeSectionState {
    val screensaverType = runCatching { PreferenceManager.get(SCREENSAVER_TYPE) }.getOrNull()
    val screensaverAlbums = runCatching { PreferenceManager.get(SCREENSAVER_ALBUMS) }.getOrNull().orEmpty()
    val isAlbumsMode = screensaverType == ScreenSaverType.ALBUMS && screensaverAlbums.isNotEmpty()
    val screensaverAssetId = if (isAlbumsMode) {
        snapshot.albums.firstOrNull { it.id in screensaverAlbums }?.albumThumbnailAssetId
            ?: pool.firstOrNull { it.id !in usedAssetIds }?.id
    } else {
        pool.firstOrNull { it.id !in usedAssetIds }?.id ?: pool.firstOrNull()?.id
    }
    screensaverAssetId?.let { usedAssetIds.add(it) }
    return HomeSectionState(
        sectionId = HomeSection.SETTINGS.name,
        titleRes = HomeSection.SETTINGS.titleRes,
        subtitle = screensaverIntervalSec.toString(),
        enabled = screensaverEnabled,
        backdropUrl = ApiUtil.getThumbnailUrl(
            hostName,
            screensaverAssetId,
            THUMBNAIL_FORMAT,
            loadEdited,
        ),
    )
}

private fun buildMemoriesSection(
    memories: List<Memory>,
    hostName: String,
    loadEdited: Boolean,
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
                thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, firstAsset.id, THUMBNAIL_FORMAT, loadEdited),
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

internal data class SeasonalSpan(val month: String, val years: String)

/**
 * "Every December, 2018 – 2025" built from the seasonal sample's own dates. The sample holds one
 * asset per year, so the month plus the year range is the honest concrete summary.
 */
internal fun seasonalSpan(
    assets: List<Asset>,
    today: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): SeasonalSpan? {
    val dates = assets.mapNotNull { asset ->
        val raw = asset.exifInfo?.dateTimeOriginal ?: asset.fileCreatedAt ?: return@mapNotNull null
        raw.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
    }
    if (dates.isEmpty()) return null
    val month = today.month.getDisplayName(TextStyle.FULL, locale)
    val years = dates.map { it.year }.distinct().sorted()
    val span = if (years.size == 1) years.first().toString() else "${years.first()} – ${years.last()}"
    return SeasonalSpan(month = month, years = span)
}

internal fun countWithinLastWeek(assets: List<Asset>, today: LocalDate = LocalDate.now()): Int {
    val cutoff = today.minus(RECENT_WEEK_DAYS, ChronoUnit.DAYS)
    return assets.count { asset ->
        val date = asset.exifInfo?.dateTimeOriginal ?: asset.fileCreatedAt
        date?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalDate()?.isAfter(cutoff) == true
    }
}




