package nl.giejay.android.tv.immich.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.home.HomeFragment
import nl.giejay.android.tv.immich.home.HomeFragmentDirections
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel
import javax.inject.Inject

@AndroidEntryPoint
class PhotoSearchFragment : Fragment() {
    @Inject lateinit var preferences: AppPreferences
    private val viewModel: PhotoSearchViewModel by viewModels(
        ownerProducer = {
            generateSequence(parentFragment) { it.parentFragment }
                .filterIsInstance<HomeFragment>()
                .firstOrNull() ?: this
        },
    )
    private val slider: MediaSliderViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val theme = ThemeRegistry.resolve(preferences.get(APP_THEME), preferences.get(ACCENT_COLOR))
                ImmichTvTheme(theme = theme) {
                    PhotoSearchRoute(viewModel, ::openAsset)
                }
            }
        }

    private fun openAsset(asset: Asset) {
        val items = viewModel.state.value.assets.toSliderItems(keepOrder = true, mergePortrait = false)
        val index = items.indexOfFirst { asset.id in it.ids() }
        if (index < 0) return
        viewModel.restoreFocusTo(asset.id)
        slider.configuration = buildViewerSliderConfig(items = items, startPosition = index)
        findNavController().navigate(HomeFragmentDirections.actionToPhotoSlider())
    }
}
