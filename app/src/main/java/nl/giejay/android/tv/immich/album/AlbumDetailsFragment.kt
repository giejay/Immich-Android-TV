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
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.album.details.AlbumDetailsScreen
import nl.giejay.android.tv.immich.album.details.AlbumDetailsViewModel
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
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
                        onPlaySlideshow = { shuffle -> launchSlider(null, shuffle) },
                        onOpenAsset = { assetId -> launchSlider(assetId, shuffle = false) },
                        focusedAssetId = focusedAssetIdState.value,
                        onFocusedAssetConsumed = { focusedAssetIdState.value = null },
                    )
                }
            }
        }
    }

    private fun launchSlider(startAssetId: String?, shuffle: Boolean) {
        val rawAssets = detailsViewModel.currentAssets()
        if (rawAssets.isEmpty()) return
        val assets = if (shuffle) rawAssets.shuffled() else rawAssets
        val mergePortrait = appPreferences.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
        val sliderItems = assets.toSliderItems(keepOrder = true, mergePortrait = mergePortrait)
        val startPosition = startAssetId?.let { id ->
            sliderItems.indexOfFirst { it.ids().contains(id) }.coerceAtLeast(0)
        } ?: 0
        sliderViewModel.configuration = buildViewerSliderConfig(
            items = sliderItems,
            startPosition = startPosition,
            loadMore = loadMoreItems(shuffle, mergePortrait),
            onAssetSelected = { item -> focusedAssetIdState.value = item.ids().firstOrNull() },
            // Shuffle only plays what is loaded, so there the album total would be wrong.
            totalAssetCount = detailsViewModel.uiState.value.itemCount.total.takeUnless { shuffle },
        )
        findNavController().navigate(
            AlbumDetailsFragmentDirections.actionToPhotoSlider(autoPlay = startAssetId == null),
        )
    }

    private fun loadMoreItems(shuffle: Boolean, mergePortrait: Boolean): LoadMore = suspend {
        if (shuffle) {
            LoadMoreResult(emptyList(), false)
        } else {
            val (moreAssets, hasMore) = detailsViewModel.loadMoreAssetsForSlider()
            LoadMoreResult(moreAssets.toSliderItems(true, mergePortrait), hasMore)
        }
    }
}
