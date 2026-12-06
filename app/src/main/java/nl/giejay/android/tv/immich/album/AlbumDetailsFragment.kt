package nl.giejay.android.tv.immich.album

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import arrow.core.Either
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.album.details.AlbumDetailsScreen
import nl.giejay.android.tv.immich.album.details.AlbumDetailsViewModel
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.MAX_SEARCH_PAGE_SIZE
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.assets.GenericAssetFragment
import nl.giejay.android.tv.immich.home.HomeFragmentDirections
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.BooleanPref
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.EnumByTitlePref
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PHOTOS_SORTING_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.util.LoadMore
import nl.giejay.mediaslider.util.LoadMoreResult
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel
import javax.inject.Inject


@AndroidEntryPoint
class AlbumDetailsFragment : GenericAssetFragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val detailsViewModel: AlbumDetailsViewModel by viewModels()
    private val sharedSliderViewModel: MediaSliderViewModel by activityViewModels()
    private val focusedAssetIdState = mutableStateOf<String?>(null)

    lateinit var albumId: String
    lateinit var albumName: String

    private val useCompose: Boolean
        get() = PreferenceManager.get(APP_THEME) != ThemeId.CLASSIC

    override fun fetchInitialItems() {
        if (!useCompose) super.fetchInitialItems()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        if (!useCompose) return super.onCreateView(inflater, container, savedInstanceState)
        val args = AlbumDetailsFragmentArgs.fromBundle(requireArguments())
        albumId = args.albumId
        albumName = args.albumName
        detailsViewModel.initialize(albumId, albumName)
        return createAlbumDetailsComposeView(
            fragment = this,
            appPreferences = appPreferences,
            detailsViewModel = detailsViewModel,
            focusedAssetIdState = focusedAssetIdState,
            onLaunchSlider = { startAssetId, shuffle ->
                launchAlbumComposeSlider(
                    fragment = this,
                    appPreferences = appPreferences,
                    detailsViewModel = detailsViewModel,
                    sliderViewModel = sharedSliderViewModel,
                    focusedAssetIdState = focusedAssetIdState,
                    startAssetId = startAssetId,
                    shuffle = shuffle,
                )
            },
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (useCompose) return
        super.onViewCreated(view, savedInstanceState)
    }

    override fun getFilterKey(): EnumByTitlePref<ContentType> {
        albumId = AlbumDetailsFragmentArgs.fromBundle(requireArguments()).albumId
        albumName = AlbumDetailsFragmentArgs.fromBundle(requireArguments()).albumName
        return FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM(albumId, albumName)
    }

    override fun getSortingKey(): EnumByTitlePref<PhotosOrder> {
        albumId = AlbumDetailsFragmentArgs.fromBundle(requireArguments()).albumId
        albumName = AlbumDetailsFragmentArgs.fromBundle(requireArguments()).albumName
        return PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(albumId, albumName)
    }

    // Only used while sorting on RANDOM; recreated whenever sort or filter changes (see clearState)
    private var randomLoader: RandomAlbumAssetLoader? = null

    override fun getFavoritesKey(): BooleanPref {
        albumId = AlbumDetailsFragmentArgs.fromBundle(requireArguments()).albumId
        return FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM(albumId)
    }

    override suspend fun loadItems(apiClient: ApiClient, page: Int, pageCount: Int): Either<String, List<Asset>> {
        if (currentSort == PhotosOrder.RANDOM) {
            val loader = randomLoader ?: createClassicRandomLoader(apiClient, albumId, currentFilter).also {
                randomLoader = it
            }
            return loader.next(pageCount).map { it.map { a -> a.copy(albumName = albumName) } }
        }
        return apiClient.listAssets(
            page = page,
            pageCount = pageCount,
            order = if (currentSort == PhotosOrder.NEWEST_OLDEST) "desc" else "asc",
            contentType = currentFilter,
            albumIds = listOf(albumId),
            isFavorite = isFavoriteFilter
        ).map { it.assets.map { a -> a.copy(albumName = albumName) } }
    }

    override fun allPagesLoaded(items: List<Asset>): Boolean {
        return if (currentSort == PhotosOrder.RANDOM) {
            randomLoader?.exhausted ?: true
        } else {
            super.allPagesLoaded(items)
        }
    }

    override fun clearState() {
        super.clearState()
        randomLoader = null
    }

    override fun openPopUpMenu() {
        findNavController().navigate(
            HomeFragmentDirections.actionGlobalToSettingsDialog("album_details", albumId, albumName)
        )
    }

    override fun setTitle(response: List<Asset>) {
        title = albumName
    }
}

