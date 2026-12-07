package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Date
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
): List<HomeSectionState> =
    layout
        .filter { it.visible || !it.section.canHide }
        .mapNotNull { entry ->
            when (entry.section) {
                HomeSection.MEMORIES -> buildMemoriesSection(snapshot.memories, hostName, loadEdited)
                HomeSection.ALBUMS -> buildAlbumsSection(snapshot, hostName, loadEdited)
                HomeSection.PEOPLE -> buildPeopleSection(snapshot, hostName)
                HomeSection.RECENT -> buildRecentSection(snapshot.recentAssets, hostName, loadEdited)
                HomeSection.RANDOM -> buildBackdropSection(
                    HomeSection.RANDOM,
                    snapshot.randomAssets.firstOrNull(),
                    hostName,
                    loadEdited,
                )
                HomeSection.SEASONAL -> buildSeasonalSection(snapshot.seasonalAssets, hostName, loadEdited)
                HomeSection.FOLDERS -> HomeSectionState(
                    sectionId = HomeSection.FOLDERS.name,
                    titleRes = HomeSection.FOLDERS.titleRes,
                    subtitle = snapshot.folderPaths.joinToString("\n").ifBlank { null },
                )
                HomeSection.SETTINGS -> HomeSectionState(
                    sectionId = HomeSection.SETTINGS.name,
                    titleRes = HomeSection.SETTINGS.titleRes,
                    subtitle = screensaverIntervalSec.toString(),
                    enabled = screensaverEnabled,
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
): HomeSectionState {
    val cards = snapshot.albums.take(HOME_CARD_LIMIT).map { album ->
        MediaCardModel(
            id = album.id,
            title = album.albumName,
            badge = album.assetCount.toString(),
            thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, album.albumThumbnailAssetId, THUMBNAIL_FORMAT, loadEdited),
        )
    }
    return HomeSectionState(
        sectionId = HomeSection.ALBUMS.name,
        titleRes = HomeSection.ALBUMS.titleRes,
        subtitle = snapshot.albums.size.toString(),
        cards = cards,
        sharedCount = snapshot.albums.count { it.shared },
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

private fun buildBackdropSection(
    section: HomeSection,
    asset: Asset?,
    hostName: String,
    loadEdited: Boolean,
): HomeSectionState {
    val card = asset?.let {
        MediaCardModel(
            id = it.id,
            title = it.originalFileName.orEmpty(),
            thumbnailUrl = ApiUtil.getThumbnailUrl(hostName, it.id, THUMBNAIL_FORMAT, loadEdited),
        )
    }
    return HomeSectionState(
        sectionId = section.name,
        titleRes = section.titleRes,
        cards = listOfNotNull(card),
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
    val dates = assets.mapNotNull { it.displayDate() }
    if (dates.isEmpty()) return null
    val month = today.month.getDisplayName(TextStyle.FULL, locale)
    val years = dates.map { it.year }.distinct().sorted()
    val span = if (years.size == 1) years.first().toString() else "${years.first()} – ${years.last()}"
    return SeasonalSpan(month = month, years = span)
}

internal fun countWithinLastWeek(assets: List<Asset>, today: LocalDate = LocalDate.now()): Int {
    val cutoff = today.minus(RECENT_WEEK_DAYS, ChronoUnit.DAYS)
    return assets.count { date -> date.displayDate()?.isAfter(cutoff) == true }
}

private fun Asset.displayDate(): LocalDate? {
    val date: Date = exifInfo?.dateTimeOriginal ?: fileCreatedAt ?: return null
    return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
}
