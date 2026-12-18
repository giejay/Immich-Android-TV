package nl.giejay.android.tv.immich.timeline

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.home.HomeSliderLauncher
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel
import javax.inject.Inject

/** Standalone Compose screen for viewing a partner's timeline when opened from Partners. */
@AndroidEntryPoint
class PartnerTimelineFragment : Fragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val timelineViewModel: TimelineViewModel by viewModels()
    private val sliderViewModel: MediaSliderViewModel by activityViewModels()
    private val sliderLauncher by lazy(LazyThreadSafetyMode.NONE) {
        HomeSliderLauncher(sliderViewModel, appPreferences)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val args = PartnerTimelineFragmentArgs.fromBundle(requireArguments())
        timelineViewModel.initialize(partnerId = args.userId, partnerName = args.userName)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val themeId by appPreferences.observe(APP_THEME)
                    .collectAsStateWithLifecycle(initialValue = appPreferences.get(APP_THEME))
                val accent by appPreferences.observe(ACCENT_COLOR)
                    .collectAsStateWithLifecycle(initialValue = appPreferences.get(ACCENT_COLOR))
                ImmichTvTheme(theme = ThemeRegistry.resolve(themeId, accent)) {
                    TimelineRoute(
                        viewModel = timelineViewModel,
                        onOpenAsset = { assetId ->
                            launchTimelineAssetSlider(timelineViewModel, sliderLauncher, assetId) {
                                findNavController().navigate(
                                    PartnerTimelineFragmentDirections.actionToPhotoSlider(allowFavorite = false),
                                )
                            }
                        },
                        onOpenMemory = {},
                    )
                }
            }
        }
    }
}
