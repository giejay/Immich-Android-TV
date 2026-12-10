package nl.giejay.android.tv.immich.album

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.homescreenchannels.HomeScreenChannelManager
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import javax.inject.Inject

enum class SelectionType {
    SET_SCREENSAVER,
    EXCLUDED_ALBUMS,
    SET_CHANNEL_ALBUMS,
}

/** Album picker: selects the albums for a setting; it never browses album contents. */
@AndroidEntryPoint
class AlbumFragment : Fragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val albumsViewModel: AlbumsViewModel by viewModels()

    private val selectionType: SelectionType?
        get() = if (arguments?.getBoolean("selectionMode", false) != true) {
            null
        } else {
            arguments?.getString("selectionType")
                ?.let { name -> SelectionType.entries.firstOrNull { it.name == name } }
                ?: SelectionType.SET_SCREENSAVER
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        albumsViewModel.configureSelection(selectionType)
        return ComposeView(requireContext()).apply {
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
                        onAction = ::handleAction,
                        onOpenAlbum = { _, _ -> },
                    )
                }
            }
        }
    }

    private fun handleAction(action: AlbumsAction) {
        if (action !is AlbumsAction.ToggleSelection) {
            albumsViewModel.onAction(action)
            return
        }
        val selected = albumsViewModel.toggleSelection(action.albumId)
        if (selectionType == SelectionType.SET_CHANNEL_ALBUMS) {
            syncChannel(action.albumId, albumTitle(action.albumId), selected)
        }
    }

    private fun albumTitle(albumId: String): String = albumsViewModel.uiState.value.items
        .firstOrNull { it.card.id == albumId }
        ?.card?.title.orEmpty()

    private fun syncChannel(albumId: String, title: String, selected: Boolean) {
        // Creating the channel + requesting approval needs the Activity and must happen while the
        // app is foregrounded, so it cannot wait for the debounced background sync.
        lifecycleScope.launch {
            if (selected) {
                HomeScreenChannelManager.createAlbumChannelAndRequestApproval(
                    requireActivity(),
                    albumId,
                    title,
                )
            } else {
                HomeScreenChannelManager.deleteAlbumChannel(requireContext().applicationContext, albumId)
            }
        }
    }
}
