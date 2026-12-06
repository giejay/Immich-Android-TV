package nl.giejay.android.tv.immich.album

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import arrow.core.Either
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.card.Card
import nl.giejay.android.tv.immich.home.HomeFragmentDirections
import nl.giejay.android.tv.immich.homescreenchannels.HomeScreenChannelManager
import nl.giejay.android.tv.immich.shared.fragment.VerticalCardGridFragment
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.ALBUMS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.CHANNEL_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.StringSetPref
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import timber.log.Timber
import javax.inject.Inject

enum class SelectionType {
    SET_SCREENSAVER,
    EXCLUDED_ALBUMS,
    SET_CHANNEL_ALBUMS,
}

@AndroidEntryPoint
class AlbumFragment : VerticalCardGridFragment<Album>() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val albumsViewModel: AlbumsViewModel by viewModels()
    private lateinit var selectionTypeKey: StringSetPref
    private val selectionType: SelectionType
        get() = arguments?.getString("selectionType")?.let { SelectionType.valueOf(it) } ?: SelectionType.SET_SCREENSAVER

    private val useComposePicker: Boolean
        get() = selectionMode && PreferenceManager.get(APP_THEME) != ThemeId.CLASSIC

    override fun fetchInitialItems() {
        if (!useComposePicker) super.fetchInitialItems()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        if (!useComposePicker) return super.onCreateView(inflater, container, savedInstanceState)
        albumsViewModel.configureSelection(selectionType)
        return createAlbumPickerComposeView(
            fragment = this,
            appPreferences = appPreferences,
            albumsViewModel = albumsViewModel,
            selectionType = selectionType,
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (useComposePicker) return
        super.onViewCreated(view, savedInstanceState)
        selectionTypeKey = when (selectionType) {
            SelectionType.SET_SCREENSAVER -> {
                SCREENSAVER_ALBUMS
            }

            SelectionType.EXCLUDED_ALBUMS -> {
                EXCLUDE_ASSETS_IN_ALBUM
            }

            SelectionType.SET_CHANNEL_ALBUMS -> {
                CHANNEL_ALBUMS
            }
        }
        PreferenceManager.subscribe(ALBUMS_SORTING) {
            resortItems()
        }
    }

    override fun sortItems(items: List<Album>): List<Album> {
        if(selectionMode) {
            val sorted = items.sortedWith(PreferenceManager.get(ALBUMS_SORTING).sort)
            val selected = sorted.filter { PreferenceManager.get(selectionTypeKey).contains(it.id) }
            val unselected = sorted.filter { !selected.contains(it) }
            return selected + unselected
        } else {
            try {
                return items.sortedWith(PreferenceManager.get(ALBUMS_SORTING).sort)
            } catch (e: IllegalArgumentException) {
                Timber.e(e, "Could not sort using sorting order: " + PreferenceManager.get(ALBUMS_SORTING).toString())
                return items
            }
        }
    }

    override suspend fun loadItems(
        apiClient: ApiClient,
        page: Int,
        pageCount: Int
    ): Either<String, List<Album>> {
        if (page == startPage) {
            // no pagination possible yet!
            return apiClient.listAlbums()
        }
        return Either.Right(emptyList())
    }

    override fun onItemSelected(card: Card, indexOf: Int) {
        val currentAlbums = PreferenceManager.get(selectionTypeKey)
        if (card.selected) {
            PreferenceManager.save(selectionTypeKey, currentAlbums + card.id)
            if (selectionType == SelectionType.SET_CHANNEL_ALBUMS) {
                // creating the channel + requesting approval needs the Activity and must happen
                // while the app is foregrounded, so it can't wait for the debounced background sync
                lifecycleScope.launch {
                    HomeScreenChannelManager.createAlbumChannelAndRequestApproval(requireActivity(), card.id, card.title)
                }
            }
        } else {
            PreferenceManager.save(selectionTypeKey, currentAlbums - card.id)
            if (selectionType == SelectionType.SET_CHANNEL_ALBUMS) {
                lifecycleScope.launch {
                    HomeScreenChannelManager.deleteAlbumChannel(requireContext().applicationContext, card.id)
                }
            }
        }
    }

    override fun onItemClicked(card: Card) {
        findNavController().navigate(
            HomeFragmentDirections.actionHomeFragmentToAlbumDetailsFragment(
                card.id,
                card.title
            )
        )
    }

    override fun getBackgroundPicture(it: Album): String? {
        return ApiUtil.getFileUrl(it.albumThumbnailAssetId, "IMAGE")
    }

    override fun openPopUpMenu() {
        findNavController().navigate(
            HomeFragmentDirections.actionGlobalToSettingsDialog("view")
        )
    }

    override fun createCard(a: Album): Card {
        return Card(
            a.albumName,
            a.description,
            a.id,
            ApiUtil.getThumbnailUrl(a.albumThumbnailAssetId, "thumbnail"),
            ApiUtil.getFileUrl(a.albumThumbnailAssetId, "IMAGE"),
            if (selectionMode) PreferenceManager.get(selectionTypeKey).contains(a.id) else false
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (this.selectionMode) {
            val returnTo = arguments?.getString("returnTo")
            if (!returnTo.isNullOrBlank()) {
                findNavController().navigate(
                    HomeFragmentDirections.actionGlobalToSettingsDialog(returnTo)
                )
            }
        }
    }
}

private fun createAlbumPickerComposeView(
    fragment: AlbumFragment,
    appPreferences: AppPreferences,
    albumsViewModel: AlbumsViewModel,
    selectionType: SelectionType,
): View = ComposeView(fragment.requireContext()).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    setContent {
        val state by albumsViewModel.uiState.collectAsStateWithLifecycle()
        val themeId by appPreferences.observe(APP_THEME)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(APP_THEME))
        val accent by appPreferences.observe(ACCENT_COLOR)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(ACCENT_COLOR))
        ImmichTvTheme(theme = ThemeRegistry.resolve(themeId, accent)) {
            AlbumsScreen(
                state = state,
                onAction = { action ->
                    if (action is AlbumsAction.ToggleSelection) {
                        val selected = albumsViewModel.toggleSelection(action.albumId)
                        if (selectionType == SelectionType.SET_CHANNEL_ALBUMS) {
                            val title = albumsViewModel.uiState.value.items
                                .firstOrNull { it.card.id == action.albumId }
                                ?.card?.title.orEmpty()
                            fragment.lifecycleScope.launch {
                                if (selected) {
                                    HomeScreenChannelManager.createAlbumChannelAndRequestApproval(
                                        fragment.requireActivity(),
                                        action.albumId,
                                        title,
                                    )
                                } else {
                                    HomeScreenChannelManager.deleteAlbumChannel(
                                        fragment.requireContext().applicationContext,
                                        action.albumId,
                                    )
                                }
                            }
                        }
                    } else {
                        albumsViewModel.onAction(action)
                    }
                },
                onOpenAlbum = { _, _ -> },
            )
        }
    }
}