package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_FORCE_ORIGINAL_VIDEO
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.mediaslider.util.LoadMore
import nl.giejay.mediaslider.util.LoadMoreResult
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel

// Maximum number of items mapped to SliderItemViewHolder during initial launch.
// Large folder trees can contain 10,000+ items; mapping them all at once on launch blocks
// the main thread and causes ANR crashes.
private const val INITIAL_SLIDER_BATCH_SIZE = 100

// Number of items to include BEFORE startAssetId in the initial batch, so the user can
// still swipe backward a few items immediately after opening a photo in the middle of a list.
private const val PREVIOUS_ITEMS_PREFETCH = 20

/**
 * Opens the slideshow from a home screen card or feed. It owns the slider configuration and the
 * "load more" bridging so [HomeFragment] only decides which assets to show and where to navigate.
 */
class HomeSliderLauncher(
    private val sliderViewModel: MediaSliderViewModel,
    private val appPreferences: AppPreferences,
) {

    fun launch(
        assets: List<Asset>,
        navigate: () -> Unit,
        startAssetId: String? = null,
        /** A memory's overlay already shows its own progress, so the counter is redundant. */
        timelineView: Boolean = false,
        hideMediaCount: Boolean = timelineView,
        loadMoreAssets: (suspend () -> Pair<List<Asset>, Boolean>)? = null,
        onAssetSelected: (assetId: String) -> Unit = {},
    ) {
        if (assets.isEmpty()) return
        val mergePortrait = !timelineView && appPreferences.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
        val forceOriginalVideo = appPreferences.get(SLIDER_FORCE_ORIGINAL_VIDEO)
        val loadEditedPhoto = appPreferences.get(SLIDER_LOAD_EDITED_PHOTO)
        val hostName = appPreferences.hostName

        // Find the index of the requested start asset within the full list.
        val rawStartIndex = startAssetId?.let { id ->
            assets.indexOfFirst { it.id == id }.coerceAtLeast(0)
        } ?: 0

        // If the asset list exceeds INITIAL_SLIDER_BATCH_SIZE, window the initial items around
        // rawStartIndex instead of mapping all 10,000+ items at once.
        val (initialSlice, startInSlice, initialNextOffset) = if (assets.size > INITIAL_SLIDER_BATCH_SIZE) {
            val startIndex = (rawStartIndex - PREVIOUS_ITEMS_PREFETCH).coerceAtLeast(0)
            val endIndex = (startIndex + INITIAL_SLIDER_BATCH_SIZE).coerceAtMost(assets.size)
            val slice = assets.subList(startIndex, endIndex)
            val offsetInSlice = rawStartIndex - startIndex
            Triple(slice, offsetInSlice, endIndex)
        } else {
            Triple(assets, rawStartIndex, assets.size)
        }

        // Map only the initial slice to SliderItemViewHolders for instant opening.
        val sliderItems = initialSlice.toSliderItems(
            keepOrder = true,
            mergePortrait = mergePortrait,
            forceOriginalVideo = forceOriginalVideo,
            loadEditedPhoto = loadEditedPhoto,
            hostName = hostName,
        )

        // Calculate the starting position within the mapped initial slice.
        val startPosition = if (startAssetId != null && initialSlice.size > startInSlice) {
            val targetId = initialSlice[startInSlice].id
            sliderItems.indexOfFirst { it.ids().contains(targetId) }.coerceAtLeast(0)
        } else {
            startInSlice.coerceAtMost((sliderItems.size - 1).coerceAtLeast(0))
        }

        sliderViewModel.configuration = buildViewerSliderConfig(
            items = sliderItems,
            startPosition = startPosition,
            hideMediaCount = hideMediaCount,
            loadMore = windowedLoadMoreItems(
                assets = assets,
                initialOffset = initialNextOffset,
                loadMoreAssets = loadMoreAssets,
                mergePortrait = mergePortrait,
                forceOriginalVideo = forceOriginalVideo,
                loadEditedPhoto = loadEditedPhoto,
                hostName = hostName,
            ),
            onAssetSelected = { item -> item.ids().firstOrNull()?.let(onAssetSelected) },
        )
        navigate()
    }

    /**
     * Bridges on-demand slider paging:
     * 1. While in-memory assets remain (initialOffset < assets.size), it slices and maps the next
     *    [INITIAL_SLIDER_BATCH_SIZE] chunk as the user swipes forward.
     * 2. Once the in-memory assets are exhausted, it delegates to [loadMoreAssets] to fetch
     *    subsequent network pages if available.
     */
    private fun windowedLoadMoreItems(
        assets: List<Asset>,
        initialOffset: Int,
        loadMoreAssets: (suspend () -> Pair<List<Asset>, Boolean>)?,
        mergePortrait: Boolean,
        forceOriginalVideo: Boolean,
        loadEditedPhoto: Boolean,
        hostName: String,
    ): LoadMore? {
        var currentOffset = initialOffset
        val hasInMemory = currentOffset < assets.size
        if (!hasInMemory && loadMoreAssets == null) return null

        return suspend {
            if (currentOffset < assets.size) {
                // Fetch next chunk from remaining in-memory assets.
                val end = (currentOffset + INITIAL_SLIDER_BATCH_SIZE).coerceAtMost(assets.size)
                val chunk = assets.subList(currentOffset, end)
                currentOffset = end
                val chunkItems = chunk.toSliderItems(
                    keepOrder = true,
                    mergePortrait = mergePortrait,
                    forceOriginalVideo = forceOriginalVideo,
                    loadEditedPhoto = loadEditedPhoto,
                    hostName = hostName,
                )
                val canMore = currentOffset < assets.size || (loadMoreAssets != null)
                LoadMoreResult(chunkItems, canMore)
            } else if (loadMoreAssets != null) {
                // In-memory assets exhausted; fetch next page from network supplier.
                val (moreAssets, hasMore) = loadMoreAssets()
                val chunkItems = moreAssets.toSliderItems(
                    keepOrder = true,
                    mergePortrait = mergePortrait,
                    forceOriginalVideo = forceOriginalVideo,
                    loadEditedPhoto = loadEditedPhoto,
                    hostName = hostName,
                )
                LoadMoreResult(chunkItems, hasMore)
            } else {
                LoadMoreResult(emptyList(), false)
            }
        }
    }
}
