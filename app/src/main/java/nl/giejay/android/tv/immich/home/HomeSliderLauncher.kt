package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.mediaslider.util.LoadMore
import nl.giejay.mediaslider.util.LoadMoreResult
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel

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
        val sliderItems = assets.toSliderItems(keepOrder = true, mergePortrait = mergePortrait)
        val startPosition = startAssetId?.let { id ->
            sliderItems.indexOfFirst { it.ids().contains(id) }.coerceAtLeast(0)
        } ?: 0
        sliderViewModel.configuration = buildViewerSliderConfig(
            items = sliderItems,
            startPosition = startPosition,
            hideMediaCount = hideMediaCount,
            loadMore = loadMoreItems(loadMoreAssets, mergePortrait),
            onAssetSelected = { item -> item.ids().firstOrNull()?.let(onAssetSelected) },
        )
        navigate()
    }

    private fun loadMoreItems(
        loadMoreAssets: (suspend () -> Pair<List<Asset>, Boolean>)?,
        mergePortrait: Boolean,
    ): LoadMore? = loadMoreAssets?.let { fetch ->
        val loadMore: LoadMore = suspend {
            val (moreAssets, hasMore) = fetch()
            LoadMoreResult(moreAssets.toSliderItems(true, mergePortrait), hasMore)
        }
        loadMore
    }
}
