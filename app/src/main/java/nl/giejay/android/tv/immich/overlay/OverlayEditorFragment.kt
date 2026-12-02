package nl.giejay.android.tv.immich.overlay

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
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry

@AndroidEntryPoint
class OverlayEditorFragment : Fragment() {

    private val viewModel: OverlayEditorViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val initialScreen = arguments?.let { args ->
            @Suppress("DEPRECATION")
            args.getSerializable("screen") as? MetaDataScreen
        } ?: MetaDataScreen.VIEWER
        viewModel.initialize(initialScreen)

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                    OverlayEditorScreen(
                        state = state,
                        onAction = viewModel::onAction,
                    )
                }
            }
        }
    }
}
