package nl.giejay.android.tv.immich.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.settings.AppearanceViewModel
import nl.giejay.android.tv.immich.settings.SettingsCategory
import nl.giejay.android.tv.immich.settings.SettingsDialogFragment
import nl.giejay.android.tv.immich.settings.SettingsHubScreen
import nl.giejay.android.tv.immich.shared.prefs.DebugPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.HomeScreenChannelsPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.prefs.ScreensaverPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ViewPrefScreen
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.android.tv.immich.ui.shell.FocusPreservingHost
import nl.giejay.android.tv.immich.ui.theme.HomeAction
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel

private const val CLASSIC_HOME_TAG = "classic_home"
private const val SECTION_TAG_PREFIX = "shell_section_"

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private val viewModel: HomeViewModel by viewModels()
    private val appearanceViewModel: AppearanceViewModel by viewModels()
    private val sliderViewModel: MediaSliderViewModel by activityViewModels()

    private lateinit var classicContainer: FragmentContainerView
    private lateinit var composeView: ComposeView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            // Section fragments live inside a Compose AndroidView container that does not exist yet
            // during FragmentManager state restoration; clear them so Compose re-attaches cleanly.
            val stale = childFragmentManager.fragments.filter { it.tag?.startsWith(SECTION_TAG_PREFIX) == true }
            if (stale.isNotEmpty()) {
                childFragmentManager.beginTransaction().apply {
                    stale.forEach { remove(it) }
                }.commitNowAllowingStateLoss()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val context = requireContext()
        val root = FrameLayout(context)
        classicContainer = FragmentContainerView(context).apply {
            id = R.id.classic_home_container
            visibility = View.GONE
        }
        composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val appearanceState by appearanceViewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(state.selectedDestinationId) {
                    if (state.selectedDestinationId == HOME_OVERVIEW_ID ||
                        state.selectedDestinationId == HomeSection.SETTINGS.name
                    ) {
                        clearSectionFragment()
                    }
                }
                if (state.themeId != ThemeId.CLASSIC) {
                    ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                        BentoHomeScreen(
                            state = state,
                            onSelectDestination = viewModel::selectDestination,
                            onHomeAction = ::handleHomeAction,
                            onRetry = viewModel::refresh,
                            sectionContent = { sectionId ->
                                if (sectionId == HomeSection.SETTINGS.name) {
                                    SettingsHubScreen(
                                        appearanceState = appearanceState,
                                        onAppearanceAction = appearanceViewModel::onAction,
                                        onSelectCategory = ::handleSettingsCategory,
                                    )
                                } else {
                                    AndroidView(
                                        factory = { viewContext ->
                                            FocusPreservingHost(viewContext).apply {
                                                addView(
                                                    FragmentContainerView(viewContext).apply {
                                                        id = R.id.shell_section_container
                                                    },
                                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                                )
                                            }
                                        },
                                        update = { showSectionFragment(sectionId) },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
        root.addView(classicContainer, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        root.addView(composeView, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState
                    .map { it.themeId == ThemeId.CLASSIC }
                    .distinctUntilChanged()
                    .collect { useClassic ->
                        syncThemeMode(useClassic)
                    }
            }
        }
    }

    private fun handleSettingsCategory(category: SettingsCategory) {
        val nav = findNavController()
        when (category) {
            SettingsCategory.SERVER -> nav.navigate(HomeFragmentDirections.actionGlobalSignInFragment())
            SettingsCategory.APPEARANCE -> Unit
            SettingsCategory.VIEW -> nav.navigate(
                HomeFragmentDirections.actionGlobalToSettingsDialog(ViewPrefScreen.key),
            )
            SettingsCategory.OVERLAY -> nav.navigate(
                HomeFragmentDirections.actionGlobalToSettingsDialog(
                    SettingsDialogFragment.TYPE_OVERLAY_EDITOR,
                    fullscreen = true,
                ),
            )
            SettingsCategory.SCREENSAVER -> nav.navigate(
                HomeFragmentDirections.actionGlobalToSettingsDialog(ScreensaverPrefScreen.key),
            )
            SettingsCategory.CHANNELS -> nav.navigate(
                HomeFragmentDirections.actionGlobalToSettingsDialog(HomeScreenChannelsPrefScreen.key),
            )
            SettingsCategory.DEBUG -> nav.navigate(
                HomeFragmentDirections.actionGlobalToSettingsDialog(DebugPrefScreen.key),
            )
            SettingsCategory.DONATE -> nav.navigate(HomeFragmentDirections.actionHomeToDonate())
        }
    }

    private fun syncThemeMode(useClassic: Boolean) {
        if (useClassic) {
            composeView.visibility = View.GONE
            classicContainer.visibility = View.VISIBLE
            clearSectionFragment()
            val needsAttach = !childFragmentManager.isStateSaved &&
                childFragmentManager.findFragmentByTag(CLASSIC_HOME_TAG) == null
            if (needsAttach) {
                childFragmentManager.beginTransaction()
                    .replace(R.id.classic_home_container, ClassicHomeFragment(), CLASSIC_HOME_TAG)
                    .commit()
            }
        } else {
            classicContainer.visibility = View.GONE
            composeView.visibility = View.VISIBLE
            val classic = childFragmentManager.findFragmentByTag(CLASSIC_HOME_TAG)
            if (classic != null && !childFragmentManager.isStateSaved) {
                childFragmentManager.beginTransaction().remove(classic).commit()
            }
        }
    }

    private fun showSectionFragment(sectionId: String) {
        val tag = SECTION_TAG_PREFIX + sectionId
        val shouldReplace = !childFragmentManager.isStateSaved &&
            childFragmentManager.findFragmentByTag(tag) == null
        val fragment = if (shouldReplace) createSectionFragment(sectionId) else null
        if (fragment != null) {
            childFragmentManager.beginTransaction()
                .replace(R.id.shell_section_container, fragment, tag)
                .commitAllowingStateLoss()
        }
    }

    private fun clearSectionFragment() {
        if (childFragmentManager.isStateSaved) return
        val current = childFragmentManager.findFragmentById(R.id.shell_section_container) ?: return
        childFragmentManager.beginTransaction().remove(current).commitAllowingStateLoss()
    }

    private fun createSectionFragment(sectionId: String): Fragment? =
        HomeSection.entries
            .firstOrNull { it.name == sectionId && it != HomeSection.SETTINGS }
            ?.createFragment()

    private fun handleHomeAction(action: HomeAction) {
        when (action) {
            is HomeAction.OpenSection -> {
                if (action.sectionId == HomeSection.MEMORIES.name) {
                    val memory = viewModel.firstMemory() ?: return
                    launchSlider(memory.assets, isMemory = true)
                } else {
                    viewModel.selectDestination(action.sectionId)
                }
            }
            is HomeAction.OpenCard -> handleCardClick(action)
            is HomeAction.OpenPerson -> findNavController().navigate(
                HomeFragmentDirections.actionHomeFragmentToPersonAssetsFragment(
                    action.person.id,
                    action.person.name,
                ),
            )
            HomeAction.OpenScreensaverSettings -> findNavController().navigate(
                HomeFragmentDirections.actionGlobalToSettingsDialog(ScreensaverPrefScreen.key),
            )
        }
    }

    private fun handleCardClick(action: HomeAction.OpenCard) {
        when (action.sectionId) {
            HomeSection.ALBUMS.name -> findNavController().navigate(
                HomeFragmentDirections.actionHomeFragmentToAlbumDetailsFragment(
                    action.card.id,
                    action.card.title,
                ),
            )
            HomeSection.MEMORIES.name -> {
                val assets = viewModel.assetsForMemory(action.card.id)
                if (assets.isNotEmpty()) launchSlider(assets, isMemory = true)
            }
            HomeSection.RECENT.name -> {
                val assets = viewModel.recentAssets()
                if (assets.isNotEmpty()) launchSlider(assets, startAssetId = action.card.id)
            }
        }
    }

    private fun launchSlider(
        assets: List<Asset>,
        startAssetId: String? = null,
        isMemory: Boolean = false,
    ) {
        val mergePortrait = !isMemory && PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
        val sliderItems = assets.toSliderItems(keepOrder = true, mergePortrait = mergePortrait)
        val startIndex = startAssetId?.let { id ->
            sliderItems.indexOfFirst { it.ids().contains(id) }.coerceAtLeast(0)
        } ?: 0
        sliderViewModel.configuration = buildViewerSliderConfig(
            items = sliderItems,
            startPosition = startIndex,
            hideMediaCount = isMemory,
        )
        findNavController().navigate(
            HomeFragmentDirections.actionToPhotoSlider(timelineView = isMemory),
        )
    }
}
