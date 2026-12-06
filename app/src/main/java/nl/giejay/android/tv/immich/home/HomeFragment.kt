package nl.giejay.android.tv.immich.home

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import nl.giejay.android.tv.immich.album.AlbumsScreen
import nl.giejay.android.tv.immich.album.AlbumsViewModel
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.people.PeopleScreen
import nl.giejay.android.tv.immich.people.PeopleViewModel
import nl.giejay.android.tv.immich.settings.AppearanceViewModel
import nl.giejay.android.tv.immich.settings.SettingsCategory
import nl.giejay.android.tv.immich.settings.SettingsHubAction
import nl.giejay.android.tv.immich.settings.SettingsHubNavigator
import nl.giejay.android.tv.immich.settings.SettingsHubRoute
import nl.giejay.android.tv.immich.settings.SettingsHubViewModel
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.buildViewerSliderConfig
import nl.giejay.android.tv.immich.ui.shell.FocusPreservingHost
import nl.giejay.android.tv.immich.ui.theme.HomeAction
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel

private const val CLASSIC_HOME_TAG = "classic_home"

private val COMPOSE_SECTION_IDS = setOf(
    HOME_OVERVIEW_ID,
    HomeSection.SETTINGS.name,
    HomeSection.ALBUMS.name,
    HomeSection.PEOPLE.name,
)

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private val viewModel: HomeViewModel by viewModels()
    private val appearanceViewModel: AppearanceViewModel by viewModels()
    private val settingsViewModel: SettingsHubViewModel by viewModels()
    private val albumsViewModel: AlbumsViewModel by viewModels()
    private val peopleViewModel: PeopleViewModel by viewModels()
    private val sliderViewModel: MediaSliderViewModel by activityViewModels()

    private val sectionHost by lazy(LazyThreadSafetyMode.NONE) { SectionFragmentHost(childFragmentManager) }
    private lateinit var classicContainer: FragmentContainerView
    private lateinit var composeView: ComposeView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After process death the restored section fragments point at a container that Compose has
        // not created yet; drop them so the selected section is attached again from scratch.
        if (savedInstanceState != null) sectionHost.removeAll()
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
                LaunchedEffect(state.selectedDestinationId) {
                    if (state.selectedDestinationId in COMPOSE_SECTION_IDS) {
                        sectionHost.clear()
                    }
                }
                if (state.themeId != ThemeId.CLASSIC) {
                    ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                        BentoHomeScreen(
                            state = state,
                            onSelectDestination = viewModel::selectDestination,
                            onHomeAction = ::handleHomeAction,
                            onRetry = viewModel::refresh,
                            sectionContent = { sectionId -> SectionContent(sectionId) },
                        )
                    }
                }
            }
        }
        root.addView(classicContainer, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        root.addView(composeView, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        return root
    }

    @Composable
    private fun SectionContent(sectionId: String) {
        when (sectionId) {
            HomeSection.SETTINGS.name -> SettingsHubRoute(
                settingsViewModel = settingsViewModel,
                appearanceViewModel = appearanceViewModel,
                navigator = remember { SettingsHubNavigator(requireContext(), findNavController()) },
            )
            HomeSection.ALBUMS.name -> {
                val albumsState by albumsViewModel.uiState.collectAsStateWithLifecycle()
                AlbumsScreen(
                    state = albumsState,
                    onAction = albumsViewModel::onAction,
                    onOpenAlbum = { albumId, albumTitle ->
                        findNavController().navigate(
                            HomeFragmentDirections.actionHomeFragmentToAlbumDetailsFragment(albumId, albumTitle),
                        )
                    },
                )
            }
            HomeSection.PEOPLE.name -> {
                val peopleState by peopleViewModel.uiState.collectAsStateWithLifecycle()
                PeopleScreen(
                    state = peopleState,
                    onAction = peopleViewModel::onAction,
                    onOpenPerson = { personId, personName ->
                        findNavController().navigate(
                            HomeFragmentDirections.actionHomeFragmentToPersonAssetsFragment(personId, personName),
                        )
                    },
                )
            }
            else -> AndroidView(
                factory = ::createSectionHost,
                update = { sectionHost.show(sectionId) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    override fun onDestroyView() {
        // Section fragments live in a container inside the Compose tree, which goes away with this
        // view. If they stayed in the child fragment manager, recreating the view (coming back from
        // another screen) would restore them into a container that does not exist yet and crash.
        sectionHost.removeAll()
        super.onDestroyView()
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

    private fun syncThemeMode(useClassic: Boolean) {
        if (useClassic) {
            composeView.visibility = View.GONE
            classicContainer.visibility = View.VISIBLE
            sectionHost.clear()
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

    /** Hosts section fragments; [FocusPreservingHost] keeps TV focus when a section is replaced. */
    private fun createSectionHost(context: Context): View = FocusPreservingHost(context).apply {
        addView(
            FragmentContainerView(context).apply { id = R.id.shell_section_container },
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        )
    }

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
            HomeAction.OpenScreensaverSettings -> {
                settingsViewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.SCREENSAVER))
                viewModel.selectDestination(HomeSection.SETTINGS.name)
            }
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
