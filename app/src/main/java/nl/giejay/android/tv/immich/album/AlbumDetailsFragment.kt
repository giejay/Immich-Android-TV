package nl.giejay.android.tv.immich.album

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.album.details.AlbumDetailsScreen
import nl.giejay.android.tv.immich.album.details.AlbumDetailsViewModel
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.util.LoadMore
import nl.giejay.mediaslider.util.LoadMoreResult
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel
import javax.inject.Inject

@AndroidEntryPoint
class AlbumDetailsFragment : Fragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val detailsViewModel: AlbumDetailsViewModel by viewModels()
    private val sliderViewModel: MediaSliderViewModel by activityViewModels()
    private val focusedAssetIdState: MutableState<String?> = mutableStateOf(null)
    private var shuffleJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val args = AlbumDetailsFragmentArgs.fromBundle(requireArguments())
        detailsViewModel.initialize(args.albumId, args.albumName)
        return ComposeView(requireContext()).apply {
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
                        onPlaySlideshow = { shuffle -> if (shuffle) playShuffled() else playInOrder(null) },
                        onOpenAsset = ::playInOrder,
                        focusedAssetId = focusedAssetIdState.value,
                        onFocusedAssetConsumed = { focusedAssetIdState.value = null },
                    )
                }
            }
        }
    }

    private fun playInOrder(startAssetId: String?) = launchSlider(
        assets = detailsViewModel.currentAssets(),
        startAssetId = startAssetId,
        loadMoreAssets = detailsViewModel::loadMoreAssetsForSlider,
        // Back in the album, the photo that was shown last gets the focus.
        onAssetSelected = { item -> focusedAssetIdState.value = item.ids().firstOrNull() },
    )

    private fun playShuffled() {
        // The first photos come from the server, so a second press must not start it twice.
        if (shuffleJob?.isActive == true) return
        shuffleJob = viewLifecycleOwner.lifecycleScope.launch {
            val shuffle = detailsViewModel.startShuffle()
            launchSlider(assets = shuffle.firstAssets, startAssetId = null, loadMoreAssets = shuffle.loadMore)
        }
    }

    private fun launchSlider(
        assets: List<Asset>,
        startAssetId: String?,
        loadMoreAssets: (suspend () -> Pair<List<Asset>, Boolean>)?,
        onAssetSelected: (SliderItemViewHolder) -> Unit = {},
    ) {
        if (assets.isEmpty()) return
        val mergePortrait = appPreferences.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
        val sliderItems = assets.toSliderItems(keepOrder = true, mergePortrait = mergePortrait)
        val startPosition = startAssetId?.let { id ->
            sliderItems.indexOfFirst { it.ids().contains(id) }.coerceAtLeast(0)
        } ?: 0
        sliderViewModel.configuration = buildViewerSliderConfig(
            items = sliderItems,
            startPosition = startPosition,
            loadMore = loadMoreAssets?.toLoadMore(mergePortrait),
            onAssetSelected = onAssetSelected,
            totalAssetCount = detailsViewModel.uiState.value.itemCount.total,
        )
        findNavController().navigate(
            AlbumDetailsFragmentDirections.actionToPhotoSlider(autoPlay = startAssetId == null),
        )
    }
}

private fun (suspend () -> Pair<List<Asset>, Boolean>).toLoadMore(mergePortrait: Boolean): LoadMore = {
    val (moreAssets, hasMore) = this()
    LoadMoreResult(moreAssets.toSliderItems(keepOrder = true, mergePortrait = mergePortrait), hasMore)
}
