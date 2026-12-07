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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.AlbumsScreen
import nl.giejay.android.tv.immich.album.AlbumsViewModel
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.assets.feed.AssetFeedScreen
import nl.giejay.android.tv.immich.assets.feed.AssetFeedSource
import nl.giejay.android.tv.immich.assets.feed.AssetFeedsViewModel
import nl.giejay.android.tv.immich.folders.FoldersRoute
import nl.giejay.android.tv.immich.folders.FoldersViewModel
import nl.giejay.android.tv.immich.partners.PartnersScreen
import nl.giejay.android.tv.immich.partners.PartnersViewModel
import nl.giejay.android.tv.immich.people.PeopleScreen
import nl.giejay.android.tv.immich.people.PeopleViewModel
import nl.giejay.android.tv.immich.settings.AppearanceViewModel
import nl.giejay.android.tv.immich.settings.SettingsCategory
import nl.giejay.android.tv.immich.settings.SettingsHubAction
import nl.giejay.android.tv.immich.settings.SettingsHubNavigator
import nl.giejay.android.tv.immich.settings.SettingsHubRoute
import nl.giejay.android.tv.immich.settings.SettingsHubViewModel
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.ui.shell.FocusPreservingHost
import nl.giejay.android.tv.immich.ui.theme.HomeAction
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel
import javax.inject.Inject

private val ASSET_FEED_SECTION_IDS = mapOf(
    HomeSection.PHOTOS.name to AssetFeedSource.PHOTOS,
    HomeSection.RANDOM.name to AssetFeedSource.RANDOM,
    HomeSection.RECENT.name to AssetFeedSource.RECENT,
    HomeSection.SEASONAL.name to AssetFeedSource.SEASONAL,
)

/** Sections that [SectionFragmentHost] still renders as a fragment; every other one is Compose. */
private val FRAGMENT_SECTION_IDS = setOf(
    HomeSection.TIMELINE.name,
)

@AndroidEntryPoint
class HomeFragment : Fragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val viewModel: HomeViewModel by viewModels()
    private val appearanceViewModel: AppearanceViewModel by viewModels()
    private val settingsViewModel: SettingsHubViewModel by viewModels()
    private val albumsViewModel: AlbumsViewModel by viewModels()
    private val peopleViewModel: PeopleViewModel by viewModels()
    private val feedsViewModel: AssetFeedsViewModel by viewModels()
    private val foldersViewModel: FoldersViewModel by viewModels()
    private val partnersViewModel: PartnersViewModel by viewModels()
    private val sliderViewModel: MediaSliderViewModel by activityViewModels()

    private val sectionHost by lazy(LazyThreadSafetyMode.NONE) { SectionFragmentHost(childFragmentManager) }
    private val sliderLauncher by lazy(LazyThreadSafetyMode.NONE) {
        HomeSliderLauncher(sliderViewModel, appPreferences)
    }

    /** Feed asset to focus when its screen is shown again after the slideshow. */
    private val feedFocus = mutableStateMapOf<AssetFeedSource, String?>()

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
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(state.selectedDestinationId) {
                if (state.selectedDestinationId !in FRAGMENT_SECTION_IDS) {
                    sectionHost.clear()
                }
            }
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
            HomeSection.PARTNERS.name -> PartnersRoute()
            HomeSection.FOLDERS.name -> FoldersRoute(foldersViewModel) { startAssetId ->
                launchSlider(foldersViewModel.assetsForSlider(), startAssetId)
            }
            // Keyed on the source: one feed's grid state, focus memory and page requesters must not
            // carry over when the user switches to another feed in the same slot.
            else -> ASSET_FEED_SECTION_IDS[sectionId]?.let { source ->
                key(source) { AssetFeedRoute(source) }
            } ?: AndroidView(
                    factory = ::createSectionHost,
                    update = { sectionHost.show(sectionId) },
                    modifier = Modifier.fillMaxSize(),
                )
        }
    }

    @Composable
    private fun AssetFeedRoute(source: AssetFeedSource) {
        val stateFlow = remember(source) { feedsViewModel.stateFor(source) }
        val feedState by stateFlow.collectAsStateWithLifecycle()
        AssetFeedScreen(
            state = feedState,
            onAction = { action -> feedsViewModel.onAction(source, action) },
            onPlaySlideshow = { shuffle -> launchFeedSlider(source, startAssetId = null, shuffle = shuffle) },
            onOpenAsset = { assetId -> launchFeedSlider(source, startAssetId = assetId, shuffle = false) },
            focusedAssetId = feedFocus[source],
            onFocusedAssetConsumed = { feedFocus.remove(source) },
        )
    }

    @Composable
    private fun PartnersRoute() {
        val partnersState by partnersViewModel.uiState.collectAsStateWithLifecycle()
        PartnersScreen(
            state = partnersState,
            onAction = partnersViewModel::onAction,
            onOpenPartner = { partner ->
                findNavController().navigate(
                    HomeFragmentDirections.actionHomeFragmentToPartnerTimelineFragment(partner.id, partner.name),
                )
            },
        )
    }

    override fun onDestroyView() {
        // Section fragments live in a container inside the Compose tree, which goes away with this
        // view. If they stayed in the child fragment manager, recreating the view (coming back from
        // another screen) would restore them into a container that does not exist yet and crash.
        sectionHost.removeAll()
        super.onDestroyView()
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
                    launchSlider(memory.assets, timelineView = true)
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
            HomeAction.ToggleScreensaver -> viewModel.toggleScreensaver()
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
                launchSlider(assets, timelineView = true)
            }
            HomeSection.RECENT.name -> {
                val assets = viewModel.recentAssets()
                launchSlider(assets, startAssetId = action.card.id)
            }
        }
    }

    private fun launchFeedSlider(source: AssetFeedSource, startAssetId: String?, shuffle: Boolean) {
        val assets = feedsViewModel.currentAssets(source)
        if (assets.isEmpty()) return
        if (shuffle) feedFocus.remove(source)
        sliderLauncher.launch(
            assets = if (shuffle) assets.shuffled() else assets,
            startAssetId = startAssetId,
            // The random-backed feeds are samples, so a count is meaningless there; the photos feed
            // follows the Overlay Editor, which owns the media-count field.
            hideMediaCount = source.isRandomBacked,
            loadMoreAssets = if (shuffle) null else ({ feedsViewModel.loadMoreAssetsForSlider(source) }),
            onAssetSelected = { assetId -> feedFocus[source] = assetId },
            navigate = {
                findNavController().navigate(
                    HomeFragmentDirections.actionToPhotoSlider(timelineView = false),
                )
            },
        )
    }

    private fun launchSlider(
        assets: List<Asset>,
        startAssetId: String? = null,
        timelineView: Boolean = false,
    ) {
        sliderLauncher.launch(
            assets = assets,
            startAssetId = startAssetId,
            timelineView = timelineView,
            navigate = { findNavController().navigate(HomeFragmentDirections.actionToPhotoSlider(timelineView)) },
        )
    }
}
