package nl.giejay.android.tv.immich.people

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
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import javax.inject.Inject

/** People picker: selects the people for a setting; it never browses a person's assets. */
@AndroidEntryPoint
class PeopleFragment : Fragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val peopleViewModel: PeopleViewModel by viewModels()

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
        peopleViewModel.configureSelection(selectionType)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by peopleViewModel.uiState.collectAsStateWithLifecycle()
                val themeId by appPreferences.observe(APP_THEME)
                    .collectAsStateWithLifecycle(initialValue = appPreferences.get(APP_THEME))
                val accent by appPreferences.observe(ACCENT_COLOR)
                    .collectAsStateWithLifecycle(initialValue = appPreferences.get(ACCENT_COLOR))
                ImmichTvTheme(theme = ThemeRegistry.resolve(themeId, accent)) {
                    PeopleScreen(
                        state = state,
                        onAction = peopleViewModel::onAction,
                        onOpenPerson = { _, _ -> },
                    )
                }
            }
        }
    }
}
