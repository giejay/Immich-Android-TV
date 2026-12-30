package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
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

/** How the loaded assets are shown; changing these never reloads the album. */
internal data class AlbumDisplaySettings(
    val isScreensaverAlbum: Boolean,
    val loadEdited: Boolean,
    val groupByDay: Boolean,
    val photoLayout: PhotoLayout,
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
    // During a reload the previous assets are still shown, and they may be only a part of the album.
    val mayHaveMore = state.hasMore || state.isLoading
    val dayGroups = AlbumDayGrouper.group(
        assets = state.assets,
        groupByDay = display.groupByDay && settings.sortOrder != PhotosOrder.RANDOM,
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
            hasMorePages = mayHaveMore,
            albumTotal = if (settings.hasFilter) null else state.album?.assetCount,
        ),
        dateRangeLabel = AlbumDayGrouper.formatDateRange(state.assets),
        locationLabel = AlbumDayGrouper.primaryLocation(state.assets),
        sortOrder = settings.sortOrder,
        contentType = settings.contentType,
        favoritesOnly = settings.favoritesOnly,
        groupByDay = display.groupByDay,
        photoLayout = display.photoLayout,
        isScreensaverAlbum = display.isScreensaverAlbum,
        dayGroups = if (mayHaveMore) dayGroups.withOpenLastDay() else dayGroups,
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
