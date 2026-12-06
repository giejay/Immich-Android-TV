package nl.giejay.android.tv.immich.people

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
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.assets.GenericAssetFragment
import nl.giejay.android.tv.immich.people.assets.PersonAssetsScreen
import nl.giejay.android.tv.immich.people.assets.PersonAssetsViewModel
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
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
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class PersonAssetsFragment : GenericAssetFragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val personAssetsViewModel: PersonAssetsViewModel by viewModels()
    private val sharedSliderViewModel: MediaSliderViewModel by activityViewModels()
    private val focusedAssetIdState = mutableStateOf<String?>(null)

    private lateinit var personId: String
    private lateinit var personName: String

    private val useCompose: Boolean
        get() = PreferenceManager.get(APP_THEME) != ThemeId.CLASSIC

    override fun onCreate(savedInstanceState: Bundle?) {
        val args = PersonAssetsFragmentArgs.fromBundle(requireArguments())
        personId = args.personId
        personName = args.personName
        super.onCreate(savedInstanceState)
    }

    override fun fetchInitialItems() {
        if (!useCompose) super.fetchInitialItems()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        if (!useCompose) return super.onCreateView(inflater, container, savedInstanceState)
        personAssetsViewModel.initialize(personId, personName)
        return createPersonAssetsComposeView(
            fragment = this,
            appPreferences = appPreferences,
            personAssetsViewModel = personAssetsViewModel,
            focusedAssetIdState = focusedAssetIdState,
            onLaunchSlider = { startAssetId, shuffle ->
                launchPersonComposeSlider(
                    fragment = this,
                    appPreferences = appPreferences,
                    personAssetsViewModel = personAssetsViewModel,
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

    override suspend fun loadItems(
        apiClient: ApiClient,
        page: Int,
        pageCount: Int,
    ): Either<String, List<Asset>> {
        return apiClient.listAssets(
            page,
            pageCount,
            random = true,
            order = "desc",
            contentType = currentFilter,
            personIds = listOf(UUID.fromString(personId)),
            isFavorite = isFavoriteFilter,
        ).map { it.assets.shuffled() }
    }

    override fun showMediaCount(): Boolean {
        return false
    }

    override fun setTitle(response: List<Asset>) {
        title = personName
    }
}

private fun createPersonAssetsComposeView(
    fragment: PersonAssetsFragment,
    appPreferences: AppPreferences,
    personAssetsViewModel: PersonAssetsViewModel,
    focusedAssetIdState: androidx.compose.runtime.MutableState<String?>,
    onLaunchSlider: (startAssetId: String?, shuffle: Boolean) -> Unit,
): View = ComposeView(fragment.requireContext()).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    setContent {
        val state by personAssetsViewModel.uiState.collectAsStateWithLifecycle()
        val themeId by appPreferences.observe(APP_THEME)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(APP_THEME))
        val accent by appPreferences.observe(ACCENT_COLOR)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(ACCENT_COLOR))
        ImmichTvTheme(theme = ThemeRegistry.resolve(themeId, accent)) {
            PersonAssetsScreen(
                state = state,
                onAction = personAssetsViewModel::onAction,
                onPlaySlideshow = { shuffle -> onLaunchSlider(null, shuffle) },
                onOpenAsset = { assetId -> onLaunchSlider(assetId, false) },
                focusedAssetId = focusedAssetIdState.value,
                onFocusedAssetConsumed = { focusedAssetIdState.value = null },
            )
        }
    }
}

private fun launchPersonComposeSlider(
    fragment: PersonAssetsFragment,
    appPreferences: AppPreferences,
    personAssetsViewModel: PersonAssetsViewModel,
    sliderViewModel: MediaSliderViewModel,
    focusedAssetIdState: androidx.compose.runtime.MutableState<String?>,
    startAssetId: String?,
    shuffle: Boolean,
) {
    val rawAssets = personAssetsViewModel.currentAssets()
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
            val (moreAssets, hasMore) = personAssetsViewModel.loadMoreAssetsForSlider()
            LoadMoreResult(moreAssets.toSliderItems(true, mergePortrait), hasMore)
        }
    }
    sliderViewModel.configuration = buildViewerSliderConfig(
        items = sliderItems,
        startPosition = startPosition,
        loadMore = loadMore,
        onAssetSelected = { item -> focusedAssetIdState.value = item.ids().firstOrNull() },
    )
    fragment.findNavController().navigate(PersonAssetsFragmentDirections.actionToPhotoSlider())
}