private fun createClassicRandomLoader(
    apiClient: ApiClient,
    albumId: String,
    currentFilter: ContentType,
): RandomAlbumAssetLoader = RandomAlbumAssetLoader(
    albumAssetCount = { apiClient.getAlbum(albumId).map { it.assetCount } },
    randomFetch = { size ->
        apiClient.listAssets(
            page = 1,
            pageCount = size,
            random = true,
            contentType = currentFilter,
            albumIds = listOf(albumId),
        ).map { it.assets }
    },
    sweepFetch = {
        apiClient.listAssetsFromAlbum(listOf(albumId), currentFilter, MAX_SEARCH_PAGE_SIZE).map { it.assets }
    },
)

private fun launchAlbumComposeSlider(
    fragment: AlbumDetailsFragment,
    appPreferences: AppPreferences,
    detailsViewModel: AlbumDetailsViewModel,
    sliderViewModel: MediaSliderViewModel,
    focusedAssetIdState: androidx.compose.runtime.MutableState<String?>,
    startAssetId: String?,
    shuffle: Boolean,
) {
    val rawAssets = detailsViewModel.currentAssets()
    if (rawAssets.isEmpty()) return
    val assets = if (shuffle) rawAssets.shuffled() else rawAssets
    val mergePortrait = appPreferences.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
    val sliderItems = assets.toSliderItems(keepOrder = true, mergePortrait = mergePortrait)
    val startPosition = startAssetId?.let { id ->
        sliderItems.indexOfFirst { it.ids().contains(id) }.coerceAtLeast(0)
    } ?: 0
    val loadMore: LoadMore = suspend {
        if (shuffle) {
            LoadMoreResult(emptyList(), false)
        } else {
            val (moreAssets, hasMore) = detailsViewModel.loadMoreAssetsForSlider()
            LoadMoreResult(moreAssets.toSliderItems(true, mergePortrait), hasMore)
        }
    }
    sliderViewModel.configuration = buildViewerSliderConfig(
        items = sliderItems,
        startPosition = startPosition,
        loadMore = loadMore,
        onAssetSelected = { item -> focusedAssetIdState.value = item.ids().firstOrNull() },
    )
    fragment.findNavController().navigate(AlbumDetailsFragmentDirections.actionToPhotoSlider())
}

private fun createAlbumDetailsComposeView(
    fragment: AlbumDetailsFragment,
    appPreferences: AppPreferences,
    detailsViewModel: AlbumDetailsViewModel,
    focusedAssetIdState: androidx.compose.runtime.MutableState<String?>,
    onLaunchSlider: (startAssetId: String?, shuffle: Boolean) -> Unit,
): View = ComposeView(fragment.requireContext()).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    setContent {
        val state by detailsViewModel.uiState.collectAsStateWithLifecycle()
        val themeId by appPreferences.observe(APP_THEME)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(APP_THEME))
        val accent by appPreferences.observe(ACCENT_COLOR)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(ACCENT_COLOR))
        ImmichTvTheme(theme = ThemeRegistry.resolve(themeId, accent)) {
            AlbumDetailsScreen(
                state = state,
                onAction = detailsViewModel::onAction,
                onPlaySlideshow = { shuffle -> onLaunchSlider(null, shuffle) },
                onOpenAsset = { assetId -> onLaunchSlider(assetId, false) },
                focusedAssetId = focusedAssetIdState.value,
                onFocusedAssetConsumed = { focusedAssetIdState.value = null },
            )
        }
    }
}
