package nl.giejay.android.tv.immich.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The settings hub bound to its ViewModels. */
@Composable
fun SettingsHubRoute(
    settingsViewModel: SettingsHubViewModel,
    appearanceViewModel: AppearanceViewModel,
    navigator: SettingsHubNavigator,
) {
    val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val appearanceState by appearanceViewModel.uiState.collectAsStateWithLifecycle()
    // Pickers (albums, people) and the overlay editor change prefs on other screens.
    LifecycleResumeEffect(Unit) {
        settingsViewModel.onAction(SettingsHubAction.Refresh)
        onPauseOrDispose { }
    }
    SettingsHubScreen(
        state = state,
        appearanceState = appearanceState,
        onAppearanceAction = appearanceViewModel::onAction,
        onAction = settingsViewModel::onAction,
        onLaunchCategory = navigator::launch,
        onRunPrefAction = { key -> navigator.runPrefAction(settingsViewModel.prefFor(key)) },
    )
}
