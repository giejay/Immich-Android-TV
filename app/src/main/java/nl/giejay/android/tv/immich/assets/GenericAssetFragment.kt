package nl.giejay.android.tv.immich.assets

import android.os.Bundle
import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.giejay.android.tv.immich.album.AlbumDetailsFragmentDirections
import nl.giejay.android.tv.immich.api.MAX_SEARCH_PAGE_SIZE
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.card.Card
import nl.giejay.android.tv.immich.home.HomeFragmentDirections
import nl.giejay.android.tv.immich.settings.SettingsDialogFragment
import nl.giejay.android.tv.immich.shared.fragment.VerticalCardGridFragment
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SHOW_FAVORITES_ONLY
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.BooleanPref
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.EnumByTitlePref
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.Utils.pmap
import nl.giejay.android.tv.immich.shared.util.toCard
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.mediaslider.util.LoadMore
import nl.giejay.mediaslider.util.LoadMoreResult
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel

abstract class GenericAssetFragment : VerticalCardGridFragment<Asset>() {
    protected lateinit var currentFilter: ContentType
    protected lateinit var currentSort: PhotosOrder
    protected var isFavoriteFilter: Boolean = false
    private var excludedAssetsLoaded = false
    protected var excludedAssetIds: Set<String> = emptySet()

    private val sliderViewModel: MediaSliderViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val sortingKey = getSortingKey()
        val filterKey = getFilterKey()
        val favoritesKey = getFavoritesKey()
        currentSort = PreferenceManager.get(sortingKey)
        currentFilter = PreferenceManager.get(filterKey)
        isFavoriteFilter = PreferenceManager.get(favoritesKey)
        super.onCreate(savedInstanceState)
        PreferenceManager.subscribeMultiple(listOf(sortingKey, filterKey)) { state ->
            if(state[sortingKey.key()] != currentSort || state[filterKey.key()] != currentFilter){
                clearState()
                currentSort = state[sortingKey.key()] as PhotosOrder
                currentFilter = state[filterKey.key()] as ContentType
                fetchInitialItems()
            }
        }
    }

    override fun filterItems(items: List<Asset>): List<Asset> {
        return items.filter { currentFilter ==  ContentType.ALL || it.type.equals(currentFilter.toString(), ignoreCase = true) }
            .filter(excludeByTag())
            .filterNot { excludedAssetIds.contains(it.id) }
    }

    override fun itemKey(item: Asset): Any = item.id

    private fun excludeByTag() = { asset: Asset ->
        asset.tags?.none { t -> t.name == "exclude_immich_tv" } ?: true
    }

    override suspend fun loadData(): Either<String, List<Asset>> {
        if (!excludedAssetsLoaded) {
            val excludedAlbums = PreferenceManager.get(EXCLUDE_ASSETS_IN_ALBUM)
            if (excludedAlbums.isNotEmpty()) {
                excludedAssetIds = excludedAlbums.toList().pmap {
                    apiClient.listAssetsFromAlbum(listOf(it), pageCount = MAX_SEARCH_PAGE_SIZE, isFavorite = isFavoriteFilter)
                        .getOrElse { AssetResponse(emptyList(), false) }
                        .assets
                        .map { it -> it.id }
                }.flatten().toSet()
            }
            excludedAssetsLoaded = true
        }
        return super.loadData()
    }

    open fun getSortingKey(): EnumByTitlePref<PhotosOrder>{
        return ALL_ASSETS_SORTING
    }

    open fun getFilterKey(): EnumByTitlePref<ContentType>{
        return FILTER_CONTENT_TYPE
    }

    open fun getFavoritesKey(): BooleanPref {
        return ALL_ASSETS_SHOW_FAVORITES_ONLY
    }

    override fun sortItems(items: List<Asset>): List<Asset> {
        return items.sortedWith(currentSort.sort)
    }

    override fun onItemSelected(card: Card, indexOf: Int) {
        // no use case yet
    }

    open fun showMediaCount(): Boolean {
        return false
    }

    override fun openPopUpMenu() {
        findNavController().navigate(
            HomeFragmentDirections.actionGlobalToSettingsDialog(SettingsDialogFragment.TYPE_GENERIC_ASSET_SETTINGS)
        )
    }

    /**
     * Handles clicking an asset card to open the photo slider.
     *
     * Similar to the Timeline, preparing the full list of slider items (potentially
     * thousands) is done on a background thread to keep the UI responsive and
     * provide immediate visual feedback via a loading spinner.
     */
    override fun onItemClicked(card: Card) {
        progressBar?.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.Default) {
            val toSliderItems = assets.toSliderItems(
                keepOrder = true,
                mergePortrait = PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
            )
            val loadMore: LoadMore = suspend {
                val moreAssets = loadMoreAssets()
                // also load the data in the overview
                setDataOnMain(moreAssets)
                LoadMoreResult(
                    moreAssets.toSliderItems(true, PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)),
                    moreAssets.isNotEmpty() && !allPagesLoaded
                )
            }

            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                progressBar?.visibility = View.GONE
                val config = buildViewerSliderConfig(
                    items = toSliderItems,
                    startPosition = toSliderItems.indexOfFirst { it.ids().contains(card.id) },
                    loadMore = loadMore,
                    onAssetSelected = { item ->
                        val index = this@GenericAssetFragment.assets.indexOfFirst { item.ids().contains(it.id) }
                        manualUpdatePosition(index)
                    },
                )
                sliderViewModel.configuration = config
                findNavController().navigate(AlbumDetailsFragmentDirections.actionToPhotoSlider())
            }
        }
    }

    override fun getBackgroundPicture(it: Asset): String? {
        return ApiUtil.getFileUrl(it.id, "IMAGE")
    }

    override fun createCard(a: Asset): Card {
        return a.toCard()
    }
}
