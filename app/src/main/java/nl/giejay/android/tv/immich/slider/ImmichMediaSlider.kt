package nl.giejay.android.tv.immich.slider

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.navigation.fragment.findNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.home.PENDING_FOLDER_PATH_KEY
import nl.giejay.android.tv.immich.home.PENDING_HOME_SECTION_KEY
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_OVERLAY_ON_REQUEST
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_SHOW_PROGRESS_BAR
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.plugin.ControlsOverlayCallbacks
import nl.giejay.mediaslider.plugin.ControlsOverlayPlugin
import nl.giejay.mediaslider.plugin.SliderKeyEventPlugin
import nl.giejay.mediaslider.plugin.SliderKeyEventResult
import nl.giejay.mediaslider.plugin.SliderKeyEventState
import nl.giejay.mediaslider.plugin.TimelineStoryProgressPlugin
import nl.giejay.mediaslider.view.MediaSliderFragment
import nl.giejay.mediaslider.view.MediaSliderView
import nl.giejay.mediaslider.view.SlideshowDirection
import timber.log.Timber
import javax.inject.Inject

private const val DETAILS_SHEET_ELEVATION_DP = 32f

@AndroidEntryPoint
class ImmichMediaSlider : MediaSliderFragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val favoriteService = FavoriteService()
    private val detailsViewModel: PhotoDetailsViewModel by viewModels()
    private var savedSlideIndex: Int? = null
    private var savedDirection: SlideshowDirection? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        val slider = MediaSliderView(ctx)
        val composeOverlay = ComposeView(ctx).apply {
            id = View.generateViewId()
            elevation = DETAILS_SHEET_ELEVATION_DP * resources.displayMetrics.density
            visibility = View.GONE
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                DetailsSheetContent(slider = slider, detailsOverlayView = this)
            }
        }
        val params = ConstraintLayout.LayoutParams(
            ConstraintLayout.LayoutParams.MATCH_PARENT,
            ConstraintLayout.LayoutParams.MATCH_PARENT,
        )
        slider.addView(composeOverlay, params)
        return slider
    }

    @SuppressLint("UnsafeOptInUsageError")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Timber.i("Loading ${this.javaClass.simpleName}")
        val bundle = ImmichMediaSliderArgs.fromBundle(requireArguments())
        val config = sliderViewModel.configuration

        if (config == null || config.items.isEmpty()) {
            Timber.i("No items to play for photoslider")
            Toast.makeText(requireContext(), getString(R.string.no_items_to_play), Toast.LENGTH_SHORT).show()
            findNavController().popBackStack()
            return
        }

        setDefaultExoFactory(
            DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(mapOf("x-api-key" to appPreferences.get(API_KEY))),
        )
        configureSession(view as MediaSliderView, config, bundle)
    }

    private fun configureSession(
        slider: MediaSliderView,
        config: MediaSliderConfiguration,
        bundle: ImmichMediaSliderArgs,
    ) {
        val baseOverlay = PreferenceManager.resolveOverlayLayout(MetaDataScreen.VIEWER)
        config.overlay = if (config.playback.hideMediaCount) {
            baseOverlay.withoutField(MetaDataType.MEDIA_COUNT)
        } else {
            baseOverlay
        }
        config.sliderStyle = activeSliderStyle()
        savedSlideIndex?.let { index -> config.playback = config.playback.copy(startPosition = index) }

        attachPlugins(slider, config, bundle)
        loadMediaSliderView(config)

        val direction = savedDirection ?: SlideshowDirection.FORWARD
        val shouldAutoplay = bundle.startsPlaying(
            isReturning = savedSlideIndex != null,
            wasPlaying = savedDirection != null,
        )
        savedSlideIndex = null
        savedDirection = null
        if (shouldAutoplay) {
            slider.toggleSlideshow(false, direction)
        }
    }

    private fun attachPlugins(
        slider: MediaSliderView,
        config: MediaSliderConfiguration,
        bundle: ImmichMediaSliderArgs,
    ) {
        val enabledPlugins = PreferenceManager.createEnabledSliderPlugins(
            scope = lifecycleScope,
            favoriteService = favoriteService,
            overlayOnRequest = appPreferences.get(SLIDER_OVERLAY_ON_REQUEST),
        )
        val controlsPlugin = ControlsOverlayPlugin(
            ControlsOverlayCallbacks(
                allowFavorite = bundle.allowFavorite,
                showProgressBar = !bundle.timelineView && appPreferences.get(SLIDER_SHOW_PROGRESS_BAR),
                onIntervalChanged = { seconds -> appPreferences.save(SLIDER_INTERVAL, seconds) },
                onOpenDetails = { openDetailsSheet(slider) },
                onOpenOverlay = { openOverlayEditor(slider) },
                onToggleFavorite = { assetId, newFav ->
                    lifecycleScope.launch { favoriteService.toggleFavorite(assetId, newFav) }
                },
            ),
        )
        val detailsKeyGuard = object : SliderKeyEventPlugin {
            override fun onKeyDown(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult =
                if (detailsViewModel.uiState.value.isOpen) {
                    SliderKeyEventResult.DISPATCH_TO_SUPER
                } else {
                    SliderKeyEventResult.UNHANDLED
                }

            override fun onKeyUp(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult =
                if (detailsViewModel.uiState.value.isOpen) {
                    SliderKeyEventResult.DISPATCH_TO_SUPER
                } else {
                    SliderKeyEventResult.UNHANDLED
                }
        }
        val timelinePlugin = if (bundle.timelineView) TimelineStoryProgressPlugin() else null

        config.viewPlugins = listOfNotNull(timelinePlugin, controlsPlugin) + enabledPlugins.viewPlugins
        config.controllerPlugins = listOfNotNull(timelinePlugin, controlsPlugin) + enabledPlugins.controllerPlugins
        config.keyEventPlugins = listOfNotNull(detailsKeyGuard, controlsPlugin, timelinePlugin) +
            enabledPlugins.keyEventPlugins
    }

    private fun openDetailsSheet(slider: MediaSliderView) {
        val config = sliderViewModel.configuration ?: return
        val index = slider.currentSlideIndex()
        val assetId = config.items.getOrNull(index)?.mainItem?.id ?: return
        val wasPlaying = slider.isSlideshowPlaying()
        if (wasPlaying) slider.toggleSlideshow(false)
        detailsViewModel.open(
            assetId = assetId,
            slideIndex = index,
            totalCount = config.items.size,
            isPaused = true,
            wasPlayingBeforeOpen = wasPlaying,
        )
    }

    private fun openOverlayEditor(slider: MediaSliderView) {
        savedSlideIndex = slider.currentSlideIndex()
        savedDirection = slider.runningDirection()
        findNavController().navigate(
            ImmichMediaSliderDirections.actionGlobalOverlayEditor(screen = MetaDataScreen.VIEWER),
        )
    }

    @Composable
    private fun DetailsSheetContent(slider: MediaSliderView, detailsOverlayView: View) {
        val state by detailsViewModel.uiState.collectAsStateWithLifecycle()
        LaunchedEffect(state.isOpen) {
            detailsOverlayView.visibility = if (state.isOpen) View.VISIBLE else View.GONE
            slider.setExternalOverlayActive(state.isOpen)
            if (state.isOpen) detailsOverlayView.requestFocus()
        }
        val themeId = appPreferences.get(APP_THEME)
        val accent = appPreferences.get(ACCENT_COLOR)
        ImmichTvTheme(theme = ThemeRegistry.resolve(themeId, accent)) {
            PhotoDetailsSheet(
                state = state,
                onResume = {
                    val resumePlayback = detailsViewModel.close()
                    slider.setExternalOverlayActive(false)
                    if (resumePlayback && !slider.isSlideshowPlaying()) {
                        slider.toggleSlideshow(false)
                    }
                },
                onOpenAlbum = { album ->
                    savedSlideIndex = slider.currentSlideIndex()
                    detailsViewModel.close()
                    findNavController().navigate(
                        ImmichMediaSliderDirections.photoSliderToAlbumDetailsFragment(album.id, album.name),
                    )
                },
                onShowFolder = { path ->
                    detailsViewModel.close()
                    val homeHandle = runCatching {
                        findNavController().getBackStackEntry(R.id.homeFragment).savedStateHandle
                    }.getOrNull()
                    if (homeHandle != null) {
                        homeHandle[PENDING_HOME_SECTION_KEY] = HomeSection.FOLDERS.name
                        homeHandle[PENDING_FOLDER_PATH_KEY] = path
                        findNavController().popBackStack(R.id.homeFragment, false)
                    }
                },
                onOpenPerson = { person ->
                    savedSlideIndex = slider.currentSlideIndex()
                    detailsViewModel.close()
                    findNavController().navigate(
                        ImmichMediaSliderDirections.photoSliderToPersonAssetsFragment(person.id, person.name),
                    )
                },
            )
        }
    }
}
