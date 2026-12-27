package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder

private const val THUMBNAIL_FORMAT = "thumbnail"
private const val HERO_FORMAT = "preview"

internal data class AlbumParams(
    val albumId: String,
    val albumName: String,
)

internal data class AlbumQuerySettings(
    val sortOrder: PhotosOrder,
    val contentType: ContentType,
    val favoritesOnly: Boolean,
) {
    val hasFilter: Boolean get() = favoritesOnly || contentType != ContentType.ALL
}

/**
 * One step of the album sort chip: each dated order comes with day headers first and as a plain
 * grid second; random has no days to group by.
 */
internal data class AlbumSortStep(
    val order: PhotosOrder,
    val groupByDay: Boolean,
) {
    fun next(): AlbumSortStep =
        if (groupByDay && order != PhotosOrder.RANDOM) {
            copy(groupByDay = false)
        } else {
            val orders = PhotosOrder.entries
            AlbumSortStep(orders[(orders.indexOf(order) + 1) % orders.size], groupByDay = true)
        }
}

/** How the loaded assets are shown; changing these never reloads the album. */
internal data class AlbumDisplaySettings(
    val isScreensaverAlbum: Boolean,
    val loadEdited: Boolean,
    val groupByDay: Boolean,
)

internal data class AlbumAssetsLoadState(
    val album: Album? = null,
    val assets: List<Asset> = emptyList(),
    val heroAssetId: String? = null,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

internal fun buildDetailsUiState(
    params: AlbumParams,
    settings: AlbumQuerySettings,
    state: AlbumAssetsLoadState,
    display: AlbumDisplaySettings,
    hostName: String,
): AlbumDetailsUiState {
    val hasDays = settings.sortOrder != PhotosOrder.RANDOM
    val dayGroups = AlbumDayGrouper.group(
        assets = state.assets,
        groupByDay = hasDays && display.groupByDay,
        thumbnailUrlFor = { asset ->
            ApiUtil.getThumbnailUrl(hostName, asset.id, THUMBNAIL_FORMAT, display.loadEdited)
        },
    )
    return AlbumDetailsUiState(
        albumId = params.albumId,
        albumName = params.albumName,
        heroThumbnailUrl = ApiUtil.getThumbnailUrl(hostName, state.heroAssetId, HERO_FORMAT, display.loadEdited),
        itemCount = countAlbumItems(
            loadedAssets = state.assets,
            hasMorePages = state.hasMore,
            albumTotal = if (settings.hasFilter) null else state.album?.assetCount,
        ),
        dateRangeLabel = AlbumDayGrouper.formatDateRange(state.assets),
        locationLabel = AlbumDayGrouper.primaryLocation(state.assets),
        sortOrder = settings.sortOrder,
        contentType = settings.contentType,
        favoritesOnly = settings.favoritesOnly,
        plainGrid = hasDays && !display.groupByDay,
        isScreensaverAlbum = display.isScreensaverAlbum,
        dayGroups = if (state.hasMore) dayGroups.withOpenLastDay() else dayGroups,
        totalLoadedCount = state.assets.size,
        hasMore = state.hasMore,
        isLoading = state.isLoading,
        isLoadingMore = state.isLoadingMore,
        errorMessage = state.errorMessage,
    )
}

/** The last loaded day may continue on the next page, so its count is not known yet. */
private fun List<AssetDayGroup>.withOpenLastDay(): List<AssetDayGroup> =
    dropLast(1) + takeLast(1).map { it.copy(itemCount = null) }
