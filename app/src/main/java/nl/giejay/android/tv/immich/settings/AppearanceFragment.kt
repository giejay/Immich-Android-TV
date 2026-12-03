package nl.giejay.android.tv.immich.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry

@AndroidEntryPoint
class AppearanceFragment : Fragment() {

    private val viewModel: AppearanceViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                val spacing = ImmichTheme.spacing
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ImmichTheme.colors.background)
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical),
                ) {
                    Text(
                        text = stringResource(R.string.appearance),
                        style = ImmichTheme.typography.display,
                        color = ImmichTheme.colors.onBackground,
                    )
                    Spacer(modifier = Modifier.height(spacing.md))
                    AppearanceScreen(
                        state = state,
                        onAction = viewModel::onAction,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
